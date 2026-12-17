"""Independent frozen Handover regression fixtures; never production approvals.
The original archive is read from an exact public Git object, or an exact local
copy with the same digest. The baseline source assets come from frozen C00.
"""
import sys,pathlib,unittest,copy,csv,io,json,tempfile,shutil,concurrent.futures,xml.etree.ElementTree as ET,subprocess,os,zipfile,tarfile
import audio_inventory as a,prepare_audio_assets as old,audio_android_oracle as oracle
REPO=pathlib.Path(__file__).resolve().parents[1]
BASE_SHA='9ee08862360e2eb649983019a5499c1089139715'
ARCHIVE_SHA='af254a7b2bd940b4f30914a59258e2c540ece795'
ARCHIVE_PATH='design/version-c-handover/VE-C-AUDIO-01_rev2_Corrected_Handover.zip'
ARCHIVE_DIGEST='e479ab11e0f57941ea88c04f18a596c8125d06c3dfdbf51bd5e54f9618022676'
local=os.environ.get('VELA_AUDIO_TEST_HANDOVER')
archive=pathlib.Path(local).read_bytes() if local else subprocess.check_output(['git','show',ARCHIVE_SHA+':'+ARCHIVE_PATH],cwd=REPO)
a.require(a.digest(archive)==ARCHIVE_DIGEST,'Frozen test handover mismatch')
with zipfile.ZipFile(io.BytesIO(archive)) as z:
    a.require(z.testzip() is None,'Corrupt frozen test handover')
    F={pathlib.PurePosixPath(n).name:z.read(n) for n in z.namelist() if '/fixtures/' in n and not n.endswith('/')}
BASE=F['BASE_dictionary.csv'];C05=F['C05_dictionary.csv'];M=a.strict_json(F['BASE_audio_manifest.json'])
BR,BV=a.parse_dictionary(BASE,'63c1e14fc3e4462693599da48b2da14d3bc53544285f4ed694d0a056fa7fe1f1');CR,CV=a.parse_dictionary(C05,'083e7d7f10c0db575b45f88b79f832296c405218e8b2a37ee7fc58c30a126e24')
TEMP=tempfile.TemporaryDirectory(prefix='vela-audio-fixtures-');FIX=pathlib.Path(TEMP.name)
with tarfile.open(fileobj=io.BytesIO(subprocess.check_output(['git','archive',BASE_SHA,'app/src/main/assets','app/src/main/audio_library','app/src/main/res','design/VELA_M03_HANDOVER_v1.0.0.zip'],cwd=REPO))) as tar:
    tar.extractall(FIX,filter='data')
LIB=FIX/'app/src/main/audio_library';ASSETS=FIX/'app/src/main/assets'
old.M03_HANDOVER=FIX/'design/VELA_M03_HANDOVER_v1.0.0.zip'
BASE_REQUIRED='proa popa babor estribor timon foque vela_mayor casco orza botavara mastil cenida traves largo empopada m04.question m04.target m05.question m05.choose m06.question m06.virada m06.trasluchada m07.cazada m07.intermedia m07.lascada reaction.bravo reaction.ups reaction.streak reaction.complete'.split()
C05_REQUIRED=BASE_REQUIRED+'m06.quality.tack.question m06.quality.tack.moderate m06.quality.tack.accentuated m06.quality.gybe.question m06.quality.gybe.controlled m06.quality.gybe.abrupt m06.explain.tack m06.explain.tack_loss m06.explain.gybe m06.explain.gybe_abrupt'.split()
EVENTS='answer.correct answer.wrong seagull.ups seagull.streak mission.complete'.split()
ALIASES={k:[v] for k,v in {'title':'app_name','regata_locked':'regata','mission_failed':'parts_no_lives','finish':'mission_view_result','retry':'parts_practice','progress_attempt_stars':'progress_tasks','parts_title':'mission_top_title'}.items()};ALIASES['m04_steer_prompt']=['m04_steer_move','m04_steer_target']
LAYOUTS='mission_restart_confirm save_error parts_asset_error mission_prerequisite m05_title m06_title m06_question'.split(); NEW_LAYOUTS='m06_explain_gybe m06_explain_gybe_abrupt m06_explain_tack m06_explain_tack_loss m06_quality_gybe_question m06_quality_tack_question'.split()
BASE_XML={l:(FIX/'app/src/main/res'/('values' if l=='es' else 'values-'+l)/'strings.xml').read_bytes() for l in a.LANGS}
ORIG={k:old.read_clip(c,k,LIB,ASSETS) for k,c in M['clips'].items()}
OV={'voice.en.proa':{'text_sha256':a.text_digest(BV['proa']['en']),'spoken':"[[b'aU]]"},'voice.en.m04.target':{'text_sha256':a.text_digest(BV['m04.target']['en']),'spoken':"[[b'aU]] to the mark"}}
def encode(rows):
 s=io.StringIO();w=csv.DictWriter(s,fieldnames=list(rows[0]));w.writeheader();w.writerows(rows);return s.getvalue().encode()
def rows(data=C05):return copy.deepcopy(list(a.parse_dictionary(data,a.digest(data))[0].values()))
def policy(data,m=M,required=C05_REQUIRED,layout=LAYOUTS+NEW_LAYOUTS,overrides=OV):
 rs,v=a.parse_dictionary(data,a.digest(data)); bindings={}
 selected={c for words in m['voices'].values() for c in words.values()}|{c for c in m['events'].values() if c is not None}
 for cid in selected:
  c=m['clips'][cid]; bindings[cid]=dict(record_sha256=a.record_hash(c),bytes_sha256=c['source']['sha256'])
  if c['category']=='voice':_,l,t=cid.split('.',2);bindings[cid]['text_sha256']=a.text_digest(v[t][l])
 # fixed independently enumerated oracle, not inferred from mutated data
 ref=a.canonical(dict(schema=1,voices=required,resources=['m06_question','app_name'],events=EVENTS));rh=a.digest(ref)
 p=dict(schema=1,dictionary_sha256=a.digest(data),references_sha256=rh,active_languages=m['active_languages'],events=m['events'],source_bindings=bindings,pronunciation=overrides,localization={'reference_only':[k for k,r in rs.items() if r['runtime_use'].startswith('reference_only')],'aliases':ALIASES,'layouts':{'layout_'+k:k for k in layout}})
 b=a.canonical(p);return b,a.digest(b),ref,rh

def plan(data=C05,m=M,profile='qa',**kw):return a.plan(data,*policy(data,m,**kw),m,profile)
def xml_fixture(p):
 # Synthetic XML deltas, not exact live C05 files.
 out={};meta=p['policy']['localization']
 for l in a.LANGS:
  root=ET.Element('resources');expected={k:r[l] for k,r in p['rows'].items() if k not in meta['reference_only']}
  for k,parts in ALIASES.items():expected[k]='\n'.join(expected[x] for x in parts)
  for k,target in meta['layouts'].items():expected[k]=expected[target]
  for k,v in expected.items():ET.SubElement(root,'string',name=k).text=v
  out[l]=ET.tostring(root,encoding='utf-8')
 return out

def add(data,count):
 r=rows(data)
 for i in range(count):
  x=copy.deepcopy(r[-1]);x.update(row=str(1000+i*13),resource_id=f'fixture_extra_{i}',voice_id=f'fixture.extra.{i}',source='LOCAL TEST ONLY');x.update(dict(zip(a.LANGS,[f'Prueba número {i+1}',f'Test number {i+1}',f'Essai numéro {i+1}',f'Проверка номер {i+1}'])));r.append(x)
 return encode(r)
CACHE={}
def cached(text,l,t,o):
 key=(text,l,t,a.spoken(text,l,t,o))
 if key not in CACHE:CACHE[key]=a.synth(text,l,t,o)
 return CACHE[key]
def build(p,m=M,lib=LIB):return a.build(p,m,lib,ASSETS,qa_overlay=True,generator=cached)
class Test(unittest.TestCase):
 @classmethod
 def setUpClass(cls):
  assert (LIB/'audio_manifest.json').read_bytes()==F['BASE_audio_manifest.json']
  cls.p=plan();print('Generating exact C05 QA pack',flush=True)
  with concurrent.futures.ThreadPoolExecutor(max_workers=4) as ex:list(ex.map(lambda lt:cached(CV[lt[1]][lt[0]],*lt,OV),sorted(cls.p['generated'])))
  cls.rt,cls.pack,cls.prov=build(cls.p)
  print('C05 selected',len(cls.rt['clips']),'generated',len(cls.prov['clips']),'bytes',sum(map(len,cls.pack.values())),flush=True)
 def test_01_base_and_c05(self):
  b=plan(BASE,required=BASE_REQUIRED,layout=LAYOUTS);r,pk,pr=build(b);self.assertEqual(len(r['clips']),119);self.assertEqual(len(self.rt['clips']),159)
  self.assertTrue(a.validate_xml(b['rows'],b['policy'],a.actual_xml(FIX)));self.assertTrue(a.validate_xml(self.p['rows'],self.p['policy'],{l:F[f'C05_strings_{l}.xml'] for l in a.LANGS}))
  for k,v in ORIG.items():self.assertEqual(v,self.pack[self.rt['clips'][k]['path']])
  self.assertEqual(len(old.mission_art(ASSETS)),6)
 def test_02_swap_source(self):
  m=copy.deepcopy(M);m['clips']['voice.es.proa']['source']=copy.deepcopy(m['clips']['voice.es.popa']['source'])
  with self.assertRaisesRegex(ValueError,'Source record not approved'):a.plan(C05,*policy(C05),m,'qa')
 def test_03_dictionary_tamper(self):
  with self.assertRaisesRegex(ValueError,'Unregistered dictionary'):a.plan(add(C05,1),*policy(C05),M,'qa')
 def test_04_policy_tamper(self):
  b,h,r,rh=policy(C05);p=json.loads(b);p['source_bindings']['voice.es.proa']['bytes_sha256']='0'*64
  with self.assertRaisesRegex(ValueError,'Unregistered policy'):a.plan(C05,a.canonical(p),h,r,rh,M,'qa')
 def test_05_required_voice(self):
  with self.assertRaisesRegex(ValueError,'Referenced voice removed'):plan(encode([x for x in rows() if x['voice_id']!='m06.question']))
 def test_06_required_event(self):
  m=copy.deepcopy(M);m['events']['mission.complete']=None
  with self.assertRaisesRegex(ValueError,'Required event removed'):plan(m=m)
 def test_07_required_text(self):
  with self.assertRaisesRegex(ValueError,'Referenced text removed'):plan(encode([x for x in rows() if x['resource_id']!='app_name']))
 def test_08_runtime_negative(self):
  for mut in [lambda r:r.update(schema=999),lambda r:r.update(active_languages=['es']),lambda r:r['clips']['feedback.correct'].update(category='voice'),lambda r:r['clips']['voice.es.proa'].clear(),lambda r:r['clips']['voice.es.proa'].update(bytes=1),lambda r:r['clips']['voice.es.proa'].update(path='../x.ogg'),lambda r:r['clips']['voice.es.proa'].update(volume=float('nan')),lambda r:r['clips']['voice.es.proa']['license'].clear(),lambda r:r['voices']['ru'].pop('m06.question')]:
   with self.subTest(mut=mut):
    r=copy.deepcopy(self.rt);mut(r)
    with self.assertRaises((ValueError,KeyError)):a.check_runtime(r,self.pack,self.p,self.prov)
 def test_09_runtime_swap(self):
  r=copy.deepcopy(self.rt);r['clips']['voice.es.proa']=r['clips']['voice.es.popa']
  with self.assertRaisesRegex(ValueError,'Wrong approved runtime'):a.check_runtime(r,self.pack,self.p,self.prov)
 def test_10_provenance(self):
  r=copy.deepcopy(self.prov);r['clips'][0]['text']='wrong'
  with self.assertRaisesRegex(ValueError,'Invalid generated provenance'):a.check_runtime(self.rt,self.pack,self.p,r)
 def test_11_pronunciation(self):
  for t in ['proa','m04.target']:
   data=rows();next(x for x in data if x['voice_id']==t)['en']='Completely new text';d=encode(data)
   with self.assertRaisesRegex(ValueError,'Stale pronunciation'):plan(d)
   q=plan(d,overrides={});self.assertEqual(a.spoken('Completely new text','en',t,q['policy']['pronunciation']),'completely new text')
 def test_12_independent_encodes(self):
  for l in a.LANGS:
   t='m06.quality.tack.question';text=CV[t][l];x=a.synth(text,l,t,{});y=a.synth(text,l,t,{})
   self.assertEqual(x,y,l);self.assertNotEqual(x,a.synth(text+' '+{'es':'Otra vez','en':'Again','fr':'Encore','ru':'Ещё раз'}[l],l,t,{}),l)
 def test_13_source_replacements_four_languages(self):
  for l in a.LANGS:
   with tempfile.TemporaryDirectory() as d:
    lib=pathlib.Path(d)/'lib';shutil.copytree(LIB,lib);m=copy.deepcopy(M);t='m06.quality.tack.question';cid='voice.'+l+'.'+t
    w=lib/'test.wav';o=lib/'replacement.ogg';subprocess.run(['espeak','-v',a.VOICES[l],'-s','123','-w',str(w),CV[t][l]],check=True,capture_output=True);subprocess.run(['ffmpeg','-nostdin','-y','-loglevel','error','-i',str(w),'-c:a','libvorbis',str(o)],check=True);new=o.read_bytes();self.assertNotEqual(new,cached(CV[t][l],l,t,OV));w.unlink()
    m['voices'].setdefault(l,{})[t]=cid
    if l not in m['active_languages']:m['active_languages'].append(l)
    m['clips'][cid]=dict(category='voice',volume=0.8,source=dict(file='replacement.ogg',sha256=a.digest(new)),license=dict(status='unverified',identifier='UNKNOWN',source='test surrogate',notes='not actual studio rights'))
    p=plan(m=m);rt,packed,prov=build(p,m,lib);self.assertEqual(set(rt['clips']),set(self.rt['clips']));self.assertEqual(packed[rt['clips'][cid]['path']],new);self.assertEqual(len(prov['clips']),len(self.prov['clips'])-1);self.assertEqual({k for k in rt['clips'] if rt['clips'][k]['sha256']!=self.rt['clips'][k]['sha256']},{cid})
    o.write_bytes(new+b'broken');called=[]
    with self.assertRaises(ValueError):a.build(p,m,lib,ASSETS,qa_overlay=True,generator=lambda *args:called.append(args))
    self.assertFalse(called)
  # Real registered-input adapter: append a new approved source revision with
  # the SAME dictionary hash while retaining the prior source plan.
  with tempfile.TemporaryDirectory() as d:
   root=pathlib.Path(d); source=root/'app/src/main/audio_library';source.mkdir(parents=True)
   for path in (a.POLICY_FILE,a.REFERENCE_FILE):
    f=root/path;f.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(REPO/path,f)
   # Use the frozen initial plan even after later content revisions.
   control=root/a.CONTROL_FILE;control.parent.mkdir(parents=True,exist_ok=True)
   control.write_text(a.MARKER_BEGIN+'\n```json\n'+json.dumps(a.registration((REPO/a.CONTROL_FILE).read_text()))+'\n```\n'+a.MARKER_END+'\n')
   (root/a.DICTIONARY_FILE).write_bytes(BASE)
   (source/'audio_manifest.json').write_bytes(a.canonical(M));data=BASE
   _,pb,ph,rb,rh=a.registered_inputs(root,check_source=False);oldp=a.strict_json(pb);m=copy.deepcopy(M)
   # Simulate approval of a new source file for an existing ES voice without changing text.
   cid='voice.es.proa';record=m['clips'][cid];record['source']=dict(file='replacement.ogg',sha256=a.digest(b'fixture only'))
   newp=copy.deepcopy(oldp);newp['source_bindings'][cid]['record_sha256']=a.record_hash(record);newp['source_bindings'][cid]['bytes_sha256']=record['source']['sha256']
   entry=dict(decision='TEST ONLY',policy=newp,references=a.strict_json(rb),policy_sha256=a.digest(a.canonical(newp)),references_sha256=rh)
   doc=root/a.CONTROL_FILE;doc.write_text(doc.read_text()+'\n'+a.DATA_BEGIN+'\n```json\n'+json.dumps({'schema':1,'entries':[entry]})+'\n```\n'+a.DATA_END+'\n')
   self.assertEqual(a.registered_inputs(root,check_source=False)[2],ph)
   (source/'audio_manifest.json').write_bytes(a.canonical(m))
   self.assertEqual(a.registered_inputs(root,check_source=False)[2],entry['policy_sha256'])
   m['clips'][cid]['source']['sha256']='0'*64;(source/'audio_manifest.json').write_bytes(a.canonical(m))
   with self.assertRaisesRegex(ValueError,'No approved source inventory'):a.registered_inputs(root,check_source=False)
 def test_14_add_remove_and_stage(self):
  d=add(C05,7);p=plan(d);rt,packed,prov=build(p);self.assertEqual(len(rt['clips']),187);self.assertEqual(len(set(rt['clips'])-set(self.rt['clips'])),28);self.assertTrue(a.validate_xml(p['rows'],p['policy'],xml_fixture(p)))
  d2=encode([x for x in rows(d) if x['voice_id'] not in {'fixture.extra.1','fixture.extra.4'}]);q=plan(d2);r2,pk2,pv2=build(q);self.assertEqual(len(r2['clips']),179);self.assertEqual(len(set(rt['clips'])-set(r2['clips'])),8);self.assertTrue(a.validate_xml(q['rows'],q['policy'],xml_fixture(q)))
  with tempfile.TemporaryDirectory() as tmp:
   for name,r,pk in [('large',rt,packed),('small',r2,pk2)]:
    folder=pathlib.Path(tmp)/name
    for path,b in pk.items():f=folder/path;f.parent.mkdir(parents=True,exist_ok=True);f.write_bytes(b)
    self.assertEqual({str(x.relative_to(folder)):x.read_bytes() for x in (folder/'audio/clips').glob('*.ogg')},pk)
  print('Expansion 159 -> 187; exclusion -> 179; exact route sets PASS',flush=True)
 def test_15_source_slot_exclusion(self):
  with tempfile.TemporaryDirectory() as d:
   lib=pathlib.Path(d)/'lib';shutil.copytree(LIB,lib);data=add(C05,1);m=copy.deepcopy(M);cid='voice.es.fixture.extra.0';b=a.synth('Prueba número 1','es','fixture.extra.0',{});(lib/'extra.ogg').write_bytes(b);m['voices']['es']['fixture.extra.0']=cid;m['clips'][cid]=dict(category='voice',volume=0.8,source=dict(file='extra.ogg',sha256=a.digest(b)),license=dict(status='unverified',identifier='UNKNOWN',source='test',notes='fixture'))
   p=plan(data,m);r,pk,pr=build(p,m,lib);self.assertIn(cid,r['clips']);m['voices']['es'].pop('fixture.extra.0');q=plan(C05,m);r2,pk2,pr2=build(q,m,lib);self.assertNotIn(cid,r2['clips']);self.assertEqual((lib/'extra.ogg').read_bytes(),b);self.assertNotIn(r['clips'][cid]['path'],pk2)
 def test_16_release(self):
  with self.assertRaisesRegex(ValueError,'Release missing'):plan(profile='release')
  with self.assertRaisesRegex(ValueError,'QA-only'):a.build(plan(profile='preview'),M,LIB,ASSETS,qa_overlay=True)
 def test_17_xml_negative(self):
  xml=xml_fixture(self.p);r=ET.fromstring(xml['es']);next(e for e in r.findall('string') if e.attrib['name']=='layout_m06_explain_gybe').text='wrong wording';xml['es']=ET.tostring(r)
  with self.assertRaisesRegex(ValueError,'Layout changes wording'):a.validate_xml(self.p['rows'],self.p['policy'],xml)
 def test_18_missing_extra_assets(self):
  p=dict(self.pack);p['audio/clips/unexpected.ogg']=b'bad'
  with self.assertRaisesRegex(ValueError,'Extra packed'):a.check_runtime(self.rt,p,self.p,self.prov)
  p=dict(self.pack);p.pop(next(iter(p)))
  with self.assertRaisesRegex(ValueError,'Missing packed'):a.check_runtime(self.rt,p,self.p,self.prov)
 def test_19_text_edits(self):
  for l in a.LANGS:
   r=rows();t='m06.quality.tack.question';next(x for x in r if x['voice_id']==t)[l]+=' '+{'es':'Otra vez','en':'Again','fr':'Encore','ru':'Ещё раз'}[l];p=plan(encode(r));rt,packed,prov=build(p);self.assertEqual({k for k in rt['clips'] if rt['clips'][k]['sha256']!=self.rt['clips'][k]['sha256']},{'voice.'+l+'.'+t})
  r=rows();next(x for x in r if x['resource_id']=='m06_stage2_prompt')['es']+=' Prueba.';p=plan(encode(r));rt,packed,prov=build(p);self.assertEqual(packed,self.pack)
 def test_20_source_integrity(self):
  for cid,b in ORIG.items():self.assertEqual(old.read_clip(M['clips'][cid],cid,LIB,ASSETS),b)
 def test_21_runtime_metadata_tamper(self):
  for mut in [lambda c:c.update(volume=0.1),lambda c:c.update(license={'status':'verified','identifier':'fake','source':'test','notes':'fake','evidence':'fake'})]:
   r=copy.deepcopy(self.rt);mut(r['clips']['voice.es.proa'])
   with self.assertRaisesRegex(ValueError,'Runtime source metadata changed'):a.check_runtime(r,self.pack,self.p,self.prov)
 def test_22_zero_generated_overlay_release_blocked(self):
  # Fully selected, simulated verified rights ONLY in the fixture; no rights assertion.
  with tempfile.TemporaryDirectory() as d:
   lib=pathlib.Path(d)/'lib';shutil.copytree(LIB,lib);m=copy.deepcopy(M);m['active_languages']=list(a.LANGS);m['voices']={l:{} for l in a.LANGS}
   for l in a.LANGS:
    for t in CV:
     cid='voice.'+l+'.'+t;m['voices'][l][t]=cid
     if cid not in m['clips']:
      b=self.pack[self.rt['clips'][cid]['path']];f=lib/(cid+'.ogg');f.write_bytes(b);m['clips'][cid]=dict(category='voice',volume=0.8,source=dict(file=f.name,sha256=a.digest(b)),license={})
   for c in m['clips'].values():c['license']=dict(status='verified',identifier='TEST ONLY',source='fixture',notes='not actual rights',evidence='TEST ONLY')
   p=plan(m=m);self.assertEqual(p['generated'],set());rt,pk,pr=build(p,m,lib);self.assertEqual(pr['mode'],'QA_ONLY');self.assertEqual(pr['clips'],[])
   release=plan(m=m,profile='release')
   with self.assertRaisesRegex(ValueError,'QA-only'):a.build(release,m,lib,ASSETS,qa_overlay=True)
   rt,pk,pr=a.build(release,m,lib,ASSETS);self.assertEqual(pr['mode'],'SOURCE_ONLY')
   with self.assertRaisesRegex(ValueError,'Invalid provenance'):a.check_runtime(rt,pk,release,dict(pr,mode='QA_ONLY'))
 def test_23_old_source_record_after_plan(self):
  m=copy.deepcopy(M);m['clips']['voice.es.proa']['source']=copy.deepcopy(m['clips']['voice.es.popa']['source'])
  with self.assertRaisesRegex(ValueError,'changed after planning'):build(self.p,m)
 def test_24_independent_full_generation(self):
  # Every generated C05 slot independently encoded again, without using CACHE.
  with concurrent.futures.ThreadPoolExecutor(max_workers=4) as ex:
   results=list(ex.map(lambda lt:(lt,a.synth(CV[lt[1]][lt[0]],*lt,OV)),sorted(self.p['generated'])))
  for (l,t),b in results:self.assertEqual(b,self.pack[self.rt['clips']['voice.'+l+'.'+t]['path']],(l,t))
  print('Independent full re-encode:',len(results),'byte-identical normalized OGGs; PCM preservation verified by synth',flush=True)
 def test_25_size_limits(self):
  # Existing per-clip guard and aggregate guard via actual selected bytes.
  with self.assertRaisesRegex(ValueError,'Size limit'):old.validate_ogg(b'X'*(old.MAX_CLIP_BYTES+1),'oversized')
  original=a.MAX_AUDIO_BYTES
  try:
   a.MAX_AUDIO_BYTES=sum(map(len,self.pack.values()))-1
   with self.assertRaisesRegex(ValueError,'Audio size limit'):a.check_runtime(self.rt,self.pack,self.p,self.prov)
  finally:a.MAX_AUDIO_BYTES=original
 def test_26_actual_staging_and_verify(self):
  with tempfile.TemporaryDirectory() as d:
   out=pathlib.Path(d)/'staged';old.stage_assets(ASSETS,out,self.rt,self.pack)
   self.assertEqual(old.verify_staged(ASSETS,out,self.rt,self.pack),self.rt)
   (out/'extra.ogg').write_bytes(b'bad')
   with self.assertRaisesRegex(ValueError,'Unexpected staged asset'):old.verify_staged(ASSETS,out,self.rt,self.pack)
   # Regenerating a marked Gradle output must remove obsolete assets.
   old.stage_assets(ASSETS,out,self.rt,self.pack);self.assertFalse((out/'extra.ogg').exists())
   self.assertEqual(old.verify_staged(ASSETS,out,self.rt,self.pack),self.rt)
   (out/'.vela-generated').unlink()
   with self.assertRaisesRegex(ValueError,'Refusing to overwrite'):old.stage_assets(ASSETS,out,self.rt,self.pack)
 def test_27_json_and_qualifier_guard(self):
  with self.assertRaisesRegex(ValueError,'Duplicate JSON'):a.strict_json('{"schema":1,"schema":1}')
  with tempfile.TemporaryDirectory() as d:
   root=pathlib.Path(d);path=root/'app/src/main/res/values-es-rES';path.mkdir(parents=True);(path/'strings.xml').write_text('<resources><string name="a">a</string></resources>')
   with self.assertRaisesRegex(ValueError,'Unreviewed qualifier'):a.actual_xml(root)
 def test_28_android_oracle_independent_of_runtime(self):
  b=a.canonical(self.prov);o=oracle.expected_android(self.p,M,LIB,ASSETS,b,a.digest(b))
  self.assertEqual(o['voices'],self.rt['voices']);self.assertEqual(o['events'],self.rt['events']);self.assertEqual(set(o['clips']),set(self.rt['clips']))
  for cid,c in o['clips'].items():self.assertEqual(c,{k:self.rt['clips'][cid][k] for k in ('category','sha256','bytes')})
  with self.assertRaisesRegex(ValueError,'Untrusted generation'):oracle.expected_android(self.p,M,LIB,ASSETS,b,'0'*64)
 def test_29_approved_legacy_exclusion(self):
  # Simulated future owner decision removes an old reference and the matching
  # pronunciation and source selection. Not an approved change to Vela.
  r=rows();d=encode([x for x in r if x['voice_id']!='proa']);m=copy.deepcopy(M);m['voices']['es'].pop('proa');over={k:v for k,v in OV.items() if k!='voice.en.proa'}
  p=plan(d,m,required=[x for x in C05_REQUIRED if x!='proa'],overrides=over);rt,pk,pr=build(p,m)
  self.assertEqual(len(rt['clips']),155);self.assertEqual(set(self.rt['clips'])-set(rt['clips']),{'voice.'+l+'.proa' for l in a.LANGS})
  self.assertNotIn(self.rt['clips']['voice.es.proa']['path'],pk);self.assertEqual(old.read_clip(M['clips']['voice.es.proa'],'voice.es.proa',LIB,ASSETS),ORIG['voice.es.proa'])
  self.assertTrue(a.validate_xml(p['rows'],p['policy'],xml_fixture(p)))
 def test_30_effect_optional_add_remove(self):
  with tempfile.TemporaryDirectory() as d:
   lib=pathlib.Path(d)/'lib';shutil.copytree(LIB,lib);m=copy.deepcopy(M);cid='fixture.click';b=a.synth('Prueba','es','fixture.click',{});(lib/'click.ogg').write_bytes(b);m['clips'][cid]=dict(category='interface',volume=0.5,source=dict(file='click.ogg',sha256=a.digest(b)),license=dict(status='unverified',identifier='UNKNOWN',source='test surrogate',notes='fixture'));m['events']['ui.click']=cid
   p=plan(m=m);rt,pk,pr=build(p,m,lib);self.assertEqual(len(rt['clips']),160);self.assertIn(cid,rt['clips'])
   m['events']['ui.click']=None;q=plan(m=m);r,pk2,pv=build(q,m,lib);self.assertEqual(len(r['clips']),159);self.assertNotIn(cid,r['clips']);self.assertNotIn(rt['clips'][cid]['path'],pk2);self.assertEqual((lib/'click.ogg').read_bytes(),b)
if __name__=='__main__':
 import argparse
 parser=argparse.ArgumentParser();parser.add_argument('--report',type=pathlib.Path,required=True);args=parser.parse_args()
 class Evidence(unittest.TextTestResult):
  def __init__(self,*args,**kwargs):super().__init__(*args,**kwargs);self.passed=[]
  def addSuccess(self,test):super().addSuccess(test);self.passed.append(test.id().replace('__main__.','test_audio_inventory.',1))
 result=unittest.TextTestRunner(verbosity=2,resultclass=Evidence).run(unittest.defaultTestLoader.loadTestsFromTestCase(Test))
 evidence={'schema':1,'candidate_sha':subprocess.check_output(['git','rev-parse','HEAD'],cwd=REPO,text=True).strip(),'run_id':os.environ.get('GITHUB_RUN_ID'),'run_attempt':os.environ.get('GITHUB_RUN_ATTEMPT'),'passed':sorted(result.passed),'tests':result.testsRun,'failures':len(result.failures),'errors':len(result.errors),'skips':len(result.skipped),'unexpected_successes':len(result.unexpectedSuccesses),'expected_failures':len(result.expectedFailures)}
 args.report.parent.mkdir(parents=True,exist_ok=True);args.report.write_text(json.dumps(evidence,indent=2)+'\n')
 sys.exit(0 if result.wasSuccessful() and len(result.passed)==result.testsRun else 1)

