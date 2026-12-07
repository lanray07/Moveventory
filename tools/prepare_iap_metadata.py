"""Generate localized IAP copy from the actual billing interface. Never submits."""
import json
from pathlib import Path
import xml.etree.ElementTree as ET
from localization import ROOT, TARGETS

def main():
    folder = ROOT / 'deliverables/store-assets/iap'; folder.mkdir(parents=True, exist_ok=True)
    result = {}
    for locale in TARGETS:
        qualifiers = ['values-b+'+locale.replace('-', '+'), 'values-'+locale.split('-')[0], 'values']
        if locale == 'id-ID': qualifiers = ['values-in-rID', 'values-in']
        if locale == 'ar': qualifiers = ['values-ar']
        path = next(ROOT/'app/src/main/res'/q/'strings.xml' for q in qualifiers if (ROOT/'app/src/main/res'/q/'strings.xml').exists())
        strings = {e.attrib['name']:(e.text or '').replace("\\'", "'") for e in ET.parse(path).getroot()}
        description = '\n\n'.join(strings[k] for k in ['billing_offer','billing_features','billing_keep','billing_network'])
        assert len(description) <= 1200
        result[locale] = {'title':'Moveventory Premium', 'description':description, 'sku':'moveventory_premium_lifetime',
                          'type':'ENTITLED', 'human_reviewed':False, 'source':'Localized implemented billing interface'}
    (folder/'localized-product-copy.json').write_text(json.dumps(result, ensure_ascii=False, indent=2)+'\n', encoding='utf-8', newline='\n')
    print(f'{len(result)} localized IAP copy candidates generated; native review outstanding.')
if __name__ == '__main__': main()
