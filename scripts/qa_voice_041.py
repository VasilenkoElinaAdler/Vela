#!/usr/bin/env python3
"""Decision 041: prebuild-only temporary QA speech. Never use for release."""
import argparse
import csv
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import tempfile

LANGUAGES = {'es': 'es', 'en': 'en-gb', 'fr': 'fr-fr', 'ru': 'ru'}
LEGACY = set('proa popa babor estribor timon foque vela_mayor casco orza botavara mastil cenida traves largo empopada'.split())
VOICE_ROWS = set(range(15,26)) | set(range(27,35)) | {36,41,42,44,45,46,55,56,57,58}
DICT_BLOB = '258bb907b8448e8abee947eec325e6ac40bd2f09'
ROOT = Path(__file__).resolve().parents[1]

def sha(data): return hashlib.sha256(data).hexdigest()
def require(ok, message):
    if not ok: raise ValueError(message)

def dictionary(path):
    data = path.read_bytes()
    require(hashlib.sha1(b'blob '+str(len(data)).encode()+b'\0'+data).hexdigest()==DICT_BLOB, 'Approved dictionary bytes changed')
    with path.open(encoding='utf-8-sig',newline='') as f:
        rows = [r for r in csv.DictReader(f) if r['voice_required_planned']=='yes']
    require(len(rows)==29 and {int(r['row']) for r in rows}==VOICE_ROWS, 'Expected exactly 29 approved voice rows')
    require(all(r['status']=='approved' and r['voice_id'] and all(r[l].strip() for l in LANGUAGES) for r in rows), 'Incomplete approval')
    require(len({r['voice_id'] for r in rows})==29, 'Duplicate voice ID')
    return {r['voice_id']:r for r in rows}

def spoken(text, lang, term):
    # Uppercase is UI styling, not spelling. English nautical bow is /baʊ/, not /bəʊ/.
    if lang=='en' and term=='proa': return "[[b'aU]]"
    if lang=='en' and term=='m04.target': return "[[b'aU]] to the mark"
    return text.lower()

def verify(source, output, rows):
    old=json.loads((source/'audio_manifest.json').read_text(encoding='utf-8'))
    m=json.loads((output/'audio_manifest.json').read_text(encoding='utf-8'))
    require(set(old['active_languages'])=={'es'} and set(old['voices']['es'])==LEGACY, 'Unexpected source baseline')
    require(set(m['active_languages'])==set(LANGUAGES) and len(m['active_languages'])==4 and set(m['voices'])==set(LANGUAGES), 'Missing language')
    require(m['events']==old['events'], 'Effects mapping changed')
    generated=json.loads((output/'qa_voice_provenance.json').read_text(encoding='utf-8'))
    require(generated['dictionary_blob']==DICT_BLOB and generated['mode']=='QA_ONLY', 'Wrong provenance')
    records={(r['language'],r['term']):r for r in generated['clips']}
    expected={(lang,term) for lang in LANGUAGES for term in rows if not(lang=='es' and term in LEGACY)}
    require(len(generated['clips'])==101 and set(records)==expected, 'Incomplete generated provenance')
    selected=set()
    for lang in LANGUAGES:
        require(set(m['voices'][lang])==set(rows), 'Incomplete voice IDs: '+lang)
        for term in rows:
            cid=m['voices'][lang][term]; clip=m['clips'][cid]; selected.add(cid)
            require(cid=='voice.'+lang+'.'+term and clip['category']=='voice', 'Wrong locale/category: '+cid)
            if lang=='es' and term in LEGACY:
                require(cid==old['voices']['es'][term] and clip==old['clips'][cid], 'Original voice metadata changed')
                path=Path(clip['source']['file']); require((source/path).read_bytes()==(output/path).read_bytes(), 'Original voice bytes changed')
            else:
                r=records[(lang,term)]; data=(output/clip['source']['file']).read_bytes()
                require(clip['license']['status']=='unverified' and r['text']==rows[term][lang] and r['spoken']==spoken(rows[term][lang],lang,term), 'QA source/status mismatch')
                require(r['file']==clip['source']['file'] and r['sha256']==clip['source']['sha256']==sha(data) and r['bytes']==len(data) and data.startswith(b'OggS'), 'Bad generated OGG/hash')
    for cid in set(old['events'].values())-{None}:
        require(m['clips'][cid]==old['clips'][cid], 'Original effect metadata changed')
        path=Path(old['clips'][cid]['source']['file']); require((source/path).read_bytes()==(output/path).read_bytes(), 'Original effect bytes changed')
        selected.add(cid)
    require(len(selected)==119 and set(m['clips'])==selected, 'Unexpected selected clips')
    print('QA voice inventory: 116 voice positions, 3 original effects; 101 generated hashes verified; release rights not verified')

def generate(source, output, rows):
    require(output.resolve()!=source.resolve() and source.resolve() not in output.resolve().parents and not output.exists(), 'Refusing to overwrite source/output')
    old=json.loads((source/'audio_manifest.json').read_text(encoding='utf-8'))
    require(set(old['active_languages'])=={'es'} and set(old['voices']['es'])==LEGACY, 'Unexpected ES baseline')
    shutil.copytree(source,output)
    m=json.loads(json.dumps(old)); m['active_languages']=list(LANGUAGES)
    m['voices'].update({lang:{} for lang in LANGUAGES if lang!='es'})
    version=subprocess.check_output(['espeak','--version'],text=True).strip()
    encoder=subprocess.check_output(['ffmpeg','-version'],text=True).splitlines()[0]
    records=[]
    with tempfile.TemporaryDirectory() as t:
        wav=Path(t)/'speech.wav'
        for lang,voice in LANGUAGES.items():
            for term,row in rows.items():
                if lang=='es' and term in LEGACY: continue
                cid='voice.'+lang+'.'+term; relative=f'voice/{lang}/{term}.ogg'; path=output/relative
                path.parent.mkdir(parents=True,exist_ok=True)
                utterance=spoken(row[lang],lang,term)
                subprocess.run(['espeak','-v',voice,'-s','145','-w',str(wav),utterance],check=True)
                subprocess.run(['ffmpeg','-nostdin','-y','-loglevel','error','-i',str(wav),'-map_metadata','-1','-c:a','libvorbis','-q:a','3',str(path)],check=True)
                subprocess.run(['ffmpeg','-nostdin','-v','error','-i',str(path),'-f','null','-'],check=True)
                data=path.read_bytes(); digest=sha(data)
                m['voices'][lang][term]=cid
                m['clips'][cid]={'category':'voice','volume':0.8,'source':{'file':relative,'sha256':digest},'license':{'status':'unverified','identifier':'UNKNOWN','source':version+'; '+encoder+'; approved Master Dictionary row '+row['row'],'notes':'Decision 041 internal QA synthetic draft; no release rights claim; listener review pending'}}
                records.append({'language':lang,'term':term,'row':row['row'],'text':row[lang],'spoken':utterance,'file':relative,'bytes':len(data),'sha256':digest,'voice':voice})
    (output/'audio_manifest.json').write_text(json.dumps(m,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    (output/'qa_voice_provenance.json').write_text(json.dumps({'mode':'QA_ONLY','dictionary_blob':DICT_BLOB,'generator':version,'encoder':encoder,'clips':records},ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    verify(source,output,rows)

if __name__=='__main__':
    p=argparse.ArgumentParser(); p.add_argument('mode',choices=['generate','verify']); p.add_argument('--root',type=Path,default=ROOT); p.add_argument('--output',type=Path,required=True); a=p.parse_args()
    source=a.root/'app/src/main/audio_library'; rows=dictionary(a.root/'docs/localization/MASTER_DICTIONARY.csv')
    (generate if a.mode=='generate' else verify)(source,a.output,rows)
