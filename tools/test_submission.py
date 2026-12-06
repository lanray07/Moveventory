import unittest
from prepare_submission import listing_fields

class SubmissionFieldsTest(unittest.TestCase):
    def draft(self):
        f={'title':'Moveventory','short_description':'Find recorded belongings.'}
        f.update({f'description_{i}':'Recorded moving data.' for i in range(1,7)})
        f.update({f'headline_{i}':f'Feature {i}' for i in range(1,10)})
        f.update({f'intent_{i}':f'moving {i}' for i in range(1,6)})
        return {'fields':f}
    def test_maps_real_fields_and_five_features_without_inventing_owner_data(self):
        fields=listing_fields(self.draft())
        self.assertEqual(5,len(fields['product_feature_bullets']))
        self.assertNotIn('support_email',fields)
        self.assertEqual('Feature 4',fields['product_feature_bullets'][2])
    def test_byte_limit_counts_non_ascii_text(self):
        draft=self.draft();draft['fields']['short_description']='箱'*667
        with self.assertRaisesRegex(ValueError,'bytes'):listing_fields(draft)
    def test_long_description_limit_and_html_are_enforced(self):
        draft=self.draft();draft['fields']['description_1']='x'*4001
        with self.assertRaisesRegex(ValueError,'characters'):listing_fields(draft)
        draft=self.draft();draft['fields']['description_1']='<b>Moving</b>'
        with self.assertRaisesRegex(ValueError,'HTML'):listing_fields(draft)
    def test_short_description_rejects_stripped_paragraphs(self):
        draft=self.draft();draft['fields']['short_description']='Moving\nboxes'
        with self.assertRaisesRegex(ValueError,'paragraph'):listing_fields(draft)
