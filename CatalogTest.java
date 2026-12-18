package railcurve;
import java.util.*;
import java.io.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.minecart.Minecart;
import static railcurve.Check.expect;
import static railcurve.CartTest.*;

final class CatalogTest {
    private static final int[] ORIGINAL={1384,2022,17738,8983,4821,6042,159};
    private static List<BlockPos> neighbors(BlockPos p,Set<BlockPos> positions){
        var list=new ArrayList<BlockPos>();
        for(var d:Alignment.DIRS)if(positions.contains(p.relative(d)))list.add(p.relative(d));
        return list;
    }
    static List<List<BlockPos>> routes(Map<BlockPos,BlockState> map){
        Set<BlockPos> remaining=new LinkedHashSet<>();
        map.forEach((p,b)->{if(b.getBlock() instanceof BaseRailBlock)remaining.add(p);});
        List<List<BlockPos>> result=new ArrayList<>();
        while(!remaining.isEmpty()){
            var p=remaining.stream().filter(q->neighbors(q,remaining).size()==1).findFirst().orElseThrow();
            List<BlockPos> path=new ArrayList<>();result.add(path);
            while(p!=null){
                path.add(p);remaining.remove(p);
                var next=neighbors(p,remaining);
                expect(next.size()<=1,"spur "+p);
                if(next.isEmpty())break;
                var q=next.getFirst();var d=Direction.getNearest(q.subtract(p),null);
                expect(Survey.pointsTo(map.get(p),d)&&Survey.pointsTo(map.get(q),d.getOpposite()),"broken shape "+p+" -> "+q);
                p=q;
            }
        }
        return result;
    }
    static void verify()throws IOException{
        for(int id=1;id<=7;id++){
            for(boolean mirror:new boolean[]{false,true})for(int r=0;r<4;r++){
                var origin=at(0,80,0);
                var raw=new Standard(id,r,mirror,false).load(origin);
                expect(raw.size()==ORIGINAL[id-1],"original count "+id);
                var template=new Standard(id,r,mirror,true);
                var live=template.load(origin);
                var paths=routes(live);
                expect(paths.size()==(id==5?1:2),"wrong lanes");
                for(var lane:paths)for(var p:lane){
                    expect(live.containsKey(p.below()),"missing floor "+p);
                    var wire=live.get(p.above(id==7?4:5));
                    expect(wire!=null&&wire.getBlock()==Blocks.IRON_BARS,"wire offset "+p);
                    for(var d:Alignment.DIRS){
                        var b=live.get(p.relative(d));expect(b==null||b.getBlock()!=Blocks.IRON_BARS,"guard "+p);
                    }
                }
                if(!mirror&&r==0){
                    for(var prefix:List.of("original","standard")){
                        try(var out=new PrintWriter(new File(prefix+id+".tsv"))){
                            for(var e:(prefix.equals("original")?raw:live).entrySet()){
                                var p=e.getKey();out.println(p.getX()+"\t"+p.getY()+"\t"+p.getZ()+"\t"+e.getValue());
                            }
                        }
                    }
                    LOG.println("Template "+id+" original "+raw.size()+" runnable "+live.size());
                }
            }
        }
        LOG.println("7 original and 7 corrected segments at 4 rotations x 2 mirror states PASS");
    }
    static void drive(ServerLevel world){
        int total=0;
        for(int id:new int[]{4,5,1,2,3,6,7}){
            var anchor=at(550,50+id*30,0);
            var template=new Standard(id,0,false,true);
            var map=template.load(anchor);
            var paths=routes(map);
            for(var p:map.keySet())for(var dir:Alignment.DIRS)world.getChunkAt(p.relative(dir));
            var changes=template.changes(map,world,false,anchor.getY());
            int flags=Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
            changes.forEach((p,b)->world.setBlock(p,b,flags,512));
            for(var lane:paths)for(var p:lane){
                var state=world.getBlockState(p);
                if(state.getBlock()==Blocks.POWERED_RAIL)world.setBlock(p,state.setValue(PoweredRailBlock.POWERED,false),flags,512);
            }
            changes.forEach((p,b)->world.updateNeighborsAt(p,b.getBlock()));
            for(var p:changes.keySet()){
                var actual=world.getBlockState(p);
                expect(actual.canSurvive(world,p),"template "+id+" support "+actual+" @ "+p);
                if(changes.get(p).getBlock() instanceof BaseRailBlock)
                    expect(actual==changes.get(p),"template "+id+" lost power "+actual+" @ "+p);
            }
            for(var lane:paths)for(boolean reverse:new boolean[]{false,true})for(double speed:new double[]{.02,.10,.40}){
                var path=reverse?lane.reversed():lane;
                var start=path.getFirst();var step=path.get(1).subtract(start);
                var cart=new Minecart(EntityTypes.MINECART,world);
                cart.setPos(start.getX()+.5,start.getY()+.0625,start.getZ()+.5);
                cart.setDeltaMovement(step.getX()*speed,0,step.getZ()*speed);
                boolean ok=false;
                for(int i=0;i<path.size()*12;i++){
                    cart.tick();
                    if(cart.blockPosition().equals(path.getLast())){ok=true;break;}
                    if(!path.contains(cart.blockPosition()))break;
                }
                expect(ok,"template "+id+" stalled at "+cart.blockPosition().subtract(anchor)+" start "+start+" speed "+speed);
                total++;cart.discard();
            }
            LOG.println("Template "+id+" both directions, "+paths.size()+" tracks, 3 speeds PASS");
        }
        LOG.println("Standard segment runs: "+total+" PASS");
    }
}
