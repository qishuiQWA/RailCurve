from pathlib import Path
import io,gzip,sys,struct,collections
sys.stdout.reconfigure(encoding='utf-8')
def unpack(f,fmt):
    return struct.unpack('>'+fmt,f.read(struct.calcsize('>'+fmt)))[0]
def string(f):return f.read(unpack(f,'H')).decode('utf8','replace')
def read(f,t):
    if t<7:return unpack(f,'?bhiqfd'[t])
    if t==8:return string(f)
    if t==9:
        sub=unpack(f,'B')
        return [read(f,sub) for _ in range(unpack(f,'i'))]
    if t==10:
        d={}
        while (t:=unpack(f,'B')):
            k=string(f);d[k]=read(f,t)
        return d
    if t in [7,11,12]:
        return [unpack(f,{7:'B',11:'i',12:'Q'}[t]) for _ in range(unpack(f,'i'))]
    raise ValueError(t)
def load(path):
    f=io.BytesIO(Path(path).read_bytes()[4:])
    for _ in range(2): f.read(unpack(f,'i'))
    f=io.BytesIO(gzip.decompress(f.read(unpack(f,'i'))))
    assert unpack(f,'B')==10
    string(f)
    return read(f,10)
def decode(path):
    contents=load(path)
    blocks={}
    for region in contents['BlockRegion']:
        states=region['BlockStates']
        sec={k:v for k,v in region.items() if k!='BlockStates'}
        palette=states['palette']
        raw=states['data']
        if 'X' not in sec: print(sec);break
        sx,sy,sz=map(sec.get,'XYZ')
        bits=max(4,(len(palette)-1).bit_length());per=64//bits
        for idx in range(4096):
            j=(raw[idx//per]>>(bits*(idx%per)))&((1<<bits)-1)
            b=palette[j];name=b['Name'][10:]
            if name=='structure_void':continue
            blocks[(sx*16+(idx&15),sy*16+(idx>>8),sz*16+((idx>>4)&15))]=(name,b.get('Properties',{}))
    return blocks
if __name__=='__main__':
 for p in sys.argv[1:]:
    blocks=decode(p)
    print(Path(p).name,len(blocks))
    if not blocks: continue
    print('xyz',[(min(v),max(v)) for v in zip(*blocks)])
    print(collections.Counter(s[0] for s in blocks.values()))
    if len(blocks)<20:print(sorted(blocks.items()));continue
    c=collections.defaultdict(list)
    for (x,y,z),b in sorted(blocks.items()):c[x,y,b[0],b[1].get('type',b[1].get('half',''))].append(z)
    for k,l in c.items():
        print(*k,len(l),str(l) if len(l)<9 else f'{l[0]}..{l[-1]}')
