"""Check edited moving-quote terminology and native-caption synchronization.

These checks catch known regressions; they do not certify language quality.
No model, service, account or credentials are required.
"""
import json,re
import xml.etree.ElementTree as ET
from pathlib import Path
from localization import ROOT,TARGETS

BAD_TERMS={'de':r'\bZitat(?:e|en)?\b','fr':r'\bcitations?\b','es':r'\bcitas?\b','it':r'\bcitazion[ei]\b',
    'pt':r'\bcitaç(?:ão|ões)\b','nl':r'\bcita(?:at|ten)\b','pl':r'\bcytat\w*','sv':r'\bcitat\w*',
    'ja':'引用','hi':'उद्धरण','ar':'اقتباس','tr':r'\balıntı\w*','id':r'\bkutipan\b','ko':'인용','zh':'引用'}

def validate_store_copy(root=ROOT,targets=TARGETS,check_interface=False):
    editorial=json.loads((root/'tools/store-editorial.json').read_text(encoding='utf-8'))
    native=json.loads((root/'app/src/androidTest/assets/store-headlines.json').read_text(encoding='utf-8'))
    interface=json.loads((root/'tools/string-editorial.json').read_text(encoding='utf-8')) if check_interface else {}
    report=[]
    for locale in targets:
        draft=json.loads((root/'deliverables/store-assets/metadata'/f'{locale}-draft.json').read_text(encoding='utf-8'))
        fields=draft['fields'];headlines=[fields[f'headline_{i}'] for i in range(1,10)]
        if any(not value.strip() for value in headlines) or any(len(value)>180 for value in headlines): raise ValueError('Empty or oversized caption: '+locale)
        if [editorial[locale][f'headline_{i}'] for i in range(1,10)]!=headlines: raise ValueError('Editorial caption mismatch: '+locale)
        if native.get(locale)!=headlines: raise ValueError('Native caption mismatch: '+locale)
        if 'QR' not in headlines[3]: raise ValueError('Missing QR feature caption: '+locale)
        pattern=BAD_TERMS.get(locale.split('-')[0])
        if pattern and any(re.search(pattern,value,re.I) for value in headlines+[fields['description_4']]): raise ValueError('Citation/quotation terminology regression: '+locale)
        if check_interface:
            qualifier={'ar':'ar','id-ID':'in-rID'}.get(locale,'b+'+locale.replace('-','+'))
            file=root/'app/src/main/res'/('values-'+qualifier)/'strings.xml'
            if not file.exists() and locale.startswith('en'): file=root/'app/src/main/res/values/strings.xml'
            values={e.attrib['name']:(e.text or '').replace("\\'","'").replace('\\n','\n') for e in ET.parse(file).getroot()}
            if pattern and any(re.search(pattern,values[key],re.I) for key in ['quotes','quote_note','enquiry_template']): raise ValueError('Interface quotation terminology regression: '+locale)
            if locale!='zh-Hant' and not locale.startswith('en'):
                expected=interface[locale.split('-')[0]] | interface.get(locale,{})
                for key in ['enquiry_template','assistant_local_note','storage_arrival_note','retrieval_note',
                            'fragile','open_first','outstanding','sort_relevance','finder_note','transcript','label_fragile','label_open_first']:
                    if values[key]!=expected[key]: raise ValueError('Interface editorial mismatch: '+locale+':'+key)
        if draft.get('human_reviewed') is not False: raise ValueError('Unapproved human-review claim: '+locale)
        report.append({'locale':locale,'captions':9,'native_caption_sync':'PASS','known_terminology_regressions':'PASS','interface_editorial_sync':'PASS' if check_interface else 'NOT_CHECKED','human_reviewed':False})
    return report

if __name__=='__main__':
    result=validate_store_copy(check_interface=True);out=ROOT/'deliverables/localization/validation/store-copy.json'
    out.write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    print(f'{len(result)} edited caption sets passed synchronization and known-terminology checks. Native-language approval remains outstanding.')
