package ar.orbital;

import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraft.server.level.ServerPlayer;

final class Wire {
    private static final String VERSION="11";
    static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(Orbital.id("control"),()->VERSION,VERSION::equals,VERSION::equals);
    record Press(int menu,String key){}
    record Check(int menu,String key,String reason){}
    // Evitar cargar clases del cliente en un servidor dedicado.
    private static final class ClientCheck {
        static void receive(Check reply){
            var player=net.minecraft.client.Minecraft.getInstance().player;
            if(player!=null&&player.containerMenu instanceof Panel p&&p.containerId==reply.menu){
                p.checked=reply.key;p.preflight=reply.reason;
            }
        }
    }
    static void init(){
        Microgravity.init();
        DragonAssist.register();
        CHANNEL.messageBuilder(Press.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder((msg,buf)->{buf.writeVarInt(msg.menu);buf.writeUtf(msg.key,64);})
            .decoder(buf->new Press(buf.readVarInt(),buf.readUtf(64)))
            .consumerMainThread((msg,ctx)->{
                ServerPlayer sp=ctx.get().getSender();
                if(sp!=null&&sp.containerMenu instanceof Panel p && p.containerId==msg.menu&&p.stillValid(sp)){
                    if(msg.key.startsWith("check/"))p.preflight(sp,msg.key.substring(6));
                    else if(msg.key.startsWith("pr/"))ProjectLink.request(p,sp,msg.key.substring(3));
                    else if(msg.key.equals("upgrades/open")||msg.key.equals("upgrades/close"))
                        p.upgrading=p.upgradeInput!=null&&msg.key.equals("upgrades/open");
                    else p.machine.press(sp,msg.key);
                }
            }).add();
        CHANNEL.messageBuilder(SuitTelemetry.class,1,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(SuitTelemetry::write)
            .decoder(SuitTelemetry::read)
            .consumerMainThread((msg,ctx)->EvaHud.receive(msg)).add();
        CHANNEL.messageBuilder(Check.class,2,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg,buf)->{buf.writeVarInt(msg.menu);buf.writeUtf(msg.key,64);buf.writeUtf(msg.reason,512);})
            .decoder(buf->new Check(buf.readVarInt(),buf.readUtf(64),buf.readUtf(512)))
            .consumerMainThread((msg,ctx)->ClientCheck.receive(msg)).add();
        RemotePanel.register();
        ProjectLink.register();
    }
}
