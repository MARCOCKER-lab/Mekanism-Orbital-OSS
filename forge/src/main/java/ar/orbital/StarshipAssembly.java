package ar.orbital;

import static ar.orbital.Hull.*;
import static java.lang.Math.*;

/**
 * Dos bahías, con el reloj en segundos productivos de la receta. No usa el
 * reloj del cliente ni un generador aleatorio. Al cortar la energía se conserva
 * incluso el punto de la costura, el color de la junta y la caída de cada chispa.
 */
final class StarshipAssembly {
    private static final double R=4.5, QUARTER=PI/2, STEP=TAU/48;
    private static final int STEEL=0xe3ebed, INOX=0xf3f7f6, RIM=0x8798a2, IRON=0x414f5b,
        TUNGSTEN=0x2b343e, TILE=0x303944, BRASS=0xd79a54, ICE=0x82faff, ARC=0xfff9eb;
    // Cuadrantes de shell.png. El centro es blanco para el color liso de luces y cordones.
    private enum Skin {
        FLAT(0,0), METAL(0,0), CERAMIC(.5,0), PANEL(0,.5), RIBBED(.5,.5);
        final double u,v;
        Skin(double u,double v){this.u=u;this.v=v;}
    }
    private final Hull h;
    private final boolean upper;
    private final double s;

    StarshipAssembly(Hull hull,boolean upper,double seconds){
        h=hull;
        this.upper=upper;
        s=seconds;
    }

    void render(boolean thrust){
        double start=upper?780:120;
        if(s<(upper?start:0))return;
        double lift=lift();
        if(lift>0)jacks(lift);
        h.at(0,lift,0);
        mount();
        if(s>=start){
            int rings=min(6,(int)((s-start)/60));
            double local=s-start-60*rings;
            for(int i=0;i<rings;i++){
                boolean open=i==rings-1&&(rings==6||local<30);
                shell(i,height(i),4*i,60,open);
            }
            if(rings<6)assemble(rings,local);
            if(s<(upper?1310:1680))interior(rings,local);
            if(rings==6){
                engines(thrust);
                if(upper){
                    ship();
                    nose(lift);
                    shield();
                }else{
                    booster();
                    adapter();
                }
            }
        }
        h.back();
    }

    private double height(int ring){return upper&&ring==5?1:4;}

    // La ojiva empieza en el quinto anillo y cierra en la misma cota de 24 m.
    // Tanto las herramientas como las caras de la proa siguen este único perfil.
    private static final double[] STATION={16,17,18,19,20,21,22,22.65,23.25,23.7,23.91,23.985};
    private static final double[] RADIUS={R,4.425,4.19,3.745,3.125,2.39,1.642,1.147,.685,.356,.216,.11};
    private static final int PETAL=5, CAP=7;
    private double skinRadius(double y){
        if(!upper||y<=STATION[0])return R;
        for(int i=1;i<STATION.length;i++)if(y<=STATION[i]){
            double u=(y-STATION[i-1])/(STATION[i]-STATION[i-1]);
            return RADIUS[i-1]+(RADIUS[i]-RADIUS[i-1])*u;
        }
        return RADIUS[RADIUS.length-1];
    }
    private int rows(double base,double height){return upper&&base>=16?(int)height:1;}

    // Cada chapa, mamparo y loseta usa la misma retícula angular. Invertir el
    // sentido de las alturas da la pared interior, sin tapas que oculten el tanque.
    private void band(double y,double r,double topY,double topR,double angle,double span,int count,int c,Skin skin){
        band(y,r,topY,topR,angle,span,count,c,skin,1,1,0);
    }
    private void band(double y,double r,double topY,double topR,double angle,double span,int count,int c,
                      Skin skin,double uEnd,double vBottom,double vTop){
        band(y,r,topY,topR,angle,span,count,c,skin,0,uEnd,vBottom,vTop);
    }
    private void band(double y,double r,double topY,double topR,double angle,double span,int count,int c,
                      Skin skin,double uStart,double uEnd,double vBottom,double vTop){
        double dy=topY-y,dr=r-topR,d=sqrt(dy*dy+dr*dr);
        if(d<.00001||span<.00001||count<1)return;
        double ny=dr/d,normal=dy/d,step=span/count;
        // Medio texel de margen, sin muestrear otro cuadrante del atlas.
        double scale=skin==Skin.FLAT?0:63./128;
        double u0=scale==0?.5:skin.u+.5/128,v0=scale==0?.5:skin.v+.5/128;
        double v=v0+vBottom*scale,w=v0+vTop*scale;
        double ax=sin(angle),az=cos(angle),u=u0+scale*uStart;
        for(int i=1;i<=count;i++){
            double a=angle+step*i,bx=sin(a),bz=cos(a);
            double nx=sin(a-step*.5)*normal,nz=cos(a-step*.5)*normal;
            double next=u0+scale*(uStart+(uEnd-uStart)*i/count);
            h.uv(ax*r,y,az*r,nx,ny,nz,c,u,v);
            h.uv(bx*r,y,bz*r,nx,ny,nz,c,next,v);
            h.uv(bx*topR,topY,bz*topR,nx,ny,nz,c,next,w);
            h.uv(ax*topR,topY,az*topR,nx,ny,nz,c,u,w);
            ax=bx;az=bz;u=next;
        }
    }
    private void collar(double y,double r,double topY,double topR,int c){
        int segments=r>3||topR>3?48:r>1||topR>1?24:12;
        band(y,r,topY,topR,0,TAU,segments,c,Skin.FLAT);
    }
    private void radial(double a,double y){
        h.at(0,y,0);
        h.turn(toDegrees(a));
    }

    // La bancada se arma por sectores. No hay un disco cubriendo las bocas de las toberas.
    private void mount(){
        for(int i=0;i<12;i++){
            double t=upper?1:ease((s-8*i)/25);
            if(t==0)continue;
            double a=i*PI/6,b=a+PI/12;
            double off=1.75*(1-t);
            h.at(off*sin(b),1.55*(1-t),off*cos(b));
            band(.4,4.39,.56,.62,a,PI/6,4,i%2==0?IRON:DARK,Skin.PANEL);
            band(.06,4.4,.4,4.39,a,PI/6,4,TUNGSTEN,Skin.RIBBED);
            band(.06,4.54,.15,4.54,a,PI/6,4,RIM,Skin.FLAT);
            h.back();
        }
        if(upper||s>=88){
            double y=upper?0:1.9*(1-ease((s-88)/30));
            collar(.56+y,.62,.92+y,.62,DARK);
            collar(.92+y,.62,.92+y,.49,BRASS);
        }
    }

    private void shell(int ring,double height,double y,double t,boolean open){
        double gap=2.2*(1-ease((t-5)/8));
        double base=4*ring,rim=skinRadius(base+height);
        int rows=rows(base,height);
        for(int q=0;q<4;q++){
            double a=q*QUARTER,b=a+PI/4;
            h.at(gap*sin(b),y,gap*cos(b));
            int color=upper?((q+ring)%2==0?INOX:0xebf0f1):((q+ring)%2==0?STEEL:0xdce5e9);
            for(int j=0;j<rows;j++){
                double lo=height*j/rows,hi=height*(j+1)/rows;
                double r=skinRadius(base+lo),top=skinRadius(base+hi);
                band(lo,r,hi,top,a,QUARTER,12,color,Skin.METAL,1,(height-lo)/4,(height-hi)/4);
                if(t<30){
                    band(hi,top-.12,lo,r-.12,a,QUARTER,12,RIM,Skin.RIBBED);
                    if(j==0)band(0,r-.12,0,r,a,QUARTER,12,IRON,Skin.FLAT);
                    if(gap>.001)for(int edge=0;edge<2;edge++){
                        radial(a+edge*QUARTER,(hi+lo)*.5);
                        h.at(0,0,(r+top)*.5-.06);
                        h.pitch(toDegrees(atan2(top-r,hi-lo)));
                        h.box(0,0,0,.046,hypot(hi-lo,r-top),.14,RIM);
                        h.back();h.back();
                    }
                }
            }
            if(open)band(height,rim,height,rim-.16,a,QUARTER,12,RIM,Skin.FLAT);
            h.back();
        }
        // Una pasada en cada par de juntas opuestas. La chapa queda marcada después del enfriado.
        for(int i=0;i<4;i++){
            double fraction=clip((t-(i%2==1?14:19.5))/4.5);
            if(fraction<=0)continue;
            double length=height*fraction,begin=y+(i%2==1?0:height-length);
            for(int j=0;j<rows;j++){
                double lo=max(begin-y,height*j/rows),hi=min(begin+length-y,height*(j+1)/rows);
                if(hi>lo)band(y+lo,skinRadius(base+lo)+.021,y+hi,skinRadius(base+hi)+.021,
                    i*QUARTER-.006,.012,1,0xa2b3bc,Skin.FLAT);
            }
        }
        if(t>30){
            double fraction=clip((t-30)/20);
            double joint=y+(ring==0?.15:0);
            double r=skinRadius(base)+.031;
            if(t>=50)collar(joint-.038,r,joint+.039,r,RIM);
            else for(int side=0;side<2;side++){
                band(joint-.038,r,joint+.039,r,PI*side,PI*fraction,
                     max(1,(int)ceil(24*fraction)),RIM,Skin.FLAT);
            }
        }
    }

    private void assemble(int ring,double t){
        double base=4*ring,height=height(ring);
        double y=base+2.7*(1-ease((t-24)/6))+6.8*(1-ease(t/8));
        shell(ring,height,y,t,true);
        rig(y,height,t,skinRadius(base+height));
        for(int side=0;side<2;side++){
            double offset=side*PI;
            double joint=base+(ring==0?.15:0);
            if(t>=14&&t<24)verticalHeat(base,y,height,t-14,offset+QUARTER,false);
            if(t>=19.5&&t<30)verticalHeat(base,y,height,t-19.5,offset,true);
            if(t>=30&&t<56)circleHeat(joint,t-30,offset);
            double a=offset+QUARTER*(1-ease(t-18.5))+PI*clip((t-30)/20);
            double path=clip((t-14)/4.5)-clip((t-19.5)/4.5);
            double headY=y+path*height+(ring==0?.15*ease((t-24)/6):0);
            if(t>=50)headY=joint+height*ease((t-50)/8);
            boolean arc=t>=14&&t<18.5||t>=19.5&&t<24||t>=30&&t<50;
            double retract=1.8*(1-ease((t-9)/5))+1.65*ease((t-58)/2);
            double skip=t>=18.5&&t<19.5?.62*sin(PI*(t-18.5)):0;
            head(a,headY,skinRadius(base+headY-y),retract+skip,t,arc,side);
        }
        if(t>=50&&t<58.8){
            double scan=y+.08+(height-.16)*ease((t-50)/8);
            double r=skinRadius(base+scan-y)+.073;
            collar(scan,r,scan+.047,r,t<58?ICE:0x73ffd2);
        }
    }

    // Soportes de techo y mordazas de cierre, con el origen en la bahía de trabajo.
    private void rig(double y,double height,double t,double rim){
        for(int sign=-1;sign<=1;sign+=2){
            h.box(4.68*sign,59.41,0,.45,.46,16,IRON);
            h.box(4.68*sign,59.22,0,.48,.1,15.8,SAFETY);
        }
        collar(58.85,5.35,59.19,5.35,IRON);
        collar(58.84,5.36,58.93,5.36,SAFETY);
        collar(58.84,5.36,58.84,5.08,DARK);
        double gap=2.2*(1-ease((t-5)/8));
        double release=ease((t-30)/6),clamp=ease((t-11)/3)*(1-release);
        double top=y+height+.12+release*(58.06-y-height);
        for(int q=0;q<4;q++){
            radial(q*QUARTER+PI/4,0);
            h.box(0,59.07,5.2,.41,.4,3.15,IRON);
            double arm=rim+gap+.16;
            h.box(0,58.84,arm,.96,.48,.76,SAFETY);
            for(int sign=-1;sign<=1;sign+=2){
                h.box(sign*.34,(top+58.82)/2,arm,.065,58.82-top,.065,DARK);
                h.box(sign*.4,top-.13,arm+.1,.26,.71,.35,IRON);
                h.box(sign*.4,top-.23,arm-.21-.13*(1-clamp),.21,.45,.15,SAFETY);
            }
            h.box(0,top+.03,arm-.09,1.21,.22,.76,SAFETY);
            h.box(0,top+.16,arm,.51,.18,.43,DARK);
            h.box(0,top+.18,arm+.22,.23,.06,.035,clamp>.92?0x73ffd2:0xffd377);
            h.back();
        }
    }

    // Las franjas más próximas al arco emiten luz, las últimas ya toman la luz del mundo.
    private static final int[] HEAT={EMISSIVE|0xfffcdb,EMISSIVE|0xffd976,EMISSIVE|0xff992e,
        EMISSIVE|0xff6126,EMISSIVE|0xf63d17,EMISSIVE|0xcf3329,EMISSIVE|0xb93728,
        0xab4e40,0x975248,0x946761,0x937e78,0x979490};
    private void verticalHeat(double base,double y,double height,double elapsed,double a,boolean down){
        radial(a,y);
        for(int i=0;i<HEAT.length;i++){
            double lo=height*clip((elapsed-(i+1)*.34)/4.5);
            double hi=height*clip((elapsed-i*.34)/4.5);
            if(hi-lo<.0001)continue;
            double at=(hi+lo)/2;
            double t=down?height-at:at;
            h.box(0,t,skinRadius(base+t)+.036,.098-.004*i,hi-lo,.035,HEAT[i]);
        }
        h.back();
    }
    private void circleHeat(double y,double elapsed,double offset){
        for(int i=0;i<HEAT.length;i++){
            double a=PI*clip((elapsed-(i+1)*.46)/20),b=PI*clip((elapsed-i*.46)/20);
            double width=.067-.0027*i;
            double r=skinRadius(y)+.07;
            band(y-width,r,y+width,r,offset+a,b-a,1,HEAT[i],Skin.FLAT);
        }
    }
    private void head(double a,double y,double radius,double retract,double t,boolean live,int side){
        radial(a,y);
        double z=radius+.05+retract;
        double travel=58.79-y;
        h.box(.24,travel*.5,5.24,.11,travel,.12,IRON);
        h.box(.24,travel,5.24,.59,.29,.45,RIM);
        h.box(.26,.78,5.24,.56,1.32,.52,TUNGSTEN);
        h.box(.26,.82,5.24,.6,.43,.56,SAFETY);
        h.box(.26,.19,(5.24+z+.4)/2,.39,.32,abs(z+.4-5.24)+.52,RIM);
        h.box(.15,.24,z+.55,.61,.5,.52,TUNGSTEN);
        h.box(.15,.36,z+.55,.64,.12,.54,RIM);
        h.box(.15,.22,z+.83,.43,.25,.075,IRON);
        h.box(.15,.24,z+.87,.24,.065,.026,EMISSIVE|(live?0xffd377:0x9dffdb));
        // Casquillo de cobre alineado con el cordón y el carro de alimentación.
        h.at(0,.025,z);h.pitch(90);
        h.tube(.034,.06,.038,.065,0xc68150);
        h.tube(.094,.045,.082,.082,0xf0a266);
        h.tube(.139,.108,.085,.107,TUNGSTEN);
        h.tube(.247,.074,.123,.123,RIM);
        h.back();
        h.box(0,.025,z+.021,.057,.057,.038,live?EMISSIVE|ARC:IRON);
        if(live)sparks(t,side,radius+.102);
        if(t>=50&&t<58.8)h.box(0,.052,radius+.101,.87,.068,.084,t<58?ICE:0x73ffd2);
        h.back();
    }

    // Estelas balísticas deterministas en el espacio de la antorcha.
    private void sparks(double t,int side,double z){
        double size=.255+.035*sin(77*t)+.032*cos(39*t);
        h.box(0,.015,z,size*1.4,size,.144,ICE);
        h.box(0,.015,z+.029,size*.69,size*1.55,.145,ARC);
        h.box(0,.015,z+.09,size*2.2,.054,.042,ARC);
        for(int i=0;i<14;i++){
            double seed=i*11.71+side*4.2,cycle=t*(1.4+.38*cos(seed))+.618*i;
            double a=cycle-floor(cycle),p=seed+floor(cycle)*2.87;
            double x=.91*sin(p)*a,y=(.73+.67*cos(p*7))*a-2.75*a*a;
            double depth=z+.08+(.76+.57*cos(p*17))*a;
            int color=HEAT[(int)(a*8)];
            double width=.057-.027*a,tail=.064+.176*a;
            // Dos planos cruzados dan espesor a la chispa incluso en vista cenital.
            double dx=.067*sin(p),dz=.065+.049*cos(p*17);
            h.dot(x-width,y,depth,0,0,1,color);h.dot(x+width,y,depth,0,0,1,color);
            h.dot(x+dx,y-tail,depth+dz,0,0,1,color);h.dot(x+dx,y-tail,depth+dz,0,0,1,color);
            h.dot(x,y,depth-width,1,0,0,color);h.dot(x,y,depth+width,1,0,0,color);
            h.dot(x+dx,y-tail,depth+dz,1,0,0,color);h.dot(x+dx,y-tail,depth+dz,1,0,0,color);
        }
    }

    // La receta aporta tres mamparos por etapa, en los anillos 1, 3 y 5.
    // Se puede mirar por el tubo central. Al cerrar el tanque basta dibujar
    // el último mamparo y el tramo del conducto que todavía queda a la vista.
    private void interior(int complete,double local){
        boolean seating=complete<6&&local>=50;
        int count=complete+(seating?1:0);
        if(count==0)return;
        int last=count-1;
        double t=seating?local:60;
        double top=4*last+height(last);
        int dome=last-(last%2);
        if(last==dome&&t<54&&dome>0)bulkhead(4*(dome-1),60);
        bulkhead(4*(dome+1),last==dome?t:60);
        double low=max(.92,4*dome-5.15);
        double high=top-.17+2.16*(1-ease((t-50)/3.3));
        collar(low,.485,high,.485,IRON);
        collar(high,.485,high,.365,RIM);
        collar(high,.365,low,.365,TUNGSTEN);
        collar(high-.25,.53,high-.14,.53,BRASS);
        collar(high-.14,.55,high,.55,AL);
        collar(high,.55,high,.48,STEEL);
        if(last!=dome){
            double level=top-.21+1.2*(1-ease((t-50)/4));
            double rim=skinRadius(top);
            collar(level,rim-.04,level,rim-.37,DARK);
            collar(level,rim-.37,level+.18,rim-.37,RIM);
            collar(level+.18,rim-.37,level+.18,rim-.04,AL);
            for(int k=0;k<8;k++){
                radial(k*PI/4,level-.15);
                h.box(0,0,rim-.2,.23,.36,.25,IRON);
                h.box(0,.29,rim-.41,.13,.11,.078,t<58?ICE:BRASS);
                h.back();
            }
        }
    }

    // Perfil curvo desde la boca del tanque hasta el casquillo del conducto.
    private static final double[] DOME_R={4.39,3.78,2.78,1.63,.74};
    private static final double[] DOME_Y={-.16,-.52,-.91,-1.14,-1.22};
    private double domeRadius(double top,int segment){
        double ring=skinRadius(top)-.11;
        return .74+(DOME_R[segment]-.74)*(ring-.74)/(DOME_R[0]-.74);
    }
    private void bulkhead(double top,double t){
        for(int i=0;i<12;i++){
            double a=i*PI/6,b=a+PI/12;
            double open=1-ease((t-50-.17*(i%3))/3.6);
            double gap=1.12*open;
            h.at(gap*sin(b),top+open*(2.7+.14*(i%3)),gap*cos(b));
            for(int j=0;j<4;j++){
                double r=domeRadius(top,j),end=domeRadius(top,j+1),y=DOME_Y[j],z=DOME_Y[j+1];
                band(y,r,z,end,a,PI/6,4,i%2==0?AL:0xcdd8dd,Skin.METAL,1,j*.25,(j+1)*.25);
                double pass=clip((t-55.35)*4/2.3-(3-j));
                if(pass<1)band(y+.027,r,z+.027,end,a-.009,.018,1,RIM,Skin.FLAT);
                if(pass>0){
                    int trim=t<57.65?0xffd377:t<59.35?BRASS:RIM;
                    band(z+.033+(y-z)*pass,end+(r-end)*pass,z+.033,end,a-.011,.022,1,trim,Skin.FLAT);
                }
            }
            h.back();
        }
        double lower=top-1.22,seat=lower+1.78*(1-ease((t-50)/3.8));
        collar(seat,.74,seat+.22,.635,IRON);
        collar(seat+.22,.635,seat+.22,.49,BRASS);
        collar(seat+.02,.75,seat+.125,.701,DARK);
        if(t>=54&&t<59.35){
            double trace=clip((t-54)/1.35)*TAU;
            band(seat+.02,.77,seat+.15,.71,0,trace,36,t<57?0xffd377:BRASS,Skin.FLAT);
            if(t<55.35){
                radial(trace,seat+.115);
                h.box(0,0,.76,.155,.13,.13,ARC);
                h.back();
            }
            // El destello corre desde el casquillo hacia la periferia de cada gajo.
            double pass=clip((t-55.35)/2.3)*4;
            if(pass<4)for(int i=0;i<12;i++){
                int j=3-(int)pass;
                double p=pass-floor(pass);
                double r=domeRadius(top,j+1)*(1-p)+domeRadius(top,j)*p;
                double y=DOME_Y[j+1]*(1-p)+DOME_Y[j]*p;
                radial(i*PI/6,top+y+.046);
                h.box(0,0,r,.103,.086,.29,ARC);
                h.back();
            }
        }
    }

    private void jacks(double lift){
        // El pie cubre el apoyo diagonal de A y el patín de la cuna de B.
        // Al replegarse enrasan con el suelo, sin atravesar la falda.
        double k=min(1,lift/.66),shaft=lift-.34*k;
        for(int i=0;i<4;i++){
            radial(PI/4+i*QUARTER,0);
            h.box(0,.09*k,4.98,1,.18*k,1.90,IRON);
            h.box(0,.18*k+shaft*.5,4.92,.47,shaft,.44,AL);
            h.box(0,.18*k+shaft*.27,4.92,.71,shaft*.54,.66,TUNGSTEN);
            h.box(0,lift-.08*k,4.90,.87,.16*k,1.21,SAFETY);
            h.box(0,lift+.13*k,4.70,.81,.26*k,.32,IRON);
            h.box(0,lift-.08*k,5.52,.49,.07*k,.03,ICE);
            h.back();
        }
    }

    // Cada etapa tiene una cinta sobre el estante trasero, una horquilla telescópica
    // y una corona indexable. Compartir el reloj del carro y de la corona evita que
    // el cambio de coordenadas de taller a nave duplique o pierda una campana.
    private static final double PITCH=1.84, LIP=.85, BELL=.65;
    // El mismo índice elige la posición del carro y el casquillo receptor.
    // Se empiezan las tres coronas desde dentro, sin atravesar motores montados.
    private static final int[] SOCKETS={3,10,20};
    private static final double[] CIRCLE={.81,2.18,3.70};
    static int rings(){return CIRCLE.length;}
    static int outlets(int ring){return SOCKETS[ring];}
    static double distance(int ring){return CIRCLE[ring];}
    private int count(){return upper?3:33;}
    private double radius(int i){
        return upper?1.55:CIRCLE[i<3?0:i<13?1:2];
    }
    private double period(){return upper?24:30;}
    private double lock(){return upper?22:27.5;}
    // Diez segundos para elevar el tanque y 170 para las 33 colocaciones.
    // Normalizar cada fase a 30 unidades mantiene la sincronía con las pinzas.
    private double clock(){return upper?s-1140:(s-490)*(33*30./170);}
    private double lift(){
        // La última horquilla ha de estar fuera antes de bajar el casco.
        return upper?1.95*(ease((s-1140)/7)-ease((s-1214)/6))
                    :2.40*(ease((s-480)/10)-ease((s-662)/7));
    }

    void feed(){
        double t=clock(),cycle=period(),end=lock(),origin=upper?6:6.2;
        int next=max(0,min(count()-1,(int)floor((t-2)/cycle)));
        double time=t-cycle*next;
        // Los dos primeros segundos pertenecen todavía al retorno del carro anterior.
        double transfer=next>0?1-ease((time-2)/3):upper?3*(1-ease((time+5)/11)):0;
        double arrive=upper?17:20,start=next==0?6:5;
        double slide=ease((time-start)/(arrive-start))-ease((time-end-1.8)/(cycle-end+.2));
        double jack=ease((time-arrive)/(end-arrive))-ease((time-end-.18)/1.5);
        double x=origin+(radius(next)-origin)*slide;
        double up=(lift()-BELL-LIP)*jack;
        // En B la línea está al oeste de la mesa. El sentido de avance de
        // la cinta es el mismo en ambas bahías (de Z negativo a Z cero).
        double side=upper?-1:1;
        h.at(side*origin,0,0);
        conveyor(transfer,time<end||next+1<count());
        if(upper)h.turn(180);
        carriage(x-origin,up,time>=end&&time<end+1.8);
        h.back();
        // El almacén de A entrega una campana por paso. La parte de la cola
        // aún dentro del depósito no ocupa 60 bloques detrás de la máquina.
        for(int i=next;i<(upper?count():min(count(),next+5));i++){
            if(i==next&&time>=end)continue;
            // La pieza en tránsito sigue siendo la misma que estaba en el almacén.
            double front=i==next?x:origin;
            h.at(side*front,LIP+BELL+(i==next?up:0),-PITCH*(i-next+transfer));
            h.turn(upper?-90:90);
            bell(false);
            h.back();
        }
    }

    private void conveyor(double shift,boolean loaded){
        // A descansa en el pavimento de la plataforma. B se apoya un bloque
        // más abajo en el taller. El último apoyo se monta en el estante Z=-9.
        for(double z:new double[]{0,-4.5,-9}){
            double base=upper&&z!=-9?-1:0;
            for(int side=-1;side<=1;side+=2){
                double x=.67*side;
                h.box(x,base+.055,z,.38,.11,.61,DARK);
                h.box(x,(base+.48)/2,z,.25,.48-base,.37,IRON);
                h.box(x,.395,z,.27,.09,.4,RIM);
            }
            h.box(0,.485,z,1.77,.06,.56,TUNGSTEN);
        }
        h.box(0,.51,0,1.84,.04,1.82,IRON);
        h.box(0,.52,-5.52,1.53,.105,9.21,TUNGSTEN);
        if(!upper){
            // Boca del alimentador de Super Heavy. La siguiente unidad aparece
            // detrás del dintel y se hace visible al salir sobre la cinta.
            h.box(0,1.48,-9.82,1.84,1.57,.15,IRON);
            h.box(0,2.19,-8.97,1.86,.18,1.85,RIM);
            double open=ease((1-shift)/.19)*ease(shift/.105);
            h.box(0,1.44+1.34*open,-8.18,1.79,1.37,.08,TUNGSTEN);
            for(int sign=-1;sign<=1;sign+=2){
                h.box(sign*.838,1.47,-9,.16,1.59,1.73,IRON);
                h.box(sign*.838,1.48,-8.103,.16,1.35,.08,SAFETY);
            }
            h.box(0,2.19,-8.024,1.45,.08,.05,loaded?0x73ffd2:RIM);
        }
        for(int side=-1;side<=1;side+=2){
            double x=side*.64;
            h.box(x,.66,-5.52,.43,.19,9.20,IRON);
            h.box(x,.79,-5.52,.44,.12,9.20,RIM);
            h.box(side*.874,.695,-5.52,.05,.143,9.20,DARK);
            for(int i=0;i<5;i++){
                double z=-(i+1)*PITCH;
                h.box(side*.904,.696,z,.025,.09,1.36,SAFETY);
            }
            h.box(side*.65,.51,.922,.33,.034,.024,loaded?ICE:RIM);
        }
        // La cadena y sus travesaños avanzan un paso con cada entrega.
        for(int i=0;i<10;i++){
            double z=-(1.38+(i+(shift*2-floor(shift*2)))*.92);
            if(z<-10.07)continue;
            h.box(0,.642,z,.87,.137,.15,IRON);
        }
    }

    private void carriage(double dx,double up,boolean locked){
        // El extremo fijo se asienta en el travesaño. Las guías pasan por
        // encima de las presillas de la plataforma (cota máxima 0,50).
        for(int side=-1;side<=1;side+=2){
            h.box(.05,.592,side*.43,1.56,.124,.36,IRON);
            double len=max(0,-dx-.25);
            if(len>0)for(int j=0;j<4;j++){
                h.box(-.73-len*(j+.5)/4,.592+.009*j,side*.43,len/4,.124-.018*j,
                    .31-.042*j,j%2==0?AL:RIM);
            }
        }
        h.at(dx,0,0);
        if(!upper)h.pose.scale(.59f,1,.59f);
        h.box(0,.681,0,1.10,.054,1.32,TUNGSTEN);
        for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2){
            double x=i*.39,z=j*.43;
            h.box(x,.724+up*.5,z,.18,.032+up,.18,INOX);
            h.box(x,.72+up*.22,z,.26,.024+up*.44,.26,IRON);
        }
        h.box(0,.775+up,0,1.82,.070,1.82,IRON);
        h.box(0,.830+up,0,1.78,.040,1.78,SAFETY);
        for(int i=0;i<4;i++){
            h.turn(90);
            h.box(0,.772+up,.916,.75,.045,.015,locked?0x73ffd2:ICE);
            for(int sign=-1;sign<=1;sign+=2)
                h.box(sign*.733,.865+up,.83,.19,.11,.12,TUNGSTEN);
        }
        h.back();
    }

    private void engines(boolean thrust){
        if(!upper){boosterEngines(thrust);return;}
        double r=radius(0),t=clock();
        // Cara inferior del plato de apoyo en Y=.43, a ras de los acoples.
        double inside=r-.595,outside=r+.595;
        band(.43,outside,.4+.16*(4.39-outside)/3.77,outside,0,TAU,48,IRON,Skin.FLAT);
        band(.4+.16*(4.39-inside)/3.77,inside,.43,inside,0,TAU,48,RIM,Skin.FLAT);
        band(.43,inside,.43,outside,0,TAU,48,TUNGSTEN,Skin.FLAT);
        for(int i=0;i<count();i++){
            if(t<i*period()+lock())break;
            // Los módulos ya fijados giran solidariamente para dejar el
            // siguiente alojamiento frente a la misma boca de alimentación.
            double a=PI;
            for(int j=i;j<count();j++){
                double angle=j<count()-1?TAU/count():PI/3;
                a+=angle*ease((t-j*period()-lock()-1.8)/4.2);
            }
            radial(QUARTER-a,0);
            h.at(0,0,r);
            bell(thrust);
            h.back();
            h.back();
        }
    }

    private void boosterEngines(boolean powered){
        double t=clock();
        int seated=min(count(),max(0,(int)floor((t-lock())/period())+1));
        int first=0;
        for(int row=0;row<SOCKETS.length;row++){
            double r=CIRCLE[row],inside=r-.37,outside=r+.37;
            // La bancada es cónica. El espesor de cada anillo llega al perfil
            // de la bancada, con el mismo plano de fijación para las 33 bridas.
            band(.43,outside,.4+.16*(4.39-outside)/3.77,outside,0,TAU,48,IRON,Skin.FLAT);
            band(.43,inside,.43,outside,0,TAU,48,row==0?RIM:IRON,Skin.FLAT);
            band(row==0?.56:.4+.16*(4.39-inside)/3.77,inside,.43,inside,0,TAU,48,RIM,Skin.FLAT);
            if(row==0)band(.56,inside,.56,.62,0,TAU,48,TUNGSTEN,Skin.FLAT);
            int n=SOCKETS[row],on=min(n,max(0,seated-first));
            double pitch=TAU/n;
            // Solo gira la corona en la que trabaja la horquilla. El siguiente
            // alojamiento llega a +X cuando el carro ya se retiró hacia el este.
            double turn=on>0&&on<n?ease((t-(first+on-1)*period()-lock()-1.8)/4.2):0;
            for(int j=0;j<n;j++){
                double angle=(on-1-j+turn)*pitch;
                h.at(r*cos(angle),0,r*sin(angle));
                if(j<on)boosterBell(powered);
                else{
                    band(.43,.33,.381,.307,0,TAU,10,RIM,Skin.FLAT);
                    band(.381,.307,.381,0,0,TAU,10,TUNGSTEN,Skin.FLAT);
                }
                h.back();
            }
            first+=n;
        }
    }

    // Labio exterior de 0,506 m, menor que media cuerda de la corona exterior.
    // Las caras interiores y el difusor se ven desde el foso y durante el vuelo.
    private void boosterBell(boolean powered){
        int n=12;
        band(-BELL,.506,.297,.241,0,TAU,n,0x465562,Skin.FLAT);
        band(-BELL,.444,-BELL,.506,0,TAU,n,AL,Skin.FLAT);
        band(.184,.216,-BELL,.444,0,TAU,n,0x19232c,Skin.FLAT);
        band(.184,.216,.184,0,0,TAU,n,powered?ICE:TUNGSTEN,Skin.FLAT);
        band(-.324,.415,-.26,.408,0,TAU,n,RIM,Skin.FLAT);
        band(-.26,.408,-.249,.393,0,TAU,n,RIM,Skin.FLAT);
        band(.139,.284,.196,.287,0,TAU,n,BRASS,Skin.FLAT);
        band(.196,.287,.22,.262,0,TAU,n,IRON,Skin.FLAT);
        band(.269,.247,.269,.27,0,TAU,n,TUNGSTEN,Skin.FLAT);
        band(.269,.27,.367,.333,0,TAU,n,RIM,Skin.FLAT);
        band(.367,.333,.43,.333,0,TAU,n,TUNGSTEN,Skin.FLAT);
        if(powered){
            // Las bocas iluminadas alimentan la pluma común del lanzamiento.
            band(-.654,.44,-.654,0,0,TAU,n,ARC,Skin.FLAT);
            band(-.654,.44,-1.065,.312,0,TAU,n,ICE,Skin.FLAT);
        }
    }

    private void bell(boolean thrust){
        if(!upper){boosterBell(thrust);return;}
        // Ejes, diámetro, boca y disco de encendido coinciden con Plume.
        h.arc(-.65,1,.86,.47,0x354856,0,TAU,false);
        h.arc(-.65,.052,.87,.85,RIM,0,TAU,false);
        h.arc(-.64,.88,.79,.39,TUNGSTEN,0,TAU,false);
        h.arc(-.65,.006,.86,.79,IRON,0,TAU,false);
        h.arc(-.21,.09,.713,.676,0x748692,0,TAU,false);
        h.arc(.12,.08,.593,.56,BRASS,0,TAU,false);
        h.arc(.28,.15,.55,.52,DARK,0,TAU,false);
        // Tapa rebajada. El borde apoya en el plato a .43 sin caras coplanares.
        h.tube(.29,.116,.535,.523,DARK);
        if(thrust)h.tube(-.7,.09,.79,.79,ICE);
    }

    private void trunnions(double y,double p){
        if(p<=0)return;
        for(int i=0;i<2;i++){
            radial(i*PI,y);
            // Los brazos siguen recibiendo ambas etapas en las mismas orejetas.
            if(upper){
                // Cartela de la orejeta. El faldón sigue la chapa, también en
                // la cara caliente, sin ocultar el pasador de captura.
                int cover=i==1&&s>=1500?TILE:AL;
                double root=skinRadius(y+.45)-.14;
                h.box(0,0,(root+4.42)/2,1.16,.87,4.42-root,TUNGSTEN);
                double low=skinRadius(y-1.22)-.035,high=skinRadius(y+1.23)-.035;
                double edge=.133;
                band(-1.22,low,-.42,4.54,-edge,2*edge,4,cover,Skin.FLAT);
                band(.42,4.54,1.23,high,-edge,2*edge,4,cover,Skin.FLAT);
                for(int side=-1;side<=1;side+=2){
                    double x=side*sin(edge),z=cos(edge);
                    h.dot(x*low,-1.22,z*low,side,0,0,cover);
                    h.dot(x*4.54,-.42,z*4.54,side,0,0,cover);
                    h.dot(x*4.54,.42,z*4.54,side,0,0,cover);
                    h.dot(x*high,1.23,z*high,side,0,0,cover);
                }
            }
            h.box(0,0,4.51,1.22,.91,.28,IRON);
            h.box(0,0,4.67,1.12,.69,.15,RIM);
            h.box(0,0,4.65+.289*p,1.05,.4,.578*p,TUNGSTEN);
            h.box(0,0,4.65+.59*p,1.06,.42,.04,upper?IRON:SAFETY);
            if(upper)for(int side=-1;side<=1;side+=2)
                h.box(side*.386,0,4.65+.59*p+.022,.092,.265,.024,BRASS);
            h.back();
        }
    }

    private void ports(double a,double y,double installed){
        if(installed<=0)return;
        radial(a,y);
        double r=4.535+.33*(1-installed);
        band(-.82,r,.82,r,-.176,.352,4,IRON,Skin.FLAT);
        band(-.75,r+.023,.75,r+.023,-.159,.318,4,RIM,Skin.PANEL);
        for(int sign=-1;sign<=1;sign+=2){
            h.at(sign*.34,.04,r+.07);
            h.pitch(90);
            // Tres biseles y el fondo, sin tapas superpuestas dentro del acople.
            band(-.097,.237,.028,.237,0,TAU,8,DARK,Skin.FLAT);
            band(.028,.237,.062,.193,0,TAU,8,IRON,Skin.FLAT);
            band(.062,.193,.082,.117,0,TAU,8,sign<0?BRASS:0x639fba,Skin.FLAT);
            band(.082,.117,.049,0,0,TAU,8,TUNGSTEN,Skin.FLAT);
            h.back();
        }
        h.back();
    }

    private void booster(){
        ports(-.47,3.65,ease((s-514)/27));
        trunnions(22.1,ease((s-615)/32));
        for(int i=0;i<4;i++){
            double p=ease((s-490-39*i)/35);
            if(p<=0)continue;
            radial(PI/4+QUARTER*i,21.63+1.34*(1-p));
            h.at(0,0,1.12*(1-p));
            h.box(0,0,4.52,.59,2.94,.32,IRON);
            h.box(0,0,4.77,.39,2.68,.3,RIM);
            for(int j=0;j<5;j++)h.box(0,0,4.87+j*.42,.34,2.38,j==0||j==4?.14:.075,DARK);
            for(int j=0;j<7;j++)h.box(0,-1.17+.39*j,5.71,.395,.088,1.76,IRON);
            h.box(0,0,4.81,.48,.34,.38,SAFETY);
            h.back();
            h.back();
        }
    }

    // Cada aro viaja en las cuatro mordazas del puente. El puente se mantiene
    // a la altura del riel incluso cuando bajan los gatos de Super Heavy.
    private void adapterRig(double level,double height,double seated,double retract){
        double raised=lift();
        h.at(0,-raised,0);
        rig(level+raised,height,30+6*clip((s-seated)/retract),R);
        h.back();
    }
    // Las chapas del adaptador usan las mismas 48 caras que ambos cascos.
    // Las 16 secciones comparten cuatro cuadrantes de textura sin repetir
    // el patrón en cada nervio. Todo el revestimiento se queda en Super Heavy.
    private void adapterSkin(double base,double lo,double hi,int first,int sections){
        for(int i=first;i<first+sections;i++){
            double u=(i%4)*.25;
            int color=(i/4)%2==0?STEEL:0xdce5e9;
            band(base+lo,R,base+hi,R,i*PI/8,PI/8,3,color,Skin.METAL,u,u+.25,1-lo/4,1-hi/4);
        }
    }
    private void adapter(){
        if(s<640)return;
        double y=24+1.32*(1-ease((s-660)/31));
        if(s<660)y+=(57.5-25.32-lift())*(1-ease((s-640)/20));
        if(s<711)adapterRig(y,.27,691,20);
        // Una vez sellada, una sola chapa continua por cuadrante reemplaza
        // las tres franjas provisionales sin variar sus UV ni su diámetro.
        boolean sealed=s>=774;
        if(sealed){
            for(int i=0;i<4;i++)band(24,R,26,R,i*QUARTER,QUARTER,12,
                i%2==0?STEEL:0xdce5e9,Skin.METAL,1,1,.5);
        }else adapterSkin(y,0,.27,0,16);
        collar(y+.27,R,y+.27,4.14,AL);
        collar(y+.27,4.14,y,4.14,DARK);
        for(int i=0;i<16;i++){
            double p=ease((s-691-i*2.10)/12);
            if(p<=0)continue;
            if(!sealed)adapterSkin(y,.27,.27+1.40*p,i,1);
            radial((i+.5)*PI/8,y+.27);
            h.box(0,.70*p,4.32,.39,1.40*p,.28,TUNGSTEN);
            h.back();
        }
        if(s<713)return;
        double cap=25.67+2.61*(1-ease((s-735)/39))+29.22*(1-ease((s-713)/22));
        if(s<780)adapterRig(cap,.33,774,6);
        if(!sealed)adapterSkin(cap-1.67,1.67,2,0,16);
        collar(cap+.33,R,cap+.33,4.07,STEEL);
        collar(cap+.33,4.07,cap,4.07,DARK);
    }

    private void ship(){
        double p=ease((s-1150)/74);
        if(p>0){
            double bottom=7.5+.64*(1-p),end=bottom+6.71*p;
            band(bottom,4.546,end,4.546,-3*STEP,6*STEP,6,DARK,Skin.FLAT);
            for(int side=-1;side<=1;side+=2){
                double a=side<0?-3*STEP:0;
                band(bottom+.062*p,4.57,end-.062*p,4.57,a+.009,3*STEP-.018,3,INOX,Skin.PANEL);
                radial(side*.392,bottom);
                for(int i=1;i<4;i++)h.box(0,i*1.66*p,4.572,.166,.38*p,.19,IRON);
                h.back();
            }
            // Franjas de identificación celeste y blanca sobre las dos hojas de la bodega.
            for(int i=0;i<3;i++){
                double y=bottom+p*(2.28+i*.47);
                band(y,4.595,y+.47*p,4.595,-2*STEP,4*STEP,4,i==1?WHITE:0x449ccb,Skin.FLAT);
            }
            ports(.47,5.12,p);
        }
        trunnions(19,ease((s-1261)/37));
        for(int i=0;i<4;i++){
            double close=ease((s-1216-22*i)/32);
            if(close<=0)continue;
            int side=i%2==0?1:-1;
            boolean front=i>=2;
            radial(side*QUARTER,front?0:.57);
            h.at(0,.98*(1-close),1.13*(1-close));
            if(front){
                foreFlap(side);
                h.back();h.back();
                continue;
            }
            double length=5.88,reach=6.43,low=.53,high=3.93;
            for(int f=-1;f<=1;f+=2){
                double x=f*.15;
                boolean dark=f==side&&s>=1348;
                double u=dark?.5:0;
                int color=dark?TILE:STEEL;
                h.uv(x,0,4.43,f,0,0,color,u+.004,.496);
                h.uv(x,low,reach,f,0,0,color,u+.496,.496);
                h.uv(x,high,reach,f,0,0,color,u+.496,.004);
                h.uv(x,length,4.43,f,0,0,color,u+.004,.004);
            }
            finEdge(0,4.43,low,reach);
            finEdge(high,reach,length,4.43);
            h.box(0,(high+low)/2,reach,.31,high-low,.117,DARK);
            h.box(0,length/2,4.55,.44,length,.31,IRON);
            h.box(0,length*.21,4.72,.51,.42,.27,RIM);
            h.box(0,length*.74,4.72,.51,.42,.27,RIM);
            h.back();
            h.back();
        }
    }
    private void finEdge(double ya,double za,double yb,double zb){
        double length=hypot(zb-za,yb-ya);
        h.at(0,(ya+yb)/2,(za+zb)/2);
        h.pitch(-toDegrees(atan2(yb-ya,zb-za)));
        h.box(0,0,0,.319,.126,length,IRON);
        h.back();
    }

    // Las dos aletas de proa son trapezoides plegados sobre la curvatura de
    // la ojiva. La bisagra se monta sobre el perfil, no sobre el cilindro.
    private static final double[] FLAP_Y={16.43,16.67,17,18,18.49,19,20,20.96};
    private double flapTip(double y){
        if(y<=16.67)return skinRadius(16.43)+(5.91-skinRadius(16.43))*clip((y-16.43)/.24);
        return 5.91+(skinRadius(20.96)-5.91)*clip((y-18.49)/2.47);
    }
    private void foreFlap(int side){
        boolean shield=s>=1493;
        for(int j=1;j<FLAP_Y.length;j++){
            double y=FLAP_Y[j-1],end=FLAP_Y[j];
            double a=skinRadius(y),b=skinRadius(end),c=flapTip(y),d=flapTip(end);
            double v=.496-.492*(y-16.43)/4.53,w=.496-.492*(end-16.43)/4.53;
            for(int f=-1;f<=1;f+=2){
                boolean dark=f==side&&shield;
                int color=dark?TILE:INOX;
                double u=dark?.504:.004,x=f*.134;
                h.uv(x,y,a,f,0,0,color,u,v);
                h.uv(x,y,c,f,0,0,color,u+.492*(c-a)/3,v);
                h.uv(x,end,d,f,0,0,color,u+.492*(d-b)/3,w);
                h.uv(x,end,b,f,0,0,color,u,w);
            }
            // Bisel oscuro en el borde de ataque y eje empotrado en el casco.
            finEdge(y,c,end,d);
            h.at(0,(y+end)*.5,(a+b)*.5+.061);
            h.pitch(toDegrees(atan2(b-a,end-y)));
            h.box(0,0,0,.47,hypot(end-y,b-a)+.025,.365,TUNGSTEN);
            h.box(-side*.238,0,.09,.043,hypot(end-y,b-a),.079,RIM);
            h.back();
        }
        for(int j=0;j<3;j++){
            double y=16.92+1.37*j;
            h.at(0,y,skinRadius(y)+.061);
            h.pitch(toDegrees(atan2(skinRadius(y+.19)-skinRadius(y-.19),.38)));
            h.box(0,0,0,.54,.287,.442,IRON);
            h.box(-side*.27,0,.043,.035,.18,.275,RIM);
            h.box(-side*.293,0,.008,.021,.087,.08,j==0?BRASS:DARK);
            h.back();
        }
    }
    private void nose(double lift){
        for(int i=0;i<12;i++){
            double age=s-1140-13*i;
            if(age<0)continue;
            double a=i*PI/6,b=a+PI/12;
            double offset=1-ease(age/24);
            if(age<28){
                double rail=59.28-lift;
                double grip=22.03+offset*2.67;
                grip+=(rail-.82-grip)*ease((age-24)/4);
                double radius=skinRadius(22)+1.28*offset;
                h.box(radius*sin(b),rail,0,.46,.37,16,IRON);
                radial(b,0);
                h.box(0,rail-.29,radius,.67,.36,.56,SAFETY);
                h.box(0,(rail+grip)/2,radius,.07,rail-grip,.07,DARK);
                h.box(0,grip+.086,radius,.52,.18,.53,SAFETY);
                h.back();
            }
            h.at(1.28*offset*sin(b),offset*2.67,1.28*offset*cos(b));
            for(int j=PETAL;j<STATION.length-1;j++){
                double y=STATION[j],r=RADIUS[j],end=STATION[j+1],tip=RADIUS[j+1];
                boolean cap=j>=CAP;
                double v=cap?(24-y)/1.35:(STATION[CAP]-y)/1.65,w=cap?(24-end)/1.35:(STATION[CAP]-end)/1.65;
                int c=cap?TILE:i%2==0?INOX:0xe5edf0;
                band(y,r,end,tip,a,PI/6,4,c,cap?Skin.CERAMIC:Skin.METAL,cap?.20:.48,v,w);
                if(!cap)band(y,r+.019,end,tip+.019,a-.009,.018,1,RIM,Skin.FLAT);
            }
            if(age>=24&&age<33){
                double y=21+(age-24)*(23.985-21)/9,r=skinRadius(y);
                radial(a,y+.036);
                h.box(0,.11,r+.11,.23,.31,.37,BRASS);
                sparks(age,i,r+.08);
                h.back();
            }
            h.back();
        }
        if(s>=1307){
            double cap=23.985+1.8*(1-ease((s-1307)/10));
            if(s<1320){
                double rail=59.28-lift,grip=cap+.066+(rail-cap-.92)*ease((s-1317)/3);
                h.box(0,rail,0,.46,.37,16,IRON);
                h.box(0,(rail+grip)/2,0,.063,rail-grip,.063,DARK);
                h.box(0,grip+.045,0,.294,.206,.294,SAFETY);
            }
            double r=RADIUS[RADIUS.length-1];
            band(cap-.022,r+.04,cap,r,0,TAU,48,TILE,Skin.FLAT);
            band(cap,r,cap+.015,0,0,TAU,48,TILE,Skin.FLAT);
        }
    }

    // Canto de las losetas del morro. El espesor cierra sobre la chapa y
    // también la pequeña cornisa que forma cada hilada en el costado.
    private void shoulder(int row,boolean left,double p,double bottom,double top){
        int n=row-3;
        double ext=n*STEP*p,angle=left?QUARTER-ext:3*QUARTER;
        double y=STATION[row],end=STATION[row+1];
        int count=max(1,(int)ceil(n*p));
        band(y,bottom,end,top,angle,ext,count,TILE,Skin.CERAMIC,n*p/6,1-(y-20)/4,1-(end-20)/4);
        double outer=left?angle:angle+ext;
        band(y,RADIUS[row],y,bottom,left?outer:outer-STEP*p,STEP*p,1,TUNGSTEN,Skin.FLAT);
        radial(outer,0);
        int side=left?-1:1;
        h.dot(0,y,RADIUS[row],side,0,0,TUNGSTEN);
        h.dot(0,y,bottom,side,0,0,TUNGSTEN);
        h.dot(0,end,top,side,0,0,TUNGSTEN);
        h.dot(0,end,RADIUS[row+1],side,0,0,TUNGSTEN);
        h.back();
    }

    // Doce módulos de protección. Cada uno cubre un cuarto de circunferencia,
    // desde la falda al morro, conservando las baldosas pequeñas del atlas.
    private void shield(){
        if(s<=1320)return;
        for(int i=0;i<12;i++){
            double p=clip((s-1320-20*i)/20);
            if(p<=0)return;
            double a=QUARTER*(1+i%2),y=(i/2)*4;
            for(int j=0;j<2;j++){
                double fraction=clip(p*2-j);
                if(fraction<=0)continue;
                double start=a+j*PI/4,span=fraction*PI/4;
                int segments=max(1,(int)ceil(fraction*6));
                if(i<8){
                    band(y,4.603,y+4,4.603,start,span,segments,TILE,Skin.CERAMIC,fraction,1,0);
                    // Cierra el canto inferior del escudo hasta el diámetro del adaptador.
                    if(i<2)band(0,R,0,4.603,start,span,segments,TILE,Skin.FLAT);
                    continue;
                }
                int lo=i<10?0:4,hi=i<10?4:CAP;
                for(int k=lo;k<hi;k++){
                    double y0=STATION[k],y1=STATION[k+1];
                    double lower=RADIUS[k]+.103,upper=RADIUS[k+1]+(k+1==CAP?0:.103);
                    band(y0,lower,y1,upper,start,span,segments,TILE,Skin.CERAMIC,fraction,
                         1-(y0-y)/4,1-(y1-y)/4);
                    // Tres hiladas de losetas envuelven progresivamente los hombros.
                    if(k>=4&&(i%2==0?j==0:j==1))shoulder(k,i%2==0,fraction,lower,upper);
                }
            }
            if(p<1){
                // La guía es vertical, el rodillo avanza hasta la curvatura de la proa.
                double angle=a+p*QUARTER,rail=59.28-y;
                double active=.24+((i<10?4:STATION[CAP]-y)-.48)*(.5-.5*cos(p*PI*12));
                double head=skinRadius(y+active)+.32,guide=5.43;
                h.box(guide*sin(angle),59.28,0,.46,.37,16,IRON);
                radial(angle,y);
                h.box(0,(rail+4)*.5,guide,.08,rail-4,.08,DARK);
                h.box(0,rail-.26,guide,.62,.32,.56,SAFETY);
                h.box(0,2,guide,.34,4,.29,IRON);
                h.box(0,active,(guide+head)*.5,.174,.18,guide-head,AL);
                h.box(0,active,guide,.47,.44,.36,DARK);
                h.box(0,active,guide+.197,.34,.071,.038,ICE);
                h.at(0,active,head);
                h.pitch(toDegrees(atan2(skinRadius(y+active+.15)-skinRadius(y+active-.15),.3)));
                h.box(0,0,0,.62,.5,.34,SAFETY);
                h.box(0,0,-.18,.55,.224,.11,TUNGSTEN);
                h.back();h.back();
                return;
            }
        }
    }
}
