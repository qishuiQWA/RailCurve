package railcurve;

import java.util.*;
import java.io.*;
import net.minecraft.core.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.SlabType;
import com.moulberry.axiom.tools.ToolManager;
import static railcurve.Alignment.*;
import static railcurve.CartTest.at;
import static railcurve.CartTest.LOG;

public class Check {
    static void expect(boolean b,Object s){if(!b)throw new AssertionError(s);}
    static void verifyParallel(Bridge b){
        var left=b.tracks.getFirst();var right=b.tracks.getLast();
        expect(left.size()==right.size(),"unpaired");
        var delta=left.getFirst().subtract(right.getFirst());
        for(int i=0;i<left.size();i++){
            var diff=left.get(i).subtract(right.get(i));
            expect(delta.getX()==diff.getX()&&delta.getZ()==diff.getZ(),"inward/outward pinch at "+i);
        }
    }
    static void check(Bridge bridge){
        for(var track:bridge.tracks){
            int run=0;
            for(int j=0;j<track.size();j++){
                BlockPos p=track.get(j);
                var block=bridge.blocks.get(p);
                if(block.getBlock()==Blocks.RAIL)run++;else run=0;
                expect(run<=TrackFit.MAX_COAST,"long unpowered run");
                expect(bridge.blocks.get(p.below()).getBlock()==Blocks.STONE,p);
                expect(!bridge.blocks.containsKey(p.above())&&!bridge.blocks.containsKey(p.above(2)),p);
                for(Direction d:DIRS){
                    var q=bridge.grade.at(p.relative(d));
                    expect(!bridge.bars.contains(q)&&!bridge.masts.contains(q),"rail next to fence "+p);
                    if(bridge.footprint.contains(q)&&!bridge.rails.contains(q)){
                        var tile=bridge.blocks.get(q.below(bridge.channel.contains(q)?2:1));
                        expect(tile!=null&&tile.getBlock()==Blocks.SMOOTH_STONE_SLAB,"missing slab "+q);
                    }
                }
                expect(bridge.bars.contains(p.above(Bridge.WIRE)),p);
                if(j>0){
                    var prev=track.get(j-1);
                    var d=Direction.getNearest(p.atY(prev.getY()).subtract(prev),null);
                    expect(gap(prev,p)==1&&Survey.pointsTo(block,d.getOpposite())&&Survey.pointsTo(bridge.blocks.get(prev),d),p);
                    if(p.getY()!=prev.getY()){
                        var lower=p.getY()<prev.getY()?p:prev;
                        var up=p==lower?d.getOpposite():d;
                        expect(Math.abs(p.getY()-prev.getY())==1&&bridge.blocks.get(lower)
                           .getValue(PoweredRailBlock.SHAPE).name().equals("ASCENDING_"+up.name()),"ramp "+p);
                        expect(bridge.bars.contains(lower.above(Bridge.WIRE+1)),"wire step gap");
                    }
                }
            }
        }
        for(var edge:bridge.edges){
            for(int i=0;i<edge.size();i++){
                var p=edge.get(i);
                expect(bridge.bars.contains(p)||bridge.masts.contains(p),p);
                if(i>0){
                    var prev=edge.get(i-1);
                    expect(gap(p,prev)==1,p);
                    if(prev.getY()!=p.getY())expect(bridge.bars.contains((prev.getY()<p.getY()?prev:p).above()),"guard gap");
                }
            }
        }
        for(var p:bridge.footprint){
            expect(bridge.blocks.containsKey(p.below(2)),p);
            expect(bridge.blocks.containsKey(p.below())!=bridge.channel.contains(p),p);
            expect(bridge.blocks.containsKey(p.below(3))==bridge.keel.contains(p),p);
            var s=bridge.blocks.get(p.below());
            if(s!=null&&s.getBlock()==Blocks.SMOOTH_STONE_SLAB){
                for(var d:DIRS){
                    var q=bridge.grade.at(p.relative(d));
                    if(bridge.footprint.contains(q)&&q.getY()>p.getY())
                        expect(s.getValue(SlabBlock.TYPE)==SlabType.DOUBLE,"open step "+p);
                }
            }
        }
        for(var p:bridge.bars) {
            int degree=0;
            for(var d:DIRS) {
                var q=p.relative(d);
                boolean connection=bridge.blocks.get(p).getValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(d));
                var side=bridge.blocks.get(q);
                expect(connection==(bridge.bars.contains(q)||(side!=null&&(side.getBlock()==Blocks.ANDESITE_WALL||side.getBlock()==Blocks.STONE))),p);
                if(connection&&bridge.bars.contains(q))degree++;
            }
            expect((degree>=1||bridge.bars.contains(p.above())||bridge.bars.contains(p.below()))&&degree<=2,"bar degree "+degree+" "+p);
        }
        for(var m:bridge.masts) {
            int h=Bridge.WIRE-1;
            while(h<Bridge.WIRE+1&&!bridge.blocks.containsKey(m.above(h+3)))h++;
            while(h<Bridge.WIRE+1&&bridge.blocks.containsKey(m.above(h+4)))h++;
            for(int y=0;y<=h+3;y++)expect(bridge.blocks.containsKey(m.above(y)),m);
            Set<BlockPos> seen=new HashSet<>();Queue<BlockPos> queue=new ArrayDeque<>();
            queue.add(m.above(h+1));boolean found=false;
            while(!queue.isEmpty()){
                var p=queue.remove();
                if(!seen.add(p))continue;
                if(bridge.bars.contains(p.below()))found=true;
                for(var d:DIRS){
                    var q=p.relative(d);
                    if(bridge.blocks.containsKey(q)&&bridge.blocks.get(q).getBlock()==Blocks.IRON_TRAPDOOR)queue.add(q);
                }
            }
            expect(found,"disconnected mast "+m);
        }
    }
    static void sample(Bridge b,String name) throws IOException{
        try(var out=new PrintWriter(new File(name+".tsv"))){
            for(var e:b.blocks.entrySet()){
                var p=e.getKey();out.println(p.getX()+"\t"+p.getY()+"\t"+p.getZ()+"\t"+e.getValue());
            }
        }
    }
    static void integration(Bridge b){
        var s=Services.load();
        int count=ToolManager.getTools().size();
        RailCurveClient.register(s);
        var tool=ToolManager.getTools().getLast();
        expect(ToolManager.getTools().size()==count+1&&tool.name().contains("RailCurve"),"tool registration");
        tool.reset();
        LOG.println("Axiom registry PASS: "+tool.name());
        var region=s.regions().createBlock();
        RailTool.fill(region,b.blocks);
        expect(region.count()==b.blocks.size(),"Axiom block count");
        LOG.println("Axiom BlockRegion PASS: "+region.count()+" blocks");
        region.clear();
    }
    public static void main(String[] args){
        try {
            SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
            CatalogTest.verify();
            Bridge example=new Bridge(List.of(at(0,80,0),at(72,80,0),at(72,80,72)),Bridge.Settings.DEFAULT);
            check(example);sample(example,"arc");
            for(int sx:new int[]{1,-1})for(int sz:new int[]{1,-1}){
                for(int len:new int[]{6,7,8,13,22,34,45,60,95,270}){
                    var d=new Bridge(List.of(at(0,80,0),at(sx*len,80,sz*len)),Bridge.Settings.DEFAULT);
                    check(d);
                    verifyParallel(d);
                    expect(d.channel.size()==len*2+1,"45 degree gap: "+d.channel.size()+" expected "+(len*2+1));
                    var open=new HashSet<>(d.channel);var queue=new ArrayDeque<BlockPos>();
                    queue.add(at(0,80,0));
                    while(!queue.isEmpty()){
                        var p=queue.remove();if(!open.remove(p))continue;
                        for(var direction:DIRS)queue.add(p.relative(direction));
                    }
                    expect(open.isEmpty(),"channel divided");
                    if(len==60&&sx==1&&sz==1)sample(d,"diagonal");
                }
            }
            var climb=new Bridge(List.of(at(0,80,0),at(60,86,60)),Bridge.Settings.DEFAULT);
            check(climb);sample(climb,"diagonal_ramp");
            verifyParallel(climb);
            var four=new Bridge(List.of(at(0,28,0),at(17,30,19),at(36,34,34),at(52,37,49)),Bridge.Settings.DEFAULT);
            check(four);verifyParallel(four);sample(four,"four");
            for(int dir:new int[]{-1,1})for(int h:new int[]{-8,8}){
                var straightRamp=new Bridge(List.of(at(0,80,0),at(0,80+h,dir*80)),Bridge.Settings.DEFAULT);
                check(straightRamp);
                for(var r:straightRamp.tracks.getFirst()){
                    var mid=at(0,r.getY(),r.getZ());
                    expect(straightRamp.channel.contains(mid)&&!straightRamp.blocks.containsKey(mid.below()),"sealed drain "+mid);
                }
                if(h>0&&dir<0)sample(straightRamp,"straight_ramp");
            }
            LOG.println("Four-pin grade and 4 straight ramp drains PASS");
            int doubles=(int)climb.blocks.values().stream().filter(s->s.getBlock()==Blocks.SMOOTH_STONE_SLAB&&
                s.getValue(SlabBlock.TYPE)==SlabType.DOUBLE).count();
            expect(doubles>0,"ramp double slabs");
            LOG.println("40 diagonal channels fully connected, step doubles "+doubles+" PASS");
            var straight=new Bridge(List.of(at(0,-2,-16),at(0,-2,17)),Bridge.Settings.DEFAULT);
            sample(straight,"profile");check(straight);expect(straight.blocks.size()==982,"profile: "+straight.blocks.size());
            sample(new Bridge(List.of(at(0,80,0),at(56,80,0),at(108,80,36)),Bridge.Settings.DEFAULT),"gentle");
            var random=new Random(61513);
            int ok=0,refused=0;
            Map<String,Integer> reasons=new HashMap<>();
            for(int i=0;i<600;i++){
                double a=Math.toRadians(i*360.0/600), b=a+Math.toRadians((i%2==0?-1:1)*(20+random.nextInt(117)));
                int u=20+random.nextInt(90),v=20+random.nextInt(90);
                var p=at(16000,64,-16000);
                var q=p.offset((int)Math.round(u*Math.cos(a)),0,(int)Math.round(u*Math.sin(a)));
                var r=q.offset((int)Math.round(v*Math.cos(b)),0,(int)Math.round(v*Math.sin(b)));
                var s=r.offset((int)Math.round(u*Math.cos(a)),0,(int)Math.round(u*Math.sin(a)));
                var pts=switch(i%4){case 0 ->List.of(p,q);case 1,2 ->List.of(p,q,r);default->List.of(p,q,r,s);};
                var cfg=i%3==0?Bridge.Settings.DEFAULT:Bridge.Settings.DEFAULT;
                try {
                    Bridge test=new Bridge(pts,cfg);
                    check(test);ok++;
                }catch(Invalid e){
                    if(pts.size()==2)throw e;
                    refused++;reasons.merge(e.getMessage(),1,Integer::sum);
                }
            }
            LOG.println("Sweep passed "+ok+" | rejected "+refused+" "+reasons);
            expect(ok>450,"too many rejects");
            int valid=0;reasons.clear();
            for(int i=0;i<160;i++){
                var controls=List.of(at(0,80,0),at(33,80+random.nextInt(9),random.nextInt(15)-7),
                    at(72,81+random.nextInt(10),random.nextInt(28)+10),at(110,83+random.nextInt(7),30));
                try{
                    var bridge=new Bridge(controls,new Bridge.Settings(i%2==0,i%4<2));
                    check(bridge);valid++;
                }catch(Invalid e){reasons.merge(e.getMessage(),1,Integer::sum);}
            }
            LOG.println("Mixed grade sweep: "+valid+" of 160, rejected "+reasons);
            expect(valid>120,"too many grade rejects");
            boolean stopped=false;
            var ridge=List.of(at(0,80,0),at(32,90,10),at(64,80,0));
            for(boolean xz:new boolean[]{true,false}){
                var line=new Route(ridge,xz);
                expect(Math.abs(line.height(.5,true)-90)<1e-6,"must hit specified height");
                expect(Math.abs(line.height(.5,false)-85)<1e-6,"Bezier height");
                for(boolean y:new boolean[]{false,true}){
                    var mixed=new Bridge(ridge,new Bridge.Settings(xz,y));
                    int top=mixed.rails.stream().mapToInt(BlockPos::getY).max().orElseThrow();
                    expect(top==(y?90:85),"height switch independent of XZ");
                }
            }
            LOG.println("Independent height and plan modes: 4 combinations, crest 85 vs 90 PASS");
            var arc=List.of(at(0,80,0),at(72,80,0),at(72,80,72));
            double peak=-1;
            for(int i=0;i<Bank.SPEEDS.length;i++){
                var built=new Bridge(arc,new Bridge.Settings(false,false,new Bank(true,false,i,10)));
                check(built);
                expect(built.curve.maxBank>peak,"speed order");
                peak=built.curve.maxBank;
                if(i==0)expect(built.blocks.equals(example.blocks),"none must be unchanged");
                if(i==4){
                    sample(built,"bank");
                    expect(built.tracks.getFirst().stream().anyMatch(p->p.getY()==81),"outer lane not lifted");
                    expect(built.tracks.getLast().stream().allMatch(p->p.getY()==80),"inner lane must be level");
                }
                LOG.println("Preset "+Bank.SPEEDS[i]+" peak continuous offset "+peak);
            }
            var manual=new Bank(true,true,0,14f);
            var constant=new Bridge(List.of(at(0,-2,-16),at(0,-2,17)),new Bridge.Settings(false,false,manual));
            expect(constant.blocks.equals(straight.blocks),"no banking on straight track");
            var reverse=new Bridge(List.of(at(0,80,0),at(72,80,0),at(72,80,-72)),new Bridge.Settings(false,false,manual));
            expect(reverse.tracks.getLast().stream().anyMatch(p->p.getY()==81),"wrong bank on reversed bend");
            var scurve=new Bridge(List.of(at(0,80,0),at(62,80,0),at(42,80,58),at(104,80,58)),
                new Bridge.Settings(false,false,manual));
            for(var line:scurve.tracks)expect(line.getFirst().getY()==80&&line.getLast().getY()==80&&
                line.stream().anyMatch(p->p.getY()==81),"S curve banking");
            LOG.println("Bank transitions, mirrored turn, level endpoints, S bends, straight bypass PASS");
            try{new Bridge(List.of(at(0,70,0),at(10,90,0)),Bridge.Settings.DEFAULT);}
            catch(Invalid e){stopped=true;}
            expect(stopped,"impossible slope should stop");
            sample(new Bridge(List.of(at(0,80,0),at(38,86,4),at(85,79,20),at(115,83,21)),
                new Bridge.Settings(true,true)),"slope");
            integration(example);
            Timing.curves();
            Timing.compare();
            LOG.println("PASS");
            System.exit(0);
        }catch(Throwable e){e.printStackTrace(LOG);System.exit(1);}
    }
}
