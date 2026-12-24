"""Reject incomplete or stale native matrix evidence, including capture/config mismatches."""
import hashlib, json, os, struct
from pathlib import Path
from qa_voice_041 import require

def verify(root=Path("qa-reports/release-fix-matrix")):
    head=os.environ["GITHUB_SHA"]
    apk=hashlib.sha256(Path("app/build/outputs/apk/debug/app-debug.apk").read_bytes()).hexdigest()
    states=("home","home-regata","settings","catalogue","m01","m02","m03","m04","m05","m06","m06-stop","m06-replay","m07")
    expected={f"rf-{lang}-{state}" for lang in ("es","en","fr","ru") for state in states}
    sizes=("320x640","360x640","393x852","412x915","430x932")
    extremes=("320x640","430x932")
    geometry={}
    profiles=0
    for size in sizes:
        w,h=map(int,size.split("x"))
        for font in ((1.0,1.3,2.0) if size in extremes else (1.0,1.3)):
            profiles+=1
            p=root/f"{size}-{font}"
            require((p/"candidate-sha.txt").read_text().strip()==head,"Matrix SHA mismatch")
            require((p/"apk-sha256.txt").read_text().split()[0]==apk,"Matrix APK mismatch")
            require(f"{2*w}x{2*h}" in (p/"size.txt").read_text(),"Matrix screen mismatch")
            require("320" in (p/"density.txt").read_text(),"Matrix density mismatch")
            require(float((p/"font.txt").read_text())==font,"Matrix font mismatch")
            log=(p/"instrumentation.txt").read_text()
            require("OK (1 test)" in log and not any(x in log for x in ("FAILURES!!!","INSTRUMENTATION_FAILED","INSTRUMENTATION_ABORTED")),"Matrix instrumentation failed")
            frames=p/"frames"
            require({x.stem for x in frames.glob("rf-*.png")}==expected and {x.stem for x in frames.glob("rf-*.json")}==expected,"Incomplete matrix frames "+p.name)
            for name in expected:
                data=(frames/(name+".png")).read_bytes()
                m=json.loads((frames/(name+".json")).read_text())
                require(data[:8]==b"\x89PNG\r\n\x1a\n" and struct.unpack(">II",data[16:24])==(2*w,2*h),"Incorrect physical screenshot dimensions "+name)
                require(m["name"]==name and m["sha256"]==hashlib.sha256(data).hexdigest(),"Matrix capture hash mismatch "+name)
                require(m["densityDpi"]==320 and abs(m["fontScale"]-font)<.01,"Matrix capture configuration mismatch "+name)
                # Geometry is compared across actual system 1.3 / 2.0. Only
                # deterministic control sizes; game task/order and scroll position
                # are allowed to vary. Native text/viewport assertions also run.
                if size in extremes and font in (1.3,2.0):
                    control_names = {
                        "home-regata": ("play","settings","regata"),
                        "settings": ("voice","effects"),
                        "m06": ("play","left","right"),
                        "m07": ("choice-0","choice-1"),
                    }
                    for state, keys in control_names.items():
                        if name.endswith("-"+state):
                            nodes=m["nodes"]
                            geometry[(size,font,name)] = {
                                k:(nodes[k]["width"],nodes[k]["height"]) for k in keys
                            }
    for size in extremes:
        for name in sorted(expected):
            if (size,1.3,name) in geometry:
                require(geometry[(size,2.0,name)]==geometry[(size,1.3,name)],
                    "D050 geometry changed at actual 2.0: "+size+"/"+name)
    require(profiles==12 and len(geometry)==64,"Incomplete D050 geometry comparison")
    return {"profiles":profiles,"retained_profiles":10,"extreme_profiles":2,
        "mission_language_profiles":profiles*7*4,"native_frames":profiles*len(expected),
        "geometry_comparisons":len(geometry)//2,"candidate_sha":head,"apk_sha256":apk}

if __name__=="__main__":
    print(json.dumps(verify(),indent=2))
