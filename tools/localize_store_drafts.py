"""Draft candidate listing copy locally. Does not submit or approve any listing."""
import json,re
from pathlib import Path
from translate_local import drafts, TARGETS, ROOT
from store_billing_copy import disclose_premium

source={
 'title':'Moveventory – Moving Box Inventory',
 'short_description':'Find recorded belongings, track your moving boxes, and print private QR labels.',
 'description_1':'Pack with a plan. Moveventory keeps a local record of your moving boxes and belongings, without a mandatory account.',
 'description_2':'Search item names, descriptions, categories, tags, rooms and box codes. Find the recorded box and its last saved location. Similar belongings in different boxes stay separate in search results.',
 'description_3':'Print readable labels with box codes, names, destination rooms and handling flags. Export PDF batches or individual PNG labels. Contents are excluded by default. QR codes contain random identifiers, and another device needs a restored database to resolve them.',
 'description_4':'Keep moving tasks, rooms, trips, storage, actual expenses and company quotations together. Record loading and delivery confirmations for each expected box. Record quotation payments and refunds without counting a deposit twice.',
 'description_5':'Export moving reports and inventories. Choose which private details to include. Exported reports are not encrypted. Photos and documents are encrypted on the device and included in password-protected backups.',
 'description_6':'Moveventory records what you enter. It does not physically locate boxes or provide live vehicle tracking. Voice search and spoken readout depend on compatible device services and languages. Printing depends on compatible Android services and your printer.',
 'headline_1':'Prepare for moving day',
 'headline_2':'Find the right box faster',
 'headline_3':'Know what is inside',
 'headline_4':'Print private QR labels',
 'headline_5':'Pack one room at a time',
 'headline_6':'Keep moving tasks together',
 'headline_7':'Check each box as it arrives',
 'headline_8':'Record costs and compare quotes',
 'headline_9':'Compare recorded quotations',
 'intent_1':'moving box inventory','intent_2':'packing tracker','intent_3':'find box contents','intent_4':'moving checklist','intent_5':'printable QR box labels'
}
cache={}
folder=ROOT/'deliverables/store-assets/metadata'; folder.mkdir(parents=True,exist_ok=True)
for locale in TARGETS:
    lang=locale.split('-')[0]
    if lang=='en': values=source.copy()
    else:
        if lang not in cache:
            # Preserve brand/format identifiers by translating only surrounding spans.
            spans={}; parts={}
            for key,value in source.items():
                parts[key]=re.split(r'(Moveventory|\bQR\b|\bPDF\b|\bPNG\b)',value)
                for index,part in enumerate(parts[key]):
                    if part.strip() and part not in ['Moveventory','QR','PDF','PNG']: spans[key+'_'+str(index)]=part
            translated=drafts(spans,lang)
            cache[lang]={key:''.join(translated.get(key+'_'+str(index),part) for index,part in enumerate(parts[key])) for key in source}
        values=cache[lang].copy()
        if locale=='zh-Hant':
            from opencc import OpenCC
            convert=OpenCC('s2t').convert; values={key:convert(value) for key,value in values.items()}
    editorial=json.loads((ROOT/'tools/store-editorial.json').read_text(encoding='utf-8'))
    values.update(editorial.get(locale,{}))
    disclose_premium(values, locale)
    payload={'locale':locale,'status':'DRAFT_NOT_APPROVED','human_reviewed':False,
        'validation':'Functional copy only. Native-language review, commercial approval and current account-specific metadata requirements remain outstanding. Search intents are hypotheses, not measured keyword volumes.',
        'fields':values}
    (folder/(locale+'-draft.json')).write_text(json.dumps(payload,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    print(locale+': candidate metadata draft',flush=True)

# Keep native screenshot captions synchronized with the exact listing drafts.
headlines={}
for locale in TARGETS:
    fields=json.loads((folder/(locale+'-draft.json')).read_text(encoding='utf-8'))['fields']
    headlines[locale]=[fields['headline_'+str(index)] for index in range(1,10)]
(ROOT/'app/src/androidTest/assets/store-headlines.json').write_text(json.dumps(headlines,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
