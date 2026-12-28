package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Cada estación se asocia a un bloque físico. No se mantiene cargada la ruta. */
@Mod.EventBusSubscriber(modid=Orbital.MOD)
public final class OrbitalOpticsField {
    static final String RAD="radiator", A="dishA", B="dishB";
    private static final String[] SITES={RAD,A,B};
    private OrbitalOpticsField(){}

    static CompoundTag data(CompoundTag t){return t.getCompound("optics");}
    static CompoundTag create(CompoundTag t){
        if(!t.contains("optics",Tag.TAG_COMPOUND))t.put("optics",new CompoundTag());
        return data(t);
    }
    static BlockPos at(CompoundTag n,String slot){
        return n.contains(slot,Tag.TAG_LONG)?BlockPos.of(n.getLong(slot)):null;
    }
    static boolean loaded(ServerLevel moon,BlockPos p){
        return moon.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null;
    }
    private static boolean outside(ServerLevel moon,BlockPos p){
        return moon.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.getX(),p.getZ())<=p.getY()+1
                &&moon.getBlockState(p.below()).isFaceSturdy(moon,p.below(),Direction.UP);
    }
    static void detach(CompoundTag n,String slot){
        n.remove(slot);n.remove(slot+"Blocked");
        if(!RAD.equals(slot)){
            n.remove("seconds");n.remove("quality");
        }
    }
    // En un sector no cargado persiste la última lectura física. El Sol se evalúa
    // en la posición del aparato, independientemente de dónde esté el jugador.
    static void refresh(ServerLevel moon,CompoundTag n){
        for(String key:SITES){
            BlockPos p=at(n,key);
            if(p==null||!loaded(moon,p))continue;
            if(!moon.getBlockState(p).is(Orbital.block(key.equals(RAD)?"radiador":"antena"))){
                detach(n,key);
                continue;
            }
            boolean blocked=!outside(moon,p);
            if(blocked!=n.getBoolean(key+"Blocked"))n.putBoolean(key+"Blocked",blocked);
        }
    }
    static boolean ready(CompoundTag n,String key){
        return at(n,key)!=null&&!n.getBoolean(key+"Blocked");
    }
    static String attach(ServerLevel moon,Book book,String team,BlockPos p,boolean radiator,boolean en){
        var t=book.teams.getCompound(team);
        if(!t.getBoolean("camp")||!t.contains("site",Tag.TAG_LONG))return en?"Deploy M-01 first":"Primero instalá la M-01";
        if(!loaded(moon,p)||!moon.getBlockState(p).is(Orbital.block(radiator?"radiador":"antena")))
            return en?"Device missing":"Equipo ausente";
        for(String id:book.teams.getAllKeys()){
            var n=data(book.teams.getCompound(id));
            for(String key:SITES)if(p.equals(at(n,key))){
                if(!id.equals(team))return en?"Linked to another crew":"Ya pertenece a otro equipo";
                if(!radiator&&n.contains("seconds"))return en?"Wait for recording to end":"Esperá a que termine la observación";
                detach(n,key);book.setDirty();
                return en?"Link removed":"Vínculo retirado";
            }
        }
        if(!t.getBoolean(radiator?"taller_lunar":"radio_lunar"))
            return en?(radiator?"Install the lunar workshop":"Install the lunar radio module"):
                    (radiator?"Instalá el taller lunar":"Instalá el módulo de radio lunar");
        if(Book.site(t).distSqr(p)>1600*1600)return en?"Outside colony range · max 1600 m":"Fuera del radio de la colonia · máximo 1600 m";
        if(!outside(moon,p))return en?"Requires a solid support and clear sky":"Apoyá el equipo en un bloque sólido y dejá libre el cielo";
        if(!radiator&&!Moon.far(p.getX()))return (en?"Find the far side at X ":"Buscá la cara oculta en X ")+farStart(p.getX());
        var n=create(t);
        String key=radiator?RAD:at(n,A)==null?A:B;
        if(at(n,key)!=null)return en?"Unlink a device at the terminal first":"Sin espacio · quitá un vínculo desde la terminal";
        BlockPos other=at(n,key.equals(A)?B:A);
        if(!radiator&&other!=null&&distance(other,p)<16)return en?"Place antennas at least 16 m apart":"Separá al menos 16 m las antenas";
        n.putLong(key,p.asLong());n.remove(key+"Blocked");book.setDirty();
        return (radiator?(en?"Radiator":"Radiador"):(en?"Antenna ":"Antena ")+(key.equals(A)?"A":"B"))
                +(en?" · linked at ":" · enlace en ")+p.toShortString();
    }
    static int farStart(int x){
        if(Moon.far(x))return x;
        int origin=x-Math.floorMod(x+1024,2048)+1024;
        return origin+(x<origin?-513:513);
    }
    static int distance(BlockPos a,BlockPos b){
        return (int)Math.hypot(a.getX()-b.getX(),a.getZ()-b.getZ());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void link(PlayerInteractEvent.RightClickBlock e){
        if(e.getLevel().dimension()!=Orbital.MOON||e.getHand()!=InteractionHand.MAIN_HAND
                ||!e.getItemStack().isEmpty()||!e.getEntity().isShiftKeyDown()||e.getEntity().isSpectator()
                ||!e.getEntity().mayBuild()||e.getUseBlock()==Event.Result.DENY)return;
        var p=e.getPos();
        if(!e.getLevel().getChunkSource().hasChunk(p.getX()>>4,p.getZ()>>4))return;
        var state=e.getLevel().getBlockState(p);
        boolean radiator=state.is(Orbital.block("radiador"));
        if(!radiator&&!state.is(Orbital.block("antena")))return;
        if(e.getEntity() instanceof ServerPlayer sp){
            var l=sp.serverLevel();
            if(!l.mayInteract(sp,p))return;
            String reason=attach(l,Book.get(sp.server),Worlds.team(sp),p,radiator,sp.getLanguage().startsWith("en"));
            sp.displayClientMessage(Component.literal(reason),true);
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void removed(BlockEvent.BreakEvent e){
        if(!(e.getLevel() instanceof ServerLevel l)||l.dimension()!=Orbital.MOON
                ||!e.getState().is(Orbital.block("antena"))&&!e.getState().is(Orbital.block("radiador")))return;
        Book b=Book.get(l.getServer());
        for(String id:b.teams.getAllKeys()){
            var n=data(b.teams.getCompound(id));
            for(String key:SITES)if(e.getPos().equals(at(n,key))){
                detach(n,key);b.setDirty();
            }
        }
    }
    static boolean busy(ServerLevel moon,BlockPos center){
        // Sólo cuentan las máquinas que están trabajando realmente, no las paradas
        // por falta de FE ni las que quedaron sin simular en chunks descargados.
        for(int x=(center.getX()-24)>>4;x<=(center.getX()+24)>>4;x++)
            for(int z=(center.getZ()-24)>>4;z<=(center.getZ()+24)>>4;z++){
                var c=moon.getChunkSource().getChunkNow(x,z);
                if(c==null)continue;
                for(var entity:c.getBlockEntities().values())
                    if(entity instanceof Machine m&&m.live&&!m.paused&&m.getBlockPos().distSqr(center)<=24*24)
                        return true;
            }
        return false;
    }
}
