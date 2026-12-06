"""Check the real native capture matrix and create visual review sheets."""
import argparse,json
from pathlib import Path
from PIL import Image,ImageOps,ImageDraw,ImageStat
from localization import TARGETS

parser=argparse.ArgumentParser(); parser.add_argument('folder',type=Path); args=parser.parse_args()
screens=['dashboard','finder','contents','label-preview','rooms','tasks','trips','budget','quotes']
out=args.folder/'review'; out.mkdir(parents=True,exist_ok=True)
report=[]
for locale in TARGETS:
    sheet=Image.new('RGB',(1280,240*((len(screens)+3)//4)),'#e5e5e5'); draw=ImageDraw.Draw(sheet)
    for index,screen in enumerate(screens):
        file=args.folder/f'{locale}-worldwide-{screen}.png'
        with Image.open(file) as source:
            image=source.convert('RGB')
            assert image.size in [(1920,1200),(1080,1920)],(file,image.size)
            assert max(ImageStat.Stat(image.resize((128,128))).var)>100,(file,'blank capture')
            thumbnail=ImageOps.contain(image,(310,210)); x=(index%4)*320; y=(index//4)*240
            sheet.paste(thumbnail,(x+(320-thumbnail.width)//2,y)); draw.text((x+6,y+216),screen,fill='black')
            report.append({'locale':locale,'screen':screen,'width':image.width,'height':image.height,'file':file.name,'technical_status':'PASS','human_reviewed':False})
    sheet.save(out/(locale+'-eight-screens.png'))
(out/'capture-matrix.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
print(f'{len(report)} nonblank native captures; {len(TARGETS)} locales; {len(screens)} screens each. Linguistic/store approval outstanding.')
