import json
from pathlib import Path
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[1]
source=json.loads((root/'tools/source-strings.json').read_text(encoding='utf-8'))
r=ET.Element('resources')
for key,value in source.items():
    attributes={'name':key}
    if '%' in value and not __import__('re').search(r'%\d+\$[dsf]',value): attributes['formatted']='false'
    ET.SubElement(r,'string',**attributes).text=value.replace("'", "\\'")
ET.indent(r)
ET.ElementTree(r).write(root/'app/src/main/res/values/strings.xml',encoding='utf-8',xml_declaration=True)
