package ar.orbital;

import static java.lang.Math.*;
import java.util.*;

/** Java 17. Sin Minecraft ni Gradle. Desde la raíz de Mekanism-Orbital:
 * javac -encoding UTF-8 -d pruebas/.clases-luna forge/src/main/java/ar/orbital/WheelPath.java pruebas/ProbarHuellas.java
 * java -cp pruebas/.clases-luna ar.orbital.ProbarHuellas
 */
public final class ProbarHuellas {
    private static int checks,prints;
    private static void require(boolean value,String reason){
        if(!value)throw new AssertionError(reason);
        checks++;
    }
    private static final WheelPath.Surface NOTHING=(x,a,b,z,tone)->{
        throw new AssertionError("Trazo fantasma en "+x+" / "+z);
    };

    // Una pasada larga produce la misma banda con paso de tick, packet o cámara.
    private static Map<Long,Integer> straight(String kind,double yaw,int direction,int n){
        double angle=toRadians(yaw),u=cos(angle),v=sin(angle);
        var tire=new WheelPath();
        var dots=new HashMap<Long,Integer>();
        int[] sides=new int[2];
        WheelPath.Surface sink=(x,a,b,z,tone)->{
            double rx=(x+.5)/16+7.5,rz=(z+.5)/16+16.5,offset=u*rx+v*rz;
            require(a==70&&b==70&&tone>0&&tone<=128,"Altura o contraste incorrectos");
            require(abs(offset)>=.77&&abs(offset)<=1.415,"Se pintó el centro o el exterior de la rueda de "+kind);
            sides[offset<0?0:1]++;
            dots.put(((long)x<<32)^(z&0xffffffffL),tone);
            prints++;
        };
        for(int i=0;i<=n;i++){
            double dist=direction*(25.2*i/n);
            tire.sample(kind,-7.5-v*dist,70,-16.5+u*dist,yaw,sink);
        }
        require(sides[0]>1100&&sides[1]>1100,"Falta una rueda en "+kind+" "+yaw);
        if(yaw==0){
            Map<Integer,Integer> rows=new HashMap<>();
            dots.forEach((pos,tone)->rows.merge(pos.intValue(),pos<(-120L<<32)?1:2,(a,b)->a|b));
            require(rows.size()>=402&&rows.values().stream().allMatch(i->i==3),"Interrupción sobre una recta");
        }
        return dots;
    }

    private static void corners(){
        var path=new WheelPath();
        var bins=new BitSet[]{new BitSet(),new BitSet()};
        // Giro que atraviesa el salto de +180° a -180° del protocolo.
        for(int i=0;i<=40;i++){
            double arc=toRadians(90+4.5*i);
            path.sample("r01",8*cos(arc),70,8*sin(arc),IEEEremainder(toDegrees(arc),360),(px,a,b,pz,t)->{
                double x=(px+.5)/16,z=(pz+.5)/16,r=hypot(x,z);
                int side=r<8?0:1;
                require(abs(r-hypot(8+(side==0?-1.03:1.03),1.08))<.21,"Atajo en curva");
                bins[side].set((int)floor((atan2(z,x)+PI)*32));
            });
        }
        require(bins[0].cardinality()>=99&&bins[1].cardinality()>=99,"Huecos en curva");
    }

    private static void stopped(){
        var path=new WheelPath();
        path.sample("r01",0,70,0,0,NOTHING);
        for(int i=0;i<=200;i++)path.sample("r01",0,70,0,i*11,NOTHING);
        path.sample("r01",1000,70,0,0,NOTHING);
        path.sample("r01",1000,72,.2,0,NOTHING);
        path.sample("r01",1000,71.4,.4,0,NOTHING);
        path.sample("r01",1000,71.2,.6,0,NOTHING);
        path.sample("r01",1000,71,.8,0,NOTHING);
        path.sample("luna_up",1000,71,1,0,NOTHING);
        path.sample("rv01",1000,71,1.2,0,NOTHING);
        int[] marks={0};
        path.sample("rv01",1000,70,1.4,0,(x,a,b,z,d)->{
            require(a==71&&b==70,"Escalón sin recorte");marks[0]++;
        });
        require(marks[0]>0,"Falta la rodada de bajada");
    }

    public static void main(String... args){
        for(String model:List.of("rv01","r01","camion","tractor","excavadora","m01","prospector"))
            for(int dir:new int[]{1,-1})for(double yaw:new double[]{0,45,90,-117,-135,180,270,333}){
                var dense=straight(model,yaw,dir,144);
                var sparse=straight(model,yaw,dir,18);
                require(dense.equals(sparse),"Paso irregular para "+model+" · "+yaw+" · "+dir);
            }
        corners();
        stopped();
        System.out.printf("Huellas OK · 7 vehículos · 8 rumbos · avance y reversa · %d marcas · %d comprobaciones%n",prints,checks);
    }
}
