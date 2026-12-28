package ar.orbital;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;

/** Lectura privada de la plataforma. La ventana y sus ranuras siempre pertenecen al escritorio. */
record RemotePanel(int menu,BlockPos desk,String checked,String reason,Report pad) {
    record Part(String key,int required,int available){}
    record Report(int channel,BlockPos control,BlockPos axis,String vehicle,String mission,String status,
                  int countdown,int flight,boolean automatic,boolean cancel,int energy,int water,int lox,int fuel,
                  int oxygen,List<String> options,List<Part> manifest,int requiredFuel,int requiredLox,int reserve,
                  BoosterRecovery.Phase recovery,int elapsed,int clearance,int captureCost,String booster,String failure){}

    static void register(){
        Wire.CHANNEL.messageBuilder(RemotePanel.class,5,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(RemotePanel::write).decoder(RemotePanel::read)
            .consumerMainThread((msg,ctx)->Client.receive(msg)).add();
    }

    private static final class Client {
        static void receive(RemotePanel msg){
            var mc=net.minecraft.client.Minecraft.getInstance();
            if(mc.player!=null&&mc.screen instanceof PanelScreen screen&&screen.remote
                    &&mc.player.containerMenu==screen.getMenu()&&screen.getMenu().containerId==msg.menu
                    &&screen.m.getBlockPos().equals(msg.desk))screen.link.receive(screen,msg);
        }
    }

    void write(FriendlyByteBuf b){
        b.writeVarInt(menu);b.writeBlockPos(desk);b.writeUtf(checked,64);b.writeUtf(reason,512);
        b.writeBoolean(pad!=null);
        if(pad==null)return;
        b.writeVarInt(pad.channel);b.writeBlockPos(pad.control);b.writeBlockPos(pad.axis);
        b.writeUtf(pad.vehicle,64);b.writeUtf(pad.mission,64);b.writeUtf(pad.status,512);
        b.writeVarInt(pad.countdown);b.writeVarInt(pad.flight);b.writeBoolean(pad.automatic);b.writeBoolean(pad.cancel);
        b.writeVarInt(pad.energy);b.writeVarInt(pad.water);b.writeVarInt(pad.lox);b.writeVarInt(pad.fuel);b.writeVarInt(pad.oxygen);
        b.writeCollection(pad.options,(buf,key)->buf.writeUtf(key,64));
        b.writeCollection(pad.manifest,(buf,item)->{
            buf.writeUtf(item.key,64);buf.writeVarInt(item.required);buf.writeVarInt(item.available);
        });
        b.writeVarInt(pad.requiredFuel);b.writeVarInt(pad.requiredLox);b.writeVarInt(pad.reserve);
        b.writeEnum(pad.recovery);b.writeVarInt(pad.elapsed);b.writeVarInt(pad.clearance);b.writeVarInt(pad.captureCost);
        b.writeUtf(pad.booster,64);b.writeUtf(pad.failure,512);
    }

    static RemotePanel read(FriendlyByteBuf b){
        int menu=b.readVarInt();
        var desk=b.readBlockPos();
        String checked=b.readUtf(64),reason=b.readUtf(512);
        Report report=b.readBoolean()?new Report(b.readVarInt(),b.readBlockPos(),b.readBlockPos(),
            b.readUtf(64),b.readUtf(64),b.readUtf(512),b.readVarInt(),b.readVarInt(),b.readBoolean(),b.readBoolean(),
            b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),
            b.readList(buf->buf.readUtf(64)),
            b.readList(buf->new Part(buf.readUtf(64),buf.readVarInt(),buf.readVarInt())),
            b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readEnum(BoosterRecovery.Phase.class),
            b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readUtf(64),b.readUtf(512)):null;
        return new RemotePanel(menu,desk,checked,reason,report);
    }

    // Las comprobaciones pertenecen a una ventana. Si alguien resintoniza a mitad de la
    // operación, la orden de vuelo no se puede aplicar a la plataforma nueva.
    private static final Map<Panel,Session> sessions=new WeakHashMap<>();
    private static final class Session {
        long lastRead=Long.MIN_VALUE,expires;
        BlockPos control;
        int channel;
        String mission="",vehicle="";
        UUID serial;
        void clear(){mission="";}
        void approve(Machine pad,String key,long now){
            control=pad.getBlockPos();channel=pad.state.getInt("frequency");
            vehicle=pad.vehicle;serial=serial(pad);mission=key;expires=now+60;
        }
        private UUID serial(Machine pad){
            return pad.state.hasUUID("vehicle")?pad.state.getUUID("vehicle"):null;
        }
        boolean valid(Machine pad,String key,long now){
            return !mission.isEmpty()&&key.equals(mission)&&pad.getBlockPos().equals(control)&&now<=expires
                &&pad.state.getInt("frequency")==channel&&pad.vehicle.equals(vehicle)&&Objects.equals(serial,serial(pad));
        }
    }
    private static boolean supported(String key){
        return key.equals("luna")||key.equals("robot")||Book.cargo.contains(key);
    }
    private static boolean automatic(Machine pad,Machine desk){
        return pad.state.contains("remoteDesk")&&pad.state.getLong("remoteDesk")==desk.getBlockPos().asLong();
    }
    private static boolean canCancel(Machine pad,Machine desk,ServerPlayer player){
        return automatic(pad,desk)&&supported(pad.mission)&&!Launch.dragon(pad.vehicle)
                &&Worlds.actions(pad).contains("abortar")&&Worlds.flightPermission(pad,player,"abortar").isEmpty();
    }

    static void press(Machine desk,ServerPlayer player,String action){
        if(!desk.kind().equals("escritorio")||desk.isRemoved()||player.isSpectator())return;
        boolean scan=action.equals("remote/scan"),abort=action.equals("remote/abortar");
        boolean check=action.startsWith("remote/check/"),launch=action.startsWith("remote/launch/");
        if(!scan&&!check&&!launch&&!abort)return;
        String key=check||launch?action.substring(action.lastIndexOf('/')+1):"";
        if((check||launch)&&(!supported(key)||!action.equals((check?"remote/check/":"remote/launch/")+key)))return;
        if(!(player.containerMenu instanceof Panel menu)||menu.machine!=desk||!menu.stillValid(player))return;
        Session session=sessions.computeIfAbsent(menu,k->new Session());
        long now=player.level().getGameTime();
        if(check||scan){
            if(session.lastRead==now)return;
            session.lastRead=now;
            session.clear();
        }
        Machine pad=Frequencies.remotePad(desk,player);
        String reason="";
        if(pad==null)reason="Revisá el equipo, la frecuencia y el enlace local.";
        else if(abort){
            if(canCancel(pad,desk,player)){
                Worlds.action(pad,player,"abortar");
                pad.sync();
            }else reason="No tenés una cuenta a cargo en este escritorio.";
        }else if(check||launch){
            if(Launch.dragon(pad.vehicle)||!Worlds.actions(pad).contains(key))reason="Misión no disponible en esta plataforma.";
            else if(check){
                reason=Launch.remoteCheck(pad,player,key);
                if(reason.isEmpty())session.approve(pad,key,now);
            }else if(!session.valid(pad,key,now))reason="Repetí el prevuelo de la plataforma.";
            else reason=Launch.remote(pad,desk,player,key);
        }
        if(abort||launch||pad==null)session.clear();
        if(player.connection==null)return;
        Report report=pad==null?null:report(pad,desk,player,key);
        Wire.CHANNEL.send(PacketDistributor.PLAYER.with(()->player),
            new RemotePanel(menu.containerId,desk.getBlockPos(),key,reason,report));
    }

    private static Report report(Machine pad,Machine desk,ServerPlayer player,String key){
        var options=Launch.dragon(pad.vehicle)?List.<String>of():Worlds.actions(pad).stream().filter(RemotePanel::supported).toList();
        List<Part> parts=new ArrayList<>();
        if(options.contains(key))Launch.manifest(pad,key,Book.data(pad)).forEach((id,n)->parts.add(new Part(id,n,pad.store.count(id))));
        var s=pad.store;
        // El operador puede estar a cien bloques. Su cliente no tiene por qué cargar la torre.
        int fuel=options.contains(key)?Launch.fuelMB(pad,key):0;
        int transfer=fuel>0&&key.equals("cisterna")?Math.min(16000,Math.max(0,96000-Book.data(pad).getInt("ch4"))):0;
        int reserve=fuel>0?Math.max(0,fuel-Launch.fuel(pad,key)*1000):0;
        return new Report(pad.state.getInt("frequency"),pad.getBlockPos(),Frames.axis(pad),pad.vehicle,pad.mission,
            pad.status,pad.countdown,pad.flight,automatic(pad,desk),canCancel(pad,desk,player),
            s.fe,s.fluid[0],s.fluid[1],s.fluid[Launch.light(pad.vehicle)?3:2],s.gas[0],options,parts,fuel,fuel+transfer,reserve,
            Launch.light(pad.vehicle)?BoosterRecovery.Phase.IDLE:BoosterRecovery.phase(pad),BoosterRecovery.ticks(pad),
            pad.state.contains("boosterClearance")?pad.state.getInt("boosterClearance"):BoosterConfig.clearance(),
            pad.state.contains("boosterCapture")?pad.state.getInt("boosterCapture"):BoosterConfig.captureFE(),
            BoosterRecovery.serial(pad),BoosterRecovery.failure(pad));
    }
}
