package ar.orbital;

import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import java.util.*;

public final class Worlds {
    static String team(Player p){if(p instanceof ServerPlayer sp&&StationVisit.active(sp))return StationVisit.key(sp);
        if(p instanceof ServerPlayer sp&&sp.level().dimension()==Orbital.MOON){
            var key=sp.getPersistentData().getString("moLunarDemo");
            if(key.startsWith("demo_")&&Book.get(sp.server).teams.getCompound(key).getBoolean("demo"))return key;
        }
        return p.getTeam()==null?"p_"+p.getUUID():"g_"+p.getTeam().getName();}
    static boolean sun(long time){
        double angle=Math.floorMod(time,14400)*Math.PI/7200;
        return Math.cos(angle)>0||Math.abs(Math.sin(angle))>=.8;
    }
    static void award(ServerPlayer p,String key){
        if(p==null)return;
        var a=p.server.getAdvancements().getAdvancement(Orbital.id(key));
        if(a!=null&&!p.getAdvancements().getOrStartProgress(a).isDone())p.getAdvancements().award(a,"real");
    }
    static boolean grip(ServerPlayer p,BlockPos pos){
        if(!CabinInteraction.exteriorRail(p,pos)||p.distanceToSqr(Vec3.atCenterOf(pos))>16)return false;
        var n=p.getPersistentData();
        n.remove(CabinInteraction.WALL_ANCHOR);
        n.putLong("moGrip",pos.asLong());
        if(Gear.eva(p)&&p.getInventory().contains(new ItemStack(Orbital.item("ancla_eva"))))
            n.putLong("moAnchor",pos.asLong());
        else n.remove("moAnchor");
        Microgravity.stop(p);
        return true;
    }
    static boolean air(ServerPlayer p){
        var b=Book.get(p.server);var t=b.read(team(p));boolean moon=p.level().dimension()==Orbital.MOON;
        BlockPos pos=p.blockPosition();
        if(!moon&&Habitat.inside(pos,Book.ship(t))&&t.getBoolean("travelling"))return true;
        if(moon&&t.getBoolean("landed")&&!t.getBoolean("directLanded")&&pos.distSqr(Book.site(t))<8)return true;
        if(moon&&Airlock.find(p.serverLevel(),pos)!=null)return true;
        boolean current=!moon&&OrbitalStation.modern(t);
        int count=t.getInt(moon?"modules":"rooms");
        int first=current?OrbitalStation.roomAt(t,pos):0;
        if(first<0)return false;
        if(current)count=first+1;
        for(int i=first;i<count;i++){
            var o=moon?Book.site(t).north(12+7*i):Book.iss(t).south(6*i);
            if(!current&&!Habitat.inside(pos,o))continue;
            if(current?(!Breach.pressurized(t,i)||!OrbitalStation.sealed(p.level(),t,i)):!Habitat.sealed(p.level(),o))return false;
            if(moon&&i==0&&t.getBoolean("airlock")&&!Airlock.sealed(p.level(),o))return false;
            String key=moon?"baseO2":"issO2";
            String filter=moon?"filters":"issFilter";
            if(moon?!LunarNight.habitable(t,p.level().getGameTime(),false):
                    t.getInt(key)<=0||t.getInt(filter)<=0||t.getInt("issFE")<=0){
                if(!moon||i!=0||!LunarNight.breathe(t,p.level().getGameTime()))return false;
                b.setDirty();return true;
            }
            Book.inc(t,key,-1);Book.inc(t,filter,-1);Book.inc(t,moon?"co2":"co2ISS",1);b.setDirty();
            if(!moon&&p.getPersistentData().getBoolean("moOutside")){
                award(p,"eva");p.getPersistentData().remove("moOutside");
            }
            return true;
        }
        return false;
    }
    @SubscribeEvent public static void protect(net.minecraftforge.event.level.BlockEvent.BreakEvent e){
        if(e.getPlayer() instanceof ServerPlayer player&&player.serverLevel().dimension()==Orbital.ORBIT){
            var tool=player.getMainHandItem();
            if(!player.isCreative()&&!tool.is(net.minecraft.tags.ItemTags.PICKAXES)&&!tool.is(Orbital.item("paxel"))
                    &&!tool.canPerformAction(net.minecraftforge.common.ToolActions.PICKAXE_DIG)){
                var teams=Book.get(player.server).teams;
                var pos=e.getPos();
                for(String id:teams.getAllKeys()){
                    var data=teams.getCompound(id);
                    if(!data.getBoolean("iss_centro"))continue;
                    var origin=Book.iss(data);
                    boolean station=OrbitalStation.modern(data)?OrbitalStation.contains(data,pos):
                        Math.abs(pos.getX()-origin.getX())<=23&&Math.abs(pos.getY()-origin.getY())<=8
                                &&pos.getZ()>=-3&&pos.getZ()<=data.getInt("rooms")*6;
                    if(station){
                        e.setCanceled(true);
                        player.displayClientMessage(Component.literal("§eISS · Usá un pico o un paxel para desmontar el casco"),true);
                        return;
                    }
                }
            }
        }
        var target=e.getLevel().getBlockEntity(e.getPos());
        if(target instanceof mekanism.common.tile.TileEntityBoundingBlock part)target=part.getMainTile();
        if(target instanceof Machine m&&e.getPlayer() instanceof ServerPlayer p){
            if(!m.allowed(p)){
                e.setCanceled(true);m.warn(p,"Acceso reservado al equipo");return;
            }
            if(ControllerMove.relocating(e))return;
            if(!p.isCreative()&&!p.isShiftKeyDown()&&(m.state.getBoolean("soloB")||m.state.getBoolean("soloA")||m.state.getBoolean("first")||m.state.getBoolean("pair"))){
                e.setCanceled(true);m.warn(p,"Etapa recuperada · Mayús para desmontar y perderla");return;
            }
            if(!p.isCreative()&&(m.flight>0||m.countdown>0||m.service>0||m.work>0||!m.vehicle.isEmpty()||Orbital.internal(m.kind()))){
                e.setCanceled(true);m.warn(p,"Puesto en servicio · conservá el bloque");
            }
        }
    }
    @SubscribeEvent public static void dragonGate(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e){
        DragonBoarding.use(e);
    }
    @SubscribeEvent public static void leaveSeat(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&p.getVehicle() instanceof Craft c&&DragonBoarding.pending(c))
            DragonBoarding.cancel(p,c);
    }
    @SubscribeEvent public static void player(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        var n=p.getPersistentData();
        if(p.getVehicle() instanceof Craft c&&DragonBoarding.pending(c)&&p.isShiftKeyDown()){
            DragonBoarding.cancel(p,c);return;
        }
        if(n.hasUUID("moRide")&&!p.isPassenger()){
            Craft.recover(p);
            if(n.hasUUID("moRide")&&!p.isPassenger())return;
        }
        Gear.tick(p);
    }
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        var server=event.getServer();long time=server.overworld().getGameTime();
        if(time%Airlock.STEP==0)Airlock.tick(server);
        var b=Book.get(server);
        var orbit=server.getLevel(Orbital.ORBIT);
        if(orbit!=null)for(String id:b.teams.getAllKeys()){
            var station=b.teams.getCompound(id);
            if(OrbitalStation.modern(station))Breach.tick(orbit,id,station,time);
        }
        if(time%20!=0)return;
        for(String team:b.teams.getAllKeys()){
            var t=b.read(team);LaunchTickets.tick(server.overworld(),t,team);int rep=t.getInt("repetidor");
            boolean radioOk=rep>0&&t.getBoolean("radio")&&!t.getBoolean("demo")
                    &&Frequencies.radio(server.overworld(),team,t,time);
            if(t.contains("move"))rover(server.getLevel(Orbital.MOON),t,time,server,team);
            if(rep>0){
                int energy=Math.max(0,Math.min(rep*220000,t.getInt("satFE")+rep*(sun(time)?360:-240)));
                t.putInt("satFE",energy);
                boolean linked=t.getBoolean("demo")||energy>0&&t.getBoolean("radio")&&radioOk&&coverage(time,rep);
                t.putBoolean("signal",linked);
                if(linked) {t.putLong("last",time);Book.inc(t,"continuous",20);}else t.putInt("continuous",0);
                if(t.getInt("continuous")>=14400)for(ServerPlayer p:server.getPlayerList().getPlayers())if(team(p).equals(team))award(p,"cobertura");
            }
            if(t.getBoolean("iss_centro")){
                int max=1200000*(1+t.getInt("powerSets"));
                // El soporte del dormitorio consume por módulo, incluso con cuatro plazas.
                int habitats=t.getInt("beds")-3*t.getInt("issDormitories");
                int draw=80+20*Math.max(0,habitats)+(t.getBoolean("iss_reciclaje")?80:0)+(t.getBoolean("iss_radio")?40:0);
                int got=sun(time)?Math.max(160,t.getInt("powerSets")*400):0;
                t.putInt("issFE",Math.max(0,Math.min(max,t.getInt("issFE")+20*(got-draw))));
            }
            if(t.getBoolean("camp"))colony(t,time,team,server);
            ProjectLink.tick(server,team,t,time);
            if(t.getBoolean("l01")&&time%14400==0&&!t.getBoolean("burst")&&
                Math.floorMod(Objects.hash(server.overworld().getSeed(),team,time/14400),29)==0)t.putBoolean("burst",true);
            if(t.getBoolean("burst")&&t.getBoolean("signal")&&time%14400>7200)t.putBoolean("spectrum",true);
        }
        if(!b.teams.isEmpty())b.setDirty();
    }
    static boolean coverage(long tick,int count){
        double a=(tick%14400)*Math.PI/7200;
        for(int i=0;i<Math.min(3,count);i++)
            if(Math.cos(a-i*Math.PI*2/3)>=Math.cos(Math.acos(1/3.0)+Math.acos(.8)))return true;
        return false;
    }
    static final TicketType<BlockPos> RV_TICKET=TicketType.create("mekorbital_rv",Comparator.comparingLong(BlockPos::asLong),60);
    static void track(ServerLevel moon,BlockPos p){
        moon.getChunkSource().addRegionTicket(RV_TICKET,new ChunkPos(p),2,p);
    }
    static void rover(ServerLevel moon,CompoundTag t,long time,net.minecraft.server.MinecraftServer server,String team){
        if(moon==null||!t.hasUUID("rv")){t.remove("move");return;}
        String key=t.getString("move");
        var goal=BlockPos.of(t.getLong("rvGoal"));var from=BlockPos.of(t.getLong("rvPos"));
        track(moon,from);moon.getChunkAt(from);
        if(!(moon.getEntity(t.getUUID("rv")) instanceof Craft car)){
            Book.inc(t,"rvWait",1);
            if(t.getInt("rvWait")>30){t.remove("move");t.putString("rvStatus","Sin respuesta del RV-01");}
            return;
        }
        if(car.battery()<20){t.remove("move");t.putString("rvStatus","Sin batería");return;}
        int x=from.getX()+Integer.signum(goal.getX()-from.getX()),z=from.getZ()+Integer.signum(goal.getZ()-from.getZ());
        var next=Habitat.surface(moon,x,z);
        if(!Habitat.natural(moon,next.below())||!moon.isEmptyBlock(next.above())){
            t.remove("move");t.putString("rvStatus","Ruta ocupada");return;
        }
        car.setYRot((float)Math.toDegrees(Math.atan2(from.getX()-x,z-from.getZ())));
        track(moon,next);car.energy(car.battery()-20);car.setPos(x+.5,next.getY(),z+.5);
        t.putLong("rvPos",next.asLong());t.putString("rvStatus",key+" · "+next.toShortString());
        if(x!=goal.getX()||z!=goal.getZ())return;
        t.remove("move");
        if(key.equals("termica")){LunarThermal.arrived(moon,t,car);return;}
        if(t.getBoolean(key))return;
        t.putBoolean(key,true);Book.inc(t,"samples",1);
        int slope=Math.abs(next.getY()-Habitat.surface(moon,x+1,z).getY());
        String line=next.toShortString()+" · "+Orbital.key(moon.getBlockState(next.below()).getBlock())+" · Δ"+slope+" · "+(Moon.sun(time,x,z,next.getY())?105:-150)+" °C";
        t.putString(key+"_data",line);t.putString("rvStatus","RV-01 · "+t.getInt("samples")+"/3");
        if(t.getBoolean("signal"))for(var p:server.getPlayerList().getPlayers())if(team(p).equals(team)){
            p.sendSystemMessage(Component.literal(line));award(p,"huellas");
        }
    }
    static void colony(CompoundTag t,long time,String team,net.minecraft.server.MinecraftServer server){
        LunarNight.tick(t,time,team,server);
    }
    static void facility(Machine m){
        if(m.team.isEmpty())return;
        var t=Book.data(m);
        if(m.kind().equals("terminal_iss"))t.putBoolean("seal",OrbitalStation.modern(t)?Breach.pressurized(t,0)&&OrbitalStation.sealed(m.getLevel(),t,0):Habitat.sealed(m.getLevel(),Book.iss(t)));
        if(m.kind().equals("terminal_iss")||m.kind().equals("terminal_lunar")){
            boolean moon=m.kind().equals("terminal_lunar");
            if(moon&&t.getInt("nightMode")==4)return;
            String k=moon?"baseO2":"issO2";int n=Math.min(24000-t.getInt(k),m.store.gas[0]);
            if(n>0){m.store.gas[0]-=n;Book.inc(t,k,n);m.setChanged();}
            if(m.store.pay(Map.of("filtro",1)))Book.inc(t,moon?"filters":"issFilter",1800);
            if(moon){
                int fe=Math.min(m.store.fe,Math.max(0,LunarNight.capacity(t)-t.getInt("baseFE")));
                if(fe>0){m.consume(fe);Book.inc(t,"baseFE",fe);}
            }
        }
        if(m.kind().equals("planta_lunar")&&LunarNight.spare(t,8000)&&t.getInt("baseFE")>1000000&&m.store.pay(Map.of("hielo_lunar",1))){
            Book.inc(t,"baseFE",-8000);Book.inc(t,"water",250);WorkshopEffects.iceBatch(m);
        }
    }
    static boolean deliver(Machine m){
        var b=Book.data(m);var l=(ServerLevel)m.getLevel();var p=m.pilot();
        ServerLevel orbit=l.getServer().getLevel(Orbital.ORBIT),moon=l.getServer().getLevel(Orbital.MOON);
        if(orbit==null||moon==null)return false;
        String k=m.mission;
        String receipt="receipt_"+m.state.getUUID("launch");
        if(b.getBoolean(receipt))return true;
        if(switch(k){case "repetidor","espia","telescopio","pulso_ficticio","l01"->true;default->false;})
            if(!Craft.deploy(k.equals("l01")?moon:orbit,b,m.team,k))return false;
        if(k.equals("luna")&&m.state.contains("remoteDesk")){
            var landing=LunarSite.choose(moon,b);if(landing==null)return false;
            if(!b.getBoolean("camp")&&!Habitat.addLunar(moon,b,"m01",m.team))return false;
            award(p,"campamento");b.putBoolean(receipt,true);return true;
        }
        if(k.equals("espia"))OrbitalYard.prepare(b);
        if(k.equals("l01"))award(p,"l01");
        if(k.equals("repetidor")){
            Book.inc(b,k,1);Book.inc(b,"satFE",220000);b.putBoolean("radio",true);b.putBoolean("signal",true);award(p,"radio");
        }else if(k.equals("robot")){
            var o=b.contains("site")?Book.site(b):Habitat.landingSite(moon,b.getInt("x"));b.putLong("site",o.asLong());b.putBoolean("rover",true);b.remove("roverLaunch");
            var pos=Habitat.surface(moon,o.getX()+5,o.getZ()-8);
            Habitat.place(moon,pos,"baliza_rv",m.team);
            var rv=Craft.spawn(moon,m.team,"rv01",Habitat.surface(moon,o.getX()+10,o.getZ()));
            track(moon,rv.blockPosition());b.putUUID("rv",rv.getUUID());b.putLong("rvPos",rv.blockPosition().asLong());award(p,"huellas");
        }else if(k.startsWith("iss_")||k.equals("muelle")){
            if(!Habitat.addISS(orbit,b,k,m.team))return false;
            if(b.getInt("iss")==7)award(p,"habitat");
        }else if(k.equals("tanque_aux")){
            if(!Habitat.room(orbit,Book.ship(b),"ship",m.team,false))return false;
            b.putBoolean(k,true);b.putUUID("shipId",m.state.getUUID("launch"));
        }else if(k.equals("expedicion")){
            b.putBoolean(k,true);b.putBoolean("auto",!b.getBoolean("sinAuto"));
        }else if(Book.surface(k)){
            if(!CargoDock.register(b,k,m.state.getUUID("launch"),l.getGameTime()))return false;
        }
        else if(!k.equals("cisterna")&&!k.equals("crew")){
            if(k.equals("telescopio"))OrbitalScope.delivery(b);
            b.putBoolean(k,true);
            if(k.equals("pulso_ficticio")){
                String id=UUID.randomUUID().toString();b.putString("pulseId",id);b.putLong("ready_"+id,0);
            }
        }
        OrbitalYard.launched(b,k,m.state.getUUID("launch"));
        b.putBoolean(receipt,true);return true;
    }
    static List<String> actions(Machine m){
        List<String> a=new ArrayList<>();
        String key=m.kind();
        if(key.equals("controlador")){
            if(m.countdown>0)a.add("abortar");
            else if(!m.vehicle.isEmpty()&&m.flight==0){
                if(m.state.getBoolean("compact"))a.add(m.state.getBoolean("compactFalcon")?"repetidor":"luna");
                else if(Launch.dragon(m.vehicle))a.add("crew");
                else if(Launch.light(m.vehicle)){
                    for(String k:Book.cargo)if(Launch.compatible(m.vehicle,k))a.add(k);
                    a.add("robot");
                }else if(Launch.compatible(m.vehicle,"luna")){
                    a.add("luna");
                    var t=m.getLevel().isClientSide?m.state:Book.data(m);
                    if(t.getBoolean("camp"))for(String k:Book.cargo)if(Book.surface(k))a.add(k);
                }
            }
        }else if(key.equals("escritorio")||key.equals("puesto_radio")){
            a.addAll(List.of("enlace","muestra1","muestra2","muestra3","informe","mapa","observar","imagen","pulso","espectro"));
        }else if(key.equals("terminal_iss"))a.addAll(List.of("volver_tierra","revisar"));
        else if(key.equals("terminal_nave")){
            if(m.getLevel().dimension()==Orbital.MOON){
                var t=m.getLevel().isClientSide?m.state:Book.data(m);
                if(t.contains("directSite")&&m.getBlockPos().equals(BlockPos.of(t.getLong("directSite")).south(7))){
                    if(t.getBoolean("directLanded")){
                        if(!t.getBoolean("camp"))a.add("desplegar");else a.add("descargar");
                        a.add("regreso_directo");
                    }
                }else if(t.getBoolean("travelling")||m.getLevel().isClientSide&&!t.contains("directSite"))
                    a.addAll(List.of("desplegar","ascenso","descargar"));
            }
            else a.addAll(List.of("activar_l01","descender","volver_iss"));
        }else if(key.equals("terminal_lunar"))a.addAll(List.of("analizar","cimientos","ensayo","independizar","avisar","desacoplar"));
        else if(key.equals("reciclador"))a.add("circuito");
        else if(key.equals("esclusa"))a.add("ver_eva");
        else if(key.equals("cultivos"))a.add("plantar");
        else if(key.equals("garaje_lunar"))a.add("recargar");
        return a;
    }
    static String readings(CompoundTag t,String... keys){
        StringJoiner row=new StringJoiner("|","@","");
        for(String key:keys)row.add(Integer.toString(t.getInt(key)));
        return row.toString();
    }
    static String[] summary(Machine m){
        if(m.team.isEmpty())return new String[0];
        var t=Book.get(m.getLevel().getServer()).read(m.team);
        if(m.kind().equals("controlador"))return new String[]{"Agua "+m.store.fluid[0]+" · O₂ "+m.store.gas[0],"LOX "+m.store.fluid[1]+" · CH₄ "+m.store.fluid[2],"Falcon "+m.store.fluid[3]+" · B "+m.state.getInt("b")+" / F "+m.state.getInt("f")};
        if(m.kind().equals("nucleo"))return new String[]{"H₂ "+m.store.gas[1]+" · CO₂ "+m.store.gas[2],"CH₄ "+m.store.gas[3]+" · Agua "+m.store.fluid[0],"Calor "+m.heat+" / 100"};
        if(m.kind().equals("baliza_rv")&&m.getLevel() instanceof ServerLevel moon&&moon.dimension()==Orbital.MOON)return LunarRelay.summary(moon,m,t);
        if(m.getLevel().dimension()==Orbital.MOON)return new String[]{"O₂ "+t.getInt("baseO2")+" · Luz "+t.getInt("baseFE")/1000+" kFE","Filtros "+t.getInt("filters")+" · Agua "+t.getInt("water"),"Bandejas "+t.getInt("trays")+"/8 · "+t.getInt("growth")+"/180 s",readings(t,"baseFE","baseO2","filters","water","trays","growth","test"),readings(t,"repetidor","satFE","radioFE","signal","demo","ascent","ch4","lox","l01","travelling","transfer")};
        if(m.kind().equals("escritorio")||m.kind().startsWith("terminal")||m.kind().equals("puesto_radio")||m.kind().equals("reciclador")||m.kind().equals("esclusa")){
            int sector=m.getLevel().dimension()==Orbital.ORBIT?OrbitalStation.roomAt(t,m.getBlockPos()):-1;
            int pressure=sector<0?-1:Breach.pressurized(t,sector)?1:0;
            if(m.kind().equals("escritorio")&&!Frequencies.check(m).isEmpty())
                return new String[]{"Sin frecuencia local","Abrí Frecuencia","Sincronizá las tres máquinas","","@0|0|0|0|0"};
            if(!t.getBoolean("signal")&&m.getLevel().dimension()==Level.OVERWORLD)return new String[]{"Sin enlace · última trama","Tick "+t.getLong("last"),"Revisá energía y cobertura","",readings(t,"repetidor","satFE","radioFE","signal","demo")};
            return new String[]{"Radio "+t.getInt("repetidor")+" · ISS "+t.getInt("iss")+"/7 · RV "+t.getInt("samples")+"/3","ISS "+t.getInt("issFE")/1000+" kFE · O₂ "+t.getInt("issO2"),t.contains("move")?t.getString("rvStatus"):"Tanque "+t.getInt("ch4")/1000+" / 96 lotes",readings(t,"repetidor","iss","samples","issFE","issO2","ch4","lox","issFilter"),readings(t,"repetidor","satFE","radioFE","signal","demo","ascent","ch4","lox","l01","travelling","transfer"),readings(t,"co2ISS","seal","beds")+"|"+pressure};
        }
        return new String[]{"O₂ gas · "+m.store.gas[0],"Salida en la última fila",m.locked?"Solo equipo":"Acceso público"};
    }
    // Compartir el inventario de la máquina no transfiere el mando de la misión.
    // Las plataformas de /mek usan una red de prueba propia, incluso en creativo.
    private static boolean flightOperator(Machine m,ServerPlayer p){
        if(p==null||!p.isAlive()||p.isSpectator()||p.level()!=m.getLevel()||!m.allowed(p))return false;
        return m.team.equals(team(p))||m.state.getBoolean("compact")&&p.getUUID().equals(m.owner)
            &&Book.get(p.server).teams.getCompound(m.team).getBoolean("demo");
    }
    static String flightPermission(Machine m,ServerPlayer p,String key){
        if(!flightOperator(m,p))return "Solo el equipo de la misión";
        if(!key.equals("abortar"))return "";
        if(m.countdown<=0||m.flight!=0)return "No hay una cuenta activa";
        return holdsCountdown(m,p,m.pilot())?"":"Cuenta a cargo de otro operador";
    }
    // Si el operador se desconecta o pierde acceso, el equipo puede detener la cuenta.
    static boolean holdsCountdown(Machine m,ServerPlayer p,ServerPlayer operator){
        return p.getUUID().equals(m.operator)||!flightOperator(m,operator);
    }
    static void action(Machine m,ServerPlayer p,String k){
        if(m.kind().equals("controlador")){
            String denied=flightPermission(m,p,k);
            if(!denied.isEmpty()){m.warn(p,denied);return;}
            if(k.equals("abortar")){DragonAccess.abort(m);LaunchTickets.close(m);m.countdown=0;m.status="Cuenta cancelada";return;}
            Launch.request(m,p,k);return;
        }
        var t=Book.data(m);var l=p.serverLevel();var server=l.getServer();long now=l.getGameTime();
        if(k.equals("sin_auto")){t.putBoolean("sinAuto",!t.getBoolean("sinAuto"));m.warn(p,"Llevar R-01 · "+!t.getBoolean("sinAuto"));return;}
        if(m.kind().equals("escritorio")){
            var why=Frequencies.check(m);
            if(!why.isEmpty()){m.status=why;m.warn(p,why);return;}
        }
        if(m.kind().equals("escritorio")&&!m.consume(40)){m.warn(p,"Escritorio sin energía");return;}
        String error=operate(m,p,k,t,now);
        if(!error.isEmpty()){m.status=error;m.warn(p,error);}
        else {m.status="Operación confirmada";m.sound("radio",.55f,1);}
    }
    static String operate(Machine m,ServerPlayer p,String k,CompoundTag t,long time){
        var l=p.serverLevel();var moon=p.server.getLevel(Orbital.MOON);boolean link=t.getBoolean("signal");
        if(moon==null)return "Dimensión no disponible";
        if(Set.of("regreso_directo","partir","volver_tierra","descender","ascenso","volver_iss").contains(k)){
            if(t.getBoolean("visit"))return "Visita · /mek orbital estacion volver";
            if(!m.team.equals(team(p)))return "Volvé al equipo de la misión";
        }
        switch(k){
            case "enlace"->{
                if(l.dimension()==Orbital.MOON){
                    if(!link||!t.getBoolean("l01"))return "Fuera de cobertura";
                    award(p,"enlace");return "L-01 → R1 → Tierra · ACK";
                }
                return link?"Plato → R1 · "+t.getInt("satFE")+" FE":"Sin enlace · último tick "+t.getLong("last");
            }
            case "muestra1","muestra2","muestra3"->{
                if(!t.getBoolean("rover")||!link)return "Falta RV-01 o cobertura";
                int i=k.charAt(k.length()-1)-'1';
                if(t.getBoolean(k))return "Sitio ya medido";
                if(t.contains("move"))return "RV-01 en ruta · "+t.getString("rvStatus");
                var site=Book.site(t);
                var goal=Habitat.surface(moon,site.getX()+new int[]{12,20,-9}[i],site.getZ()+new int[]{8,-12,16}[i]);
                t.putLong("rvGoal",goal.asLong());t.putString("move",k);t.putInt("rvWait",0);
                t.putString("rvStatus","RV-01 · rumbo "+goal.toShortString());
                return "Ruta enviada · "+k;
            }
            case "informe"->{
                if(t.getBoolean("informe"))return "Informe ya validado";
                if(!link||t.getInt("samples")<3)return "Faltan muestras o enlace";
                var site=Book.site(t);moon.getChunkAt(site);
                if(!moon.getBlockState(site).isAir())return "Sitio obstruido";
                t.putBoolean("informe",true);award(p,"informe");
            }
            case "mapa"->{for(int i=1;i<=3;i++)p.sendSystemMessage(Component.literal(t.getString("muestra"+i+"_data")));}
            case "observar"->{
                if(!t.getBoolean("telescopio"))return "Falta telescopio";
                if(OrbitalScope.observe(p,t,time))return "";
                t.putLong("observation",time);p.sendSystemMessage(Component.literal("Luna · 0,165 g · Marte · Júpiter · archivo "+time));
            }
            case "imagen"->{
                if(!t.getBoolean("espia")||(!link&&l.dimension()!=Orbital.ORBIT))return "Espía sin enlace";
                var earth=p.server.overworld();BlockPos o=BlockPos.of(t.getLong("home"));
                if(!earth.hasChunkAt(o))return "Esperando paso por área cargada";
                StringBuilder map=new StringBuilder("§bVista cenital · "+time+"\n");
                for(int z=-6;z<=6;z++){
                    for(int x=-10;x<=10;x++){
                        BlockPos a=o.offset(x,0,z);
                        if(!earth.hasChunkAt(a)){map.append("§8·");continue;}
                        var b=earth.getBlockState(earth.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,a).below());
                        map.append(!b.getFluidState().isEmpty()?"§9■":b.getBlock() instanceof Orbital.Fitting?"§b■":b.isAir()?"§8■":"§a■");
                    }map.append('\n');
                }p.sendSystemMessage(Component.literal(map.toString()));
            }
            case "pulso"->{
                String id=t.getString("pulseId");if(id.isEmpty()||!link)return "Falta unidad o enlace";
                long now=System.currentTimeMillis();long remaining=t.getLong("ready_"+id)-now;
                if(remaining>0)return "Recarga · "+(remaining+999)/1000+" s";
                t.putLong("ready_"+id,now+7200000L);l.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,p.getX(),p.getY()+3,p.getZ(),75,1,1,1,.12);
            }
            case "espectro"->{
                if(l.dimension()==Orbital.MOON&&m.kind().equals("puesto_radio")&&t.getBoolean("spectrum"))m.sound("signal",.6f,1);
                else return "Ruido de fondo";
            }
            case "regreso_directo"->{return DirectFlight.leave(m,p,t);}
            case "partir"->{return "Despegá desde Tierra con Starship y Super Heavy";}
            case "volver_tierra"->{
                return DragonBoarding.toggle(m,p,t);
            }
            case "activar_l01"->{
                if(!t.getBoolean("travelling"))return "Sin nave";
                if(!t.getBoolean("l01")){t.putBoolean("l01",true);award(p,"l01");}
            }
            case "descender"->{
                if(!t.getBoolean("l01")||!t.getBoolean("travelling")||t.getBoolean("transfer")||t.getBoolean("landed")||t.hasUUID("flight_ship_craft")||t.hasUUID("flight_lander_craft"))return "Revisá L-01 y cápsula";
                if(!Airlock.ready(p))return "Necesitás traje EVA con O₂, energía y filtro";
                var site=Book.site(t);moon.getChunkAt(site);
                if(!moon.isEmptyBlock(site)&&!moon.getBlockState(site).is(Orbital.block("huella"))||!moon.isEmptyBlock(site.above()))return "Sitio obstruido";
                t.putBoolean("transfer",true);Book.inc(t,"ch4",-24000);Book.inc(t,"lox",-24000);
                t.putString("aboard",t.getString("cargo"));
                t.putInt("ascent",12);Craft.depart(p,m.team,"lander_down",Book.ship(t).north(5),t);
            }
            case "desplegar"->{
                if(!t.getBoolean("landed")||t.hasUUID("flight_lander_craft"))return "Esperá el alunizaje";
                if(t.getBoolean("camp"))return "M-01 ya desplegada";
                if(!Habitat.addLunar(l,t,"m01",m.team))return "Despejá M-01 · "+t.getString("obstruction");
                award(p,"campamento");
            }
            case "descargar"->{
                if(l.dimension()!=Orbital.MOON||!m.team.equals(team(p)))return "Usá la consola lunar de tu equipo";
                String cargo=t.getString("cargo");if(cargo.isBlank())return "Bodega vacía";
                if(!t.getBoolean("landed")||t.hasUUID("flight_lander_craft"))return "Esperá el alunizaje";
                if(t.contains("aboard")&&!t.getString("aboard").equals(cargo))
                    return t.getBoolean("dockBuilt")?"Revisá la grúa en M-01 · Muelle de carga":"Traé la carga en el próximo descenso";
                if(t.hasUUID("dockMoving")&&t.hasUUID("cargoId")&&t.getUUID("dockMoving").equals(t.getUUID("cargoId")))
                    return "La grúa ya está descargando este palet";
                if(!Habitat.addLunar(l,t,cargo,m.team))return "Despejá la zona · "+t.getString("obstruction");
                CargoDock.complete(t);
            }
            case "ascenso"->{
                if(t.getInt("ascent")<12||!t.getBoolean("landed"))return "No hay cápsula";
                t.putInt("ascent",0);Craft.depart(p,m.team,"lander_up",Book.site(t),t);
            }
            case "volver_iss"->{
                if(t.getInt("ascent")>0||t.hasUUID("flight_lander_craft")||t.hasUUID("flight_ship_craft")||t.getBoolean("landed")||!t.getBoolean("travelling")||t.getInt("ch4")<24000||t.getInt("lox")<24000)return "Esperá la cápsula";
                Book.inc(t,"ch4",-24000);Book.inc(t,"lox",-24000);t.putBoolean("travelling",false);
                Craft.depart(p,m.team,"ship_back",Book.ship(t).north(5),t);
            }
            case "analizar"->{
                if(!m.store.pay(Map.of("regolito",1,"impact_breccia",1,"lunar_megaregolith",1)))return "Regolito, brecha y megarregolito";
                t.putBoolean("survey",true);
            }
            case "cimientos"->{
                if(t.getBoolean("foot"))return "Cimientos listos";
                var center=Book.site(t).north(19);
                if(!Habitat.foundationClear(l,center))return "Despejá los apoyos · "+center.toShortString();
                if(!t.getBoolean("survey")||!m.store.pay(Map.of("cimiento",4)))return "Análisis y 4 cimientos";
                Habitat.foundations(l,center,m.team);
                t.putBoolean("foot",true);
            }
            case "ensayo"->{
                if(!t.getBoolean("foot")||t.getInt("baseFE")<7200000||t.getInt("baseO2")<3000||t.getInt("filters")<=0)return "Cimientos, 7,2 MFE, aire y filtros";
                t.putInt("test",120);return "Ensayo · 120 s";
            }
            case "independizar"->{
                if(!t.getBoolean("nodo_lunar")||!t.getBoolean("certified")||!link)return "Faltan nodo, ensayo o señal";
                t.putBoolean("permanent",true);award(p,"base");
            }
            case "desacoplar"->{
                if(!t.getBoolean("permanent")||t.getBoolean("freeM"))return "Requiere colonia independiente";
                t.putBoolean("freeM",true);Book.inc(t,"baseFE",-Math.min(1200000,t.getInt("baseFE")));
                Craft.spawn(l,m.team,"m01",Habitat.surface(l,p.getBlockX()+7,p.getBlockZ()));
            }
            case "plantar"->{
                if(t.getInt("trays")>=8)return "Bandejas completas";
                if(!m.store.pay(Map.of("raices",1)))return "Falta lecho de raíces";
                Book.inc(t,"trays",1);return t.getInt("trays")+" / 8 bandejas";
            }
            case "avisar"->{if(!link||!t.getBoolean("radio_lunar"))return "Revisá el módulo de radio";award(p,"enlace");}
            case "recargar"->{
                for(Craft c:l.getEntitiesOfClass(Craft.class,new AABB(m.getBlockPos()).inflate(16)))if(!c.sealed()&&c.team.equals(m.team)&&!c.extra.hasUUID("convoy")){
                    int amount=Math.min(100000-c.battery(),t.getInt("baseFE"));
                    c.energy(c.battery()+amount);Book.inc(t,"baseFE",-amount);award(p,"garaje");
                }
            }
            case "circuito"->{
                int sector=OrbitalStation.roomAt(t,m.getBlockPos());
                return (sector>=0&&!Breach.pressurized(t,sector)?"Sin presión":"Reserva")+" · O₂ "+t.getInt("issO2")+" · filtro "+t.getInt("issFilter")+" s";
            }
            case "ver_eva"->{
                if(!Gear.eva(p))return "Equipá las 4 piezas EVA antes de salir";
                var n=p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getTag();
                int timeLeft=n==null?0:Gear.autonomy(n.getInt("o2"),n.getInt("fe"),Gear.remainingFilter(n),Gear.drain(p));
                return timeLeft>0?"Autonomía EVA · "+timeLeft/60+" min "+timeLeft%60+" s":"Recargá el traje en la terminal de la ISS";
            }
            case "revisar"->{return "ISS · "+t.getInt("beds")+" plazas · "+t.getInt("issFilter")+" s de filtro";}
        }
        return "";
    }
}
