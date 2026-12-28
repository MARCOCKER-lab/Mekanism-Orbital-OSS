package ar.orbital;

import com.mojang.math.Axis;
import static ar.orbital.Hull.*;
import static java.lang.Math.*;

/** Cabina en coordenadas locales de la cápsula. Las dos plazas centrales coinciden con Craft.positionRider. */
final class DragonCabin {
    private static final int PANEL=0xe6eaeb, TRIM=0x98a6ac, SEAM=0x656f77, FRAME=0x30363d,
        STRAP=0x49525b, SEAT=0x181f26, GLASS_BEZEL=0x0d1116, DISPLAY=EMISSIVE|0x0a1a30,
        TRACK=EMISSIVE|0x194064, BLUE_LIT=EMISSIVE|0x5aabff, ICE=0x82faff, MINT=0x73ffd2,
        GOLD=0xffd377, WARN=EMISSIVE|0xff6943, IVORY=0xfff9eb;
    private static final int[] SIDES={-1,1};
    private DragonCabin(){}

    static void draw(Hull h,Craft c,float partial){
        var data=c.getEntityData();
        int nav=data.get(Craft.NAV);
        boolean down=c.type().equals("dragon_down"),entry=down&&nav==Craft.DESCENT;
        double time=DragonDisplay.clock(c,partial);
        double release=entry?ease((time-DragonReturn.TOUCH-41)/39):
            nav==Craft.APPROACH?ease((time-1730)/64):0;
        double seat=(down?ease((time+DragonBoarding.COUNTDOWN)/33):ease((time+285)/60))*(1-release);
        double door=down?(entry?ease((time-DragonReturn.END+20)/18):0):DragonTower.door(time);
        double hatch=down?1-ease((time+44)/34):nav==Craft.APPROACH?ease((time-1770)/30):0;
        double heat=entry?ease((time-29)/121)*ease((DragonReturn.DROGUES-33-time)/133):0;
        int lamp=nav==Craft.BLOCKED?WARN:heat>.15||door>0||hatch>0?GOLD:MINT;
        shell(h,door,lamp);
        dockingHatch(h,hatch);
        for(int s:SIDES){
            window(h,s,time,heat);
            chair(h,s*Craft.SEAT_X,seat,false);
            chair(h,s*1.14,seat,true);
        }
        double arm=(down?ease((time+DragonBoarding.COUNTDOWN-18)/30):ease((time+263)/58))*(1-release);
        display(h,c,nav,time,arm,lamp);
    }

    private static void dockingHatch(Hull h,double open){
        // El cierre del puerto superior se maneja por separado de la escotilla lateral.
        h.at(0,2.71,.041);
        h.arc(-.113,.113,.627,.637,SEAM,0,TAU,false);
        h.arc(-.113,.009,.627,.528,TRIM,0,TAU,false);
        h.arc(-.104,.252,.528,.526,FRAME,0,TAU,false);
        h.arc(.148,.827,.526,.526,PANEL,0,TAU,false);
        for(int i=0;i<8;i++){
            h.at(0,0,0);h.turn(45*i);
            h.box(.01,-.124,.576,.122,.024,.051,FRAME);
            h.box(.01,-.14,.576,.072,.013,.021,open>0?GOLD:MINT);
            h.back();
        }
        h.at(0,-.109,-.515);h.pitch(-84*open);h.at(0,0,.515);
        h.arc(0,.016,.511,.001,PANEL,0,TAU,false);
        h.box(0,-.012,0,.254,.034,.078,FRAME);
        h.back();h.back();h.back();
    }

    private static void shell(Hull h,double open,int lamp){
        h.box(0,.01,0,3.38,.18,2.94,FRAME);
        for(int s:SIDES){
            h.box(s*1.025,2.79,0,1.33,.16,2.94,PANEL);
            h.box(0,2.79,s*.915+.041,.72,.16,1.11,PANEL);
        }
        h.box(0,1.42,-1.406,3.38,2.69,.15,PANEL);
        h.box(0,1.46,-1.303,2.90,1.86,.06,TRIM);
        h.box(0,1.46,-1.253,2.82,1.79,.055,FRAME);
        for(int s:SIDES){
            h.box(s*.73,1.46,-1.206,1.29,1.72,.05,PANEL);
            h.box(s*.73,2.13,-1.166,.47,.046,.043,SEAM);
            h.box(s*1.676,.36,0,.12,.58,2.78,TRIM);
            h.box(s*1.676,2.536,0,.12,.42,2.78,PANEL);
            for(int z:SIDES)h.box(s*1.676,1.49,z*1.131,.12,1.68,.56,PANEL);
            h.at(s*1.507,2.585,0);h.pose.mulPose(Axis.ZP.rotationDegrees(-45*s));
            h.box(0,0,0,.452,.15,2.79,PANEL);
            h.box(0,-.082,0,.175,.02,2.09,SEAM);
            h.box(0,-.097,0,.124,.02,2.03,IVORY);
            h.back();
            h.box(s*1.523,1.646,1.391,.256,1.34,.172,PANEL);
            h.box(s*1.478,1.646,1.269,.077,1.31,.081,TRIM);
            h.box(s*1.47,1.64,1.218,.032,.34,.027,lamp);
            h.box(s*1.061,2.355,1.303,.422,.055,.039,IVORY);
        }
        h.box(-1.676,1.49,0,.12,1.68,1.144,PANEL);
        h.box(-1.591,1.522,0,.054,.965,.903,SEAM);
        h.box(-1.553,1.522,0,.025,.861,.806,PANEL);
        for(int i=0;i<5;i++)h.box(-1.53,1.35+i*.089,0,.025,.032,.531,FRAME);
        // Escotilla del lado de la pasarela, en +X. La bisagra queda atrás al cerrar.
        h.at(1.674,1.49,-.559);h.turn(99*open);
        h.box(0,0,.559,.10,1.68,1.118,FRAME);
        h.box(-.059,0,.559,.036,1.554,1.018,PANEL);
        h.box(-.091,-.02,.878,.046,.336,.092,FRAME);
        h.box(-.12,-.02,.878,.046,.206,.084,GOLD);
        h.box(-.09,.56,.559,.035,.056,.309,lamp);
        h.back();
        h.box(0,2.528,1.401,3.37,.425,.17,PANEL);
        h.box(0,.588,1.401,3.37,1.063,.17,PANEL);
        h.box(0,.744,1.268,2.832,.684,.112,FRAME);
        h.box(0,.748,1.197,2.742,.575,.049,SEAT);
        h.at(0,1.063,1.221);h.pitch(30);
        h.box(0,0,0,2.87,.182,.16,FRAME);
        h.box(0,.013,-.083,2.786,.119,.017,GLASS_BEZEL);
        for(int s:SIDES){
            h.box(s*.589,.01,-.095,.766,.052,.012,SEAM);
            h.box(s*.621,.012,-.103,.627,.039,.007,SEAT);
            h.box(s*.26,.01,-.103,.068,.031,.008,lamp);
            for(int i=0;i<3;i++){
                double x=s*(1.063+i*.119);
                h.box(x,0,-.103,.084,.076,.033,STRAP);
                h.box(x,.012,-.125,.047,.018,.012,i==1?GOLD:TRIM);
            }
        }
        h.box(0,0,-.105,.287,.092,.024,SEAM);
        h.box(0,0,-.122,.205,.055,.018,0xae4430);
        h.back();
    }

    // Dos marcos octogonales con apertura real. El pilar sólo ocupa el eje entre los pilotos.
    private static final double[] AX={-1,-.79,.79,1,1,.79,-.79,-1};
    private static final double[] AY={-.77,-1,-1,-.77,.77,1,1,.77};
    private static void ring(Hull h,double w,double y,double z,double inside,double front,int color,boolean square){
        for(int i=0;i<8;i++){
            int j=(i+1)&7;
            h.dot(square?copySign(w,AX[i]):AX[i]*w,square?copySign(y,AY[i]):AY[i]*y,z,0,0,-1,color);
            h.dot(square?copySign(w,AX[j]):AX[j]*w,square?copySign(y,AY[j]):AY[j]*y,z,0,0,-1,color);
            h.dot(AX[j]*(w-inside),AY[j]*(y-inside),front,0,0,-1,color);
            h.dot(AX[i]*(w-inside),AY[i]*(y-inside),front,0,0,-1,color);
        }
    }
    private static void window(Hull h,int s,double time,double heat){
        h.at(.705*s,1.717,0);
        ring(h,.705,.599,1.312,.042,1.284,PANEL,true);
        ring(h,.663,.557,1.284,.024,1.276,TRIM,false);
        ring(h,.639,.533,1.276,.016,1.308,FRAME,false);
        ring(h,.623,.517,1.308,.012,1.412,GLASS_BEZEL,false);
        if(heat>0){
            double glow=heat*(.87+.13*sin(time*.36+s));
            int color=EMISSIVE|((int)(43+212*glow)<<16)|((int)(33+92*glow)<<8)|35;
            ring(h,.617,.511,1.348,.023*glow,1.324,color,false);
            // El plasma sube por los flancos. El corredor central permanece despejado.
            for(int i=0;i<7;i++){
                double u=(.037*time+.379*i+s*.12)%1;
                double size=.13*glow*sin(PI*u);
                if(size<.002)continue;
                h.at(s*(.373+.03*i),u*.841-.42,1.426);h.pose.mulPose(Axis.ZP.rotationDegrees(-s*13));
                strip(h,0,0,.012*glow,size,0,i%3==0?GOLD:color);h.back();
            }
        }
        h.back();
    }

    private static void chair(Hull h,double x,double reclined,boolean outer){
        h.at(x,outer?-.084:0,0);
        h.box(0,.421,.012,.384,.638,.421,SEAM);
        h.box(0,.777,0,.621,.157,.782,PANEL);
        h.box(0,.883,.033,.563,.086,.673,SEAT);
        h.at(0,.843,-.287);h.pitch(-5-23*reclined);
        h.box(0,.585,-.06,.647,1.302,.146,PANEL);
        h.box(0,.565,.029,.563,1.092,.063,SEAT);
        h.box(0,1.074,.061,.49,.275,.121,FRAME);
        h.box(0,1.069,.137,.333,.201,.057,SEAT);
        for(int s:SIDES){
            h.box(s*.294,.568,.075,.072,.848,.165,FRAME);
            h.box(s*.145,.513,.078,.071,.729,.028,STRAP);
            h.box(s*.145,.211,.103,.074,.106,.031,TRIM);
            h.box(s*.306,.027,.093,.059,.122,.121,SEAM);
        }
        h.back();
        for(int s:SIDES){
            h.box(s*.323,1.042,.108,.061,.298,.429,PANEL);
            h.box(s*.323,1.207,.134,.073,.045,.447,SEAT);
        }
        h.back();
    }

    // Face orientada hacia el observador. La derecha del piloto corresponde a -X.
    private static void strip(Hull h,double x,double y,double w,double height,double z,int color){
        h.dot(x-w/2,y-height/2,z,0,0,-1,color);h.dot(x-w/2,y+height/2,z,0,0,-1,color);
        h.dot(x+w/2,y+height/2,z,0,0,-1,color);h.dot(x+w/2,y-height/2,z,0,0,-1,color);
    }

    private static void display(Hull h,Craft c,int nav,double time,double arm,int lamp){
        var data=c.getEntityData();
        boolean dock=nav==Craft.APPROACH,entry=nav==Craft.DESCENT,stationary=nav==Craft.BLOCKED;
        boolean down=c.type().equals("dragon_down");
        int tick=data.get(Craft.TIME),leg=dock?Craft.dockLeg(tick):0;
        double range=data.get(Craft.RANGE),rate=data.get(Craft.RATE);
        double progress=time<0?1+time/(down?DragonBoarding.COUNTDOWN:600):time/Craft.duration(c.type(),nav!=Craft.DEPARTURE);
        double reach=range<0||nav==Craft.DEPARTURE?progress:1-log1p(range)/log1p(dock?220:125);
        boolean hold=dock&&(leg==1||leg==3||leg==5);
        int hue=stationary?WARN:hold?GOLD:dock&&leg>=7?MINT:ICE;
        for(int s:SIDES){
            h.box(s*.58,2.607,1.284,.144,.226,.105,FRAME);
            h.box(s*.58,2.594,1.283,.085,.24,.079,TRIM);
        }
        h.at(0,2.578-.188*arm,1.187+.033*arm);
        h.pitch(-8-17*arm);
        h.box(0,0,0,1.622,.399,.128,SEAT);
        h.box(0,0,-.069,1.602,.365,.017,GLASS_BEZEL);
        h.box(0,-.203,-.007,1.53,.041,.136,FRAME);
        h.at(0,.018,-.079);
        for(int i=-1;i<=1;i++){
            double x=.523*i;
            strip(h,x,0,.498,.292,0,DISPLAY);
            strip(h,x,.109,.498,.042,-.001,TRACK);
            strip(h,x+.197,.109,.066,.015,-.002,i==0?lamp:hue);
            strip(h,x+.104,.109,.091,.009,-.002,BLUE_LIT);
            for(int k=0;k<3;k++)strip(h,x-.158-k*.028,.109,.016,.011,-.002,k==0?MINT:ICE);
            for(int k=0;k<4;k++)h.box(x+.132-k*.088,-.215,.011,.056,.023,.036,k==2?lamp:TRIM);
        }
        h.at(.523,0,0);
        // Rango al puerto o al suelo. Antes de partir, indica T menos en segundos.
        int reading=(int)round(tick<0?ceil(-tick/20.0):nav==Craft.DEPARTURE?tick/20.0:max(0,range));
        digits(h,reading,hue);
        bar(h,0,-.103,.432,.017,reach,hue);
        h.back();
        h.at(-.523,0,0);
        // Velocidad de cierre / descenso y fracción de la maniobra completada.
        double value=nav==Craft.DEPARTURE?progress:sqrt(max(0,rate)/8);
        for(int i=0;i<14;i++){
            double ht=.021+.007*i;
            strip(h,.194-i*.0298,-.037+ht*.5,.021,ht,-.002,value*14>i?BLUE_LIT:TRACK);
        }
        bar(h,0,-.103,.432,.017,progress,lamp);
        h.back();
        if(entry&&tick>=DragonReturn.DROGUES&&tick<DragonReturn.TOUCH){
            int count=tick<DragonReturn.MAINS?2:4;
            double opened=ease((time-(count==2?DragonReturn.DROGUES:DragonReturn.MAINS))/(count==2?70:120));
            for(int i=0;i<count;i++){
                double x=(i-(count-1)/2.0)*.094;
                strip(h,x,.012,.044+.034*opened,.031,-.003,IVORY);
                strip(h,x,.034,.024+.022*opened,.015,-.003,GOLD);
                for(int k=1;k<4;k++)strip(h,x*(1-k*.21),.008-.019*k,.012,.013,-.003,BLUE_LIT);
            }
            strip(h,0,-.084,.071,.034,-.003,ICE);
        }else if(dock&&data.get(Craft.DRAGON_TRIM)!=0){
            // El monitor físico comparte el eje de la retícula, también en F1.
            int scan=data.get(Craft.DRAGON_TRIM),stage=DragonAssist.stage(scan);
            int dx=DragonAssist.x(scan),dy=DragonAssist.y(scan);
            boolean centered=DragonAssist.aligned(dx,dy);
            int mark=stage==DragonAssist.BACK?WARN:centered?MINT:GOLD;
            double u=.000142,margin=u*DragonAssist.TOLERANCE_MM;
            strip(h,0,-.025,.211,.004,-.002,TRACK);
            strip(h,0,-.025,.004,.187,-.002,TRACK);
            for(int s:SIDES){
                strip(h,margin*s,-.025,.004,2*margin,-.003,MINT);
                strip(h,0,-.025+margin*s,2*margin,.004,-.004,MINT);
                strip(h,s*.164,-.025,.012,.127,-.003,mark);
                for(int q:SIDES)strip(h,s*.143,-.025+q*.061,.046,.01,-.004,mark);
            }
            strip(h,dx*u,-.025+dy*u,.018,.018,-.005,mark);
        }else if(dock){
            double gap=.042+.092*clip(range/28);
            for(int s:SIDES){
                strip(h,s*gap,-.016,.015,.116,-.003,hue);
                for(int q:SIDES)strip(h,s*(gap-.018),-.016+q*.052,.046,.012,-.004,hue);
            }
            strip(h,0,-.016,.035,.035,-.005,leg>=7?MINT:IVORY);
        }else{
            // La silueta del tronco se desprende al soltarlo en el tramo orbital.
            double sep=down&&nav==Craft.DEPARTURE?ease((time-DragonReturn.TRUNK)/38.0):0;
            strip(h,0,.038,.088,.038,-.003,IVORY);
            strip(h,0,0,.133,.038,-.003,IVORY);
            strip(h,0,-.0285,.159,.019,-.003,entry?lamp:BLUE_LIT);
            if(!entry&&sep<1)strip(h,0,-.068-.041*sep,.127,.048*(1-sep),-.003,BLUE_LIT);
            for(int s:SIDES)strip(h,s*.181,-.018,.016,.138,-.003,hue);
        }
        h.back();
        h.back();
    }

    private static void bar(Hull h,double x,double y,double w,double height,double amount,int color){
        double width=w*clip(amount);
        strip(h,x,y,w,height,-.003,TRACK);
        if(width>0)strip(h,x+(w-width)*.5,y,width,height,-.004,color);
    }

    // Indicadores de siete segmentos. Cada pantalla conserva su lectura en modo F1.
    private static final int[] SEGMENTS={63,6,91,79,102,109,125,7,127,111};
    private static void digits(Hull h,int value,int color){
        value=min(999,max(0,value));
        for(int i=0;i<3;i++){
            double x=.118*(i-1);
            int mask=SEGMENTS[value%10];value/=10;
            for(int k=0;k<7;k++){
                boolean horizontal=k==0||k==3||k==6;
                double dx=horizontal?0:k<=2?-.037:.037;
                double dy=switch(k){case 0->.053;case 1,5->.027;case 2,4->-.027;case 3->-.053;default->0;};
                strip(h,x+dx,dy+.002,horizontal?.064:.014,horizontal?.013:.042,-.003,
                    (mask&(1<<k))!=0?color:TRACK);
            }
        }
    }
}
