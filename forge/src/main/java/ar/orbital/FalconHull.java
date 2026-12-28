package ar.orbital;

import static ar.orbital.Hull.*;
import static java.lang.Math.*;

// Geometría común a los tramos de la línea horizontal, el vuelo y la recuperación.
// La posición de las patas, las rejillas y las dos valvas la resuelve el pórtico.
final class FalconHull {
    private static final int PAINT=0xffffff, PANEL=0xced7dc, RIM=0x8b9ba6,
        CARBON=0x202933, JOINT=0x111a22, INK=0x254968, OCEAN=0x35789c;
    private static final int N=32;
    private static final double[] X=new double[N+1], Z=new double[N+1];
    static {
        for(int i=0;i<=N;i++){X[i]=sin(TAU*i/N);Z[i]=-cos(TAU*i/N);}
    }

    static void render(Hull h,double f,boolean dragon,boolean thrust,boolean firstOnly){
        h.at(0,0,0);
        if(f<1)h.pose.scale(1,(float)max(.01,f),1);
        for(int i=0;i<4;i++){
            h.at(0,2.5*i,0);barrel(h,i);h.back();
        }
        h.back();
        if(!firstOnly&&f>.92){
            h.at(0,11,0);upper(h,false);h.back();
            h.at(0,14,0);
            if(dragon)dragon(h);
            else{payload(h);fairing(h,-1);fairing(h,1);}
            h.back();
        }
        if(thrust)h.tube(-.42,.42,1.2,.85,HOT);
    }

    // Ocho paños de chapa por vuelta. El corte de la malla coincide con X=0
    // para que cada media cofia mantenga su textura mientras se aleja.
    private static void skin(Hull h,double y,double end,double r,double top,int color,int side,boolean textured){
        double length=hypot(end-y,r-top),ny=(r-top)/length,nr=(end-y)/length;
        int start=side<0?N/2:0,stop=side>0?N/2:N;
        double v=textured?.494:.5,w=textured?.004:.5;
        for(int i=start;i<stop;i++){
            int j=i+1;
            double u=textured?.003+.123*(i%4):.5,t=textured?u+.123:.5;
            h.uv(r*X[i],y,r*Z[i],nr*X[i],ny,nr*Z[i],color,u,v);
            h.uv(top*X[i],end,top*Z[i],nr*X[i],ny,nr*Z[i],color,u,w);
            h.uv(top*X[j],end,top*Z[j],nr*X[j],ny,nr*Z[j],color,t,w);
            h.uv(r*X[j],y,r*Z[j],nr*X[j],ny,nr*Z[j],color,t,v);
        }
    }
    private static void band(Hull h,double a,double b,double r,double top,int color){
        skin(h,a,b,r,top,color,0,false);
    }
    private static void plate(Hull h,double a,double b,double r,double top,int color){
        skin(h,a,b,r,top,color,0,true);
    }

    static void barrel(Hull h,int section){
        double base=section==0?.49:0;
        if(section==0)engines(h);
        else band(h,0,0,0,1.5,CARBON);
        band(h,base,base+.034,1.5,1.51,RIM);
        band(h,base+.034,base+.07,1.51,1.5,PANEL);
        plate(h,base+.07,2.49,1.5,1.5,PAINT);
        band(h,2.49,2.5,1.5,1.5,RIM);
        if(section==3){
            band(h,2.5,2.57,1.5,1.514,JOINT);
            plate(h,2.57,3.39,1.514,1.514,CARBON);
            band(h,3.39,3.44,1.514,1.525,RIM);
            band(h,3.44,3.5,1.525,1.5,JOINT);
            for(int i=0;i<4;i++){
                h.at(0,0,0);h.turn(90*i);
                h.box(0,2.87,1.513,.37,.35,.052,JOINT);
                h.box(0,2.88,1.545,.23,.22,.018,0x404f59);
                h.box(0,3.24,1.518,.21,.05,.023,PANEL);
                h.back();
            }
        }
        double end=section==3?3.5:2.5;
        band(h,end-.001,end-.001,1.5,0,JOINT);
        // Ductos estrechos entre las bisagras de las patas y las rejillas.
        for(int i=0;i<2;i++){
            h.at(0,0,0);h.turn(22.5+180*i);
            h.box(0,(base+2.5)/2,1.504,.113,2.5-base,.061,RIM);
            h.box(0,(base+2.5)/2,1.537,.067,2.5-base,.025,WHITE);
            h.box(0,base+.14,1.538,.143,.072,.04,RIM);
            h.back();
        }
        if(section==2)markings(h);
    }

    private static void engines(Hull h){
        // Los labios de las campanas y los cuatro apoyos comparten la cota cero.
        band(h,.37,.37,0,1.40,JOINT);
        band(h,.37,.455,1.40,1.50,CARBON);
        band(h,.455,.49,1.50,1.50,JOINT);
        for(int i=0;i<4;i++){
            h.at(0,0,0);h.turn(90*i);
            h.box(0,.201,1.322,.30,.402,.236,CARBON);
            h.box(0,.048,1.32,.357,.096,.26,RIM);
            h.back();
        }
        for(int i=0;i<9;i++){
            double a=TAU*(i+.5)/8,d=i==8?0:1.044;
            h.at(d*cos(a),0,d*sin(a));
            h.arc(0,.06,.344,.344,RIM,0,TAU,false);
            h.arc(.06,.259,.344,.193,CARBON,0,TAU,false);
            h.arc(.319,.06,.193,.215,RIM,0,TAU,false);
            h.arc(.006,.34,.306,.16,JOINT,0,TAU,false);
            h.back();
        }
    }

    private static void markings(Hull h){
        // Identificador pintado con trazos gruesos legibles a distancia.
        for(int i=0;i<4;i++){
            h.at(0,0,0);h.turn(i*90);
            h.box(0,1.08,1.49,.37,.065,.038,INK);
            h.box(0,1.81,1.49,.37,.09,.038,INK);
            h.box(-.143,1.637,1.49,.084,.30,.038,INK);
            h.box(.143,1.446,1.49,.084,.67,.038,INK);
            h.box(0,1.474,1.49,.37,.079,.038,INK);
            h.box(0,.88,1.496,.47,.061,.037,OCEAN);
            h.box(0,.55,1.502,.067,.46,.026,INK);
            h.back();
        }
    }

    static void upper(Hull h,boolean separated){
        if(separated){
            h.arc(-.72,.06,.724,.724,RIM,0,TAU,false);
            h.arc(-.66,.52,.724,.364,CARBON,0,TAU,false);
            h.arc(-.71,.64,.688,.282,JOINT,0,TAU,false);
            h.tube(-.14,.17,.364,.49,RIM);
        }
        band(h,0,0,0,1.50,JOINT);
        band(h,0,.072,1.50,1.521,CARBON);
        band(h,.072,.125,1.521,1.49,PANEL);
        plate(h,.125,1.89,1.49,1.49,PAINT);
        band(h,1.89,1.925,1.49,1.49,RIM);
        plate(h,1.925,2.829,1.49,1.49,PAINT);
        band(h,2.829,2.89,1.49,1.512,PANEL);
        band(h,2.89,3,1.512,1.486,CARBON);
        band(h,3,3,1.486,0,JOINT);
        for(int i=0;i<2;i++){
            h.at(0,0,0);h.turn(22.5+180*i);
            h.box(0,1.32,1.50,.077,2.43,.065,PANEL);
            h.box(0,2.441,1.503,.218,.33,.092,RIM);
            h.box(0,2.458,1.553,.126,.183,.022,CARBON);
            h.turn(90);
            h.box(0,.452,1.482,.32,.155,.054,INK);
            h.box(0,.59,1.49,.32,.051,.036,OCEAN);
            h.back();
        }
    }

    static void dragon(Hull h){DragonDisplay.hatch(h,0);}

    // Tronco desacoplable. Una mitad es fotovoltaica y la otra protege los radiadores.
    static void trunk(Hull h){
        band(h,0,0,0,1.49,JOINT);
        band(h,0,.09,1.49,1.53,RIM);
        plate(h,.09,.94,1.53,1.53,PANEL);
        for(int i=0;i<12;i++){
            double a=PI*i/12;
            h.arc(.102,.831,1.55,1.55,JOINT,a,PI/12,false);
            for(int j=0;j<3;j++)
                h.arc(.116+.273*j,.255,1.56,1.56,(i+j)%3==0?0x28486a:0x203859,a+.008,PI/12-.015,false);
        }
        for(int i=0;i<4;i++){
            h.at(0,0,0);h.turn(45+90*i);
            h.box(0,.501,1.562,.094,.84,.177,PANEL);
            h.box(0,.28,1.652,.073,.40,.061,WHITE);
            h.back();
        }
        band(h,.94,1.042,1.53,1.56,JOINT);
        band(h,1.041,1.041,1.56,0,CARBON);
    }

    static final double SHIELD=1.042;
    static void capsule(Hull h,double nose,double door,double charred){
        capsule(h,nose,door,charred,0);
    }

    static void capsule(Hull h,double nose,double door,double charred,double port){
        int shell=shade(PAINT,1-.31*charred);
        band(h,SHIELD,SHIELD,0,1.505,JOINT);
        band(h,SHIELD,1.105,1.505,1.56,CARBON);
        band(h,1.105,1.15,1.56,1.554,JOINT);
        shell(h,1.15,1.22,1.554,1.55,CARBON);
        shell(h,1.22,1.66,1.55,1.39,shade(shell,1-.22*charred));
        shell(h,1.66,2.52,1.39,.94,shell);
        for(int i=0;i<4;i++){
            double a=i*PI/2-.23;
            if(i>0){
                h.arc(1.793,.49,1.354,1.097,JOINT,a,.46,false);
                h.arc(1.851,.375,1.339,1.142,GLASS,a+.053,.354,false);
                h.arc(2.136,.067,1.199,1.163,0x6092a0,a+.053,.354,false);
            }
            h.arc(1.282,.275,1.555,1.455,CARBON,a+.855,.34,false);
            h.arc(1.345,.126,1.547,1.501,RIM,a+.942,.164,false);
        }
        sideHatch(h,door,shell);
        docking(h,nose,shell,port);
    }

    private static int shade(int color,double brightness){
        return ((int)((color>>16)*brightness)<<16)|((int)((color>>8&255)*brightness)<<8)|(int)((color&255)*brightness);
    }

    // Se excluyen cuatro paños contiguos en +X. Al abrir se ve la cabina, no otra piel del cono.
    private static void shell(Hull h,double y,double end,double r,double top,int color){
        double length=hypot(end-y,r-top),ny=(r-top)/length,nr=(end-y)/length;
        for(int i=0;i<N;i++){
            if(i>=6&&i<10)continue;
            int j=i+1;double u=.003+.123*(i%4),t=u+.123;
            h.uv(r*X[i],y,r*Z[i],nr*X[i],ny,nr*Z[i],color,u,.494);
            h.uv(top*X[i],end,top*Z[i],nr*X[i],ny,nr*Z[i],color,u,.004);
            h.uv(top*X[j],end,top*Z[j],nr*X[j],ny,nr*Z[j],color,t,.004);
            h.uv(r*X[j],y,r*Z[j],nr*X[j],ny,nr*Z[j],color,t,.494);
        }
    }

    private static void sideHatch(Hull h,double door,int shell){
        h.at(0,0,0);h.turn(90);
        // El umbral coincide con la cota de la sala blanca.
        if(door>.002){
            h.box(0,1.118,.21,.93,.064,2.85,JOINT);
            // Respaldo y apoyacabezas de los dos puestos centrales.
            for(int side=-1;side<=1;side+=2){
                h.at(side*.318,1.15,-.263);
                h.box(0,.067,-.14,.284,.134,.369,JOINT);
                h.box(0,.174,-.126,.454,.103,.487,CARBON);
                h.box(0,.216,-.126,.378,.059,.41,RIM);
                h.at(0,.181,.093);h.pitch(17);
                h.box(0,.169,0,.434,.338,.079,JOINT);
                h.box(0,.19,.043,.326,.245,.028,CARBON);
                h.box(0,.343,0,.194,.061,.048,RIM);
                h.box(0,.413,0,.311,.122,.11,CARBON);
                h.box(.162*side,.073,.064,.026,.085,.034,SAFETY);
                h.back();h.back();
            }
            // Tres monitores detrás del pasillo de acceso, sobre la pared opuesta.
            h.at(0,1.899,-1.048);h.pitch(23);
            h.box(0,0,0,1.28,.333,.086,CARBON);
            for(int i=-1;i<=1;i++){
                double x=.41*i;
                h.box(x,0,.05,.384,.27,.026,0x0c293d);
                h.box(x,.096,.067,.324,.018,.009,0x82faff);
                h.box(x-.063,-.073,.067,.184,.017,.009,EMISSIVE|0x4b8cbd);
                if(i==0){
                    h.box(0,.018,.067,.139,.023,.009,0x73ffd2);
                    h.box(0,.018,.068,.023,.089,.009,0x73ffd2);
                }else for(int j=0;j<4;j++){
                    double height=.041+.021*(i==1?j:3-j);
                    h.box(x-.116+.077*j,height*.5-.042,.067,.047,height,.009,EMISSIVE|0x588db5);
                }
            }
            h.back();
        }
        h.at(0,1.15,1.49);h.pitch(-23.4);
        for(int side=-1;side<=1;side+=2){
            double x=side*.527;
            h.box(x,.745,-.035,.202,1.49,.158,shell);
            h.box(side*.435,.739,.045,.042,1.478,.058,JOINT);
        }
        h.box(0,1.463,.004,.93,.103,.121,shell);
        h.box(0,.008,.025,1.23,.055,.098,JOINT);
        h.box(0,.031,.072,.814,.024,.025,SAFETY);
        for(int i=0;i<2;i++)h.box(-.487,.284+.855*i,.091,.113,.153,.089,RIM);
        h.at(-.489,0,.114);h.turn(-102*door);
        h.box(.489,.729,-.077,.875,1.362,.097,JOINT);
        h.box(.489,.729,-.083,.803,1.292,.129,shell);
        h.box(.489,1.052,-.084,.48,.356,.152,CARBON);
        h.box(.489,1.052,-.084,.397,.275,.161,GLASS);
        h.box(.489,1.123,-.084,.381,.035,.167,0x5a93a4);
        h.box(.783,.543,-.003,.091,.251,.041,CARBON);
        h.box(.783,.543,.026,.037,.16,.021,SAFETY);
        h.box(.489,.484,-.152,.247,.055,.028,RIM);
        h.back();h.back();h.back();
    }

    private static void docking(Hull h,double open,int shell,double port){
        band(h,2.52,2.52,.94,.456,CARBON);
        // La escotilla presurizada gira hacia el interior después de igualar presiones.
        h.at(0,2.516,.459);h.pitch(-101*port);h.at(0,0,-.459);
        band(h,0,0,.461,0,JOINT);
        if(open>0){
            band(h,.004,.004,.406,.333,RIM);
            band(h,.005,.005,.333,0,DARK);
            h.box(0,.017,0,.28,.024,.055,AL);
        }
        h.back();h.back();
        double rise=.36*ease((open-.4)/.6);
        if(open>0){
            band(h,2.522,2.531,.73,.66,RIM);
            band(h,2.531,2.544+rise,.66,.61,JOINT);
            band(h,2.544+rise,2.59+rise,.61,.605,AL);
            band(h,2.59+rise,2.59+rise,.605,.46,WHITE);
            band(h,2.59+rise,2.527,.46,.46,RIM);
            for(int i=0;i<8;i++){
                h.at(0,2.546+rise,0);h.turn(i*45);
                h.box(0,0,.626,.104,.064,.078,CARBON);
                if(i%2==0)h.box(0,.005,.67,.072,.042,.019,0x73ffd2);
                h.back();
            }
        }
        // La bisagra queda detrás del plano de contacto, incluso acoplada a la ISS.
        h.box(0,2.51,-.925,.305,.124,.104,RIM);
        h.at(0,2.52,-.936);h.pitch(-169*open);h.at(0,-2.52,.936);
        band(h,2.52,2.52,0,.935,JOINT);
        band(h,2.52,2.724,.94,.775,shell);
        band(h,2.724,2.795,.775,.704,JOINT);
        band(h,2.795,2.911,.704,.636,PANEL);
        band(h,2.911,3,.636,.419,WHITE);
        band(h,3,3,.419,0,WHITE);
        if(open>0){
            band(h,2.517,2.517,.635,.515,RIM);
            band(h,2.515,2.515,.515,0,CARBON);
        }
        h.back();h.back();
    }

    static void payload(Hull h){
        h.tube(0,.36,1.45,1.15,CARBON);
        h.box(0,.8,0,1.91,.88,1.55,AL);
        h.box(0,1.38,0,1.55,.32,1.49,SAFETY);
        h.box(0,1.83,0,.72,.68,.92,WHITE);
        for(int side=-1;side<=1;side+=2){
            h.box(.969*side,.814,0,.077,.655,1.31,INK);
            h.box(1.012*side,.814,0,.024,.66,.078,PANEL);
            h.box(0,1.826,.473*side,.421,.296,.059,CARBON);
            h.box(0,1.826,.506*side,.229,.162,.022,GLASS);
        }
    }

    static void fairing(Hull h,int side){
        skin(h,0,0,1.448,1.53,RIM,side,false);
        skin(h,0,.083,1.53,1.575,CARBON,side,false);
        skin(h,.083,.33,1.575,1.71,PANEL,side,false);
        skin(h,.33,1.82,1.71,1.71,PAINT,side,true);
        skin(h,1.82,2.128,1.71,1.613,PAINT,side,true);
        skin(h,2.128,2.425,1.613,1.382,PAINT,side,true);
        skin(h,2.425,2.712,1.382,.981,PAINT,side,true);
        skin(h,2.712,2.942,.981,.412,WHITE,side,false);
        skin(h,2.942,3,.412,.102,WHITE,side,false);
        skin(h,3,3,.102,0,PANEL,side,false);
        // Los cierres viajan con su propia mitad, también durante la separación.
        for(int s=-1;s<=1;s+=2){
            h.box(.017*side,1.075,1.706*s,.032,1.49,.038,RIM);
            h.box(.063*side,.591,1.727*s,.117,.105,.041,CARBON);
            h.box(.063*side,1.562,1.727*s,.117,.105,.041,CARBON);
        }
        h.box(1.708*side,.655,0,.048,.214,.40,RIM);
        h.box(1.736*side,.655,0,.026,.104,.295,CARBON);
    }
}
