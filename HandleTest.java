package railcurve;

import java.util.*;
import java.lang.reflect.Proxy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import com.moulberry.axiom.UserAction;
import com.moulberry.axiom.gizmo.Gizmo;
import com.moulberry.axiom.gizmo.GizmoTarget;
import com.moulberry.axiomclientapi.service.ToolService;
import static railcurve.CartTest.*;
import static railcurve.Check.expect;

/** Exercise the installed Axiom GizmoList and Gizmo.leftClick with deterministic
 * hover targets. A GL window and real mouse ray are not part of this fixture. */
final class HandleTest {
    static void hover(Gizmo handle,GizmoTarget target) throws ReflectiveOperationException{
        var f=Gizmo.class.getDeclaredField("hoveredTarget");
        f.setAccessible(true);f.set(handle,target);
    }
    static void run(ServerLevel world) throws ReflectiveOperationException {
        var svc=Services.load();
        Vec3 cam=new Vec3(45,222,109);
        BlockPos[] ground={at(-17,70,-14)};
        double[] shift={.2};
        boolean[] right={false};
        var api=(ToolService)Proxy.newProxyInstance(ToolService.class.getClassLoader(),
          new Class<?>[]{ToolService.class},(proxy,m,args)->switch(m.getName()){
            case "raycastBlock"->ground[0]==null?null:new BlockHitResult(
                Vec3.atLowerCornerOf(ground[0]).add(shift[0],1,.7),Direction.UP,ground[0],false);
            case "isMouseDown"->right[0];
            case "getLookDirection"->new Vec3(1,0,0);
            default->throw new AssertionError(m.getName());
          });
        var rail=new RailTool(new Services(svc.registry(),svc.regions(),api),()->world);
        var t=new RailEditorTool(rail);
        rail.updateCursor(cam);
        var first=rail.cursorPick();
        expect(first!=null&&first.rail().equals(at(-17,77,-14))&&first.base()==71,"pre-click projection");
        shift[0]=.88;rail.updateCursor(cam);
        expect(rail.cursorPick().rail().equals(first.rail())&&rail.cursorPick().hit().x>first.hit().x+.6,"sub-block feedback");
        right[0]=true;t.callAction(UserAction.RIGHT_MOUSE,null);
        ground[0]=at(-18,70,-13);rail.updateCursor(cam);
        right[0]=false;rail.updateCursor(cam);rail.syncHandles();
        expect(rail.pointCount()==1&&rail.draft().pins().getFirst().equals(at(-18,77,-13)),"first held right drag");
        expect(rail.history.getSize()==1,"first drag coalesced");
        for(var p:List.of(at(2,72,0),at(25,74,20))){
            ground[0]=p;t.callAction(UserAction.RIGHT_MOUSE,null);rail.updateCursor(cam);rail.syncHandles();
        }
        var draft=rail.draft();
        var h=rail.handles;
        expect(h.active()==2&&h.lowerActive(),"axis on picked block");
        int middle=h.lowerIndex(1);
        var lo=h.handle(middle);
        expect(lo.getTargetPosition().equals(at(2,73,0)),"lower position");
        expect(h.handle(1).getTargetPosition().equals(at(2,79,0)),"upper position");
        hover(lo,new GizmoTarget.Move3D(1f));
        expect(t.callAction(UserAction.LEFT_MOUSE,null)==UserAction.ActionResult.USED_STOP,"Axiom left click");
        expect(h.active()==1&&h.lowerActive()&&lo.enableAxes,"selected middle handle");
        hover(lo,new GizmoTarget.Move1D(Vec3.X_AXIS,lo.getTargetVec(),Direction.Axis.X));
        t.callAction(UserAction.LEFT_MOUSE,null);
        expect(lo.isGrabbed(),"native axis acquired");
        int size=rail.history.getSize();
        for(int i=3;i<=10;i++){lo.moveToInstantly(at(i,73,0));rail.pullHandle(true);}
        rail.pullHandle(false);
        expect(rail.history.getSize()==size+1&&rail.pointCount()==3,"single undo per drag");
        expect(rail.draft().pins().get(1).equals(at(10,79,0))&&h.handle(1).getTargetPosition().equals(at(10,79,0)),"lower moves upper");
        var shifted=rail.draft();
        t.callAction(UserAction.UNDO,null);rail.syncHandles();
        expect(rail.draft().equals(draft),"undo two levels");
        t.callAction(UserAction.REDO,null);rail.syncHandles();
        expect(rail.draft().equals(shifted),"redo two levels");
        var high=h.handle(1);hover(high,new GizmoTarget.Move3D(2f));
        t.callAction(UserAction.LEFT_MOUSE,null);
        expect(h.active()==1&&!h.lowerActive()&&high.enableAxes,"selected upper handle");
        high.moveToInstantly(at(10,83,0));rail.pullHandle(true);rail.pullHandle(false);
        expect(rail.draft().pins().get(1).getY()==83&&rail.draft().bases().get(1)==73,"upper Y independent");
        high.moveToInstantly(at(17,83,-2));rail.pullHandle(true);rail.pullHandle(false);
        expect(h.handle(h.lowerIndex(1)).getTargetPosition().equals(at(17,73,-2)),"linked plane drag");
        rail.step(false);rail.step(false);rail.syncHandles();
        expect(rail.draft().equals(shifted),"upper changes reversible");
        ground[0]=at(40,76,30);t.callAction(UserAction.RIGHT_MOUSE,null);rail.updateCursor(cam);
        expect(rail.draft().pins().getLast().equals(at(40,83,30))&&rail.pointCount()==4,"append after middle selection");
        rail.clearDraft();rail.updateCursor(cam);rail.syncHandles();
        expect(h.active()==-1&&rail.cursorPick()!=null,"empty draft shows pointer");
        rail.step(false);rail.syncHandles();
        expect(rail.pointCount()==4&&h.active()==3,"restore handles");
        rail.reset();ground[0]=null;rail.updateCursor(cam);
        expect(rail.cursorPick()==null&&h.active()==-1,"no ground marker on miss");
        LOG.println("Rail handles: hit before placement, fractional hover, first drag, Axiom selection and axis grab, upper/lower/plane displacement, history, append and reset PASS");
    }
}
