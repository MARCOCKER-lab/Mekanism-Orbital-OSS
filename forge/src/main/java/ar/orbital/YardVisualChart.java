package ar.orbital;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import static ar.orbital.Hull.*;
import static java.lang.Math.*;

/** Proyección temporal sobre la cara interior del vidrio sur, sin geometría en el vano. */
final class YardVisualChart {
    private static final int DARK_LINE=EMISSIVE|0x163038, GHOST=EMISSIVE|0x67939c;
    private static final int BRIGHT=EMISSIVE|0xe4f9ff, GOOD=EMISSIVE|0x71ffbf, WAIT=EMISSIVE|0xffca6b;
    private YardVisualChart(){}

    static void render(Hull h,Machine m,float partial){
        var level=m.getLevel();
        var view=m.state.getCompound("yardPlot");
        if(level==null||view.getLong("until")<=level.getGameTime())return;
        var center=BlockPos.of(view.getLong("dome"));
        var eye=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double x=eye.x-center.getX()-.5,y=eye.y-center.getY(),z=eye.z-center.getZ()-.5;
        if(abs(x)>4.5||z< -4.5||z>=4.45||y<0||y>=5)return;
        // Los paneles del ventanal se pueden romper en creativo. No proyectar sobre el vacío.
        for(int u=-3;u<=3;u++)for(int v=1;v<=3;v++){
            var block=center.offset(u,v,5);
            if(!level.hasChunkAt(block)||!level.getBlockState(block).is(Orbital.block("cristal_mek")))return;
        }
        BlockPos delta=center.subtract(m.getBlockPos());
        h.at(delta.getX()+.5,delta.getY()+2.18,delta.getZ()+4.978);
        h.turn(180);
        draw(h,view.getInt("id"),view.getString("service"),view.getLong("at")-level.getGameTime()-partial);
        h.back();
    }

    static void draw(Hull h,int id,String service,double wait){
        double remaining=max(0,wait);
        double travel=clip(1-remaining/(OrbitalYard.ORBIT-OrbitalYard.WINDOW));
        int accent=EMISSIVE|switch(service){
            case "termica" -> 0xff875b;
            case "espia" -> 0x65caff;
            default -> 0x6fffd6;
        };
        int status=remaining>0?WAIT:GOOD;
        int seconds=min(5999,(int)ceil(remaining/20));
        // Dos tiras angostas dan contraste incluso contra la Tierra de día.
        h.box(-1.78,-.701,0,1.904,.492,.011,DARK_LINE);
        h.box(1.78,-.701,0,1.904,.492,.011,DARK_LINE);
        h.at(-1.78,-.701,.016);
        YardVisualPayload.mark(h,id,0,0,1.43,BRIGHT,accent);
        h.back();
        double px=.075;
        for(int i=0;i<5;i++){
            int digit=switch(i){
                case 0 -> seconds%10;
                case 1 -> seconds/10%6;
                case 2 -> 12;
                case 3 -> seconds/60%10;
                default -> seconds/600;
            };
            YardVisualPayload.digit(h,digit,1.78+(9-4*i)*px,-.701,.016,px,status);
        }
        for(int i=0;i<54;i++){
            double u=i/54d,v=(i+1)/54d;
            double x=-2.46+4.92*u,x2=-2.46+4.92*v;
            stripe(h,x,height(u),x2,height(v),0,.029,DARK_LINE);
            if(u<=travel||(i&1)==0)stripe(h,x,height(u),x2,height(v),.007,.014,u<=travel?accent:GHOST);
        }
        // Cruce de captura y dos marcas verticales, diferenciado también por la forma.
        for(int s=-1;s<=1;s+=2){
            h.box(2.46+s*.276,0,.019,.041,.517,.012,status);
            for(int t=-1;t<=1;t+=2)
                h.box(2.46+s*.207,.254*t,.019,.181,.039,.012,status);
        }
        h.at(-2.46+4.92*travel,height(travel),.036);
        h.box(0,0,0,.466,.179,.014,DARK_LINE);
        h.box(0,0,.014,.123,.146,.021,BRIGHT);
        for(int s=-1;s<=1;s+=2)h.box(.152*s,0,.013,.136,.088,.015,accent);
        h.back();
    }
    private static double height(double x){return 3.36*x*(1-x);}
    private static void stripe(Hull h,double x,double y,double u,double v,double z,double d,int c){
        h.dot(x,y-d,z,0,0,1,c);h.dot(u,v-d,z,0,0,1,c);
        h.dot(u,v+d,z,0,0,1,c);h.dot(x,y+d,z,0,0,1,c);
    }
}
