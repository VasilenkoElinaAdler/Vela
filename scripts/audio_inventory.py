"""VE-C-AUDIO-01 rev2 local reference candidate; not an authorized repository change."""
import csv, hashlib, io, re
LANGS=('es','en','fr','ru')
ID=re.compile(r'[a-z0-9][a-z0-9_.-]*\Z')
RESOURCE_ID=re.compile(r'[a-z][a-z0-9_]*\Z')
SHA=re.compile(r'[a-f0-9]{64}\Z')
def require(ok,message):
    if not ok: raise ValueError(message)
def digest(data): return hashlib.sha256(data).hexdigest()
def parse_dictionary(data, approved_sha256):
    require(isinstance(approved_sha256,str) and SHA.fullmatch(approved_sha256) and digest(data)==approved_sha256,'Unregistered dictionary bytes')
    reader=csv.DictReader(io.StringIO(data.decode('utf-8-sig'),newline=''))
    required={'row','resource_id','kind','status','source','voice_required_planned','voice_id','runtime_use','visibility',*LANGS}
    require(reader.fieldnames and required<=set(reader.fieldnames) and len(reader.fieldnames)==len(set(reader.fieldnames)),'Invalid dictionary schema')
    rows={}; voice={}; numbers=set()
    for r in reader:
        require(None not in r and all(v is not None for v in r.values()),'Malformed CSV row')
        rid=r['resource_id']; number=r['row']; term=r['voice_id']
        require(number.isascii() and number.isdigit() and int(number)>0 and int(number) not in numbers,'Invalid or duplicate row label')
        require(RESOURCE_ID.fullmatch(rid) and rid not in rows,'Duplicate or invalid resource ID')
        require(r['kind'] in ('text','voice') and r['status']=='approved' and r['source'].strip() and all(r[l].strip() for l in LANGS),'Incomplete approval or translation: '+rid)
        require(r['voice_required_planned'] in ('yes','no'),'Unknown voice policy: '+rid)
        if r['voice_required_planned']=='yes':
            require(ID.fullmatch(term) and term not in voice,'Duplicate or invalid voice ID: '+term)
            voice[term]={l:r[l] for l in LANGS}
        else:
            require(not term,'Unapproved voice ID: '+rid)
        numbers.add(int(number)); rows[rid]=r
    require(rows,'Empty dictionary')
    return rows,voice

def expected_slots(voice): return {(lang,term) for lang in LANGS for term in voice}
def text_digest(text): return digest(text.encode('utf-8'))

# Reference implementation: all authority is supplied by the caller from a
# separately registered record. Never derive trusted hashes from candidate inputs.
import copy, json, math, pathlib, subprocess, tempfile, struct, xml.etree.ElementTree as ET
from prepare_audio_assets import read_clip, validate_ogg, MAX_AUDIO_BYTES, MAX_CLIP_BYTES, CATEGORIES
VOICES={'es':'es','en':'en-gb','fr':'fr-fr','ru':'ru'}

def canonical(x): return json.dumps(x,ensure_ascii=False,sort_keys=True,separators=(',',':'),allow_nan=False).encode()
def record_hash(x): return digest(canonical(x))
def strict_json(data):
    def unique(pairs):
        d={}
        for k,v in pairs:
            require(k not in d,'Duplicate JSON key: '+k);d[k]=v
        return d
    def invalid(value): raise ValueError('Non-finite JSON: '+value)
    return json.loads(data,object_pairs_hook=unique,parse_constant=invalid)
def checked_record(data, trusted_hash):
    require(isinstance(trusted_hash,str) and SHA.fullmatch(trusted_hash) and digest(data)==trusted_hash,'Unregistered policy bytes')
    p=strict_json(data)
    require(type(p.get('schema')) is int and p['schema']==1,'Unsupported policy schema')
    return p

def spoken(text,lang,term,overrides):
    rule=overrides.get('voice.'+lang+'.'+term)
    if rule:
        require(rule['text_sha256']==text_digest(text),'Stale pronunciation override: '+term)
        require(isinstance(rule['spoken'],str) and rule['spoken'].strip(),'Empty pronunciation override')
        return rule['spoken']
    return text.lower()

def license_check(r):
    require(isinstance(r,dict) and r.get('status') in ('verified','unverified'),'Invalid rights status')
    require(all(isinstance(r.get(k),str) and r[k].strip() for k in ('identifier','source','notes')),'Missing rights metadata')
    if r['status']=='verified':require(r['identifier'].upper()!='UNKNOWN' and isinstance(r.get('evidence'),str) and r['evidence'].strip(),'Missing rights evidence')

def validate_record(c,cid):
    require(ID.fullmatch(cid) and c['category'] in CATEGORIES,'Invalid clip category/ID: '+cid)
    require(type(c['volume']) in (int,float) and math.isfinite(c['volume']) and 0<=c['volume']<=1,'Invalid volume')
    require(isinstance(c['source'].get('sha256'),str) and SHA.fullmatch(c['source']['sha256']),'Invalid source hash')
    license_check(c['license'])

def plan(dictionary_bytes,policy_bytes,policy_sha,refs_bytes,refs_sha,manifest,profile):
    require(profile in ('qa','preview','release'),'Unknown profile')
    p=checked_record(policy_bytes,policy_sha); refs=checked_record(refs_bytes,refs_sha)
    require(p['references_sha256']==refs_sha,'Wrong reference oracle revision')
    rows,voice=parse_dictionary(dictionary_bytes,p['dictionary_sha256'])
    require(set(refs['voices'])<=set(voice),'Referenced voice removed: '+str(set(refs['voices'])-set(voice)))
    meta=p['localization']; active_resources={k for k,r in rows.items() if not r['runtime_use'].startswith('reference_only')}|set(meta['aliases'])|set(meta['layouts'])
    require(set(refs['resources'])<=active_resources,'Referenced text removed')
    require(set(refs['events'])<=set(p['events']) and all(p['events'][e] is not None for e in refs['events']),'Required event removed')
    require(type(manifest.get('schema')) is int and manifest['schema']==1 and manifest.get('planned_language_count')==len(LANGS),'Invalid source manifest schema')
    active=manifest['active_languages']; voices=manifest['voices']; events=manifest['events']; clips=manifest['clips']
    require(isinstance(active,list) and active and len(active)==len(set(active)) and 'es' in active and set(active)<=set(LANGS),'Invalid active locales')
    require(active==p['active_languages'] and set(voices)==set(active),'Source locales differ from policy')
    require(events==p['events'],'Event map differs from policy')
    slots={(l,t):cid for l,words in voices.items() for t,cid in words.items()}
    expected=expected_slots(voice)
    require(set(slots)<=expected,'Unregistered source voice')
    require(all(cid=='voice.'+l+'.'+t for (l,t),cid in slots.items()),'Wrong voice route')
    effects={x for x in events.values() if x is not None}; selected=set(slots.values())|effects
    require(set(p['source_bindings'])==selected and selected<=set(clips),'Source inventory differs from policy')
    for cid in selected:
        c=clips[cid]; validate_record(c,cid); b=p['source_bindings'][cid]
        require(b['record_sha256']==record_hash(c),'Source record not approved: '+cid)
        require(b['bytes_sha256']==c['source']['sha256'],'Source bytes not approved: '+cid)
        require((cid in effects)==(c['category']!='voice'),'Wrong category: '+cid)
    for (l,t),cid in slots.items():require(p['source_bindings'][cid]['text_sha256']==text_digest(voice[t][l]),'Recording text revision mismatch: '+cid)
    overrides=p['pronunciation']
    for cid in overrides:
        require(cid.startswith('voice.'),'Invalid pronunciation key'); _,l,t=cid.split('.',2)
        require((l,t) in expected,'Unknown pronunciation key: '+cid); spoken(voice[t][l],l,t,overrides)
    if profile=='release':
        require(set(active)==set(LANGS) and set(slots)==expected,'Release missing approved source recording')
        require(all(clips[c]['license']['status']=='verified' for c in selected),'Release rights not verified')
    generated=expected-set(slots) if profile=='qa' else set()
    all_routes=dict(slots); all_routes.update({(l,t):'voice.'+l+'.'+t for l,t in generated})
    langs=list(LANGS) if profile=='qa' else active
    return dict(rows=rows,voice=voice,policy=p,source=slots,generated=generated,effects=effects,selected=selected|set(all_routes.values()),routes=all_routes,active=langs,profile=profile,policy_sha=policy_sha,source_records={cid:copy.deepcopy(clips[cid]) for cid in selected})

# Ogg stream serial is randomized by FFmpeg. For single-stream generated speech,
# normalize only its serial number and page CRC, retaining all codec payloads.
# Never rewrite original recordings. Decode normalized bytes and compare PCM in tests.
_CRC=[]
for i in range(256):
    v=i<<24
    for _ in range(8):v=((v<<1) ^ (0x04c11db7 if v&0x80000000 else 0))&0xffffffff
    _CRC.append(v)
def ogg_crc(page):
    c=0
    for b in page:c=((c<<8)&0xffffffff)^_CRC[((c>>24)^b)&255]
    return c

def normalize_ogg(data):
    validate_ogg(data,'generated'); pos=0; result=bytearray(); serial=data[14:18]; sequence=0
    while pos<len(data):
        n=data[pos+26]; end=pos+27+n+sum(data[pos+27:pos+27+n]); page=bytearray(data[pos:end]); old_crc=struct.unpack_from('<I',page,22)[0];page[22:26]=b'\0'*4
        require(ogg_crc(page)==old_crc and page[14:18]==serial and struct.unpack_from('<I',page,18)[0]==sequence,'Invalid single-stream generated Ogg')
        page[14:18]=b'VELA';struct.pack_into('<I',page,22,ogg_crc(page));result.extend(page);pos=end;sequence+=1
    return bytes(result)

def decode_pcm(path):return subprocess.check_output(['ffmpeg','-nostdin','-v','error','-threads','1','-i',str(path),'-threads','1','-f','s16le','-'])

def synth(text,lang,term,overrides):
    utterance=spoken(text,lang,term,overrides)
    with tempfile.TemporaryDirectory() as d:
        w=pathlib.Path(d)/'v.wav'; o=pathlib.Path(d)/'v.ogg'; n=pathlib.Path(d)/'normalized.ogg'
        subprocess.run(['espeak','-v',VOICES[lang],'-s','145','-w',str(w),utterance],check=True,capture_output=True)
        subprocess.run(['ffmpeg','-nostdin','-y','-loglevel','error','-threads','1','-i',str(w),'-map_metadata','-1','-c:a','libvorbis','-q:a','3',str(o)],check=True,capture_output=True)
        b=normalize_ogg(o.read_bytes());n.write_bytes(b);pcm=decode_pcm(o);require(pcm and pcm==decode_pcm(n),'Normalized speech PCM differs')
        return b

def runtime_record(data,category,volume,license):
    h=digest(data);return dict(path='audio/clips/'+h+'.ogg',category=category,volume=volume,sha256=h,bytes=len(data),license=copy.deepcopy(license))

def build(planned,manifest,library,assets,*,qa_overlay=False,generator=synth):
    require(not (qa_overlay and planned['profile']!='qa'),'Release/preview blocked: QA-only overlay')
    require(planned['profile']!='qa' or qa_overlay,'QA mode must be explicit')
    clips={};packed={};prov=[]
    # Validate all original sources before synthesizing any missing recording.
    for cid in sorted(set(planned['source'].values())|planned['effects']):
        c=manifest['clips'][cid]; require(c==planned['source_records'][cid],'Source record changed after planning: '+cid); b=read_clip(c,cid,library,assets)
        require(digest(b)==planned['policy']['source_bindings'][cid]['bytes_sha256'],'Unapproved source bytes')
        rec=runtime_record(b,c['category'],c['volume'],c['license']);clips[cid]=rec;packed[rec['path']]=b
    for l,t in sorted(planned['generated']):
        cid='voice.'+l+'.'+t;text=planned['voice'][t][l];over=planned['policy']['pronunciation'];b=generator(text,l,t,over);validate_ogg(b,cid)
        lic=dict(status='unverified',identifier='UNKNOWN',source='D041 synthetic QA only',notes='No release rights; pronunciation review pending')
        rec=runtime_record(b,'voice',0.8,lic);clips[cid]=rec;packed[rec['path']]=b
        prov.append(dict(id=cid,language=l,term=t,text=text,spoken=spoken(text,l,t,over),sha256=rec['sha256'],bytes=rec['bytes']))
    rt=dict(schema=1,active_languages=planned['active'],voices={l:{t:cid for (ll,t),cid in planned['routes'].items() if ll==l} for l in planned['active']},events=manifest['events'],clips=clips)
    provenance=dict(schema=1,mode='QA_ONLY' if qa_overlay else 'SOURCE_ONLY',policy_sha256=planned['policy_sha'],generator=subprocess.check_output(['espeak','--version'],text=True).strip() if qa_overlay else None,encoder=subprocess.check_output(['ffmpeg','-version'],text=True).splitlines()[0] if qa_overlay else None,clips=prov)
    check_runtime(rt,packed,planned,provenance)
    return rt,packed,provenance

def check_runtime(rt,packed,p,provenance):
    require(rt.get('schema')==1 and type(rt['schema']) is int,'Invalid runtime schema')
    require(rt['active_languages']==p['active'] and set(rt['voices'])==set(p['active']),'Runtime locale mismatch')
    require({(l,t):c for l,m in rt['voices'].items() for t,c in m.items()}==p['routes'] and rt['events']==p['policy']['events'],'Runtime routes mismatch')
    require(set(rt['clips'])==p['selected'],'Runtime clips mismatch')
    require(provenance['schema']==1 and (all(isinstance(provenance.get(k),str) and provenance[k].strip() for k in ('generator','encoder')) if p['profile']=='qa' else provenance.get('generator') is None and provenance.get('encoder') is None) and provenance['policy_sha256']==p['policy_sha'] and provenance['mode']==('QA_ONLY' if p['profile']=='qa' else 'SOURCE_ONLY'),'Invalid provenance')
    records={r['id']:r for r in provenance['clips']};require(len(records)==len(provenance['clips']) and set(records)=={'voice.'+l+'.'+t for l,t in p['generated']},'Generated provenance mismatch')
    paths=set()
    for cid,c in rt['clips'].items():
        require(set(c)=={'path','category','volume','sha256','bytes','license'},'Incomplete runtime metadata')
        require(c['category'] in CATEGORIES and (c['category']=='voice')==(cid not in p['effects']),'Wrong runtime category')
        require(type(c['volume']) in (float,int) and math.isfinite(c['volume']) and 0<=c['volume']<=1,'Invalid runtime volume')
        license_check(c['license']);h=c['sha256'];require(isinstance(h,str) and SHA.fullmatch(h) and c['path']=='audio/clips/'+h+'.ogg','Invalid runtime path/hash');path=c['path'];paths.add(path)
        require(path in packed,'Missing packed audio');b=packed[path];require(type(c['bytes']) is int and len(b)==c['bytes'] and digest(b)==h,'Packed byte mismatch');validate_ogg(b,cid)
        if cid in records:
            r=records[cid];_,l,t=cid.split('.',2);text=p['voice'][t][l]
            require(c['volume']==0.8 and c['license']==dict(status='unverified',identifier='UNKNOWN',source='D041 synthetic QA only',notes='No release rights; pronunciation review pending') and r==dict(id=cid,language=l,term=t,text=text,spoken=spoken(text,l,t,p['policy']['pronunciation']),sha256=h,bytes=len(b)),'Invalid generated provenance')
        else:
            require(h==p['policy']['source_bindings'][cid]['bytes_sha256'],'Wrong approved runtime recording')
            expected=p['source_records'][cid]
            require(c['category']==expected['category'] and c['volume']==expected['volume'] and c['license']==expected['license'],'Runtime source metadata changed: '+cid)
    require(paths==set(packed),'Extra packed bytes');require(sum(map(len,packed.values()))<=MAX_AUDIO_BYTES,'Audio size limit')
    if p['profile']=='release':require(all(c['license']['status']=='verified' for c in rt['clips'].values()),'Release rights blocked')
    return True

def decoded(text):return (text or '').replace(r'\n','\n').replace(r"\'","'").replace(r'\"','"')
def validate_xml(rows,policy,xml_by_lang):
    require(set(xml_by_lang)==set(LANGS),'Missing XML locale')
    meta=policy['localization']; refs={k for k,r in rows.items() if r['runtime_use'].startswith('reference_only')}
    require(refs==set(meta['reference_only']) and all(rows[k]['visibility']=='reference' for k in refs),'Reference classification differs from approval')
    for l,xml in xml_by_lang.items():
        root=ET.fromstring(xml);require(root.tag=='resources','Invalid resource root')
        require(not any(e.tag in ('plurals','string-array','array') or (e.tag=='item' and e.get('type')=='string') for e in root),'Unsupported localized resource')
        elements=root.findall('string');require(all(e.get('name') and not len(e) for e in elements),'Unsupported styled string');actual={e.attrib['name']:decoded(e.text) for e in elements};require(len(elements)==len(actual),'Duplicate resource')
        expected={k:r[l] for k,r in rows.items() if k not in refs}
        for k,parts in meta['aliases'].items():
            require(k not in expected and parts and all(x in expected for x in parts),'Invalid alias');expected[k]='\n'.join(expected[x] for x in parts)
        for k,target in meta['layouts'].items():
            require(k not in expected and target in expected and k in actual,'Invalid layout');require(actual[k].replace('\n',' ')==expected[target],'Layout changes wording: '+k)
        require(set(actual)==set(expected)|set(meta['layouts']),'Missing/extra XML resource: '+l)
        require(all(actual[k]==v for k,v in expected.items()),'XML translation mismatch: '+l)
    return True

# Production adapters read only reviewed metadata. No CLI switches to mint
# approved hashes, no default fallback to the current candidate's dictionary.
POLICY_FILE='docs/localization/audio-inventory-approval.json'
REFERENCE_FILE='docs/localization/audio-required-references.json'
CONTROL_FILE='docs/VERSION_C_CONTROL.md'
MARKER_BEGIN='<!-- VELA_AUDIO_SCOPE_V1_BEGIN -->'
MARKER_END='<!-- VELA_AUDIO_SCOPE_V1_END -->'
DICTIONARY_FILE='docs/localization/MASTER_DICTIONARY.csv'

def registration(text):
    require(text.count(MARKER_BEGIN)==text.count(MARKER_END)==1,'Missing or ambiguous reviewed audio registration')
    block=text.split(MARKER_BEGIN,1)[1].split(MARKER_END,1)[0].strip()
    require(block.startswith('```json\n') and block.endswith('\n```'),'Invalid audio registration block')
    rec=strict_json(block[8:-4]);require(rec.get('schema')==1 and rec.get('task')=='VE-C-AUDIO-01' and rec.get('revision')==2,'Wrong audio scope registration')
    pins=rec['policy_files'];require(set(pins)=={POLICY_FILE,REFERENCE_FILE} and all(isinstance(h,str) and SHA.fullmatch(h) for h in pins.values()),'Invalid registered file pins')
    return rec

# Later owner-approved data revisions are appended in the existing reviewed
# docs-only control route. The initial pinned files stay immutable. This lets a
# new dictionary OR replacement recording/effect be registered before its
# functional candidate is admitted; the existing C inputs still work meanwhile.
DATA_BEGIN='<!-- VELA_AUDIO_DATA_V1_BEGIN -->'
DATA_END='<!-- VELA_AUDIO_DATA_V1_END -->'

def data_revisions(text):
    require(text.count(DATA_BEGIN)==text.count(DATA_END)<=1,'Ambiguous audio data registry')
    if DATA_BEGIN not in text:return []
    block=text.split(DATA_BEGIN,1)[1].split(DATA_END,1)[0].strip()
    require(block.startswith('```json\n') and block.endswith('\n```'),'Invalid audio data registry')
    data=strict_json(block[8:-4]);require(set(data)=={'schema','entries'} and data['schema']==1 and isinstance(data['entries'],list),'Invalid audio data schema')
    seen=set()
    for entry in data['entries']:
        require(set(entry)=={'decision','policy','references','policy_sha256','references_sha256'} and isinstance(entry['decision'],str) and entry['decision'].strip(),'Missing approved data identity')
        require(digest(canonical(entry['policy']))==entry['policy_sha256'] and digest(canonical(entry['references']))==entry['references_sha256'],'Audio data revision digest mismatch')
        require(entry['policy_sha256'] not in seen,'Duplicate data revision');seen.add(entry['policy_sha256'])
    return data['entries']

def load_registry(root, trusted_registration=None):
    text=(root/CONTROL_FILE).read_text(encoding='utf-8');local=registration(text)
    if trusted_registration is not None:require(local==trusted_registration,'Candidate modified independent audio registration')
    records=[]
    for path in (POLICY_FILE,REFERENCE_FILE):
        data=(root/path).read_bytes();require(digest(data)==local['policy_files'][path],'Unregistered audio metadata bytes: '+path)
        record=strict_json(data);require(set(record)=={'schema','entries'} and type(record['schema']) is int and record['schema']==1 and isinstance(record['entries'],dict) and record['entries'],'Invalid metadata registry: '+path)
        records.append(record['entries'])
    policies,refs=records;require(set(policies)==set(refs),'Incomplete policy/reference registrations')
    pairs=[(h,p,refs[h]) for h,p in policies.items()]
    for entry in data_revisions(text):pairs.append((entry['policy']['dictionary_sha256'],entry['policy'],entry['references']))
    seen=set()
    for h,p,ref in pairs:
        require(SHA.fullmatch(h) and p.get('dictionary_sha256')==h and p.get('references_sha256')==digest(canonical(ref)),'Invalid dictionary/reference binding')
        require(type(ref.get('schema')) is int and ref['schema']==1,'Invalid reference schema')
        require(isinstance(ref.get('source_sha'),str) and re.fullmatch(r'[0-9a-f]{40}',ref['source_sha']),'Missing reference source identity')
        for k in ('resources','voices','events'):
            vals=ref[k];require(isinstance(vals,list) and len(vals)==len(set(vals)) and all(isinstance(v,str) and ID.fullmatch(v) for v in vals),'Invalid reference list: '+k)
        ph=digest(canonical(p));require(ph not in seen,'Duplicate approved audio policy');seen.add(ph)
    return pairs

def actual_xml(root):
    res=root/'app/src/main/res';allowed={'values' if l=='es' else 'values-'+l:l for l in LANGS};result={}
    for directory in sorted(res.glob('values*')):
        merged=ET.Element('resources')
        for f in sorted(directory.glob('*.xml')):
            x=ET.parse(f).getroot()
            for e in x:
                if e.tag in ('string','plurals','string-array','array') or (e.tag=='item' and e.get('type')=='string'):
                    require(directory.name in allowed,'Unreviewed qualifier: '+str(f));merged.append(e)
        if directory.name in allowed:result[allowed[directory.name]]=ET.tostring(merged,encoding='utf-8')
    return result

def verify_source_references(root,ref,all_refs):
    # Conservative source check complements, not replaces, independently
    # reviewed dynamic route coverage and instrumentation. Historical known IDs
    # are included so dropping an entry from the current oracle cannot hide a
    # remaining literal reference to it.
    src=root/'app/src/main'; files=sorted((src/'java').rglob('*.kt')); require(files,'Missing Kotlin source')
    kotlin='\n'.join(f.read_text(encoding='utf-8') for f in files)
    xml='\n'.join(f.read_text(encoding='utf-8') for f in [src/'AndroidManifest.xml',*sorted((src/'res').rglob('*.xml'))])
    strings=set(re.findall(r'\bR\.string\.([A-Za-z0-9_]+)',kotlin))|set(re.findall(r'@string/([A-Za-z0-9_]+)',xml))
    require(strings<=set(ref['resources']),'Unregistered or removed source string reference: '+str(sorted(strings-set(ref['resources']))))
    literals=set(re.findall(r'"([a-z0-9][a-z0-9_.-]*)"',kotlin))
    for kind in ('voices','events'):
        known={v for rr in all_refs for v in rr[kind]}
        require((known&literals)<=set(ref[kind]),'Removed source '+kind+' reference: '+str(sorted((known&literals)-set(ref[kind]))))
    return strings

def registered_inputs(root, *, check_source=True, manifest=None):
    root=pathlib.Path(root);pairs=load_registry(root)
    data=(root/DICTIONARY_FILE).read_bytes();h=digest(data)
    choices=[(p,ref) for dh,p,ref in pairs if dh==h]
    require(choices,'Unregistered dictionary bytes')
    actual=strict_json((root/'app/src/main/audio_library/audio_manifest.json').read_bytes())
    # A caller's alternate library may not replace the authority's source manifest.
    if manifest is not None:require(manifest==actual,'Source manifest differs from registered checkout')
    # Newest reviewed revision that matches actual selected manifest and exact
    # dictionary. Matching the original selected bytes remains necessary.
    for p,ref in reversed(choices):
        pb=canonical(p);rb=canonical(ref)
        try:plan(data,pb,digest(pb),rb,digest(rb),actual,'preview')
        except (ValueError,TypeError,KeyError,AttributeError):continue
        if check_source:verify_source_references(root,ref,[r for _,_,r in pairs])
        return data,pb,digest(pb),rb,digest(rb)
    raise ValueError('No approved source inventory matches current dictionary and manifest')

def registered_plan(root,manifest,profile):
    root=pathlib.Path(root);p=plan(*registered_inputs(root,manifest=manifest),manifest,profile)
    validate_xml(p['rows'],p['policy'],actual_xml(root));return p
