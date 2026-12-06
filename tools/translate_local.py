"""Reproducible offline machine drafts. Never marks translations human reviewed.

Run prepare_translation_model.py first. Only public interface copy is processed.
Regional variants inherit a language draft; regional editorial review is required.
"""
import hashlib
import json
from pathlib import Path
import re
import xml.etree.ElementTree as ET
import ctranslate2
import sentencepiece as sp
from localization import SOURCE, TARGETS, ROOT, write_android, PLACEHOLDER

model=ROOT/'tmp/models/m2m100'
tokenizer=sp.SentencePieceProcessor(model_file=str(model/'sentencepiece.bpe.model'))
translator=ctranslate2.Translator(str(model),device='cpu',compute_type='int8',intra_threads=3,inter_threads=1)
cache_path=ROOT/'tools/localization-drafts.json'
cache=json.loads(cache_path.read_text(encoding='utf-8')) if cache_path.exists() else {}
manual={lang:{} for lang in ['fr','es','de','ar']}
for line in (ROOT/'tools/translations.txt').read_text(encoding='utf-8-sig').splitlines():
    if not line or line.startswith('#'): continue
    key,*values=line.split('|')
    for lang,value in zip(manual,values): manual[lang][key]=value

def batch(texts,lang):
    results=translator.translate_batch([['__en__']+tokenizer.encode(t,out_type=str)+['</s>'] for t in texts],
        target_prefix=[['__'+lang+'__'] for _ in texts],beam_size=2,max_batch_size=16,max_decoding_length=256)
    return [tokenizer.decode([x for x in r.hypotheses[0] if not x.startswith('__') and x not in ['</s>','<s>','<pad>']]) for r in results]

def drafts(strings,lang):
    out={}; pending=[]
    for key,source in strings.items():
        digest=hashlib.sha256((lang+'\0'+source).encode()).hexdigest()
        if digest in cache: out[key]=cache[digest]; continue
        # Translate each literal span independently to guarantee exact placeholders.
        # This can affect grammar; all such rows remain machine drafts.
        spans=re.split('('+PLACEHOLDER.pattern+')',source)
        pending.append((key,digest,spans))
    texts=list(dict.fromkeys(span for _,_,spans in pending for span in spans if span.strip() and not PLACEHOLDER.fullmatch(span)))
    mapping={}
    for offset in range(0,len(texts),16):
        chunk=texts[offset:offset+16]
        for src,target in zip(chunk,batch([x.strip() for x in chunk],lang)):
            mapping[src]=(' ' if src.startswith(' ') else '')+target+(' ' if src.endswith(' ') else '')
    for key,digest,spans in pending:
        value=''.join(mapping.get(span,span) for span in spans)
        out[key]=value; cache[digest]=value
    cache_path.write_text(json.dumps(cache,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    return out

def generate_resources():
    write_android('',SOURCE)
    us={key:value.replace('colour','color').replace('Colour','Color').replace('organis','organiz').replace('centre','center').replace('Centre','Center').replace('labelling','labeling').replace('labelled','labeled').replace('cancelled','canceled') for key,value in SOURCE.items()}
    write_android('b+en+US',us)
    ET.ElementTree(ET.parse(ROOT/'app/src/main/res/values/plurals.xml').getroot()).write(ROOT/'app/src/main/res/values-b+en+US/plurals.xml',encoding='utf-8',xml_declaration=True)
    families={}
    base_written=set()
    base_plural_written=set()
    glossary=json.loads((ROOT/'tools/localization-glossary.json').read_text(encoding='utf-8'))
    editorial_strings=json.loads((ROOT/'tools/string-editorial.json').read_text(encoding='utf-8'))
    glossary_keys=['dashboard','boxes','rooms','tasks','more','finder','finder_hint','save','cancel']
    for locale in TARGETS:
        if locale.startswith('en'): continue
        lang=locale.split('-')[0]
        if lang not in families:
            existing=manual.get(lang,{}) | editorial_strings.get(lang,{})
            families[lang]=existing|drafts({k:v for k,v in SOURCE.items() if k not in existing},lang)
            print(lang+': '+str(len(families[lang]))+' string drafts',flush=True)
        translated=families[lang].copy()
        translated.update(editorial_strings.get(locale,{}))
        if lang in glossary: translated.update(zip(glossary_keys,glossary[lang]))
        translated['app_name']=SOURCE['app_name']
        if locale=='pt-PT': translated.update({'dashboard':'A sua mudança','rooms':'Divisões','finder_hint':'Procure objetos, caixas, divisões ou etiquetas','save':'Guardar'})
        if lang not in base_written:
            # Android versions using legacy ISO codes resolve Indonesian through "in".
            write_android('in' if lang=='id' else lang,translated)
            base_written.add(lang)
        convert=lambda v:v
        if locale=='zh-Hant':
            from opencc import OpenCC
            convert=OpenCC('s2t').convert
        qualifier={'ar':'ar','id-ID':'in-rID'}.get(locale,'b+'+locale.replace('-','+'))
        write_android(qualifier,{k:convert(v) for k,v in translated.items()})
        manual_plural=ROOT/'app/src/main/res'/('values-'+lang)/'plurals.xml'
        if lang in manual and manual_plural.exists():
            ET.ElementTree(ET.parse(manual_plural).getroot()).write(ROOT/'app/src/main/res'/('values-'+qualifier)/'plurals.xml',encoding='utf-8',xml_declaration=True)
            continue
        original=ET.parse(ROOT/'app/src/main/res/values/plurals.xml').getroot()
        plural_strings={p.attrib['name']+'_'+i.attrib['quantity']:i.text or '' for p in original for i in p}
        values=drafts(plural_strings,lang)
        root=ET.Element('resources')
        categories={'ar':['zero','one','two','few','many','other'],'pl':['one','few','many','other'],'fr':['one','many','other'],'pt':['one','many','other'],
            'es':['one','many','other'],'it':['one','many','other'],'ja':['other'],'ko':['other'],'zh':['other'],'id':['other'],'tr':['one','other']}.get(lang,['one','other'])
        for plural in original:
            entry=ET.SubElement(root,'plurals',name=plural.attrib['name'])
            for category in categories:
                source_category=category if any(i.attrib['quantity']==category for i in plural) else 'other'
                value=values[plural.attrib['name']+'_'+source_category]
                ET.SubElement(entry,'item',quantity=category).text=convert(value).replace("'","\\'")
        ET.indent(root)
        ET.ElementTree(root).write(ROOT/'app/src/main/res'/('values-'+qualifier)/'plurals.xml',encoding='utf-8',xml_declaration=True)
        if lang not in base_plural_written:
            ET.ElementTree(root).write(ROOT/'app/src/main/res'/('values-'+('in' if lang=='id' else lang))/'plurals.xml',encoding='utf-8',xml_declaration=True)
            base_plural_written.add(lang)
    # Whole-sentence plural copy avoids the duplicated/reordered fragments produced
    # when a translation engine sees each side of a placeholder independently.
    editorial=json.loads((ROOT/'tools/plural-editorial.json').read_text(encoding='utf-8'))
    for folder in (ROOT/'app/src/main/res').glob('values*'):
        if not (folder/'plurals.xml').exists(): continue
        qualifier=folder.name.removeprefix('values-')
        lang='en' if folder.name=='values' else (qualifier.split('+')[1] if qualifier.startswith('b+') else qualifier.split('-')[0])
        if lang=='in': lang='id'
        if lang not in editorial: continue
        root=ET.Element('resources')
        convert=lambda value:value
        if 'Hant' in qualifier:
            from opencc import OpenCC
            convert=OpenCC('s2t').convert
        for key,quantities in editorial[lang].items():
            entry=ET.SubElement(root,'plurals',name=key)
            for quantity,value in quantities.items():
                if qualifier=='b+pt+PT': value=value.replace('registrada','registada').replace('registradas','registadas')
                ET.SubElement(entry,'item',quantity=quantity).text=convert(value).replace("'","\\'")
        ET.indent(root)
        ET.ElementTree(root).write(folder/'plurals.xml',encoding='utf-8',xml_declaration=True)
    print('Machine drafts generated; native-language review remains required.',flush=True)


if __name__=="__main__":
    generate_resources()
