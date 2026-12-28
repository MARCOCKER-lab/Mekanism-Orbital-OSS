package ar.orbital;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Extensión de CampaignCheck en su mundo descartable, después del regreso de Dragon.
 * Cada tick del vuelo directo se ejecuta sin esperar al reloj de Minecraft. */
final class LunarCheck {
    private final Machine pad;
    private final ServerPlayer pilot;
    private final CompoundTag team;
    private final ServerLevel earth,moon;
    private final UUID upper;
    private final Set<UUID> journeys=new HashSet<>();
    private String phase="inicio";

    private LunarCheck(ServerPlayer player,Machine pad){
        this.pad=pad;pilot=player;
        earth=player.server.overworld();
        moon=player.server.getLevel(Orbital.MOON);
        team=Book.data(pad);
        expect(player.server.isSameThread()&&player.server.isSingleplayer()&&player.server.getPlayerCount()==1
            &&player.serverLevel()==earth&&!player.isCreative()&&Airlock.ready(player)&&moon!=null
            &&pad.getLevel()==earth&&!pad.state.getBoolean("compact")&&Book.station(team)
            &&team.getBoolean("returned")&&!team.getBoolean("camp"),"campaña incompleta");
        expect(pad.vehicle.equals("pesada")&&pad.service==0&&pad.flight==0&&pad.countdown==0
            &&pad.state.hasUUID("aID")&&pad.state.hasUUID("bID")&&!pad.state.getBoolean("soloB")
            &&pad.state.getInt("b")==0,"se espera una Starship recién montada");
        upper=pad.state.getUUID("bID");
    }
    static void run(ServerPlayer player,Machine pad){
        new LunarCheck(player,pad).campaign();
    }
    private void expect(boolean ok,String message){
        if(!ok)throw new IllegalStateException("ORBITAL DIRECT ["+phase+"] "+message+" · "+pad.status);
    }
    private void campaign(){
        prepare();
        var saved=team.copy();
        // Ocultar únicamente el progreso previo que no debe condicionar el viaje directo.
        // Conservar el relevamiento y los datos del sitio.
        var optional=List.of("iss","iss_centro","issFE","issO2","issFilter","iss_radio","muelle",
            "dragon","returned","dragonHome","tanque_aux","capsula","expedicion","l01");
        optional.forEach(team::remove);
        try{
            expect(!Book.station(team),"ISS activa en la prueba directa");
            var ready=pad.saveWithoutMetadata().copy();
            surfaceCargo(false);
            trip();
            // Ensayar el prevuelo del mismo montaje con M-01 ya desplegada.
            // Restaurar la etapa recuperada, su contador y la revisión pendiente.
            var recovered=pad.saveWithoutMetadata().copy();
            try{pad.load(ready);surfaceCargo(true);}
            finally{pad.load(recovered);}
        }finally{
            for(String key:optional){
                if(saved.contains(key))team.put(key,saved.get(key));
                else team.remove(key);
            }
        }
        expect(!Launch.prepare(pad,"reposicion_a").isEmpty(),"disponibilidad prematura de B");
        expect(journeys.size()==2&&team.getInt("ch4")==saved.getInt("ch4")&&team.getInt("lox")==saved.getInt("lox")
            &&team.getBoolean("returned")&&!team.getBoolean("dragon"),"alteración del tanque orbital o de Dragon");
        System.out.println("ORBITAL DIRECT CHECK PASSED routes=2 countdown=600 LOX=96000 CH4=96000 O2=6000 water=4000 FE=60000 camp=true cargo=red_lunar B="+pad.state.getInt("b"));
    }
    private void prepare(){
        var pos=pad.getBlockPos().south(2);
        pilot.teleportTo(earth,pos.getX()+.5,pos.getY()+.02,pos.getZ()+.5,180,0);
        empty();
        // Rechazar los destinos orbitales aun con la ISS operativa y el repetidor a bordo.
        pad.store.fluid[0]=4000;pad.store.fluid[1]=pad.store.fluid[2]=96000;
        pad.store.gas[0]=6000;pad.store.fe=60000;
        pad.store.inventory.setStackInSlot(0,new ItemStack(Orbital.item("filtro")));
        pad.store.inventory.setStackInSlot(1,new ItemStack(Orbital.item("m01")));
        pad.store.inventory.setStackInSlot(2,new ItemStack(Orbital.item("repetidor")));
        var invalid=new LinkedHashSet<>(Book.cargo);
        invalid.removeIf(Book::surface);
        invalid.addAll(List.of("crew","robot","orbita","repetidor","iss_centro","iss_radio","muelle","tanque_aux","cisterna"));
        invalid.remove("luna");
        for(String mission:invalid){
            phase=mission;
            expect(!Worlds.actions(pad).contains(phase),"el panel ofrece carga orbital en Starship");
            refuse("Starship en órbita");
        }
        for(int i=0;i<3;i++)pad.store.inventory.setStackInSlot(i,ItemStack.EMPTY);
    }
    private void surfaceCargo(boolean camp){
        phase="red_lunar";
        expect(Book.surface(phase)&&team.getBoolean("camp")==camp,"estado de M-01");
        var before=stock();
        int slot=0;
        for(var part:Launch.manifest(phase,team).entrySet())
            pad.store.inventory.setStackInSlot(slot++,new ItemStack(Orbital.item(part.getKey()),part.getValue()));
        try{
            if(!camp){
                expect(!Worlds.actions(pad).contains(phase),"entrega habilitada antes de M-01");
                refuse("entrega sin campamento");
            }
            else{
                var error=Launch.check(pad,pilot,phase);
                expect(Worlds.actions(pad).contains(phase)&&error.isEmpty(),"carga de superficie rechazada · "+error);
            }
        }finally{pad.store.load(before);}
    }
    private void trip(){
        phase="luna";
        int uses=pad.state.getInt("b");
        expect(Worlds.actions(pad).contains(phase)&&Launch.fuel(pad,phase)==96,"misión o combustible");
        expect(Launch.manifest(phase,team).equals(Map.of("filtro",1,"m01",1)),"manifiesto de tripulación");
        pad.store.inventory.setStackInSlot(0,new ItemStack(Orbital.item("filtro")));
        refuse("sin M-01");
        pad.store.inventory.setStackInSlot(0,ItemStack.EMPTY);
        pad.store.inventory.setStackInSlot(1,new ItemStack(Orbital.item("m01")));
        refuse("sin filtro");
        pad.store.inventory.setStackInSlot(0,new ItemStack(Orbital.item("filtro")));
        var helmet=pilot.getItemBySlot(EquipmentSlot.HEAD);
        pilot.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
        try{refuse("sin casco");}finally{pilot.setItemSlot(EquipmentSlot.HEAD,helmet);}
        var tank=pilot.getItemBySlot(EquipmentSlot.CHEST).getOrCreateTag();
        int oxygen=tank.getInt("o2");
        tank.putInt("o2",0);
        try{refuse("sin autonomía EVA");}finally{tank.putInt("o2",oxygen);}
        for(int i=0;i<3;i++){
            pad.store.fluid[i]--;refuse(Stores.F[i]);pad.store.fluid[i]++;
        }
        pad.store.gas[0]--;refuse("O₂ gaseoso");pad.store.gas[0]++;
        pad.store.fe--;refuse("energía");pad.store.fe++;
        expect(Launch.check(pad,pilot,phase).isEmpty()&&!Launch.manifest(pad,phase,team).containsKey("r01"),
            "R-01 debe ser opcional");
        pad.store.inventory.setStackInSlot(2,new ItemStack(Orbital.item("r01")));
        expect(Launch.manifest(pad,phase,team).getOrDefault("r01",0)==1,"R-01 no aparece en la carga");
        ignite();
        expect(team.getBoolean("auto")&&pad.store.count("r01")==0,"cobro de R-01 al encendido");
        fly("luna_down",moon);
        var station=lunarConsole();
        station.press(pilot,"desplegar");
        expect(team.getBoolean("camp")&&team.getInt("modules")==1&&team.getInt("baseFE")>0
            &&team.getInt("baseO2")>0&&team.getBoolean("airlock"),"no se desplegó M-01 · "+station.status);
        station.press(pilot,"desplegar");
        expect(team.getInt("modules")==1&&Launch.manifest("luna",team).equals(Map.of("filtro",1)),
            "base duplicada o manifiesto de reabastecimiento incorrecto");
        var bay=Habitat.buggy(Book.site(team).north(12));
        var cars=moon.getEntitiesOfClass(Craft.class,new net.minecraft.world.phys.AABB(bay).inflate(3),
            c->c.type().equals("r01")&&c.team.equals(pad.team));
        expect(cars.size()==1&&!team.getBoolean("auto"),"R-01 duplicado o ausente en la plaza");
        expect(moon.getBlockEntity(Habitat.control(team)) instanceof Machine terminal
            &&terminal.kind().equals("terminal_lunar"),"terminal de la colonia");
        pilot.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
        try{refuseReturn(station,"sin casco");}finally{pilot.setItemSlot(EquipmentSlot.HEAD,helmet);}
        station.press(pilot,"regreso_directo");
        expect(pilot.getVehicle() instanceof Craft&&!team.getBoolean("directLanded")&&!team.getBoolean("landed"),
            "regreso rechazado · "+station.status);
        fly("luna_up",earth);
        empty();
        expect(pad.flight==0&&pad.countdown==0&&pad.mission.isEmpty()&&pad.vehicle.isEmpty()
            &&!pad.state.getBoolean("away")&&pad.state.getBoolean("soloB")&&!pad.state.hasUUID("aID")&&!team.hasUUID("directLaunch")
            &&upper.equals(pad.state.getUUID("bID"))&&pad.state.getInt("b")==uses+1&&pad.service==1200,
            "recuperación de B o revisión duplicada");
    }
    private void empty(){
        var s=pad.store;
        expect(s.fe==0&&Arrays.stream(s.fluid).allMatch(n->n==0)&&Arrays.stream(s.gas).allMatch(n->n==0),
            "saldo FE="+s.fe+" líquidos="+Arrays.toString(s.fluid)+" gases="+Arrays.toString(s.gas));
        for(int i=0;i<s.inventory.getSlots();i++)expect(s.inventory.getStackInSlot(i).isEmpty(),"residuo en ranura "+i);
    }
    private CompoundTag stock(){var n=new CompoundTag();pad.store.save(n);return n;}
    private void refuse(String reason){
        var before=stock();
        expect(!Launch.check(pad,pilot,phase).isEmpty(),"prevuelo admitido · "+reason);
        Launch.request(pad,pilot,phase);
        expect(pad.countdown==0&&pad.flight==0&&!pilot.isPassenger()&&before.equals(stock()),
            "embarque o cobro indebido · "+reason);
    }
    private void ignite(){
        var error=Launch.check(pad,pilot,phase);
        expect(error.isEmpty(),"prevuelo · "+error);
        var before=stock();
        Launch.request(pad,pilot,phase);
        expect(pad.countdown==600&&pad.mission.equals(phase)&&before.equals(stock())
            &&pilot.getVehicle() instanceof Craft,"inicio de la cuenta");
        var cabin=(Craft)pilot.getVehicle();
        expect(cabin.type().equals("luna_down")&&cabin.age==-600&&cabin.position().distanceTo(pilot.position())<1,
            "embarque fuera del acceso");
        var launch=pad.state.getUUID("launch");
        for(int left=599;left>=0;left--){
            var previous=cabin.position();
            Launch.tick(pad);
            cabin.positionRider(pilot);
            if(left==300)Launch.request(pad,pilot,phase);
            expect(pad.countdown==left&&launch.equals(pad.state.getUUID("launch")),"cuenta interrumpida en T-"+left);
            expect(pilot.getVehicle()==cabin&&cabin.age==-left&&cabin.position().distanceTo(previous)<1,
                "salto durante el embarque en T-"+left);
            if(left>0)expect(pad.flight==0&&(left%20!=0&&left!=1||before.equals(stock())),"cobro en T-"+left);
        }
        Launch.request(pad,pilot,phase);
        expect(pad.flight==1&&pilot.getVehicle()==cabin&&cabin.position().distanceTo(cabin.from)<.01
            &&launch.equals(pad.state.getUUID("launch")),"encendido o doble lanzamiento");
        empty();
    }
    private Craft cabin(boolean arrival){return cabin(arrival,0);}
    private Craft cabin(boolean arrival,int age){
        expect(pilot.getVehicle() instanceof Craft,"sin cabina");
        var c=(Craft)pilot.getVehicle();
        var n=pilot.getPersistentData();
        expect(c.type().equals(phase)&&c.sealed()&&c.team.equals(pad.team)&&c.age==age
            &&c.extra.getBoolean("arrival")==arrival&&c.extra.hasUUID("flight")
            &&c.level()==pilot.serverLevel()&&c.hasPassenger(pilot)&&c.getEntityData().get(Craft.TIME)==age
            &&c.getUUID().equals(n.getUUID("moRide"))&&c.extra.getUUID("flight").equals(n.getUUID("moFlight")),
            "cabina o pasajero incorrecto · "+c.type());
        return c;
    }
    // Dos entidades distintas, vinculadas al mismo vuelo, antes del descenso lunar.
    // El tramo orbital no depende de tener la ISS ni de que su muelle esté libre.
    private Craft transit(Craft c,UUID flight){
        var orbit=pilot.server.getLevel(Orbital.ORBIT);
        expect(orbit!=null&&StarshipFlight.EARTH_END>0&&StarshipFlight.SPLIT-StarshipFlight.EARTH_END>=300
            &&StarshipFlight.IGNITION>StarshipFlight.SPLIT&&StarshipFlight.END==Craft.duration(phase,false),
            "secuencia de separación orbital");
        var start=c.position();
        var craftKey="flight_luna_craft";
        double peak=0,coast=0,burn=0;
        for(int tick=1;tick<=StarshipFlight.END;tick++){
            if(c.level()==earth)Launch.tick(pad);
            var previous=c.position();
            c.advance();
            if(tick==StarshipFlight.END)break;
            if(tick==StarshipFlight.EARTH_END){
                var old=c;
                expect(old.isRemoved()&&pilot.serverLevel()==orbit&&peak>1100,
                    "no cruzó a órbita en vuelo alto · altura "+peak);
                c=cabin(false,tick);
                expect(!old.getUUID().equals(c.getUUID())&&c.from.distanceTo(c.position())<.01
                    &&c.position().distanceTo(Vec3.atCenterOf(Book.iss(team)))>256,
                    "inserción en la ISS o entidad orbital inválida");
            }
            c.positionRider(pilot);
            var nav=c.getEntityData();
            expect(c.age==tick&&pilot.getVehicle()==c&&c.hasPassenger(pilot)&&c.level()==pilot.serverLevel()
                &&pilot.position().distanceTo(c.position())<2&&nav.get(Craft.NAV)==Craft.DEPARTURE
                &&tick-nav.get(Craft.TIME)>=0&&tick-nav.get(Craft.TIME)<5,
                "piloto o reloj de salida desincronizado en "+tick);
            expect(flight.equals(c.extra.getUUID("flight"))&&flight.equals(team.getUUID("flight_luna"))
                &&c.getUUID().equals(team.getUUID(craftKey))&&c.team.equals(pad.team)
                &&!team.getBoolean("directLanded")&&!pad.state.getBoolean("soloB"),
                "se perdió o duplicó el viaje en "+tick);
            if(tick<StarshipFlight.EARTH_END){
                peak=c.getY()-start.y;
                double dy=c.getY()-previous.y;
                expect(c.level()==earth&&Math.abs(peak-StarshipFlight.rise(tick))<.001
                    &&(tick<=60?dy==0:dy>0&&dy<3.2)&&StarshipFlight.thrust(tick)==0,
                    "ascenso detenido, irregular o encendido de B prematuro en "+tick+" · altura "+peak);
            }else{
                double step=c.position().distanceTo(previous);
                expect(c.level()==orbit&&c.position().distanceTo(StarshipFlight.orbitPosition(c.from,tick))<.001
                    &&(tick==StarshipFlight.EARTH_END||step>.3&&step<1.2),"trayectoria orbital interrumpida en "+tick);
                if(tick==StarshipFlight.EARTH_END||tick==StarshipFlight.SPLIT-1||tick==StarshipFlight.IGNITION+40)
                    persist(c,flight);
                if(tick==StarshipFlight.SPLIT-1){
                    coast=step;
                    expect(StarshipFlight.boost(tick)==0&&StarshipFlight.pitch(tick)==-90,
                        "Super Heavy todavía empuja o la nave no completó el giro");
                }
                if(tick<=StarshipFlight.IGNITION)expect(StarshipFlight.thrust(tick)==0,"motor de B prematuro");
                if(tick==StarshipFlight.IGNITION+80){
                    burn=step;
                    expect(StarshipFlight.thrust(tick)>.95&&burn>coast+.07,"la etapa superior no aceleró");
                }
            }
        }
        System.out.printf(Locale.ROOT,"ORBITAL ASCENT height=%.2f orbit=%d separation=%d ignition=%d coast=%.3f burn=%.3f%n",
            peak,StarshipFlight.EARTH_END,StarshipFlight.SPLIT,StarshipFlight.IGNITION,coast,burn);
        return c;
    }
    private void fly(String route,ServerLevel destination){
        boolean outbound=destination==moon;
        phase=route;
        var c=cabin(false);
        var flight=c.extra.getUUID("flight");
        var key="flight_luna_craft";
        expect(journeys.add(flight)&&c.getUUID().equals(team.getUUID(key)),"identificador de viaje repetido");
        var start=c.position();
        float health=pilot.getHealth();
        int uses=pad.state.getInt("b");
        expect(Craft.duration(route,false)==1800,"duración de la salida");
        if(outbound)c=transit(c,flight);
        else for(int tick=1;tick<=1800;tick++){
            var previous=c.position();
            c.advance();
            if(tick<1800){
                c.positionRider(pilot);
                expect(c.age==tick&&pilot.getVehicle()==c&&c.position().distanceTo(previous)<2.5
                    &&c.getEntityData().get(Craft.NAV)!=Craft.BLOCKED,"salida interrumpida en "+tick);
                if(tick<LunarAscent.ENTER)expect(pilot.getZ()-c.getZ()>4.62&&pilot.getY()>=c.getY()+.19,
                    "pasajero fuera de la plataforma en "+tick);
                if(tick==92)expect(Math.abs(pilot.getY()-c.getY()-11.396)<.01,"no llegó a la compuerta");
                if(tick==148)expect(pilot.getY()-c.getY()>14&&LunarAscent.power(tick)>.99,"sin cabina o ignición");
                if(tick==260)expect(c.getY()>start.y+20&&LunarAscent.main(tick)>.99,"sin encendido principal");
                if(tick==900)expect(c.position().distanceTo(start)>300,"sin desplazamiento a mitad de viaje");
            }
        }
        expect(c.isRemoved()&&pilot.serverLevel()==destination,"no se completó el cambio de dimensión");
        c=cabin(true);
        expect(flight.equals(c.extra.getUUID("flight"))&&c.getUUID().equals(team.getUUID(key)),
            "identidad perdida al cambiar de dimensión");
        if(outbound){
            int parked=pad.flight;
            Launch.tick(pad);
            expect(pad.state.getBoolean("away")&&pad.flight==parked&&!pad.state.getBoolean("soloB")
                &&pad.service==0,"la plataforma recuperó B antes del regreso");
            empty();
        }
        int end=1200;
        expect(Craft.duration(route,true)==end,"duración de llegada");
        double maxStep=0;
        for(int tick=1;tick<end;tick++){
            var previous=c.position();
            if(outbound&&tick==840)obstructApproach(c);
            c.advance();
            c.positionRider(pilot);
            double step=c.position().distanceTo(previous);
            maxStep=Math.max(step,maxStep);
            expect(c.age==tick&&pilot.getVehicle()==c&&step<1&&pad.state.getInt("b")==uses
                &&c.getEntityData().get(Craft.NAV)==Craft.DESCENT,
                "salto o desembarco prematuro en "+tick+" · "+step);
            if(outbound)touchdown(c,previous,tick);
            else{
                expect(pad.flight==1800+tick&&pad.state.getBoolean("away"),"reloj del pórtico · "+tick);
                if(tick==400)expect(Math.abs(c.getY()-c.to.y-9.70)<.01,"captura fuera de altura");
                if(tick>=520)expect(c.position().distanceTo(c.to)<.001,"apoyo fuera de la base");
            }
            if(tick==end/2)persist(c,flight);
        }
        expect(maxStep>.01,"llegada sin movimiento");
        c.advance();
        var feet=pilot.blockPosition();
        expect(c.isRemoved()&&!pilot.isPassenger()&&pilot.serverLevel()==destination&&!team.hasUUID(key)
            &&!pilot.getPersistentData().contains("moRide")&&!pilot.getPersistentData().contains("moFlight"),
            "sin desembarco");
        expect(destination.getBlockState(feet.below()).isFaceSturdy(destination,feet.below(),Direction.UP)
            &&destination.noCollision(pilot)&&destination.getFluidState(feet).isEmpty()&&pilot.fallDistance==0
            &&pilot.isAlive()&&pilot.getHealth()==health&&!pilot.isOnFire(),"salida insegura · "+feet);
        System.out.printf(Locale.ROOT,"ORBITAL DIRECT %s ticks=1800+%d maxStep=%.3f exit=%s%n",
            route,end,maxStep,feet.toShortString());
    }
    private void obstructApproach(Craft c){
        var pos=BlockPos.containing(c.to).above(4);
        var old=moon.getBlockState(pos);
        var previous=c.position();
        expect(old.isAir()&&moon.setBlock(pos,Blocks.STONE.defaultBlockState(),2),"no se pudo bloquear el descenso");
        try{
            // Dos segundos en espera. No avanzar la animación ni saltar al último tick.
            for(int tick=0;tick<40;tick++){
                c.advance();
                expect(c.getEntityData().get(Craft.NAV)==Craft.BLOCKED&&pilot.getVehicle()==c
                    &&!team.getBoolean("directLanded")&&c.position().distanceTo(previous)<.001,
                    "la nave avanzó con la zona bloqueada");
            }
        }finally{moon.setBlock(pos,old,2);}
    }
    private void touchdown(Craft c,Vec3 previous,int tick){
        expect(c.getY()<=previous.y&&c.getY()>=c.to.y&&c.position().distanceTo(previous)<.35,
            "descenso lunar inestable · "+tick);
        if(tick>=840)expect(Math.hypot(c.getX()-c.to.x,c.getZ()-c.to.z)<.001,"deriva lateral en la vertical");
        if(tick>1080&&tick<=1140)expect(Math.abs(previous.y-c.getY()-.025)<.0001,"velocidad final de alunizaje");
        if(tick>=1140)expect(c.position().distanceTo(c.to)<.001&&c.getEntityData().get(Craft.RANGE)<.01,
            "contacto lunar impreciso");
    }
    private void persist(Craft c,UUID flight){
        var n=new CompoundTag();
        c.addAdditionalSaveData(n);
        var copy=new Craft(Orbital.CRAFT.get(),c.level());
        copy.readAdditionalSaveData(n.copy());
        boolean arrival=c.extra.getBoolean("arrival");
        expect(copy.age==c.age&&copy.type().equals(phase)&&(!arrival||copy.to.equals(c.to))&&copy.from.equals(c.from)
            &&copy.getEntityData().get(Craft.TIME)==c.age&&copy.getEntityData().get(Craft.NAV)==(arrival?Craft.DESCENT:Craft.DEPARTURE)
            &&copy.extra.getBoolean("arrival")==arrival&&copy.extra.getUUID("flight").equals(flight),
            "pérdida de la trayectoria al guardar");
    }
    private void refuseReturn(Machine station,String reason){
        station.press(pilot,"regreso_directo");
        expect(!pilot.isPassenger()&&team.getBoolean("directLanded")&&!team.hasUUID("flight_luna_craft")
            &&pad.state.getBoolean("away")&&pad.service==0,"regreso inseguro · "+reason);
    }
    private Machine lunarConsole(){
        expect(team.contains("directSite"),"sin coordenadas de alunizaje");
        var site=BlockPos.of(team.getLong("directSite"));
        expect(pilot.blockPosition().equals(site.south(8))&&LunarSite.clear(moon,site),"salida lunar incorrecta");
        var control=moon.getBlockEntity(site.south(7));
        expect(control instanceof Machine station&&station.kind().equals("terminal_nave")
            &&station.team.equals(pad.team)&&Worlds.actions(station).containsAll(List.of("desplegar","regreso_directo")),
            "terminal incorrecta · "+site.south(7));
        var station=(Machine)control;
        // Verificar tanto el volumen del casco como el espacio de la escotilla.
        for(var pos:List.of(site.above(10),site.south(8).above())){
            var old=moon.getBlockState(pos);
            expect(old.isAir()&&moon.setBlock(pos,Blocks.STONE.defaultBlockState(),2),"no se pudo obstruir "+pos);
            try{
                expect(!LunarSite.clear(moon,site),"obstáculo ignorado en "+pos);
                refuseReturn(station,"obstáculo en "+pos);
            }
            finally{moon.setBlock(pos,old,2);}
        }
        expect(LunarSite.clear(moon,site),"sitio bloqueado tras retirar los obstáculos");
        return station;
    }
}
