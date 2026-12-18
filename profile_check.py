import sys,re,collections,read_bp
bp=read_bp.decode(sys.argv[1])
mine={}
for l in open("build/run/profile.tsv"):
    x,y,z,block=l.strip().split('\t')
    name,props=re.match(r'Block\{minecraft:(\w+)\}(.*)',block).groups()
    mine[(int(x),int(y),int(z))]=(name,dict(re.findall(r'(\w+)=(\w+)',props)))
print('template:',len(bp),'generated:',len(mine),'positions equal:',mine.keys()==bp.keys())
diff=collections.defaultdict(list)
for p in set(bp)|set(mine):
    a,ap=bp.get(p,("-",{}));b,bp2=mine.get(p,("-",{}))
    if a!=b: diff[a+" => "+b].append(p)
    elif ap!=bp2: diff[b+' '+str({k: (ap.get(k),bp2.get(k)) for k in set(ap)|set(bp2) if ap.get(k)!=bp2.get(k)})].append(p)
print('identical:',sum(bp[p]==mine.get(p) for p in bp))
for why,pts in diff.items():print(why,len(pts),pts[:6])
assert bp.keys()==mine.keys()
assert sum(bp[p]==mine[p] for p in bp)==956
for p,(name,props) in bp.items():
    actual,state=mine[p]
    if name!=actual:
        assert name=='stone' and actual=='redstone_torch' and p in [(-2,-4,-16),(2,-4,-16)]
    elif props!=state:
        if actual=='powered_rail':
            assert props['powered']=='false' and state['powered']=='true' and props['shape']==state['shape']
        else:
            assert actual=='iron_bars' and p[2] in [-16,17]
print('Blueprint profile PASS')
