package ar.orbital;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import static ar.orbital.OrbitalOptics.*;
import static ar.orbital.OrbitalOpticsField.*;

/** Los botones anuncian la misma factura y los mismos bloqueos que verifica el servidor. */
final class OrbitalOpticsBoard {
    private OrbitalOpticsBoard(){}
    private static String place(CompoundTag n,String key,boolean en){
        var p=at(n,key);
        if(p==null)return en?"unlinked":"sin vincular";
        return p.toShortString()+(ready(n,key)?"":en?" · blocked":" · obstruido");
    }
    private static String energy(ProjectBoard b,boolean en,int amount){
        return LunarNight.spare(b.t,amount)?"":en?" · protect life support":" · sin excedente de energía";
    }
    private static void collectButton(ProjectBoard b,CompoundTag n,String key){
        boolean en=b.english();
        if(n.contains(key)&&n.getInt(key)==0&&b.action("take",en?"Collect":"Retirar",
                en?"Move the finished part into this terminal's output":"Pasar la pieza terminada a la salida de esta terminal",true)){
            if(collect(b.m,n,key))b.result(en?"Part in output":"Pieza en la salida");
            else b.result(en?"Empty the output first":"Vaciá la salida de la terminal");
        }
    }
    private static void unlink(ProjectBoard b,CompoundTag n,String key,String label){
        boolean en=b.english();
        if(at(n,key)==null)return;
        boolean allowed=key.equals(RAD)||!n.contains("seconds");
        if(b.action("unlink_"+key,(en?"Unlink ":"Liberar ")+label,
                !allowed?(en?"Wait until recording ends":"Esperá a que termine la observación"):
                        en?"Keep the block in place and unlink it":"Desvinculá el equipo sin quitar el bloque",allowed)){
            detach(n,key);b.result(en?"Link removed":"Vínculo retirado");
        }
    }
    static void glass(ProjectBoard b,CompoundTag n){
        boolean en=b.english();
        refresh((ServerLevel)b.m.getLevel(),n);
        boolean sun=hot(n,b.time),running=n.contains(GLASS),active=n.getBoolean("active");
        int left=n.getInt(GLASS),count=b.m.store.count("impact_glass");
        b.line((en?"Lunar workshop":"Taller lunar")+" · "+b.t.getInt("baseFE")/1000+" kFE");
        if(!b.t.getBoolean("camp")||!b.t.getBoolean("taller_lunar")){
            b.line(en?"Deliver a lunar workshop to M-01.":"Entregá el módulo de taller lunar a la M-01.");
            b.line(en?"Collect four impact glass blocks and a radiator.":"Reuní 4 vidrios de impacto y un radiador.");
            b.line(en?"Impact glass forms in patches near the surface.":"Hay vetas de vidrio de impacto a poca profundidad.");
            return;
        }
        b.line((en?"Radiator · ":"Radiador · ")+place(n,RAD,en));
        if(!ready(n,RAD)){
            b.line(en?"Place a radiator outside on a solid support.":"Apoyá el radiador afuera, con cielo libre.");
            b.line(en?"Crouch and right-click it with an empty hand.":"Agachate y usá clic derecho con la mano vacía.");
        }else{
            b.line(sun?(en?"Sunlight · active cooling costs 80 kFE extra":"Hay Sol · enfriar activamente suma 80 kFE")
                    :en?"Cold surface · passive cooling available":"Sombra lunar · refrigeración pasiva disponible");
            b.line(en?"10 s melt and 20 s cooling · 1 lunar blank":"10 s de fusión y 20 s de frío · 1 preforma lunar");
        }
        if(!running){
            b.line((en?"Impact glass in input · ":"Vidrios de impacto en entrada · ")+count+" / 4");
            b.line((en?"Blanks made · ":"Preformas terminadas · ")+n.getInt("glassDone")+energy(b,en,MELT));
            boolean ok=count>=4&&ready(n,RAD);
            boolean passive=b.action("passive",en?"Passive · 40 kFE":"Pasivo · 40 kFE",
                    en?"Uses 4 impact glass. Cooling waits for shade.":"Usa 4 vidrios de impacto. El radiador espera la sombra.",
                    ok&&LunarNight.spare(b.t,MELT));
            boolean powered=b.action("powered",en?"Active · 120 kFE":"Activo · 120 kFE",
                    en?"Uses 4 glass. Finish even in sunlight.":"Usa 4 vidrios. Puede terminar al Sol.",
                    ok&&sun&&LunarNight.spare(b.t,MELT+CHILL));
            if((passive||powered)&&beginGlass(b.m,b.t,n,powered)){
                b.m.sound("cycle",.45f,.9f);
                b.result(en?"Melting · energy reserved":"Fusión iniciada · energía reservada");
            }
        }else{
            String status=left==0?(en?"Ready · check output":"Lista · revisá la salida"):
                    b.t.getInt("nightMode")>=2?(en?"Power priority":"Prioridad de soporte vital"):
                    !ready(n,RAD)?(en?"Waiting for radiator":"Falta radiador libre"):
                    left>20?(en?"Melting":"Fusión"):
                    sun&&!active?(en?"Waiting for shade":"Esperando sombra"):
                    active?(en?"Active cooling":"Refrigeración activa"):(en?"Passive cooling":"Frío pasivo");
            b.line(status+" · "+left+" s");
            b.line(en?"Bring the blank to the ISS terminal.":"Llevá la preforma a la terminal de la ISS.");
            if(!active&&left>0&&sun&&b.action("power",en?"Enable · 80 kFE":"Enfriar · 80 kFE",
                    en?"Finish this batch in sunlight":"Terminá el lote sin esperar la noche",ready(n,RAD)&&LunarNight.spare(b.t,CHILL))){
                Book.inc(b.t,"baseFE",-CHILL);n.putBoolean("active",true);
                b.result(en?"Active cooling enabled":"Refrigeración activa habilitada");
            }
            collectButton(b,n,GLASS);
        }
        unlink(b,n,RAD,en?"radiator":"radiador");
    }
    static void lens(ProjectBoard b,CompoundTag n){
        boolean en=b.english();
        int fe=b.t.getInt("issFE"),left=n.getInt(LENS);
        b.line((en?"Microgravity lab · ":"Laboratorio orbital · ")+fe/1000+" kFE");
        if(!lab((ServerLevel)b.m.getLevel(),b.t)){
            b.line(en?"Pressurize a lab module or a custom lab.":"Presurizá un laboratorio o un anexo científico.");
            return;
        }
        boolean calibrated=n.getBoolean("calibrated"),pause=n.getBoolean("pause");
        if(!n.contains(LENS)){
            int count=b.m.store.count("preforma_lunar");
            b.line((en?"Lunar blanks in input · ":"Preformas lunares en entrada · ")+count+" / 1");
            b.line(en?"30 s · 100 FE/t · keep 120 kFE in reserve":"30 s · 100 FE/t · reserva protegida de 120 kFE");
            b.line(calibrated?(en?"Calibration saved":"Calibración guardada"):
                    en?"First drop · set all three emitters to zero.":"Primera gota · llevá los tres emisores a cero.");
            if(b.action("suspend",en?"Suspend drop":"Suspender gota",
                    en?"Consume one blank and shape a lens in orbit":"Consume una preforma y forma una lente en órbita",
                    count>0&&fe>=STEP+RESERVE)&&beginLens(b.m,b.t,n)){
                n.remove("pause");b.m.sound("cycle",.35f,1.3f);
                b.result(en?"Drop suspended":"Gota suspendida");
            }
        }else{
            b.line("A "+n.getInt("A")+"     B "+n.getInt("B")+"     C "+n.getInt("C")+"     · "+left+" s");
            b.line(left==0?(en?"Finished · check output":"Terminada · revisá la salida"):
                    !centered(n)?(en?"Adjust each emitter to zero.":"Ajustá cada emisor hasta llegar a cero."):
                    pause?(en?"Paused · dock has priority":"En pausa · prioridad al muelle"):
                    fe<STEP+RESERVE?(en?"Waiting for power above 120 kFE":"Sin excedente sobre la reserva de 120 kFE"):
                    en?"Cooling · 100 FE/t":"Enfriando · 100 FE/t");
            b.line((en?"Lenses made · ":"Lentes terminadas · ")+n.getInt("lensDone"));
            if(!centered(n))for(String axis:AXES){
                int offset=n.getInt(axis);
                for(int dir:new int[]{-1,1}){
                    if(b.action(axis+(dir<0?"down":"up"),axis+(dir<0?" −":" +"),
                            en?"Balance emitter "+axis:"Centrar emisor "+axis,Math.abs(offset+dir)<=3)){
                        n.putInt(axis,offset+dir);
                        b.m.sound("click",.28f,1+(offset+dir)*.08f);
                    }
                }
            }
            if(left>0&&b.action("pause",pause?(en?"Resume":"Reanudar"):(en?"Prioritize dock":"Priorizar muelle"),
                    en?"Toggle the laboratory's 100 FE/t draw":"Pausa o reanuda el consumo de 100 FE/t",true))
                n.putBoolean("pause",!pause);
            collectButton(b,n,LENS);
        }
        boolean linked=b.t.getBoolean("l01")&&b.t.getBoolean("signal");
        int stock=b.m.store.count("lente_orbital");
        b.line(enhanced(b.t)?(en?"L-01 · improved thermal resolution":"L-01 · precisión térmica mejorada"):
                !linked?(en?"Deploy L-01 and establish a connection.":"Desplegá L-01 y esperá cobertura."):
                (en?"Move lens to input · ":"Pasá la lente a entrada · ")+stock+" / 1");
        if(!n.getBoolean("aligned")&&b.action("align",en?"Align with L-01":"Alinear con L-01",
                en?"Install one lens to narrow the thermal search area":"Instalá una lente para acotar la zona de búsqueda térmica",
                linked&&stock>0)&&align(b.m,b.t,n)){
            b.m.sound("scan",.35f,1.3f);
            b.result(en?"Thermal optics aligned":"Óptica térmica alineada");
        }
    }
    static void radio(ProjectBoard b,CompoundTag n){
        boolean en=b.english();
        if(!b.t.getBoolean("radio_lunar")){
            b.line(en?"Deliver the lunar radio module.":"Entregá el módulo de radio lunar.");
            return;
        }
        var moon=(ServerLevel)b.m.getLevel();
        refresh(moon,n);
        int q=quality(n,b.time);
        b.line((en?"Far side · ":"Cara oculta · ")+b.t.getInt("baseFE")/1000+" kFE");
        b.line("A · "+place(n,A,en));
        b.line("B · "+place(n,B,en));
        boolean noise=q>0&&noisy(moon,b.t,n);
        if(q<=0){
            b.line((en?"2 Onboard Antennas · 16 m apart · X ":"2 antenas de a bordo · separá 16 m · X ")+farStart(b.m.getBlockPos().getX()));
            b.line(en?"Outdoors · crouch and right-click with empty hand.":"Afuera, agachate y usá clic derecho sin objetos.");
        }else{
            b.line(distance(at(n,A),at(n,B))+" m · "+(en?"resolution ":"resolución ")+q+"/3 · "+
                    (en?"bonus at 64/192 m or night":"bono a 64/192 m o de noche"));
            b.line(noise?(en?"Pause nearby machinery and glass melting.":"Pausá las máquinas cercanas y la fusión de vidrio."):
                    b.t.getInt("nightMode")>=2?(en?"Paused · life support":"Pausa · soporte vital"):
                    n.contains("seconds")?(en?"Recording · ":"Grabando · ")+n.getInt("seconds")+" s":
                    (en?"Quiet · 30 s per observation":"Silencio · 30 s por observación")+energy(b,en,RECORD));
        }
        int last=radioQuality(b.t,b.time);
        b.line(n.contains("pending")?(en?"Saved · waiting for L-01 and coverage":"Registro guardado · esperando L-01 y enlace"):
                last>0?(en?"Thermal map · ":"Mapa térmico · ")+last+"/3 · "+(n.getLong("until")-b.time+19)/20+" s":
                en?"L-01 forwards the recording once online.":"L-01 transmite el registro al recuperar enlace.");
        if(b.action("record",en?"Record · 20 kFE":"Grabar · 20 kFE",
                en?"Improve thermal maps for 40 min. Avoid machinery within 24 m.":"Mejorá el mapa térmico 40 min. Sin máquinas activas a 24 m.",
                !n.contains("pending")&&!n.contains("seconds")&&q>0&&!noise&&LunarNight.spare(b.t,RECORD))
                &&beginRadio(moon,b.t,n,b.time)){
            b.m.sound("scan",.32f,.8f);
            b.result(en?"Recording started":"Grabación iniciada");
        }
        unlink(b,n,A,"A");unlink(b,n,B,"B");
    }
}
