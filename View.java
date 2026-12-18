package railcurve;

// Orthographic diagnostic view drawn solely from the block states produced by Check.
import java.io.*;
import java.awt.image.*;
import java.util.*;
import java.util.regex.*;
import java.nio.file.*;
import javax.imageio.ImageIO;

public class View {
    static final int SS=2;
    final int W,H;
    final double zoom,cos,sin,ct,st,cx,cy,cz;
    final float[] depth;
    final int[] image;
    View(int width,int height,double scale,double x,double y,double z,double yaw,double tilt){
        W=width*SS;H=height*SS;cx=x;cy=y;cz=z;
        zoom=scale*SS;cos=Math.cos(yaw);sin=Math.sin(yaw);ct=Math.cos(tilt);st=Math.sin(tilt);
        depth=new float[W*H];Arrays.fill(depth,-1e9f);
        image=new int[W*H];
        for(int row=0;row<H;row++){
            int shade=rgb(150+(row*67/H),188+(row*45/H),243+(row*10/H));
            Arrays.fill(image,row*W,(row+1)*W,shade);
        }
    }
    static int rgb(int r,int g,int b){return (Math.min(255,r)<<16)|(Math.min(255,g)<<8)|Math.min(255,b);}
    static int shade(int c,double f){return rgb((int)((c>>16)*f),(int)((c>>8&255)*f),(int)((c&255)*f));}
    record P(double x,double y,double z){}
    P project(double x,double y,double z){
        x-=cx;z-=cz;y-=cy;
        double u=x*cos+z*sin,v=z*cos-x*sin;
        return new P(W*.5+zoom*u,H*.5+zoom*(v*st-y*ct),v*ct+y*st);
    }
    // Rasterise a parallelogram with depth testing. Local coordinates supply stone grain.
    void face(P a,P b,P c,int colour,boolean stone){
        double dx=b.x-a.x,dy=b.y-a.y,ex=c.x-a.x,ey=c.y-a.y,det=dx*ey-dy*ex;
        if(Math.abs(det)<.0001)return;
        int startX=Math.max(0,(int)Math.floor(a.x+Math.min(0,dx)+Math.min(0,ex)));
        int endX=Math.min(W-1,(int)Math.ceil(a.x+Math.max(0,dx)+Math.max(0,ex)));
        int startY=Math.max(0,(int)Math.floor(a.y+Math.min(0,dy)+Math.min(0,ey)));
        int endY=Math.min(H-1,(int)Math.ceil(a.y+Math.max(0,dy)+Math.max(0,ey)));
        for(int j=startY;j<=endY;j++)for(int i=startX;i<=endX;i++){
            double u=((i-a.x)*ey-(j-a.y)*ex)/det,v=((j-a.y)*dx-(i-a.x)*dy)/det;
            if(u<-.000001||u>1.000001||v<-.000001||v>1.000001)continue;
            float d=(float)(a.z+u*(b.z-a.z)+v*(c.z-a.z));
            int k=j*W+i;if(d<depth[k])continue;
            int paint=colour;
            if(stone){
                int seed=(((int)(u*12)*137+(int)(v*12)*71+(int)(a.z*1234))*7782931);
                double tone=1+((seed>>22)&31)*.0035-.055;
                if(Math.min(Math.min(u,1-u),Math.min(v,1-v))<.019)tone*=.86;
                paint=shade(colour,tone);
            }
            image[k]=paint;depth[k]=d;
        }
    }
    void box(double x,double y,double z,double w,double h,double l,int c){
        var a=project(x,y+h,z);var b=project(x+w,y+h,z);var d=project(x,y+h,z+l);
        boolean grain=w>=.5&&l>=.5;
        face(a,b,d,c,grain);
        var front=cos>=0?d:a;
        face(front,project(x+w,y+h,cos>=0?z+l:z),project(x,y,cos>=0?z+l:z),shade(c,.77),grain);
        var side=sin<0?b:a; double sx=sin<0?x+w:x;
        face(side,project(sx,y+h,z+l),project(sx,y,z),shade(c,.63),grain);
    }
    void beam(double x,double y,double z,double dx,double dz,double width,int col){
        beam(x,y,z,dx,dz,width,col,0);
    }
    void beam(double x,double y,double z,double dx,double dz,double width,int col,double rise){
        double scale=width*.5/Math.hypot(dx,dz);
        double nx=dz*scale,nz=-dx*scale;
        face(project(x-nx,y,z-nz),project(x+nx,y,z+nz),project(x+dx-nx,y+rise,z+dz-nz),col,false);
    }
    void rail(double x,double y,double z,String state,boolean powered){
        double x0=0,x1=0,z0=0,z1=0;
        double rise=state.contains("ascending_")?1:0;
        if(rise!=0){
            x1=state.contains("east")?.5:state.contains("west")?-.5:0;
            z1=state.contains("south")?.5:state.contains("north")?-.5:0;
            x0=-x1;z0=-z1;
        }else if(state.contains("east_west")){x0=-.5;x1=.5;}
        else if(state.contains("north_south")){z0=-.5;z1=.5;}
        else{x1=state.contains("east")?.5:-.5;z0=state.contains("south")?.5:-.5;}
        double dx=x1-x0,dz=z1-z0;
        double mag=Math.hypot(dx,dz),nx=dz/mag,nz=-dx/mag;
        double startX=x+.5+x0,startZ=z+.5+z0;
        for(double t=.13;t<1;t+=.33)
            beam(startX+dx*t-.44*nx,y+.041+rise*t,startZ+dz*t-.44*nz,.88*nx,.88*nz,.13,0x79533c);
        if(powered)beam(startX,y+.056,startZ,dx,dz,.135,0xd5351a,rise);
        for(double sign:new double[]{-.30,.30}){
            double ax=startX+sign*nx,az=startZ+sign*nz;
            beam(ax,y+.062,az,dx,dz,.165,0x584633,rise);
            beam(ax,y+.08,az,dx,dz,.107,powered?0xfbc642:0xe1e5ed,rise);
        }
        if(x1!=0&&z0!=0){
            // Corner rails turn around the common vertex of the two open faces.
            for(double radius:new double[]{.2,.8}){
                for(int i=0;i<8;i++){
                    double a=i*Math.PI/16,b=(i+1)*Math.PI/16;
                    double ax=x+.5+x1-2*x1*radius*Math.cos(a),az=z+.5+z0-2*z0*radius*Math.sin(a);
                    beam(ax,y+.09,az,2*x1*radius*(Math.cos(a)-Math.cos(b)),2*z0*radius*(Math.sin(a)-Math.sin(b)),.11,0xd5d8dc);
                }
            }
        }
    }
    void bars(double x,double y,double z,String s) {
        box(x+.458,y,z+.458,.084,1,.084,0x777f87);
        for(String key:new String[]{"north","south","west","east"}){
            if(!s.contains(key+"=true"))continue;
            int dx=key.equals("east")?1:key.equals("west")?-1:0;
            int dz=key.equals("south")?1:key.equals("north")?-1:0;
            for(double k:new double[]{0,.90}){
                box(x+.46+Math.min(0,dx*.5),y+k,z+.46+Math.min(0,dz*.5),Math.abs(dx)*.50+.08,.10,Math.abs(dz)*.50+.08,0x91989d);
            }
            box(x+.46+dx*.26,y+.08,z+.46+dz*.26,.08,.88,.08,0x888f94);
        }
    }
    void draw(int x,int y,int z,String block,String state){
        switch(block){
            case "iron_bars" -> bars(x,y,z,state);
            case "powered_rail","rail","detector_rail" -> rail(x,y,z,state,block.startsWith("powered"));
            case "redstone_torch" -> {box(x+.4,y,z+.4,.2,.55,.2,0x713229);box(x+.375,y+.55,z+.375,.25,.22,.25,0xee3017);}
            case "smooth_stone_slab","stone_slab" -> box(x,y+(state.contains("type=top")?.5:0),z,1,state.contains("type=double")?1:.5,1,block.equals("stone_slab")?0x797a80:0xbabbc1);
            case "andesite_stairs" -> {
                boolean top=state.contains("half=top");
                box(x,top?y+.5:y,z,1,.5,1,0x87888b);
                boolean side=state.contains("east")||state.contains("west");
                box(x+(state.contains("east")?.5:0),top?y:y+.5,z+(state.contains("south")?.5:0),side?.5:1,.5,side?1:.5,0x87888b);
            }
            case "andesite_wall","stone_brick_wall" -> box(x+.25,y,z+.25,.5,1,.5,0x89898a);
            case "smooth_stone" -> box(x,y,z,1,1,1,0xbabbc1);
            case "iron_trapdoor" -> {
                double ty=y+(state.contains("half=top")?.8125:0);
                box(x,ty,z,1,.1875,1,0xd8dce0);
                for(int i=0;i<2;i++)for(int j=0;j<2;j++)
                    box(x+.18+i*.42,ty+.188,z+.18+j*.42,.21,.005,.21,0x868c9a);
            }
            case "polished_andesite" -> box(x,y,z,1,1,1,0x919299);
            case "andesite" -> box(x,y,z,1,1,1,0x87888b);
            default -> box(x,y,z,1,1,1,0x797a80);
        }
    }
    void render(String path,String file)throws Exception{
        Pattern p=Pattern.compile("(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+)\\s+Block\\{minecraft:([^}]+)\\}(.*)");
        for(String line:Files.readAllLines(Path.of(path))){
            var m=p.matcher(line);if(!m.matches())throw new IllegalArgumentException(line);
            draw(Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(3)),m.group(4),m.group(5));
        }
        BufferedImage out=new BufferedImage(W/SS,H/SS,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<H;y+=SS)for(int x=0;x<W;x+=SS){
            int r=0,g=0,b=0;
            for(int j=0;j<SS;j++)for(int i=0;i<SS;i++){
                int c=image[(y+j)*W+(x+i)];r+=c>>16;g+=c>>8&255;b+=c&255;
            }
            out.setRGB(x/SS,y/SS,rgb(r/(SS*SS),g/(SS*SS),b/(SS*SS)));
        }
        ImageIO.write(out,"PNG",new File(file));
    }
    public static void main(String[]args)throws Exception{
        String root="build/run/";
        new View(1500,900,108,.5,80.7,-5,.14,.48).render(root+"straight_ramp.tsv","straight_ramp.png");
        new View(1540,1020,91,26,33,25,-.7854,.78).render(root+"four.tsv","four_front.png");
        new View(1700,850,36,26,33,25,.63,.92).render(root+"four.tsv","four_point.png");
        if(Files.exists(Path.of(root+"standard4.tsv"))){
            new View(1860,860,6.5,-68,81,116,-.785398,.78).render(root+"standard4.tsv","R150.png");
            new View(1700,650,11.2,68,78,0,.09,.39).render(root+"standard6.tsv","crossing.png");
        }
        new View(1800,790,40,30,81,30,.785398,.88).render(root+"diagonal.tsv","diagonal.png");
        new View(1800,850,44,29,84,29,.56,.72).render(root+"diagonal_ramp.tsv","diagonal_ramp.png");
        new View(1900,660,29,54,81,11,.34,.62).render(root+"gentle.tsv","detail.png");
        new View(1800,755,40,54.5,81,18.5,.68,.83).render(root+"arc.tsv","inside.png");
        new View(1800,755,40,54.5,81,18.5,.68,.83).render(root+"bank.tsv","bank.png");
        new View(1900,730,16.3,45,81,27,Math.PI/4,.63).render(root+"arc.tsv","arc.png");
        if(Files.exists(Path.of(root+"slope.tsv")))
            new View(1900,770,19,52,85,8,.20,.47).render(root+"slope.tsv","slope.png");
    }
}
