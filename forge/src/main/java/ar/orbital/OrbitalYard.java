package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

/**
 * El satélite pertenece a la flota del equipo. La entidad visible es un representante
 * por servicio como en las versiones anteriores. Mover un satélite al bastidor retira
 * su servicio, no crea un objeto comerciable ni consume otro lanzamiento.
 */
final class OrbitalYard {
    private OrbitalYard(){}
    static final int ORBIT=14400, WINDOW=1200, MANUAL=32000, AUTO=48000, RELEASE=12000, REFIT=24000;
    static final List<String> SERVICES=List.of("repetidor","espia","termica");
    private static final String FLEET="yardFleet";
    static final Map<String,BlockPos> OFFSETS=Map.of(
        "repetidor",new BlockPos(-30,24,-22),"espia",new BlockPos(33,28,-27),"termica",new BlockPos(45,28,-27));

    static BlockPos arm(CompoundTag t){
        if(!t.getBoolean("muelle"))return null;
        if(!OrbitalStation.modern(t))
            return t.contains("yardArm",Tag.TAG_LONG)?BlockPos.of(t.getLong("yardArm")):null;
        for(int i=0;i<t.getInt("rooms");i++)
            if(OrbitalStation.type(t,i).equals("muelle"))return OrbitalStation.center(t,i).east(16);
        return null;
    }
    private static boolean loaded(ServerLevel l,BlockPos pos){
        return l.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)!=null;
    }
    static boolean intact(ServerLevel l,BlockPos arm){
        if(arm==null||l==null)return false;
        for(int i=0;i<4;i++){
            var p=arm.west(i);
            if(!loaded(l,p)||!l.getBlockState(p).is(Orbital.block(i==0?"grua":"bastidor")))return false;
        }
        return true;
    }
    // Las primeras ISS no guardaban los tipos de sala. Reconocer su brazo sin regenerar bloques.
    private static void legacyArm(ServerLevel l,CompoundTag t){
        if(OrbitalStation.modern(t)||!t.getBoolean("muelle")||t.contains("yardArm"))return;
        for(int i=0;i<t.getInt("rooms");i++){
            var pos=Book.iss(t).south(i*6).east(11);
            if(intact(l,pos)){t.putLong("yardArm",pos.asLong());break;}
        }
    }
    static ListTag fleet(CompoundTag t){return t.getList(FLEET,Tag.TAG_COMPOUND);}
    static CompoundTag yard(CompoundTag t){
        if(!t.contains("yard",Tag.TAG_COMPOUND))t.put("yard",new CompoundTag());
        return t.getCompound("yard");
    }
    private static void add(ListTag list,String service,UUID launch){
        CompoundTag sat=new CompoundTag();
        sat.putInt("id",list.size()+1);sat.putString("service",service);sat.putInt("flights",1);
        var history=new ListTag();history.add(StringTag.valueOf(service));sat.put("history",history);
        if(launch!=null)sat.putUUID("launch",launch);
        list.add(sat);
    }
    // La primera entrega ya incrementó el contador. No volver a contabilizarla al migrar.
    private static ListTag migrate(CompoundTag t,String delivery){
        if(t.contains(FLEET,Tag.TAG_LIST))return fleet(t);
        var list=new ListTag();
        int old=t.getInt("repetidor")-("repetidor".equals(delivery)?1:0);
        for(int i=0;i<old;i++)add(list,"repetidor",null);
        if(t.getBoolean("espia")&&!"espia".equals(delivery))add(list,"espia",null);
        t.put(FLEET,list);
        return list;
    }
    // El observador anterior era un booleano. Capturarlo antes de recibir otro observador.
    static void prepare(CompoundTag t){migrate(t,"");}
    static void rehearsal(CompoundTag t){
        if(!t.getBoolean("demo")&&!t.contains(FLEET)){
            t.putInt("repetidor",3);t.putInt("satFE",660000);t.putBoolean("signal",true);
        }
        prepare(t);
    }
    static void launched(CompoundTag t,String key,UUID launch){
        if(!"repetidor".equals(key)&&!"espia".equals(key))return;
        var list=migrate(t,key);
        for(int i=0;i<list.size();i++){
            var sat=list.getCompound(i);
            if(sat.hasUUID("launch")&&launch.equals(sat.getUUID("launch")))return;
        }
        add(list,key,launch);
    }
    static int previewId(CompoundTag t,UUID launch){
        if(!t.contains(FLEET))return 1+Math.max(0,t.getInt("repetidor"))+(t.getBoolean("espia")?1:0);
        var list=fleet(t);
        if(launch!=null)for(int i=list.size()-1;i>=0;i--){
            var sat=list.getCompound(i);
            if(sat.hasUUID("launch")&&launch.equals(sat.getUUID("launch")))return i+1;
        }
        return list.size()+1;
    }
    static int active(CompoundTag t,String service){
        var list=fleet(t);
        for(int i=list.size()-1;i>=0;i--){
            var sat=list.getCompound(i);
            if(!sat.getBoolean("stowed")&&sat.getString("service").equals(service))return i+1;
        }
        if(!t.contains(FLEET)){
            int n=Math.max(0,t.getInt("repetidor"));
            if("repetidor".equals(service))return n;
            if("espia".equals(service)&&t.getBoolean("espia"))return n+1;
        }
        return 0;
    }
    static boolean thermal(CompoundTag t){return active(t,"termica")!=0;}
    static String serial(int id){return "SAT-"+(id<10?"00":id<100?"0":"")+id;}
    static String label(String key){
        return switch(key){
            case "termica"->"Cámara térmica";
            case "repetidor"->"Repetidor";
            case "espia"->"Observador";
            default->"Sin servicio";
        };
    }
    // Misma vuelta de doce minutos que el reloj de la estación. Una ventana distinta por matrícula.
    static long approach(long now,int id){
        long local=Math.floorMod(now-(long)id*2340,ORBIT);
        return local<WINDOW?now:now+ORBIT-local;
    }
    static void phase(CompoundTag y,String state,long start,long duration){
        y.putString("phase",state);y.putLong("start",start);y.putLong("end",start+duration);
    }
    static boolean reserve(CompoundTag t,int id,boolean manual,long now){
        var y=yard(t);var list=fleet(t);
        if(!y.getString("phase").isEmpty()||id<1||id>list.size())return false;
        var sat=list.getCompound(id-1);if(sat.getBoolean("stowed"))return false;
        y.putInt("id",id);y.putString("service",sat.getString("service"));
        y.putBoolean("manual",manual);y.putInt("pins",0);y.remove("log");y.remove("autoRelease");y.remove("prepaid");y.remove("fault");
        phase(y,"hold",now,approach(now,id)-now);
        return true;
    }
    private static void offline(CompoundTag t,CompoundTag sat,long now){
        sat.putBoolean("stowed",true);
        switch(sat.getString("service")){
            case "repetidor"->{
                int n=Math.max(1,t.getInt("repetidor")),charge=Math.max(0,t.getInt("satFE"))/n;
                sat.putInt("charge",charge);Book.inc(t,"satFE",-charge);t.putInt("repetidor",n-1);
                if(n==1||!Worlds.coverage(now,n-1)||t.getInt("satFE")<=0){
                    t.putBoolean("signal",false);t.putInt("continuous",0);
                }
            }
            case "espia"->t.putBoolean("espia",active(t,"espia")>0);
        }
    }
    private static void online(CompoundTag t,CompoundTag sat,boolean flown,long now){
        if(!sat.getBoolean("stowed"))return;
        sat.remove("stowed");
        if(flown){
            Book.inc(sat,"flights",1);
            sat.putLong("lastFlight",now);
            var log=sat.getList("history",Tag.TAG_STRING);
            if(log.size()>=4)log.remove(0);
            log.add(StringTag.valueOf(sat.getString("service")));sat.put("history",log);
        }
        switch(sat.getString("service")){
            case "repetidor"->{
                Book.inc(t,"repetidor",1);Book.inc(t,"satFE",sat.getInt("charge"));
                t.putBoolean("radio",true); // La cobertura real se recalcula en Worlds.
            }
            case "espia"->t.putBoolean("espia",true);
        }
        sat.remove("charge");
    }
    private static void idle(CompoundTag y,long now,String reason){
        phase(y,"",now,0);y.putString("log",reason);
        y.remove("autoRelease");y.remove("prepaid");y.remove("target");y.putInt("pins",0);
    }
    static void advance(CompoundTag t,long now,boolean ready){
        var y=t.getCompound("yard");var phase=y.getString("phase");
        if(phase.isEmpty()||now<y.getLong("end"))return;
        int id=y.getInt("id");var list=fleet(t);
        if(id<1||id>list.size()){idle(y,now,"Matrícula ausente");return;}
        var sat=list.getCompound(id-1);
        switch(phase){
            case "hold"->{
                boolean eva=y.getBoolean("manual");
                int cost=eva?MANUAL:AUTO;
                if(!ready){idle(y,now,"Paso perdido · revisá la grúa y su bastidor");return;}
                if(t.getInt("issFE")<cost){idle(y,now,"Paso perdido · faltan FE en la ISS");return;}
                if(sat.getBoolean("stowed")){idle(y,now,"La nave ya está en el muelle");return;}
                Book.inc(t,"issFE",-cost);
                offline(t,sat,now);
                phase(y,"reach",now,200);
            }
            case "reach"->{
                if(!ready){online(t,sat,false,now);idle(y,now,"Brazo sin apoyo · reintentá en otra pasada");}
                else if(y.getBoolean("manual"))phase(y,"eva",now,2400);
                else phase(y,"fold",now,120);
            }
            case "eva"->{online(t,sat,false,now);idle(y,now,"Sin anclajes a tiempo · satélite en servicio");}
            case "fold"->{phase(y,"dock",now,0);y.putString("log","Paneles recogidos · acople firme");}
            case "refit"->{
                String target=y.getString("target");
                if(!SERVICES.contains(target)){phase(y,"dock",now,0);return;}
                sat.putString("service",target);y.putString("service",target);
                y.putString("template",target);y.remove("target");
                y.putString("log","Montaje verificado · plantilla guardada");
                if(y.getBoolean("autoRelease")&&ready)phase(y,"release",now,200);
                else phase(y,"dock",now,0);
            }
            case "release"->{
                if(!ready){phase(y,"dock",now,0);y.putBoolean("prepaid",true);
                    y.putString("log","Repará el brazo · salida ya pagada");return;}
                online(t,sat,true,now);idle(y,now,serial(id)+" · "+label(sat.getString("service"))+" en órbita");
            }
        }
    }
    // Nunca forzar chunks por una imagen de telemetría. El servicio lógico no depende de la entidad.
    private static void sync(ServerLevel orbit,CompoundTag t,String team,String key){
        int id=active(t,key);String slot="probe_"+key;
        if(!t.hasUUID(slot)&&id>0){
            var pos=Book.iss(t).offset(OFFSETS.get(key));
            if(!loaded(orbit,pos)||!orbit.getWorldBorder().isWithinBounds(pos))return;
            Craft c=Craft.spawn(orbit,team,"orb_"+key,pos);
            if(!c.isAddedToWorld())return;
            c.noPhysics=true;c.setNoGravity(true);c.age=160;c.getEntityData().set(Craft.TIME,160);
            t.putUUID(slot,c.getUUID());
        }
        if(t.hasUUID(slot)&&orbit.getEntity(t.getUUID(slot)) instanceof Craft c&&c.team.equals(team)&&c.payload()){
            c.getEntityData().set(Craft.LATERAL,(float)id);
            c.setInvisible(id==0);
        }
    }
    static void tick(MinecraftServer server,String team,CompoundTag t,long time){
        if(!t.contains(FLEET)&&t.getInt("repetidor")==0&&!t.getBoolean("espia"))return;
        var orbit=server.getLevel(Orbital.ORBIT);
        if(orbit==null)return;
        migrate(t,"");legacyArm(orbit,t);
        var y=t.getCompound("yard");
        if(!y.getString("phase").isEmpty()){
            var arm=arm(t);
            // Un sector descargado conserva el último estado confirmado del bastidor.
            boolean known=arm!=null&&loaded(orbit,arm)&&loaded(orbit,arm.west(3));
            if(known)y.putBoolean("fault",!intact(orbit,arm));
            advance(t,time,arm!=null&&!y.getBoolean("fault"));
        }
        for(String key:SERVICES)sync(orbit,t,team,key);
    }
    static void show(ProjectBoard b){migrate(b.t,"");OrbitalYardDesk.show(b);}
}
