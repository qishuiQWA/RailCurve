package railcurve;

import java.nio.file.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.block.*;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.minecart.Minecart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.*;
import com.moulberry.axiomclientapi.service.ToolService;
import com.moulberry.axiomclientapi.regions.BlockRegion;
import com.moulberry.axiom.UserAction;
import com.moulberry.axiom.world_modification.*;
import com.moulberry.axiom.render.regions.ChunkedBlockRegion;

public class CartTest {
    public static void main(String[] args) {
        int status = 1;
        try {
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();
            var root=Files.createTempDirectory(Path.of("."),"cart-");
            var source=LevelStorageSource.createDefault(root);
            try (var access=source.createAccess("test")) {
                var packs=ServerPacksSource.createPackRepository(access);
                var server=GameTestServer.create(Thread.currentThread(),access,packs,Optional.empty(),false,1);
                var init=GameTestServer.class.getDeclaredMethod("initServer");
                init.setAccessible(true);
                init.invoke(server);
                run(server.overworld());
                server.close();
                status=0;
            }
        } catch(Throwable fail){fail.printStackTrace(LOG);}
        System.exit(status);
    }

    static final java.io.PrintStream LOG=new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out),true);
    static BlockPos at(int x,int y,int z){return new BlockPos(x,y,z);}
    static void run(ServerLevel world) throws ReflectiveOperationException {
        HandleTest.run(world);
        CatalogTest.drive(world);
        test(world,"fourPin45",List.of(at(0,13,0),at(17,15,19),at(36,19,34),at(52,22,49)));
        test(world,"bank350",List.of(at(0,35,0),at(72,35,0),at(72,35,72)));
        test(world,"bankReverse",List.of(at(0,51,0),at(72,51,0),at(72,51,-72)));
        test(world,"bankS",List.of(at(0,66,0),at(62,66,0),at(42,66,58),at(104,66,58)));
        test(world,"bankHill",List.of(at(-150,38,0),at(-95,43,0),at(-95,48,60)));
        test(world,"bankPass",List.of(at(-150,10,0),at(-112,16,4),at(-65,9,20),at(-35,13,21)));
        test(world,"up",List.of(at(-140,65,0),at(-36,75,0)));
        test(world,"down",List.of(at(-140,103,0),at(-140,90,107)));
        test(world,"slant",List.of(at(-140,120,0),at(-50,129,90)));
        test(world,"slopeArc",List.of(at(-140,150,0),at(-65,155,0),at(-65,161,75)));
        test(world,"hill",List.of(at(-140,180,0),at(-102,186,4),at(-55,179,20),at(-25,183,21)));
        test(world,"XZpass",List.of(at(-140,210,0),at(-102,217,4),at(-55,224,20),at(-25,220,21)));
        test(world,"Ypass",List.of(at(-140,250,0),at(-102,257,4),at(-55,244,20),at(-25,249,21)));
        test(world,"arc",List.of(at(0,80,0),at(72,80,0),at(72,80,72)));
        test(world,"diagonal",List.of(at(0,100,0),at(95,100,95)));
        test(world,"S",List.of(at(0,120,0),at(62,120,0),at(42,120,58),at(104,120,58)));
        test(world,"gentle",List.of(at(0,140,15),at(55,140,0),at(100,140,20)));
        test(world,"preview",List.of(at(0,160,0),at(56,160,0),at(108,160,36)));
        test(world,"reverse-angle",List.of(at(88,180,59),at(38,180,0),at(0,180,58)));
        test(world,"many",List.of(at(0,220,0),at(22,220,0),at(42,220,30),at(60,220,15),at(92,220,40),at(106,220,25)));
        test(world,"through",List.of(at(0,240,0),at(27,240,4),at(50,240,15),at(80,240,12),at(112,240,4)));
        test(world,"long45",List.of(at(270,260,0),at(0,260,270)));
        test(world,"near45",List.of(at(0,280,0),at(151,280,148)));
        test(world,"inside",List.of(at(0,300,0),at(50,300,0),at(85,300,47),at(168,300,120)));
        interact(world);
    }
    static void pump(RailTool tool,Vec3 camera) {
        long stop=System.nanoTime()+5_000_000_000L;
        while(tool.busy()&&System.nanoTime()<stop){tool.updateCursor(camera);Thread.yield();}
        Check.expect(!tool.busy(),"timeout");
    }
    static void interact(ServerLevel world) {
        var api=Services.load();
        var submits=new ArrayList<BlockRegion>();
        var camera=new Vec3(20,250,105);
        Vec3[] aim={new Vec3(0,-1,0)};
        BlockPos[] nextHit={null};
        var actions=(ToolService)java.lang.reflect.Proxy.newProxyInstance(ToolService.class.getClassLoader(),
            new Class<?>[]{ToolService.class},(proxy,method,args)->switch(method.getName()){
                case "raycastBlock" ->nextHit[0]!=null?new BlockHitResult(Vec3.ZERO,Direction.UP,nextHit[0],false):
                    aim[0].x==0?new BlockHitResult(new Vec3(.5,194,.5),Direction.UP,at(0,193,0),false):null;
                case "getLookDirection" ->aim[0];
                case "isMouseDown" ->false;
                case "pushBlockRegionChange" ->{submits.add((BlockRegion)args[0]);yield null;}
                default ->throw new AssertionError(method);
            });
        var tool=new RailTool(new Services(api.registry(),api.regions(),actions),()->world);
        var nativeTool=new RailEditorTool(tool);
        Check.expect(!tool.draft().split(),"secondary menu must start collapsed");
        Check.expect(!tool.draft().bank().enabled(),"bank menu must start collapsed");
        tool.updateCursor(camera);
        tool.callUseTool();
        aim[0]=new Vec3(72.5,200.10,.5).subtract(camera).normalize();
        tool.callUseTool();
        Check.expect(tool.pointCount()==2&&!tool.busy(),"two points and still open");
        aim[0]=new Vec3(72.5,200.10,72.5).subtract(camera).normalize();
        tool.callUseTool();
        for(int i=1;i<=5;i++){
            aim[0]=new Vec3(72.5+i,200.10,72.5+i*5).subtract(camera).normalize();
            tool.callUseTool();
        }
        Check.expect(tool.pointCount()==8,"append instead of replace");
        var saved=tool.draft();
        for(int i=7;i>=0;i--){
            Check.expect(nativeTool.callAction(UserAction.UNDO,null)==UserAction.ActionResult.USED_STOP,"draft undo");
            Check.expect(tool.pointCount()==i,"wrong point count after Undo");
        }
        for(int i=1;i<=8;i++){
            Check.expect(nativeTool.callAction(UserAction.REDO,null)==UserAction.ActionResult.USED_STOP,"draft redo");
            Check.expect(tool.pointCount()==i,"wrong point count after Redo");
        }
        Check.expect(saved.equals(tool.draft()),"redo mismatch");
        tool.clearDraft();
        nativeTool.callAction(UserAction.UNDO,null);
        Check.expect(saved.equals(tool.draft()),"clear undo");
        for(int i=0;i<5;i++)tool.callDelete();
        Check.expect(tool.pointCount()==3,"delete last point");
        tool.setModes(true,0,1);
        Check.expect(tool.settings().through()&&!tool.settings().heightThrough(),"independent axes");
        tool.changeHeight(1,206);
        Check.expect(tool.draft().pins().get(0).getY()==200&&tool.draft().pins().get(1).getY()==206&&tool.draft().pins().get(2).getY()==200,"per point Y");
        tool.step(false);tool.step(false);
        Check.expect(tool.settings().equals(Bridge.Settings.DEFAULT)&&!tool.draft().split(),"restore coupled modes");
        LOG.println("Default closed, independent Y/XZ, point height and undo PASS");
        tool.setBank(new Bank(true,false,4,10f));
        tool.setBank(new Bank(true,true,4,13f));
        Check.expect(tool.settings().bank().manual()&&tool.settings().bank().degrees()==13,"manual bank");
        tool.step(false);Check.expect(!tool.settings().bank().manual()&&tool.settings().bank().preset()==4,"preset restore");
        tool.step(false);Check.expect(!tool.draft().bank().enabled(),"bank restore");
        nativeTool.callAction(UserAction.UNDO,null);
        Check.expect(tool.pointCount()==4,"delete undo");
        nativeTool.callAction(UserAction.REDO,null);
        Check.expect(tool.pointCount()==3,"delete redo");
        tool.callConfirm();
        nativeTool.callAction(UserAction.UNDO,null);
        Check.expect(!tool.busy()&&submits.isEmpty()&&tool.pointCount()==3,"cancel pending");
        tool.updateCursor(camera);
        Check.expect(!tool.busy()&&tool.lineCount()>10,"only lines before preview");
        tool.request(false);pump(tool,camera);
        Check.expect(submits.isEmpty(),"preview must not place blocks");
        var obstacle=at(0,201,2);
        world.setBlock(obstacle,Blocks.DIAMOND_BLOCK.defaultBlockState(),3,512);
        tool.callConfirm();pump(tool,camera);
        Check.expect(submits.isEmpty(),"must not overwrite an obstacle after preview");
        world.setBlock(obstacle,Blocks.AIR.defaultBlockState(),3,512);
        tool.callConfirm();pump(tool,camera);
        Check.expect(submits.size()==1&&submits.getFirst().count()==new Bridge(List.of(at(0,200,0),at(72,200,0),at(72,200,72)),Bridge.Settings.DEFAULT).blocks.size(),"wrong number of blocks, got "+submits.size());
        Check.expect(nativeTool.callAction(UserAction.UNDO,null)==UserAction.ActionResult.NOT_HANDLED,"pass undo to dispatcher");
        Check.expect(nativeTool.callAction(UserAction.REDO,null)==UserAction.ActionResult.NOT_HANDLED,"pass redo to dispatcher");
        LOG.println("Native tool actions: 8 undo, 8 redo, clear, delete, async cancellation, world handoff PASS");
        roundtrip(world,(ChunkedBlockRegion)submits.getFirst());
        aim[0]=new Vec3(0,-1,0);
        tool.callUseTool();
        aim[0]=new Vec3(64.5,200.10,.5).subtract(camera).normalize();
        tool.callUseTool();tool.callConfirm();pump(tool,camera);
        if(submits.size()<2){
            try{
                var reason=RailTool.class.getDeclaredField("warning");reason.setAccessible(true);
                String warning=reason.get(tool).toString();
                LOG.println("2-point preflight: "+warning);
                Check.expect(warning.contains("区块未加载"),"unexpected refusal: "+warning);
                for(int x=-1;x<=4;x++)for(int z=-1;z<=0;z++)world.getChunk(x,z);
                tool.callConfirm();pump(tool,camera);
            }catch(ReflectiveOperationException e){throw new RuntimeException(e);}
        }
        Check.expect(submits.size()==2&&tool.pointCount()==0,"two-point Enter");
        aim[0]=new Vec3(0,-1,0);
        tool.callUseTool();aim[0]=new Vec3(64.5,200.10,.5).subtract(camera).normalize();
        tool.callUseTool();tool.callConfirm();tool.reset();pump(tool,camera);
        Check.expect(submits.size()==2,"no stale commit");
        tool.updateCursor(camera);
        for(var p:List.of(at(0,193,0),at(28,196,0),at(61,199,0))){
            nextHit[0]=p;nativeTool.callAction(UserAction.RIGHT_MOUSE,null);
        }
        Check.expect(tool.draft().pins().equals(List.of(at(0,200,0),at(28,203,0),at(61,206,0))),"ground sampling");
        tool.setModes(true,1,0);
        nativeTool.callAction(UserAction.ENTER,null);pump(tool,camera);
        Check.expect(submits.size()==3,"climbing segment");
        int[] ramps={0};
        ((ChunkedBlockRegion)submits.getLast()).forEachEntry((x,y,z,s)->{
            if(s.getBlock()==Blocks.POWERED_RAIL&&s.getValue(PoweredRailBlock.SHAPE).isSlope())ramps[0]++;
        });
        Check.expect(ramps[0]==12,"expected 6 ramps on each track");
        LOG.println("Automatic elevation: Y=200/203/206, 12 powered climbing rails PASS");
        tool.setStandard(new Standard(1,0,false,true));
        nextHit[0]=at(0,193,0);tool.callUseTool();
        nextHit[0]=at(1,193,0);tool.callUseTool();
        Check.expect(tool.pointCount()==1,"replace template anchor");
        tool.request(false);pump(tool,camera);
        Check.expect(submits.size()==3,"template preview must not submit");
        nativeTool.callAction(UserAction.ENTER,null);pump(tool,camera);
        Check.expect(submits.size()==4&&submits.getLast().count()==1384,"template single-click commit");
        LOG.println("Standard segment: anchor, preview, reposition and single undo group PASS");
        LOG.println("Axiom simulated gestures, real regions: append 8, delete to 3, preview, obstacle, commit, two-point Enter, reset PASS");
    }
    static void roundtrip(ServerLevel world,ChunkedBlockRegion changes) {
        var after=new BlockBuffer();var before=new BlockBuffer();
        changes.forEachEntry((x,y,z,state)->{
            before.set(x,y,z,world.getBlockState(at(x,y,z)));
            after.set(x,y,z,state);
        });
        var h=new HistoryBuffer<BlockBuffer>();
        // The plain JVM does not apply Axiom's Fabric access widener for RAM estimation.
        // Supply an explicit accounting size but use real Axiom buffers and history flags.
        var entry=new HistoryEntry<>(after,before,changes.getCenter(),"RailCurve",changes.count()*16,
                HistoryEntry.MODIFIER_CAN_BE_UNDONE_INGAME,null);
        h.push(entry);
        int flags=Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
        for(var data:List.of(after,h.undo(HistoryEntry.MODIFIER_CAN_BE_UNDONE_INGAME).backwards(),
                h.redo(0).forwards(),h.undo(0).backwards())){
            changes.forEachEntry((x,y,z,state)->world.setBlock(at(x,y,z),data.get(x,y,z),flags,512));
            changes.forEachEntry((x,y,z,state)->Check.expect(world.getBlockState(at(x,y,z))==
                    (data==after?state:Blocks.AIR.defaultBlockState()),"block history at "+at(x,y,z)));
        }
        LOG.println("Native Axiom HistoryBuffer world round-trip: "+changes.count()+" blocks PASS");
    }
    static void test(ServerLevel world,String name,List<BlockPos> controls) {
        var options=switch(name){
            case "bank350","bankHill"->new Bridge.Settings(false,false,new Bank(true,false,4,0));
            case "bankS"->new Bridge.Settings(false,false,new Bank(true,false,6,0));
            case "bankReverse"->new Bridge.Settings(false,false,new Bank(true,true,0,14));
            case "bankPass"->new Bridge.Settings(true,true,new Bank(true,true,0,12));
            case "hill","through"->new Bridge.Settings(true,true);
            case "XZpass"->new Bridge.Settings(true,false);
            case "Ypass"->new Bridge.Settings(false,true);
            default->Bridge.Settings.DEFAULT;
        };
        Bridge bridge=new Bridge(controls,options);
        Check.check(bridge);
        for(var line:bridge.tracks){
            Check.expect(line.getFirst().getY()==controls.getFirst().getY()&&line.getLast().getY()==controls.getLast().getY(),"endpoint height");
        }
        for(var p:bridge.footprint)for(var d:Alignment.DIRS)world.getChunkAt(p.relative(d));
        var delta=Survey.changes(bridge,world,false);
        var sorted=new ArrayList<>(delta.entrySet());
        sorted.sort(Comparator.comparingInt(e->e.getKey().getY()));
        for(var e:sorted) world.setBlock(e.getKey(),e.getValue(),Block.UPDATE_SKIP_ALL_SIDEEFFECTS | Block.UPDATE_KNOWN_SHAPE,512);
        for(var p:bridge.rails)if(world.getBlockState(p).getBlock()==Blocks.POWERED_RAIL)world.setBlock(p,world.getBlockState(p).setValue(PoweredRailBlock.POWERED,false),Block.UPDATE_SKIP_ALL_SIDEEFFECTS | Block.UPDATE_KNOWN_SHAPE,512);
        for(var e:sorted) world.updateNeighborsAt(e.getKey(),e.getValue().getBlock());
        int count=0;
        for(var e:sorted){
            var actual=world.getBlockState(e.getKey());
            Check.expect(actual.canSurvive(world,e.getKey()),"cannot survive at "+e.getKey());
            if(actual.getBlock()==Blocks.IRON_BARS)
                Check.expect(Block.updateFromNeighbourShapes(actual,world,e.getKey())==actual,"invalid pane connections at "+e.getKey());
            if(actual!=e.getValue()){
                if(count++<4) LOG.println(name+" mismatch "+e.getKey()+" "+actual+" vs "+e.getValue());
            }
        }
        if(count>0)throw new AssertionError("block mismatches: "+count);
        LOG.println(name+" "+bridge.blocks.size()+" blocks after updates. Powered: "+bridge.powered);
        for(double speed:new double[]{.02,.10,.40})for(int line=0;line<2;line++)for(boolean reverse:new boolean[]{false,true}){
            var path=bridge.tracks.get(line);
            if(reverse)path=path.reversed();
            var a=path.getFirst();var b=path.get(1);
            Minecart cart=new Minecart(EntityTypes.MINECART,world);
            cart.setPos(a.getX()+.5,a.getY()+.0625,a.getZ()+.5);
            cart.setDeltaMovement((b.getX()-a.getX())*speed,0,(b.getZ()-a.getZ())*speed);
            boolean done=false;
            for(int t=1;t<path.size()*12;t++){
                cart.tick();
                if(cart.blockPosition().equals(path.getLast())){
                    LOG.println("  "+line+" reverse="+reverse+" speed="+speed+" "+t+" ticks | "+path.size()+" rails PASS");
                    done=true;break;
                }
                if(!path.contains(cart.blockPosition())&&!path.contains(cart.blockPosition().below())) break;
            }
            if(!done) throw new AssertionError("cart stalled or off rails: "+cart.position()+" velocity "+cart.getDeltaMovement()+" goal "+path.getLast());
            cart.discard();
        }
    }
}
