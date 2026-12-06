import json,tempfile,unittest
from pathlib import Path
from validate_store_copy import validate_store_copy

class StoreCopyTest(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.root=Path(self.temp.name)
        self.values={f'headline_{i}':('QR-Etiketten drucken' if i==4 else 'Umzugsangebote vergleichen') for i in range(1,10)}
        self.values['description_4']='Umzugsaufgaben und Ausgaben erfassen.';self.write()
    def tearDown(self):self.temp.cleanup()
    def save(self,name,value):
        p=self.root/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(value,ensure_ascii=False),encoding='utf-8')
    def write(self):
        self.save('tools/store-editorial.json',{'de-DE':self.values})
        self.save('deliverables/store-assets/metadata/de-DE-draft.json',{'human_reviewed':False,'fields':self.values})
        self.save('app/src/androidTest/assets/store-headlines.json',{'de-DE':[self.values[f'headline_{i}'] for i in range(1,10)]})
    def test_correct_technical_copy_does_not_claim_language_approval(self):
        self.assertFalse(validate_store_copy(self.root,['de-DE'])[0]['human_reviewed'])
    def test_literal_citation_regression_is_rejected_even_when_assets_match(self):
        self.values['headline_9']='Gespeicherte Zitate vergleichen';self.write()
        with self.assertRaisesRegex(ValueError,'terminology'):validate_store_copy(self.root,['de-DE'])
    def test_stale_native_headlines_are_rejected(self):
        self.save('app/src/androidTest/assets/store-headlines.json',{'de-DE':['Old copy']*9})
        with self.assertRaisesRegex(ValueError,'Native caption'):validate_store_copy(self.root,['de-DE'])
