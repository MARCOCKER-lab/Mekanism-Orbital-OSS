package ar.orbital;

import java.util.*;
import mekanism.api.Action;
import mekanism.api.chemical.gas.GasStack;
import mekanism.common.capabilities.Capabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.items.IItemHandler;

/** Mundo descartable de ClientSmoke. Demo.create aporta solo las instalaciones y el traje.
 * El banco y el controlador reciben las piezas de sus recetas desde creativo. Se acortan
 * los relojes de montaje, mantenimiento y vuelo, nunca los saldos de la campaña. */
public final class CampaignCheck {
    private final ServerPlayer player;
    private final ServerLevel earth,moon;
    private final Machine pad,bench,desk;
    private final CompoundTag data;
    private final Set<UUID> launches=new HashSet<>();
    private ItemStack tanker=ItemStack.EMPTY;
    private UUID falcon;
    private int services,major,changes,transfers,loads,tableLoads,slots;
    private long buildFE,serviceFE,lox,oxygen,aviation,methane;
    private String phase="inicio";

    static void run(ServerPlayer p,BlockPos control){
        var check=new CampaignCheck(p,control);
        MinecraftForge.EVENT_BUS.register(check);
        try{check.campaign();}
        finally{
            MinecraftForge.EVENT_BUS.unregister(check);
            if(!p.isCreative())p.setGameMode(GameType.CREATIVE);
        }
    }

    @SubscribeEvent
    public void silence(PlayLevelSoundEvent.AtPosition e){
        if(e.getLevel() instanceof ServerLevel l&&l.getServer()==player.server&&e.getSound()!=null
            &&e.getSound().value().getLocation().getNamespace().equals(Orbital.MOD)&&e.isCancelable())e.setCanceled(true);
    }

    private CampaignCheck(ServerPlayer p,BlockPos control){
        player=p;
        earth=p.server.overworld();
        moon=p.server.getLevel(Orbital.MOON);
        expect(p.server.isSingleplayer()&&p.server.isSameThread()&&p.serverLevel()==earth&&p.isCreative()
            &&p.server.getPlayerCount()==1&&moon!=null,"requiere el servidor integrado nuevo de ClientSmoke");
        pad=machine(earth,control);
        desk=machine(earth,control.north().above());
        bench=machine(earth,Frames.axis(pad).offset(12,0,9));
        data=Book.get(p.server).read(Worlds.team(p));
        expect(!data.contains("home")&&!data.contains("repetidor")&&!data.contains("iss")
            &&!data.getBoolean("demo")&&!data.getBoolean("visit")&&pad.team.isEmpty()
            &&pad.vehicle.equals("pesada")&&pad.store.count("m01")==1&&pad.store.count("filtro")==1,
            "no se reemplaza una campaña existente");
        // Retirar exclusivamente la nave y los insumos precargados por Demo.create.
        for(Machine m:List.of(pad,bench)){
            m.load(new Machine(m.getBlockPos(),m.getBlockState()).saveWithoutMetadata());
            m.claim(player);
        }
        desk.claim(player);
        expect(Frequencies.sync(pad,player,1).isEmpty(),"sincronización de campaña");
        expect(Book.data(pad)==data&&!pad.state.getBoolean("compact"),"equipo o plataforma incorrectos");
    }

    private void campaign(){
        System.out.println("ORBITAL CAMPAIGN START · banco, estructura completa, puertos y servidor integrado");
        expect(Launch.prepare(pad,"falcon_carga").isEmpty(),"Falcon debe poder lanzar el primer repetidor");
        for(String plan:List.of("revuelo_carga","reposicion_a","estreno_dragon","falcon_dragon"))
            expect(!Launch.prepare(pad,plan).isEmpty(),"inicio prematuro de "+plan);
        moveTo(Frames.axis(pad).south(44));
        fly("repetidor");
        expect(data.getInt("repetidor")==1&&data.getBoolean("signal"),"sin cobertura del repetidor");
        fly("robot");
        survey();
        expect(Launch.prepare(pad,"revuelo_carga").isEmpty(),"el informe bloqueó la reutilización del Falcon");
        for(String satellite:List.of("telescopio","espia","pulso_ficticio")){
            fly(satellite);
            expect(data.getBoolean(satellite),"satélite sin servicio · "+satellite);
        }
        for(String cargo:List.of("iss_centro","iss_nodo","iss_energia","iss_reciclaje","iss_habitat","iss_habitat","iss_esclusa")){
            int before=data.getInt("iss");
            fly(cargo);
            expect(data.getInt("iss")==before+1,"orden de construcción de la ISS");
        }
        expect(Book.station(data),"ISS sin energía, soporte vital o sellado");
        for(String module:List.of("iss_radio","iss_lab","iss_cupula","muelle")){
            fly(module);
            expect(data.getBoolean(module)&&data.getInt("iss")==7,"ampliación de la ISS · "+module);
        }
        fly("tanque_aux");
        expect(data.getBoolean("tanque_aux"),"falta el tanque orbital");
        balance(0);
        for(int i=1;i<=6;i++){
            fly("cisterna");
            balance(i*16000);
        }
        fly("capsula");
        expect(data.getBoolean("capsula")&&transfers==6,"cápsula o trasvases incompletos");
        moveTo(pad.getBlockPos().south(2));
        fly("crew");
        expect(services==25&&major==5&&launches.size()==25&&pad.state.getInt("f")==25
            &&pad.state.getBoolean("first"),"reutilización y mantenimiento del Falcon");
        dragonRoundTrip();
        phase="montaje lunar";
        build(pad,"pesada");
        expect(pad.state.hasUUID("aID")&&pad.state.hasUUID("bID")&&pad.state.getInt("b")==0
            &&pad.state.getBoolean("first")&&falcon.equals(pad.state.getUUID("fID")),"etapas tras el montaje lunar");
        var upper=pad.state.getUUID("bID");
        balance(96000);
        // Valores calculados sobre los lotes de taller.txt, sin contar la producción de sus insumos.
        expect(loads==10&&tableLoads==11&&buildFE==84701600&&serviceFE==6000000+changes*180000L
            &&lox==394000&&aviation==298000&&methane==96000&&oxygen==18000,
            "economía · banco "+loads+" mesa "+tableLoads+" montaje "+buildFE+" revisión "+serviceFE
            +" LOX "+lox+" combustible Falcon "+aviation+" metano "+methane+" O₂ "+oxygen);
        LunarCheck.run(player,pad);
        phase="recuperación lunar";
        expect(player.serverLevel()==earth&&pad.state.getBoolean("soloB")&&pad.state.getInt("b")==1
            &&upper.equals(pad.state.getUUID("bID"))&&pad.state.getBoolean("first")
            &&falcon.equals(pad.state.getUUID("fID")),"recuperación independiente de Starship y Falcon");
        balance(96000);
        System.out.println("ORBITAL CAMPAIGN CHECK PASSED starship=1 falcon="+launches.size()+
            " tankers="+transfers+" service="+services+" major="+major+" engines="+changes+" bench="+loads+" table="+tableLoads+
            " slots="+slots+"/27 buildFE="+buildFE+" maintenanceFE="+serviceFE+" falconIgnitionFE="+launches.size()*60000+
            " pumpFE="+transfers*64000+" falconWater="+launches.size()*4000+" falconLOX="+lox+" falconO2="+oxygen+
            " aviation="+aviation+" tankCH4="+methane+" returned="+data.getBoolean("returned"));
        DistanceCheck.run(player,pad);
    }

    private void expect(boolean ok,String message){
        if(!ok)throw new IllegalStateException("ORBITAL CAMPAIGN ["+phase+"] "+message);
    }
    private Machine machine(ServerLevel level,BlockPos pos){
        expect(level.getBlockEntity(pos) instanceof Machine,"falta máquina en "+pos.toShortString());
        return (Machine)level.getBlockEntity(pos);
    }
    private void moveTo(BlockPos pos){
        player.teleportTo(earth,pos.getX()+.5,pos.getY()+.02,pos.getZ()+.5,180,0);
    }
    private IItemHandler items(Machine m){
        return m.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.SOUTH).orElseThrow(IllegalStateException::new);
    }
    private void feed(Machine m,String id,ItemStack stack){
        var io=items(m);
        expect(!stack.isEmpty()&&stack.is(Orbital.item(id))&&io.getSlots()==36,"insumo inválido "+id);
        for(int i=0;i<27&&!stack.isEmpty();i++)stack=io.insertItem(i,stack,false);
        expect(stack.isEmpty(),"no caben los insumos en 27 entradas · "+id+" x"+stack.getCount());
        for(int i=0;i<27;i++)if(!io.getStackInSlot(i).isEmpty())slots=Math.max(slots,i+1);
    }
    private void empty(Machine m){
        for(int i=0;i<36;i++)expect(m.store.inventory.getStackInSlot(i).isEmpty(),"residuo en "+m.kind()+" #"+i);
    }
    private void supply(Machine m,int amount){
        var power=m.getCapability(ForgeCapabilities.ENERGY,Direction.SOUTH).orElseThrow(IllegalStateException::new);
        int before=m.store.fe;
        expect(power.receiveEnergy(amount,true)==amount&&m.store.fe==before&&power.receiveEnergy(amount,false)==amount
            &&m.store.fe==before+amount,"falló entrada de "+amount+" FE en "+m.kind());
    }
    private void fluid(int slot,int amount){
        var pipe=pad.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.SOUTH).orElseThrow(IllegalStateException::new);
        var stack=new FluidStack(Stores.liquid(slot),amount);
        int before=pad.store.fluid[slot];
        expect(pipe.fill(stack,FluidAction.SIMULATE)==amount&&pad.store.fluid[slot]==before
            &&pipe.fill(stack,FluidAction.EXECUTE)==amount&&pad.store.fluid[slot]==before+amount,"entrada "+Stores.F[slot]);
    }
    private void build(Machine m,String id){
        var job=Plans.get(m.kind(),id);
        expect(job!=null&&job.ticks()>=2&&job.cost()>0&&!job.needs().isEmpty(),"sin receta "+id);
        expect(m.work==0&&m.vehicle.isEmpty()&&m.service==0&&m.store.fe==0,"máquina ocupada "+m.kind());
        empty(m);
        if(m==pad){
            expect(!m.begin(job,player).isEmpty()&&m.work==0,"montaje sin materiales "+id);
            if(Launch.light(id))expect(!job.needs().containsKey("rv01")&&!job.needs().containsKey("descensor"),
                "Falcon lleva un RV-01 integrado en vez de admitir una carga independiente");
        }
        job.needs().forEach((part,n)->feed(m,part,new ItemStack(Orbital.item(part),n)));
        String error=m.begin(job,player);
        expect(error.isEmpty()&&m.work==job.ticks(),"no inicia "+id+" · "+error);
        empty(m);
        int energy=Math.multiplyExact(job.ticks(),job.cost());
        supply(m,energy);
        Machine.tick(earth,m.getBlockPos(),m.getBlockState(),m);
        expect(m.progress==1&&m.store.fe==energy-job.cost(),"primer tick "+id+" · "+m.status);
        // Débito del tramo uniforme entre el primer tick y la comprobación final de estructura y salida.
        expect(m.consume((job.ticks()-2)*job.cost()),"energía del montaje "+id);
        m.progress=job.ticks()-1;
        if(m==pad)m.load(m.saveWithoutMetadata().copy());
        Machine.tick(earth,m.getBlockPos(),m.getBlockState(),m);
        expect(m.work==0&&m.store.fe==0&&(!job.vehicle()||m.vehicle.equals(id)),"final de "+id+" · "+m.status);
        buildFE+=energy;
    }
    private ItemStack tableCargo(String id){
        var stacks=net.minecraft.core.NonNullList.withSize(9,ItemStack.EMPTY);
        int slot=0;
        for(var part:Plans.recipes.get(id).needs().entrySet())
            for(int i=0;i<part.getValue();i++)stacks.set(slot++,new ItemStack(Orbital.item(part.getKey())));
        var grid=new net.minecraft.world.inventory.TransientCraftingContainer(player.inventoryMenu,3,3,stacks);
        var matches=earth.getRecipeManager().getRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,grid,earth);
        expect(matches.size()==1&&matches.get(0).getId().equals(Orbital.id(id)),"receta de carga "+id);
        var result=matches.get(0).assemble(grid,earth.registryAccess());
        expect(result.is(Orbital.item(id))&&result.getCount()==1,"lote de mesa "+id);
        tableLoads++;
        return result;
    }
    private void manifest(String cargo){
        var list=Launch.manifest(cargo,data);
        var expected=switch(cargo){
            case "robot"->Map.of("rv01",1,"descensor",1);
            case "crew"->Map.<String,Integer>of(); // El módulo de reciclaje aún conserva ambos filtros.
            case "capsula"->Map.of("capsula",1,"palet",1);
            default->Map.of(cargo,1);
        };
        expect(list.equals(expected),"manifiesto de Falcon · "+list);
        list.forEach((id,n)->{
            for(int i=0;i<n;i++){
                if(id.equals("cisterna")&&transfers>0){
                    feed(pad,id,tanker);tanker=ItemStack.EMPTY;
                }else if(Plans.recipes.get(id).mode().equals("mesa")){
                    feed(pad,id,tableCargo(id));
                }else{
                    build(bench,id);
                    var out=items(bench).extractItem(27,64,false);
                    expect(out.getCount()==1,"lote de carga "+id);
                    feed(pad,id,out);
                    empty(bench);loads++;
                }
            }
        });
        expect(pad.store.missing(list).isEmpty(),"manifiesto incompleto");
    }

    private void fly(String cargo){
        phase=(launches.size()+1)+" · "+cargo;
        boolean crew=cargo.equals("crew"),robot=cargo.equals("robot"),transfer=cargo.equals("cisterna");
        String plan=crew?"estreno_dragon":falcon==null?"falcon_carga":"revuelo_carga";
        build(pad,plan);
        expect(Launch.light(pad.vehicle)&&Launch.dragon(pad.vehicle)==crew
            &&!pad.state.getBoolean("first")&&!pad.state.hasUUID("aID")&&!pad.state.hasUUID("bID"),
            "etapas incorrectas en Falcon");
        if(falcon==null)falcon=pad.state.getUUID("fID");
        expect(falcon.equals(pad.state.getUUID("fID"))&&pad.state.getInt("f")==launches.size(),"etapa Falcon sustituida");
        var actions=Worlds.actions(pad);
        expect(actions.contains(cargo)&&!actions.contains("luna")&&actions.contains("crew")==crew
            &&actions.stream().noneMatch(Book::surface),
            "misiones de Falcon · "+actions);
        if(robot){
            var site=Habitat.landingSite(moon,data.getInt("x"));
            Worlds.track(moon,site.east(10));moon.getChunkAt(site.east(10));
        }
        if(cargo.equals("repetidor"))expect(Launch.check(pad,player,"iss_nodo").contains("iss_centro"),"orden de la ISS");
        if(cargo.equals("telescopio"))expect(Launch.check(pad,player,"robot").contains("RV-01"),"se admite otro RV-01");
        if(cargo.equals("capsula"))expect(Launch.check(pad,player,"cisterna").contains("tanque"),"séptima cisterna");
        manifest(cargo);
        if(crew)equip();
        int fuel=crew?10000:12000,tank=transfer?16000:0,line=fuel+tank;
        int gas=crew?6000:cargo.equals("iss_reciclaje")?12000:0;
        expect(Launch.fuel(pad,cargo)*1000==fuel,"presupuesto de combustible");
        fluid(0,4000);fluid(3,fuel);fluid(1,line-1);
        refusal(cargo,"mB");
        fluid(1,1);
        if(transfer){
            // La cisterna transporta metano y oxígeno. El lanzador usa su combustible propio.
            fluid(2,tank-1);refusal(cargo,"metano");fluid(2,1);
        }
        if(gas>0){
            refusal(cargo,"gaseoso");
            var pipe=pad.getCapability(Capabilities.GAS_HANDLER,Direction.SOUTH).orElseThrow(IllegalStateException::new);
            expect(pipe.insertChemical(0,new GasStack(Stores.chemical(0),gas),Action.EXECUTE).isEmpty()
                &&pad.store.gas[0]==gas,"puerto de oxígeno");
        }
        supply(pad,59999);refusal(cargo,"FE");supply(pad,1);
        var check=Launch.check(pad,player,cargo);
        expect(check.isEmpty(),"prevuelo · "+check);
        if(crew||cargo.equals("repetidor")){
            refusal("luna","incompatible");
            refusal("red_lunar","incompatible");
            refusal(crew?"repetidor":"crew","incompatible");
        }
        var before=stock();var start=player.position();
        Launch.request(pad,player,cargo);
        expect(pad.countdown==600&&before.equals(stock()),"cobro antes del encendido");
        var id=pad.state.getUUID("launch");
        expect(launches.add(id),"lanzamiento duplicado");
        String berth=Launch.berth(cargo);
        if(crew)boardDragon(start,before);
        else{pad.countdown=1;Launch.tick(pad);}
        expect(pad.countdown==0&&pad.flight==1&&pad.store.fe==0&&Arrays.stream(pad.store.fluid).allMatch(v->v==0)
            &&pad.store.gas[0]==0,"consumo al encendido · "+pad.status);
        empty(pad);
        lox+=line;oxygen+=gas;aviation+=fuel;methane+=tank;
        if(!berth.isEmpty())expect(data.hasUUID(berth)&&data.getUUID(berth).equals(id),"reserva de destino");
        pad.flight=1800;Launch.tick(pad);
        expect(pad.state.getBoolean("delivered")&&data.getBoolean("receipt_"+id),"sin entrega · "+pad.status);
        var receipt=data.copy();
        expect(Worlds.deliver(pad)&&data.equals(receipt),"entrega duplicada");
        if(transfer)pump();
        expect(pad.flight==1801&&(berth.isEmpty()||!data.contains(berth)&&!data.contains(berth+"Origin")),"reserva retenida");
        pad.flight=3000;
        if(transfer&&transfers==1){
            // La salida saturada debe retener el vehículo y la revisión hasta que haya lugar.
            for(int i=27;i<36;i++)pad.store.inventory.setStackInSlot(i,new ItemStack(Orbital.item("chapa"),64));
            Launch.tick(pad);
            expect(pad.flight==3000&&pad.service==0&&!pad.vehicle.isEmpty(),"devolución con salida ocupada");
            for(int i=27;i<36;i++)expect(items(pad).extractItem(i,64,false).getCount()==64,"salida sobrescrita");
            balance(16000);
        }
        Launch.tick(pad);
        expect(pad.vehicle.isEmpty()&&pad.flight==0&&pad.mission.isEmpty()&&!pad.state.hasUUID("aID"),"retorno · "+pad.status);
        if(transfer){
            tanker=items(pad).extractItem(27,64,false);
            expect(tanker.is(Orbital.item("cisterna"))&&tanker.getCount()==1,"no vuelve una única cisterna");
        }
        empty(pad);
        expect(pad.state.getBoolean("first")&&falcon.equals(pad.state.getUUID("fID"))
            &&pad.state.getInt("f")==launches.size()&&!pad.state.hasUUID("bID"),"etapa F no disponible");
        maintenance();
        System.out.println("ORBITAL CAMPAIGN "+phase+" via="+plan+" LOX="+line+" gasO2="+gas+
            " aviation="+fuel+" F="+pad.state.getInt("f")+" ISS="+data.getInt("iss")+" tank="+data.getInt("ch4"));
    }
    private CompoundTag stock(){var n=new CompoundTag();pad.store.save(n);return n;}
    // La secuencia tripulada no se acelera. Un salto a la cabina entre dos fases debe fallar.
    private void boardDragon(Vec3 start,CompoundTag before){
        var origin=Vec3.atBottomCenterOf(Frames.axis(pad).above());
        var lift=origin.add(6.5,0,0);
        var seat=origin.add(0,14,0);
        expect(player.getVehicle() instanceof Craft,"no comenzó el embarque");
        var c=(Craft)player.getVehicle();
        expect(c.type().equals("dragon_up")&&c.age==-600&&c.getEntityData().get(Craft.TIME)==-600
            &&c.position().distanceTo(start)<1,"la tripulación no arrancó a pie");
        double maxStep=0;
        for(int left=599;left>=0;left--){
            var was=c.position();var pilot=player.position();
            Launch.tick(pad);
            // El servidor integrado no avanza el tick de pasajeros durante este ensayo.
            c.positionRider(player);
            expect(player.getVehicle()==c&&c.age==-left&&pad.countdown==left,
                "embarque interrumpido en T-"+left+" · "+pad.status);
            expect(pilot.distanceTo(player.position())<1,"salto de la cámara en T-"+left);
            maxStep=Math.max(maxStep,was.distanceTo(c.position()));
            expect(maxStep<.65,"salto de "+maxStep+" m en T-"+left);
            if(left>0){
                expect(pad.flight==0&&!data.hasUUID("flight_dragon"),"vuelo prematuro en T-"+left);
                if(left%20==0||left==1)expect(before.equals(stock()),"cobro en T-"+left);
            }
            if(left==530)expect(c.position().distanceTo(lift)<1,"embarque fuera del ascensor");
            if(left==415)expect(c.position().distanceTo(lift.add(0,15.15,0))<1,"ascensor fuera de nivel");
            if(left==335)expect(c.position().distanceTo(seat.add(1.55,1.15,0))<1,"escotilla desalineada");
            if(left==0)expect(c.position().distanceTo(seat)<.01&&data.getUUID("flight_dragon_craft").equals(c.getUUID())
                &&c.getEntityData().get(Craft.TIME)==0,"cambio de cápsula en el encendido");
        }
        System.out.printf(Locale.ROOT,"ORBITAL DRAGON BOARDING PASSED ticks=600 maxStep=%.3f stock=preserved%n",maxStep);
    }
    private void refusal(String cargo,String reason){
        var before=stock();
        String message=Launch.check(pad,player,cargo);
        expect(!message.isEmpty()&&message.contains(reason),"se esperaba bloqueo de "+cargo+" por "+reason+" · "+message);
        Launch.request(pad,player,cargo);
        expect(pad.flight==0&&pad.countdown==0&&!player.isPassenger()&&before.equals(stock()),"cobro o embarque con prevuelo rechazado");
    }
    private void balance(int amount){
        expect(data.getInt("ch4")==amount&&data.getInt("lox")==amount,"saldo orbital esperado "+amount);
    }
    private void pump(){
        expect(pad.flight==1800&&pad.state.getInt("transfer")==16000&&data.hasUUID("inboundTank"),"bomba sin energía");
        balance(transfers*16000);
        supply(pad,64000);
        // Cada par de 10 mB pasa por la bomba de producción. Recarga NBT a mitad de la operación.
        for(int i=1;i<=1600;i++){
            Launch.tick(pad);
            if(i==713){
                pad.load(pad.saveWithoutMetadata().copy());
                expect(pad.flight==1800&&pad.state.getInt("transfer")==8870&&pad.store.fe==35480,"persistencia de trasvase");
                balance(transfers*16000+7130);
            }
        }
        expect(pad.store.fe==0&&pad.state.getInt("transfer")==0,"saldo de la bomba");
        transfers++;
    }
    private void maintenance(){
        int uses=pad.state.getInt("f"),duration=pad.service;
        boolean overhaul=uses%5==0,motor=pad.state.getBoolean("motorf");
        expect(uses>0&&duration==(overhaul?6000:uses%5<=2?1200:1800)+(motor?1800:0)
            &&pad.state.getBoolean("majorf")==overhaul,"duración de revisión del Falcon");
        expect(!Launch.prepare(pad,"revuelo_carga").isEmpty(),"montaje durante el mantenimiento");
        supply(pad,duration*100);
        if(overhaul){
            Launch.maintain(pad);
            expect(pad.service==duration&&pad.store.fe==duration*100&&!pad.state.getBoolean("paid"),"revisión sin repuestos");
            feed(pad,"pata",new ItemStack(Orbital.item("pata"),4));
            if(motor){feed(pad,"motor",new ItemStack(Orbital.item("motor")));changes++;}
            major++;
        }
        Launch.maintain(pad);
        expect(pad.service==duration-1&&pad.state.getBoolean("paid"),"revisión · "+pad.status);
        empty(pad);
        pad.load(pad.saveWithoutMetadata().copy());
        expect(pad.consume((duration-2)*100),"energía de revisión");
        pad.service=1;Launch.maintain(pad);
        expect(pad.service==0&&pad.store.fe==0&&!pad.state.getBoolean("paid")&&!pad.state.getBoolean("majorf")
            &&!pad.state.getBoolean("motorf")&&Launch.prepare(pad,"revuelo_carga").isEmpty(),
            "fin de revisión · "+pad.status);
        serviceFE+=duration*100L;services++;
    }

    // El servidor integrado está ocupado en este ensayo. Procesar el trabajo
    // pendiente de los chunks sin adelantar el reloj ni simular otro tick.
    private void awaitIndex(ServerLevel level,UUID id,BlockPos pos){
        if(level.getEntity(id) instanceof Craft)return;
        long deadline=System.nanoTime()+5_000_000_000L;
        var source=level.getChunkSource();
        while(level.getEntity(id)==null&&System.nanoTime()<deadline)
            if(!source.pollTask())java.util.concurrent.locks.LockSupport.parkNanos(100_000L);
        expect(level.getEntity(id) instanceof Craft,"vehículo fuera del índice · "+pos.toShortString()
            +" · "+source.getChunkDebugData(new net.minecraft.world.level.ChunkPos(pos)));
    }
    private void survey(){
        phase="RV-01";
        expect(data.getBoolean("rover")&&data.hasUUID("rv")&&!data.hasUUID("roverLaunch"),"RV-01 sin entrega");
        int start=desk.store.fe;
        desk.press(player,"informe");
        expect(!data.getBoolean("informe"),"informe sin muestras");
        long time=earth.getGameTime();
        for(int i=1;i<=3;i++){
            String key="muestra"+i;
            desk.press(player,key);
            expect(key.equals(data.getString("move")),"ruta "+key+" · "+desk.status);
            for(int step=0;step<64&&data.contains("move");step++){
                var from=BlockPos.of(data.getLong("rvPos"));
                Worlds.track(moon,from);moon.getChunkAt(from);
                awaitIndex(moon,data.getUUID("rv"),from);
                Worlds.rover(moon,data,time+=20,player.server,pad.team);
            }
            expect(data.getInt("samples")==i&&!data.getString(key+"_data").isEmpty(),key+" · "+data.getString("rvStatus"));
        }
        desk.press(player,"informe");
        expect(data.getBoolean("informe")&&desk.store.fe==start-200,"informe o energía de radio · "+desk.status);
        System.out.println("ORBITAL CAMPAIGN RV-01 samples=3 report=true radioFE=200");
    }
    private void equip(){
        var chest=(ChestBlockEntity)earth.getBlockEntity(Frames.axis(pad).offset(-4,0,10));
        player.setGameMode(GameType.SURVIVAL);
        expect(!player.isCreative()&&!Gear.suit(player)&&!Launch.check(pad,player,"crew").isEmpty(),"Dragon sin traje");
        for(int i=0;i<chest.getContainerSize();i++){
            var stack=chest.getItem(i);
            if(stack.getItem() instanceof Gear gear&&Plans.suits.stream().anyMatch(id->stack.is(Orbital.item(id))))
                player.setItemSlot(gear.getEquipmentSlot(),chest.removeItem(i,1));
        }
        expect(Gear.eva(player)&&Airlock.ready(player)&&player.getItemBySlot(EquipmentSlot.CHEST).hasTag(),"EVA sin preparar");
    }
    private void ride(String route,ServerLevel target){
        phase=route;
        // Los dos tramos ejecutan la transición real, incluida la creación de la segunda cabina.
        for(boolean arrival:new boolean[]{false,true}){
            expect(player.getVehicle() instanceof Craft,"sin pasajero en "+(arrival?"llegada":"salida"));
            Craft craft=(Craft)player.getVehicle();
            expect(craft.type().equals(route)&&craft.extra.getBoolean("arrival")==arrival,"trayecto incorrecto");
            craft.age=Craft.duration(route,arrival)-1;
            craft.advance();
        }
        expect(player.serverLevel()==target&&!player.isPassenger()&&!player.getPersistentData().contains("moRide"),
            "no se completó el desembarque");
        System.out.println("ORBITAL CAMPAIGN "+route+" -> "+player.blockPosition().toShortString());
    }
    private void use(Machine console,String action){
        phase=action;
        expect(console.getLevel()==player.level()&&console.team.equals(pad.team)&&Worlds.actions(console).contains(action),
            "terminal incorrecta · "+console.kind());
        console.press(player,action);
        expect(console.status.equals("Operación confirmada"),console.status);
    }
    private Craft enterDragon(BlockPos wall){
        phase="embarque voluntario en Dragon";
        var gate=Book.iss(data).north(2);
        player.teleportTo(player.serverLevel(),gate.getX()+.5,gate.getY()+.02,gate.getZ()+.5,180,0);
        var start=player.position();
        expect(data.contains("dragonHatch"),"no se abrió la compuerta");
        expect(!DragonBoarding.board(player,wall).isEmpty()&&!player.isPassenger()&&!data.hasUUID("flight_dragon_craft"),
            "embarque con la compuerta aún en movimiento");
        // El recorrido de campaña se ejecuta en un tick. Adelantar solo el reloj del mecanismo.
        data.putLong("dragonHatch",data.getLong("dragonHatch")-32);
        var hit=new BlockHitResult(Vec3.atCenterOf(wall).add(0,0,.5),Direction.SOUTH,wall,false);
        var click=new PlayerInteractEvent.RightClickBlock(player,InteractionHand.MAIN_HAND,wall,hit);
        MinecraftForge.EVENT_BUS.post(click);
        expect(click.isCanceled()&&click.getCancellationResult().consumesAction()&&player.getVehicle() instanceof Craft,
            "el clic derecho no activó el embarque en "+wall.toShortString());
        var c=(Craft)player.getVehicle();
        expect(c.type().equals("dragon_down")&&c.age==-DragonBoarding.COUNTDOWN-40
            &&c.position().distanceTo(start)<1&&player.position().distanceTo(start)<1,"salto al tocar la escotilla");
        expect(data.hasUUID("flight_dragon_craft")&&c.getUUID().equals(data.getUUID("flight_dragon_craft"))
            &&data.hasUUID("flight_dragon")&&c.extra.getUUID("flight").equals(data.getUUID("flight_dragon")),
            "falta el registro de viaje de Dragon");
        for(int tick=1;tick<=40;tick++){
            var pilot=player.position();
            c.advance();
            c.positionRider(player);
            expect(c.age==-DragonBoarding.COUNTDOWN-40+tick&&player.getVehicle()==c&&pilot.distanceTo(player.position())<1,
                "salto de la cámara al cruzar la escotilla en "+tick);
        }
        return c;
    }
    private void countdown(Craft c,int remaining){
        phase="cuenta de Dragon";
        var dock=Vec3.atBottomCenterOf(Book.iss(data).north(7));
        var seat=player.position();
        expect(DragonBoarding.COUNTDOWN==15*20&&c.age==-300&&c.position().distanceTo(dock)<.01,
            "la cuenta de 15 s debe empezar con la cabina en el puerto");
        for(int t=-299;t<=-remaining;t++){
            c.advance();
            c.positionRider(player);
            expect(c.age==t&&player.getVehicle()==c&&c.position().distanceTo(dock)<.01
                &&seat.distanceTo(player.position())<.01,"movimiento antes de la partida en "+t);
            if(t%20==0)expect(c.getEntityData().get(Craft.TIME)==t,"reloj de la cabina desincronizado en "+t);
        }
    }
    private void parkedDragon(Craft c){
        expect(c.isAlive()&&c.type().equals("dragon_down")&&!c.isVehicle()&&c.canBeCollidedWith()
            &&c.getEntityData().get(Craft.NAV)==Craft.LANDED&&c.getEntityData().get(Craft.TIME)==DragonReturn.END
            &&c.getEntityData().get(Craft.WATER)&&data.hasUUID("parkedDragon")&&c.getUUID().equals(data.getUUID("parkedDragon")),
            "se perdió la cápsula recuperada o su estado de reposo");
    }
    private void returnToEarth(Machine iss){
        // El preset plano de esta prueba no tiene océanos. Probar la alternativa seca
        // antes de preparar una laguna en un solo chunk del mundo descartable.
        phase="destino Dragon";
        var axis=Frames.axis(pad);
        var dry=Craft.returnSite(earth,data);
        expect(dry!=null&&earth.getBlockState(dry.below()).isFaceSturdy(earth,dry.below(),Direction.UP)
            &&Math.hypot(dry.getX()-axis.getX(),dry.getZ()-axis.getZ())>=18,"alternativa terrestre insegura");
        var lake=Habitat.surface(earth,axis.getX()-24,axis.getZ()-24);
        for(var pos:BlockPos.betweenClosed(lake.offset(-4,-2,-4),lake.offset(4,-1,4))){
            var state=earth.getBlockState(pos);
            expect(state.is(Blocks.GRASS_BLOCK)||state.is(Blocks.DIRT),"terreno inesperado en "+pos.toShortString());
            earth.setBlock(pos,Blocks.WATER.defaultBlockState(),2);
        }
        var orbit=player.serverLevel();
        var start=player.position();
        var wall=Book.iss(data).north(4).above();
        use(iss,"volver_tierra");
        expect(!player.isPassenger()&&player.position().equals(start)&&!data.hasUUID("flight_dragon_craft")
            &&data.contains("dragonHatch")&&data.getBoolean("dragon"),"la terminal forzó el embarque");
        var canceled=enterDragon(wall);
        countdown(canceled,1);
        awaitIndex(orbit,canceled.getUUID(),canceled.blockPosition());
        // Mayús desmonta al jugador antes de que el servidor intente recuperar el asiento.
        player.stopRiding();
        Craft.recover(player);
        var rider=player.getPersistentData();
        expect(canceled.isRemoved()&&player.serverLevel()==orbit&&!player.isPassenger()&&!rider.contains("moRide")
            &&!rider.contains("moFlight")&&!data.hasUUID("flight_dragon_craft")&&data.getBoolean("dragon")
            &&!data.getBoolean("returned")&&OrbitalStation.roomAt(data,player.blockPosition())==0,
            "cancelar en T−1 tick no devolvió al tripulante al núcleo de la ISS");
        var c=enterDragon(wall.below());
        expect(!c.getUUID().equals(canceled.getUUID()),"se reutilizó el asiento cancelado");
        countdown(c,0);
        expect(!data.contains("dragonHatch"),"escotilla abierta durante el desacople");
        phase="dragon_down";
        var dock=Vec3.atBottomCenterOf(Book.iss(data).north(7));
        var flight=data.getUUID("flight_dragon");
        for(int t=1;t<DragonReturn.ORBIT_END;t++){
            var was=c.position();var pilot=player.position();
            c.advance();
            c.positionRider(player);
            expect(c.age==t&&player.getVehicle()==c&&c.position().distanceTo(was)<.65,"salto durante desacople en "+t);
            expect(pilot.distanceTo(player.position())<1,"salto de la cámara al regresar en "+t);
            if(t==DragonReturn.UNDOCK)expect(c.getZ()<dock.z-1&&Math.abs(c.getY()-dock.y)<.01,"salida fuera del eje");
            if(t==DragonReturn.TRUNK)expect(c.getZ()<dock.z-20,"tronco separado junto a la ISS");
            if(t==DragonReturn.CONE)expect(c.getY()<dock.y-4,"no bajó después del frenado orbital");
        }
        c.advance();
        expect(player.serverLevel()==earth&&player.getVehicle() instanceof Craft&&player.getVehicle()!=c,
            "reentrada sin cápsula terrestre");
        c=(Craft)player.getVehicle();
        expect(c.type().equals(phase)&&c.extra.getBoolean("arrival")&&c.age==0
            &&flight.equals(c.extra.getUUID("flight"))&&data.getUUID("flight_dragon_craft").equals(c.getUUID()),
            "se perdió la identidad del vuelo en el cambio de dimensión");
        var site=BlockPos.containing(c.to);
        expect(c.getEntityData().get(Craft.WATER)&&earth.getFluidState(site.below()).is(FluidTags.WATER)
            &&site.closerThan(lake,6),"no eligió la laguna disponible · "+site.toShortString());
        float entry=0,drogues=0,mains=0;
        for(int t=1;t<DragonReturn.END;t++){
            var was=c.position();
            c.advance();
            c.positionRider(player);
            expect(c.age==t&&player.getVehicle()==c&&c.position().distanceTo(was)<.65&&!data.getBoolean("returned"),
                "salto o desembarco prematuro en "+t);
            double eye=player.getEyeY()-c.getY();
            expect(eye>1.3&&eye<1.8&&Math.hypot(player.getX()-c.getX(),player.getZ()-c.getZ())<.6,
                "asiento fuera de la cabina durante la reentrada en "+t+" · ojo "+eye);
            if(t<=DragonReturn.TOUCH)expect(c.getY()<=was.y&&c.getY()>=c.to.y,"altura de descenso en "+t);
            if(t==100)entry=c.getEntityData().get(Craft.RATE);
            if(t==DragonReturn.DROGUES+70)drogues=c.getEntityData().get(Craft.RATE);
            if(t==DragonReturn.MAINS+120){
                mains=c.getEntityData().get(Craft.RATE);
                var nbt=new CompoundTag();
                c.addAdditionalSaveData(nbt);
                var resumed=new Craft(Orbital.CRAFT.get(),earth);
                resumed.readAdditionalSaveData(nbt.copy());
                expect(resumed.getEntityData().get(Craft.WATER)&&resumed.getEntityData().get(Craft.NAV)==Craft.DESCENT
                    &&resumed.age==t&&resumed.to.equals(c.to)&&flight.equals(resumed.extra.getUUID("flight")),
                    "pérdida del amerizaje al cargar NBT");
            }
            if(t==DragonReturn.TOUCH)expect(c.position().distanceTo(c.to)<.01&&c.getEntityData().get(Craft.RANGE)<.01,
                "contacto fuera de la zona de recuperación");
            if(t==DragonReturn.TOUCH+8)expect(c.getY()<c.to.y&&c.getY()>c.to.y-.6,"flotación de Dragon");
        }
        expect(entry>drogues&&drogues>mains&&mains>0,"los paracaídas no redujeron la velocidad");
        c.advance();
        var shore=player.blockPosition();
        expect(!player.isPassenger()&&!player.getPersistentData().contains("moRide")&&!data.hasUUID("flight_dragon_craft")
            &&Math.hypot(shore.getX()-site.getX(),shore.getZ()-site.getZ())<=5.5
            &&earth.getBlockState(shore.below()).isFaceSturdy(earth,shore.below(),Direction.UP)
            &&earth.isEmptyBlock(shore)&&earth.isEmptyBlock(shore.above()),"desembarco sin orilla segura");
        phase="Dragon en reposo";
        parkedDragon(c);
        expect(c.isAddedToWorld()&&c.position().distanceTo(c.to)<.6,"Dragon desapareció o se alejó del lugar de amerizaje");
        var saved=c.saveWithoutId(new CompoundTag());
        var recovered=new Craft(Orbital.CRAFT.get(),earth);
        recovered.load(saved);
        parkedDragon(recovered);
        expect(c.position().distanceTo(recovered.position())<.01,"Dragon cambió de posición al recargar");
        System.out.printf(Locale.ROOT,"ORBITAL DRAGON RETURN PASSED hatch=true boarding=40 countdown=300 cancel=true parked=true dry=%s water=%s shore=%s speed=%.2f/%.2f/%.2f%n",
            dry.toShortString(),site.toShortString(),shore.toShortString(),entry,drogues,mains);
    }
    private void dragonRoundTrip(){
        var orbit=player.server.getLevel(Orbital.ORBIT);
        ride("dragon_up",orbit);
        var iss=machine(orbit,OrbitalStation.station(data,0));
        expect(data.getBoolean("dragon")&&!data.getBoolean("returned")&&Book.station(data),
            "Dragon no quedó acoplada a la ISS");
        returnToEarth(iss);
        expect(data.getBoolean("returned")&&!data.getBoolean("dragon")&&player.serverLevel()==earth
            &&Launch.prepare(pad,"revuelo_dragon").isEmpty(),"Dragon no quedó disponible");
    }
}
