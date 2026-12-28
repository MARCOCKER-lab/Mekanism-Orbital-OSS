package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

import static ar.orbital.Hull.*;
import static java.lang.Math.*;

/** Brazo de dos tramos. El estado se interpola con el reloj de la estación, sin entidades de adorno. */
final class YardVisual {
    private static final int INK=0x192630, TRIM=0x64717a, RIM=0xc0854e;
    private static final int READY=EMISSIVE|0x7cffe0, WAIT=EMISSIVE|0xffc46b;
    private YardVisual(){}

    static void fairing(Hull h, Machine m){
        String cargo=m.countdown>0||m.flight>0?m.mission:m.state.getString("yardCargo");
        // Los ensayos del taller también pueden adelantar una orden de carga en el controlador.
        if(cargo.isEmpty()&&m.work>0)cargo=m.mission;
        switch(cargo){
            case "repetidor","termica","espia","l01","telescopio","pulso_ficticio" ->
                YardVisualPayload.draw(h,cargo,m.state.getInt("yardSerial"),0);
            case "" -> {
                // Una bandeja sin instrumento cuando todavía no hay carga en la máquina.
                h.tube(.006,.105,1.429,1.429,INK);
                h.tube(.111,.162,1.38,1.092,TRIM);
                h.tube(.273,.091,.969,.969,INK);
                for(int i=0;i<4;i++){
                    h.at(0,0,0);h.turn(90*i);
                    h.box(.922,.405,0,.127,.241,.267,AL);
                    h.box(.922,.512,0,.135,.062,.275,SAFETY);
                    h.back();
                }
            }
            default -> FalconHull.payload(h);
        }
    }

    static void free(Hull h,Craft craft,float partial){
        int serial=craft.getEntityData().get(Craft.LATERAL).intValue();
        String service=craft.type().substring(4);
        if(!service.equals("repetidor")&&!service.equals("termica")&&!service.equals("espia"))serial=-1;
        if(serial==0)return; // La entidad lógica del servicio espera en reserva mientras está en el brazo.
        YardVisualPayload.draw(h,service,serial,clip((craft.getEntityData().get(Craft.TIME)+partial)/160d));
    }

    static void render(Hull h,Machine m,float partial){
        if(m.state.contains("yardPlot"))YardVisualChart.render(h,m,partial);
        if(!m.state.contains("yardView"))return;
        CompoundTag view=m.state.getCompound("yardView");
        BlockPos arm=BlockPos.of(view.getLong("arm"));
        var level=m.getLevel();
        if(level==null||!level.hasChunkAt(arm)||!level.getBlockState(arm).is(Orbital.block("grua")))return;
        for(int k=1;k<=3;k++){
            var anchor=arm.west(k);
            if(!level.hasChunkAt(anchor)||!level.getBlockState(anchor).is(Orbital.block("bastidor")))return;
        }
        BlockPos o=arm.subtract(m.getBlockPos());
        h.at(o.getX()+.5,o.getY(),o.getZ()+.5);
        double time=level.getGameTime()+partial;
        long start=view.getLong("start"),end=view.getLong("end");
        double p=end>start?clip((time-start)/(end-start)):1;
        String phase=view.getString("phase"),service=view.getString("service");
        if(phase.equals("refit")&&p>=.5&&view.contains("target"))service=view.getString("target");
        draw(h,phase,service,view.getInt("id"),p,
            view.getInt("pins"),view.getBoolean("instrument"),time,BlockPos.of(view.getLong("track")));
        h.back();
    }
    private static double step(double t,double a,double b){return ease((t-a)/(b-a));}

    static void draw(Hull h,String phase,String service,int serial,double p,int pins,boolean instrument,
                     double time,BlockPos track){
        boolean reach=phase.equals("reach"),eva=phase.equals("eva"),fold=phase.equals("fold");
        boolean refit=phase.equals("refit"),release=phase.equals("release");
        boolean riding=reach||eva||fold||release||refit||phase.equals("dock");
        double extended=reach?step(p,0,.68):eva?1:fold?1-step(p,.56,1):
            release?step(p,0,.28)-step(p,.64,1):0;
        double latch=reach?step(p,.90,1):release?1-step(p,.30,.41):riding?1:0;
        double deployment=fold?1-step(p,0,.61):release?step(p,.30,.69):reach||eva?1:0;
        double free=reach?1-step(p,0,.90):release?step(p,.41,1):0;
        boolean pulse=(eva||refit||reach||release)&&sin(time*.192)>.12;
        int lamp=pulse?WAIT:READY;
        // Los puntos de trabajo aparecen sobre las caras de los bloques que se pueden accionar.
        for(int n=1;n<=3;n++){
            boolean sensor=n==2;
            boolean fixed=sensor?instrument:(pins&(n==1?1:2))!=0;
            boolean pending=sensor?!fixed:eva&&!fixed;
            int color=fixed?READY:pending?sin(time*.19)>.18?WAIT:SAFETY:TRIM;
            h.box(-n,1.014,0,.746,.051,.729,INK);
            h.box(-n,1.048,0,.609,.038,.57,TRIM);
            if(sensor&&instrument){
                h.box(-n,1.141,0,.449,.16,.341,WHITE);
                h.box(-n,1.234,0,.35,.07,.328,DARK);
                h.box(-n,1.277,0,.246,.036,.191,GLASS);
            }else{
                h.box(-n,1.082,0,.44,.034,.406,DARK);
                if(fixed)h.box(-n,1.133,0,.264,.124,.252,RIM);
                else if(pending){
                    h.box(-n,1.103,0,.239,.014,.062,WAIT);
                    h.box(-n,1.104,0,.062,.017,.239,WAIT);
                }
            }
            for(int k=-1;k<=1;k+=2){
                h.box(-n,1.054,.327*k,.55,.037,.044,color);
                h.box(-n,.918,.501*k,.414,.068,.02,color);
            }
        }
        double x=2.24+3.38*extended,y=1.59+1.72*extended;
        // El codo gira hacia el norte y mantiene fijos ambos largos y la orientación del collar.
        double elbow=-sqrt(max(0,3.46*3.46-(x*x+(y-1.59)*(y-1.59))*.25));
        h.tube(1,.195,.467,.401,INK);
        h.tube(1.195,.079,.394,.394,RIM);
        joint(h,0,1.59,0,lamp);
        joint(h,x*.5,(y+1.59)*.5,elbow,lamp);
        joint(h,x,y,0,lamp);
        boom(h,0,1.59,0,x*.5,(y-1.59)*.5,elbow);
        boom(h,x*.5,(y+1.59)*.5,elbow,x*.5,(y-1.59)*.5,-elbow);
        h.at(x,y,0);
        h.tube(.295,.14,.284,.44,TRIM);
        h.tube(.435,.105,.61,.61,INK);
        h.tube(.54,.073,.511,.514,lamp);
        for(int n=0;n<4;n++){
            h.at(0,0,0);h.turn(n*90);
            h.box(1.02,.386,0,1.254,.144,.191,TRIM);
            h.box(1.506+.155*(1-latch),.572,0,.142,.458,.233,DARK);
            h.box(1.457+.155*(1-latch),.775,0,.201,.097,.244,RIM);
            h.box(1.581+.155*(1-latch),.569,0,.025,.123,.153,lamp);
            h.back();
        }
        h.back();
        if(!riding||serial<=0)return;
        // La salida invierte el recorrido. El casco descansa en la cuna antes de cerrar la pinza.
        approach(h,track,x,y+.61,free);
        YardVisualPayload.draw(h,service,serial,deployment);
        if(refit)tool(h,p,lamp);
        h.back();
    }

    // La camisa se extiende, cierra el diafragma durante el intercambio y se repliega.
    // El carro corre sobre la corona del adaptador, por encima de las mordazas.
    private static void tool(Hull h,double p,int lamp){
        double rise=step(p,0,.34)-step(p,.66,1);
        double closed=step(p,.34,.45)-step(p,.55,.66);
        double height=.028+.816*rise;
        h.tube(.226,.064,1.433,1.433,TRIM);
        h.tube(1.936,.032,.516,.516,INK);
        h.arc(1.968,height,.509,.509,TRIM,0,TAU,false);
        h.arc(1.968+height,.051,.533,.533,SAFETY,0,TAU,false);
        h.arc(2.019+height,.026,.533,.505*(1-closed),INK,0,TAU,false);
        h.at(0,0,0);h.turn(360*p*3);
        h.box(1.478,.331,0,.201,.188,.192,SAFETY);
        h.box(1.478,1.187,0,.104,1.599,.125,TRIM);
        h.box(1.478,1.831+height*.5,0,.139,height+.298,.161,WHITE);
        h.box(1.044,1.989+height,0,.981,.114,.147,INK);
        h.box(.558,1.989+height,0,.058,.066,.157,lamp);
        h.back();
    }

    // La manta del eje x=32 termina en 37 y la del eje x=48 comienza en 43.
    // Girar las alas sobre Z antes de cruzar los cinco bloques libres del centro.
    // El brazo está en x=32. Tanto al entrar como al salir el giro se hace debajo
    // de la manta y el cambio de altura exclusivamente en el hueco de x=40.
    static void approach(Hull h,BlockPos track,double x,double y,double free){
        double align=step(free,0,.17),cross=step(free,.17,.46),out=step(free,.46,1);
        double east=x+(8-x)*align+(track.getX()-8)*out;
        double altitude=y+(5-y)*align+13*cross+(track.getY()-18)*out+42*out*(1-out);
        h.at(east,altitude,track.getZ()*out);
        h.turn(90*(align-out));
    }

    private static void joint(Hull h,double x,double y,double z,int lamp){
        h.at(x,y,z);
        h.tube(-.358,.108,.304,.352,TRIM);
        h.tube(-.25,.51,.358,.358,INK);
        h.tube(.26,.068,.34,.34,WHITE);
        h.tube(.328,.04,.246,.241,TRIM);
        h.tube(.368,.019,.152,.15,lamp);
        h.back();
    }

    private static void boom(Hull h,double x,double y,double z,double dx,double dy,double dz){
        h.at(x,y,z);
        h.turn(toDegrees(atan2(dx,dz)));h.pitch(-toDegrees(atan2(dy,hypot(dx,dz))));
        double length=sqrt(dx*dx+dy*dy+dz*dz),mid=length*.5;
        h.box(0,0,mid,.351,.342,length-.437,TRIM);
        h.box(0,0,mid,.408,.401,length-1.021,WHITE);
        h.box(0,-.139,mid,.443,.043,length-1.078,DARK);
        for(int k=-1;k<=1;k+=2){
            h.box(0,0,mid+k*(mid-.537),.437,.429,.156,INK);
            h.box(0,0,mid+k*(mid-.68),.42,.418,.084,RIM);
            h.box(.214*k,.05,mid,.033,.142,.529,DARK);
            h.box(.237*k,.05,mid,.018,.045,.355,READY);
        }
        h.back();
    }
}
