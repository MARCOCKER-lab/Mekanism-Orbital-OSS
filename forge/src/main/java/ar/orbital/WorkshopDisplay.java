package ar.orbital;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraftforge.client.model.data.ModelData;
import static java.lang.Math.*;

/** Detalles de las caras funcionales, en píxeles del modelo. Solo se carga desde el renderizador cliente. */
final class WorkshopDisplay {
    static final int MINT=0x73ffd2, ICE=0x82faff, AMBER=0xffd377, STEEL=0x92989b, GRAPHITE=0x30363a;

    private static double productiveTick(Machine m,float partial){
        double elapsed=m.live&&!m.paused?max(0,min(10,m.getLevel().getGameTime()-m.receivedAt+partial)):0;
        return min(m.work,m.progress+elapsed);
    }
    private static void piece(PoseStack pose,MultiBufferSource buf,int light,String name,double x,double y,double z,float sx,float sy,float sz){
        pose.pushPose();pose.translate(x,y,z);pose.scale(sx,sy,sz);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Orbital.block(name).defaultBlockState(),
            pose,buf,light,OverlayTexture.NO_OVERLAY,ModelData.EMPTY,null);
        pose.popPose();
    }
    static void workshop(Machine m,float partial,PoseStack pose,MultiBufferSource buf,int light){
        if(m.getLevel()==null)return;
        double distance=m.getBlockPos().distToCenterSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
        if(distance>80*80)return;
        double tick=productiveTick(m,partial);
        light=max(light,0xb000a0);
        if(m.kind().equals("laminador"))form(m,tick,pose,buf,light);
        else bench(m,tick,pose,buf,light,distance<=36*36);
    }
    private static void form(Machine m,double tick,PoseStack pose,MultiBufferSource buf,int light){
        // Los rodillos sólo avanzan cuando se abre la matriz. El último golpe
        // libera la pieza completa sobre la bandeja, independientemente del ritmo.
        int hits=WorkshopEffects.strokes(m.work);
        double f=tick/max(1,m.work),cycle=hits*f;
        int pass=min(hits-1,(int)cycle);
        double u=cycle-pass;
        double press=Hull.ease((u-.10)/.37)-Hull.ease((u-.54)/.21);
        double advance=Hull.ease((u-.75)/.25);
        double step=7./(hits-1);
        double z=2.25+pass*step+(pass<hits-1?step:9.3)*advance;
        piece(pose,buf,light,"orb_matriz",0,(12-4.9*press)/16,0,1,1,1);
        if(m.work==0){piece(pose,buf,light,"orb_rodillos",0,.39,.25,1,1,1);return;}
        boolean panel=m.recipe.equals("panel"), wire=m.recipe.equals("aporte"), profile=m.recipe.equals("larguero");
        if(!panel&&!wire&&!profile)piece(pose,buf,light,"orb_rodillos",0,.39,(z-1)/16,1,1,1);
        Hull h=new Hull(pose,buf,light);h.at(0,0,0);
        pose.scale(.0625f,.0625f,.0625f);
        if(panel)sheet(h,z);
        if(wire||profile){
            int n=wire?4:2;
            for(int i=0;i<n;i++){
                double x=8+(i-(n-1)*.5)*(wire?4.3:9.6);
                h.box(x,6.68,z+6,wire?.78:6.6,.78,12,Hull.AL);
                if(profile&&z+12>14.5){
                    double start=max(z,14.5),length=z+12-start;
                    for(int side=-1;side<=1;side+=2)
                        h.box(x+3*side,7.62,start+length/2,.6,1.35,length,STEEL);
                }
            }
        }
        int status=!m.live||m.paused?AMBER:press>.9?0xfff9eb:MINT;
        for(int side=-1;side<=1;side+=2){
            double x=8+19*side;
            pixel(h,x-1,15.8-3.8*press,16.54,2,.85,status);
            pixel(h,x-2.4,19.2,16.68,4.8,.85,status);
        }
        pixel(h,3,24.8,16.12,10*f,.92,status);
        h.back();
    }
    // La parte que queda debajo de la matriz sigue plana. A la salida se ve el arco
    // de la chapa con espesor, incluyendo su canto delantero sobre el transportador.
    private static void sheet(Hull h,double z){
        for(int i=0;i<12;i++){
            double a=(i-6)/6.,b=(i-5)/6.;
            for(double back=z;back<z+12;){
                double front=min(z+12,back<14.1?14.1:back+3.2);
                int color=(i==0||i==11)?STEEL:(i%2==0?0xbbc7cc:0xc4ced2);
                edge(h,a,back,0,1,0,color);edge(h,b,back,0,1,0,color);
                edge(h,b,front,0,1,0,color);edge(h,a,front,0,1,0,color);
                edge(h,a,back,-.76,-1,0,STEEL);edge(h,a,front,-.76,-1,0,STEEL);
                edge(h,b,front,-.76,-1,0,STEEL);edge(h,b,back,-.76,-1,0,STEEL);
                if(i==0||i==11){
                    double side=i==0?a:b;
                    edge(h,side,back,0,0,0,Hull.WHITE);edge(h,side,front,0,0,0,Hull.WHITE);
                    edge(h,side,front,-.76,0,0,STEEL);edge(h,side,back,-.76,0,0,STEEL);
                }
                back=front;
            }
            edge(h,a,z+12,0,0,1,Hull.WHITE);edge(h,b,z+12,0,0,1,Hull.WHITE);
            edge(h,b,z+12,-.76,0,1,STEEL);edge(h,a,z+12,-.76,0,1,STEEL);
            edge(h,a,z,0,0,-1,Hull.WHITE);edge(h,b,z,0,0,-1,Hull.WHITE);
            edge(h,b,z,-.76,0,-1,STEEL);edge(h,a,z,-.76,0,-1,STEEL);
        }
    }
    private static void edge(Hull h,double s,double z,double offset,double ny,double nz,int color){
        double bend=Hull.ease((z-14.1)/6.4),slope=.78*s*bend;
        double nx=ny==0?(nz==0?s:0):-ny*sin(slope);
        h.dot(8+s*(10-s*s*bend),7.05+3.6*s*s*bend+offset,z,nx,ny*cos(slope),nz,color);
    }

    private static void bench(Machine m,double tick,PoseStack pose,MultiBufferSource buf,int light,boolean near){
        boolean mounted=Frames.check(m,"banco",null).isEmpty();
        boolean needsFrame=m.work>0&&WorkshopEffects.framed(m),framed=mounted&&needsFrame;
        if(!mounted&&(m.work<=0||!near))return;
        double f=tick/max(1,m.work);
        double x=0,drop=0,angle=0,arc=0;
        double reach=switch(m.recipe){case "motor"->3.9;case "mamparo"->7.6;default->5.1;};
        int dir=1;
        if(framed){
            int count=WorkshopEffects.passes(m.work),pass=WorkshopEffects.passAt(m.work,tick);
            double fraction=f*count-pass;
            // El arco sigue la misma pista temporal que el sonido del servidor.
            arc=(tick-WorkshopEffects.weldStart(m.work,pass))*WorkshopEffects.weldPitch(pass)/20-.13;
            dir=(pass&1)==0?1:-1;
            double approach=Hull.ease(tick/10)*Hull.ease((m.work-tick)/10);
            x=dir*reach*(2*Hull.clip(arc/1.32)-1)*approach;
            drop=Hull.ease((arc+.37)/.37)-Hull.ease((arc-1.32)/.37);
            // La cuna gira entre costuras, siempre con la boquilla levantada.
            angle=90*(pass+(pass+1<count?.5*Hull.ease((fraction-.86)/.14):0)
                -(pass>0?.5*(1-Hull.ease(fraction/.14)):0));
        }
        if(mounted){
            // La cuna está un bloque detrás del control. Cada apoyo ocupa los
            // 10 px exteriores del soporte y la viga entra en el canal del carro.
            for(int sign=-1;sign<=1;sign+=2){
                double offset=19.*sign/16;
                piece(pose,buf,light,"orb_central",offset,1,-1,1,1,1);
                piece(pose,buf,light,"orb_columna",offset,1.5,-1,1,1,1);
                piece(pose,buf,light,"orb_central",offset,2.5,-1,1,1,1);
            }
            piece(pose,buf,light,"orb_viga",0,2.5,-1,1,1,1);
            piece(pose,buf,light,"orb_cabezal",x/16,38./16,-1,1,1,1);
        }
        Hull h=new Hull(pose,buf,light);h.at(0,0,0);
        pose.scale(.0625f,.0625f,.0625f);
        boolean running=m.live&&!m.paused;
        if(m.work>0&&near)pixel(h,3,2.05,16.05,10*f,.9,running?MINT:AMBER);
        if(mounted){
            // El plato y la boquilla forman parte del banco aun sin pedido.
            // Sólo la pieza de trabajo aparece cuando hay un lote reservado.
            h.at(8,0,-8);
            fixture(h,framed?m.recipe:null,angle,tick);
            double contact=surface(m.recipe,x),tip=24.1-(24.1-contact-.18)*drop;
            double shoulder=tip+1.4;
            h.box(x,(26+shoulder)/2,0,1.62,26-shoulder,1.62,STEEL);
            h.box(x,tip+1,0,2.34,.8,2.34,GRAPHITE);
            h.box(x,tip+.3,0,.96,.6,.96,0xd89d65);
            pixel(h,x-1.5,27.65,4.04,3,.7,!framed?MINT:running?ICE:AMBER);
            if(framed&&near&&running&&arc>=0&&arc<1.32)weld(h,m.recipe,x,contact,dir,reach,arc);
            h.back();
        }
        if(m.work>0&&near&&!needsFrame){
            // El banco básico sigue trabajando sin puente. El carro recorre la placa de montaje.
            double scan=Hull.ease(f*2)-Hull.ease((f-.5)*2);
            pixel(h,3.3+8.5*scan,4.6,16.08,.85,6.8,running?ICE:AMBER);
            if(m.getLevel().isEmptyBlock(m.getBlockPos().above())){
                double clamp=Hull.ease(f/.18)-Hull.ease((f-.84)/.16);
                h.box(8,16.61,8,9.4,1.18,9,STEEL);
                h.box(8,17.36,8,8.2,.38,7.9,0x235455);
                for(int i=0;i<3;i++)h.box(5.6+2.4*i,17.71,8,1.3,.44,4.9,GRAPHITE);
                for(int side=-1;side<=1;side+=2){
                    double left=8+side*(6.9-1.48*clamp);
                    h.box(left,17.05,8,1.44,2.1,10,GRAPHITE);
                    h.box(left,18.18,8,1.44,.24,7.6,Hull.SAFETY);
                }
                h.box(8,18.4,3.8+8.4*scan,11,.55,.65,running?MINT:AMBER);
            }
        }
        h.back();
    }
    private static void fixture(Hull h,String recipe,double angle,double tick){
        h.at(0,0,0);h.turn(angle);
        h.arc(17,1.18,8,10,GRAPHITE,0,Hull.TAU,false);
        h.tube(18.18,.46,10.12,10.12,STEEL);
        for(int i=0;i<4;i++){
            h.turn(90);
            h.box(9.57,18.96,0,1,.64,2.1,Hull.SAFETY);
            h.box(6.98,18.68,0,3.9,.08,.58,GRAPHITE);
        }
        if(recipe==null){h.back();return;}
        switch(recipe){
            case "mamparo"->{
                double gap=1.2*(1-Hull.ease(tick/14));
                for(int i=0;i<4;i++){
                    double a=i*PI/2;
                    h.at(gap*cos(a+PI/4),0,gap*sin(a+PI/4));
                    h.arc(18.64,.75,9,9,GRAPHITE,a,PI/2-.006,false);
                    h.arc(19.39,2.3,9,2,i%2==0?Hull.AL:0x9cabb8,a,PI/2-.006,false);
                    h.back();
                }
                h.tube(21.28,.42,2.06,2.06,0xdcb477);
            }
            case "motor"->{
                h.arc(18.64,2.86,7.6,3.45,GRAPHITE,0,Hull.TAU,false);
                h.tube(21.5,1,4.55,4.55,STEEL);
                for(int i=0;i<8;i++){
                    h.turn(45);
                    h.box(5.9,20.4,0,.74,3.6,.84,i%2==0?0xd89d65:Hull.AL);
                }
            }
            default->{
                h.box(0,19.8,0,16.6,2.3,10.8,GRAPHITE);
                h.box(0,21.25,0,16.6,.6,10.8,Hull.AL);
                for(int side=-1;side<=1;side+=2){
                    h.box(0,20.09,side*5.46,11.8,.94,.3,0x18545b);
                    h.box(0,20.09,side*5.62,5.6,.34,.12,MINT);
                }
            }
        }
        h.back();
    }
    private static double surface(String recipe,double x){
        return switch(recipe){
            case "mamparo"->21.7-2.3*Hull.clip((abs(x)-2)/7);
            case "motor"->22.5;
            default->21.55;
        };
    }
    private static void weld(Hull h,String recipe,double x,double y,int dir,double reach,double seconds){
        // Cordón que enfría detrás de la boquilla y chispas cortas en arco balístico local.
        for(int i=1;i<=6;i++){
            double previous=x-dir*i*.45;
            if(abs(previous)>reach)break;
            h.box(previous,surface(recipe,previous)+.09,0,.61,.26,.36,i<3?Hull.HOT:i<5?0xbf6441:0x77423a);
        }
        h.box(x,y+.22,0,.94,.55,.93,ICE);
        h.box(x,y+.37,.23,.54,.65,.62,0xfff9eb);
        for(int i=0;i<7;i++){
            double r=(seconds*3+i/7.)%1;
            if(r>seconds*3)continue;
            h.box(x+sin(5*i+1)*r*2.9,y+.36+6*r-7*r*r,cos(i*8)*r*3.4,
                .16,.34,.16,r<.36?0xfff9eb:r<.71?AMBER:Hull.HOT);
        }
    }

    static void render(Machine m,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        String kind=m.kind();
        if(m.getLevel()==null||m.work<=0&&m.info.isEmpty()&&!kind.equals("nucleo"))return;
        if(m.getBlockPos().distToCenterSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())>32*32)return;
        boolean desk=kind.equals("escritorio"),radio=kind.equals("puesto_radio");
        if(!desk&&!radio&&!kind.equals("nucleo")&&!kind.equals("compactador")&&!kind.equals("fundidor_hielo")
            &&!kind.equals("reciclador")&&!kind.equals("cultivos")&&!kind.equals("planta_lunar"))return;
        long now=m.getLevel().getGameTime();
        double tick=productiveTick(m,partial);
        double fraction=tick/max(1,m.work),clock=Math.floorMod(now,14400)+partial;
        Hull h=new Hull(pose,buffers,light);
        h.at(0,0,0);
        pose.scale(.0625f,.0625f,.0625f);
        // El puesto de radio tiene una única pantalla orientada al este en su modelo base.
        if(radio){pose.translate(8,0,8);h.turn(90);pose.translate(-8,0,-8);}
        for(int side=0;side<(desk||radio||kind.equals("nucleo")?1:2);side++){
            if(side==1){pose.translate(16,0,16);h.turn(180);}
            switch(kind){
                case "nucleo"->ReactorDisplay.render(h,m,tick);
                case "fundidor_hielo"->melt(h,tick,fraction);
                case "planta_lunar"->water(h,clock%20/20);
                case "compactador"->press(h,fraction);
                case "escritorio"->map(h,clock,m.info.equals(WorkshopEffects.LINK));
                case "puesto_radio"->spectrum(h,clock,m.info.equals(WorkshopEffects.LINK));
                case "reciclador"->fan(h,clock);
                case "cultivos"->irrigation(h,clock);
            }
        }
        h.back();
    }
    // Una sola cara por píxel luminoso, sin partículas que atraviesen las paredes.
    static void pixel(Hull h,double x,double y,double z,double w,double height,int color){
        if(w<=0||height<=0)return;
        h.dot(x,y,z,0,0,1,color);h.dot(x+w,y,z,0,0,1,color);
        h.dot(x+w,y+height,z,0,0,1,color);h.dot(x,y+height,z,0,0,1,color);
    }
    static void progress(Hull h,double fraction){
        pixel(h,4,2,16.05,5*fraction,1,MINT);
    }
    static void press(Hull h,double f){
        double close=Hull.ease((f-.14)/.46)-Hull.ease((f-.7)/.26);
        double y=11.45-3.62*close;
        h.box(8,(y+13)/2,16.12,1.43,13-y,.22,STEEL);
        h.box(8,y,16.22,4.1,1.24,.33,GRAPHITE);
        pixel(h,6.25,y+.02,16.41,3.5,.4,STEEL);
        pixel(h,6.25,y-.42,16.41,3.5,.24,close>.95?AMBER:MINT);
        progress(h,f);
    }
    static void melt(Hull h,double tick,double f){
        double melted=Hull.ease((f-.25)/.70);
        double ice=3.6*(1-melted);
        pixel(h,6.2,8.4,16.06,3.6,ice,0x4d96b8);
        pixel(h,6.2,8.4+ice*.8,16.10,3.6,ice*.2,ICE);
        pixel(h,6.2,4.4,16.10,3.6,1.5*melted,0x3983b0);
        if(f>=.25&&f<.95)for(int i=0;i<3;i++){
            double drop=(tick/18+i/3.0)%1;
            pixel(h,6.65+i*1.1,7.72-drop*drop*2.06,16.13,.45,.56,ICE);
        }
        pixel(h,6,8,16.15,4,.35,f>=.25?AMBER:MINT);
        progress(h,f);
    }
    static void water(Hull h,double f){
        for(int i=0;i<6;i++){
            double a=Hull.TAU*(i+f)/6;
            pixel(h,7.66+2.04*cos(a),7.66+2.04*sin(a),16.10,.68,.68,i==0?ICE:0x4493b2);
        }
        pixel(h,7.56,8.56-2*f*f,16.15,.88,1.08,ICE);
        progress(h,f);
    }
    static void fan(Hull h,double clock){
        h.at(8,8,16.12);
        h.pose.mulPose(Axis.ZP.rotationDegrees((float)(clock%40*9)));
        for(int i=0;i<4;i++){
            pixel(h,.22,.35,.04,.61,1.14,STEEL);
            h.pose.mulPose(Axis.ZP.rotationDegrees(90));
        }
        h.back();
        pixel(h,7.55,7.55,16.20,.9,.9,MINT);
    }
    static void irrigation(Hull h,double clock){
        for(int i=0;i<3;i++){
            double v=(clock/45+i/3.)%1;
            pixel(h,6.45+i*1.25,11.9-v*v*3.15,16.08,.52,.7,ICE);
        }
        pixel(h,6,8,16.08,4,.38,MINT);
    }
    static void spectrum(Hull h,double clock,boolean linked){
        // int_mapa_enlace, 32 × 24. La búsqueda barre las barras y se fija en el pico de señal.
        double dx=12.76/32,dy=6.94/24,z=16-5.18+.04;
        double bin=linked?18:1+29*(clock%80/80);
        double x=1.62+bin*dx;
        pixel(h,x,14.81-20*dy,z,dx,17*dy,linked?MINT:AMBER);
        pixel(h,x-dx,14.81-3*dy,z,3*dx,dy,linked?ICE:AMBER);
        if(linked)pixel(h,x,14.81-(4+14*(clock%32/32))*dy,z+.02,dx,dy,0xfff9eb);
    }
    static void map(Hull h,double clock,boolean linked){
        // El mapa está dibujado en una cuadrícula de 48 × 24. El cursor usa el mismo período que Worlds.coverage.
        double left=-1.4,top=25.45,z=6.66;
        double dx=18.8/48,dy=9.85/24;
        double scan=clock%48/48;
        pixel(h,left+(34+8*scan)*dx,top-13*dy,z,2*dx,dy,linked?MINT:AMBER);
        if(!linked)return;
        double angle=Hull.TAU*clock/14400;
        double a=sqrt(150)*cos(angle),b=sqrt(23)*sin(angle);
        double x=left+(17.5+(.9*a-.39*b)/.9621)*dx;
        double y=top-(11.5+(.39*a+.9*b)/.9621)*dy;
        double radius=.85+.24*cos(scan*Hull.TAU);
        pixel(h,x-radius*dx,y-radius*dy,z,2*radius*dx,2*radius*dy,MINT);
        pixel(h,x-.5*dx,y-.5*dy,z+.04,dx,dy,0xfff9eb);
    }
}
