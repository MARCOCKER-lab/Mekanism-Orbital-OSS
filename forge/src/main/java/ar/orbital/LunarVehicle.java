package ar.orbital;

import net.minecraft.client.renderer.MultiBufferSource;

import static ar.orbital.Hull.*;
import static java.lang.Math.*;

/** Exterior de la nave tripulada. El origen de la entidad es el plano de las zapatas. */
final class LunarVehicle {
    private LunarVehicle(){}
    private static final int STEEL=0x6d7e8a, RIM=0x42505b, CARBON=0x1e282e, GOLD=0xbb813c,
        READY=0x73ffd2, AMBER=0xffd377;
    private static final double CLEARANCE=3.60, PIVOT=4.82, FOOT=6.26;
    private static final double CAPSULE_RADIUS=.48;

    private static double step(double t,double start,double end){return ease((t-start)/(end-start));}
    private record Flight(double time,double gear,double extension,double lift,double power,double pitch,
                          double main,double hatch){
        Flight(double time,double gear,double extension,double lift,double power,double pitch){
            this(time,gear,extension,lift,power,pitch,0,0);
        }
    }

    // Compartir el reloj interpolado de las cabinas. Cambiar de cámara, cargar un
    // chunk o reconectar en pleno descenso reconstruye la pose del servidor.
    private static Flight flight(Craft c,float partial){
        double t=DragonDisplay.clock(c,partial);
        boolean down=c.type().endsWith("_down");
        if(c.level().dimension()!=Orbital.MOON)return new Flight(t,0,0,0,0,0);
        if(c.type().equals("luna_up")){
            // El pasajero y el cabrestante usan el mismo perfil de altura. La
            // compuerta se abre al aproximarse la plataforma y cierra antes del encendido.
            double hatch=step(t,78,92)-step(t,121,131);
            return new Flight(t,1-step(t,245,520),step(t,LunarAscent.LIFTOFF-12,LunarAscent.LIFTOFF),LunarAscent.lift(t),
                LunarAscent.power(t),-7*step(t,460,750)*(1-step(t,1130,1540)),
                LunarAscent.main(t),hatch);
        }
        return surface(t,down);
    }

    private static Flight surface(double t,boolean down){
        if(down){
            // La carrera del amortiguador se consume tras el contacto. La altura
            // de cada zapata continúa siendo cero mientras cede el cuerpo.
            double s=t-LunarDescent.TOUCH;
            double stroke=1-1.23*step(s,0,8)+.27*step(s,8,16)-.04*step(s,16,24);
            // Los cambios de régimen siguen los mismos hitos que FlightFeedback.
            double brake=.83-.41*step(t,LunarDescent.APPROACH-70,LunarDescent.APPROACH+40)
                +.24*step(t,LunarDescent.VERTICAL-35,LunarDescent.VERTICAL+40)-.32*step(t,965,1120);
            return new Flight(t,step(t,575,795),stroke,step(s,10,54),
                brake*(1-step(s,-9,0)),9*(1-step(t,165,LunarDescent.VERTICAL)));
        }
        // El módulo de descenso liviano conserva su propio ciclo de despegue.
        return new Flight(t,1-step(t,255,500),step(t,48,60),1-step(t,0,44),
            step(t,44,60)*(1-step(t,450,540)),-7*step(t,460,750)*(1-step(t,1130,1540)));
    }

    static void render(Hull h,Craft c,float partial){
        if(c.level().dimension()==Orbital.MOON)ship(h,flight(c,partial));
        else h.heavy(true,1800,false);
    }

    static void parked(Hull h){ship(h,surface(LunarDescent.END,true));}

    private static double height(Flight f,boolean capsule){
        return (capsule?1.66+.13*f.extension:CLEARANCE+.21*f.extension)*f.gear;
    }

    // La capa translúcida usa las mismas transformaciones que los motores y se envía al final.
    static void plasma(Hull h,Craft c,float partial,MultiBufferSource buffers){
        Flight f=flight(c,partial);
        if(f.power<=0&&f.main<=0)return;
        boolean capsule=c.type().startsWith("lander_");
        h.at(0,height(f,capsule),0);h.pitch(f.pitch);
        if(capsule){
            exhaust(h,buffers,f,CAPSULE_RADIUS,.62+2.04*(1-f.gear),0);
        }else{
            boolean returning=c.type().equals("luna_up");
            // Microcorrecciones a babor y estribor. El empuje continuo nace del grupo de popa.
            GasValves.pulse(h,buffers,f.time,f.power);
            double power=returning?max(f.main,.36*f.power):f.power;
            double reach=returning?2.65+6*step(f.time,148,220)+17*step(f.time,220,350)
                :2.6+18*(1-step(f.time,390,1030));
            if(power>0)mainEngines(h,buffers,f.time,power,reach);
        }
        h.back();
    }

    private static void exhaust(Hull h,MultiBufferSource buffers,Flight f,double radius,double reach,double phase){
        h.at(0,-2*radius,0);
        StarshipPlasma.jet(h,buffers,f.time,phase,.88*radius,reach,f.power,1);
        h.back();
    }

    // Las tres campanas de StarshipAssembly están a 1,55 m del eje. Los
    // chorros arrancan en sus labios y se alargan al ganar altura sobre el suelo.
    private static void mainEngines(Hull h,MultiBufferSource buffers,double time,double power,double reach){
        for(int i=0;i<3;i++){
            double a=i*TAU/3;
            h.at(1.55*cos(a),-.65,1.55*sin(a));
            StarshipPlasma.jet(h,buffers,time,a,.78,reach,power,1);
            h.back();
        }
    }

    private static void ship(Hull h,Flight f){
        double base=height(f,false);
        h.at(0,base,0);h.pitch(f.pitch);
        h.heavy(true,1800,false);
        for(int i=0;i<4;i++){
            h.at(0,0,0);h.turn(45+90*i);
            leg(h,f.gear,base);
            h.back();
        }

        elevator(h,base,f.lift,f.hatch);
        h.back();
    }

    private static void leg(Hull h,double gear,double base){
        if(gear<=0)return;
        h.at(0,0,-.90*(1-step(gear,0,.22)));
        double swing=step(gear,0,.62),extend=step(gear,.62,1);
        double dz=FOOT-PIVOT,dy=base+1.18-.30;
        double angle=toRadians(-18)*(1-swing)+(PI-atan2(dz,dy))*swing;
        double length=1.47+(hypot(dz,dy)-1.47)*extend;
        double y=1.18+length*cos(angle),r=PIVOT+length*sin(angle);
        h.box(0,1.89,4.58,.87,2.63,.31,RIM);
        h.box(0,1.94,4.77,.48,2.23,.12,STEEL);
        h.box(0,1.18,PIVOT,.94,.44,.45,CARBON);
        h.box(0,.78,4.76,.59,.105,.095,gear==1?READY:gear==0?STEEL:AMBER);
        for(int side=-1;side<=1;side+=2){
            h.box(side*.49,1.18,PIVOT,.075,.26,.26,SAFETY);
            h.box(side*.38,2.97,4.72,.17,.33,.34,DARK);
            brace(h,side*.38,2.97,4.80,side*.21,y,r,.115,STEEL);
        }
        h.at(0,1.18,PIVOT);h.pitch(toDegrees(angle));
        h.box(0,.68,0,.36,1.36,.36,STEEL);
        h.box(0,.76,0,.39,.39,.39,DARK);
        h.box(0,1.26,0,.405,.125,.405,SAFETY);
        double middle=1.34+.5*(length-1.34);
        h.box(0,(1.32+middle)*.5,0,.28,middle-1.32,.28,AL);
        h.box(0,middle,0,.315,.095,.315,RIM);
        h.box(0,(middle+length)*.5,0,.19,length-middle,.19,WHITE);
        h.back();
        // Poner el disco horizontal antes de que el brazo alcance su radio máximo.
        h.at(0,y,r);h.pitch(-88*(1-step(swing,0,.47)));
        h.box(0,0,0,.53,.24,.28,DARK);
        h.box(0,.006,.138,.235,.099,.038,SAFETY);
        pad(h,.48,.30);
        h.back();
        h.back();
    }

    private static void brace(Hull h,double x,double y,double z,double X,double Y,double Z,double w,int c){
        double d=hypot(X-x,Z-z);
        h.at((x+X)/2,(y+Y)/2,(z+Z)/2);
        h.turn(toDegrees(atan2(X-x,Z-z)));h.pitch(toDegrees(atan2(d,Y-y)));
        h.box(0,0,0,w,hypot(d,Y-y),w,c);
        h.back();
    }

    private static void pad(Hull h,double radius,double height){
        // Separar la cara inferior del piso para evitar parpadeo sobre el pavimento.
        h.tube(.004-height,height*.30,radius,radius,CARBON);
        h.arc(-height*.69,height*.14,radius,radius*.96,STEEL,0,TAU,false);
        h.arc(-height*.55,height*.36,radius*.96,radius*.31,AL,0,TAU,false);
    }

    // Tobera de maniobra en vacío. Colores fríos, sin humo ni pluma atmosférica.
    private static void bell(Hull h,double r){
        h.arc(-2*r,1.68*r,r,.47*r,DARK,0,TAU,false);
        h.arc(-2*r,1.63*r,.88*r,.39*r,CARBON,0,TAU,false);
        h.arc(-2*r,.016*r,1.035*r,.88*r,AL,0,TAU,false);
        h.arc(-2*r,.17*r,1.035*r,.99*r,STEEL,0,TAU,false);
        h.arc(-.8*r,.21*r,.681*r,.613*r,GOLD,0,TAU,false);
        h.tube(-.47*r,.60*r,.54*r,.56*r,STEEL);
    }

    // La cara cerrada de la bodega ya forma parte del casco. El casete sale
    // primero por debajo de la bandera. Recién entonces se liberan los cables.
    private static void elevator(Hull h,double base,double lift,double hatch){
        if(lift<=0&&hatch<=0)return;
        double extend=step(lift,0,.22),lower=step(lift,.22,1);
        // Al abrir, el dintel se recoge para dejar libre el gálibo de los
        // dos jugadores de pie (piso a 7,796 y coronilla a 9,596).
        double lintel=.125*hatch,top=9.49+lintel,deck=7.68-(7.68+base-.105)*lower;
        h.at(0,0,-.47*(1-max(step(hatch,0,.16),step(lift,0,.075))));
        h.box(0,8.54+lintel,4.575,2.10,1.99+2*lintel,.20,RIM);
        h.box(0,8.59+lintel,4.678,1.79,1.82+2*lintel,.012,CARBON);
        // Las hojas corredizas se esconden tras las dos jambas. El tirador
        // se desplaza con el canto de cada hoja hasta quedar adentro del marco.
        double travel=.88*hatch,width=.875-travel;
        for(int s=-1;s<=1;s+=2){
            if(width>.01)h.box(s*(.88-width*.5),8.59+lintel,4.687,width,1.80+2*lintel,.018,STEEL);
            if(width>.13){
                h.box(s*(travel+.087),8.58,4.70,.057,.35,.014,DARK);
                h.box(s*(travel+.087),8.58,4.709,.031,.24,.01,AL);
            }
            h.box(s*.938,8.94,4.69,.046,.35,.034,hatch>.99?READY:hatch>0?AMBER:STEEL);
        }
        h.back();
        if(lift<=0)return;
        h.at(0,0,-1.30*(1-extend));
        h.box(0,9.57+lintel,4.94,2.29,.24-.12*hatch,1.13,DARK);
        h.box(0,9.58+lintel,5.52,1.58,.13,.05,SAFETY);
        for(int side=-1;side<=1;side+=2){
            double x=side*.98;
            h.box(x,9.48+lintel,5.02,.23,.30,.92,STEEL);
            h.box(x,9.48+lintel,5.50,.17,.13,.04,lower==1?READY:AMBER);
            for(int i=0;i<2;i++){
                double z=4.80+i*.53;
                h.box(x,(top+deck)/2,z,.047,top-deck,.047,AL);
                h.box(x,deck+.49,z,.10,1,.10,RIM);
            }
            h.box(x,deck+1.01,5.065,.13,.11,.72,SAFETY);
            h.box(x,deck+.53,5.065,.078,.074,.53,STEEL);
        }
        h.box(0,deck,5.015,2.2,.20,.83,DARK);
        h.box(0,deck+.101,5.015,2.04,.03,.77,STEEL);
        h.box(0,deck,5.439,2.12,.076,.024,SAFETY);
        h.box(0,deck,5.454,.78,.076,.018,lower==1?READY:AMBER);
        h.back();
    }

    // La cápsula de las expediciones que parten de órbita tiene su propio
    // módulo de descenso. Los apoyos coinciden con las esquinas del sitio de 5 × 5.
    static void lander(Hull h,Craft c,float partial){
        capsule(h,flight(c,partial));
    }

    private static void capsule(Hull h,Flight f){
        double base=height(f,true);
        h.at(0,base,0);h.pitch(f.pitch);
        bell(h,CAPSULE_RADIUS);
        h.tube(0,.79,1.24,1.37,DARK);
        for(int i=0;i<8;i++){
            h.at(0,0,0);h.turn(i*45);
            h.box(0,.42,1.28,1.015,.66,.19,i%2==0?GOLD:0xd79c55);
            h.box(0,.16,1.38,1.02,.08,.052,RIM);
            h.box(0,.69,1.38,1.02,.08,.052,AL);
            if((i&1)!=0){
                double y=.41*(1-f.gear)+(.22-base)*f.gear;
                double r=1.78+.98*f.gear;
                h.box(0,.39,1.44,.47,.39,.22,RIM);
                for(int s=-1;s<=1;s+=2)
                    brace(h,s*.36,.18,1.38,s*.10,y,r,.093,AL);
                brace(h,0,1.12,1.31,0,y,r,.15,STEEL);
                h.at(0,y,r);
                h.box(0,0,0,.33,.23,.26,DARK);
                pad(h,.32,.22);
                h.back();
            }else {
                h.box(0,.42,1.40,.71,.32,.072,DARK);
                h.box(0,.43,1.45,.44,.10,.047,f.gear==1?READY:AMBER);
            }
            h.back();
        }
        h.arc(.78,.13,1.50,1.50,STEEL,0,TAU,false);
        h.arc(.91,.61,1.50,1.42,WHITE,0,TAU,false);
        h.arc(1.52,.77,1.42,1.16,RIM,0,TAU,false);
        h.arc(2.29,.71,1.16,.63,WHITE,0,TAU,false);
        // Cristales segmentados y viseras sobre los dos puestos.
        for(int i=0;i<8;i++){
            double angle=(i+.055)*TAU/8;
            h.arc(1.61,.59,1.414,1.216,GLASS,angle,.89*TAU/8,false);
            h.arc(2.09,.076,1.26,1.234,0x498fa7,angle,.89*TAU/8,false);
        }
        h.tube(2.99,.19,.65,.61,DARK);
        h.arc(3.01,.043,.66,.65,SAFETY,0,TAU,false);
        h.tube(3.17,.095,.50,.49,AL);
        h.tube(3.26,.018,.38,.38,CARBON);
        h.back();
    }
}
