from pathlib import Path
import ipaddress
import json

HERE = Path(__file__).resolve().parent
PRIVATE = HERE / 'private'
config_path = HERE / 'config.local.json'
if not config_path.exists():
    config_path = HERE / 'config.example.json'
config = json.loads(config_path.read_text(encoding='utf-8-sig'))
SERVER = str(ipaddress.IPv4Address(config['server_ip']))
MEDIA = (HERE / config['media_dir']).resolve()
BIND = str(ipaddress.IPv4Address(config['bind']))


def local_key():
    import os, re
    value = os.environ.get('HOMEPLAY_AUTH_KEY')
    if value is None:
        path = PRIVATE / 'pairing.key'
        if not path.exists():
            raise SystemExit('Run: python settings.py --init')
        value = path.read_text(encoding='ascii').strip()
    if not re.fullmatch('[0-9a-f]{64}', value):
        raise SystemExit('Expected 64 lowercase hex digits')
    return value


if __name__ == '__main__':
    import secrets, sys
    if sys.argv[1:] != ['--init']:
        raise SystemExit('Usage: python settings.py --init')
    PRIVATE.mkdir(exist_ok=True)
    with (PRIVATE / 'pairing.key').open('x', encoding='ascii') as target:
        target.write(secrets.token_hex(32))
    print('Local pairing file created. Do not publish it.')
