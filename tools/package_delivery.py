"""Copy verified local artifacts and produce a hash manifest. Does not build or publish."""
import csv
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import xml.etree.ElementTree as ET
from localization import TARGETS

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'deliverables'
parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('--preserve-release', action='store_true', help='Refresh other evidence without replacing a previously signed release candidate.')
options=parser.parse_args()

def copy(source, target):
    source=ROOT/source; target=OUT/target
    if source.is_file():
        target.parent.mkdir(parents=True,exist_ok=True); shutil.copy2(source,target)

copy('app/build/outputs/apk/debug/app-debug.apk','android/debug/Moveventory-debug.apk')
metadata=ROOT/'app/build/outputs/apk/release/output-metadata.json'
if metadata.is_file() and not options.preserve_release:
    apk_dir=metadata.parent.resolve()
    actual=(apk_dir/json.loads(metadata.read_text(encoding='utf-8'))['elements'][0]['outputFile']).resolve()
    assert actual.parent==apk_dir and actual.suffix=='.apk'
    name='Moveventory-release-unsigned.apk' if '-unsigned' in actual.name else 'Moveventory-release.apk'
    signed=OUT/'android/release/Moveventory-release.apk'
    pin=ROOT/'docs/SIGNING_CERTIFICATE.json'
    if signed.is_file() and '-unsigned' in actual.name:
        # A separately signed candidate is owner work, not a disposable cache.
        # Refuse stale/mismatched evidence; never delete or overwrite that APK.
        from sign_release import sdk_tools,verify_apk
        proof=json.loads(signed.with_suffix('.signing.json').read_text(encoding='utf-8'))
        certificate=json.loads(pin.read_text(encoding='utf-8'))['certificate_sha256']
        if hashlib.sha256(actual.read_bytes()).hexdigest()!=proof['unsigned_input_sha256']:
            raise ValueError('Signed candidate belongs to a different unsigned build; preserve it and explicitly prepare a new candidate.')
        checked=verify_apk(signed,certificate,sdk_tools())
        if checked['apk_sha256']!=proof['apk_sha256']:
            raise ValueError('Signed candidate differs from its verification report.')
        print('Preserved independently verified owner-signed release candidate.')
    elif '-unsigned' not in actual.name:
        from sign_release import sdk_tools,verify_apk
        verify_apk(actual,json.loads(pin.read_text(encoding='utf-8'))['certificate_sha256'],sdk_tools())
        if signed.is_file() and hashlib.sha256(signed.read_bytes()).digest()!=hashlib.sha256(actual.read_bytes()).digest():
            raise ValueError('An existing signed candidate would be overwritten. Choose an explicit new output first.')
    copy(actual.relative_to(ROOT),'android/release/'+name)
copy('unpacking-regression-red.log','validation/diagnostics/unpacking-regression-before-fix.log')
copy('qr-regression-red.log','validation/diagnostics/qr-mask-regression-before-fix.log')
copy('qr-regression-green.log','validation/diagnostics/qr-mask-regression-after-fix.log')
sample_source='deliverables/validation/fire/validation/'
for name in ['A4','Letter','Single','Used-sheet']:
    copy(sample_source+f'Moveventory-{name}.pdf',f'qr-labels/sample-pdf-sheets/Moveventory-{name}.pdf')
copy(sample_source+'Moveventory-label.png','qr-labels/sample-labels/Moveventory-label.png')
screenshots=[]
for device in ['fire','emulator']:
    folder=OUT/'validation'/device/'screenshots'
    for file in sorted(folder.glob('*.png')):
        locale=next((tag for tag in TARGETS if file.name.startswith(tag+'-')),'en-GB')
        screenshots.append({'device':device,'locale':locale,'file':file.relative_to(OUT).as_posix(),'use':'raw validation capture; not submission-approved'})
folder=OUT/'store-assets/screenshots'; folder.mkdir(parents=True,exist_ok=True)
with (folder/'SCREENSHOT_MANIFEST.csv').open('w',encoding='utf-8',newline='') as file:
    writer=csv.DictWriter(file,fieldnames=['device','locale','file','use']); writer.writeheader(); writer.writerows(screenshots)
for name in ['release-preparation-checks.log','final-build.log','release-checks.log','household-regression-tests.log','household-ui-tests.log','command-fire-target-tests.log','command-emulator-target-tests.log','fire-tests.log','emulator-tests.log','localization-check.log','localization-unit-tests.log']:
    file=ROOT/name
    if file.is_file():
        raw=file.read_bytes()
        encoding='utf-16' if raw.startswith((b'\xff\xfe',b'\xfe\xff')) else 'utf-8-sig'
        target=OUT/'android/build-logs'/name; target.parent.mkdir(parents=True,exist_ok=True)
        content=raw.decode(encoding,errors='replace').replace('\r','')
        target.write_text('\n'.join(line.rstrip() for line in content.splitlines()).rstrip()+'\n',encoding='utf-8',newline='\n')
for file in (ROOT/'app/build/test-results/testDebugUnitTest').glob('*.xml'):
    target=OUT/'validation/unit'/file.name; target.parent.mkdir(parents=True,exist_ok=True)
    tree=ET.parse(file)
    if 'hostname' in tree.getroot().attrib: tree.getroot().set('hostname','local-build-host')
    tree.write(target,encoding='utf-8',xml_declaration=True)
for filename in ['lint-results-debug.txt','lint-results-debug.html','lint-results-debug.xml']:
    copy('app/build/reports/'+filename,'validation/lint/'+filename)

for file in OUT.rglob('*'):
    if file.is_file() and file.suffix.lower() in {'.log','.txt','.html','.xml','.json','.csv','.md','.svg'}:
        content=file.read_text(encoding='utf-8-sig').replace('\r','')
        file.write_text('\n'.join(line.rstrip() for line in content.splitlines()).rstrip()+'\n',encoding='utf-8',newline='\n')

rows=[]
for file in sorted(OUT.rglob('*')):
    if not file.is_file() or file.name=='DELIVERABLES_MANIFEST.csv': continue
    data=file.read_bytes()
    rows.append({'path':file.relative_to(OUT).as_posix(),'bytes':len(data),'sha256':hashlib.sha256(data).hexdigest()})
OUT.mkdir(exist_ok=True)
with (OUT/'DELIVERABLES_MANIFEST.csv').open('w',encoding='utf-8',newline='') as file:
    writer=csv.DictWriter(file,fieldnames=['path','bytes','sha256']); writer.writeheader(); writer.writerows(rows)
print(f'Manifest contains {len(rows)} existing files.')
