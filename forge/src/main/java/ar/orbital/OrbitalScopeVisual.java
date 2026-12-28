package ar.orbital;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static ar.orbital.OrbitalScopeFrame.*;
import static java.lang.Math.*;

/** Óptica sobre los soportes físicos. El cliente no consulta datos privados del
 * equipo. La presencia de cada placa sincronizada decide qué faceta dibujar. */
@Mod.EventBusSubscriber(modid=Orbital.MOD,value=Dist.CLIENT)
public final class OrbitalScopeVisual {
    private OrbitalScopeVisual(){}
    private static final double R=.955, PITCH=R*sqrt(3);
    private static final double[] deployed=new double[12];
    private static int last;
    private static int lastX,visible;
    private static double lastTime;
    private static final int[] AMBER={0xd38b30,0xe5a43e,0xefba55,0xf5cc75,0xffdd83,0xffeaaa};
    private static final double[] X=new double[6], Z=new double[6], CX=new double[6], CZ=new double[6];
    private static final BlockPos[] MARKS=new BlockPos[12];
    static{
        for(int i=0;i<6;i++){
            X[i]=sin(i*PI/3)*PITCH;Z[i]=-cos(i*PI/3)*PITCH;
            CX[i]=cos(i*PI/3);CZ[i]=sin(i*PI/3);
            MARKS[i]=PINS[i].above();
            MARKS[6+i]=new BlockPos((int)round(2*X[i]),0,(int)round(2*Z[i]));
        }
    }
    @SubscribeEvent public static void draw(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        var mc=Minecraft.getInstance();var level=mc.level;
        if(level==null||level.dimension()!=Orbital.ORBIT){last=0;return;}
        var eye=event.getCamera().getPosition();
        // Book distribuye equipos cada 2048 m. Como máximo hay un instrumento visible.
        int x=(int)round((eye.x-19)/2048.0)*2048+19;
        var o=new BlockPos(x,139,31);
        if(eye.distanceToSqr(x+.5,139.5,31.5)>160*160||!level.hasChunkAt(o)
                ||!level.getBlockState(o).is(Orbital.block(HUB))
                ||!level.getBlockState(o.below()).is(Orbital.block("orb_nucleo_solar"))
                ||!level.getBlockState(o.above()).is(Orbital.block("orb_pilar_solar"))){last=0;return;}
        double now=level.getGameTime()+event.getPartialTick();
        boolean fresh=last!=System.identityHashCode(level)||x!=lastX||now-lastTime>10||now<lastTime;
        last=System.identityHashCode(level);lastX=x;lastTime=now;
        var buffers=mc.renderBuffers().bufferSource();var pose=event.getPoseStack();
        var h=new Hull(pose,buffers,LightTexture.pack(11,14));
        h.at(x+.5-eye.x,139-eye.y,31.5-eye.z);
        double az=atan2(eye.z-31.5,eye.x-x-.5);
        int present=0;
        for(int i=0;i<12;i++){
            int j=i%6,k=(i+1)%6;
            if(!level.getBlockState(o.offset(MARKS[i])).is(Orbital.block(COAT)))continue;
            present|=1<<i;
            if(fresh)deployed[i]=now-30;
            else if((visible&(1<<i))==0)deployed[i]=now;
            double u=Hull.ease((now-deployed[i])/17);
            if(i<6)segment(h,X[j],Z[j],u,az);
            else {
                segment(h,2*X[j],2*Z[j],u,az);
                segment(h,X[j]+X[k],Z[j]+Z[k],Hull.ease((now-deployed[i]-4)/17),az);
            }
        }
        visible=present;
        if((present&FULL)==FULL){
            // Soportes del secundario. Las tres patas nacen en los bordes de facetas.
            for(int i=0;i<3;i++){
                h.at(0,2.14,0);h.turn(120*i);h.pitch(-56);
                h.box(0,-1.335,0,.066,2.67,.066,Hull.DARK);
                h.box(.036,-1.335,0,.018,2.67,.042,Hull.AL);
                h.back();
            }
            h.tube(1.93,.14,.39,.46,Hull.DARK);
            h.tube(2.07,.065,.47,.47,Hull.AL);
            h.tube(2.135,.035,.46,.46,0x73ffd2);
            h.tube(2.17,.15,.46,.31,Hull.DARK);
            h.tube(2.32,.036,.27,.27,Hull.WHITE);
        }
        h.back();buffers.endBatch(RenderType.entityCutoutNoCull(Hull.TEXTURE));
    }
    private static void segment(Hull h,double x,double z,double open,double az){
        if(open<=.001)return;
        double normal=atan2(z,x),slope=atan(.026*hypot(x,z));
        int shade=(int)round(2+1.4*cos(normal-az)-.25*hypot(x,z));
        double radius=R;
        if(open<1){
            // Se despliega sobre una bisagra tangente al lado interior.
            double angle=toDegrees(atan2(x,z)),fraction=1-radius/hypot(x,z);
            double px=x*fraction,pz=z*fraction;
            h.at(px,.5625,pz);h.turn(angle);h.pitch(-76*(1-open));h.turn(-angle);h.at(-px,-.5625,-pz);
        }
        for(int i=0;i<6;i++){
            int j=(i+1)%6;
            double nx=cos(normal)*sin(slope),nz=sin(normal)*sin(slope);
            double ax=x+radius*CX[i],az0=z+radius*CZ[i],bx=x+radius*CX[j],bz=z+radius*CZ[j];
            double ay=height(ax,az0),by=height(bx,bz);
            int gold=AMBER[max(0,min(AMBER.length-1,shade+(int)round(.93*cos((i+.5)*PI/3-az))))];
            // Cerco de grafito y junta de acero. La superficie se curva de
            // modo continuo en los seis vértices comunes de cada segmento.
            h.dot(ax,.5625,az0,CX[i],0,CZ[i],Hull.DARK);h.dot(bx,.5625,bz,CX[j],0,CZ[j],Hull.DARK);
            h.dot(bx,by,bz,CX[j],0,CZ[j],Hull.AL);h.dot(ax,ay,az0,CX[i],0,CZ[i],Hull.AL);
            double a=x+radius*.945*CX[i],c=z+radius*.945*CZ[i],b=x+radius*.945*CX[j],d=z+radius*.945*CZ[j];
            double y0=height(a,c),y1=height(b,d);
            h.dot(ax,ay,az0,0,1,0,Hull.DARK);h.dot(bx,by,bz,0,1,0,Hull.DARK);
            h.dot(b,y1,d,0,1,0,Hull.DARK);h.dot(a,y0,c,0,1,0,Hull.DARK);
            h.dot(x,height(x,z),z,-nx,cos(slope),-nz,gold);h.dot(a,y0,c,-nx,cos(slope),-nz,gold);
            h.dot(b,y1,d,-nx,cos(slope),-nz,gold);h.dot(x,height(x,z),z,-nx,cos(slope),-nz,gold);
        }
        if(open<1){h.back();h.back();}
    }
    private static double height(double x,double z){return .615+.013*(x*x+z*z);}
}
