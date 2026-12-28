package ar.orbital;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Indicador de cabina. La trayectoria y las lecturas se calculan en el servidor. */
@Mod.EventBusSubscriber(modid=Orbital.MOD,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class CabinHud {
    private CabinHud(){}
    private static final int MINT=0xff79f3c6, AMBER=0xffffc27a, WHITE=0xfff3fbfa, PALE=0xffb6cfcf;
    // Portico y RecoveryAudio usan el reloj de vuelo de la torre, que arranca la vuelta en 1800.
    private static final int BRAKE=1920-1800, CAPTURE=2200-1800, PAD=2320-1800;

    private record Reading(String route,String phase,String left,String first,String right,String second,
                           String next,String eta,int elapsed,int total,boolean pause,String reference,String value){
        Reading(String route,String phase,String left,String first,String right,String second,
                String next,String eta,int elapsed,int total,boolean pause){
            this(route,phase,left,first,right,second,next,eta,elapsed,total,pause,"","");
        }
    }
    private static String clock(int seconds){
        return seconds/60+":"+(seconds%60<10?"0":"")+seconds%60;
    }
    private static String until(int ticks){
        return clock((Math.max(0,ticks)+19)/20);
    }
    private static String decimal(float value,int scale){
        int scaled=Math.round(value*scale),fraction=scaled%scale;
        return scaled/scale+","+(scale==100&&fraction<10?"0":"")+fraction;
    }
    private static String metres(float range){
        return range<0?"—":decimal(range,range<10?100:10)+" m";
    }
    private static Reading boarding(String route,boolean returning,int age){
        if(returning){
            // El paso desde la escotilla no descuenta tiempo de la cuenta de salida.
            int untilSeat=-age-DragonBoarding.COUNTDOWN;
            if(untilSeat>0)return new Reading(route,"EMBARQUE","Al asiento",until(untilSeat),"Puerto","ISS",
                "","",DragonBoarding.TRANSIT-untilSeat,DragonBoarding.TRANSIT,false);
            int seconds=(-age+19)/20;
            return new Reading(route,"A BORDO","Desacople","T−"+seconds+" s","Contacto",
                until(DragonReturn.ORBIT_END-age+DragonReturn.TOUCH),"","",
                DragonBoarding.COUNTDOWN+age,DragonBoarding.COUNTDOWN,seconds<=3);
        }
        String phase,next;
        int tick;
        if(age< -530){phase="ACCESO";next="Ascensor";tick=-530;}
        else if(age< -415){phase="ASCENSOR";next="Pasarela";tick=-415;}
        else if(age< -335){phase="PASARELA";next="Sala blanca";tick=-335;}
        else if(age< -305){phase="EMBARQUE";next="Cabina";tick=-305;}
        else if(age< -205){phase="BUTACAS";next="Cierre";tick=-205;}
        else if(age< -120){phase="BRAZO";next="Brazo libre";tick=-120;}
        else{phase="LISTA";next="Encendido";tick=0;}
        return new Reading(route,phase,"Cuenta","T−"+until(-age),"Cabina",age< -205?"Abierta":"Sellada",
            next,until(tick-age),600+age,600,false);
    }
    private static Reading undock(String route,int age){
        String phase,next;
        int tick;
        if(age<DragonReturn.UNDOCK){phase="DESACOPLE";next="Salida libre";tick=DragonReturn.UNDOCK;}
        else if(age<DragonReturn.TRUNK){phase="RETIRADA";next="Soltar tronco";tick=DragonReturn.TRUNK;}
        else if(age<DragonReturn.BURN){phase="SEPARACIÓN";next="Frenado";tick=DragonReturn.BURN;}
        else if(age<DragonReturn.BURN_END){phase="FRENADO";next="Fin de impulso";tick=DragonReturn.BURN_END;}
        else if(age<DragonReturn.CONE){phase="EN RUTA";next="Cubierta";tick=DragonReturn.CONE;}
        else if(age<DragonReturn.CONE+44){phase="CUBIERTA";next="Cono cerrado";tick=DragonReturn.CONE+44;}
        else{phase="EN RUTA";next="Reentrada";tick=DragonReturn.ORBIT_END;}
        return new Reading(route,phase,"En vuelo",clock(age/20),"Contacto",until(DragonReturn.ORBIT_END-age+DragonReturn.TOUCH),
            next,until(tick-age),age,DragonReturn.ORBIT_END,false);
    }
    private static Reading descent(String route,int age,String metres,String speed,boolean water){
        String phase,next;
        int tick;
        if(age<DragonReturn.DROGUES){phase="REENTRADA";next="Estabilizadores";tick=DragonReturn.DROGUES;}
        else if(age<DragonReturn.MAINS){phase="2 AUXILIARES";next="4 principales";tick=DragonReturn.MAINS;}
        else if(age<DragonReturn.TOUCH){phase="4 PRINCIPALES";next=water?"Amerizaje":"Aterrizaje";tick=DragonReturn.TOUCH;}
        else{phase=water?"AMERIZAJE":"EN TIERRA";next="Desembarco";tick=DragonReturn.END;}
        return new Reading(route,phase,water?"Alt. agua":"Alt. suelo",metres,"Descenso",speed,
            next,until(tick-age),age,DragonReturn.END,age<DragonReturn.DROGUES);
    }
    private static Reading starship(String route,int age){
        // Sólo la subida desde la plataforma está en metros. La órbita usa
        // otra escala y conserva el mismo reloj de misión para ambos asientos.
        int end=StarshipFlight.END;
        if(age<StarshipFlight.EARTH_END){
            boolean ignition=age<60;
            int tick=ignition?60:StarshipFlight.EARTH_END;
            double height=StarshipFlight.rise(age);
            float speed=(float)((height-StarshipFlight.rise(age-1))*20);
            return new Reading(route,ignition?"ENCENDIDO":"ASCENSO","Alt. base",metres((float)height),
                "Vel. vertical",decimal(speed,10)+" m/s",ignition?"Despegue":"Órbita terrestre",
                until(tick-age),age,end,false,"Super Heavy","Acoplado");
        }
        String phase,next,stage,state;
        int tick;
        if(age<StarshipFlight.SPLIT){
            boolean burn=age<StarshipFlight.BOOST_END;
            phase="EN ÓRBITA";next=burn?"Corte de motores":"Separación";
            tick=burn?StarshipFlight.BOOST_END:StarshipFlight.SPLIT;
            stage="Super Heavy";state=burn?"Acoplado":"Sin empuje";
        }else if(age<StarshipFlight.IGNITION){
            phase="SEPARACIÓN";next="Encendido";tick=StarshipFlight.IGNITION;
            stage="Super Heavy";state="Separado";
        }else{
            boolean burn=age<StarshipFlight.THRUST_END;
            phase=burn?"TRANSFERENCIA":"TRÁNSITO";next=burn?"Corte de motores":"Frenado lunar";
            tick=burn?StarshipFlight.THRUST_END:end;
            stage="Starship";state=burn?"Con empuje":"Por inercia";
        }
        return new Reading(route,phase,"En vuelo",clock(age/20),"Alunizaje",until(end+LunarDescent.TOUCH-age),
            next,until(tick-age),age,end,false,stage,state);
    }
    private static Reading lunarAscent(String route,int age,int total){
        if(age<LunarAscent.IGNITION){
            boolean lift=age<92,entry=age<LunarAscent.ENTER;
            return new Reading(route,lift?"ELEVADOR":entry?"EMBARQUE":"CIERRE",
                lift?"Elevador":"Compuerta",lift?(age<20?"Abordaje":"Subiendo"):entry?"Abierta":"Cerrando",
                "Despegue",until(LunarAscent.LIFTOFF-age),lift?"Entrada a cabina":entry?"Cierre":"Encendido",
                until((lift?92:entry?LunarAscent.ENTER:LunarAscent.IGNITION)-age),age,total,false);
        }
        String phase,next,engines;
        int tick;
        if(age<LunarAscent.LIFTOFF){phase="ENCENDIDO";engines="Gas · arranque";next="Despegue";tick=LunarAscent.LIFTOFF;}
        else if(age<200){phase="ASCENSO";engines="Gas · arranque";next="Empuje pleno";tick=200;}
        else if(age<600){phase="IMPULSO";engines="Motor y gas";next="Fin de ajustes";tick=600;}
        else if(age<1150){phase="ASCENSO";engines="Principales";next="Fin de impulso";tick=1150;}
        else return new Reading(route,"TRÁNSITO","En vuelo",clock(age/20),"Captura",until(total+CAPTURE-age),
            "Reentrada",until(total-age),age,total,false,"Motores","Apagados");
        double height=LunarAscent.rise(age);
        float speed=(float)((height-LunarAscent.rise(age-1))*20);
        return new Reading(route,phase,"Alt. lunar",metres((float)height),"Vel. vertical",decimal(speed,10)+" m/s",
            next,until(tick-age),age,total,false,"Propulsión",engines);
    }
    private static Reading departure(String type,String route,int age,int total,boolean moon,boolean earth){
        boolean port=type.equals("orbita_down")||type.equals("lander_down");
        String event=moon?"Contacto":"Captura";
        int target=total+(moon?LunarDescent.TOUCH:earth?CAPTURE:Craft.nextTick(6));
        if(age<0){
            boolean access=age< -360,vent=age>= -140;
            String phase=access?"ACCESO":vent?"VENTEO":"EN CABINA";
            return new Reading(route,phase,"Cuenta","T−"+until(-age),event,until(target-age),
                access?"Embarque":vent?"Encendido":"Venteo",until((access?-360:vent?0:-140)-age),600+age,600,false);
        }
        String phase,next;
        int tick;
        if(age<60){phase=port?"DESACOPLE":"ENCENDIDO";next=port?"Retirada":"Ascenso";tick=60;}
        else if(age<540){phase=port?"RETIRADA":"ASCENSO";next="Tránsito";tick=540;}
        else{phase="TRÁNSITO";next=moon?"Frenado lunar":earth?"Reentrada":"Aproximación";tick=total;}
        return new Reading(route,phase,"En vuelo",clock(age/20),event,until(target-age),
            next,until(tick-age),age,total,false);
    }
    private static Reading landing(String route,int age,int total,boolean moon,String altitude,String speed,float lateral){
        String phase,next;
        int tick;
        if(moon){
            if(age<LunarDescent.APPROACH){phase="FRENADO";next="Aproximación";tick=LunarDescent.APPROACH;}
            else if(age<LunarDescent.VERTICAL){phase="APROXIMACIÓN";next="Bajada vertical";tick=LunarDescent.VERTICAL;}
            else if(age<LunarDescent.TOUCH){phase="VERTICAL";next="Contacto";tick=LunarDescent.TOUCH;}
            else{phase="CONTACTO";next="Desembarco";tick=total;}
        }else{
            if(age<BRAKE){phase="REENTRADA";next="Frenado";tick=BRAKE;}
            else if(age<CAPTURE){phase="FRENADO";next="Captura";tick=CAPTURE;}
            else if(age<PAD){phase="CAPTURA";next="Apoyo en base";tick=PAD;}
            else{phase="EN BASE";next="Desembarco";tick=total;}
        }
        // Tras el corte, la torre aún baja la nave. Conservar su velocidad medida.
        boolean cut=age>=(moon?LunarDescent.TOUCH:CAPTURE);
        return new Reading(route,phase,moon?"Alt. sitio":"Alt. base",altitude,"Descenso",speed,
            next,until(tick-age),age,total,false,cut?"Motores":moon?"Al eje del sitio":"Al eje de la torre",
            cut?"Apagados":metres(lateral));
    }
    private static Reading read(String type,int mode,int age,float range,float rate,float lateral,boolean water,boolean ascent){
        String route=switch(type){
            case "dragon_up" -> "Dragon · ISS";
            case "dragon_down" -> "Dragon · Tierra";
            case "luna_down" -> "Starship · Luna";
            case "luna_up","orbita_down" -> "Starship · Tierra";
            case "orbita_up" -> "Starship · ISS";
            case "ship_out" -> "Starship · Órbita lunar";
            case "ship_back" -> "Starship · ISS";
            case "lander_up" -> "Cápsula · Starship";
            default -> "Cápsula · Luna";
        };
        boolean moon=type.equals("luna_down")||type.equals("lander_down");
        boolean earth=type.equals("luna_up")||type.equals("orbita_down");
        int total=Craft.duration(type,mode!=Craft.DEPARTURE);
        if(mode==Craft.DEPARTURE){
            if(age<0&&type.startsWith("dragon_"))return boarding(route,type.equals("dragon_down"),age);
            if(type.equals("dragon_down"))return undock(route,age);
            if(type.equals("luna_down")&&age>=0)return starship(route,age);
            if(ascent&&age>=0)return lunarAscent(route,age,total);
            if((type.equals("luna_up")||type.equals("lander_up"))&&age>=0&&age<60){
                boolean prepare=age<44;
                return new Reading(route,prepare?"PREPARACIÓN":"ENCENDIDO",earth?"Elevador":"Cabina",
                    earth?(prepare?"Subiendo":"Cerrado"):"Sellada",
                    "Captura",until(total-age+(earth?CAPTURE:Craft.nextTick(6))),
                    prepare?"Encendido":"Despegue",until((prepare?44:60)-age),age,total,false);
            }
            if(moon||earth||type.equals("orbita_up")||type.equals("lander_up"))return departure(type,route,age,total,moon,earth);
            String phase=age<60?"INICIO":age<540?"ASCENSO":"EN RUTA";
            String next=age<60?"Ascenso":age<540?"Tránsito":type.endsWith("_down")?"Descenso":"Aproximación";
            int tick=age<60?60:age<540?540:total;
            return new Reading(route,phase,"En vuelo",clock(age/20),"Llegada",until(total-age+Craft.duration(type,true)),
                next,until(tick-age),age,total,false);
        }
        String metres=metres(range);
        String speed=decimal(rate,100)+" m/s";
        if(mode==Craft.DESCENT){
            if(type.equals("dragon_down"))return descent(route,age,metres,speed,water);
            if(moon||earth)return landing(route,age,total,moon,metres,speed,lateral);
            return new Reading(route,"AUTO","Alt. suelo",metres,"Descenso",speed,"Aterrizaje",until(total-age),age,total,false);
        }
        int leg=Craft.dockLeg(age);
        boolean pause=leg==1||leg==3||leg==5;
        String phase=pause?"ESPERA":leg==7?"CAPTURA":leg==8?"PRESIÓN":"AUTO";
        String next=switch(leg){
            case 0,2,4 -> "Espera a "+Craft.nextRange(leg)+" m";
            case 1,3 -> "Avance a "+Craft.nextRange(leg+1)+" m";
            case 5 -> "Avance final";
            case 6 -> "Contacto suave";
            case 7 -> "Cierre y presión";
            default -> "Desembarco";
        };
        return new Reading(route,phase,"Al puerto",metres,"Cierre",speed,next,
            until(Craft.nextTick(leg)-age),age,total,pause);
    }

    @SubscribeEvent public static void render(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.options.hideGui||mc.options.renderDebug||mc.screen!=null||mc.player.isScoping()
            ||!(mc.player.getVehicle() instanceof Craft c)||!c.sealed())return;
        var data=c.getEntityData();int mode=data.get(Craft.NAV);
        if(mode==Craft.BLOCKED)return; // El motivo de la espera se muestra en la barra de acción.
        String type=c.type();
        boolean water=mode==Craft.DESCENT&&type.equals("dragon_down")&&DragonReturn.water(c);
        int age=data.get(Craft.TIME);
        boolean canCancel=type.equals("dragon_down")&&mode==Craft.DEPARTURE&&age<0;
        var row=read(type,mode,age,data.get(Craft.RANGE),data.get(Craft.RATE),data.get(Craft.LATERAL),water,
            LunarAscent.active(c));
        boolean docking=type.equals("dragon_up")&&mode==Craft.APPROACH;
        int trim=data.get(Craft.DRAGON_TRIM);
        if(docking&&DragonAssist.stage(trim)==DragonAssist.FLYING){
            row=new Reading(row.route,DragonAssistHud.text("align"),row.left,row.first,row.right,row.second,
                DragonAssistHud.text("check"),until(DragonAssist.GATE-age),age-DragonAssist.START,
                DragonAssist.GATE-DragonAssist.START,!DragonAssist.aligned(DragonAssist.x(trim),DragonAssist.y(trim)));
        }else if(docking&&DragonAssist.stage(trim)==DragonAssist.BACK){
            int left=DragonAssist.retreatLeft(trim);
            row=new Reading(row.route,DragonAssistHud.text("off"),row.left,row.first,DragonAssistHud.text("back"),
                until(left),DragonAssistHud.text("retry"),DragonAssistHud.text("count",until(left+40)),120-left,120,true);
        }
        var g=event.getGuiGraphics();var font=mc.font;
        boolean detail=!row.reference.isEmpty();
        // El desacople se ve por fuera. Sugerir la tecla configurada sin
        // secuestrar la cámara del pasajero ni mandar mensajes al chat.
        var key=mc.options.keyTogglePerspective;
        boolean suggest=type.equals("luna_down")&&mode==Craft.DEPARTURE
            &&age>=StarshipFlight.SPLIT-160&&age<StarshipFlight.IGNITION
            &&mc.options.getCameraType().isFirstPerson()&&!key.isUnbound();
        String cameraKey=suggest?key.getTranslatedKeyMessage().getString():"";
        int h=(detail?68:56)+(suggest?12:0),accent=row.pause?AMBER:MINT;
        String next=row.next,eta="en "+row.eta;
        if(canCancel){
            var sneak=mc.options.keyShift;
            next=sneak.isUnbound()?"Asigná Agacharse":sneak.getTranslatedKeyMessage().getString();
            eta="para cancelar";
        }
        int column=Math.max(Math.max(font.width(row.left),font.width(row.first)),Math.max(font.width(row.right),font.width(row.second)));
        int line=Math.max(font.width(row.route)+font.width(row.phase),font.width(next)+font.width(eta));
        if(canCancel)line=Math.max(line,font.width(row.route)+font.width("EMBARQUE"));
        if(detail)line=Math.max(line,font.width(row.reference)+font.width(row.value));
        if(suggest)line=Math.max(line,font.width("Vista exterior")+font.width(cameraKey));
        // Reservar la misma anchura durante toda la maniobra para que los relojes no se desplacen.
        boolean wide=detail||type.startsWith("luna_")||type.startsWith("orbita_")||type.equals("lander_down");
        int w=Math.max(wide?176:144,Math.max(2*column+28,line+24));
        // La consola de Dragon cuelga al centro. Cada piloto ve el HUD en su lado exterior.
        boolean dragon=mc.options.getCameraType().isFirstPerson()&&type.startsWith("dragon_");
        float scale=dragon?Math.max(.75f,Math.min(1,(g.guiWidth()*.33f-7)/w)):Math.min(1,(g.guiWidth()*.45f-7)/w);
        int x=dragon&&c.seatX(mc.player)<0?(int)(g.guiWidth()/scale)-7-w:7,y=7;
        g.pose().pushPose();
        g.pose().scale(scale,scale,1);
        int mid=x+w/2,left=x+7,right=x+w-7;
        g.fill(x,y,x+w,y+h,0xe10b191e);
        g.fill(x,y,x+w,y+14,0xec183636);
        g.fill(x,y,x+2,y+14,accent);
        g.drawString(font,row.route,left,y+3,WHITE,false);
        g.drawString(font,row.phase,right-font.width(row.phase),y+3,accent,false);
        g.fill(mid,y+17,mid+1,y+36,0xff395556);
        g.drawString(font,row.left,left,y+17,PALE,false);
        g.drawString(font,row.right,mid+7,y+17,PALE,false);
        g.drawString(font,row.first,left,y+28,canCancel?accent:WHITE,false);
        g.drawString(font,row.second,mid+7,y+28,WHITE,false);
        if(detail){
            g.drawString(font,row.reference,left,y+40,PALE,false);
            g.drawString(font,row.value,right-font.width(row.value),y+40,WHITE,false);
        }
        if(suggest){
            g.drawString(font,"Vista exterior",left,y+52,PALE,false);
            g.drawString(font,cameraKey,right-font.width(cameraKey),y+52,AMBER,false);
        }
        g.fill(left,y+h-17,right,y+h-16,0xff395556);
        if(canCancel){
            int keyWidth=font.width(next),start=mid-(keyWidth+font.width(eta)+6)/2;
            g.fill(start-3,y+h-15,start+keyWidth+3,y+h-4,0xff2b4549);
            g.drawString(font,next,start,y+h-13,AMBER,false);
            g.drawString(font,eta,start+keyWidth+6,y+h-13,WHITE,false);
        }else{
            g.drawString(font,next,left,y+h-13,accent,false);
            g.drawString(font,eta,right-font.width(eta),y+h-13,WHITE,false);
        }
        g.fill(x,y+h-2,x+w,y+h,0xff304a4b);
        g.fill(x,y+h-2,x+Math.max(0,Math.min(w,w*row.elapsed/row.total)),y+h,accent);
        if(docking)DragonAssistHud.draw(c,g,x,y+h+1,w,age,trim);
        g.pose().popPose();
    }
}
