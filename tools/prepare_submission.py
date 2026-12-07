"""Prepare reviewed-build listing fields and asset mappings; never contact Amazon.

Limits checked against Amazon's listing documentation on 6 December 2026.
Account-specific questions, legal declarations and publication stay unresolved.
"""
import hashlib,json,re
from pathlib import Path
from localization import ROOT,TARGETS

SOURCE='https://developer.amazon.com/docs/app-submission/add-store-listing-information'
GITHUB='https://github.com/lanray07/Moveventory'
PRIVACY_URL=GITHUB+'/blob/codex/smart-finder-qr-labels/PRIVACY.md'
SCENES=['dashboard','finder','label-preview','contents','rooms','tasks','trips','budget','quotes']

def listing_fields(draft):
    fields=draft['fields']
    result={'display_title':fields['title'].replace('–','-'),'short_description':fields['short_description'],
        'long_description':'\n\n'.join(fields[f'description_{i}'] for i in range(1,7)),
        'product_feature_bullets':[fields[f'headline_{i}'] for i in [2,3,4,6,8]],
        'keywords':', '.join(dict.fromkeys(fields[f'intent_{i}'] for i in range(1,6)))}
    if len(result['short_description'].encode('utf-8'))>2000:raise ValueError('Short description exceeds 2000 UTF-8 bytes')
    if len(result['long_description'])>4000:raise ValueError('Long description exceeds 4000 characters')
    strings=[v for v in result.values() if isinstance(v,str)]+result['product_feature_bullets']
    if any(not s.strip() or re.search(r'</?[A-Za-z][^>]*>',s) for s in strings):raise ValueError('Empty field or HTML markup')
    if '\n' in result['short_description']:raise ValueError('Short description must have no paragraph breaks')
    return result

def digest(path):return hashlib.sha256(path.read_bytes()).hexdigest()

def build(root=ROOT,targets=TARGETS):
    from PIL import Image
    out=root/'deliverables/store-assets/submission-fields';out.mkdir(parents=True,exist_ok=True)
    premium=json.loads((root/'deliverables/store-assets/screenshots/PREMIUM_CANDIDATE_MANIFEST.json').read_text(encoding='utf-8'))
    app=digest(root/'app/build/outputs/apk/debug/app-debug.apk')
    test=digest(root/'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk')
    icons=[]
    for size in [114,512]:
        path=root/f'deliverables/store-assets/icons/Moveventory-Amazon-{size}.png'
        with Image.open(path) as im:
            if im.size!=(size,size) or im.format!='PNG' or 'A' not in im.getbands():raise ValueError('Wrong icon format/dimensions')
        icons.append({'path':path.relative_to(root).as_posix(),'sha256':digest(path),'size':[size,size]})
    packets=[]
    for locale in targets:
        draft=json.loads((root/f'deliverables/store-assets/metadata/{locale}-draft.json').read_text(encoding='utf-8'))
        fields=listing_fields(draft);screens=[]
        for order,scene in enumerate(SCENES,1):
            matches=[r for r in premium if r['locale']==locale and r['scene']==scene]
            if len(matches)!=1:raise ValueError('Missing/duplicate premium scene: '+locale+':'+scene)
            row=matches[0]
            if row['source_apk_sha256']!=app or row['source_test_apk_sha256']!=test:raise ValueError('Stale capture build: '+locale)
            for key,hash_key in [('file','image_sha256'),('source_capture','source_sha256')]:
                if digest(root/row[key])!=row[hash_key]:raise ValueError('Asset hash mismatch: '+row[key])
            for key in ['file','source_capture']:
                with Image.open(root/row[key]) as im:
                    if im.size!=(1920,1200):raise ValueError('Incorrect tablet screenshot dimensions')
            screens.append({'order':order,'scene':scene,'headline':row['headline'],'premium_candidate':row['file'],
                'premium_sha256':row['image_sha256'],'native_alternative':row['source_capture'],'native_sha256':row['source_sha256']})
        packet={'locale':locale,'status':'PREPARED_OFFLINE','human_reviewed':False,'submission_approved':False,
            'store_locale_available':None,'listing_fields':fields,'icons':icons,'screenshots':screens,
            'source_apk_sha256':app,'source_test_apk_sha256':test,'limits_source':SOURCE,
            'recommended_category':'Productivity; confirm the actual console category',
            'github_urls':{'website':GITHUB,'support_website':GITHUB+'/issues','privacy_policy_url':PRIVACY_URL},
            'unresolved_fields':{'support_email':None,'pricing_and_sku':None,
                'distribution_countries':None,'content_rating_questionnaire':None,'user_data_privacy_questionnaire':None,'owner_signed_release':None},
            'asset_note':'Premium compositions are the preferred candidates for review. Captures use an explicit androidTest-only Premium fixture; they do not verify purchases. Use native alternatives when the actual field requires app-only images. Console acceptance and native-language review remain unverified.'}
        (out/f'{locale}.json').write_text(json.dumps(packet,ensure_ascii=False,indent=2)+'\n',encoding='utf-8',newline='\n');packets.append(packet)
    (out/'INDEX.json').write_text(json.dumps({'listing_candidates':len(packets),'console_actions_performed_by_generator':False,
        'manual_console_state':'See docs/SUBMISSION_WORKSHEET.md; not verified by this generator','submitted':False,
        'source_apk_sha256':app,'locales':[r['locale'] for r in packets],'account_locale_mapping':'UNVERIFIED'},indent=2)+'\n',encoding='utf-8',newline='\n')
    print(f'{len(packets)} listing packets prepared; exact build/image hashes and text limits pass. No console fields changed.')
    return packets

if __name__=='__main__':build()
