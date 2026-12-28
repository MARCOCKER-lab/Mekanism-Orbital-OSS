package ar.orbital;


import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.SplittableRandom;
import static java.lang.Math.*;

@Mod.EventBusSubscriber(modid=Orbital.MOD,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class SpaceSky extends DimensionSpecialEffects {
    record Star(float x,float y,float z,float w,int color){}
    private static final double ORBIT_RADIUS=.64;
    private static final Vec3 NADIR = new Vec3(-.41,-.41,.89).normalize();
    private static final int NEAR=40,FAR=20;
    private final Star[] stars=new Star[1450];
    private final SkyGlobe atlas=new SkyGlobe();
    private final SkyGlobe.Pixel[] near=SkyGlobe.disc(NEAR),far=SkyGlobe.disc(FAR);
    SpaceSky(){
        super(Float.NaN,false,SkyType.NORMAL,false,false);
        var rng=new SplittableRandom(15433);
        for(int i=0;i<stars.length;i++){
            double a=rng.nextDouble()*2*PI,y=rng.nextDouble(-1,1),r=sqrt(1-y*y);
            stars[i]=new Star((float)(r*cos(a)),(float)y,(float)(r*sin(a)),(float)rng.nextDouble(.016,.063),
                switch(i%5){case 0->0xa6d7f6;case 1->0xffe5c6;case 2->0x8996ab;default->0xe0ecff;});
        }
    }
    @SubscribeEvent public static void register(RegisterDimensionSpecialEffectsEvent event){
        event.register(Orbital.id("space"),new SpaceSky());
    }
    public Vec3 getBrightnessDependentFogColor(Vec3 sky,float f){return new Vec3(.004,.008,.021);}
    public boolean isFoggyAt(int x,int z){return false;}
    // Forge calcula la tabla de luz con el día de la Tierra. Sustituimos sólo su
    // aporte celeste, conservando los paneles interiores, lámparas y visión nocturna.
    @Override public void adjustLightmapColors(ClientLevel level,float partial,float skyDarken,float flicker,
                                               float skyLight,int block,int sky,org.joml.Vector3f color){
        if(level.dimension()!=Orbital.MOON)return;
        var camera=net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera();
        var p=camera.getBlockPosition();
        int night=BoosterConfig.nightTicks();
        boolean shadow=Moon.polar(p.getZ())&&p.getY()<64;
        double elevation=shadow?-1:sin(PI*(Moon.phase(level.getGameTime(),p.getX(),night)+partial)/night);
        // El disco cruza el horizonte en lugar de encender toda la superficie de golpe.
        float edge=(float)min(1,max(0,(elevation+.045)/.09));
        float direct=edge*edge*(3-2*edge)*(.77f+.23f*(float)max(0,elevation));
        float light=.96f*LightTexture.getBrightness(level.dimensionType(),sky);
        float previous=.96f*skyLight*(.35f+.65f*skyDarken);
        color.add(light*(.075f+.885f*direct)-previous,
                  light*(.115f+.855f*direct)-previous,
                  light*(.18f+.82f*direct)-.96f*skyLight);
    }
    static void point(BufferBuilder b,Matrix4f mat,double x,double y,double z,int c){
        b.vertex(mat,(float)x,(float)y,(float)z).color(c>>16&255,c>>8&255,c&255,255).endVertex();
    }
    static void square(BufferBuilder b,Matrix4f mat,double x,double y,double z,double r,int c){
        point(b,mat,x-r,y-r,z,c);point(b,mat,x+r,y-r,z,c);point(b,mat,x+r,y+r,z,c);point(b,mat,x-r,y+r,z,c);
    }
    private static Vec3 right(Vec3 dir){
        return abs(dir.y)>.999999 ? new Vec3(-1,0,0) : new Vec3(-dir.z,0,dir.x).normalize();
    }
    // Cada disco mira hacia la cámara incluso al verlo a través de una ventanilla lateral.
    private static Matrix4f plane(Matrix4f mat,Vec3 dir,Vec3 x,Vec3 y,double radius){
        var local=new Matrix4f()
            .m00((float)x.x).m01((float)x.y).m02((float)x.z)
            .m10((float)y.x).m11((float)y.y).m12((float)y.z)
            .m20((float)-dir.x).m21((float)-dir.y).m22((float)-dir.z)
            .m30((float)(dir.x*28)).m31((float)(dir.y*28)).m32((float)(dir.z*28));
        return mat.mul(local.scale((float)(28*radius)),local);
    }
    private void globe(BufferBuilder b,Matrix4f mat,Vec3 dir,double radius,Vec3 sun,boolean earth,int spin,int wind){
        Vec3 x=right(dir),y=x.cross(dir);
        Matrix4f face=plane(mat,dir,x,y,radius);
        double sx=sun.dot(x),sy=sun.dot(y),sz=-sun.dot(dir);
        boolean close=radius>.2;
        double half=.5/(close?NEAR:FAR);
        for(var p:close?near:far){
            double light=sx*p.x()+sy*p.y()+sz*p.z();
            int color=earth ? atlas.earth(p,light,spin,wind) : SkyGlobe.moon(p,light);
            square(b,face,p.x(),p.y(),0,half,color);
        }
    }
    private void bodies(ClientLevel l,float partial,Camera cam,BufferBuilder b,Matrix4f mat){
        var pos=cam.getBlockPosition();
        int x=pos.getX();
        boolean surface=l.dimension()==Orbital.MOON;
        boolean lunar=surface||pos.getZ()>235;
        long time=l.getGameTime();
        Vec3 sun;
        if(lunar){
            int night=BoosterConfig.nightTicks();
            double a=PI*(Moon.phase(time,x,night)+partial)/night;
            sun=new Vec3(cos(a),sin(a),0);
        }else{
            double a=2*PI*(floorMod(time,14400)+partial)/14400;
            // Worlds.sun apaga la generación con cos < 0 y |sin| < .8.
            // En ese punto la proyección del Sol cae justo sobre el limbo terrestre.
            sun=NADIR.scale(-cos(a)).add(right(NADIR).scale(.75*ORBIT_RADIUS*sin(a))).normalize();
        }
        if(!surface||!Moon.polar(pos.getZ())||pos.getY()>=64){
            Vec3 side=right(sun);
            var face=plane(mat,sun,side,side.cross(sun),.04);
            square(b,face,0,0,0,1.14,0xdf9653);
            square(b,face,0,0,0,1.07,0xffe3a6);
            square(b,face,0,0,0,1,0xfffefa);
        }
        int spin=SkyGlobe.offset(l.getDayTime(),24000)-36*256;
        int wind=SkyGlobe.offset(time,96000);
        if(surface){
            if(!Moon.far(x)){
                double elevation=.205*cos(x*PI/1024)-.085;
                var earth=new Vec3(-.33,elevation,-.94).normalize();
                globe(b,mat,earth,.076,sun,true,spin,wind);
            }
        }else{
            var distant=new Vec3(.55,.32,.86).normalize();
            globe(b,mat,distant,lunar?.08:.052,sun,lunar,spin,wind);
            globe(b,mat,NADIR,ORBIT_RADIUS,sun,!lunar,spin,wind);
        }
    }
    @Override public boolean renderSky(ClientLevel l,int tick,float partial,PoseStack pose,Camera cam,Matrix4f proj,boolean foggy,Runnable setup){
        setup.run();
        RenderSystem.depthMask(false);RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var b=Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        var mat=pose.last().pose();
        var look=cam.getLookVector();
        for(var s:stars){
            if(look.dot(s.x(),s.y(),s.z())<-.01f)continue;
            if(abs(s.y())>max(abs(s.x()),abs(s.z()))){
                double x=s.x()*44,y=s.y()*44,z=s.z()*44,w=s.w();
                point(b,mat,x-w,y,z-w,s.color());point(b,mat,x+w,y,z-w,s.color());
                point(b,mat,x+w,y,z+w,s.color());point(b,mat,x-w,y,z+w,s.color());
            }else if(abs(s.z())>=abs(s.x()))square(b,mat,s.x()*44,s.y()*44,s.z()*44,s.w(),s.color());
            else{
                double x=s.x()*44,y=s.y()*44,z=s.z()*44,w=s.w();
                point(b,mat,x,y-w,z-w,s.color());point(b,mat,x,y+w,z-w,s.color());
                point(b,mat,x,y+w,z+w,s.color());point(b,mat,x,y-w,z+w,s.color());
            }
        }
        bodies(l,partial,cam,b,mat);
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();RenderSystem.depthMask(true);
        return true;
    }
}
