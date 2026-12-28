package ar.orbital;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

import static java.lang.Math.*;

/** Aire incandescente sobre el escudo de Dragon. Coordenadas locales del escudo, con la base en Y=0. */
final class DragonPlasma {
    private DragonPlasma(){}

    // Un perfil continuo desde el punto de estancamiento hasta la estela.
    // La corona blanco cálido abraza el labio de 1,56 bloques. La intensidad
    // cae muy rápido a la altura de las ventanas y se pierde en el flujo.
    private record Band(double radius,double y,int rgb,double opacity){}
    private static final Band[] SHOCK={
        new Band(0,    -.176,0xff9369,.47),
        new Band(.78,  -.158,0xffaa57,.55),
        new Band(1.31, -.123,0xffcb73,.83),
        new Band(1.50, -.077,0xffedbc,.98),
        new Band(1.59, -.012,0xfffbe8,.99),
        new Band(1.64,  .073,0xffe08e,.94),
        new Band(1.69,  .181,0xff9d52,.76),
        new Band(1.76,  .349,0xff6437,.53),
        new Band(1.84,  .607,0xfc463d,.32),
        new Band(1.93,  .972,0xf54955,.19),
        new Band(2.02, 1.462,0xf16384,.12),
        new Band(2.11, 2.181,0xec8cc9,.066),
        new Band(2.17, 3.070,0xd3a9eb,.029),
        new Band(2.22, 4.100,0xacb8fe,0)
    };
    // Envoltura más difusa y separada del frente de choque.
    private static final Band[] HALO={
        new Band(.94,  -.308,0xff7656,0),
        new Band(1.43, -.236,0xff8a47,.17),
        new Band(1.67, -.096,0xffb863,.30),
        new Band(1.80,  .087,0xff8c45,.23),
        new Band(1.94,  .366,0xff6754,.14),
        new Band(2.08,  .762,0xf94b63,.082),
        new Band(2.22, 1.331,0xf86894,.033),
        new Band(2.39, 2.510,0xc98cf8,0)
    };
    private static final int SIDES=48;
    private static final double[] X=new double[SIDES],Z=new double[SIDES];
    static {
        for(int i=0;i<SIDES;i++){
            double a=Hull.TAU*i/SIDES;
            X[i]=cos(a);Z[i]=sin(a);
        }
    }

    static void draw(PoseStack.Pose pose,MultiBufferSource buffers,double time,double heat,double pitch){
        if(heat<=0)return;
        var sink=buffers.getBuffer(RenderType.entityTranslucentEmissive(Hull.TEXTURE,false));
        // La cápsula entra inclinada. En el sistema del escudo, el viento
        // relativo tiene componente axial y otra tangencial hacia +Z.
        double drift=-tan(toRadians(pitch));
        sheet(pose,sink,SHOCK,time,heat,drift);
        sheet(pose,sink,HALO,time,heat,drift);
    }

    private static void sheet(PoseStack.Pose pose,VertexConsumer sink,Band[] bands,double time,double heat,double drift){
        for(int j=1;j<bands.length;j++){
            Band a=bands[j-1],b=bands[j];
            for(int i=0;i<SIDES;i++){
                int next=(i+1)%SIDES;
                emit(pose,sink,a,i,time,heat,drift);
                emit(pose,sink,b,i,time,heat,drift);
                emit(pose,sink,b,next,time,heat,drift);
                emit(pose,sink,a,next,time,heat,drift);
            }
        }
    }

    private static void emit(PoseStack.Pose pose,VertexConsumer sink,Band band,int i,double time,double heat,double drift){
        double a=Hull.TAU*i/SIDES,y=band.y;
        // Ondas transportadas desde el escudo. El anillo comparte vértices
        // contiguos incluso al cerrar la vuelta, sin chispas desconectadas.
        double wake=Hull.ease(y/.95);
        double phase=y*4.6-time*.31;
        double wave=.53*sin(phase+3*a)+.31*sin(phase*1.69-7*a)+.16*cos(phase*.79+11*a);
        double radius=band.radius+heat*wake*(.074*wave+.035*sin(5*a+.42*phase));
        double density=1-wake*.07+wake*(.55*wave+.34*cos(8*a+.56*wave));
        // Al enfriarse se acorta la estela, sin despegar la corona del escudo.
        if(y>0)y*=.43+.57*heat;
        double z=Z[i]*radius+max(0,y)*drift;
        double alpha=Hull.clip(band.opacity*heat*density);
        int color=band.rgb;
        sink.vertex(pose.pose(),(float)(X[i]*radius),(float)y,(float)z)
            .color(color>>16&255,color>>8&255,color&255,(int)round(alpha*255))
            .uv(.5f,.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
            .normal(0,1,0).endVertex();
    }
}
