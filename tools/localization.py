"""Generate Android resources, validate placeholders, or translate via configured DeepL.

Only interface strings are sent to a provider. No household records are read.
Run python tools/localization.py --validate to inspect coverage without credentials.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import urllib.request
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
SOURCE = json.loads((ROOT / 'tools/source-strings.json').read_text(encoding='utf-8'))
TARGETS = ['en-GB','en-US','en-AU','es-ES','es-419','fr-FR','fr-CA','de-DE','it-IT','pt-BR','pt-PT','nl-NL','pl-PL','sv-SE','ja-JP','hi-IN','ar','tr-TR','id-ID','ko-KR','zh-Hans','zh-Hant']
PLACEHOLDER = re.compile(r'%\d+\$[dsf]')

def write_android(language, translations):
    folder = ROOT / 'app/src/main/res' / ('values-' + language if language else 'values')
    folder.mkdir(parents=True, exist_ok=True)
    tree = ET.Element('resources')
    for key, value in translations.items():
        if key not in SOURCE:
            raise ValueError('Unknown key ' + key)
        if sorted(PLACEHOLDER.findall(value)) != sorted(PLACEHOLDER.findall(SOURCE[key])):
            raise ValueError('Placeholder mismatch ' + language + ':' + key)
        for literal in ['YYYY-MM-DD','HH:mm']:
            if literal in SOURCE[key] and literal not in value: value+=' ('+literal+')'
        attributes = {'name':key}
        if '%' in value and not PLACEHOLDER.search(value): attributes['formatted'] = 'false'
        ET.SubElement(tree,'string',**attributes).text = value.replace("'", "\\'").replace('\n','\\n').replace('\t','\\t')
    ET.indent(tree)
    ET.ElementTree(tree).write(folder/'strings.xml',encoding='utf-8',xml_declaration=True)

def generate():
    languages = ['fr','es','de','ar']
    values = {lang: {} for lang in languages}
    for line in (ROOT/'tools/translations.txt').read_text(encoding='utf-8-sig').splitlines():
        if not line or line.startswith('#'): continue
        key, *translations = line.split('|')
        if len(translations) != len(languages): raise ValueError(key)
        for lang, value in zip(languages,translations): values[lang][key] = value
    for lang, translations in values.items(): write_android(lang,translations)

def translate(locale):
    token = os.environ.get('DEEPL_AUTH_KEY')
    if not token: raise SystemExit('BLOCKED: configure DEEPL_AUTH_KEY in the development environment; no provider request was made.')
    code = {'pt-PT':'PT-PT','pt-BR':'PT-BR','zh-Hans':'ZH-HANS','zh-Hant':'ZH-HANT'}.get(locale,locale.split('-')[0].upper())
    cache_dir = ROOT/'deliverables/localization/cache'; cache_dir.mkdir(parents=True,exist_ok=True)
    translated = {}
    for key, value in SOURCE.items():
        digest = hashlib.sha256((locale+'\0'+value).encode()).hexdigest()
        file = cache_dir/(digest+'.json')
        if file.exists(): result = json.loads(file.read_text(encoding='utf-8'))['value']
        else:
            protected = PLACEHOLDER.sub(lambda m: '<x>'+m.group()+'</x>',value)
            payload = json.dumps({'text':[protected],'source_lang':'EN','target_lang':code,'tag_handling':'xml','ignore_tags':['x']}).encode()
            request = urllib.request.Request(os.environ.get('DEEPL_API_URL','https://api-free.deepl.com/v2/translate'),payload,
                {'Authorization':'DeepL-Auth-Key '+token,'Content-Type':'application/json'})
            with urllib.request.urlopen(request,timeout=45) as response: result = json.load(response)['translations'][0]['text']
            result = result.replace('<x>','').replace('</x>','')
            if sorted(PLACEHOLDER.findall(result)) != sorted(PLACEHOLDER.findall(value)): raise ValueError(key)
            file.write_text(json.dumps({'value':result,'human_reviewed':False},ensure_ascii=False),encoding='utf-8')
        translated[key] = result
    write_android('b+'+locale.replace('-','+'),translated)

def validate_status_labels(translations,locale):
    import unicodedata
    groups={}
    for key,value in translations.items():
        if not re.fullmatch(r'status_[A-Z_]+',key): continue
        text=''.join(c for c in unicodedata.normalize('NFKD',value) if not unicodedata.category(c).startswith('M')).lower()
        text=re.sub(r'[\W_]+',' ',text).strip()
        if text in groups: raise ValueError('Indistinguishable status labels: '+locale+': '+groups[text]+' / '+key)
        groups[text]=key
    return len(groups)

def validate():
    editorial=json.loads((ROOT/'tools/plural-editorial.json').read_text(encoding='utf-8'))
    plural_source = {e.attrib['name']: e for e in ET.parse(ROOT/'app/src/main/res/values/plurals.xml').getroot()}
    for file in (ROOT/'app/src/main/res').glob('values*/plurals.xml'):
        for plural in ET.parse(file).getroot():
            quantities = {e.attrib['quantity'] for e in plural}
            qualifier=file.parent.name.removeprefix('values-')
            lang='en' if file.parent.name=='values' else (qualifier.split('+')[1] if qualifier.startswith('b+') else qualifier.split('-')[0])
            if lang=='in': lang='id'
            expected=set(editorial.get(lang,{}).get(plural.attrib['name'],{'other':''}))
            if not expected.issubset(quantities): raise ValueError(str(file)+': missing required plural quantities '+str(expected-quantities))
            if 'other' not in quantities: raise ValueError(str(file)+': missing other plural')
            if file.parent.name == 'values-ar' and quantities != {'zero','one','two','few','many','other'}: raise ValueError('Arabic plural coverage')
            for item in plural:
                if sorted(PLACEHOLDER.findall(item.text or '')) != ['%1$d']: raise ValueError(str(file)+': plural placeholders')
    report = []
    for locale in TARGETS:
        candidates = ['values-b+'+locale.replace('-','+'),'values-'+locale.split('-')[0]]
        if locale=='id-ID': candidates=['values-in-rID','values-in']
        if locale.startswith('en') and not (ROOT/'app/src/main/res'/candidates[0]/'strings.xml').exists(): translations = SOURCE
        else:
            file = next((ROOT/'app/src/main/res'/c/'strings.xml' for c in candidates if (ROOT/'app/src/main/res'/c/'strings.xml').exists()),None)
            elements=list(ET.parse(file).getroot()) if file else []
            translations = {e.attrib['name']:e.text or '' for e in elements}
            if len(elements)!=len(translations): raise ValueError('Duplicate translation keys: '+locale)
        missing = sorted(set(SOURCE)-set(translations))
        empty=[key for key,value in translations.items() if not value.strip()]
        if empty: raise ValueError('Empty translations: '+locale+': '+str(empty))
        status_count=validate_status_labels(translations,locale)
        errors = [k for k,v in translations.items() if k in SOURCE and sorted(PLACEHOLDER.findall(v)) != sorted(PLACEHOLDER.findall(SOURCE[k]))]
        plural_file=next((ROOT/'app/src/main/res'/c/'plurals.xml' for c in candidates if (ROOT/'app/src/main/res'/c/'plurals.xml').exists()),None)
        plural_missing=[] if locale.startswith('en') else sorted(set(plural_source)-({e.attrib['name'] for e in ET.parse(plural_file).getroot()} if plural_file else set()))
        report.append({'locale':locale,'translated':len(SOURCE)-len(missing),'total':len(SOURCE),'missing':missing,'placeholder_errors':errors,'missing_plurals':plural_missing,
            'distinct_status_labels':status_count,'human_reviewed':False,'status':'PASS' if not missing and not errors and not plural_missing else 'BLOCKED'})
    folder = ROOT/'deliverables/localization/validation'; folder.mkdir(parents=True,exist_ok=True)
    (folder/'coverage.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    print('\n'.join(f"{r['locale']}: {r['translated']}/{r['total']} strings, {len(r['placeholder_errors'])} placeholder errors; {r['status']}; human review outstanding" for r in report))
    if any(r['status']!='PASS' for r in report): raise SystemExit(1)

if __name__ == '__main__':
    parser=argparse.ArgumentParser(); parser.add_argument('--generate',action='store_true'); parser.add_argument('--translate',choices=TARGETS); parser.add_argument('--validate',action='store_true'); args=parser.parse_args()
    if args.generate: generate()
    if args.translate: translate(args.translate)
    validate()
