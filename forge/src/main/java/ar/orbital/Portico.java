package ar.orbital;

import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;

import static ar.orbital.Hull.*;
import static java.lang.Math.*;

// Todo el movimiento se reconstruye desde el trabajo sincronizado. Un salto de cámara,
// pausa o recarga no deja cabos sueltos ni requiere guardar entidades auxiliares.
final class Portico {
    private static final int STEEL=0x657682, PAINT=0xd87b26, SIGNAL=0x73ffd2, SCAN=0x82faff;
    private static final double PARK=22.30, REST=49.6, PAD_B=16, PIN_B=CatchProfile.PIN;

    static boolean recovered(Machine m){
        return m.state.getBoolean("first")||m.state.getBoolean("pair")||
               m.state.getBoolean("soloA")||m.state.getBoolean("soloB")||BoosterRecovery.mk2(m);
    }

    static boolean falcon(Machine m){
        if(m.work>0)return Launch.light(m.recipe);
        if(!m.vehicle.isEmpty())return Launch.light(m.vehicle);
        return m.state.getBoolean("first")&&(Launch.light(m.recipe)||
               !(m.state.getBoolean("pair")||m.state.getBoolean("soloA")||m.state.getBoolean("soloB")));
    }

    private static double step(double time,double from,double to){return ease((time-from)/(to-from));}
    private static double mix(double a,double b,double u){return a+(b-a)*u;}

    // Perfil recto entre dos anclajes en coordenadas locales. También sirve para
    // los puntales del erector y los tirantes que cambian de longitud.
    private static void strut(Hull h,double x,double y,double z,double a,double b,double c,double w,int color){
        double dx=a-x,dy=b-y,dz=c-z,d=hypot(dx,dz),length=hypot(d,dy);
        if(length<.01)return;
        h.at((x+a)*.5,(y+b)*.5,(z+c)*.5);
        h.turn(toDegrees(atan2(dx,dz)));h.pitch(toDegrees(atan2(d,dy)));
        h.box(0,0,0,w,length,w,color);
        h.back();
    }

    static void draw(Hull h,MultiBufferSource buf,Machine m,boolean light,double tick,double flight,double rise,
                     boolean transferred,double age){
        boolean compact=m.state.getBoolean("compact"),idle=m.flight==0&&m.work<=0&&m.vehicle.isEmpty();
        boolean returning=m.flight>=1800&&!m.vehicle.equals("desechable")&&!m.mission.equals("tanque_aux");
        boolean dual=!compact&&BoosterRecovery.mk2(m);
        boolean mk2=!light&&dual;
        boolean pair=m.state.getBoolean("pair"),stored=mk2&&pair&&BoosterRecovery.caught(m);
        boolean restack=mk2&&m.work>0&&m.recipe.equals("reapilar")&&m.state.getInt("boosterJobTicks")>0;
        // La duración de la revisión es configurable. El puente conserva toda
        // la secuencia también en el reacondicionamiento de un propulsor usado.
        if(m.work>0&&m.recipe.equals("reapilar"))tick=4800*clip(tick/m.work);
        double a=mk2&&m.flight>=540?BoosterVisual.time(m,age):0;
        double dock=returning?flight:0;
        var tow=restack?BoosterVisual.assemble(tick/20):stored?BoosterVisual.STORED:
            a>0&&BoosterRecovery.caught(m)?BoosterVisual.park(dock):BoosterVisual.FREE;
        boolean launched=m.flight>0&&m.flight<540;
        double release=launched?1:m.countdown>0?step(600-m.countdown,300,540):0;
        if(m.flight>=540)release=1-step(flight,2320,2390);
        if(a>0&&BoosterRecovery.caught(m))release=clip(release-step(a,1840,1860)+step(dock,1870,1908));
        if(restack)release=step(tick/20,18,27)-step(tick/20,98,110);
        if(light&&(idle||m.flight>=540))release=1;
        double clear=0;
        if(dual&&light){
            clear=m.work>0?clip(tick/max(1,min(980,m.work-1200))):idle?0:clip((3000-flight)/620);
            // En una base compartida, los aros del Falcon no deben sustituir
            // a las zapatas de la etapa pesada que se está izando.
            if(m.state.getBoolean("soloA")||m.state.getBoolean("soloB")||pair)
                stand(h,false,false,step(clear,.19,.25));
            sharedPad(h,m,clear);
        }else if(mk2&&m.state.getBoolean("first"))Falcon.recover(h,3000,false,true);
        stand(h,light,compact,release);
        if(mk2)BoosterVisual.rails(h,tow);
        boolean replaceA=m.work>0&&m.recipe.equals("reposicion_a");
        double t=m.work==0?1800:tick/20+switch(m.recipe){
            case "reapilar" -> 1560;
            case "reposicion_b","reposicion_a" -> 780;
            default -> 0;
        };
        double stageA=replaceA?tick/20:t,stageB=replaceA?1800:t;
        double transfer=stageA;
        if(replaceA&&!compact&&stageA<120)stageA=(stageA-24)*1.25;
        // El equipo de captura pertenece a la plataforma, no a la nave.
        // Sigue en los rieles aun con la nave en la Luna, en revisión o en el taller.
        if(!light){
            double inspectLift=!compact&&m.work>0?30*(step(t,1670,1700)-step(t,1760,1790)):0;
            // Un único par de brazos. El recorrido del carro para B comienza
            // cuando la horquilla de A ya volvió a estar en reposo.
            boolean catchA=a>=1140&&a<2000;
            boolean lost=mk2&&BoosterRecovery.phase(m)==BoosterRecovery.Phase.LOST;
            double f=catchA?a+480:BoosterVisual.approachB(dock,a,m.state.getBoolean("away"));
            var rig=catchA?BoosterVisual.rig(a,lost):CatchProfile.rig(f,compact);
            recoveryRig(h,f,compact,inspectLift,rig);
        }
        if(!compact&&!light){
            cradle(h);
            // Ambos carros quedan anclados al taller aunque el puente se lleve B.
            // Durante una reposición se carga únicamente el juego de la etapa nueva.
            new StarshipAssembly(h,false,stageA).feed();
            h.at(PAD_B,0,0);
            new StarshipAssembly(h,true,stageB).feed();
            h.back();
        }
        if(m.flight>=540||idle){
            if(light){
                if(!compact&&Launch.dragon(idle?m.recipe:m.vehicle))Falcon.tower(h,3000,dual,clear);
                Falcon.recover(h,idle?3000:flight,compact,dual);
            }
            else if(idle){
                // Compatibilidad con partidas que ya habían guardado el propulsor.
                if(pair||m.state.getBoolean("soloA"))BoosterVisual.stage(h,m,tow,1800,false);
                if((pair||m.state.getBoolean("soloB"))&&!Client.insideStarship(m)){
                    h.at(pair&&!stored?PAD_B:0,0,0);h.heavy(true,1800,false);h.back();
                }
                if(!compact)bridge(h,pair&&!stored?PAD_B:PARK,pair&&!stored?PIN_B:REST,pair&&!stored?1:0);
            }else{
                if(!compact)bridge(h,PARK,REST,0);
                // En la Luna el servidor deja el reloj en 1799. La interpolación
                // del cliente no debe traer la nave hasta que empiece el regreso.
                if(returning&&!Client.insideStarship(m)){
                    double altitude=CatchProfile.height(flight);
                    h.at(0,altitude,0);h.heavy(true,1800,flight<2200);
                    StarshipPlasma.brake(h,buf,flight,altitude);
                    h.back();
                }
                if(a>=1140)BoosterVisual.recover(h,buf,m,tow,a);
            }
            return;
        }
        if(light){
            Falcon.line(h,m,tick,flight,rise,compact,dual,clear);
            return;
        }
        double travel=step(t,1600,1645);
        double x=PAD_B*(1-travel),y=29*step(t,1560,1600)-3*step(t,1645,1680);
        // La nariz y el aparejo pasan por debajo del puente. La etapa solo
        // se desplaza lateralmente con las campanas por encima del adaptador.
        double carriage=mix(mix(PARK,x,step(t,1520,1538)),PARK,step(t,1696,1715));
        double grip=step(t,1555,1560)-step(t,1680,1686);
        double hook=mix(REST,y+PIN_B,step(t,1538,1555)-step(t,1686,1696));
        if(restack){
            // B se eleva sobre su eje. Los dos carros deslizan A por debajo,
            // con las campanas de B por encima del adaptador en todo momento.
            x=0;
            y=31.5*step(t,1588,1622)-5.5*step(t,1660,1680);
            carriage=PARK*(1-step(t,1560,1570)+step(t,1696,1715));
            grip=step(t,1582,1588)-step(t,1680,1686);
            hook=mix(REST,y+PIN_B,step(t,1570,1582)-step(t,1686,1696));
        }
        if(replaceA&&!compact&&transfer<54){
            // La reposición comienza en el mismo punto de apoyo en que terminó
            // el vuelo. El puente despeja la base antes de fabricar el propulsor.
            x=PAD_B*step(transfer,20,32);
            y=4.5*(step(transfer,16,20)-step(transfer,32,36));
            carriage=mix(mix(PARK,x,step(transfer,0,6)),PARK,step(transfer,47,54));
            grip=step(transfer,14,16)-step(transfer,36,38);
            hook=mix(REST,y+PIN_B,step(transfer,6,14)-step(transfer,38,47));
        }
        if(!compact){
            bridge(h,carriage,hook,grip);
            if(t>1700&&t<1800)inspect(h,t);
        }
        // El puente y los carros siguen en tierra. El cliente de cada jugador
        // transfiere ambas etapas juntas a Craft antes de perder de vista la torre.
        if(transferred)return;
        h.at(0,0,0);Client.stagePose(h.pose,m,flight,rise);
        BoosterVisual.stage(h,m,tow,stageA,flight>0);
        if(t>=780&&!Client.insideStarship(m)){
            h.at(x,y,0);h.heavy(true,stageB,false);h.back();
        }
        h.back();
    }

    // El Falcon también puede salir del mismo controlador sin borrar una
    // etapa lunar en espera. Se aparta la etapa que ocupa el eje de lanzamiento.
    private static void sharedPad(Hull h,Machine m,double u){
        BoosterVisual.rails(h,BoosterVisual.FREE);
        cradle(h);
        recoveryRig(h,0,false,0,CatchProfile.rig(0,false));
        boolean pair=m.state.getBoolean("pair");
        boolean liftShip=m.state.getBoolean("soloB")||pair&&BoosterRecovery.caught(m);
        if(!liftShip&&!m.state.getBoolean("soloA")&&!pair){
            bridge(h,PARK,REST,0);
            return;
        }
        if(pair){
            if(liftShip)BoosterVisual.stage(h,m,BoosterVisual.STORED,1800,false);
            else{h.at(PAD_B,0,0);h.heavy(true,1800,false);h.back();}
        }
        double y=(liftShip?31.5:25.5)*step(u,.25,.56);
        double x=PAD_B*step(u,.56,1);
        double hook=mix(REST,y+(liftShip?PIN_B:22.1),step(u,.09,.21));
        bridge(h,x+PARK*(1-step(u,0,.09)),hook,step(u,.21,.25));
        h.at(x,y,0);
        if(liftShip)h.heavy(true,1800,false);
        else BoosterVisual.stage(h,m,BoosterVisual.FREE,1800,false);
        h.back();
    }

    // La chapa superior del asiento queda exactamente a Y=0. En la base
    // de 15 × 15 los pies del Falcon llegan al refractario de la fosa.
    private static void stand(Hull h,boolean light,boolean compact,double release){
        for(int i=0;i<4;i++){
            h.at(0,0,0);h.turn(i*90);
            if(light&&!compact){
                h.box(2,-1.01,0,.72,1.98,.97,STEEL);
                h.box(2,-1.86,0,1.05,.28,1.18,DARK);
                h.box(2.89,-.39,0,1.62,.47,.72,STEEL);
                strut(h,2,-1.6,0,3.5,-.44,0,.29,DARK);
                h.box(2,-.65,0,.78,.19,1,SAFETY);
            }else if(compact){
                // El hormigón de la base mínima queda un bloque por debajo
                // del apoyo. La zapata exterior también recibe las patas.
                double x=light?2.96:4.89;
                h.box(x,-.56,0,.76,.88,.78,STEEL);
                h.box(x,-.83,0,.88,.14,.88,PAINT);
                h.box(x-.23,-.1,0,1.42,.2,.93,DARK);
            }
            if(light)h.box(1.44,-.145,0,.78,.29,1.15,DARK);
            double edge=light?1.38:4.49;
            for(int s=-1;s<=1;s+=2){
                double z=s*(light?.55:.42);
                h.box(edge+.32,.13,z,.66,.26,.28,STEEL);
                h.box(edge+.55,.29,z,.22,.19,.33,DARK);
                h.box(edge+.17+.29*release,.36,z,.36,.28,.28,SAFETY);
                h.box(edge+.37+.29*release,.39,z,.055,.14,.23,release>.99?SIGNAL:0xffd377);
            }
            h.back();
        }
    }

    private static void cradle(Hull h){
        h.at(PAD_B,0,0);
        h.arc(-.73,.52,4.05,4.25,STEEL,0,TAU,false);
        h.arc(-.21,.18,4.25,4.25,DARK,0,TAU,false);
        for(int i=0;i<8;i++){
            h.turn(45);
            h.box(4.15,-.14,0,.81,.28,1.22,SAFETY);
            h.box(4.15,-.64,0,.64,.72,.89,DARK);
            h.box(2.2,-.86,0,4.29,.23,.46,STEEL);
        }
        h.back();
    }

    // Cabezal del puente en los rieles de Z ±8. Dos tambores y cuatro ramales
    // toman una viga por encima de la nariz. Los ganchos llegan desde afuera.
    private static void bridge(Hull h,double x,double hook,double grip){
        double top=hook+6.3;
        int lamp=grip>=.999?SIGNAL:0xffd377;
        h.at(x,0,0);
        h.box(0,60.62,0,1.22,.33,15.64,DARK);
        h.box(0,59.36,0,1.16,.32,15.55,PAINT);
        for(int i=0;i<8;i++){
            double z=-7.52+1.88*i;
            strut(h,0,i%2==0?59.45:60.51,z,0,i%2==0?60.51:59.45,z+1.88,.29,SAFETY);
        }
        h.box(0,60.01,0,1.4,1.18,2.52,SAFETY);
        h.box(0,59.95,0,1.44,.62,2.14,DARK);
        h.box(0,60.0,0,1.47,.1,1.54,lamp);
        h.box(0,top,0,.76,.52,11.88,SAFETY);
        h.box(0,top+.32,0,.86,.13,12.18,DARK);
        h.box(0,top-.32,0,.82,.13,12.18,PAINT);
        for(int s=-1;s<=1;s+=2){
            double z=s*5.65;
            h.box(0,60.02,s*7.57,2.44,1.01,.78,STEEL);
            h.box(0,59.55,s*7.96,2.46,.48,1.16,DARK);
            h.box(0,59.54,s*8.55,1.51,.18,.08,SAFETY);
            for(int k=-1;k<=1;k+=2){
                h.box(k*1.04,60.03,s*7.54,.43,.95,.91,SAFETY);
                h.box(k*1.04,59.74,s*8.56,.23,.17,.09,lamp);
                h.box(k*.56,(59+top)/2,z,.095,59-top,.095,DARK);
            }
            h.at(0,59.04,z);
            h.pose.mulPose(Axis.ZP.rotationDegrees(-90));
            h.turn(toDegrees((REST-hook)/.49));
            h.tube(-.72,1.44,.49,.49,STEEL);
            h.box(.47,0,0,.09,1.36,.12,WHITE);
            for(int k=-1;k<=1;k+=2){
                h.tube(.76*k-.075,.15,.61,.61,DARK);
                h.tube(.87*k-.045,.09,.32,.32,SAFETY);
            }
            h.back();
            h.box(0,top,z,1.44,.96,1.01,DARK);
            h.box(0,top+.05,z,1.47,.32,1.05,PAINT);
            h.box(0,top-.48,z,.79,.25,.88,STEEL);
            h.box(0,hook+3.03,z,.4,6.26,.43,STEEL);
            strut(h,0,top-.35,s*3.9,0,top-2.17,z,.22,DARK);
            for(int k=-1;k<=1;k+=2){
                strut(h,k*.52,top-.25,z,k*.1,hook+.44,z,.1,AL);
                h.box(0,top-.02,s*(3.25+k*.36),.8,.55,.23,DARK);
            }
            h.box(0,hook+.13,z,.97,1.34,.67,SAFETY);
            h.box(0,hook+.26,s*6.01,.72,.53,.12,DARK);
            h.box(0,hook+.26,s*6.09,.42,.15,.06,lamp);
            double bite=.22+.77*grip;
            h.box(0,hook-.34,s*(5.77-bite*.5),.96,.28,bite,DARK);
            h.box(0,hook-.32,s*(5.84-bite),.82,.23,.19,AL);
        }
        h.back();
    }

    // La pasada de inspección sigue la guía vertical del lado oeste. Las
    // dos medias coronas se cierran antes del barrido y se recogen al final.
    private static void inspect(Hull h,double t){
        double close=step(t,1700,1714)-step(t,1786,1800);
        if(close<.001)return;
        double y=49.8-49.1*step(t,1714,1786);
        h.at(0,y,0);
        h.box(-7.88,0,0,.87,1.42,3.12,STEEL);
        h.box(-7.41,0,0,.75,.61,1.34,SAFETY);
        double a=close*PI;
        for(int s=-1;s<=1;s+=2){
            double start=s<0?PI:PI-a;
            h.arc(-.21,.42,7.12,7.12,DARK,start,a,false);
            h.arc(-.057,.114,7.15,7.15,SCAN,start,a,false);
            for(int k=1;k<=9;k++){
                if(k>9*close)break;
                h.at(0,0,0);h.turn(s*k*20);
                h.box(-7.12,0,0,.49,.62,.46,STEEL);
                h.box(-6.85,0,0,.14,.25,.31,SIGNAL);
                h.back();
            }
        }
        h.back();
    }

    // El perno de B tiene su centro a Y=19 y su cara inferior a Y=18,79.
    // La altura del patín y la del carro se separan durante la amortiguación.
    private static void recoveryRig(Hull h,double f,boolean compact,double inspectLift,CatchProfile.Rig c){
        double y=c.rail()+inspectLift;
        double x=compact?-5:-6.96;
        boolean parked=f<(compact?1820:1900)||f>=(compact?2520:2480);
        int lamp=parked||c.latch()>.999?SIGNAL:f>=2200&&f<2352?SCAN:((int)(f/8)%2==0?0xffd377:EMISSIVE|0xe57518);
        for(int side=-1;side<=1;side+=2){
            if(compact)jack(h,side,y-1.84,lamp);
            h.at(0,y,0);
            if(!compact)carriage(h,x,side,lamp);
            arm(h,x,side,c,compact,lamp);
            h.back();
        }
    }

    // Cada columna emerge de su propia zapata de hormigón en X=-5, Z=±2.
    // Siete camisas encastradas, con los cuellos y sellos a la vista al extenderse.
    private static void jack(Hull h,int side,double top,int lamp){
        if(top<=-1)return;
        h.at(-5,-1,side*2);
        double height=top+1,foot=min(.44,height);
        h.box(0,foot*.5,0,.98,foot,.98,DARK);
        if(height>.32)h.box(0,.28,0,.99,.08,.99,SAFETY);
        for(int i=0;i<7;i++){
            double a=height*i/7,b=height*(i+1)/7,w=.89-.064*i;
            h.box(0,(a+b)/2,0,w,b-a,w,i%2==0?STEEL:AL);
            if(b-a<.31)continue;
            h.box(0,b-.13,0,w+.09,.26,w+.09,DARK);
            h.box(0,b-.14,0,w+.105,.065,w+.105,SAFETY);
            h.box(w*.5+.052,b-.13,0,.026,.1,w*.37,lamp);
            for(int k=-1;k<=1;k+=2){
                h.box(k*.31*w,(a+b)/2,w*.5*side,.071,b-a,.078,DARK);
                h.box(-w*.5,(a+b)/2,k*.32*w,.08,b-a,.07,AL);
            }
        }
        h.back();
    }

    // Guía del ascensor sobre los rieles físicos de la torre. No cambia el
    // volumen de bloques ni desplaza la estructura rígida durante el descenso.
    private static void carriage(Hull h,double x,int side,int lamp){
        h.at(x,-1.25,side*2);
        double z=-.94*side;
        h.box(-.34,0,z,.57,2.30,.89,DARK);
        h.box(-.04,0,z,.14,2.24,.64,PAINT);
        h.box(.05,0,z,.06,.82,.14,lamp);
        for(int k=-1;k<=1;k+=2){
            // Desde la cara de rodadura X=-8,125 hasta el costado del carro X=-7,585.
            h.box(-.895,.65*k,-side,.54,.36,.42,STEEL);
            h.box(-1.115,.65*k,-side,.10,.42,.50,DARK);
            h.box(-.24,.65*k,z,.59,.26,1.04,STEEL);
            strut(h,-.24,.84*k,z,-.03,.29*k,0,.28,AL);
            h.box(-.21,.3*k,z*.5,.48,.24,1.25,DARK);
        }
        h.back();
    }

    private static void arm(Hull h,double root,int side,CatchProfile.Rig c,boolean compact,int lamp){
        double ex=root-(compact?1.13:.42)*c.elbow()+1.08*c.close();
        double ez=side*(3.22+3.26*c.elbow()-.56*c.close());
        double wx=mix(ex-.34,0,c.reach());
        double wz=mix(ez+side*1.60,side*(8.70-2.84*c.close()),c.reach());
        // Dos articulaciones en planta. Se abre primero el codo y recién
        // después avanza la horquilla, de modo que nunca atraviesa una aleta.
        boom(h,root,side*2,ex,ez,true,lamp);
        boom(h,ex,ez,wx,wz,false,lamp);
        pivot(h,root,side*2,.49,lamp);
        pivot(h,ex,ez,.44,lamp);
        h.at(wx,0,wz);
        fork(h,side,c.offset(),c.latch(),lamp);
        h.back();
    }

    private static void pivot(Hull h,double x,double z,double r,int lamp){
        h.at(x,0,z);
        h.tube(-1.91,1.17,r,r,DARK);
        h.tube(-1.67,.57,r+.026,r+.026,PAINT);
        h.tube(-.76,.12,r+.06,r+.06,STEEL);
        h.tube(-.64,.10,r*.55,r*.55,SAFETY);
        h.box(0,-.527,0,r*.7,.031,.1,lamp);
        for(int i=0;i<4;i++){
            h.turn(90);h.box(.83*r,-.604,0,.1,.086,.1,AL);
        }
        h.back();
    }

    // Viga de alma abierta, manga exterior y pistón inferior. La cremallera
    // se extiende entre ejes exactos incluso al interpolar fotogramas.
    private static void boom(Hull h,double x,double z,double a,double b,boolean inner,int lamp){
        double len=hypot(a-x,b-z);
        if(len<.35)return;
        h.at(x,-1.29,z);h.turn(-toDegrees(atan2(b-z,a-x)));
        double sleeve=min(len,inner?1.19:1.58),depth=inner?.66:.56;
        h.box(len*.5,.37,0,len,.22,depth,SAFETY);
        h.box(len*.5,-.28,0,len,.18,depth,DARK);
        int n=max(1,(int)round(len/.91));
        for(int i=0;i<n;i++){
            double y=i%2==0?.28:-.23;
            strut(h,i*len/n,y,0,(i+1)*len/n,-y,0,.22,PAINT);
        }
        h.box(sleeve*.5,.04,0,sleeve,.87,depth+.1,STEEL);
        h.box(sleeve-.11,.04,0,.21,.96,depth+.18,DARK);
        h.box(sleeve-.23,.04,0,.072,.9,depth+.12,SAFETY);
        for(int k=-1;k<=1;k+=2){
            h.box(sleeve*.47,.10,k*(depth+.115)*.5,sleeve*.46,.12,.045,lamp);
            h.box(len*.5,-.49,k*.15,len,.13,.13,AL);
            h.box(len*.28,-.49,k*.15,len*.56,.22,.22,DARK);
            h.box(len*.55,-.49,k*.15,.11,.25,.25,SAFETY);
        }
        h.back();
    }

    // Mordaza orientada al eje de la nave. Los patines reciben el perno desde
    // abajo y los seguros superiores giran solo después de tomar el peso.
    private static void fork(Hull h,int side,double offset,double latch,int lamp){
        h.box(0,-1.36,0,1.37,1.06,.72,DARK);
        h.box(0,-1.28,side*.37,1.23,.53,.09,PAINT);
        h.box(0,-1.25,side*.427,.81,.15,.04,lamp);
        for(int s=-1;s<=1;s+=2){
            h.box(s*.47,-1.92,0,.47,.45,.68,STEEL);
            h.at(s*.47,0,side*.31);
            h.tube(-1.99,.74,.19,.19,DARK);
            h.tube(-1.46,.16,.215,.215,SAFETY);
            h.tube(-1.37,.93+offset,.125,.125,AL);
            h.back();
        }
        h.at(0,offset,0);
        h.box(0,-.49,-side*.27,1.46,.28,1.40,STEEL);
        h.box(0,-.28,-side*.65,1.12,.14,.84,DARK);
        h.box(0,-.33,-side*.99,1.19,.13,.16,SAFETY);
        h.box(0,-.055,0,1.32,.63,.56,DARK);
        h.box(0,.02,side*.29,.88,.14,.05,lamp);
        for(int k=-1;k<=1;k+=2){
            // Guías de entrada abocinadas y bisagras de los dos seguros.
            strut(h,k*.63,-.35,-side*.68,k*.83,.37,-side*.68,.16,PAINT);
            h.box(k*.70,-.24,-side*.11,.13,.16,.57,lamp);
            h.at(k*.35,.31,-side*.34);
            h.pitch(side*92*(1-latch));
            h.box(0,0,-side*.30,.29,.20,.72,SAFETY);
            h.box(0,.11,-side*.47,.30,.07,.21,DARK);
            h.back();
            h.box(k*.35,.18,-side*.16,.35,.44,.46,STEEL);
        }
        h.back();
    }

    static void falconBooster(Hull h){Falcon.booster(h,1,0,0,false,false);}

    private static final class Falcon {
        private static final double FOOT=.76;
        // La torre de acceso se separa del eje para dar paso a las aletas de
        // Starship; solo se acerca al concluir el traslado de la nave lunar.
        static void tower(Hull h,double time,boolean dual,double clear){
            h.at(dual?3.2*(1-step(clear,.59,.96)):0,0,0);
            DragonTower.draw(h,time);
            h.back();
        }
        // En un revuelo, la primera etapa sale de su posición de aterrizaje
        // y se inclina en la misma cuna. Solo viajan la segunda y la carga.
        static void line(Hull h,Machine m,double tick,double f,double rise,boolean compact,boolean dual,double clear){
            String key=m.work>0?m.recipe:m.vehicle;
            boolean reuse=key.startsWith("revuelo")||key.equals("estreno_dragon");
            boolean dragon=Launch.dragon(key);
            double lead=reuse?1200:0;
            double p=m.work>0?clip((tick-lead)/max(1,m.work-lead-1200)):1;
            double open=!dual&&reuse&&m.work>0?1-step(tick,0,260):0;
            double lift=m.work>0?clip((tick-m.work+1200)/1200):1;
            if(reuse&&tick<lead&&m.work>0)lift=dual?0:1-step(tick,240,lead);
            double retract=f>0?1:m.countdown>0?step(600-m.countdown,0,400):0;
            double fold=step(f,164,276);
            double drive=1-step(lift,.0,.32);
            double tilt=1-step(lift,.32,.9);
            double y=3.55*tilt+FOOT*(1-step(lift,.87,1))*(1-tilt)+FOOT*open;
            double z=11.5*drive;
            boolean delivery=reuse&&m.work>0&&tick<lead;
            double supply=delivery?8*(1-step(tick,820,lead)):0;
            double hatch=-1;
            if(!compact){
                mast(h,mix(y,3.55,step(f,164,212)),mix(z,11.5,fold),mix(tilt,1,fold),retract*(1-fold));
                trolleys(h,11.5+supply,p,dragon,delivery?0:step(lift,0,.32));
                if(dragon){
                    // Una vez vertical, reproducir en orden inverso giro, extensión y apertura.
                    double access=m.work>0?-120-160*clip((tick-m.work+100)/100):DragonTower.clock(m,f);
                    tower(h,access,dual,clear);
                    if(lift>=.90&&!delivery)hatch=DragonTower.door(access);
                }
            }
            h.at(0,y,z);Client.stagePose(h.pose,m,f,rise);h.pitch(90*tilt);
            booster(h,reuse?1:p,open,0,f>0,compact);
            if(!delivery)upper(h,m,p,dragon,f,dragon&&(f>0&&Client.detached(f)||Client.insideDragon(m)),hatch);
            h.back();
            if(delivery){
                h.at(0,3.55,11.5+supply);h.pitch(90);
                upper(h,m,0,dragon,0,false,-1);
                h.back();
            }
        }

        private static double gap(double p){return 3.4*(1-step(p,.48,.68));}
        private static double payloadGap(double p){return 1.15*(1-step(p,.7,.86));}
        private static double split(double p){return 2.35*(1-step(p,.86,1));}

        // Los carros corren por los rieles X ±2. Al cerrar cada tramo, bajan
        // los patines y el peso se transfiere a la cuna del erector.
        private static void trolleys(Hull h,double base,double p,boolean dragon,double away){
            double z=base+11+gap(p);
            double freight=mix(z+4.29+payloadGap(p),40,away);
            trolley(h,mix(z+1.42,34,away),.63,2.17,step(p,.69,.8));
            trolley(h,freight,
                    .57+(dragon?0:split(p)),dragon?2.11:1.915,step(p,.965,.98));
            if(!dragon&&p<.86){
                double ram=2.18*(1-step(p,.82,.86));
                h.box(0,.625+ram*.5,freight,.54,ram,.43,STEEL);
            }
        }

        private static void trolley(Hull h,double z,double span,double height,double folded){
            h.at(0,0,z);
            h.box(0,.49,0,5.17,.28,.74,STEEL);
            double y=mix(height,.94,folded);
            for(int s=-1;s<=1;s+=2){
                // El origen del renderer está en la tapa de la celda. La cabeza
                // del carril está a 6/16 del suelo, o sea a -0,625 del origen.
                double radius=.26,axle=6.0/16-1+radius;
                for(int i=-1;i<=1;i+=2){
                    h.box(s*2,(axle+.015)/2,.41*i,.25,.015-axle,.22,DARK);
                    h.at(s*2,axle,.41*i);
                    h.pose.mulPose(Axis.ZP.rotationDegrees((float)(-90*s)));
                    h.turn(toDegrees(z*s/radius));
                    h.tube(-.19,.38,radius,radius,STEEL);
                    h.tube(.19,.05,.20,.20,DARK);
                    h.tube(.24,.04,.104,.104,AL);
                    h.box(.142,.247,0,.07,.018,.049,SAFETY);
                    h.back();
                }
                h.box(s*2,.24,0,.59,.48,1.44,DARK);
                h.box(s*2,.41,0,.62,.17,1.34,SAFETY);
                h.box(s*2.46,(y+.12)/2,0,.27,y-.7,.42,STEEL);
                h.box(s*(span+2.46)/2,y-.32,0,.3+abs(span-2.46),.19,.55,SAFETY);
                h.box(s*span,y-.145,0,.32,.29,.66,DARK);
            }
            h.back();
        }

        private static void mast(Hull h,double y,double z,double tilt,double release){
            double a=PI*.5*tilt,d=2.17+1.5*release;
            for(int s=-1;s<=1;s+=2){
                double x=s*2.04;
                // El origen de este render está un bloque por encima de la vía.
                // El patín apoya a 6/16 y el árbol se alinea con el cojinete a 10/16.
                double rail=6.0/16-1,shaft=10.0/16-1;
                h.box(x,rail+.25,11.18,.62,.50,3.10,DARK);
                h.box(x,.22,11.35,.56,.69,2.74,STEEL);
                h.box(x,.6225,11.38,.46,.115,2.15,SAFETY);
                h.at(0,shaft,10);
                h.pose.mulPose(Axis.ZP.rotationDegrees(-90*s));
                h.tube(.50,.18,.185,.185,DARK);
                h.tube(.68,.08,.17,.17,SAFETY);
                h.tube(.76,.79,.105,.105,AL);
                h.tube(1.55,.18,.185,.185,STEEL);
                h.back();
                strut(h,x,.67,11.55,x,y+4.65*cos(a)-d*sin(a),z+4.65*sin(a)+d*cos(a),.31,STEEL);
                h.at(0,y,z);h.pitch(90*tilt);
                h.box(x,7.72,d,.29,15.74,.43,DARK);
                for(int i=0;i<5;i++){
                    double u=1.21+i*3.32;
                    h.box(x,u,d,.43,.52,.66,SAFETY);
                    h.box(x*.5,u,d,2.04,.21,.28,STEEL);
                    h.box(x*.30,u,d-.49,.32,.46,.69,DARK);
                    h.box(x,u,d-.79,.21,.29,1.33,STEEL);
                    h.box(x*.907,u,d-1.43,.37,.44,.23,PAINT);
                }
                h.back();
            }
        }

        private static void booster(Hull h,double p,double legs,double fins,boolean fire,boolean compact){
            if(p<.28){
                for(int i=0;i<4;i++){
                    double off=.67*i*(1-step(p,.04,.28));
                    h.at(0,2.5*i+off,0);FalconHull.barrel(h,i);h.back();
                }
                return;
            }
            h.light(1,false,fire,true);
            if(p<.58){
                double weld=clip((p-.28)/.3)*3;
                h.at(0,2.5*(1+floor(weld)),0);h.turn(360*weld);
                h.arc(-.03,.06,1.55,1.55,HOT,0,.55,false);
                // La punta avanza sobre el borde del tramo y los dos rodillos
                // apoyan en las chapas a ambos lados de la junta.
                h.box(1.84,0,0,.23,.30,.36,0x2b343e);
                h.box(1.97,0,0,.032,.18,.24,STEEL);
                h.box(1.99,0,0,.012,.05,.16,EMISSIVE|SIGNAL);
                for(int side=-1;side<=1;side+=2){
                    h.box(1.738,side*.167,0,.23,.076,.13,STEEL);
                    h.box(1.612,side*.167,0,.117,.118,.15,DARK);
                }
                h.at(1.55,0,0);
                h.pose.mulPose(Axis.ZP.rotationDegrees(-90));
                h.tube(.025,.048,.031,.054,0xc68150);
                h.tube(.073,.036,.07,.07,0xf0a266);
                h.tube(.109,.086,.074,.09,DARK);
                h.back();
                h.box(1.56,0,0,.047,.104,.088,EMISSIVE|SCAN);h.back();
            }
            for(int i=0;i<4;i++){
                h.at(0,0,0);h.turn(i*90);
                if(p>.56){
                    double install=step(p,.56,.71);
                    h.at((1-install)*1.4,0,0);
                    double length=compact?mix(2.88,1.79,legs):2.88;
                    double a=mix(toRadians(2),acos((.135-FOOT-.55)/length),legs);
                    double x=1.65+length*sin(a),y=.55+length*cos(a);
                    h.box(1.62,.55,0,.3,.32,.56,DARK);
                    for(int k=-1;k<=1;k+=2)
                        strut(h,1.65,.55,k*.22,x,y,k*.11,.14,DARK);
                    strut(h,1.61,3.86,0,x,y,0,.13,STEEL);
                    h.box(x,y,0,.53,.27,.71,DARK);
                    h.box(x+.27,y,0,.045,.095,.58,AL);
                    h.back();
                    h.turn(45);h.at(1.53+1.18*(1-install),9.83,0);
                    h.pose.mulPose(Axis.ZP.rotationDegrees((float)(90*fins)));
                    for(int k=0;k<5;k++){
                        h.box(.08,-.25*k,0,.18,.065,.83,DARK);
                        h.box(.08,-.5,.19*k-.38,.17,1,.06,STEEL);
                    }
                    h.back();
                }
                h.back();
            }
        }

        private static void upper(Hull h,Machine m,double p,boolean dragon,double f,boolean hideCapsule,double hatch){
            double separation=gap(p);
            h.at(0,11+separation,0);
            FalconHull.upper(h,separation>.01);
            h.at(0,3+payloadGap(p),0);
            if(dragon){
                if(!hideCapsule){
                    if(hatch>=0)DragonDisplay.hatch(h,hatch);
                    else FalconHull.dragon(h);
                }
            }else{
                YardVisual.fairing(h,m);
                double apart=step(f,242,331);
                if(apart<1)for(int s=-1;s<=1;s+=2){
                    double spread=split(p)+24*apart;
                    h.at(s*spread,-34*apart*apart,0);
                    h.pose.mulPose(Axis.ZP.rotationDegrees((float)(-s*apart*96)));
                    FalconHull.fairing(h,s);
                    h.back();
                }
            }
            h.back();h.back();
        }

        static void recover(Hull h,double f,boolean compact,boolean dual){
            // En Mk2 la línea vuelve a guardar el Falcon horizontal antes
            // de liberar el eje central para el descenso del puente.
            double tilt=dual?step(f,2470,2560):0;
            double z=dual?11.5*step(f,2560,2640):0;
            double y=mix(180,FOOT,step(f,1800,2320))+(3.55-FOOT)*tilt;
            if(!compact){
                double take=dual?step(f,2320,2420):0;
                mast(h,mix(3.55,y,take),mix(11.5,z,take),mix(1,tilt,take),0);
                trolleys(h,11.5,1,false,1);
            }
            if(f<1800)return;
            h.at(0,y,z);h.pitch(90*tilt);
            double legs=step(f,2150,2300)-(dual?step(f,2420,2468):0);
            booster(h,1,legs,1-step(f,2320,2390),f<2320,compact);
            h.back();
        }
    }
}
