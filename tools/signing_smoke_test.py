"""Exercise real Android signing with disposable QA keys. Never owner keys.

Build assembleRelease first. Keys and signed test APKs remain in a temporary
directory and are removed. Only a non-secret PASS report is retained.
"""
import hashlib
import json
import os
from pathlib import Path
import secrets
import tempfile

from sign_release import (ROOT, DEFAULT_APK, SigningError, key_fingerprint,
                          run, sdk_tools, sign_apk, verify_apk)


def main():
    tools = sdk_tools()
    checks = []
    secret = secrets.token_hex(32)
    with tempfile.TemporaryDirectory(prefix='moveventory-disposable-signing-qa-') as temporary:
        folder = Path(temporary)
        for alias, subject in [('qa-release', 'CN=Moveventory disposable signing QA'),
                               ('qa-debug', 'CN=Android Debug,O=Android,C=US')]:
            child = os.environ.copy()
            child['MOVEVENTORY_DISPOSABLE_QA_PASSWORD'] = secret
            try:
                run([tools['keytool'], '-genkeypair', '-noprompt', '-keystore', folder / f'{alias}.p12',
                     '-storetype', 'PKCS12', '-alias', alias, '-keyalg', 'RSA', '-keysize', '2048',
                     '-validity', '2', '-dname', subject, '-storepass:env', 'MOVEVENTORY_DISPOSABLE_QA_PASSWORD',
                     '-keypass:env', 'MOVEVENTORY_DISPOSABLE_QA_PASSWORD'], environment=child, private=True)
            finally:
                child.pop('MOVEVENTORY_DISPOSABLE_QA_PASSWORD', None)
        key = folder / 'qa-release.p12'
        expected = key_fingerprint(key, 'qa-release', secret, tools)
        output = folder / 'signed-qa.apk'
        report = sign_apk(DEFAULT_APK, output, key, 'qa-release', expected, secret, secret, tools)
        assert report['signature_verification'] == report['zip_alignment_16k'] == 'PASS'
        assert report['certificate_sha256'] == expected
        assert secret not in output.with_suffix('.signing.json').read_text(encoding='utf-8')
        assert str(key) not in output.with_suffix('.signing.json').read_text(encoding='utf-8')
        checks.append('real APK alignment, signing and independent signature/fingerprint verification')
        wrong = 'ab' * 32 if expected != 'ab' * 32 else 'cd' * 32
        try:
            verify_apk(output, wrong, tools)
        except SigningError:
            checks.append('wrong expected certificate rejected on verification')
        else:
            raise AssertionError('Wrong certificate was accepted')
        refused = folder / 'wrong-key.apk'
        try:
            sign_apk(DEFAULT_APK, refused, key, 'qa-release', wrong, secret, secret, tools)
        except SigningError:
            assert not refused.exists()
            checks.append('wrong key rejected before an APK is signed')
        else:
            raise AssertionError('Wrong signing key was accepted')
        try:
            key_fingerprint(folder / 'qa-debug.p12', 'qa-debug', secret, tools)
        except SigningError:
            checks.append('Android debug signing key rejected')
        else:
            raise AssertionError('Android debug key was accepted')
    result = {'status': 'PASS', 'checks': checks, 'owner_key_used': False,
              'temporary_keys_and_apks_removed': True, 'production_apk_created': False,
              'unsigned_input_sha256': hashlib.sha256(DEFAULT_APK.read_bytes()).hexdigest(),
              'uploaded': False, 'published': False}
    target = ROOT / 'deliverables/validation/signing-workflow-smoke.json'
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(result, indent=2) + '\n', encoding='utf-8', newline='\n')
    print('PASS: four real signing/verification scenarios using disposable QA keys only; keys and APKs removed.')


if __name__ == '__main__':
    main()
