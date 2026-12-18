package railcurve;

import java.util.*;
import java.net.*;
import java.nio.file.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import com.moulberry.axiom.utils.BezierOperator;
import static railcurve.CartTest.*;

final class Timing {
    static void curves(){
        for(int count:new int[]{2,3,4,6,12,26,50}){
            var pins=new ArrayList<BlockPos>();
            for(int i=0;i<count;i++)pins.add(at(i*8,80,(int)Math.round(14*Math.sin(i*.25))));
            var ops=new BezierOperator[count];
            for(int j=0;j<count;j++)ops[j]=new BezierOperator(j,count);
            var r=new Route(pins,false);
            var p=new Route.Point();
            for(int k=0;k<=100;k++){
                double t=k/100.0;
                r.evaluate(t,p);
                double x=0,z=0;
                for(int i=0;i<count;i++){
                    double weight=ops[i].applyAsDouble(t);
                    x+=weight*pins.get(i).getX();z+=weight*pins.get(i).getZ();
                }
                Check.expect(Math.hypot(p.x-x,p.z-z)<1e-7,"Axiom control order mismatch: "+count+" "+t);
            }
            var pass=new Route(pins,true);
            for(int i=0;i<count;i++){
                pass.evaluate(i/(double)(count-1),p);
                Check.expect(Math.hypot(p.x-pins.get(i).getX(),p.z-pins.get(i).getZ())<1e-8,"missed waypoint");
            }
            Check.check(new Bridge(pins,Bridge.Settings.DEFAULT));
        }
        LOG.println("Axiom 6.1.3 BezierOperator reference: 707 samples for 2 / 3 / 4 / 6 / 12 / 26 / 50 points PASS");
    }
    static String stats(long[] ns){
        Arrays.sort(ns);return String.format(Locale.ROOT,"p50 %.4f ms, p95 %.4f ms",ns[ns.length/2]/1e6,ns[(int)(ns.length*.95)]/1e6);
    }
    @SuppressWarnings("unchecked")
    static void compare() throws Exception{
        var fixed=List.of(at(0,80,0),at(122,80,3));
        var guide=new Guide();int tally=0;
        long[] after=new long[1500];
        for(int i=-300;i<after.length;i++){
            var tip=at(192,80,54+(i+300)%75);
            long start=System.nanoTime();
            tally+=guide.update(fixed,tip,-1,false);
            if(i>=0)after[i]=System.nanoTime()-start;
        }
        LOG.println("0.5.0 guide CPU, no GPU, 1500 changes: "+stats(after)+" | "+tally+" line segments including warmup");
        Path jar=Path.of("..","RailCurve-0.1.0-mc26.3.jar");
        if(!Files.isRegularFile(jar)) return;
        try(var old=new URLClassLoader(new URL[]{jar.toUri().toURL()},Timing.class.getClassLoader()){
            protected Class<?> loadClass(String name,boolean resolve) throws ClassNotFoundException{
                if(!name.startsWith("railcurve."))return super.loadClass(name,resolve);
                Class<?> c=findLoadedClass(name);if(c==null)c=findClass(name);if(resolve)resolveClass(c);return c;
            }
        }){
            var bridge=old.loadClass("railcurve.Bridge");
            var options=old.loadClass("railcurve.Bridge$Settings");
            var settings=options.getDeclaredField("DEFAULT");settings.setAccessible(true);
            var ctor=bridge.getDeclaredConstructor(List.class,options);ctor.setAccessible(true);
            var map=bridge.getDeclaredField("blocks");map.setAccessible(true);
            var service=Services.load().regions();
            long[] before=new long[150];
            for(int i=-75;i<before.length;i++){
                var tip=at(192,80,54+(i+75)%75);
                long start=System.nanoTime();
                var model=ctor.newInstance(List.of(fixed.get(0),fixed.get(1),tip),settings.get(null));
                var region=service.createBlock();
                RailTool.fill(region,(Map<BlockPos,BlockState>)map.get(model));
                region.clear();
                if(i>=0)before[i]=System.nanoTime()-start;
            }
            LOG.println("0.1.0 full bridge + Axiom block region CPU, no GPU, 150 changes: "+stats(before));
        }
    }
}
