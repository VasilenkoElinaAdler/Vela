#!/usr/bin/env python3
"""Decision 041, VE-C-AUDIO-01: offline QA-only producer and independent input verification."""
import argparse, os, shutil, tempfile
from pathlib import Path
import audio_inventory as a
from prepare_audio_assets import read_clip, ASSETS, LIBRARY
ROOT=Path(__file__).resolve().parents[1]
require=a.require
sha=a.digest
PROVENANCE='qa_voice_provenance.json'
PROVENANCE_ENV='VELA_QA_PROVENANCE_SHA256'

def dictionary(path):
    data,pb,_,_,_=a.registered_inputs(ROOT)
    require(Path(path).read_bytes()==data,'Unregistered dictionary bytes')
    return a.parse_dictionary(data,a.strict_json(pb)['dictionary_sha256'])[1]

def spoken(text,lang,term):
    _,pb,_,_,_=a.registered_inputs(ROOT)
    return a.spoken(text,lang,term,a.strict_json(pb)['pronunciation'])

def _planned(source,root):
    manifest=a.strict_json((source/'audio_manifest.json').read_bytes())
    return a.registered_plan(root,manifest,'qa'),manifest

def _relative(lang,term):
    # Never collide with retained inactive source recordings.
    return 'qa-generated/'+lang+'/'+term+'.ogg'

def _verify(source,output,rows=None,*,root=ROOT,provenance_sha=None):
    source=Path(source);output=Path(output);root=Path(root);assets=root/'app/src/main/assets'
    p,original=_planned(source,root)
    if rows is not None:require(rows==p['voice'],'Unexpected voice dictionary')
    expected=provenance_sha or os.environ.get(PROVENANCE_ENV)
    provbytes=(output/PROVENANCE).read_bytes();require(isinstance(expected,str) and a.SHA.fullmatch(expected) and a.digest(provbytes)==expected,'Untrusted generation evidence')
    provenance=a.strict_json(provbytes);m=a.strict_json((output/'audio_manifest.json').read_bytes())
    require(set(m)=={'schema','planned_language_count','active_languages','voices','events','clips'} and type(m['schema']) is int and m['schema']==1 and m['planned_language_count']==len(a.LANGS),'Invalid overlay schema')
    require(m['active_languages']==p['active'] and set(m['voices'])==set(p['active']),'Incomplete voice IDs/locales')
    require({(l,t):cid for l,terms in m['voices'].items() for t,cid in terms.items()}==p['routes'],'Incomplete voice IDs/routes')
    require(m['events']==p['policy']['events'] and set(m['clips'])==p['selected'],'Unexpected selected overlay clips/events')
    rt=dict(schema=1,active_languages=p['active'],voices=m['voices'],events=m['events'],clips={});packed={}
    for cid in sorted(p['selected']):
        c=m['clips'][cid];a.validate_record(c,cid)
        if cid in p['source_records']:
            require(c==p['source_records'][cid] and c==original['clips'][cid],'Original source metadata changed: '+cid)
            b=read_clip(c,cid,output,assets);require(b==read_clip(c,cid,source,assets),'Original source bytes changed: '+cid)
        else:
            _,l,t=cid.split('.',2);require(set(c['source'])=={'file','sha256'} and c['source']['file']==_relative(l,t),'Wrong generated source path')
            b=read_clip(c,cid,output,assets)
        rec=a.runtime_record(b,c['category'],c['volume'],c['license']);rt['clips'][cid]=rec;packed[rec['path']]=b
    a.check_runtime(rt,packed,p,provenance)
    return rt,packed,p,original,provbytes,expected

def verify(source,output,rows=None,*,root=ROOT,provenance_sha=None):
    rt,packed,p,_,_,_=_verify(source,output,rows,root=root,provenance_sha=provenance_sha)
    print('QA voice inventory:',len(p['routes']),'voice positions;',len(p['effects']),'effects;',len(p['generated']),'generated; exact hashes and routes verified')
    return rt,packed

def generate(source,output,rows=None,*,root=ROOT):
    source=Path(source).resolve();requested=Path(output).absolute();output=requested.resolve();root=Path(root);assets=root/'app/src/main/assets'
    require(requested==output and not output.exists() and output!=source and source not in output.parents and output not in source.parents,'Refusing to overwrite source/output')
    p,m=_planned(source,root)
    if rows is not None:require(rows==p['voice'],'Unexpected voice dictionary')
    rt,packed,prov=a.build(p,m,source,assets,qa_overlay=True)
    output.parent.mkdir(parents=True,exist_ok=True)
    temp=Path(tempfile.mkdtemp(prefix='.vela-qa-',dir=output.parent))
    try:
        # Only selected original files copied; archived source descriptors stay unchanged.
        clips={}
        for cid in sorted(p['selected']):
            if cid in p['source_records']:
                c=p['source_records'][cid];clips[cid]=c
                if 'file' in c['source']:
                    rel=c['source']['file'];require(not rel.startswith('qa-generated/'),'Source path uses reserved generated prefix');f=temp/rel;f.parent.mkdir(parents=True,exist_ok=True);b=packed[rt['clips'][cid]['path']];require(not f.exists() or f.read_bytes()==b,'Conflicting original source path');f.write_bytes(b)
            else:
                _,l,t=cid.split('.',2);rel=_relative(l,t);f=temp/rel;f.parent.mkdir(parents=True,exist_ok=True);rec=rt['clips'][cid];require(not f.exists(),'Generated path already exists');f.write_bytes(packed[rec['path']]);clips[cid]=dict(category=rec['category'],volume=rec['volume'],source=dict(file=rel,sha256=rec['sha256']),license=rec['license'])
        overlay=dict(schema=1,planned_language_count=len(a.LANGS),active_languages=p['active'],voices=rt['voices'],events=rt['events'],clips=clips)
        (temp/'audio_manifest.json').write_bytes(a.canonical(overlay)+b'\n');b=a.canonical(prov);(temp/PROVENANCE).write_bytes(b)
        verify(source,temp,rows,root=root,provenance_sha=a.digest(b));os.rename(temp,output)
        return a.digest(b)
    finally:
        if temp.exists():shutil.rmtree(temp)

if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('mode',choices=['generate','verify']);parser.add_argument('--root',type=Path,default=ROOT);parser.add_argument('--output',type=Path,required=True);parser.add_argument('--provenance-sha');args=parser.parse_args()
    source=args.root/'app/src/main/audio_library'
    if args.mode=='generate':print('PROVENANCE_SHA256='+generate(source,args.output,root=args.root))
    else:verify(source,args.output,root=args.root,provenance_sha=args.provenance_sha)
