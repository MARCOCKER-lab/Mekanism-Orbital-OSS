package ar.orbital;

import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

final class Book extends SavedData {
    CompoundTag teams=new CompoundTag();
    int next;
    static Book load(CompoundTag root){
        Book b=new Book();
        b.next=root.getInt("next");b.teams=root.getCompound("teams");
        // Partidas previas al registro independiente de la plataforma de Dragon.
        for(String key:b.teams.getAllKeys()){
            CompoundTag t=b.teams.getCompound(key);
            if(t.getBoolean("dragon")&&t.contains("home",Tag.TAG_LONG)&&!t.contains("dragonHome")){
                t.putLong("dragonHome",t.getLong("home"));
                b.setDirty();
            }
        }
        return b;
    }
    public CompoundTag save(CompoundTag root){
        root.putInt("version",1);root.putInt("next",next);root.put("teams",teams);return root;
    }
    static Book get(MinecraftServer server){
        return server.overworld().getDataStorage().computeIfAbsent(Book::load,Book::new,"mekorbital_v1");
    }
    CompoundTag read(String team){
        if(!teams.contains(team)){
            CompoundTag t=new CompoundTag();t.putInt("x",next++*2048);t.putUUID("id",UUID.randomUUID());
            teams.put(team,t);setDirty();
        }
        return teams.getCompound(team);
    }
    static CompoundTag data(Machine m){
        Book b=get(m.getLevel().getServer());b.setDirty();return b.read(m.team);
    }
    static BlockPos iss(CompoundTag t){return new BlockPos(t.getInt("x"),128,0);}
    static BlockPos ship(CompoundTag t){return new BlockPos(t.getInt("x"),128,512);}
    static BlockPos site(CompoundTag t){return BlockPos.of(t.getLong("site"));}
    static void inc(CompoundTag t,String k,int d){t.putInt(k,t.getInt(k)+d);}
    static boolean station(CompoundTag t){return t.getInt("iss")>=7&&t.getInt("issFE")>0&&t.getInt("issO2")>0&&t.getInt("issFilter")>0&&t.getBoolean("seal");}
    static int units(String k){
        return switch(k){
            case "repetidor"->2;case "espia"->3;case "telescopio"->4;case "pulso_ficticio"->6;
            case "iss_nodo","iss_cupula"->10;
            case "iss_reciclaje","iss_lab"->14;
            case "iss_esclusa","muelle","tanque_aux","capsula","expedicion","nodo_lunar","garaje","red_lunar","excavadora","camion","cisterna"->16;
            default->12;
        };
    }
    static final List<String> station=List.of("iss_centro","iss_nodo","iss_energia","iss_reciclaje","iss_habitat","iss_habitat","iss_esclusa");
    static final List<String> cargo=List.of("repetidor","telescopio","espia","pulso_ficticio","l01","iss_centro","iss_nodo","iss_energia","iss_reciclaje","iss_habitat","iss_esclusa","iss_radio","iss_lab","iss_cupula","muelle","tanque_aux","cisterna","capsula","expedicion","huerta","red_lunar","nodo_lunar","garaje","radio_lunar","planta","tractor","excavadora","camion","habitat_lunar","lab_lunar","taller_lunar","prospector");
    static boolean surface(String k){return cargo.indexOf(k)>=cargo.indexOf("huerta");}
}
