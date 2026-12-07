import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import sign_release as signing


class SigningGuardsTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(prefix='moveventory-signing-unit-')
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.apk = self.root / 'candidate.apk'
        self.apk.write_bytes(b'unit-test fixture; not an installable APK')
        self.key = self.root / 'fixture.keystore'
        self.key.write_bytes(b'unit-test fixture; no key material')

    def test_rejects_debuggable_and_wrong_package_builds(self):
        for badging in [
            "package: name='com.moveventory.app.debug' versionCode='5' versionName='0.5.0'\nsdkVersion:'26'",
            "package: name='com.moveventory.app' versionCode='5' versionName='0.5.0'\nsdkVersion:'26'\napplication-debuggable\n",
        ]:
            with self.subTest(badging=badging), patch.object(signing, 'run', return_value=badging):
                with self.assertRaises(signing.SigningError):
                    signing.apk_info(self.apk, {'aapt': 'unused'})

    def test_expected_fingerprint_rejects_invalid_or_truncated_values(self):
        self.assertEqual('ab' * 32, signing.fingerprint(':'.join(['AB'] * 32)))
        for value in ['ab' * 31, 'gg' * 32, 'ab' * 32 + ';']:
            with self.assertRaises(signing.SigningError):
                signing.fingerprint(value)

    def test_no_password_echo_fallback_in_noninteractive_sessions(self):
        with patch.dict(os.environ, {'MOVEVENTORY_TEST_PASSWORD': ''}), \
             patch('sign_release.sys.stdin.isatty', return_value=False), \
             patch('sign_release.getpass.getpass') as prompt:
            with self.assertRaisesRegex(signing.SigningError, 'interactive terminal'):
                signing.password('MOVEVENTORY_TEST_PASSWORD', 'Password: ')
            prompt.assert_not_called()

    def test_refuses_a_keystore_inside_the_repository(self):
        with patch.object(signing, 'ROOT', self.root):
            with self.assertRaisesRegex(signing.SigningError, 'outside the repository'):
                signing.outside_repository(self.key)

    def test_existing_artifact_is_never_overwritten(self):
        output = self.root / 'existing.apk'
        output.write_bytes(b'preserve this output')
        with self.assertRaisesRegex(signing.SigningError, 'Output already exists'):
            signing.sign_apk(self.apk, output, self.key, 'qa', 'ab' * 32, 'qa', 'qa', {})
        self.assertEqual(b'preserve this output', output.read_bytes())

    def test_verifies_numbered_and_sdk_range_signer_output(self):
        for prefix in ['Signer #1', 'Signer (minSdkVersion=33, maxSdkVersion=2147483647)', 'V2 Signer:', 'V3.0 Signer:']:
            output = f'Number of signers: 1\n{prefix} certificate SHA-256 digest: {"ab" * 32}\nVerified using v2 scheme (APK Signature Scheme v2): true\n'
            with self.subTest(prefix=prefix), patch.object(signing, 'apk_info', return_value={}), patch.object(signing, 'run', side_effect=[output, '']):
                self.assertEqual('ab' * 32, signing.verify_apk(self.apk, 'ab' * 32, {'java':'java','apksigner':'jar','zipalign':'zipalign'})['certificate_sha256'])

    def test_new_scheme_prefix_still_rejects_debug_certificate(self):
        output = f'Number of signers: 1\nV3.0 Signer: certificate SHA-256 digest: {"ab" * 32}\nV3.0 Signer: certificate DN: CN=Android Debug,O=Android,C=US\n'
        with patch.object(signing, 'apk_info', return_value={}), patch.object(signing, 'run', return_value=output):
            with self.assertRaisesRegex(signing.SigningError, 'debug signing certificate'):
                signing.verify_apk(self.apk, 'ab' * 32, {'java':'java','apksigner':'jar'})

    def test_rejects_additional_or_different_range_signers(self):
        for count, other in [(2, 'ab' * 32), (1, 'cd' * 32)]:
            output = f'Number of signers: {count}\nSigner (minSdkVersion=28, maxSdkVersion=32) certificate SHA-256 digest: {"ab" * 32}\nSigner (minSdkVersion=33, maxSdkVersion=2147483647) certificate SHA-256 digest: {other}\n'
            with self.subTest(count=count), patch.object(signing, 'apk_info', return_value={}), patch.object(signing, 'run', return_value=output):
                with self.assertRaises(signing.SigningError):
                    signing.verify_apk(self.apk, 'ab' * 32, {'java':'java','apksigner':'jar'})

    def test_wrong_key_does_not_produce_a_signed_artifact(self):
        output = self.root / 'must-not-exist.apk'
        with patch.object(signing, 'apk_info'), \
             patch.object(signing, 'key_fingerprint', return_value='cd' * 32):
            with self.assertRaisesRegex(signing.SigningError, 'no APK was signed'):
                signing.sign_apk(self.apk, output, self.key, 'qa', 'ab' * 32, 'qa', 'qa', {})
        self.assertFalse(output.exists())


if __name__ == '__main__':
    unittest.main()
