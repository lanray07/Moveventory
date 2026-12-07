"""Package native-rendered compositions with traceability to genuine app captures.

Does not upload images or approve a store listing. Native-only alternatives remain
available when a submission field calls for uncomposed application screenshots.
"""
import hashlib,json,zipfile
from pathlib import Path
from PIL import Image,ImageOps,ImageDraw,ImageStat
from localization import ROOT,TARGETS

scenes=['dashboard','finder','contents','label-preview','rooms','tasks','trips','budget','quotes']
out=ROOT/'deliverables/store-assets'
source=ROOT/'deliverables/validation/fire/premium-screenshots'
raw=ROOT/'deliverables/validation/fire/screenshots'
manifest=[]
apk=ROOT/'app/build/outputs/apk/debug/app-debug.apk'
apk_hash=hashlib.sha256(apk.read_bytes()).hexdigest()
test_apk_hash=hashlib.sha256((ROOT/'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk').read_bytes()).hexdigest()
review=out/'premium-review'; review.mkdir(parents=True,exist_ok=True)
with zipfile.ZipFile(out/'Moveventory-Premium-Screenshot-Candidates.zip','w',zipfile.ZIP_DEFLATED) as archive:
    for locale in TARGETS:
        draft=json.loads((out/'metadata'/(locale+'-draft.json')).read_text(encoding='utf-8'))
        sheet=Image.new('RGB',(1280,240*((len(scenes)+3)//4)),'#e5e5e5'); draw=ImageDraw.Draw(sheet)
        for index,scene in enumerate(scenes):
            image_path=source/f'{locale}-{scene}.png'; native=raw/f'{locale}-worldwide-{scene}.png'
            assert native.is_file()
            with Image.open(image_path) as image:
                assert image.size==(1920,1200),(image_path,image.size)
                assert image.getpixel((0,0))[:3]==(23,56,74)
                assert max(ImageStat.Stat(image.crop((80,88,1840,210))).var)>20,(image_path,'missing headline')
                # Produce opaque RGB files for upload-tool compatibility.
                rgb=image.convert('RGB'); rgb.save(image_path)
                thumb=ImageOps.contain(rgb,(310,210)); x=index%4*320; y=index//4*240
                sheet.paste(thumb,(x+(320-thumb.width)//2,y)); draw.text((x+6,y+216),scene,fill='black')
            target=f'{locale}/{index+1:02}-{scene}.png'; archive.write(image_path,target)
            manifest.append({'locale':locale,'scene':scene,'archive_path':target,'file':image_path.relative_to(ROOT).as_posix(),
                'image_sha256':hashlib.sha256(image_path.read_bytes()).hexdigest(),'source_capture':native.relative_to(ROOT).as_posix(),
                'source_sha256':hashlib.sha256(native.read_bytes()).hexdigest(),'source_apk_sha256':apk_hash,
                'source_test_apk_sha256':test_apk_hash,
                'premium_access_source':'Explicit androidTest-only feature fixture; not purchasing evidence',
                'headline':draft['fields']['headline_'+str(index+1)],'renderer':'Android Canvas + StaticLayout; system chrome cropped; app pixels preserved',
                'source_crop':json.loads(image_path.with_suffix('.json').read_text(encoding='utf-8')),
                'dimensions':[1920,1200],'native_language_reviewed':False,'submission_approved':False})
        sheet.save(review/f'{locale}-eight-premium-screens.png')
    archive.writestr('REVIEW_REQUIRED.txt',f'{len(manifest)} composed screenshot candidates rendered from genuine localized app captures. Native Android fonts render complex scripts and RTL. No pricing offers, reviews, ratings or purchase availability claims are added. Native-language, visual and account-specific submission review remains required. Keep the native-only pack available for screenshot fields that require app-only images. No app or listing is submitted by this tool.\n')
    archive.writestr('MANIFEST.json',json.dumps(manifest,ensure_ascii=False,indent=2)+'\n')
(out/'screenshots/PREMIUM_CANDIDATE_MANIFEST.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
print(f'Packaged {len(manifest)} premium screenshot candidates with native-capture and APK hashes.')
