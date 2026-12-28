package ar.orbital;

import com.mojang.math.Axis;
import java.util.WeakHashMap;
import static java.lang.Math.*;
import static ar.orbital.Hull.*;

// Todos miran a +Z. Las dos plazas de Craft están en x = +/-0,38, y = 0,82.
final class GroundVehicles {
    private static final int TYRE=0x19222b, GRIP=0x34404b, STEEL=0x71818a, TRIM=0x47596a,
        SEAL=0x101b23, CYAN=0x16a1bf, MINT=0x26a781, COPPER=0xda622f, GOLD=0xe89a23,
        ICE=0x82faff, RED=EMISSIVE|0xff4845, AMBER=EMISSIVE|0xffb733, CELL=0x264780;
    private static final int[] SIDES={-1,1};
    private static final WeakHashMap<Craft,Motion> ODOMETERS=new WeakHashMap<>();

    // Sólo en el hilo de render. La referencia débil permite descargar cada entidad
    // sin retener el mundo. El RV-01 se mueve por setPos, sin velocidad de rueda.
    private static final class Motion {
        double x,y,z,yaw,last=Double.NaN,travel,speed,steering,shock,work;
        void sample(Craft c,double tick,double partial){
            double dt=tick-last;
            if(dt==0)return;
            double px=c.xOld+(c.getX()-c.xOld)*partial,py=c.yOld+(c.getY()-c.yOld)*partial,
                pz=c.zOld+(c.getZ()-c.zOld)*partial,heading=c.getYRot();
            double dx=px-x,dz=pz-z,dy=py-y,turn=IEEEremainder(heading-yaw,360);
            // Descartar teletransportes y saltos de cámara. La distancia tiene signo.
            if(dt>0&&dt<6&&dx*dx+dz*dz<9&&abs(dy)<2){
                double angle=toRadians(heading),ds=dz*cos(angle)-dx*sin(angle),damp=exp(-dt*.35);
                travel+=ds;
                speed=speed*damp+(1-damp)*clip(abs(ds)/dt/.15);
                steering=steering*damp+max(-18,min(18,-turn*1.7));
                steering=max(-22,min(22,steering));
                shock=max(-.07,min(.07,shock*damp-dy*.14));
                double target=c.battery()>0&&c.isVehicle()&&speed<.07?1:0;
                work+=max(-dt/12,min(dt/28,target-work));
            }else{
                speed=steering=shock=work=0;
            }
            x=px;y=py;z=pz;yaw=heading;last=tick;
        }
    }

    static void render(Hull h,Craft craft,float partial){
        Motion state=ODOMETERS.computeIfAbsent(craft,ignored->new Motion());
        double ticks=craft.tickCount+(double)partial;
        state.sample(craft,ticks,partial);
        new GroundVehicles(h,state,craft.battery(),ticks).draw(craft.type(),craft.getEntityData().get(Craft.TIME)==1);
    }

    private final Hull h;
    private final Motion m;
    private final double t,deploy;
    private final int battery;
    private final boolean on;

    private GroundVehicles(Hull h,Motion m,int charge,double ticks){
        this.h=h;this.m=m;this.battery=charge;on=charge>0;t=on?ticks:0;
        deploy=ease(m.work);
    }

    private void draw(String type,boolean loaded){
        // Las llantas quedan apoyadas. Sólo la masa suspendida cabecea.
        switch(type){
            case "rv01" -> {axle(-1,.35,.22,GOLD);axle(0,.35,.22,GOLD);axle(1,.35,.22,GOLD);}
            case "tractor" -> {axle(-.94,.65,.55,MINT);axle(1.05,.42,.39,MINT);}
            case "camion" -> {axle(-1.8,.49,.39,GOLD);axle(-.71,.49,.39,GOLD);axle(1.13,.49,.39,GOLD);}
            case "m01" -> {for(int i=0;i<4;i++)axle(-2.04+i*1.08,.46,.35,BLUE);}
            case "excavadora" -> tracks();
            case "prospector" -> {axle(-1.2,.4,.29,COPPER);axle(-.32,.4,.29,COPPER);axle(1.04,.4,.29,COPPER);}
            default -> {axle(-1.08,.435,.34,CYAN);axle(1.08,.435,.34,CYAN);}
        }
        double shake=m.speed*sin(m.travel*5.4);
        h.at(0,m.shock+.022*shake,0);
        h.pitch(-m.shock*11+shake*.64);
        roll(.42*m.speed*sin(m.travel*3.1)-m.speed*m.steering*.065);
        switch(type){
            case "rv01" -> rover();
            case "tractor" -> tractor();
            case "camion" -> truck(loaded);
            case "m01" -> mobile();
            case "excavadora" -> excavator();
            case "prospector" -> prospector();
            default -> buggy();
        }
        h.back();
    }

    private void roll(double degrees){h.pose.mulPose(Axis.ZP.rotationDegrees((float)degrees));}
    private int lamp(int color){return on?color:TRIM;}

    private void axle(double z,double r,double width,int trim){
        h.box(0,r,z,2.02,.105,.105,TRIM);
        for(int side:SIDES){
            double bounce=m.speed*sin(m.travel*6+side+z)*.024;
            h.at(side*.83,r+.076+bounce,z);roll(-side*(18+m.shock*90+bounce*240));
            h.box(0,0,0,.46,.105,.165,STEEL);
            h.box(.049*side,0,0,.17,.13,.18,trim);h.back();
            h.at(side*(.86+width/2),r,z);
            if(z>.5)h.turn(m.steering);
            h.pitch(toDegrees(m.travel/r));roll(-90*side);
            h.tube(-width/2,width,r*.94,r*.94,TYRE);
            for(int j=0;j<12;j++){
                h.at(0,0,0);h.turn(j*30);
                h.box(0,0,r*.944,r*.28,width+.024,r*.09,GRIP);h.back();
            }
            h.tube(width/2,.025,r*.67,r*.58,STEEL);
            h.tube(width/2+.025,.017,r*.52,r*.52,TRIM);
            for(int j=0;j<3;j++){
                h.at(0,width/2+.052,0);h.turn(j*120);
                h.box(0,0,r*.34,r*.16,.027,r*.46,j==0?WHITE:AL);h.back();
            }
            h.box(0,width/2+.071,0,r*.41,.07,r*.41,trim);
            h.box(0,width/2+.115,0,r*.18,.022,r*.18,DARK);h.back();
        }
    }

    // Los eslabones recorren dos rectas y dos semicírculos, sin deslizamiento
    // sobre el suelo. El tramo de abajo viaja hacia -Z al avanzar.
    private void tracks(){
        double radius=.36,straight=2.38,half=straight/2,arc=PI*radius,loop=2*(straight+arc);
        for(int side:SIDES){
            h.at(1.04*side,.011,0);
            h.box(0,.4,0,.39,.64,straight,TYRE);
            for(int k=-2;k<=2;k++){
                h.at(0,.4,half*k/2);h.pitch(toDegrees(m.travel/.31));roll(-90*side);
                double r=abs(k)==2?.327:.267;
                h.tube(-.204,.408,r,r,TRIM);h.tube(.204,.041,r*.68,r*.68,STEEL);
                h.box(0,.261,0,.075,.046,r,GOLD);h.back();
            }
            for(int j=0;j<34;j++){
                double u=(m.travel+loop*j/34)%loop;
                if(u<0)u+=loop;
                double y,z,a;
                if(u<straight){y=radius;z=u-half;a=0;}
                else if(u<straight+arc){a=(u-straight)/radius;y=radius*cos(a);z=half+radius*sin(a);}
                else if(u<2*straight+arc){y=-radius;z=half-(u-straight-arc);a=PI;}
                else{a=PI+(u-2*straight-arc)/radius;y=radius*cos(a);z=-half+radius*sin(a);}
                h.at(0,.4+y,z);h.pitch(toDegrees(a));
                h.box(0,0,0,.53,.073,loop/34*.94,j%2==0?GRIP:DARK);h.back();
            }
            h.back();
        }
    }

    // El tablero y las columnas quedan fuera de la vista frontal de ambas plazas.
    private void cabin(int trim,boolean roof){
        h.box(0,.63,.11,1.69,.265,1.95,DARK);
        h.box(0,1.045,.9,1.61,.41,.39,trim);
        h.box(0,1.235,.695,1.49,.13,.18,DARK);
        h.box(.235,1.27,.592,.51,.14,.04,SEAL);
        for(int i=0;i<5;i++)h.box(.235+(i-2)*.088,1.27,.566,.061,.072,.025,battery>20000*i?lamp(i==0&&battery<20000?AMBER:0x73ffd2):TRIM);
        h.at(-.38,1.297,.484);h.pitch(19);roll(2*m.steering);
        h.box(0,0,.102,.096,.098,.261,STEEL);
        h.box(0,0,0,.363,.061,.071,TRIM);
        for(int s:SIDES)h.box(.185*s,0,0,.066,.202,.063,SEAL);
        h.back();
        for(int s:SIDES){
            h.box(s*.38,.795,0,.63,.102,.65,TRIM);
            h.box(s*.38,1.21,-.365,.62,.88,.145,DARK);
            h.box(s*.38,1.58,-.356,.43,.25,.18,TRIM);
            h.box(s*.795,.89,0,.115,.28,1.55,trim);
            h.box(s*.76,1.68,-.49,.085,1.83,.105,STEEL);
            h.box(s*.76,1.335,-.49,.105,.23,.125,trim);
            if(roof){
                h.at(s*.76,1.88,.849);h.pitch(-10);
                h.box(0,0,0,.075,1.415,.09,STEEL);h.back();
                h.box(s*.784,2.55,.115,.11,.105,1.44,DARK);
            }
        }
        h.box(0,2.57,-.49,1.61,.1,.11,STEEL);
        if(roof){
            h.box(0,2.62,.155,1.73,.125,1.63,trim);
            h.box(0,2.689,.124,1.043,.021,.966,TRIM);
            h.box(0,2.706,.124,.953,.014,.88,AL);
            h.at(0,2.714,.124);sheet(.943,.87,WHITE);h.back();
            h.box(0,2.739,.405,.327,.052,.059,DARK);
            for(int s:SIDES)h.box(.325*s,2.732,-.319,.206,.05,.069,STEEL);
            h.box(0,2.563,.97,1.715,.084,.079,DARK);
            for(int s:SIDES)h.box(s*.53,2.561,1.02,.329,.06,.035,lamp(0xfff9eb));
        }
    }

    // Paño de chapa remachada del atlas del casco, en el plano XZ local.
    private void sheet(double width,double length,int tint){
        double x=width/2,z=length/2;
        h.uv(-x,0,-z,0,1,0,tint,.004,.004);h.uv(-x,0,z,0,1,0,tint,.004,.492);
        h.uv(x,0,z,0,1,0,tint,.492,.492);h.uv(x,0,-z,0,1,0,tint,.492,.004);
    }

    private void lights(double front,double rear){
        h.box(0,.718,front,1.68,.186,.134,GRIP);
        for(int s:SIDES){
            h.box(s*.595,.91,front,.428,.231,.175,SEAL);
            h.box(s*.575,.92,front+.095,.295,.119,.047,lamp(0xfff9eb));
            h.box(s*.785,.91,front+.095,.047,.122,.051,lamp(AMBER));
            h.box(s*.682,.767,rear,.262,.154,.089,SEAL);
            h.box(s*.682,.767,rear-.049,.203,.084,.036,lamp(RED));
        }
    }

    private void beacon(double x,double y,double z){
        h.at(x,y,z);h.box(0,0,0,.21,.082,.21,SEAL);
        h.turn(t*10);h.box(0,.104,0,.14,.155,.14,0xe2811d);
        h.box(0,.112,.061,.132,.091,.082,lamp(AMBER));h.back();
    }

    private void buggy(){
        cabin(CYAN,false);lights(1.39,-1.51);
        h.box(0,.82,-1.003,1.47,.47,1.02,WHITE);
        h.at(0,1.038,1.161);h.pitch(17);h.box(0,0,0,1.565,.273,.585,WHITE);
        h.box(0,.143,0,.316,.036,.57,CYAN);h.back();
        for(int s:SIDES){
            h.at(.745*s,1.804,-.863);h.pitch(27);h.box(0,0,0,.079,1.68,.079,STEEL);h.back();
            h.box(.704*s,.85,-1.266,.14,.49,.43,CYAN);
            h.box(.976*s,1.013,-1.08,.473,.105,.98,WHITE);
            h.box(.976*s,1.013,1.08,.473,.105,.98,WHITE);
            for(int end:SIDES){
                h.box(.761*s,.951,end*1.076,.179,.163,.427,DARK);
                h.box(1.149*s,1.072,end*1.08,.069,.016,.68,CYAN);
            }
            h.box(.432*s,1.057,-1.02,.415,.159,.848,GRIP);
            for(int i=0;i<4;i++)h.box(.432*s,1.14,-.78-i*.15,.362,.039,.055,STEEL);
        }
        h.box(.6,1.68,-1.36,.044,1.31,.044,STEEL);
        h.box(.6,2.35,-1.36,.081,.101,.081,lamp(ICE));
    }

    private void tractor(){
        cabin(MINT,true);lights(1.633,-1.49);
        h.box(0,.87,1.25,1.266,.681,.765,MINT);
        h.box(0,1.256,1.25,1.355,.125,.781,WHITE);
        h.box(0,1.016,1.648,.794,.374,.068,SEAL);
        for(int i=-3;i<=3;i++)h.box(i*.104,1.016,1.69,.036,.32,.04,STEEL);
        h.box(0,.904,-1.03,1.6,.556,.98,MINT);
        h.box(0,.524,-1.461,.241,.18,.87,DARK);
        h.box(0,.516,-1.897,.334,.152,.257,SAFETY);
        for(int s:SIDES){
            h.box(s*1.042,1.426,-.94,.57,.139,1.341,MINT);
            h.box(s*1.042,1.511,-1.364,.47,.098,.297,WHITE);
            h.box(s*.558,1.65,-.789,.259,1.074,.34,AL);
            h.box(s*.558,2.205,-.789,.298,.126,.394,DARK);
            h.box(s*.562,.472,1.647,.112,.166,.678,STEEL);
        }
        h.at(0,.536,1.568);h.pitch(4+14*deploy);
        h.box(0,0,.426,2.305,.533,.145,TRIM);
        h.box(0,.241,.445,2.394,.111,.194,MINT);
        h.box(0,-.242,.484,2.363,.121,.174,AL);
        for(int s:SIDES)h.box(1.124*s,0,.523,.091,.534,.29,SAFETY);
        h.back();beacon(.565,2.735,-.303);
    }

    private void truck(boolean loaded){
        cabin(GOLD,true);lights(1.501,-2.43);
        h.box(0,.858,1.178,1.651,.553,.623,WHITE);
        h.box(0,1.131,1.351,1.651,.117,.331,GOLD);
        h.box(0,.673,-1.452,1.57,.302,2.044,TRIM);
        h.box(0,1.06,-1.514,2.39,.152,2.01,DARK);
        h.at(0,1.138,-1.56);sheet(1.846,1.706,STEEL);h.back();
        for(int i=-2;i<=2;i++)h.box(.36*i,1.156,-1.56,.069,.032,1.686,TRIM);
        if(loaded){
            h.box(0,1.485,-1.55,1.77,.61,1.54,STEEL);
            h.box(0,1.806,-1.55,1.825,.095,1.588,DARK);
            for(int s:SIDES)h.box(.57*s,1.864,-1.55,.096,.039,1.59,TRIM);
            h.box(0,1.862,-1.55,.55,.021,.175,lamp(ICE));
        }
        h.box(0,1.557,-.651,2.34,1.056,.198,GOLD);
        h.box(0,1.438,-2.509,2.36,.711,.115,GOLD);
        h.box(0,1.806,-2.521,2.39,.108,.159,DARK);
        for(int j=-2;j<=2;j++)h.box(.437*j,1.435,-2.585,.104,.573,.105,0xfab343);
        for(int s:SIDES){
            h.at(1.059*s,1.437,-1.555);roll(-s*12);
            h.box(0,0,0,.127,.799,1.858,GOLD);
            for(int j=0;j<4;j++)h.box(s*.102,0,.72-j*.487,.117,.735,.115,0xfab343);
            h.box(s*.049,.411,0,.223,.116,2.008,DARK);h.back();
            h.box(s*.911,.939,-2.487,.341,.188,.268,STEEL);
            h.box(s*.842,1.634,.866,.211,.044,.056,DARK);
            h.box(s*.89,1.712,.836,.184,.262,.084,TRIM);
        }
        beacon(.63,2.734,.2);
    }

    private void mobile(){
        cabin(WHITE,true);lights(1.485,-2.724);
        h.box(0,.876,1.226,1.764,.69,.522,WHITE);
        h.box(0,1.063,1.493,.809,.179,.084,BLUE);
        h.box(0,1.063,1.544,.375,.044,.027,lamp(ICE));
        h.box(0,.685,-1.602,1.66,.445,2.218,TRIM);
        h.at(0,1.865,-2.671);h.pitch(90);
        h.tube(0,2.066,1.107,1.107,WHITE);
        for(double z:new double[]{0,.319,1.684,1.994})h.tube(z,.089,1.149,1.149,z==0||z>1.9?DARK:BLUE);
        h.back();
        h.box(0,1.883,-2.722,1.169,1.668,.186,STEEL);
        h.box(0,1.883,-2.827,.967,1.467,.096,WHITE);
        h.box(0,2.151,-2.891,.647,.471,.057,GLASS);
        h.box(.362,1.765,-2.904,.099,.27,.062,BLUE);
        for(int s:SIDES){
            h.box(s*1.109,1.926,-1.612,.14,.704,1.241,STEEL);
            h.box(s*1.189,1.924,-1.612,.046,.579,1.097,GLASS);
            h.box(s*1.213,1.924,-1.612,.031,.586,.093,WHITE);
            h.box(s*.712,2.597,-1.631,.28,.252,2.094,BLUE);
            h.box(s*.714,2.595,-2.692,.162,.093,.05,lamp(ICE));
            h.box(s*.61,.754,-2.755,.157,.167,.349,STEEL);
        }
        h.box(0,.754,-2.933,1.354,.114,.207,TRIM);
        h.box(0,2.988,-1.636,1.32,.137,1.689,AL);
        solar(1.19,1.54,3.066,-1.636);
    }

    private void solar(double width,double length,double y,double z){
        h.box(0,y,z,width,.056,length,CELL);
        for(int i=-4;i<=4;i++)h.box(i*width/8,y+.034,z,.022,.022,length,AL);
        for(int j=-2;j<=2;j++)h.box(0,y+.036,z+j*length/4,width,.018,.017,STEEL);
    }

    private void rover(){
        h.box(0,.661,0,1.529,.508,2.429,WHITE);
        h.box(0,.897,0,1.679,.129,2.469,GOLD);
        h.box(0,.628,-1.227,1.061,.226,.103,DARK);
        for(int s:SIDES){
            h.at(s*.827,.602,0);h.pitch(s*4);
            h.box(0,0,0,.14,.115,2.119,STEEL);h.back();
            h.box(s*.625,.653,1.221,.181,.134,.07,lamp(ICE));
            h.box(s*.46,.997,-.148,.186,.217,1.072,TRIM);
            h.box(s*.466,1.105,-.148,.186,.072,.221,GOLD);
            h.at(s*.515,1.049,-.148);roll(s*(5+(on?3*sin(t*.013):0)));
            h.box(s*.54,0,0,1.264,.099,1.818,STEEL);
            h.at(s*.54,0,0);solar(1.203,1.741,.064,0);h.back();h.back();
        }
        h.box(0,1.599,.912,.14,1.319,.153,STEEL);
        h.box(0,1.289,.912,.219,.446,.235,SAFETY);
        h.at(0,2.217,.912);h.turn((1-m.speed)*49*sin(t*.03));
        h.pitch(8+7*sin(t*.057));h.box(0,0,0,.95,.336,.36,WHITE);
        for(int s:SIDES){
            h.box(s*.25,0,.181,.253,.257,.138,SEAL);
            h.box(s*.25,0,.259,.157,.162,.028,GLASS);
            h.box(s*.27,.026,.28,.065,.069,.023,lamp(ICE));
        }
        h.back();
        h.box(-.192,1.383,-.892,.052,.939,.052,STEEL);
        h.at(-.192,1.862,-.892);h.pitch(-37);h.tube(0,.17,.107,.331,AL);
        h.tube(.176,.028,.287,.287,WHITE);h.tube(.195,.111,.043,.043,DARK);h.back();
    }

    private void prospector(){
        cabin(COPPER,false);lights(1.432,-1.715);
        h.box(0,.739,-1.14,1.677,.494,1.211,AL);
        h.box(0,.844,1.217,1.431,.419,.417,COPPER);
        for(int s:SIDES){
            h.box(s*.662,1.473,-.938,.265,1.119,.601,DARK);
            for(int i=0;i<5;i++)h.box(s*.679,1.13+i*.159,-.939,.35,.063,.64,STEEL);
            h.box(s*.586,.754,-1.738,.137,.675,.255,COPPER);
        }
        h.box(0,1.843,-1.044,.251,1.757,.253,STEEL);
        h.at(0,2.685,-1.044);h.turn(t*2.7);
        h.tube(0,.177,.366,.366,COPPER);
        h.box(0,.279,0,1.737,.164,.271,DARK);
        for(int s:SIDES){
            h.box(s*.814,.334,0,.285,.297,.36,WHITE);
            h.box(s*.966,.334,0,.038,.133,.233,lamp(ICE));
        }
        h.back();
        h.box(0,1.242,-1.62,.384,.239,.981,COPPER);
        h.at(0,0,-2.01);h.tube(.874,.66,.214,.214,TRIM);
        h.tube(.524-.41*deploy,.521+.41*deploy,.129,.129,AL);
        h.tube(.451-.41*deploy,.158,.286,.235,COPPER);
        h.tube(.477-.41*deploy,.032,.298,.298,lamp(ICE));h.back();
    }

    private void excavator(){
        cabin(GOLD,true);lights(1.338,-1.609);beacon(-.549,2.718,.15);
        h.box(0,.589,0,1.667,.333,2.819,TRIM);
        h.box(0,1.131,-1.071,1.921,.653,1.156,GOLD);
        h.box(0,1.474,-1.071,1.97,.121,1.201,DARK);
        for(int j=-3;j<=3;j++)h.box(j*.212,1.107,-1.653,.133,.337,.055,TRIM);
        // El garaje resuelve la extracción. La entidad sólo muestra la maniobra
        // hidráulica con un operador a bordo, detenida y con carga eléctrica.
        double sweep=deploy*(.5+.5*sin(t*.044)),a=33+20*sweep,b=149-26*deploy+15*sweep;
        h.at(1.079,1.023,.198);
        h.box(-.114,0,0,.566,.456,.593,DARK);
        ram(.021,.215,1.154*cos(toRadians(a)),1.154*sin(toRadians(a)));
        h.pitch(a);
        link(1.672,.267);
        ram(.814,0,1.672+.64*cos(toRadians(b-a)),.64*sin(toRadians(b-a)));
        h.at(0,1.672,0);h.pitch(b-a);
        link(1.652,.213);
        h.at(0,1.652,0);h.pitch(180-b+35*sweep);
        h.box(0,.233,0,.723,.489,.126,STEEL);
        h.box(0,.445,-.173,.723,.096,.443,GRIP);
        for(int s:SIDES)h.box(s*.328,.251,-.118,.071,.433,.34,TRIM);
        for(int j=-2;j<=2;j++)h.box(j*.151,.463,-.438,.098,.075,.234,AL);
        h.back();h.back();h.back();
    }

    // Ambos pasadores coinciden con el brazo en cada fotograma. El vástago
    // entra en la camisa según la distancia efectiva entre las dos articulaciones.
    private void ram(double y,double z,double endY,double endZ){
        double dy=endY-y,dz=endZ-z,distance=hypot(dy,dz);
        h.at(.208,y,z);h.pitch(toDegrees(atan2(dz,dy)));
        h.box(-.052,0,0,.214,.114,.124,DARK);
        h.box(0,.295,0,.124,.594,.133,TRIM);
        h.box(0,.56,0,.145,.093,.153,GOLD);
        h.box(0,(distance+.516)/2,0,.074,distance-.516,.078,WHITE);
        h.box(-.052,distance,0,.214,.111,.121,DARK);
        h.back();
    }

    private void link(double length,double width){
        h.box(0,length/2,0,width,length,.252,GOLD);
        h.box(0,length*.493,-.185,width*.655,length*.603,.122,STEEL);
        h.box(0,length*.836,-.185,width*.375,length*.302,.073,AL);
        h.at(0,0,0);roll(-90);
        h.tube(-width*.689,width*1.378,.204,.204,DARK);
        h.tube(width*.689,.053,.109,.109,AL);h.back();
    }
}
