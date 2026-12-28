package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static ar.orbital.OrbitalYard.*;
import static ar.orbital.OrbitalYardDesk.*;

/** Operaciones físicas sobre los tres últimos bastidores del muelle. */
@Mod.EventBusSubscriber(modid=Orbital.MOD)
public final class OrbitalYardEva {
    private OrbitalYardEva(){}

    private static void hud(ServerPlayer p,String text){
        p.displayClientMessage(Component.literal("§bISS §7· §f"+text),true);
    }
    private static void confirmed(ServerPlayer p,BlockPos pos,String message){
        Book.get(p.server).setDirty();
        p.level().playSound(null,pos,SoundEvents.IRON_TRAPDOOR_CLOSE,SoundSource.BLOCKS,.5f,1.35f);
        hud(p,message);
    }
    static boolean latch(CompoundTag y,int mask,long now){
        if((mask!=1&&mask!=2)||!y.getString("phase").equals("eva")||now>=y.getLong("end"))return false;
        int pins=y.getInt("pins");
        if((pins&mask)!=0)return false;
        y.putInt("pins",pins|mask);
        if((pins|mask)==3)phase(y,"fold",now,120);
        return true;
    }
    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickBlock e){
        if(e.getHand()!=InteractionHand.MAIN_HAND||e.getLevel().dimension()!=Orbital.ORBIT)return;
        var pos=e.getPos();var state=e.getLevel().getBlockState(pos);
        boolean chart=state.is(Orbital.block("orb_rack_orbita"))&&e.getItemStack().is(Orbital.item("manual"));
        if(!chart&&!state.is(Orbital.block("bastidor")))return;
        if(!(e.getEntity() instanceof ServerPlayer p)||p.isSpectator()||p.isPassenger()||!p.isAlive()
            ||!p.canReach(pos,0)||!p.level().mayInteract(p,pos)||!p.level().getWorldBorder().isWithinBounds(pos))return;
        var book=Book.get(p.server);
        var t=book.teams.getCompound(Worlds.team(p));var base=arm(t);
        boolean en=p.getLanguage().startsWith("en");
        if(chart){
            int room=OrbitalStation.roomAt(t,pos);
            if(room<0||!"iss_cupula".equals(OrbitalStation.type(t,room)))return;
            e.setCancellationResult(InteractionResult.CONSUME);e.setCanceled(true);
            cupola(p,t,base,en);return;
        }
        if(base==null||pos.getY()!=base.getY()||pos.getZ()!=base.getZ())return;
        int port=base.getX()-pos.getX();
        if(port<1||port>3)return;
        var hand=p.getMainHandItem();
        if(port==2&&!hand.isEmpty()&&!hand.is(Orbital.item("sensores"))||port!=2&&!hand.isEmpty())return;
        e.setCancellationResult(InteractionResult.CONSUME);e.setCanceled(true);
        if(!p.isCreative()&&!Gear.eva(p)){
            hud(p,en?"A complete EVA suit is required.":"Necesitás el traje EVA completo.");return;
        }
        if(!intact(p.serverLevel(),base)){
            hud(p,en?"Check crane and three frames.":"Revisá la grúa y los tres bastidores.");return;
        }
        var y=yard(t);
        if(port==2){
            if(y.getBoolean("instrument")){
                hud(p,y.getBoolean("calibrated")?(en?"Sensor online":"Sensor en línea")
                    :(en?"Test at the ISS console.":"Probalo en la consola de la ISS."));return;
            }
            if(!hand.is(Orbital.item("sensores"))||!Stores.material(hand)){
                hud(p,en?"Install Sensors here.":"Instalá Sensores acá.");return;
            }
            if(!p.isCreative()){hand.shrink(1);p.getInventory().setChanged();}
            y.putBoolean("instrument",true);
            confirmed(p,pos,en?"Connected · test from the cupola.":"Conectado · probalo desde la cúpula.");
        }else{
            long now=p.server.overworld().getGameTime();
            if(!latch(y,port==1?1:2,now)){
                hud(p,en?"No open latch at this mount.":"Este anclaje no está esperando cierre.");return;
            }
            String text=y.getInt("pins")==3?(en?"Secured · folding panels.":"Acople firme · plegando paneles.")
                :(en?"Next mount · ":"Otro anclaje · ")+base.west(port==1?3:1).toShortString();
            confirmed(p,pos,text);
        }
    }
    private static void cupola(ServerPlayer p,CompoundTag t,BlockPos base,boolean en){
        var y=yard(t);var list=fleet(t);long now=p.server.overworld().getGameTime();
        if(y.getBoolean("instrument")&&!y.getBoolean("calibrated")&&!p.isShiftKeyDown()){
            if(!intact(p.serverLevel(),base)||t.getInt("issFE")<4000){
                hud(p,en?"Check mount and 4 kFE.":"Revisá el soporte y los 4 kFE.");return;
            }
            Book.inc(t,"issFE",-4000);y.putBoolean("calibrated",true);
            Book.get(p.server).setDirty();
            hud(p,en?"Sensor online · thermal refit enabled.":"Sensor en línea · cámara térmica habilitada.");return;
        }
        if(list.isEmpty()){hud(p,en?"No satellites to track.":"No hay satélites que seguir.");return;}
        if(!y.getString("phase").isEmpty()){
            hud(p,serial(y.getInt("id"))+(en?" · See shipyard at ISS console.":" · Consultá Astillero en el núcleo."));return;
        }
        int id=pick(p,t);
        if(!p.isShiftKeyDown()){
            id=p.getPersistentData().contains("moYardChoice")?id%list.size()+1:id;
            select(p,t,id);
            String key=list.getCompound(id-1).getString("service");
            plot(p,t,y,id,now);
            boolean last=key.equals("repetidor")&&t.getInt("repetidor")==1;
            String hint=last?(en?"Last relay · link will drop":"Último repetidor · se corta el enlace")
                :(en?"Sneak · reserve 48 kFE":"Agachate · reservar 48 kFE");
            hud(p,(en?"South window · ":"Ventana sur · ")+serial(id)+" · "+name(key,en)+" · "+remaining(approach(now,id)-now)+" · "+hint);return;
        }
        if(!intact(p.serverLevel(),base)){
            hud(p,en?"Check dock and crane.":"Revisá el muelle y la grúa.");return;
        }
        if(reserve(t,id,false,now)){
            plot(p,t,y,id,now);
            hud(p,serial(id)+(en?" · Arm reserved · look south.":" · Brazo reservado · mirá al sur."));
        }
    }
    static void plot(ServerPlayer p,CompoundTag t,CompoundTag y,int id,long now){
        for(int i=0;i<t.getInt("rooms");i++)if(OrbitalStation.type(t,i).equals("iss_cupula")){
            y.putLong("plotDome",OrbitalStation.center(t,i).asLong());break;
        }
        y.putInt("plotId",id);y.putLong("plotUntil",now+300);
        y.putString("plotService",fleet(t).getCompound(id-1).getString("service"));
        y.putLong("plotAt",approach(now,id));Book.get(p.server).setDirty();
    }
    @SubscribeEvent public static void inspect(PlayerInteractEvent.EntityInteract e){
        if(e.getHand()!=InteractionHand.MAIN_HAND||!(e.getTarget() instanceof Craft c)||!c.payload()
            ||c.level().dimension()!=Orbital.ORBIT||!SERVICES.contains(c.type().substring(4)))return;
        if(!(e.getEntity() instanceof ServerPlayer p)||!p.canReach(c,0)||!Worlds.team(p).equals(c.team))return;
        e.setCancellationResult(InteractionResult.CONSUME);e.setCanceled(true);
        String key=c.type().substring(4);
        int id=active(Book.get(p.server).teams.getCompound(c.team),key);
        if(id<=0)return;
        boolean en=p.getLanguage().startsWith("en");
        hud(p,serial(id)+" · "+name(key,en)+(c.age<160?(en?" · Deploying":" · Desplegando"):(en?" · In orbit":" · En órbita")));
    }
}
