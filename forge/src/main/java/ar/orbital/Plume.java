package ar.orbital;


import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import static java.lang.Math.*;

final class Plume {
    final PoseStack pose;
    final VertexConsumer v;
    final double time;
    final boolean kerosene;
    Plume(PoseStack stack,MultiBufferSource buf,double time,boolean light){
        pose=stack;v=buf.getBuffer(RenderType.entityTranslucent(Hull.TEXTURE));this.time=time;kerosene=light;
    }
    void point(double x,double y,double z,int color,double a){
        var p=pose.last();
        v.vertex(p.pose(),(float)x,(float)y,(float)z).color(color>>16&255,color>>8&255,color&255,(int)(255*Hull.clip(a)))
          .uv(.5f,.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(p.normal(),0,1,0).endVertex();
    }
    void ring(double x,double z,double phase,int layer,int segment,int n,double len,double scale){
        double u=segment/16.,a=n*PI/5;
        double rough=sin(phase+u*9+a*3+time*1.6)+.4*cos(phase-u*15+a*4+time*2.13);
        double span=(kerosene?.7:.78)*(1+.14*sin(28*u-.4*time+phase))*(1+.17*rough*u);
        double r=scale*span*(1+u*1.95-pow(u,3)*2.8);
        if(layer==1)r*=1.42;
        if(layer==2)r*=1.95;
        double y=-.56-len*u*(1+rough*.105*u);
        int c=layer==0?(u<.25?0xf3ffff:u<.55?0xfffbd2:0xffbf61):
              kerosene?(u<.34?0xffd15a:u<.66?0xff8a26:0xe34e16):(u<.27?0x8efaff:u<.57?0x9d9aff:u<.82?0xff92ac:0xff693f);
        double alpha=(layer==0?.98:layer==1?.46:.13)*pow(1-u,layer==0?.7:1.2);
        point(x+cos(a)*r+u*.19*sin(phase+time*.7),y,z+sin(a)*r+u*.14*cos(phase+time*.5),c,alpha);
    }
    void flames(){
        int count=kerosene?4:6;
        for(int i=0;i<count;i++){
            double phase=2*PI*i/count;
            double radius=kerosene?.65:2.9,scale=kerosene?.61:1;
            double len=(kerosene?9:16)*(.4+.6*Hull.ease(time/38))*(.9+.1*sin(1.42*time+i)+.055*cos(.81*time+i*2));
            for(int layer=0;layer<3;layer++)for(int j=0;j<16;j++)for(int n=0;n<10;n++){
                double x=radius*cos(phase),z=radius*sin(phase),size=len*(layer==0?.75:1);
                ring(x,z,phase,layer,j,n,size,scale);ring(x,z,phase,layer,j,n+1,size,scale);
                ring(x,z,phase,layer,j+1,n+1,size,scale);ring(x,z,phase,layer,j+1,n,size,scale);
            }
        }
    }
    void vapor(double rise){
        if(time>245)return;
        for(int n=0;n<156;n++){
            double age=(time-(n%39)*2.9-n%3*.18)/106;
            if(age<0||age>1)continue;
            double a=(n/39)*PI/2+.41*sin(n*23);
            double reach=2+age*(14+5*sin(78*n))+cos(n*11)*1.25;
            double y=-rise+age*(2+5*abs(cos(n*33.2)))-1.3;
            double size=.85+age*(2.5+1.5*abs(cos(n*4)));
            int c=age<.14?0xffd8aa:n%3==0?0xb8b8bd:n%3==1?0xe3e2de:0x989da6;
            double x=cos(a)*reach,z=sin(a)*reach;
            double alpha=.54*(1-age);
            for(int axis=0;axis<3;axis++)for(int i=0;i<12;i++){
                double r=i*PI/6,s=(i+1)*PI/6;
                point(x,y,z,c,alpha);
                point(x+(axis==0?0:cos(r)*size),y+(axis==1?0:axis==0?cos(r)*size:sin(r)*size),z+(axis==2?0:sin(r)*size),c,alpha*.12);
                point(x+(axis==0?0:cos(s)*size),y+(axis==1?0:axis==0?cos(s)*size:sin(s)*size),z+(axis==2?0:sin(s)*size),c,alpha*.12);
                point(x,y,z,c,alpha);
            }
        }
    }
}
