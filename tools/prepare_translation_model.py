"""Fetch pinned, MIT-licensed M2M100 conversion data; never execute remote code."""
import hashlib,json,urllib.request
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
REPO='michaelfeil/ct2fast-m2m100_418M'
REV='06bd83294674f3737eb929e501aa5beafaa229d8'
folder=ROOT/'tmp/models/m2m100'; folder.mkdir(parents=True,exist_ok=True)
for name in ['config.json','model.bin','sentencepiece.bpe.model','shared_vocabulary.txt','vocab.json','tokenizer_config.json','special_tokens_map.json','README.md']:
    target=folder/name
    if target.exists(): continue
    print('Downloading '+name,flush=True)
    with urllib.request.urlopen(f'https://huggingface.co/{REPO}/resolve/{REV}/{name}',timeout=120) as source, target.with_suffix(target.suffix+'.partial').open('wb') as output:
        while chunk:=source.read(1024*1024): output.write(chunk)
    target.with_suffix(target.suffix+'.partial').replace(target)
def digest(path):
    value=hashlib.sha256()
    with path.open('rb') as source:
        while chunk:=source.read(1024*1024): value.update(chunk)
    return value.hexdigest()
manifest={p.name:digest(p) for p in folder.iterdir() if p.is_file() and p.name!='provenance.json'}
(folder/'provenance.json').write_text(json.dumps({'repository':REPO,'revision':REV,'license':'MIT','files':manifest},indent=2),encoding='utf-8')
print('Translation model ready.',flush=True)
