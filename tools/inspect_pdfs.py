"""Inspect and render the PDFs exported by the Android instrumentation tests."""
from pathlib import Path
import argparse
import json
import hashlib
import pymupdf
from PIL import Image, ImageDraw

parser=argparse.ArgumentParser(); parser.add_argument('folder',type=Path); args=parser.parse_args()
output=args.folder/'rendered'; output.mkdir(parents=True,exist_ok=True)
expected={'A4':(210,297,2),'Letter':(215.9,279.4,2),'Single':(150,110,5),'Used-sheet':(210,297,2)}
report=[]; thumbnails=[]
for name,(width,height,pages) in expected.items():
    file=args.folder/f'Moveventory-{name}.pdf'
    with pymupdf.open(file) as doc:
        assert len(doc)==pages,(name,len(doc))
        for index,page in enumerate(doc):
            assert abs(page.rect.width-width*72/25.4)<1
            assert abs(page.rect.height-height*72/25.4)<1
            text=page.get_text()
            assert 'PRIVATE-SECRET-CONTENTS' not in text
            for word in page.get_text('words'):
                assert word[0]>=0 and word[1]>=0 and word[2]<=page.rect.width+1 and word[3]<=page.rect.height+1
            pix=page.get_pixmap(matrix=pymupdf.Matrix(1.5,1.5),alpha=False)
            rendered=output/f'{name}-page-{index+1}.png'; pix.save(rendered)
            image=Image.open(rendered).convert('RGB'); image.thumbnail((440,620))
            tile=Image.new('RGB',(480,670),'#e8e8e8'); tile.paste(image,((480-image.width)//2,30))
            ImageDraw.Draw(tile).text((15,645),f'{name} / page {index+1}',fill='black'); thumbnails.append(tile)
        report.append({'file':file.name,'pages':len(doc),'width_pt':doc[0].rect.width,'height_pt':doc[0].rect.height,
            'sha256':hashlib.sha256(file.read_bytes()).hexdigest(),'private_summary_excluded':True,'status':'PASS'})
sheet=Image.new('RGB',(480*3,670*((len(thumbnails)+2)//3)),'#d8d8d8')
for i,image in enumerate(thumbnails): sheet.paste(image,((i%3)*480,(i//3)*670))
sheet.save(output/'all-pages.png')
(output/'pdf-inspection.json').write_text(json.dumps(report,indent=2),encoding='utf-8')
print(json.dumps(report,indent=2))
