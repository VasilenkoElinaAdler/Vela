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

def rehearse(final,merge,root=ROOT,output=None):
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
        if output is not None:
            output.mkdir(exist_ok=True,parents=True)
            patch=subprocess.check_output(["git","diff","--cached","--binary","--full-index"],cwd=dest)
            (output/"rollback.patch").write_bytes(patch)
            result["patch_sha256"]=hashlib.sha256(patch).hexdigest()
            (output/"rollback-rehearsal.json").write_text(json.dumps(result,indent=2)+"\n")
        print(json.dumps(result,indent=2))
        return result

def request(branch):
    # Diagnostic branch only. Never accepted by normal PR admission.
    vc.require(branch.startswith("control/c-rollback-") and len(branch)>len("control/c-rollback-"),"Invalid rehearsal branch")
    vc.check_frozen()
    final=vc.remote(vc.C);head=run("rev-parse","HEAD")
    vc.require(final!=vc.BASE and head!=final and vc.ancestor(final,head),"Rehearsal must start at current integrated C")
    path="docs/quality/c-rollback-request.json"
    vc.require(run("diff","--name-only","--no-renames",final,head).splitlines()==[path],"Rehearsal may only add a request")
    data=vc.qc.load_json(ROOT/path)
    vc.require(set(data)=={"schema","package","base_sha","merge_sha","pr","decision","revision"} and data["schema"]==1,
        "Invalid rehearsal request")
    vc.require(data["base_sha"]==final and data["package"] in vc.PACKAGES.values(),"Wrong package or base")
    vc.require(type(data["pr"]) is int and data["pr"]>0 and type(data["revision"]) is int and data["revision"]>0
        and isinstance(data["decision"],str) and data["decision"].strip(),"Missing reviewed request identity")
    pr=vc.gh("repos/"+vc.REPO+"/pulls/"+str(data["pr"]))
    vc.require(pr.get("merged") is True and pr.get("merge_commit_sha")==data["merge_sha"]
        and pr["base"]["ref"]==vc.C and pr["head"]["repo"]["full_name"]==vc.REPO
        and vc.PACKAGES.get(pr["head"]["ref"])==data["package"],"Request is not the package's actual merged PR")
    result=rehearse(final,data["merge_sha"],output=ROOT/"recovery-evidence")
    print("Source rehearsal only; full retained-behavior and data evidence still required.")

if __name__=="__main__":
    if sys.argv[1:]==["foundation"]: foundation()
    elif len(sys.argv)==4 and sys.argv[1]=="rehearse": rehearse(sys.argv[2],sys.argv[3])
    elif len(sys.argv)==3 and sys.argv[1]=="request": request(sys.argv[2])
    else: raise SystemExit("foundation | rehearse FINAL_SHA MERGE_SHA | request BRANCH")
