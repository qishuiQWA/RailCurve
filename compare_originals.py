from compile_catalog import specs,load
from pathlib import Path
import re,sys,hashlib
sys.stdout.reconfigure(encoding="utf-8")
from templates import base
root=Path("build/run")
for i,(n,(ox,oy,oz)) in enumerate(specs,1):
    ref=load(n);out={}
    for line in (root/f"original{i}.tsv").read_text(encoding="utf8").splitlines():
        x,y,z,text=line.split("\t")
        block=re.search(r"Block\{minecraft:(\w+)\}",text)[1]
        props=dict(re.findall(r'(\w+)=(\w+)',text))
        out[int(x)+ox,int(y)+oy-80,int(z)+oz]=(block,props)
    assert set(out)==set(ref),n
    for p in ref:
        assert out[p]==ref[p],(n,p,out[p],ref[p])
    h=hashlib.sha256(next(base.glob(n+"*.litematic")).read_bytes()).hexdigest()
    print(n,len(out),"positions and block states MATCH",h)
