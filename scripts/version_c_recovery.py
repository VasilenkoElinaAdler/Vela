#!/usr/bin/env python3
"""C00 rev2: isolated backup/restore and source-revert rehearsal. No live ref mutation."""
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
import sys
import version_c_gate as vc

ROOT=vc.ROOT
def run(*args,cwd=ROOT):
    return subprocess.check_output(["git",*args],cwd=cwd,text=True).strip()

def foundation():
    vc.check_frozen()
    head=run("rev-parse","HEAD")
    vc.require(vc.scope(vc.FOUNDATION)["head"]==head,"Foundation scope mismatch")
    out=ROOT/"recovery-evidence"
    out.mkdir(exist_ok=True)
    bundle=out/"vela-frozen-public-refs.bundle"
    refs={"refs/remotes/origin/"+branch:sha for branch,sha in vc.FROZEN.items()}
    refs["refs/remotes/origin/"+vc.C]=vc.remote(vc.C)
    refs["refs/remotes/origin/"+vc.FOUNDATION]=head
    for ref,sha in refs.items():
        vc.require(run("rev-parse",ref)==sha,"Backup ref mismatch "+ref)
    # Only explicitly named existing public branch histories; never include
    # arbitrary local refs, workspace data, credentials, APKs or private files.
    run("bundle","create",str(bundle),*refs)
    run("bundle","verify",str(bundle))
    with tempfile.TemporaryDirectory() as tmp:
        restored=Path(tmp)/"restore"
        run("init",str(restored))
        run("fetch","--no-tags",str(bundle),*[f"{ref}:{ref}" for ref in refs],cwd=restored)
        fsck=run("fsck","--full","--strict",cwd=restored)
        trees={}
        for ref,sha in refs.items():
            vc.require(run("rev-parse",ref,cwd=restored)==sha,"Restored SHA mismatch")
            trees[ref]=run("rev-parse",sha+"^{tree}",cwd=restored)
            vc.require(trees[ref]==run("rev-parse",sha+"^{tree}"),"Restored tree mismatch")
        run("checkout","--detach",head,cwd=restored)
        patch=subprocess.check_output(["git","diff","--binary","--full-index",vc.BASE,head],cwd=restored)
        subprocess.run(["git","apply","--reverse","--index","-"],input=patch,cwd=restored,check=True)
        actual=run("write-tree",cwd=restored)
        expected=run("rev-parse",vc.BASE+"^{tree}")
        vc.require(actual==expected,"C00 inverse did not reproduce exact B tree")
    report={"status":"PASS","candidate_sha":head,"refs":refs,"restored_trees":trees,
        "bundle_sha256":hashlib.sha256(bundle.read_bytes()).hexdigest(),"bundle_bytes":bundle.stat().st_size,
        "fsck":fsck,"inverse_tree":actual,"expected_b_tree":expected,
        "limitations":"source only; no Android installation/data or future package rollback certified"}
    (out/"recovery.json").write_text(json.dumps(report,indent=2)+"\n")
    print(json.dumps(report,indent=2))

def rehearse(final,merge,root=ROOT):
    # Explicit disposable checkout. A revert conflict must fail, not resolve by
    # silently removing another package. Test retained behavior separately.
    for value in (final,merge):
        vc.require(len(value)==40 and all(c in "0123456789abcdef" for c in value),"Exact SHA required")
    parents=run("rev-list","--parents","-n","1",merge,cwd=root).split()
    vc.require(len(parents)==3,"Two-parent merge required")
    vc.require(merge in run("rev-list","--first-parent",final,cwd=root).splitlines(),"Not a first-parent integration")
    with tempfile.TemporaryDirectory() as tmp:
        dest=Path(tmp)/"checkout"
        run("clone","--no-local","--no-checkout",str(root),str(dest))
        run("checkout","--detach",final,cwd=dest)
        run("-c","user.name=Vela recovery","-c","user.email=recovery@example.invalid",
            "revert","--no-commit","-m","1",merge,cwd=dest)
        result={"status":"SOURCE_REVERT_ONLY","final":final,"merge":merge,
            "tree":run("write-tree",cwd=dest),"paths":run("diff","--cached","--name-only",cwd=dest).splitlines(),
            "limitations":"No Android or retained-package regression tests executed; no permission to integrate."}
        print(json.dumps(result,indent=2))
        return result

if __name__=="__main__":
    if sys.argv[1:]==["foundation"]: foundation()
    elif len(sys.argv)==4 and sys.argv[1]=="rehearse": rehearse(sys.argv[2],sys.argv[3])
    else: raise SystemExit("foundation | rehearse FINAL_SHA MERGE_SHA")
