package ar.orbital;

import com.mojang.math.Axis;

import static ar.orbital.Hull.*;
import static java.lang.Math.*;

/** El satélite usa el mismo bastidor, matrícula y bisagras dentro y fuera de la cofia. */
final class YardVisualPayload {
    private static final int CARBON=0x1a2732, BORDER=0x505f6a, CERAMIC=0xd7e1e3, COPPER=0xc38551;
    private static final int ICE=EMISSIVE|0x90fff0;
    private YardVisualPayload(){}

    static void draw(Hull h,String service,int serial,double deployment){
        // El perfil de la cofia limita la parte superior a 2,94 m y las alas plegadas a r < 1,71.
        double hinge=ease(deployment/.48), accordion=ease((deployment-.40)/.60);
        int band=switch(service){
            case "repetidor" -> 0x37b68c;
            case "espia" -> 0x409bd6;
            case "termica" -> 0xe87642;
            case "telescopio" -> 0xab99d6;
            case "l01" -> 0xf0bf64;
            default -> SAFETY;
        };
        h.tube(.006,.078,1.434,1.434,CARBON);
        h.tube(.084,.069,1.389,1.389,BORDER);
        h.tube(.153,.183,1.36,1.048,CARBON);
        h.box(0,.803,0,1.91,.94,1.55,BORDER);
        h.box(0,1.36,0,1.665,.20,1.48,CARBON);
        h.box(0,1.384,0,1.704,.115,1.519,band);
        h.box(0,1.516,0,1.485,.12,1.37,CERAMIC);
        for(int side=-1;side<=1;side+=2){
            h.box(.857*side,.799,0,.16,.866,1.608,CERAMIC);
            h.box(.862*side,1.113,0,.16,.085,1.625,band);
            h.box(.47*side,1.714,0,.255,.31,.881,BORDER);
            for(int i=0;i<3;i++)h.box(.47*side,1.619+i*.098,0,.268,.053,.925,AL);
            h.at(0,.82,.778*side);
            if(side<0)h.turn(180);
            h.box(0,0,0,1.519,.734,.085,AL);
            h.box(0,.053,.042,1.394,.474,.057,CARBON);
            h.box(.44,-.268,.054,.44,.044,.031,band);
            h.box(-.47,-.268,.054,.25,.044,.031,ICE);
            if(serial>0)plate(h,serial);
            else for(int i=-2;i<=2;i++)h.box(.223*i,.053,.075,.17,.25,.015,i==0?band:BORDER);
            h.back();
            wing(h,side,hinge,accordion);
        }
        h.tube(1.567,.279,.339,.339,DARK);
        h.tube(1.846,.084,.37,.37,COPPER);
        h.tube(1.93,.073,.352,.319,CERAMIC);
        h.at(0,2.003,0);
        instrument(h,service,ease((deployment-.14)/.68),band);
        h.back();
    }

    // Cada par de paneles comparte una bisagra desplazada del plano de las celdas.
    // El primer giro despliega el paquete entero. Dos ejes opuestos abren la Z.
    private static void wing(Hull h,int side,double hinge,double accordion){
        h.at(.994*side,.617,0);
        h.pose.mulPose(Axis.ZP.rotationDegrees((float)(side*90*(1-hinge))));
        h.box(.063*side,0,0,.231,.123,.376,CARBON);
        h.at(.141*side,0,0);
        for(int fold=0;fold<3;fold++){
            if(fold>0){
                int sign=fold==1?-1:1;
                h.at(side*1.074,sign*.055,0);
                h.box(0,0,0,.056,.127,.32,COPPER);
                h.pose.mulPose(Axis.ZP.rotationDegrees((float)(sign*side*180*(1-accordion))));
                h.pose.translate(0,-sign*.055,0);
            }
            h.box(.537*side,0,0,1.05,.052,1.259,AL);
            for(int col=0;col<3;col++)for(int row=-1;row<=1;row++){
                double x=side*(.203+.334*col),z=.393*row;
                int ink=((row+col+fold)&1)==0?0x294875:0x27588b;
                cell(h,x,z,1,ink);
                cell(h,x,z,-1,ink);
            }
            h.box(.537*side,0,-.61,1.046,.069,.027,COPPER);
        }
        h.back();h.back();h.back();h.back();
    }
    private static void cell(Hull h,double x,double z,int s,int c){
        double y=s*.031;
        h.dot(x-.16,y,z-.191,0,s,0,c);h.dot(x+.16,y,z-.191,0,s,0,c);
        h.dot(x+.16,y,z+.191,0,s,0,c);h.dot(x-.16,y,z+.191,0,s,0,c);
    }

    private static void instrument(Hull h,String service,double u,int band){
        h.tube(0,.063+.249*u,.116,.113,BORDER);
        h.at(0,.063+.249*u,0);
        switch(service){
            case "repetidor","l01" -> {
                h.pitch(34*u);
                double rim=.449+.356*u;
                h.tube(0,.103,.228,.268,DARK);
                h.tube(.103,.089,.27,.321,band);
                // Plato cóncavo y alimentador retráctil.
                h.arc(.192,.135,.314,rim,CERAMIC,0,TAU,false);
                h.arc(.327,.032,rim,rim,BORDER,0,TAU,false);
                h.tube(.192,.325+.348*u,.038,.038,AL);
                h.tube(.517+.348*u,.087,.102,.102,ICE);
            }
            case "espia","telescopio" -> {
                h.pitch(59*u);
                h.tube(0,.156,.3,.33,DARK);
                h.tube(.156,.186+.655*u,.32,.32,WHITE);
                h.tube(.342+.655*u,.082,.343,.343,band);
                h.tube(.424+.655*u,.122,.36,.36,CARBON);
                h.tube(.546+.655*u,.01,.269,.269,GLASS);
                h.tube(.556+.655*u,.008,.134,.134,EMISSIVE|0x3793c5);
            }
            case "termica" -> {
                h.pitch(69*u);
                h.box(0,.137,0,.792,.276,.482,CARBON);
                h.box(0,.254,0,.806,.063,.497,band);
                for(int s=-1;s<=1;s+=2){
                    h.at(s*.195,.277,0);
                    h.tube(0,.157,.181,.181,AL);
                    h.tube(.157,.05,.19,.19,CARBON);
                    h.tube(.207,.018,.146,.146,s<0?0x8b3123:0x233e70);
                    h.tube(.225,.01,.085,.085,s<0?EMISSIVE|0xff9040:EMISSIVE|0x68cdff);
                    h.back();
                }
            }
            default -> {
                h.tube(0,.148,.339,.312,BORDER);
                h.tube(.148,.072,.258,.258,EMISSIVE|0xffca7b);
                h.tube(.22,.161,.31,.225,WHITE);
                h.tube(.381,.039,.188,.188,DARK);
                h.tube(.42,.055,.135,.133,EMISSIVE|0xffca7b);
            }
        }
        h.back();
    }

    // Cinco hileras de tres bits, desde arriba. Sin fuente del HUD ni texto flotante.
    private static final int[] FONT={075557,026227,071747,071717,055711,074717,074757,071222,075757,075717,074717,000700,002020};
    private static void plate(Hull h,int serial){
        mark(h,serial,.053,.075,1.21,WHITE,COPPER);
    }
    static void mark(Hull h,int serial,double y,double z,double width,int digitsColor,int prefixColor){
        int digits=3;
        for(int n=serial/1000;n>0;n/=10)digits++;
        double px=width/((digits+2)*4-1),x=width/2-px*.5;
        for(int i=0;i<digits+2;i++,x-=4*px){
            int c=i<digits?serial%10:i==digits?11:10;
            serial/=10;
            digit(h,c,x,y,z,px,i<digits?digitsColor:prefixColor);
        }
    }
    static void digit(Hull h,int c,double x,double y,double z,double px,int ink){
        int bits=FONT[c];
        for(int row=0;row<5;row++)for(int j=0;j<3;j++,bits>>=1){
            if((bits&1)==0)continue;
            double a=x-j*px,b=y+(row-2)*px,d=px*.504;
            h.dot(a-d,b-d,z,0,0,1,ink);h.dot(a+d,b-d,z,0,0,1,ink);
            h.dot(a+d,b+d,z,0,0,1,ink);h.dot(a-d,b+d,z,0,0,1,ink);
        }
    }
}
