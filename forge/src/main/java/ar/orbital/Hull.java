package ar.orbital;


import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

import static java.lang.Math.*;

// Las coordenadas están en bloques. Cada tramo puede conservar la pose
// del último tick productivo incluso al descargar el chunk.
final class Hull {
    static final ResourceLocation TEXTURE=Orbital.id("textures/shell.png");
    static final int WHITE=0xe7edef, AL=0xb8c6cf, DARK=0x263745, GLASS=0x15526a, SAFETY=0xf5ac43, BLUE=0x225c95, HOT=0xff902b;
    static final double TAU=PI*2;
    // Marca interna del renderer, fuera del RGB. Permite variar el tono del metal incandescente.
    static final int EMISSIVE=1<<24;
    final PoseStack pose;
    final VertexConsumer v;
    final int light;
    Hull(PoseStack pose,MultiBufferSource buf,int light){
        this.pose=pose;this.v=buf.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));this.light=light;
    }
    void at(double x,double y,double z){pose.pushPose();pose.translate(x,y,z);}
    void back(){pose.popPose();}
    void turn(double degrees){pose.mulPose(Axis.YP.rotationDegrees((float)degrees));}
    void pitch(double degrees){pose.mulPose(Axis.XP.rotationDegrees((float)degrees));}
    void dot(double x,double y,double z,double nx,double ny,double nz,int c){
        uv(x,y,z,nx,ny,nz,c,.5,.5);
    }
    void uv(double x,double y,double z,double nx,double ny,double nz,int c,double u,double w){
        var a=pose.last();
        v.vertex(a.pose(),(float)x,(float)y,(float)z).color((c>>16)&255,(c>>8)&255,c&255,255).uv((float)u,(float)w)
        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2((c&EMISSIVE)!=0||c==HOT||c==0x82faff||c==0x73ffd2||c==0xffd377||c==0xfff9eb?15728880:light)
        .normal(a.normal(),(float)nx,(float)ny,(float)nz).endVertex();
    }
    void box(double x,double y,double z,double w,double h,double d,int c){
        double a=x-w/2,b=y-h/2,e=z-d/2,i=a+w,j=b+h,k=e+d;
        for(int sign=-1;sign<=1;sign+=2){
            double u=sign<0?a:i,r=sign<0?b:j,s=sign<0?e:k;
            dot(u,b,e,sign,0,0,c);dot(u,j,e,sign,0,0,c);dot(u,j,k,sign,0,0,c);dot(u,b,k,sign,0,0,c);
            dot(a,r,e,0,sign,0,c);dot(i,r,e,0,sign,0,c);dot(i,r,k,0,sign,0,c);dot(a,r,k,0,sign,0,c);
            dot(a,b,s,0,0,sign,c);dot(i,b,s,0,0,sign,c);dot(i,j,s,0,0,sign,c);dot(a,j,s,0,0,sign,c);
        }
    }
    void tube(double y,double h,double r,double top,int color){arc(y,h,r,top,color,0,TAU,true);}
    void arc(double y,double h,double r,double top,int color,double start,double length,boolean cap){
        int count=max(2,(int)ceil((r>2?36:16)*length/TAU));
        double slope=(r-top)/h,inv=1/sqrt(1+slope*slope);
        for(int i=0;i<count;i++){
            double a=start+length*i/count,b=start+length*(i+1)/count;
            double ax=cos(a),az=sin(a),bx=cos(b),bz=sin(b),nx=cos((a+b)/2)*inv,nz=sin((a+b)/2)*inv;
            dot(r*ax,y,r*az,nx,slope*inv,nz,color);dot(top*ax,y+h,top*az,nx,slope*inv,nz,color);
            dot(top*bx,y+h,top*bz,nx,slope*inv,nz,color);dot(r*bx,y,r*bz,nx,slope*inv,nz,color);
            if(cap){
                dot(0,y+h,0,0,1,0,color);dot(top*ax,y+h,top*az,0,1,0,color);dot(top*bx,y+h,top*bz,0,1,0,color);dot(0,y+h,0,0,1,0,color);
                dot(0,y,0,0,-1,0,DARK);dot(r*ax,y,r*az,0,-1,0,DARK);dot(r*bx,y,r*bz,0,-1,0,DARK);dot(0,y,0,0,-1,0,DARK);
            }
        }
    }
    static double clip(double t){return max(0,min(1,t));}
    static double ease(double t){double x=clip(t);return x*x*(3-2*x);}
    void heavy(boolean upper,double seconds,boolean thrust){
        new StarshipAssembly(this,upper,seconds).render(thrust);
        if(upper&&seconds>=1220)GasValves.fittings(this);
    }
    void light(double f,boolean dragon,boolean thrust,boolean firstOnly){
        FalconHull.render(this,f,dragon,thrust,firstOnly);
    }
    // Las dos caras del reflector usan la misma teselación para cerrar cada junta.
    void dish(){
        int graphite=0x363b40,steel=0x868f96;
        tube(0,1.8,.34,.34,graphite);
        for(int i=0;i<8;i++){at(0,0,0);turn(45*i);box(.33,.86,0,.09,1.68,.12,steel);back();}
        tube(1.47,.18,.53,.53,steel);tube(1.65,.19,.50,.50,graphite);
        tube(1.73,.035,.51,.51,0x73ffd2);
        for(int k:new int[]{-1,1}){
            double x=k*.54;box(x,2.68,0,.25,1.82,.52,steel);box(x,3.42,0,.36,.47,.6,graphite);
            box(x,2.66,.274,.195,.65,.05,graphite);
            at(x,3.48,0);pose.mulPose(Axis.ZP.rotationDegrees(-90*k));
            tube(.12,.15,.31,.31,steel);tube(.275,.05,.22,.22,graphite);tube(.33,.04,.13,.13,0xca8652);back();
        }
        at(0,3.5,-.3);pitch(62);
        tube(-.74,.74,.55,.72,graphite);
        for(int i=0;i<5;i++){
            double a=.36+i*.59,b=a+.59,ya=.107*a*a,yb=.107*b*b;
            for(int j=0;j<36;j++){
                double x=j*TAU/36,z=(j+1)*TAU/36;
                int face=(i+j)%3==0?0xc6ced2:(j/3)%2==0?0xe4e8e6:0xd7dedd;
                for(int side=0;side<2;side++){
                    double sign=side==0?1:-1;
                    for(int k=0;k<4;k++){
                        boolean outer=k==1||k==2;double r=outer?b:a,ang=k<2?x:z;
                        double norm=1/sqrt(1+.214*.214*r*r);
                        uv(r*cos(ang),(outer?yb:ya)-.105*side,r*sin(ang),
                            -sign*.214*r*norm*cos(ang),sign*norm,-sign*.214*r*norm*sin(ang),
                            side==0?face:steel,(j%3+(k<2?0:1))*.165,outer?.996:.503);
                    }
                }
            }
        }
        arc(1.05,.18,3.31,3.31,graphite,0,TAU,false);
        arc(1.21,.055,3.34,3.34,steel,0,TAU,false);
        arc(1.18,.08,3.32,3.22,graphite,0,TAU,false);
        for(int i=0;i<12;i++){
            at(0,0,0);turn(i*30);
            for(int j=0;j<5;j++){
                double d=.655+j*.59;
                at(0,.107*d*d-.134,d);pitch(-toDegrees(atan(.214*d)));
                box(0,0,0,.11,.14,.61*sqrt(1+.214*.214*d*d),graphite);back();
            }
            box(0,1.119,3.312,.18,.21,.103,graphite);
            box(0,1.119,3.37,.075,.08,.02,i%3==0?0xe6a134:steel);
            if(i%3==0){
                at(0,1.855,1.51);pitch(-62);box(0,0,0,.082,3.24,.082,graphite);
                box(0,1.25,0,.125,.48,.125,steel);back();
                box(0,1.08,2.98,.26,.19,.28,graphite);
            }
            back();
        }
        tube(.014,.13,.62,.56,graphite);tube(.144,.11,.47,.39,steel);tube(.254,.12,.33,.29,graphite);
        tube(.37,.035,.21,.21,0x73ffd2);
        tube(2.49,.44,.32,.23,graphite);tube(2.39,.13,.38,.38,steel);
        tube(2.51,.044,.395,.395,0xb27149);tube(2.76,.08,.293,.293,steel);
        tube(2.92,.07,.25,.25,graphite);tube(2.99,.04,.189,.189,0x73ffd2);
        back();
    }
    void ground(Craft craft,float partial){
        GroundVehicles.render(this,craft,partial);
    }
}
