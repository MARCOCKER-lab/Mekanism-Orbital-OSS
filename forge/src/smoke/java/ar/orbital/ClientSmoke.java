package ar.orbital;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;

@Mod.EventBusSubscriber(modid=Orbital.MOD,value=Dist.CLIENT)
public class ClientSmoke {
    static int step,wait,ticks;
    static final BlockPos pos=new BlockPos(0,-57,7);
    static volatile boolean built,started,padDone,stayDone;
    static volatile BlockPos padStar,padFalcon;
    static volatile java.util.UUID campaignPilot;
    static void center(Minecraft mc,net.minecraft.server.MinecraftServer server,java.util.UUID id,int i,double dx,double dy,double dz,float yaw,float pitch){
        server.execute(()->{
            var p=server.getPlayerList().getPlayer(id);
            var t=Book.get(server).read(Worlds.team(p));var o=OrbitalStation.center(t,i);
            p.getAbilities().flying=true;p.onUpdateAbilities();
            p.teleportTo(p.serverLevel(),o.getX()+dx,o.getY()+dy,o.getZ()+dz,yaw,pitch);
            p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        });
    }
    static void shot(Minecraft mc,String name){
        Screenshot.grab(mc.gameDirectory,name+".png",mc.getMainRenderTarget(),txt->System.out.println("SHOT "+name));
    }
    @SubscribeEvent public static void speed(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!Boolean.getBoolean("mekorbital.smoke")||Boolean.getBoolean("mekorbital.station")||LunarVisual.enabled()||System.getenv("MEKORBITAL_STUDIO")!=null)return;
        if(campaignPilot!=null&&e.getServer().overworld().getGameTime()%10!=0){
            var p=e.getServer().getPlayerList().getPlayer(campaignPilot);
            campaignPilot=null;
            try{Demo.create(e.getServer(),p,pos);CampaignCheck.run(p,pos);}
            catch(Throwable error){System.out.println("CAMPAIGN FAILED");error.printStackTrace();}
            stayDone=true;
            return;
        }
        for(var p:e.getServer().getPlayerList().getPlayers())if(p.getVehicle() instanceof Craft c&&c.sealed()){
            int loops=c.extra.getBoolean("arrival")&&c.type().equals("dragon_up")?9:49;
            for(int i=0;i<loops&&c.isAlive()&&p.getVehicle()==c;i++)c.advance();
        }
    }
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!Boolean.getBoolean("mekorbital.smoke"))return;
        Minecraft mc=Minecraft.getInstance();
        if(Boolean.getBoolean("mekorbital.station")&&step>1)return;
        if(ticks==0&&!Boolean.getBoolean("mekorbital.station")){org.lwjgl.glfw.GLFW.glfwHideWindow(mc.getWindow().getWindow());mc.options.pauseOnLostFocus=false;}
        if(++ticks%200==0)System.out.println("SMOKE "+step+" "+(mc.screen==null?"world":mc.screen.getClass().getName()));
        if(ticks>7600&&!Boolean.getBoolean("mekorbital.film")){System.out.println("SMOKE TIMEOUT");mc.stop();return;}
        if(mc.getOverlay()!=null)return;
        if(step==0&&mc.screen instanceof TitleScreen&&++wait>25){
            String name=Boolean.getBoolean("mekorbital.station")?"Orbital - Estacion espacial "+System.currentTimeMillis():Boolean.getBoolean("mekorbital.demo")?"Orbital - Primer lanzamiento "+System.currentTimeMillis():"Orbital-"+System.currentTimeMillis();
            step++;wait=0;
            mc.createWorldOpenFlows().createFreshLevel(name,new LevelSettings(name,GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                new WorldOptions(284548L,false,false),a->a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions());
            return;
        }
        var server=mc.getSingleplayerServer();
        if(server==null||mc.player==null||mc.level==null||++wait<(step==810?12:35))return;
        var id=mc.player.getUUID();
        if(Boolean.getBoolean("mekorbital.station")){
            step=2;
            server.execute(()->Demo.station(server,server.getPlayerList().getPlayer(id),pos));
            return;
        }
        if(System.getenv("MEKORBITAL_STUDIO")!=null){Studio.run(mc,server,id);return;}
        if(Boolean.getBoolean("mekorbital.film")){Film.run(mc,server,id);return;}
        if("1".equals(System.getenv("MEKORBITAL_TRACKS"))){TrackVisual.run(mc,server,id);return;}
        if(LunarVisual.enabled()){LunarVisual.run(mc,server,id);return;}
        if(step==1&&"1".equals(System.getenv("MEKORBITAL_PADS"))){
            step=15;wait=0;mc.options.hideGui=true;
            server.execute(()->server.overworld().setDayTime(3300));
            return;
        }
        if("1".equals(System.getenv("MEKORBITAL_CAMPAIGN"))){
            if(step==1){
                step++;wait=0;campaignPilot=id;
            }else if(step==2&&stayDone&&wait>60){
                System.out.println("CAMPAIGN SUITE DONE");step++;
                mc.level.disconnect();mc.clearLevel();mc.stop();
            }
            return;
        }
        if("1".equals(System.getenv("MEKORBITAL_STAY"))){
            if(step==1){
                step++;wait=0;
                server.execute(()->Demo.station(server,server.getPlayerList().getPlayer(id),pos));
            }else if(step==2&&wait>132&&mc.level.dimension()==Orbital.ORBIT){
                mc.options.hideGui=true;step++;wait=0;
                center(mc,server,id,0,.5,.03,-1.5,116,23);
            }else if(step==3&&wait>45){
                shot(mc,"30-centro");step=301;wait=0;center(mc,server,id,0,-1.5,.02,3.5,0,4);
            }else if(step==301&&wait>42){
                shot(mc,"45-anclaje");step=4;wait=0;center(mc,server,id,1,-2.5,.18,-2.6,-42,9);
            }else if(step==4&&wait>40){
                shot(mc,"31-nodo");step++;wait=0;center(mc,server,id,3,.5,.04,2.7,180,12);
            }else if(step==5&&wait>40){
                shot(mc,"32-dormitorio");step++;wait=0;center(mc,server,id,7,3.5,.25,1.7,117,9);
            }else if(step==6&&wait>40){
                shot(mc,"33-lab");step++;wait=0;center(mc,server,id,8,.5,.01,.5,24.734f,22.705f);
            }else if(step==7&&wait>40){
                shot(mc,"34-cupula");step++;wait=0;center(mc,server,id,0,14,54,-63,12.5f,40.7f);
            }else if(step==8&&wait>90){
                shot(mc,"35-exterior");step=801;wait=0;center(mc,server,id,0,.5,73,1,180,89.7f);
            }else if(step==801&&wait>75){
                shot(mc,"36-cenital");step++;wait=0;center(mc,server,id,0,3,70,21,175,74);
            }else if(step==802&&wait>55){
                shot(mc,"37-iss");step++;wait=0;center(mc,server,id,0,.5,.03,4.5,0,2);
            }else if(step==803&&wait>70){
                shot(mc,"38-mamparo");step++;wait=0;
                server.execute(()->{var p=server.getPlayerList().getPlayer(id);StayCheck.gateShot(p,Book.get(server).read(Worlds.team(p)),true);});
            }else if(step==804&&wait>46){
                shot(mc,"39-abierto");step++;wait=0;
                server.execute(()->{var p=server.getPlayerList().getPlayer(id);StayCheck.gateShot(p,Book.get(server).read(Worlds.team(p)),false);});
            }else if(step==805&&wait>39){
                center(mc,server,id,3,.5,.03,-1.5,124,17);step=809;wait=0;
            }else if(step==809&&wait>45){
                shot(mc,"40-litera");step++;wait=0;mc.options.hideGui=false;mc.gui.getChat().clearMessages(false);
                server.execute(()->{var p=server.getPlayerList().getPlayer(id);StayCheck.sleepShot(p,Book.get(server).read(Worlds.team(p)),true);});
            }else if(step==810&&((wait>=16&&mc.player.isSleeping())||wait>60)){
                shot(mc,"41-descanso");step++;wait=0;mc.options.hideGui=true;
                server.execute(()->{var p=server.getPlayerList().getPlayer(id);StayCheck.sleepShot(p,Book.get(server).read(Worlds.team(p)),false);});
            }else if(step==811&&wait>40){
                center(mc,server,id,0,.5,.02,.5,135,36);step=9;wait=0;
            }else if(step==9&&wait>100){
                step++;wait=0;
                server.execute(()->{
                    var p=server.getPlayerList().getPlayer(id);var t=Book.get(server).read(Worlds.team(p));
                    try{StayCheck.run(p,t);}catch(Throwable e1){System.out.println("STAY FAILED");e1.printStackTrace();}
                    try{LeakCheck.run(p,t);}catch(Throwable e1){System.out.println("LEAK FAILED");e1.printStackTrace();}
                    stayDone=true;
                });
            }else if(step==10&&stayDone&&wait>50){
                System.out.println("STAY SUITE DONE");step++;
                mc.level.disconnect();mc.clearLevel();mc.stop();
            }
            return;
        }
        if(Boolean.getBoolean("mekorbital.demo")){
            if(step==1){
                step++;wait=0;
                server.execute(()->{
                    Demo.create(server,server.getPlayerList().getPlayer(id),pos);
                    built=true;
                });
            }else if(step==2&&built&&wait>100){
                shot(mc,"08-demo");mc.options.hideGui=true;step++;wait=0;
                server.execute(()->{var p=server.getPlayerList().getPlayer(id);p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(server.overworld(),10.55,-56.4,14,156,15);});
            }else if(step==3&&wait>45){
                shot(mc,"09-conformadora");step++;wait=0;
                server.execute(()->server.getPlayerList().getPlayer(id).teleportTo(server.overworld(),14.3,-56.1,13.1,159,12));
            }else if(step==4&&wait>45){
                shot(mc,"10-banco");step++;wait=0;
                server.execute(()->server.getPlayerList().getPlayer(id).teleportTo(server.overworld(),-2.7,-55.8,12.3,-153,25));
            }else if(step==5&&wait>45){
                shot(mc,"11-puertos");step++;wait=0;
                server.execute(()->server.getPlayerList().getPlayer(id).teleportTo(server.overworld(),17,-52.4,16,141,8));
            }else if(step==6&&wait>45){
                shot(mc,"12-parabola");step=611;wait=0;
                server.execute(()->server.getPlayerList().getPlayer(id).teleportTo(server.overworld(),1.43,-56.78,9.3,152,30));
            }else if(step==611&&wait>36){
                shot(mc,"57-controlador");step=612;wait=0;
                server.execute(()->server.getPlayerList().getPlayer(id).teleportTo(server.overworld(),3.35,-56.22,9.04,47,29));
            }else if(step==612&&wait>38){
                shot(mc,"58-linea");step=613;wait=0;
                server.execute(()->server.getPlayerList().getPlayer(id).teleportTo(server.overworld(),2.31,-56.96,10.94,24,32));
            }else if(step==613&&wait>35){
                shot(mc,"59-soldadura");step=614;wait=0;
                server.execute(()->server.getPlayerList().getPlayer(id).teleportTo(server.overworld(),2.62,-56.71,13.35,0,20));
            }else if(step==614&&wait>35){
                shot(mc,"60-rieles");step=7;wait=0;
                server.execute(()->server.getPlayerList().getPlayer(id).teleportTo(server.overworld(),.5,-56.99,9.5,180,5));
            }else if(step==7&&wait>40){
                server.execute(()->{var p=server.getPlayerList().getPlayer(id);p.getAbilities().flying=false;p.onUpdateAbilities();});
                step++;wait=0;
            }else if(step==8&&wait>35&&ShopCheck.tick(mc,server,id)){
                System.out.println("ORBITAL DEMO WORLD SAVED");
                mc.level.disconnect();mc.clearLevel();mc.stop();step++;
            }
            return;
        }
        if(step==1){
            step++;wait=0;
            server.execute(()->{
                var l=server.overworld();var p=server.getPlayerList().getPlayer(id);
                p.getAbilities().flying=true;p.onUpdateAbilities();
                p.teleportTo(l,.5,-56,10.5,180,22);l.setDayTime(1500);
                Habitat.place(l,pos.south(),"laminador",Worlds.team(p));
                Machine roll=(Machine)l.getBlockEntity(pos.south());roll.claim(p);roll.store.fe=30000;
                roll.store.inventory.setStackInSlot(0,new ItemStack(Orbital.item("chapa"),3));
                roll.store.inventory.setStackInSlot(1,new ItemStack(Orbital.item("infundida")));roll.sync();
                var o=pos.north(7);
                for(String group:java.util.List.of("base","radio","portico","torre","linea"))
                    Frames.shapes.get(group).forEach((q,k)->Frames.place(l,o.offset(q),group,q,k,Worlds.team(p)));
                var m=(Machine)l.getBlockEntity(pos);
                m.claim(p);m.recipe="pesada";m.vehicle="pesada";m.store.fe=28000000;Frequencies.sync(m,p,1);m.sync();
                Craft.spawn(l,m.team,"rv01",o.offset(5,1,4));
                built=true;
            });
        }else if(step==2&&built){
            step++;wait=0;
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(id);var roll=(Machine)server.overworld().getBlockEntity(pos.south());
                roll.refresh(p);NetworkHooks.openScreen(p,roll,pos.south());
            });
        }else if(step==3&&mc.screen instanceof PanelScreen panel){
            step++;wait=0;shot(mc,"01-taller");
            panel.mouseClicked(panel.getGuiLeft()+222,panel.getGuiTop()+193,0);
        }else if(step==4&&mc.screen instanceof PanelScreen panel&&panel.m.progress>0){
            step++;wait=0;started=true;
        }else if(step==5&&started&&mc.screen instanceof PanelScreen panel&&panel.m.store.inventory.getStackInSlot(27).is(Orbital.item("panel"))){
            shot(mc,"02-salida");mc.player.closeContainer();mc.options.hideGui=true;step++;wait=0;
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(id);p.teleportTo(server.overworld(),41,-34,63,147,0);
            });
        }else if(step==6&&wait>120){
            shot(mc,"03-cohete");step++;wait=0;
            server.execute(()->{
                var l=server.overworld();var m=(Machine)l.getBlockEntity(pos);
                m.vehicle="";m.work=36000;m.progress=19122;m.live=true;m.sync();
                var p=server.getPlayerList().getPlayer(id);p.teleportTo(l,36,-38,47,149,0);
            });
        }else if(step==7&&wait>75){
            shot(mc,"04-obras");mc.options.hideGui=false;mc.getToasts().clear();mc.gui.getChat().clearMessages(false);step++;wait=0;
            server.execute(()->{
                var moon=server.getLevel(Orbital.MOON);var p=server.getPlayerList().getPlayer(id);
                String team=Worlds.team(p);var t=Book.get(server).read(team);
                var m=(Machine)server.overworld().getBlockEntity(pos);
                m.work=0;m.recipe="";m.live=false;m.sync();
                var cargo=new java.util.ArrayList<>(Book.station);
                cargo.addAll(java.util.List.of("iss_radio","muelle","tanque_aux","robot","repetidor","capsula","expedicion"));
                for(String k:cargo){
                    m.mission=k;m.state.putUUID("launch",java.util.UUID.randomUUID());m.state.putUUID("vehicle",java.util.UUID.randomUUID());
                    if(!Worlds.deliver(m))throw new IllegalStateException("delivery "+k);
                }
                var o=Book.site(t);
                System.out.println("SITE "+o+" camera terrain "+Habitat.surface(moon,o.getX()+8,o.getZ()+5));
                t.putLong("home",pos.asLong());t.putBoolean("dragon",true);
                t.putBoolean("informe",true);t.putInt("ch4",96000);t.putInt("lox",96000);
                Craft.depart(p,team,"dragon_up",pos.north(7).above(15),t);
            });
        }else if(step==8&&mc.level.dimension()==Orbital.ORBIT&&mc.player.isPassenger()&&mc.player.getZ()>-41&&mc.player.getZ()<-15&&wait>50){
            shot(mc,"05-aproximacion");mc.options.hideGui=true;step++;wait=0;
        }else if((step==9||step==8)&&mc.level.dimension()==Orbital.ORBIT&&!mc.player.isPassenger()&&wait>105){
            shot(mc,"06-iss");step=10;wait=0;
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(id);var t=Book.get(server).read(Worlds.team(p));
                System.out.println("ACOPLE "+p.blockPosition());var l=p.serverLevel();
                var m=(Machine)l.getBlockEntity(OrbitalStation.station(t,0));
                t.putBoolean("signal",true);
                if(Worlds.actions(m).contains("partir")||Worlds.operate(m,p,"partir",t,l.getGameTime()).isBlank())
                    throw new IllegalStateException("ISS ofreció una misión lunar");
                // Reconstrucción de un guardado antiguo que ya estaba en tránsito.
                Book.inc(t,"ch4",-36000);Book.inc(t,"lox",-36000);
                t.putBoolean("travelling",true);t.putBoolean("transfer",false);
                Craft.depart(p,m.team,"ship_out",Book.iss(t).north(5),t);
            });
        }else if(step==10&&mc.level.dimension()==Orbital.ORBIT&&mc.player.getZ()>500&&!mc.player.isPassenger()&&wait>100){
            step++;wait=0;
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(id);var t=Book.get(server).read(Worlds.team(p));
                var l=p.serverLevel();System.out.println("STARSHIP "+p.blockPosition());
                var m=(Machine)l.getBlockEntity(Book.ship(t).offset(-1,0,-1));
                for(String key:java.util.List.of("activar_l01","descender")){
                    String msg=Worlds.operate(m,p,key,t,l.getGameTime());
                    if(!msg.isBlank())throw new IllegalStateException(msg);
                }
            });
        }else if(step==11&&mc.level.dimension()==Orbital.MOON&&!mc.player.isPassenger()&&wait>100){
            step++;wait=0;
            server.execute(()->{
                var moon=server.getLevel(Orbital.MOON);var p=server.getPlayerList().getPlayer(id);
                var t=Book.get(server).read(Worlds.team(p));var o=Book.site(t);
                if(p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(o))>9||!moon.isEmptyBlock(o))throw new IllegalStateException("landing "+p.blockPosition());
                System.out.println("LANDING "+p.blockPosition());
                var m=(Machine)moon.getBlockEntity(o.west(2));
                String msg=Worlds.operate(m,p,"desplegar",t,moon.getGameTime());
                if(!msg.isBlank())throw new IllegalStateException(msg);
                for(String k:java.util.List.of("red_lunar","nodo_lunar","huerta"))Habitat.addLunar(moon,t,k,Worlds.team(p));
                var flag=Habitat.surface(moon,o.getX()-2,o.getZ()-3);
                Habitat.place(moon,flag,"bandera",Worlds.team(p));
                p.getAbilities().flying=true;p.onUpdateAbilities();
                for(String key:Plans.suits){
                    Gear piece=(Gear)Orbital.item(key);var stack=new ItemStack(piece);
                    if(piece.getEquipmentSlot()==net.minecraft.world.entity.EquipmentSlot.CHEST){
                        var tag=stack.getOrCreateTag();tag.putInt("o2",960);tag.putInt("fe",21360);tag.putInt("filter",1560);tag.putBoolean("used",true);
                    }
                    p.setItemSlot(piece.getEquipmentSlot(),stack);
                }
                AirlockCheck.run(p,t);
                p.teleportTo(moon,o.getX()+15,o.getY()+8,o.getZ()+7,141,20);
                p.getAbilities().flying=true;p.onUpdateAbilities();
            });
        }else if(step==12&&wait>=90&&wait<=120){
            mc.options.hideGui=false;mc.getToasts().clear();mc.gui.getChat().clearMessages(false);
        }else if(step==12&&mc.level.dimension()==Orbital.MOON&&wait>120){
            shot(mc,"14-eva");mc.options.hideGui=true;step=121;wait=0;
        }else if(step==121&&wait>35){
            shot(mc,"07-luna");step=13;wait=0;
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(id);var t=Book.get(server).read(Worlds.team(p));var l=p.serverLevel();
                var m=(Machine)l.getBlockEntity(Book.site(t).west(2));
                String msg=Worlds.operate(m,p,"ascenso",t,l.getGameTime());
                if(!msg.isBlank())throw new IllegalStateException(msg);
            });
        }else if(step==13&&mc.level.dimension()==Orbital.ORBIT&&!mc.player.isPassenger()&&wait>90){
            step++;wait=0;
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(id);var t=Book.get(server).read(Worlds.team(p));var l=p.serverLevel();
                var m=(Machine)l.getBlockEntity(Book.ship(t).offset(-1,0,-1));
                t.putBoolean("signal",false);
                String msg=Worlds.operate(m,p,"volver_iss",t,l.getGameTime());
                if(!msg.isBlank())throw new IllegalStateException(msg);
            });
        }else if(step==14&&mc.level.dimension()==Orbital.ORBIT&&mc.player.getZ()<3&&!mc.player.isPassenger()&&wait>125){
            step=140;wait=0;
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(id);var t=Book.get(server).read(Worlds.team(p));var l=p.serverLevel();
                if(t.getInt("ch4")!=12000||t.getInt("lox")!=12000)throw new IllegalStateException("reserve");
                var m=(Machine)l.getBlockEntity(OrbitalStation.station(t,0));
                String msg=Worlds.operate(m,p,"volver_tierra",t,l.getGameTime());
                if(!msg.isBlank())throw new IllegalStateException(msg);
                if(p.isPassenger())throw new IllegalStateException("La terminal de la ISS forzó el embarque");
            });
        }else if(step==140&&mc.level.dimension()==Orbital.ORBIT&&wait>45){
            step=15;wait=0;
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(id);var t=Book.get(server).read(Worlds.team(p));
                var gate=Book.iss(t).north(2);
                p.teleportTo(p.serverLevel(),gate.getX()+.5,gate.getY()+.02,gate.getZ()+.5,180,0);
                String msg=DragonBoarding.board(p,Book.iss(t).north(4).above());
                if(!msg.isBlank())throw new IllegalStateException(msg);
            });
        }else if(step==15&&mc.level.dimension()==Level.OVERWORLD&&!mc.player.isPassenger()&&wait>125){
            step++;wait=0;
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(id);var l=server.overworld();
                p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(l,91,-59,0,180,0);
                var src=p.createCommandSourceStack().withPermission(4);
                server.getCommands().performPrefixedCommand(src,"mek orbital starship");
                var a=(Machine)l.getBlockEntity(p.blockPosition().north(2));
                if(a==null||!Launch.check(a,null,"luna").isEmpty())throw new IllegalStateException("starship command");
                server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4),"mek orbital falcon9");
                var b=(Machine)l.getBlockEntity(p.blockPosition().north(2));
                if(b==null||!Launch.check(b,p,"repetidor").isEmpty())throw new IllegalStateException("falcon command");
                padStar=a.getBlockPos();padFalcon=b.getBlockPos();
                System.out.println("BOTH MEK COMMANDS PASSED");
                var q=p.blockPosition().offset(-6,0,1);
                for(int i=0;i<2;i++){
                    var suit=i==0?Plans.suits:Plans.cabin;
                    var stand=new net.minecraft.world.entity.decoration.ArmorStand(l,q.getX()+i*1.75,q.getY(),q.getZ());
                    stand.setNoGravity(true);stand.setYRot(i==0?-17:12);l.addFreshEntity(stand);
                    for(String key:suit){
                        var piece=(Gear)Orbital.item(key);
                        stand.setItemSlot(piece.getEquipmentSlot(),new ItemStack(piece));
                    }
                }
                p.teleportTo(l,q.getX()+.86,q.getY()+.03,q.getZ()+2.65,180,12);
            });
        }else if(step==16&&wait>85){
            shot(mc,"13-trajes");step++;wait=0;
        }else if(step==17&&wait>30){
            step++;wait=0;
            server.execute(()->{var p=server.getPlayerList().getPlayer(id);var q=padFalcon.north(7);p.teleportTo(server.overworld(),q.getX()+9,q.getY()+4.2,q.getZ()+12,144,7);});
        }else if(step==18&&wait>70){
            shot(mc,"15-apoyos");step=181;wait=0;
            server.execute(()->{var p=server.getPlayerList().getPlayer(id);var q=padFalcon.north(7);p.teleportTo(server.overworld(),q.getX()+16,q.getY()+7,q.getZ()+22,144,-10);});
        }else if(step==181&&wait>46){
            shot(mc,"15-falcon");step=19;wait=0;
            server.execute(()->{var p=server.getPlayerList().getPlayer(id);var q=padStar.north(7);p.teleportTo(server.overworld(),q.getX()+21,q.getY()+13,q.getZ()+40,153,-11);});
        }else if(step==19&&wait>72){
            shot(mc,"16-star");step++;wait=0;
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(id);var l=server.overworld();
                PadCheck.run(p,(Machine)l.getBlockEntity(padStar),(Machine)l.getBlockEntity(padFalcon));
                padDone=true;
            });
        }else if(step==20&&wait>85&&padDone){
            shot(mc,"17-superior");step++;wait=0;
        }else if(step==21&&wait>28){
            step++;wait=0;
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(id);
                var s=p.createCommandSourceStack().withPermission(4);
                if(server.getCommands().performPrefixedCommand(s,"mek orbital estacion visitar")!=1||!StationVisit.active(p))
                    throw new IllegalStateException("visit");
            });
        }else if(step==22&&mc.level.dimension()==Orbital.ORBIT&&wait>75){
            step++;wait=0;
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(id);
                var s=p.createCommandSourceStack().withPermission(4);
                if(server.getCommands().performPrefixedCommand(s,"mek orbital estacion volver")!=1||StationVisit.active(p))
                    throw new IllegalStateException("visit return");
            });
        }else if(step==23&&mc.level.dimension()==Level.OVERWORLD&&wait>60){
            step++;System.out.println("ORBITAL STATION VISIT PASSED");
            System.out.println("ORBITAL CLIENT SMOKE PASSED");
            mc.level.disconnect();mc.clearLevel();mc.stop();
        }
    }
}
