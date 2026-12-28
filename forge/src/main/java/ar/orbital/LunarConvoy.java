package ar.orbital;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;

/**
 * Ruta minera de un equipo. Un único manifiesto en Book conserva vehículo, batería,
 * tramo confirmado y carga incluso sin jugadores en la Luna. La entidad de un camión
 * despachado es la representación de ese manifiesto, nunca un segundo inventario.
 */
final class LunarConvoy {
    static final String KEY="iceRoute";
    static final int MAX=480,GAP=32,LOT=8,RESERVE=10000;
    private static final int STEP=2,LOAD_SECONDS=4;
    static final String RECORD="record",READY="ready",OUT="out",LOAD="load",BACK="back",DOCK="dock";
    static boolean active(CompoundTag r){return r.hasUUID("trip");}
    static int cost(int cells){return Math.max(0,cells)*140+1000;}
    static int eta(CompoundTag r){
        int secs=0,last=0;
        for(int stop:r.getIntArray("stops")){
            secs+=(stop-last+STEP-1)/STEP;last=stop;
        }
        secs+=(r.getLongArray("path").length-1-last+STEP-1)/STEP;
        return 2*secs+LOAD_SECONDS+1;
    }
    static ItemStack stack(CompoundTag r,String key){
        return r.contains(key,Tag.TAG_COMPOUND)?ItemStack.of(r.getCompound(key)):ItemStack.EMPTY;
    }
    static void stack(CompoundTag r,String key,ItemStack s){
        if(s.isEmpty())r.remove(key);else r.put(key,s.save(new CompoundTag()));
    }
    static BlockPos point(CompoundTag r,int i){
        long[] path=r.getLongArray("path");
        return BlockPos.of(path[Math.max(0,Math.min(i,path.length-1))]);
    }
    static void say(ServerPlayer p,String s){p.displayClientMessage(Component.literal(LunarConvoyText.translate(p.getLanguage().startsWith("en"),s)),true);}
    private static Craft truck(Machine m,CompoundTag r){
        var l=(ServerLevel)m.getLevel();
        if(r.hasUUID("truck")){
            if(l.getEntity(r.getUUID("truck")) instanceof Craft c&&valid(c,m.team))return c;
            return null;
        }
        var pos=m.getBlockPos();
        return l.getEntitiesOfClass(Craft.class,new AABB(pos).inflate(16),c->valid(c,m.team)&&c.blockPosition().distSqr(pos)<=256)
            .stream().min(Comparator.comparingDouble(c->c.blockPosition().distSqr(pos))).orElse(null);
    }
    private static boolean valid(Craft c,String team){
        return c.isAlive()&&c.team.equals(team)&&c.type().equals("camion")
            &&!c.isVehicle()&&!c.isPassenger()&&!c.extra.hasUUID("convoy");
    }
    static void show(ProjectBoard b){
        var r=b.t.getCompound(KEY);var phase=r.getString("phase");boolean en=b.english();
        boolean local=b.m.kind().equals("garaje_lunar")&&b.m.getLevel().dimension()==Orbital.MOON
            &&b.m.team.equals(Worlds.team(b.p))&&b.m.allowed(b.p);
        boolean home=local&&(!r.contains("home")||b.m.getBlockPos().asLong()==r.getLong("home"));
        int n=r.getLongArray("path").length-1;
        if(n<0){
            b.line(en?"Ice route · First drive":"Ruta del hielo · Primer recorrido");
            b.line(en?"Park your truck within 16 m of the garage.":"Estacioná el camión a menos de 16 m del garaje.");
            b.line(en?"Place beacons along the road every 24 blocks.":"Poné balizas al costado cada 24 bloques.");
            b.line(en?"Drive to the mine. Get out and right-click":"Conducí hasta la mina. Bajá y tocá la baliza");
            b.line(en?"the last beacon with an empty hand.":"final con la mano vacía para guardar la ida.");
            if(!local){b.line(en?"Start recording at the lunar garage.":"Iniciá la grabación en el garaje lunar.");return;}
            var c=truck(b.m,r);
            b.line(c==null?(en?"No available truck":"Falta un camión libre"):((en?"Truck · ":"Camión · ")+c.battery()+" FE · "+c.blockPosition().toShortString()));
            if(b.action("record",en?"Record outbound route":"Grabar ida",
                    en?"Use the nearest truck. Leave a clear 3 × 3 path.":"Usá el camión más cercano. Dejá libre una vía de 3 × 3.",c!=null))
                b.result(LunarConvoyText.translate(en,LunarConvoyRoad.begin(b,c)));
            return;
        }
        var homePos=BlockPos.of(r.getLong("home"));
        if(n>0)b.detail=LunarConvoyMap.encode(r);
        if(phase.equals(RECORD)){
            b.line(en?"Recording · "+n+" / "+MAX+" steps":"Grabando · "+n+" / "+MAX+" pasos");
            int markers=r.getIntArray("stops").length;
            b.line(en?markers+" beacons · max "+GAP+" steps apart":markers+" balizas · máximo "+GAP+" pasos");
            b.line(en?"Keep 2–4 m between beacons and road.":"Dejá la baliza a 2–4 m de la vía.");
            b.line(en?"Dismount and use an empty hand.":"Bajá y tocá la última a mano vacía.");
            b.line((en?"Garage · ":"Garaje · ")+homePos.toShortString());
            b.line(LunarConvoyText.translate(en,r.getString("note")));
        }else{
            int index=r.getInt("index"),last=r.getInt("delivered");
            var pile=stack(r,"silo");var load=stack(r,"load");
            var c=home&&!active(r)?truck(b.m,r):null;
            int fe=active(r)?r.getInt("battery"):c!=null?c.battery():-1;
            String text=switch(phase){case OUT->en?"Outbound":"A la mina";case LOAD->en?"Loading":"Cargando";
                case BACK->en?"Returning":"Al garaje";case DOCK->en?"Unloading":"Descargando";default->en?"Ready":"Ruta grabada";};
            b.line(text+" · "+n+(en?" steps · ":" pasos · ")+eta(r)+" s");
            b.line((en?"Trip · ":"Viaje · ")+cost(n)+" FE + "+RESERVE+(en?" reserve":" de reserva"));
            b.line((en?"Mine ":"Mina ")+pile.getCount()+(en?" · Bed ":" · Caja ")+load.getCount()+(en?" · Delivered ":" · Entregados ")+last);
            b.line((fe<0?(en?"Truck out of range":"Camión fuera de alcance"):((en?"Battery · ":"Batería · ")+fe+" FE"))+" · "+r.getInt("runs")+(en?" trips":" viajes"));
            b.line(active(r)?(en?"Position · ":"Confirmado · ")+point(r,index).toShortString():(en?"Beacon · ":"Baliza · ")+BlockPos.of(r.getLong("end")).toShortString());
            String note=r.getString("note");
            b.line(note.isBlank()?(en?"Garage · ":"Garaje · ")+homePos.toShortString():LunarConvoyText.translate(en,note));
            if(home&&!active(r)){
                String why=check(b.m,r,c);
                boolean launch=why.isEmpty();
                String hint=launch?(en?"Delivers up to "+LOT+" items to the garage output.":"Trae hasta "+LOT+" objetos a la salida del garaje."):LunarConvoyText.translate(en,why);
                if(b.action("go",en?"One trip":"Un viaje",hint,launch))b.result(LunarConvoyText.translate(en,dispatch(r,c,false)));
                if(b.action("repeat",en?"Empty mine":"Vaciar mina",launch?(en?"Stop on empty stock or low battery.":"Repite hasta agotar la carga o alcanzar la reserva."):hint,launch))
                    b.result(LunarConvoyText.translate(en,dispatch(r,c,true)));
                if(c!=null&&c.blockPosition().distSqr(homePos)<=256&&c.battery()<100000&&b.action("recharge",en?"Charge truck":"Recargar camión",
                        en?"Use colony power above 1.2 MFE.":"Usá energía de la colonia por encima de 1,2 MFE.",b.t.getInt("baseFE")>1200000)){
                    int take=Math.min(100000-c.battery(),b.t.getInt("baseFE")-1200000);
                    c.energy(c.battery()+take);Book.inc(b.t,"baseFE",-take);b.result((en?"Transferred ":"Transferidos ")+take+" FE");
                }
            }
            if(home&&active(r)&&r.getBoolean("repeat")&&b.action("once",en?"Final trip":"Último viaje",en?"Finish this trip and park.":"Descarga el lote actual y estaciona.",true)){
                r.putBoolean("repeat",false);b.result(en?"No more departures":"Sin nuevas salidas");
            }
            if(home&&active(r)&&b.action("pause",r.getBoolean("pause")?(en?"Continue":"Continuar"):(en?"Pause":"Pausar"),
                    en?"After stopping, Shift + empty hand on the truck takes manual control and unloads it.":"Una vez detenido, usá Mayús + mano vacía en el camión para tomar el mando y retirar la carga.",true)){
                r.putBoolean("pause",!r.getBoolean("pause"));b.result(r.getBoolean("pause")?(en?"Pause requested":"Pausa solicitada"):(en?"Route enabled":"Ruta habilitada"));
            }
            if(home&&!active(r)&&b.action("how",en?"Loading help":"Cómo cargar",
                    en?"Use ore on the end beacon or crouch and use an empty hand near the excavator.":"Tocá la baliza final con mineral o agachate junto a la excavadora para extraer.",true))
                b.result(en?"Use ore or Shift + empty hand on the last beacon.":"En la mina usá mineral o Mayús + mano vacía.");
        }
        if(local&&!active(r)&&b.action("clear",en?"Clear route":"Borrar ruta",en?"Empty the beacon before clearing this route.":"Vaciá la baliza antes de borrar el recorrido.",!r.contains("silo")&&!r.contains("load"))){
            b.t.remove(KEY);b.result(en?"Route cleared · the truck stays in place":"Ruta borrada · el camión queda donde estaba");
        }
    }
    private static String check(Machine m,CompoundTag r,Craft c){
        if(c==null)return "Necesitás el mismo camión sin ocupantes.";
        if(c.blockPosition().distSqr(point(r,0))>4||c.blockPosition().distSqr(m.getBlockPos())>256)
            return "Volvé con el camión a "+point(r,0).toShortString();
        if(!LunarConvoyRoad.clear((ServerLevel)c.level(),point(r,0)))return "Despejá el punto de salida.";
        if(c.battery()<cost(r.getLongArray("path").length-1)+RESERVE)return "Recargá el camión antes de salir.";
        var s=stack(r,"silo");if(s.isEmpty())return "Depositá mineral o excavá en la baliza final.";
        if(!m.store.insert(s.copyWithCount(Math.min(s.getCount(),LOT)),true))return "Liberá espacio en la salida del garaje.";
        return "";
    }
    static String dispatch(CompoundTag r,Craft c,boolean repeat){
        if(active(r)||c==null||!valid(c,c.team)||!r.getUUID("truck").equals(c.getUUID()))return "Camión ocupado";
        int fe=c.battery()-cost(r.getLongArray("path").length-1);
        if(fe<RESERVE)return "Energía insuficiente";
        var data=c.saveWithoutId(new CompoundTag()).copy();data.putInt("battery",fe);
        r.put("vehicle",data);r.putInt("battery",fe);
        r.putUUID("trip",UUID.randomUUID());r.putBoolean("repeat",repeat);
        r.putBoolean("pause",false);r.putBoolean("blocked",false);r.putString("phase",OUT);
        r.putInt("index",0);r.putInt("next",0);r.putLong("time",c.level().getGameTime());
        r.putString("note","Saliendo del garaje");
        c.extra.putUUID("convoy",r.getUUID("trip"));c.energy(fe);
        c.setDeltaMovement(Vec3.ZERO);c.setNoGravity(true);
        Book.get(c.getServer()).setDirty();return "Viaje autorizado";
    }
    // Sólo estas operaciones mueven objetos. Preparar un viaje no genera ni duplica un lote.
    static boolean load(CompoundTag r){
        if(r.contains("load"))return true;
        var s=stack(r,"silo");if(s.isEmpty())return false;
        stack(r,"load",s.split(LOT));stack(r,"silo",s);return true;
    }
    static boolean unload(CompoundTag r,Machine m){
        var s=stack(r,"load");if(s.isEmpty())return true;
        if(!m.store.insert(s,true)||!m.store.insert(s,false))return false;
        r.remove("load");Book.inc(r,"delivered",s.getCount());return true;
    }
    private static void park(CompoundTag r,Craft c){
        c.extra.remove("convoy");c.setNoGravity(false);c.getEntityData().set(Craft.TIME,0);
        c.setDeltaMovement(Vec3.ZERO);
        r.remove("vehicle");r.remove("trip");r.putString("phase",READY);r.putBoolean("pause",false);
    }
    static boolean reclaim(Craft c,ServerPlayer p){
        if(p.isSpectator()||!p.isAlive()||!p.mayBuild()||!p.canReach(c,0)||!c.team.equals(Worlds.team(p)))return false;
        var book=Book.get(p.server);var r=book.teams.getCompound(c.team).getCompound(KEY);
        if(!active(r)||!r.getUUID("trip").equals(c.extra.getUUID("convoy"))||!c.getUUID().equals(r.getUUID("truck"))
            ||r.getInt("next")!=r.getInt("index")
            ||!r.getBoolean("pause")&&!r.getBoolean("blocked")&&!r.getString("phase").equals(DOCK))return false;
        var load=stack(r,"load");r.remove("load");park(r,c);
        r.putBoolean("repeat",false);r.putString("note","Control manual · volvé al garaje");book.setDirty();
        if(!load.isEmpty())p.getInventory().placeItemBackInInventory(load);
        say(p,r.getString("note"));return true;
    }
    static void tick(MinecraftServer server,String team,CompoundTag t,long time){
        if(!t.contains(KEY))return;
        var r=t.getCompound(KEY);
        if(!active(r)||r.getLong("checked")==time)return;
        var l=server.getLevel(Orbital.MOON);if(l==null)return;
        r.putLong("checked",time);
        int n=r.getLongArray("path").length-1;if(n<1||n>MAX||!r.hasUUID("truck"))return;
        int i=Math.min(n,Math.max(0,r.getInt("next")));
        r.putInt("index",i);r.putInt("next",i);r.putLong("time",time);
        Craft c=restore(l,r,team);
        if(r.getBoolean("pause")){r.putString("note","Detenido por el equipo");return;}
        r.putBoolean("blocked",false);
        if(i==n&&r.getString("phase").equals(OUT)){r.putString("phase",LOAD);r.putInt("wait",LOAD_SECONDS);}
        if(i==0&&r.getString("phase").equals(BACK))r.putString("phase",DOCK);
        switch(r.getString("phase")){
            case LOAD->{
                String error=LunarConvoyRoad.inspect(l,r,n,n);
                if(!error.isEmpty()){r.putBoolean("blocked",true);r.putString("note",error);return;}
                int waiting=r.getInt("wait");
                if(waiting>0){r.putString("note","Cargador · "+waiting+" s");Book.inc(r,"wait",-1);return;}
                if(!load(r)){r.putString("note","Cargador vacío");return;}
                if(c!=null)l.playSound(null,c.blockPosition(),Orbital.sounds.get("lock").get(),SoundSource.BLOCKS,.6f,.85f);
                r.putString("phase",BACK);
            }
            case DOCK->{
                var home=BlockPos.of(r.getLong("home"));
                if(c==null||!LunarConvoyRoad.loaded(l,home)){r.putString("note","En garaje · listo para recibir");return;}
                if(!(l.getBlockEntity(home) instanceof Machine m)||!m.team.equals(team)||!m.kind().equals("garaje_lunar")){
                    r.putString("note","Restaurá el garaje en "+home.toShortString());return;
                }
                if(!unload(r,m)){r.putString("note","Salida llena · carga a bordo");return;}
                park(r,c);c.setPos(LunarConvoyRoad.center(l,point(r,0)));Book.inc(r,"runs",1);
                r.putString("note","Lote en la salida del garaje");
                if(r.getBoolean("repeat")&&r.contains("silo")){
                    String why=check(m,r,c);
                    if(why.isEmpty())dispatch(r,c,true);else r.putString("note",why);
                }
                return;
            }
        }
        boolean out=r.getString("phase").equals(OUT);
        int goal=Math.max(0,Math.min(n,i+(out?STEP:-STEP)));
        // Una parada nunca se salta, aunque esté en una celda impar.
        for(int stop:r.getIntArray("stops"))if(out?stop>i&&stop<goal:stop<i&&stop>goal)goal=stop;
        String error=LunarConvoyRoad.inspect(l,r,i,goal);
        if(!error.isEmpty()){r.putBoolean("blocked",true);r.putString("note",error);return;}
        r.putInt("next",goal);r.putString("note","Tramo "+i+" / "+n);
    }
    private static Craft restore(ServerLevel l,CompoundTag r,String team){
        var pos=point(r,r.getInt("index"));
        var e=l.getEntity(r.getUUID("truck"));
        if(e instanceof Craft c&&team.equals(c.team)&&c.type().equals("camion")&&c.extra.hasUUID("convoy")
                &&c.extra.getUUID("convoy").equals(r.getUUID("trip")))return c;
        if(e!=null||!LunarConvoyRoad.clear(l,pos))return null;
        var c=new Craft(Orbital.CRAFT.get(),l);c.load(r.getCompound("vehicle").copy());
        if(!c.team.equals(team)||!c.type().equals("camion")||!c.getUUID().equals(r.getUUID("truck")))return null;
        c.extra.putUUID("convoy",r.getUUID("trip"));c.setNoGravity(true);c.setDeltaMovement(Vec3.ZERO);c.setPos(LunarConvoyRoad.center(l,pos));
        return l.addFreshEntity(c)?c:null;
    }
    static void move(Craft c){
        var l=(ServerLevel)c.level();var r=Book.get(l.getServer()).teams.getCompound(c.team).getCompound(KEY);
        if(!active(r)||!r.getUUID("trip").equals(c.extra.getUUID("convoy"))||!c.getUUID().equals(r.getUUID("truck"))){
            c.discard();return;
        }
        int from=r.getInt("index"),to=r.getInt("next"),steps=Math.abs(to-from);
        double progress=Math.min(1,Math.max(0,(l.getGameTime()-r.getLong("time"))/20d))*steps;
        int offset=Math.max(0,Math.min(steps-1,(int)progress));
        int a=from+Integer.signum(to-from)*offset,b=a+Integer.signum(to-from);
        var first=LunarConvoyRoad.center(l,point(r,a));var last=LunarConvoyRoad.center(l,point(r,b));
        var v=first.lerp(last,progress-offset);
        if(!LunarConvoyRoad.loaded(l,BlockPos.containing(v))){c.discard();return;}
        // La maniobra de giro se hace detenido, antes de volver a arrancar.
        boolean atLoader=steps==0&&r.getString("phase").equals(LOAD)&&from>0&&!r.getBoolean("pause");
        boolean departing=steps==0&&r.getString("phase").equals(OUT)&&from==0;
        if(steps>0||atLoader||departing){
            var target=steps>0?last:Vec3.atBottomCenterOf(point(r,atLoader?from-1:1));
            float heading=(float)Math.toDegrees(Math.atan2(first.x-target.x,target.z-first.z));
            c.setYRot(net.minecraft.util.Mth.approachDegrees(c.getYRot(),heading,atLoader?3f:10f));
        }
        c.getEntityData().set(Craft.TIME,r.contains("load")?1:0);
        c.setPos(v);
    }
}
