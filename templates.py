from pathlib import Path
from read_bp import read,string,unpack
from collections import Counter,defaultdict
import gzip,sys
sys.stdout.reconfigure(encoding='utf-8')
import os
base=Path(os.environ.get('RAILCURVE_TEMPLATES','templates'))
def load(name):
 path=next(base.glob(name+'*.litematic'))
 with gzip.open(path,'rb') as f:
    assert unpack(f,'B')==10
    string(f);doc=read(f,10)
 data={}
 for k,d in doc['Regions'].items():
    size=[d['Size'][a] for a in 'xyz']; x0,y0,z0=[d['Position'][a]+min(d['Size'][a]+1,0) for a in 'xyz']
    w,h,l=map(abs,size)
    pal=[(b['Name'][10:],b.get('Properties',{})) for b in d['BlockStatePalette']]
    bits=max(2,(len(pal)-1).bit_length())
    packed=d['BlockStates']+[0]
    for i in range(w*h*l):
        k,offs=divmod(bits*i,64)
        idx=((packed[k]>>offs)|(packed[k+1]<<(64-offs)))&((1<<bits)-1)
        b=pal[idx]
        if b[0] in ('air','structure_void','cave_air'):continue
        data[x0+i%w,y0+i//(w*l),z0+(i//w)%l]=b
 x0,y0,z0=[min(a) for a in zip(*data)]
 return {(x-x0,y-y0,z-z0):v for (x,y,z),v in data.items()}
def token(b):
 n,p=b
 return {'stone':'#','smooth_stone_slab':{'top':'T','bottom':'_','double':'D'}.get(p.get('type'),'s'),'stone_slab':'-','iron_bars':'|','andesite_wall':'I','andesite_stairs':'K','iron_trapdoor':'=','powered_rail':'^' if 'ascending' in p.get('shape','') else 'P','detector_rail':'d','rail':'r','redstone_torch':'*','air':' '}.get(n,'o')
def section(data,axis):
 rows=defaultdict(list)
 for (x,y,z),b in data.items():
    if axis:x,z=z,x
    rows[z].append((x,y,token(b)))
 w=max(x for v in rows.values() for x,y,t in v)+1
 h=max(y for v in rows.values() for x,y,t in v)+1
 cnt=Counter()
 for z,r in sorted(rows.items()):
    a=[[' ']*w for _ in range(h)]
    for x,y,t in r:a[y][x]=t
    cnt['\n'.join(''.join(l) for l in reversed(a))]+=1
 for v,n in cnt.most_common(3):print(n,v,sep='\n')
if __name__=='__main__':
 for path in sorted(base.glob('*.litematic')):
    data=load(path.stem)
    size=[max(a)+1 for a in zip(*data)]
    print(path.name,size,len(data),Counter(b[0] for b in data.values()))
    rail={p:b for p,b in data.items() if 'rail' in b[0]}
    print('tracks Y',Counter(y for x,y,z in rail),'mast heads',[(x,y,z) for (x,y,z),b in data.items() if b[0]=='iron_trapdoor' and y==size[1]-1][:18])
    if min(size[0],size[2])<=30:section(data,size[0]>size[2])
