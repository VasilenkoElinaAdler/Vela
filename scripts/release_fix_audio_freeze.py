#!/usr/bin/env python3
"""D049: immutable CI90 QA overlay. No synthesis. Text-only policy rebind.
Original generation receipt, overlay manifest, clip bytes and rights remain intact.
"""
import argparse, copy, hashlib, json, stat, subprocess, zipfile
from pathlib import Path, PurePosixPath
import audio_inventory as ai
BASE='d44200b77e2920c2a84f93a27481be7f75a4d1ae'
ARTIFACT=17309408832
RUN=50485408670
ARCHIVE_SHA='005333e9759f3b847496757712868cdde6e9db287a39e4c71959d2093e38a151'
MANIFEST_SHA='d3a92b7bd4c0b46d8b07f6986dd002b0c2e1a2b5c3ff00d9152dd799912320f5'
PROVENANCE_SHA='a4bb0417773a9f2bb79d0dbc8bbfa2d93ad3d88e9748491e2fd5e486c9aee30a'
OLD_POLICY='590de5ffb4eb1b2cc270a952345f8f78da8e8ad55f027c6ad2cdde630f4cddb5'
OLD_DICT='083e7d7f10c0db575b45f88b79f832296c405218e8b2a37ee7fc58c30a126e24'
APK_AUDIO_SHA='4cc8e6348caaedf39c45094f4173b3e6e18b688785fcf1b409fe35313869ff0b'
APK_MANIFEST_SHA='a1393b6825eb035d3fc279a106e3acae3007e66b43df0ecccf632254be47dabc'
STOP={'es':'Detener maniobra','en':'Stop manoeuvre','fr':'Arrêter la manœuvre','ru':'Остановить манёвр'}
PREFIX='qa-reports/voice-library/'
def sha(data): return hashlib.sha256(data).hexdigest()
def assert_text_only(olddata,newdata,oldpolicy,newpolicy,oldref,newref):
    ai.require(sha(olddata)==OLD_DICT,'Wrong CI90 dictionary')
    old,ov=ai.parse_dictionary(olddata,OLD_DICT);new,nv=ai.parse_dictionary(newdata,newpolicy['dictionary_sha256'])
    ai.require(ov==nv,'Voice slot/text changed')
    ai.require(set(new)==set(old)|{'m06_stop'} and all(new[k]==v for k,v in old.items()),'Old dictionary row changed')
    stop=new['m06_stop'];ai.require(all(stop[k]==v for k,v in STOP.items()) and stop['kind']=='text' and not stop['voice_id'] and stop['voice_required_planned']=='no','Unapproved STOP row')
    expected=copy.deepcopy(oldpolicy);expected['dictionary_sha256']=sha(newdata);expected['references_sha256']=ai.record_hash(newref)
    ai.require(newpolicy==expected,'Nontext policy changed')
    want=copy.deepcopy(oldref);want['resources']=sorted(set(oldref['resources'])|{'m06_stop'});want['source_sha']=BASE
    ai.require(newref==want,'Nontext reference changed')

def restore(archive,root,output,evidence,olddata=None):
    ai.require(sha(archive.read_bytes())==ARCHIVE_SHA,'Wrong pinned CI90 artifact bytes')
    ai.require(not output.exists(),'Refusing to overwrite overlay')
    old=[(p,r) for d,p,r in ai.load_registry(root) if ai.record_hash(p)==OLD_POLICY]
    ai.require(len(old)==1,'CI90 policy absent or ambiguous')
    newdata,pb,ph,rb,_=ai.registered_inputs(root)
    if olddata is None: olddata=subprocess.check_output(['git','show',BASE+':'+ai.DICTIONARY_FILE],cwd=root)
    assert_text_only(olddata,newdata,old[0][0],ai.strict_json(pb),old[0][1],ai.strict_json(rb))
    with zipfile.ZipFile(archive) as z:
        ai.require(z.testzip() is None,'Corrupt CI90 archive');files={}
        for f in z.infolist():
            if not f.filename.startswith(PREFIX) or f.is_dir(): continue
            name=f.filename[len(PREFIX):];p=PurePosixPath(name)
            ai.require(str(p)==name and not p.is_absolute() and '..' not in p.parts and '\\' not in name and not stat.S_ISLNK(f.external_attr>>16),'Unsafe overlay entry')
            ai.require(name not in files and (p.suffix=='.ogg' or name in ('audio_manifest.json','qa_voice_provenance.json')),'Unexpected overlay entry');files[name]=z.read(f)
    ai.require(len(files)==161 and sum(n.endswith('.ogg') for n in files)==159,'CI90 overlay inventory differs')
    ai.require(sha(files['audio_manifest.json'])==MANIFEST_SHA and sha(files['qa_voice_provenance.json'])==PROVENANCE_SHA,'CI90 manifest/provenance differs')
    provenance=ai.strict_json(files['qa_voice_provenance.json']);ai.require(provenance['policy_sha256']==OLD_POLICY,'CI90 original policy mismatch')
    manifest=ai.strict_json(files['audio_manifest.json'])
    for cid,c in manifest['clips'].items():
        rel=c['source'].get('file')
        if rel is not None: ai.require(rel in files and sha(files[rel])==c['source']['sha256'],'Changed overlay clip: '+cid)
    original=files['qa_voice_provenance.json'];provenance['policy_sha256']=ph
    derived=ai.canonical(provenance);files['qa_voice_provenance.json']=derived
    output.mkdir(parents=True)
    for name,b in files.items():
        p=output/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(b)
    evidence.mkdir(parents=True,exist_ok=True);(evidence/'ci90-original-provenance.json').write_bytes(original)
    report={'base':BASE,'run':RUN,'artifact':ARTIFACT,'archive_sha256':ARCHIVE_SHA,'manifest_sha256':MANIFEST_SHA,'original_provenance_sha256':PROVENANCE_SHA,'derived_provenance_sha256':sha(derived),'old_policy_sha256':OLD_POLICY,'new_text_policy_sha256':ph,'overlay_ogg_sha256':{k:sha(v) for k,v in sorted(files.items()) if k.endswith('.ogg')},'new_audio_generated':False}
    (evidence/'audio-freeze.json').write_text(json.dumps(report,indent=2)+'\n');return sha(derived)

def verify_apk(apk):
    with zipfile.ZipFile(apk) as z:
        names=sorted(n for n in z.namelist() if n.endswith('.ogg') or n.endswith('audio_manifest.json'))
        ai.require(len(names)==159 and len(set(names))==len(names),'Audio APK inventory changed')
        ai.require(sha(z.read('assets/audio/audio_manifest.json'))==APK_MANIFEST_SHA,'Runtime audio manifest bytes changed')
        digest=sha(''.join(f'{sha(z.read(n))}  {n}\n' for n in names).encode());ai.require(digest==APK_AUDIO_SHA,'Runtime audio bytes/path inventory changed')
    print('CI90 immutable APK audio inventory verified:',digest)
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('mode',choices=['restore','apk']);p.add_argument('path',type=Path);p.add_argument('--root',type=Path,default=Path.cwd());p.add_argument('--output',type=Path,default=Path('qa-reports/voice-library'));p.add_argument('--evidence',type=Path,default=Path('qa-reports/release-fix'));args=p.parse_args()
    if args.mode=='restore':print('PROVENANCE_SHA256='+restore(args.path,args.root,args.output,args.evidence))
    else:verify_apk(args.path)
