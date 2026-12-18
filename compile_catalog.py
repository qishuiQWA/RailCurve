"""Package the seven user-selected railway samples. No author data or world metadata."""
from templates import load,base
from pathlib import Path
import io,struct,gzip,hashlib
from collections import Counter,defaultdict
import sys
sys.stdout.reconfigure(encoding="utf-8")
specs=[
 ('直轨1单元',(1,3,5)),('直轨双单元',(0,3,5)),('多节轨道1',(0,3,5)),
 ('弯轨半径150',(184,3,0)),('弯轨单轨半径150',(148,3,0)),('跨线桥',(1,15,5)),('隧道口',(0,0,5))]
DIR={'north':(0,-1),'south':(0,1),'west':(-1,0),'east':(1,0)}
def adj(p):
 x,y,z=p
 return {key:(x+dx,y,z+dz) for key,(dx,dz) in DIR.items()}
def at(p,dy):return p[0],p[1]+dy,p[2]
def slab(t):return 'smooth_stone_slab',dict(type=t,waterlogged='false')
def bar():return 'iron_bars',dict(waterlogged='false')
def lines(b):
 todo={p for p,(n,_) in b.items() if 'rail' in n}
 paths=[]
 while todo:
    start=min(p for p in todo if len(set(adj(p).values())&todo)==1)
    path=[];p=start
    while True:
        path.append(p);todo.remove(p)
        nxt=set(adj(p).values())&todo
        if not nxt:break
        assert len(nxt)==1,(p,nxt)
        p=next(iter(nxt))
    paths.append(path)
 return paths
def diagonal_window(b,m,single):
 # Only change the central high-coast window. Both tracks take the same steps.
 def pos(u,d,y=3):
    assert (u-d)%2==0
    return (m+(d-u)//2,y,m+(d+u)//2)
 def row(u):
    return sorted((d,b[pos(u,d)][0]) for d in range(-26+(u%2),13,2) if pos(u,d) in b)
 ref={};lo={};hi={}
 for i in range(56):
    ref[i]=[d for d,n in row(i) if 'rail' in n]
    fence=[d for d,n in row(i) if n=='iron_bars']
    lo[i]=min(fence) if i else -4
    hi[i]=max(fence)
 # Retain the bridge, masts, supports and both approaches. Add only the
 # short straights needed to avoid a 31 / 41-cell unpowered diagonal.
 states={(-2,-1,0):(0,[-2])}
 for i in range(1,56):
    new={}
    for (d,last,coast),(cost,path) in states.items():
        for step in [-1,1]:
            q=d+step
            if i==1 and q!=-1:continue
            if i>=52 and q!=ref[i][0]:continue
            if abs(q-ref[i][0])>2:continue
            if i<=3 and q not in (-2,-1):continue
            run=coast+1 if step!=last else 0
            if run>8:continue
            value=cost+sum((q+j*4-d0)**2 for j,d0 in enumerate(ref[i]))+(0 if run else 4)
            key=(q,step,run)
            if key not in new or value<new[key][0]:new[key]=value,path+[q]
    states=new
 path=min(states.values())[1]
 for i in range(55):
    near=path[max(i-1,0):i+2]
    lo[i]=min(lo[i],min(near)-3 if min(near)!=path[i] else path[i]-2)
    hi[i]=max(hi[i],(0 if single else 4)+(max(near)+3 if max(near)!=path[i] else path[i]+2))
 for i in range(54,-1,-1):
    lo[i]=min(lo[i],lo[i+1]+1);hi[i]=max(hi[i],hi[i+1]-1)
 for i in range(1,56):
    lo[i]=min(lo[i],lo[i-1]+1);hi[i]=max(hi[i],hi[i-1]-1)
 assert lo[0]==-4 and hi[0]==(2 if single else 6),(lo[0],hi[0])
 if not single:
    for y in range(2,12):
        b[pos(0,8,y)]=b.pop(pos(0,6,y))
    b[pos(0,6,7)]=b[pos(0,4,7)];b[pos(0,6,9)]=b[pos(0,4,9)]
 for u in range(-54,55):
    i=abs(u);ra=[path[i]] if single else [path[i],path[i]+4]
    for d,n in row(u):
        if 'rail' in n:
            p=pos(u,d);b.pop(at(p,5),None);b.pop(p)
        if n=='iron_bars':b.pop(pos(u,d))
    for d in range(lo[i],hi[i]+1,2):
        p=pos(u,d)
        if d in (hi[i],lo[i]):
            b[p]=bar();b[at(p,-1)]=('stone',{})
            b[at(p,-2)]=('stone_slab',dict(type='top',waterlogged='false'))
        elif d in ra:
            b[p]=('rail',{});b[at(p,5)]=bar()
            b[at(p,-1)]=('stone',{});b[at(p,-2)]=('stone',{});b[at(p,-3)]=('stone',{})
        else:
            b[at(p,-1)]=slab('bottom');b[at(p,-2)]=('stone',{})
def live(raw,idx):
 b={p:v for p,v in raw.items() if v[0] not in ('oak_leaves','dirt','grass_block','redstone_wall_torch')}
 if idx in (3,4):diagonal_window(b,140 if idx==3 else 106,idx==4)
 if idx==6:
    for p,(n,_) in list(b.items()):
        if 'rail' in n or n in ['redstone_torch','andesite_wall'] and p[1]==0:
            b[at(p,-1)]=('stone',{})
 for path in lines(b):
    railset=set(path);straight=[]
    for p in path:
        around=adj(p)
        sides=[d for d,q in around.items() if q in railset]
        assert not any(b.get(q,('',))[0]=='iron_bars' for q in around.values()),p
        axis=('north_south' if set(sides)<=set(['north','south']) else 'east_west' if set(sides)<=set(['east','west']) else '')
        props={'waterlogged':'false','shape':axis or '_'.join(sides)}
        if axis:
            props['powered']='true';straight.append(p);b[p]=('powered_rail',props)
        else:b[p]=('rail',props)
    import itertools
    runs=list((k,list(g)) for k,g in itertools.groupby(path,lambda p:b[p][0]=='powered_rail'))
    print('  线路',len(path),'格，最长普通轨',max([len(g) for k,g in runs if not k]or[0]))
    for k,g in runs:
        if not k:continue
        for i in range(0,len(g),17):
            part=g[i:i+17]
            if any(b.get(at(v,-2),('',))[0]=='redstone_torch' and j<=8 and len(part)-j<=9 for j,v in enumerate(part)):continue
            p=part[len(part)//2]
            b[at(p,-1)]=('stone',{})
            b[at(p,-2)]=('redstone_torch',{'lit':'true'})
            b[at(p,-3)]=('stone',{})
 for p,(n,props) in list(b.items()):
    if n=='iron_bars':
        b[p]=n,dict(waterlogged='false',**{d:str(b.get(q,('',))[0] in {'iron_bars','stone','andesite_wall','stone_brick_wall','smooth_stone','andesite'}).lower() for d,q in adj(p).items()})
 return b
def serialize(b,anchor):
 data=io.BytesIO()
 def put(fmt,*v):data.write(struct.pack('>'+fmt,*v))
 def text(s):
    encoded=s.encode('utf-8');put('H',len(encoded));data.write(encoded)
 def state(block):
    n,p=block
    return n+''.join(' '+k+'='+v for k,v in sorted(p.items()))
 pal=sorted(set(map(state,b.values())));index={s:i for i,s in enumerate(pal)}
 put('H',len(pal))
 for p in pal:text(p)
 put('I',len(b))
 for p,s in sorted(b.items()):
    put('hhhH',*(u-v for u,v in zip(p,anchor)),index[state(s)])
 return data.getvalue()
if __name__=='__main__':
 root=Path('resources/railcurve');root.mkdir(parents=True,exist_ok=True)
 for index,(name,anchor) in enumerate(specs):
    orig=load(name);print(name,len(orig),'个方块')
    improved=live(orig,index)
    for suffix,b in [('raw',orig),('live',improved)]:
        data=serialize(b,anchor)
        (root/f'{index}-{suffix}.gz').write_bytes(gzip.compress(data,mtime=0))
    print('  修正后',len(improved),'个方块，保留相同坐标和状态',sum(improved.get(p)==s for p,s in orig.items()))
