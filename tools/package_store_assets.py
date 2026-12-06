"""Prepare candidate native Fire assets. Never uploads or approves a store listing."""
import hashlib,json,zipfile
from pathlib import Path
import pymupdf
from PIL import Image
from localization import ROOT,TARGETS

out=ROOT/'deliverables/store-assets'
source=ROOT/'deliverables/validation/fire/screenshots'
scenes=['dashboard','finder','contents','label-preview','rooms','tasks','trips','budget','quotes']
manifest=[]
with zipfile.ZipFile(out/'Moveventory-Fire-listing-drafts.zip','w',zipfile.ZIP_DEFLATED) as archive:
    for locale in TARGETS:
        draft=json.loads((out/'metadata'/(locale+'-draft.json')).read_text(encoding='utf-8'))
        fields=draft['fields']; description='\n\n'.join(fields['description_'+str(n)] for n in range(1,7))
        assert len(fields['short_description'].encode('utf-8'))<=2000
        assert len(description)<=4000
        listing={'locale':locale,'status':'DRAFT_NOT_APPROVED','human_reviewed':False,'display_title':fields['title'],
            'short_description':fields['short_description'],'long_description':description,
            'product_feature_bullets':[fields['headline_'+str(n)] for n in [2,4,6,7,8]],
            'keyword_hypotheses':[fields['intent_'+str(n)] for n in range(1,6)]}
        archive.writestr(locale+'/listing-draft.json',json.dumps(listing,ensure_ascii=False,indent=2))
        for index,scene in enumerate(scenes,1):
            file=source/f'{locale}-worldwide-{scene}.png'
            with Image.open(file) as image: assert image.size==(1920,1200),(file,image.size)
            target=f'{locale}/{index:02}-{scene}.png'; archive.write(file,target)
            manifest.append({'locale':locale,'scene':scene,'archive_path':target,'source':file.relative_to(ROOT).as_posix(),
                'sha256':hashlib.sha256(file.read_bytes()).hexdigest(),'recommended_headline':fields['headline_'+str(index)],'human_reviewed':False})
    svg=(ROOT/'deliverables/brand-assets/icons/moveventory-master.svg').read_text(encoding='utf-8').replace(' rx="22"','')
    folder=out/'icons'; folder.mkdir(parents=True,exist_ok=True)
    (folder/'Moveventory-Amazon-square.svg').write_text(svg,encoding='utf-8')
    with pymupdf.open(stream=svg.encode('utf-8'),filetype='svg') as document:
        for size in [114,512]:
            path=folder/f'Moveventory-Amazon-{size}.png'
            document[0].get_pixmap(matrix=pymupdf.Matrix(size/document[0].rect.width,size/document[0].rect.height),alpha=True).save(path)
            with Image.open(path) as image: assert image.size==(size,size)
            archive.write(path,'icons/'+path.name)
    archive.writestr('REVIEW_REQUIRED.txt','Draft native Fire screenshots and machine-drafted listing copy. Not approved for submission. Native-language, privacy, commercial, functionality and account-specific checks remain required. Headlines are recommendations, not painted over screenshots.\n')
    archive.writestr('MANIFEST.json',json.dumps(manifest,ensure_ascii=False,indent=2)+'\n')
(out/'screenshots'/'FIRE_CANDIDATE_MANIFEST.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding='utf-8')
print(f'Packaged {len(manifest)} real Fire screenshots, 22 candidate listings and two icon sizes. Review required.')
