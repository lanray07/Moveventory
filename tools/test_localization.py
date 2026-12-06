"""Regression tests for release-blocking localization validation failures."""
import contextlib,io,json,tempfile,unittest
from pathlib import Path
import localization

class LocalizationValidationTest(unittest.TestCase):
    def setUp(self):
        self.saved=localization.ROOT,localization.SOURCE,localization.TARGETS
        self.directory=tempfile.TemporaryDirectory(); root=Path(self.directory.name)
        localization.ROOT=root; localization.SOURCE={'title':'Boxes','detail':'%1$d saved'}; localization.TARGETS=['fr-FR']
        (root/'tools').mkdir(); (root/'tools/plural-editorial.json').write_text(json.dumps({'fr':{'boxes_count':{'one':'','many':'','other':''}}}),encoding='utf-8')
        base=root/'app/src/main/res/values'; base.mkdir(parents=True)
        (base/'plurals.xml').write_text('<resources><plurals name="boxes_count"><item quantity="one">%1$d box</item><item quantity="other">%1$d boxes</item></plurals></resources>',encoding='utf-8')
        self.locale=root/'app/src/main/res/values-b+fr+FR'; self.locale.mkdir()
        (self.locale/'plurals.xml').write_text('<resources><plurals name="boxes_count"><item quantity="one">%1$d carton</item><item quantity="many">%1$d cartons</item><item quantity="other">%1$d cartons</item></plurals></resources>',encoding='utf-8')
        self.strings='<resources><string name="title">Cartons</string><string name="detail">%1$d enregistrés</string></resources>'
        self.write(self.strings)
    def tearDown(self):
        localization.ROOT,localization.SOURCE,localization.TARGETS=self.saved; self.directory.cleanup()
    def write(self,text): (self.locale/'strings.xml').write_text(text,encoding='utf-8')
    def validate(self):
        with contextlib.redirect_stdout(io.StringIO()): localization.validate()
    def test_complete_structure_never_claims_human_review(self):
        self.validate(); report=json.loads((localization.ROOT/'deliverables/localization/validation/coverage.json').read_text(encoding='utf-8'))
        self.assertEqual('PASS',report[0]['status']); self.assertFalse(report[0]['human_reviewed'])
    def test_missing_quantity_is_rejected(self):
        p=self.locale/'plurals.xml'; p.write_text(p.read_text(encoding='utf-8').replace('<item quantity="many">%1$d cartons</item>',''),encoding='utf-8')
        with self.assertRaisesRegex(ValueError,'plural quantities'): self.validate()
    def test_changed_placeholder_is_rejected(self):
        self.write(self.strings.replace('%1$d','%1$s'))
        with self.assertRaises(SystemExit): self.validate()
    def test_duplicate_keys_are_rejected(self):
        self.write(self.strings.replace('</resources>','<string name="title">Deux</string></resources>'))
        with self.assertRaisesRegex(ValueError,'Duplicate'): self.validate()
    def test_empty_copy_is_rejected(self):
        self.write(self.strings.replace('Cartons',''))
        with self.assertRaisesRegex(ValueError,'Empty'): self.validate()
    def test_indistinguishable_workflow_statuses_are_rejected(self):
        self.write(self.strings.replace('</resources>','<string name="status_PACKING">Emballé</string><string name="status_PACKED">Emballe</string></resources>'))
        with self.assertRaisesRegex(ValueError,'Indistinguishable status'):self.validate()
    def test_android_multiline_templates_preserve_line_breaks(self):
        localization.write_android('b+fr+FR',{'title':'Premier\nDeuxième','detail':'%1$d enregistrés'})
        import xml.etree.ElementTree as ET
        value=ET.parse(self.locale/'strings.xml').getroot().find("string[@name='title']").text
        self.assertEqual('Premier\\nDeuxième',value)

if __name__=='__main__': unittest.main()
