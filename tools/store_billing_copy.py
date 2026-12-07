"""Keep listing monetization disclosures aligned with implemented localized UI."""
import xml.etree.ElementTree as ET
from localization import ROOT


def billing_strings(locale):
    qualifiers = ['values-b+' + locale.replace('-', '+'), 'values-' + locale.split('-')[0], 'values']
    if locale == 'id-ID':
        qualifiers = ['values-in-rID', 'values-in']
    path = next(ROOT / 'app/src/main/res' / q / 'strings.xml' for q in qualifiers
                if (ROOT / 'app/src/main/res' / q / 'strings.xml').exists())
    return {e.attrib['name']: (e.text or '').replace("\\'", "'").replace('\\n', '\n')
            for e in ET.parse(path).getroot()}


def disclose_premium(fields, locale):
    strings = billing_strings(locale)
    offer = strings['billing_offer']
    quota = '٢٠' if locale == 'ar' else '20'
    disclosure = '\n\n'.join([offer, strings['billing_free'].replace('%1$s', quota),
                               strings['billing_features'], strings['billing_keep'],
                               strings['billing_network']])
    # Reapplying editorial changes must not duplicate the disclosure.
    base = fields['description_6'].split('\n\n' + offer)[0]
    fields['description_6'] = base + '\n\n' + disclosure
