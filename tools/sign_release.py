"""Local APK signing and independent verification. Never uploads or publishes.

Passwords come from hidden console prompts or the existing MOVEVENTORY_SIGNING
environment variables. No password, keystore path, or alias is written to the
verification report. Production keys must stay outside this repository.
"""
import argparse
import getpass
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_APK = ROOT / 'app/build/outputs/apk/release/app-release-unsigned.apk'
PACKAGE = 'com.moveventory.app'


class SigningError(ValueError):
    pass


def fingerprint(value):
    compact = re.sub(r'[:\s]', '', value).lower()
    if not re.fullmatch(r'[0-9a-f]{64}', compact):
        raise SigningError('Provide the full SHA-256 certificate fingerprint (64 hex digits).')
    return compact


def run(arguments, *, environment=None, private=False):
    result = subprocess.run([str(a) for a in arguments], shell=False,
                            capture_output=True, text=True, encoding='utf-8',
                            errors='replace', env=environment)
    if result.returncode:
        # Key/certificate tooling may include owner identity in diagnostics.
        if private:
            raise SigningError('Signing-key operation failed. Check the file, alias and passwords locally.')
        raise SigningError(f'{Path(str(arguments[0])).name} failed: {(result.stderr or result.stdout)[-1800:]}')
    return result.stdout + result.stderr


def sdk_tools(sdk=None):
    if sdk:
        location = Path(sdk)
    elif os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT'):
        location = Path(os.environ.get('ANDROID_HOME') or os.environ['ANDROID_SDK_ROOT'])
    else:
        properties = ROOT / 'local.properties'
        match = re.search(r'^sdk\.dir=(.+)$', properties.read_text(encoding='utf-8'), re.M) if properties.exists() else None
        if not match:
            raise SigningError('Set ANDROID_HOME or pass --sdk. No SDK is installed by this tool.')
        location = Path(match[1].strip().replace('\\:', ':').replace('\\\\', '\\'))
    versions = [p for p in (location / 'build-tools').glob('*')
                if p.is_dir() and re.fullmatch(r'\d+\.\d+\.\d+', p.name)]
    if not versions:
        raise SigningError('No stable Android SDK Build Tools found.')
    folder = max(versions, key=lambda p: tuple(map(int, p.name.split('.'))))
    executable = '.exe' if os.name == 'nt' else ''
    java_home = os.environ.get('JAVA_HOME')
    java = Path(java_home) / 'bin' / ('java' + executable) if java_home else shutil.which('java')
    keytool = Path(java_home) / 'bin' / ('keytool' + executable) if java_home else shutil.which('keytool')
    paths = {'aapt': folder / ('aapt' + executable), 'zipalign': folder / ('zipalign' + executable),
             'apksigner': folder / 'lib/apksigner.jar', 'java': java, 'keytool': keytool}
    if any(not value or not Path(value).is_file() for value in paths.values()):
        raise SigningError('Build Tools or JDK tools are incomplete; JDK 17 and Android Build Tools are required.')
    return paths


def apk_info(apk, tools):
    apk = Path(apk).resolve(strict=True)
    output = run([tools['aapt'], 'dump', 'badging', apk])
    package = re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']*)'", output, re.M)
    minimum = re.search(r"^sdkVersion:'(\d+)'", output, re.M)
    if not package or package[1] != PACKAGE or not minimum:
        raise SigningError('APK must be a Moveventory production-package build (com.moveventory.app).')
    if re.search(r'^application-debuggable(?:\s|$)', output, re.M):
        raise SigningError('Refusing a debuggable APK.')
    permissions = re.findall(r"^uses-permission: name='([^']+)'", output, re.M)
    return {'package': package[1], 'version_code': int(package[2]), 'version_name': package[3],
            'min_sdk': int(minimum[1]), 'debuggable': False, 'permissions': permissions}


def verify_apk(apk, expected, tools):
    info = apk_info(apk, tools)
    output = run([tools['java'], '-jar', tools['apksigner'], 'verify', '--verbose', '--print-certs', apk])
    # Build Tools 37 labels schemes as V3.0 Signer:; older tools use
    # numbered signers or SDK ranges. Source-stamp certificates are excluded.
    # Require one actual signer and every reported scheme/range to use the pin.
    signer_label = r'(?:Signer (?:#\d+|\(minSdkVersion=[^\r\n]+\))|V[1-4](?:\.\d+)? Signer:)'
    certs = re.findall(r'^' + signer_label + r' certificate SHA-256 digest: ([0-9a-fA-F]+)$', output, re.M)
    count = re.search(r'^Number of signers: (\d+)$', output, re.M)
    if not count or count[1] != '1' or not certs or any(fingerprint(c) != fingerprint(expected) for c in certs):
        raise SigningError(f'APK certificate does not match the expected production certificate (parsed signer count: {count[1] if count else "missing"}; certificate digests: {certs}).')
    if re.search(r'^' + signer_label + r' certificate DN:.*Android Debug', output, re.M | re.I):
        raise SigningError('Refusing an Android debug signing certificate.')
    if not re.search(r'^Verified using v2 scheme .*: true$', output, re.M):
        raise SigningError('APK signature scheme v2 verification did not pass.')
    run([tools['zipalign'], '-c', '-P', '16', '4', apk])
    return {**info, 'apk_sha256': hashlib.sha256(Path(apk).read_bytes()).hexdigest(),
            'certificate_sha256': fingerprint(certs[0]), 'signature_verification': 'PASS',
            'v2_signature': 'PASS', 'zip_alignment_16k': 'PASS', 'uploaded': False, 'published': False}


def key_fingerprint(keystore, alias, password, tools):
    child = os.environ.copy()
    child['MOVEVENTORY_KEY_INSPECTION_PASSWORD'] = password
    try:
        output = run([tools['keytool'], '-J-Duser.language=en', '-J-Duser.country=US',
                      '-list', '-v', '-keystore', keystore, '-alias', alias,
                      '-storepass:env', 'MOVEVENTORY_KEY_INSPECTION_PASSWORD'], environment=child, private=True)
    finally:
        child.pop('MOVEVENTORY_KEY_INSPECTION_PASSWORD', None)
    if 'PrivateKeyEntry' not in output:
        raise SigningError('The selected alias is not a private signing-key entry.')
    if re.search(r'^Owner:.*Android Debug', output, re.M | re.I):
        raise SigningError('Refusing the Android debug key.')
    match = re.search(r'^\s*SHA256:\s*([0-9A-Fa-f:]+)', output, re.M)
    if not match:
        raise SigningError('Unable to read the public signing-certificate fingerprint.')
    return fingerprint(match[1])


def outside_repository(keystore):
    path = Path(keystore).resolve(strict=True)
    if not path.is_file() or path.is_relative_to(ROOT):
        raise SigningError('Use an existing keystore file outside the repository.')
    return path


def sign_apk(apk, output, keystore, alias, expected, store_password, key_password, tools):
    apk = Path(apk).resolve(strict=True)
    output = Path(output).resolve()
    keystore = outside_repository(keystore)
    expected = fingerprint(expected)
    if not alias.strip() or any(c in alias for c in '\r\n\0'):
        raise SigningError('A non-empty key alias is required.')
    if not store_password or not key_password:
        raise SigningError('Both signing passwords are required.')
    if output.exists() or output.with_suffix('.signing.json').exists():
        raise SigningError('Output already exists. Choose a new output path; existing APKs are never overwritten.')
    apk_info(apk, tools)
    if key_fingerprint(keystore, alias, store_password, tools) != expected:
        raise SigningError('Selected key does not match the expected production certificate; no APK was signed.')
    source_hash = hashlib.sha256(apk.read_bytes()).hexdigest()
    with tempfile.TemporaryDirectory(prefix='moveventory-signing-') as temporary:
        aligned, signed = Path(temporary) / 'aligned.apk', Path(temporary) / 'signed.apk'
        run([tools['zipalign'], '-P', '16', '4', apk, aligned])
        child = os.environ.copy()
        child['MOVEVENTORY_APK_STORE_PASSWORD'] = store_password
        child['MOVEVENTORY_APK_KEY_PASSWORD'] = key_password
        try:
            run([tools['java'], '-jar', tools['apksigner'], 'sign', '--ks', keystore,
                 '--ks-key-alias', alias, '--ks-pass', 'env:MOVEVENTORY_APK_STORE_PASSWORD',
                 '--key-pass', 'env:MOVEVENTORY_APK_KEY_PASSWORD', '--v4-signing-enabled', 'false',
                 '--out', signed, aligned], environment=child, private=True)
        finally:
            child.pop('MOVEVENTORY_APK_STORE_PASSWORD', None)
            child.pop('MOVEVENTORY_APK_KEY_PASSWORD', None)
        verify_apk(signed, expected, tools)
        output.parent.mkdir(parents=True, exist_ok=True)
        with output.open('xb') as destination, signed.open('rb') as source:
            shutil.copyfileobj(source, destination)
    # Verify the delivered copy independently, not just the temporary candidate.
    report = verify_apk(output, expected, tools)
    report['unsigned_input_sha256'] = source_hash
    report['readiness'] = 'SIGNED_CANDIDATE_ONLY; remaining product/policy/device gates still apply'
    with output.with_suffix('.signing.json').open('x', encoding='utf-8', newline='\n') as file:
        json.dump(report, file, indent=2)
        file.write('\n')
    return report


def password(variable, prompt, *, fallback=None):
    if os.environ.get(variable):
        return os.environ[variable]
    if not sys.stdin.isatty() or not sys.stderr.isatty():
        raise SigningError('Signing passwords are not configured. Run locally in an interactive terminal for hidden prompts; do not send passwords in chat.')
    value = getpass.getpass(prompt) or fallback
    if not value:
        raise SigningError('A non-empty password is required.')
    return value


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('command', choices=['preflight', 'inspect-key', 'sign', 'verify'])
    parser.add_argument('--sdk')
    parser.add_argument('--apk', type=Path, default=DEFAULT_APK)
    parser.add_argument('--keystore', default=os.environ.get('MOVEVENTORY_SIGNING_STORE'))
    parser.add_argument('--alias', default=os.environ.get('MOVEVENTORY_SIGNING_ALIAS'))
    parser.add_argument('--expected-cert-sha256')
    parser.add_argument('--out', type=Path, default=ROOT / 'deliverables/android/release/Moveventory-release.apk')
    args = parser.parse_args()
    try:
        tools = sdk_tools(args.sdk)
        if args.command == 'preflight':
            info = apk_info(args.apk, tools)
            run([tools['zipalign'], '-c', '-P', '16', '4', args.apk])
            print(json.dumps({**info, 'apk_sha256': hashlib.sha256(args.apk.read_bytes()).hexdigest(),
                              'alignment': 'PASS', 'signing_credentials_required': True}, indent=2))
        elif args.command == 'verify':
            if not args.expected_cert_sha256:
                raise SigningError('--expected-cert-sha256 is required for independent verification.')
            print(json.dumps(verify_apk(args.apk, args.expected_cert_sha256, tools), indent=2))
        else:
            if not args.keystore or not args.alias:
                raise SigningError('Provide the existing --keystore path and --alias, or configure their MOVEVENTORY_SIGNING variables.')
            keystore = outside_repository(args.keystore)
            if args.command == 'sign' and not args.expected_cert_sha256:
                raise SigningError('Inspect the public certificate and supply --expected-cert-sha256 before signing.')
            store = password('MOVEVENTORY_SIGNING_STORE_PASSWORD', 'Keystore password (hidden): ')
            if args.command == 'inspect-key':
                print(json.dumps({'certificate_sha256': key_fingerprint(keystore, args.alias, store, tools)}, indent=2))
            else:
                key = password('MOVEVENTORY_SIGNING_KEY_PASSWORD', 'Key password (hidden; Enter uses keystore password): ', fallback=store)
                print(json.dumps(sign_apk(args.apk, args.out, keystore, args.alias,
                                          args.expected_cert_sha256, store, key, tools), indent=2))
    except (SigningError, OSError) as error:
        parser.exit(2, f'Blocked: {error}\n')


if __name__ == '__main__':
    main()
