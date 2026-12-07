"""Apply public copy edits without loading a translation model or using credentials.

Existing translation drafts are retained; only explicit overrides change. OpenCC
is needed for Traditional Chinese. No household data is read or translated.
"""
import json,xml.etree.ElementTree as ET
from localization import ROOT,TARGETS,write_android
from store_billing_copy import disclose_premium

def apply():
    editorial=json.loads((ROOT/'tools/string-editorial.json').read_text(encoding='utf-8'))
    for folder in (ROOT/'app/src/main/res').glob('values*'):
        file=folder/'strings.xml'
        if not file.exists(): continue
        qualifier=folder.name.removeprefix('values-')
        parts=qualifier.split('+')
        lang='en' if folder.name=='values' else (parts[1] if qualifier.startswith('b+') else qualifier.split('-')[0])
        if lang=='in': lang='id'
        locale='-'.join(parts[1:]) if qualifier.startswith('b+') else lang
        values={e.attrib['name']:(e.text or '').replace("\\'","'").replace('\\n','\n').replace('\\t','\t') for e in ET.parse(file).getroot()}
        values.update(editorial.get(lang,{}));values.update(editorial.get(locale,{}))
        if locale=='zh-Hant':
            from opencc import OpenCC
            convert=OpenCC('s2t').convert;values={k:convert(v) for k,v in values.items()}
        write_android('' if folder.name=='values' else qualifier,values)
    store=json.loads((ROOT/'tools/store-editorial.json').read_text(encoding='utf-8'));headlines={}
    for locale in TARGETS:
        file=ROOT/'deliverables/store-assets/metadata'/f'{locale}-draft.json'
        draft=json.loads(file.read_text(encoding='utf-8'));draft['fields'].update(store[locale]);draft['human_reviewed']=False
        disclose_premium(draft['fields'], locale)
        file.write_text(json.dumps(draft,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
        headlines[locale]=[draft['fields'][f'headline_{i}'] for i in range(1,10)]
    (ROOT/'app/src/androidTest/assets/store-headlines.json').write_text(json.dumps(headlines,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    print('Applied resource/listing editorial overrides and synchronized native captions. Human review remains outstanding.')

if __name__=='__main__':apply()
