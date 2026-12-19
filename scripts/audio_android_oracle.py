"""Generate test-only Android expectations independently of runtime manifest.
Inputs are a trusted plan, original bytes and separately authenticated producer
provenance. This file must never be placed in the production APK.
"""
import audio_inventory as a
from prepare_audio_assets import read_clip

def expected_android(planned,manifest,library,assets,provenance_bytes,trusted_provenance_sha):
    a.require(a.digest(provenance_bytes)==trusted_provenance_sha,'Untrusted generation evidence')
    p=a.strict_json(provenance_bytes)
    a.require(p['schema']==1 and p['policy_sha256']==planned['policy_sha'] and p['mode']==('QA_ONLY' if planned['profile']=='qa' else 'SOURCE_ONLY'),'Wrong provenance profile')
    gen={r['id']:r for r in p['clips']}
    a.require(len(gen)==len(p['clips']) and set(gen)=={'voice.'+l+'.'+t for l,t in planned['generated']},'Incomplete generation evidence')
    clips={}
    for cid in sorted(set(planned['source'].values())|planned['effects']):
        c=manifest['clips'][cid];a.require(c==planned['source_records'][cid],'Changed source record')
        b=read_clip(c,cid,library,assets);h=a.digest(b);a.require(h==planned['policy']['source_bindings'][cid]['bytes_sha256'],'Unapproved source bytes')
        clips[cid]={'category':c['category'],'sha256':h,'bytes':len(b)}
    for cid,r in gen.items():
        _,l,t=cid.split('.',2);text=planned['voice'][t][l]
        a.require(r['language']==l and r['term']==t and r['text']==text and r['spoken']==a.spoken(text,l,t,planned['policy']['pronunciation']) and a.SHA.fullmatch(r['sha256']) and type(r['bytes']) is int and 0<r['bytes']<=a.MAX_CLIP_BYTES,'Invalid generation evidence')
        clips[cid]={'category':'voice','sha256':r['sha256'],'bytes':r['bytes']}
    a.require(set(clips)==planned['selected'],'Incomplete oracle clips')
    return {'schema':1,'profile':planned['profile'],'active_languages':planned['active'],'voices':{l:{t:cid for (ll,t),cid in planned['routes'].items() if l==ll} for l in planned['active']},'events':planned['policy']['events'],'clips':clips}
