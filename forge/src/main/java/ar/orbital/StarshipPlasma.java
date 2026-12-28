package ar.orbital;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

import static java.lang.Math.*;

/** Escape de los motores en vuelo. El reloj de la entidad también sincroniza a los observadores. */
final class StarshipPlasma {
    private StarshipPlasma(){}

    // El labio coincide con el último anillo de las campanas de StarshipAssembly.
    private static final double LIP=-.65, RADIUS=.78;
    private static final int SIDES=12;
    private static final double[] X=new double[SIDES], Z=new double[SIDES];
    static {
        for(int i=0;i<SIDES;i++){
            double a=Hull.TAU*i/SIDES;
            X[i]=cos(a);Z[i]=sin(a);
        }
    }

    static void booster(Hull h,MultiBufferSource buffers,double time){
        double vacuum=Hull.ease((time-StarshipFlight.HANDOFF)/410.);
        double power=StarshipFlight.boost(time);
        if(power<=0)return;
        // Los 33 chorros nacen en las bocas del modelo, tras dejar el fuego del foso.
        for(int ring=0;ring<StarshipAssembly.rings();ring++){
            int count=StarshipAssembly.outlets(ring);
            double r=StarshipAssembly.distance(ring);
            for(int i=0;i<count;i++){
                double angle=Hull.TAU*i/count;
                h.at(r*cos(angle),LIP,r*sin(angle));
                jet(h,buffers,time,angle+ring,.352,(17-ring*1.5)+11*vacuum,power,vacuum);
                h.back();
            }
        }
    }

    static void ship(Hull h,MultiBufferSource buffers,double time){
        // Al encender todavía se aleja Super Heavy. La estela crece dentro del espacio libre.
        double reach=min(24,12+.54*max(0,time-StarshipFlight.IGNITION));
        cluster(h,buffers,time,3,1.55,reach,StarshipFlight.thrust(time),1);
    }

    static void brake(Hull h,MultiBufferSource buffers,double time,double height){
        if(time<1800||time>=2200)return;
        double power=(.43+.45*Hull.ease((time-1920)/146))*(1-Hull.ease((time-2170)/30));
        cluster(h,buffers,time,3,1.55,min(15,height-1.75),power,0);
    }
    private static void cluster(Hull h,MultiBufferSource buffers,double time,int count,double offset,
                                double reach,double power,double vacuum){
        if(power<=0)return;
        for(int i=0;i<count;i++){
            double a=Hull.TAU*i/count;
            h.at(offset*cos(a),LIP,offset*sin(a));
            jet(h,buffers,time,a,RADIUS,reach,power,vacuum);
            h.back();
        }
    }

    // Perfiles medidos desde la boca en fracciones de longitud y radios de tobera.
    // Las tres capas se disipan por transparencia, sin cerrar el chorro en una punta.
    private record Band(double distance,double radius,int rgb,double alpha){}
    private static final Band[] CORE={
        new Band(0,0,0xffffff,1),
        new Band(0,.88,0xfafcff,.96),
        new Band(.035,.97,0xf5fdff,.91),
        new Band(.081,.76,0xe3faff,.83),
        new Band(.14,1.01,0xccf6ff,.73),
        new Band(.20,.83,0xb6eeff,.56),
        new Band(.28,1.10,0x88ddff,.33),
        new Band(.38,1.26,0x72caff,.15),
        new Band(.55,1.41,0x649fff,0)
    };
    private static final Band[] FLOW={
        new Band(0,.98,0x92edff,.49),
        new Band(.043,1.19,0xa5faff,.42),
        new Band(.11,1.28,0x79e9ff,.34),
        new Band(.19,1.38,0x68c8ff,.30),
        new Band(.29,1.59,0x68aaff,.23),
        new Band(.41,1.72,0x618eff,.17),
        new Band(.54,1.89,0x677dfc,.10),
        new Band(.67,2.07,0x767afa,.045),
        new Band(.81,2.30,0x7e79e1,0)
    };
    private static final Band[] MANTLE={
        new Band(0,1,0x8fdfff,.12),
        new Band(.065,1.48,0x66ceff,.16),
        new Band(.16,1.83,0x64aaff,.125),
        new Band(.28,2.08,0x5e8dff,.094),
        new Band(.42,2.42,0x697ef7,.072),
        new Band(.57,2.78,0x7773f1,.050),
        new Band(.72,3.15,0x8572ed,.033),
        new Band(.87,3.60,0x8475db,.015),
        new Band(1,4,0x8679d0,0)
    };

    // La descarga lateral se expande y pierde densidad, sin núcleo de llama.
    private static final Band[] GAS={
        new Band(0,.97,0xffefd7,.48),
        new Band(.055,1.18,0xfff4e3,.40),
        new Band(.18,1.75,0xfaf8ee,.26),
        new Band(.34,2.57,0xe8f0f3,.15),
        new Band(.59,3.43,0xd4e3eb,.071),
        new Band(.81,4.27,0xced9e1,.024),
        new Band(1,5.18,0xc5d2df,0)
    };
    static void gas(Hull h,MultiBufferSource buffers,double time,double phase,double age,double power){
        if(power<=0)return;
        var sink=buffers.getBuffer(RenderType.entityTranslucentEmissive(Hull.TEXTURE,false));
        double travel=2.55*Hull.ease(age/5)*(.68+.32*power);
        sheet(h.pose.last(),sink,GAS,time,phase,.106,travel,.57,sqrt(power));
    }

    // El llamante sitúa el origen en la boca, con el escape en -Y. Dibujar tras las piezas opacas.
    static void jet(Hull h,MultiBufferSource buffers,double time,double phase,double radius,double reach,
                    double power,double vacuum){
        if(power<=0)return;
        var pose=h.pose.last();
        var sink=buffers.getBuffer(RenderType.entityTranslucentEmissive(Hull.TEXTURE,false));
        double length=reach*sqrt(power)*(.945+.034*sin(.63*time+phase)+.021*cos(.94*time-2*phase));
        // La campana corta de la cápsula también admite un chorro de menos de un bloque.
        double spread=vacuum*min(1,length/(radius*36));
        double glow=sqrt(power);
        sheet(pose,sink,CORE,time,phase,radius,length,spread,glow);
        sheet(pose,sink,FLOW,time,phase,radius,length,spread,glow);
        sheet(pose,sink,MANTLE,time,phase,radius,length,spread,glow);
    }

    private static void sheet(PoseStack.Pose pose,VertexConsumer sink,Band[] bands,double time,
                              double phase,double radius,double length,double spread,double glow){
        for(int j=1;j<bands.length;j++){
            Band a=bands[j-1],b=bands[j];
            for(int i=0;i<SIDES;i++){
                int next=(i+1)%SIDES;
                point(pose,sink,a,i,time,phase,radius,length,spread,glow);
                point(pose,sink,b,i,time,phase,radius,length,spread,glow);
                point(pose,sink,b,next,time,phase,radius,length,spread,glow);
                point(pose,sink,a,next,time,phase,radius,length,spread,glow);
            }
        }
    }

    private static void point(PoseStack.Pose pose,VertexConsumer sink,Band band,int i,double time,
                              double phase,double radius,double length,double spread,double glow){
        double u=band.distance,angle=Hull.TAU*i/SIDES;
        // Ondas que se propagan aguas abajo. La primera corona siempre es circular y fija al motor.
        double wave=.61*sin(14*u-.56*time+phase+3*angle)+.39*sin(27*u-1.04*time-phase-2*angle);
        double breadth=band.radius*(1+u*(1.08*spread-.39));
        // Cerca de la boca el halo permanece estrecho incluso durante el apagado.
        double width=breadth*(1+.23*u*wave);
        double r=radius*(width<=1?width:1+(width-1)*min(1,length/(radius*17)));
        double y=-u*length*(1+.11*u*wave);
        double alpha=Hull.clip(band.alpha*glow*(1+.78*u*wave));
        int rgb=band.rgb;
        sink.vertex(pose.pose(),(float)(X[i]*r),(float)y,(float)(Z[i]*r))
            .color(rgb>>16&255,rgb>>8&255,rgb&255,(int)round(255*alpha))
            .uv(.5f,.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
            .normal(0,1,0).endVertex();
    }
}
