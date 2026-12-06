"""Render every page of report PDFs produced on Android; verify pagination/text."""
import argparse,json
from pathlib import Path
import pymupdf
from PIL import Image,ImageDraw

parser=argparse.ArgumentParser(); parser.add_argument('folder',type=Path); args=parser.parse_args()
out=args.folder/'rendered'; out.mkdir(parents=True,exist_ok=True)
results=[]; tiles=[]
for file in sorted(args.folder.glob('*.pdf')):
    with pymupdf.open(file) as document:
        text=''
        for index,page in enumerate(document):
            assert (page.rect.width,page.rect.height)==(595,842)
            text+=page.get_text()
            for word in page.get_text('words'):
                assert word[0]>=30 and word[1]>=30 and word[2]<=566 and word[3]<=820,(file.name,index,word)
            image=page.get_pixmap(matrix=pymupdf.Matrix(1.5,1.5),alpha=False)
            path=out/(file.stem+'-'+str(index+1)+'.png'); image.save(path)
            thumbnail=Image.open(path).convert('RGB'); thumbnail.thumbnail((300,424))
            tile=Image.new('RGB',(320,460),'#eeeeee'); tile.paste(thumbnail,(10,8)); ImageDraw.Draw(tile).text((10,438),file.stem+' / '+str(index+1),fill='black'); tiles.append(tile)
        for n in range(1,81): assert text.count(f'KIT-{n:03}')==1,(n,text.count(f'KIT-{n:03}'))
        assert 'PRIVATE_SECRET' not in text
        results.append({'file':file.name,'pages':len(document),'unique_inventory_rows':80,'bounds':'PASS','status':'PASS'})
assert results,'No Android-generated report PDFs found'
sheet=Image.new('RGB',(320*4,460*((len(tiles)+3)//4)),'#dddddd')
for index,tile in enumerate(tiles): sheet.paste(tile,((index%4)*320,(index//4)*460))
sheet.save(out/'all-report-pages.png')
(out/'inspection.json').write_text(json.dumps(results,indent=2),encoding='utf-8')
print(json.dumps(results,indent=2))
