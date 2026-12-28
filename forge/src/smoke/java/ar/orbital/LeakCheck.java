package ar.orbital;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import mekanism.common.item.gear.ItemJetpack;
import mekanism.common.item.interfaces.IJetpackItem;
import mekanism.common.registries.MekanismGases;
import mekanism.common.registries.MekanismItems;
import mekanism.common.util.ChemicalUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Prueba de cliente aislado tras StayCheck. Todas las operaciones se hacen en el servidor. */
public final class LeakCheck {
    private final ServerPlayer p;
    private final ServerLevel level;
    private final CompoundTag team;
    private final String id;
    private final int room;
    private final BlockPos wall,gate,rail;
    private final Direction axis;
    private final BlockState panel;
    private final Map<BlockPos,BlockState> doors=new LinkedHashMap<>();
    private BlockEvent.BreakEvent lastBreak;
    private int elapsed;

    private LeakCheck(ServerPlayer p,CompoundTag t){
        this.p=p;level=p.serverLevel();team=t;id=Worlds.team(p);
        int dome=-1;
        for(int i=1;i<t.getInt("rooms");i++){
            if("iss_cupula".equals(OrbitalStation.type(t,i)))dome=i;
            var base=OrbitalStation.gate(t,i);
            var across=OrbitalStation.direction(t,i).getClockWise();
            for(int x=-2;x<=2;x++)for(int y=0;y<3;y++){
                var q=base.relative(across,x).above(y);
                doors.put(q,level.getBlockState(q));
            }
        }
        if(dome<0)throw new IllegalStateException("ISS LEAK sin cúpula");
        room=dome;
        gate=OrbitalStation.gate(t,room);
        axis=OrbitalStation.direction(t,room);
        wall=OrbitalStation.center(t,room).south(5).above();
        // Pieza de ensayo junto a la fuga. La proyección de la abertura queda libre.
        rail=wall.west().south(2);
        panel=level.getBlockState(wall);
    }

    static void run(ServerPlayer p,CompoundTag t){
        if(!p.server.isSameThread()||p.level().dimension()!=Orbital.ORBIT||!OrbitalStation.modern(t)
                ||p.isPassenger()||p.containerMenu!=p.inventoryMenu||Book.get(p.server).read(Worlds.team(p))!=t)
            throw new IllegalStateException("ISS LEAK requiere la ISS de prueba y un jugador libre en el hilo de servidor");
        var c=new LeakCheck(p,t);
        var teamCopy=t.copy();var data=p.getPersistentData();var playerCopy=data.copy();
        var mode=p.gameMode.getGameModeForPlayer();
        var pos=p.position();var velocity=p.getDeltaMovement();
        var pose=p.getPose();var forced=p.getForcedPose();
        boolean horizontal=p.horizontalCollision,vertical=p.verticalCollision,below=p.verticalCollisionBelow,minor=p.minorHorizontalCollision;
        float yaw=p.getYRot(),head=p.getYHeadRot(),pitch=p.getXRot(),fall=p.fallDistance;
        float walk=p.walkDist,fly=p.flyDist;
        boolean shift=p.isShiftKeyDown(),ground=p.onGround(),marked=p.hurtMarked,impulse=p.hasImpulse;
        var abilities=new CompoundTag();p.getAbilities().addSaveData(abilities);
        var hand=p.getMainHandItem();var offhand=p.getOffhandItem();
        var chest=p.getItemBySlot(EquipmentSlot.CHEST);
        var tile=c.level.getBlockEntity(c.wall);
        var tileData=tile==null?null:tile.saveWithFullMetadata();
        var bar=c.level.getBlockState(c.rail);var support=c.level.getBlockState(c.rail.south());
        c.require(bar.isAir()&&support.isAir(),"espacio exterior para la sujeción de prueba");
        MinecraftForge.EVENT_BUS.register(c);
        try{
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            p.setItemSlot(EquipmentSlot.CHEST,chest.copy());
            data.remove("moGrip");data.remove("moAnchor");data.remove("moWallAnchor");data.remove("moOutside");
            Microgravity.clearDrift(p);
            p.setShiftKeyDown(false);
            c.check();
        }finally{
            MinecraftForge.EVENT_BUS.unregister(c);
            try{
                if(!c.level.getBlockState(c.rail).equals(bar))c.level.setBlockAndUpdate(c.rail,bar);
                if(!c.level.getBlockState(c.rail.south()).equals(support))c.level.setBlockAndUpdate(c.rail.south(),support);
                if(!c.level.getBlockState(c.wall).equals(c.panel))c.level.setBlockAndUpdate(c.wall,c.panel);
                if(tileData!=null&&c.level.getBlockEntity(c.wall)!=null){
                    var current=c.level.getBlockEntity(c.wall);
                    current.load(tileData);current.setChanged();
                }
                c.doors.forEach((q,state)->{
                    if(!c.level.getBlockState(q).equals(state))c.level.setBlockAndUpdate(q,state);
                });
            }finally{
                restore(t,teamCopy);Book.get(p.server).setDirty();
                Breach.clearImpulse(p);
                Microgravity.clearDrift(p);
                if(p.containerMenu!=p.inventoryMenu)p.closeContainer();
                p.setItemInHand(InteractionHand.MAIN_HAND,hand);
                p.setItemInHand(InteractionHand.OFF_HAND,offhand);
                p.setItemSlot(EquipmentSlot.CHEST,chest);
                p.setGameMode(mode);p.getAbilities().loadSaveData(abilities);p.onUpdateAbilities();
                p.teleportTo(c.level,pos.x,pos.y,pos.z,yaw,pitch);p.setYHeadRot(head);
                p.setForcedPose(forced);p.setPose(pose);
                p.horizontalCollision=horizontal;p.verticalCollision=vertical;
                p.verticalCollisionBelow=below;p.minorHorizontalCollision=minor;p.walkDist=walk;p.flyDist=fly;
                p.setShiftKeyDown(shift);p.setOnGround(ground);p.fallDistance=fall;
                restore(data,playerCopy);p.inventoryMenu.broadcastChanges();
                Microgravity.sync(p,!p.getAbilities().flying&&!p.isSpectator());
                p.setDeltaMovement(velocity);p.hurtMarked=marked;p.hasImpulse=impulse;
            }
        }
        c.require(teamCopy.equals(t)&&c.level.getBlockState(c.wall).equals(c.panel)
            &&c.level.getBlockState(c.rail).equals(bar)&&c.level.getBlockState(c.rail.south()).equals(support)
            &&c.doors.entrySet().stream().allMatch(e->c.level.getBlockState(e.getKey()).equals(e.getValue()))
            &&p.gameMode.getGameModeForPlayer()==mode&&p.position().distanceToSqr(pos)<1e-8
            &&p.getPose()==pose&&p.getForcedPose()==forced&&ItemStack.matches(chest,p.getItemBySlot(EquipmentSlot.CHEST))
            &&ItemStack.matches(hand,p.getMainHandItem())&&ItemStack.matches(offhand,p.getOffhandItem()),
            "restauración de la prueba");
        System.out.println("ORBITAL ISS LEAK PASSED survival=protected creative=broken isolation=closed pull=verified repair=pressurized restored=true hole=1x1 inertia=constant grip=held cable=limited jet=braked mekanism=1mB rail=exterior pushOff=single wallAnchor=verified");
    }
    private static void restore(CompoundTag target,CompoundTag saved){
        for(var key:new ArrayList<>(target.getAllKeys()))target.remove(key);
        target.merge(saved);
    }
    private void require(boolean condition,String message){
        if(!condition)throw new IllegalStateException("ISS LEAK "+message+" sector="+room+" pared="+wall+
            " jugador="+p.position()+" v="+p.getDeltaMovement()+" tick="+elapsed+" O2="+team.getInt("issO2"));
    }
    // El intento de rotura pasa por ForgeHooks y los handlers del mundo, incluido Worlds.protect.
    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
    public void onBreak(BlockEvent.BreakEvent e){
        if(e.getLevel()==level&&e.getPlayer()==p&&e.getPos().equals(wall))lastBreak=e;
    }
    private void attempt(GameType mode){
        p.setGameMode(mode);p.getAbilities().flying=false;
        require(p.gameMode.getGameModeForPlayer()==mode&&p.getMainHandItem().isEmpty()&&p.getOffhandItem().isEmpty(),
            "manos libres en "+mode);
        var ray=Vec3.atCenterOf(wall).subtract(p.getEyePosition());
        p.setYRot((float)Math.toDegrees(Math.atan2(-ray.x,ray.z)));
        // LivingEntity.getViewYRot(1) toma la cabeza al trazar el rayo en el servidor.
        p.setYHeadRot(p.getYRot());
        p.setXRot((float)-Math.toDegrees(Math.atan2(ray.y,ray.horizontalDistance())));
        var pick=p.pick(p.getBlockReach(),1,false);
        require(pick instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK
            &&hit.getBlockPos().equals(wall)&&p.canReach(wall,0),"panel fuera del alcance real en "+mode+
            " hit="+pick.getType()+" @ "+pick.getLocation()+" alcance="+p.getBlockReach());
        lastBreak=null;
        boolean broken=p.gameMode.destroyBlock(wall);
        boolean creative=mode==GameType.CREATIVE;
        require(lastBreak!=null&&lastBreak.isCanceled()!=creative&&broken==creative,"BreakEvent en "+mode);
        require(creative?level.isEmptyBlock(wall):level.getBlockState(wall).equals(panel),"estado del panel en "+mode);
    }
    private void tool(ItemStack stack,boolean allowed){
        p.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var event=new BlockEvent.BreakEvent(level,wall,panel,p);
        Worlds.protect(event);
        require(event.isCanceled()!=allowed,"herramienta "+stack);
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
    }
    private void tick(){
        Breach.tick(level,id,team,level.getGameTime()+elapsed);
        // Mismo intervalo que el tick de bloque. Solamente Breach puede pedir el cierre.
        if(++elapsed%3==0)Bulkhead.advance(level,gate);
    }
    private void door(boolean eva,boolean opens){
        require(Bulkhead.closed(level,gate,axis),"aislamiento del sector");
        var start=p.position();var velocity=p.getDeltaMovement();
        var helmet=p.getItemBySlot(EquipmentSlot.HEAD);
        try{
            if(!eva)p.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
            p.setPos(Vec3.atBottomCenterOf(gate.relative(axis,2)).add(0,.01,0));
            require(Gear.eva(p)==eva&&level.noCollision(p,p.getBoundingBox())&&p.canReach(gate.above(),0),
                "acceso interior al mamparo");
            var hit=new BlockHitResult(Vec3.atCenterOf(gate.above()),axis,gate.above(),false);
            var click=p.gameMode.useItemOn(p,level,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            require(click.consumesAction(),"clic en el mamparo");
            if(opens){
                for(int i=0;i<6;i++)Bulkhead.advance(level,gate);
                require(Bulkhead.open(level,gate,axis),"apertura después de presurizar");
            }else require(Bulkhead.closed(level,gate,axis),
                    eva?"apertura durante la descompresión":"apertura al vacío sin EVA");
        }finally{
            if(!eva)p.setItemSlot(EquipmentSlot.HEAD,helmet);
            p.setPos(start);p.setDeltaMovement(velocity);
        }
    }
    private void approach(){approach(false);}
    private void approach(boolean cable){
        p.setPos(Vec3.atBottomCenterOf(wall.north(3).below().east(cable?2:0)).add(0,.01,0));
        p.setDeltaMovement(Vec3.ZERO);
        p.horizontalCollision=false;p.verticalCollision=false;p.verticalCollisionBelow=false;p.minorHorizontalCollision=false;
        require(!p.noPhysics&&level.noCollision(p,p.getBoundingBox())&&OrbitalStation.roomAt(team,p.blockPosition())==room,
            "aproximación interior");
    }
    private void check(){
        require(!panel.isAir()&&level.isEmptyBlock(wall.south())&&level.isEmptyBlock(wall.north()),"pared exterior");
        require(Gear.eva(p)&&Breach.pressurized(team,room)&&OrbitalStation.sealed(level,team,room),"condiciones iniciales");
        if(Bulkhead.closed(level,gate,axis))door(true,true);
        require(Bulkhead.open(level,gate,axis),"compuerta inicial abierta");
        approach();
        p.move(MoverType.SELF,new Vec3(0,0,4));
        require(p.horizontalCollision&&p.getBoundingBox().maxZ<=wall.getZ()+1e-6,"atravesó el cristal intacto");
        approach();
        attempt(GameType.SURVIVAL);
        tool(new ItemStack(Items.STICK),false);
        tool(new ItemStack(Items.IRON_PICKAXE),true);
        tool(new ItemStack(Orbital.item("paxel")),true);
        require(Worlds.air(p),"presión tras el intento cancelado");
        leak(false);
        door(true,true);
        require(level.setBlockAndUpdate(rail.south(),Orbital.block("orb_chasis").defaultBlockState())
                &&level.setBlockAndUpdate(rail,Orbital.block("pasamanos").defaultBlockState())
                &&OrbitalStation.roomAt(team,rail)<0&&level.getBlockState(rail.south()).isFaceSturdy(level,rail.south(),Direction.NORTH),
            "barra exterior sobre soporte macizo");
        leak(true);
    }
    private void wallAnchor(){
        var anchor=OrbitalStation.anchor(team,room);
        var hit=StayCheck.target(p,anchor);
        require(hit!=null&&level.getBlockState(anchor).is(Orbital.block("anclaje_mural")),
            "acceso al anclaje de la cúpula");
        var result=p.gameMode.useItemOn(p,level,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        require(result.consumesAction()&&anchor.equals(CabinInteraction.wallAnchor(p)),"conexión del carrete antes de la fuga");
    }
    private void hold(){
        // Atrapar la barra al salir por la brecha, sin desplazar al jugador ni simular el impacto.
        var hit=StayCheck.target(p,rail);
        require(hit!=null&&p.canReach(rail,0)
            &&level.noCollision(p,p.getBoundingBox())&&CabinInteraction.exteriorRail(p,rail)
            &&p.getDeltaMovement().z>.15,"pasamanos visible y alcanzable durante la expulsión");
        var result=p.gameMode.useItemOn(p,level,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        var data=p.getPersistentData();
        require(result.consumesAction()&&data.getLong("moGrip")==rail.asLong()&&data.getLong("moAnchor")==rail.asLong()
            &&p.getDeltaMovement().lengthSqr()<1e-10&&!data.contains("moOrbitalDrift"),"fijación y frenado en la barra");
    }
    private void pushOff(){
        var data=p.getPersistentData();
        var suit=p.getItemBySlot(EquipmentSlot.CHEST).getOrCreateTag();
        int fe=suit.getInt("fe");
        p.setYRot(0);p.setYHeadRot(0);p.setXRot(0);
        require(Microgravity.pushOff(p)&&!Microgravity.pushOff(p)&&!data.contains("moGrip")
            &&data.getLong("moAnchor")==rail.asLong()&&suit.getInt("fe")==fe
            &&Microgravity.drift(p).distanceToSqr(new Vec3(0,0,.12))<1e-10,
            "impulso de brazos único, sin energía y con cable");
    }
    private void thrust(int pulse){
        int clock=p.tickCount;
        try{
            // Cada pulso ocupa su propio tick de simulación durante el ensayo de alcance.
            p.tickCount=clock+pulse;
            int before=p.getItemBySlot(EquipmentSlot.CHEST).getOrCreateTag().getInt("fe");
            var speed=Microgravity.drift(p).z;
            require(Microgravity.jet(p,1)&&Microgravity.drift(p).z>speed
                &&p.getItemBySlot(EquipmentSlot.CHEST).getOrCreateTag().getInt("fe")==before-Gear.THRUST_FE,
                "avance EVA con cable "+pulse);
        }finally{p.tickCount=clock;}
    }
    private void jetpack(int brake){
        var suit=p.getItemBySlot(EquipmentSlot.CHEST);
        var before=suit.copy();
        int clock=p.tickCount;
        var v=Microgravity.drift(p);
        ItemJetpack pack=MekanismItems.JETPACK.get();
        var empty=new ItemStack(pack);
        var full=ChemicalUtil.getFilledVariant(new ItemStack(pack),1L,MekanismGases.HYDROGEN);
        pack.setMode(empty,IJetpackItem.JetpackMode.NORMAL);
        pack.setMode(full,IJetpackItem.JetpackMode.NORMAL);
        try{
            // Simular el pulso anterior al del EVA, sin adelantar el reloj del servidor.
            p.tickCount=clock-1;
            p.setItemSlot(EquipmentSlot.CHEST,empty);
            require(!pack.canUseJetpack(empty)&&!Microgravity.jet(p,brake)&&v.equals(Microgravity.drift(p)),
                "el jetpack vacío frenó sin H₂");
            p.setItemSlot(EquipmentSlot.CHEST,full);
            require(pack.canUseJetpack(full)&&Microgravity.jet(p,brake),"no accionó el jetpack con 1 mB de H₂");
            var slower=Microgravity.drift(p);
            require(slower.length()<v.length()&&slower.dot(v)>0&&!pack.canUseJetpack(full),
                "freno del jetpack o consumo de H₂ incorrecto");
            p.tickCount=clock;
            require(!Microgravity.jet(p,brake)&&slower.equals(Microgravity.drift(p)),
                "el jetpack agotado volvió a frenar al tick siguiente");
            System.out.println("ISS LEAK Mekanism jetpack="+v+" -> "+slower+" H2=1mB empty=blocked");
        }finally{
            p.tickCount=clock;
            p.setItemSlot(EquipmentSlot.CHEST,suit);
        }
        require(ItemStack.matches(before,p.getItemBySlot(EquipmentSlot.CHEST))&&Gear.eva(p),"restauración del traje EVA");
    }
    private void brake(){
        int brake=16|32;
        jetpack(brake);
        var v=Microgravity.drift(p);
        var suit=p.getItemBySlot(EquipmentSlot.CHEST);
        int charge=suit.getOrCreateTag().getInt("fe");
        require(charge>=4,"batería EVA sin carga");
        suit.getOrCreateTag().putInt("fe",0);
        require(!Microgravity.jet(p,brake)&&v.equals(Microgravity.drift(p)),"freno sin energía");
        suit.getOrCreateTag().putInt("fe",charge);
        require(Microgravity.jet(p,brake),"no accionó el propulsor EVA");
        var slower=Microgravity.drift(p);
        require(slower.length()<v.length()&&slower.dot(v)>0&&suit.getOrCreateTag().getInt("fe")==charge-4,
            "frenada EVA o coste incorrecto");
        require(!Microgravity.jet(p,brake)&&slower.equals(Microgravity.drift(p))
            &&suit.getOrCreateTag().getInt("fe")==charge-4,"doble impulso en un mismo tick");
        System.out.println("ISS LEAK jet="+v+" -> "+slower+" costFE=4");
    }
    private void trajectory(boolean cable){
        var data=p.getPersistentData();
        Vec3 drift=null;
        int crossing=0,coast=0,caught=-1;
        double farthest=0;
        boolean pulled=false;
        // Se avanza con la misma caja de colisión del jugador. Desde la rotura
        // hasta el fin de la trayectoria no se modifica la posición a mano.
        // 80 ticks de venteo y un segundo adicional para medir el vuelo ya sin flujo de aire.
        for(int n=0;n<100;n++){
            var prior=p.position();
            tick();
            if(n==0)require(!Breach.pressurized(team,room),"el evento de rotura no activó la fuga");
            Microgravity.sync(p,true);
            require(!p.noPhysics&&prior.distanceToSqr(p.position())<1e-10,"salto de posición antes de mover");
            if(cable&&n<3){
                require(OrbitalStation.anchor(team,room).equals(CabinInteraction.wallAnchor(p))
                    &&!data.contains("moGrip")&&!data.contains("moAnchor")&&!Breach.pulling(p)&&!Breach.crawling(p)
                    &&p.getDeltaMovement().lengthSqr()<1e-10,"succión con el carrete mural conectado");
                if(n==2){
                    p.setShiftKeyDown(true);Gear.tick(p);p.setShiftKeyDown(false);
                    require(!data.contains("moWallAnchor"),"soltar el carrete en plena fuga");
                }
                continue;
            }
            require(!data.contains("moWallAnchor"),"carrete residual durante la expulsión");
            if(Breach.pulling(p)&&!pulled){
                require(p.hurtMarked&&p.getDeltaMovement().z>0,"impulso inicial contrario a la fisura");
                pulled=true;
            }
            boolean outside=p.getBoundingBox().minZ>wall.getZ()+1&&!Breach.pulling(p);
            if(outside){
                var stored=Microgravity.drift(p);
                if(drift==null){
                    require(stored!=null&&stored.z>.15&&Math.abs(stored.x)+Math.abs(stored.y)<1e-5,
                        "sin entrega de velocidad normal al exterior");
                    drift=stored;
                }
                if(caught<0)require(drift.equals(stored)&&p.getDeltaMovement().distanceToSqr(drift)<1e-12,"pérdida de velocidad en el vacío");
                coast++;
                if(cable&&caught<0){hold();caught=n;}
            }
            if(caught>=0){
                int since=n-caught;
                if(since<3){
                    Gear.tick(p);
                    require(!Breach.pulling(p)&&!Breach.crawling(p)&&p.getDeltaMovement().lengthSqr()<1e-10
                        &&data.getLong("moGrip")==rail.asLong()&&data.getLong("moAnchor")==rail.asLong()
                        &&prior.distanceToSqr(p.position())<1e-10,"la fuga arrancó al jugador de la barra");
                }else if(since==3)pushOff();
                else if(since<=10)thrust(since-3);
            }
            require(data.contains("moAnchor")== (caught>=0)&&data.contains("moGrip")== (caught>=0&&n-caught<3),
                "sujeción inesperada");
            var v=p.getDeltaMovement();
            p.move(MoverType.SELF,v);
            var body=p.getBoundingBox();
            require(level.noCollision(p,body)&&p.position().distanceToSqr(prior)<.36*.36,"movimiento discontinuo o dentro del casco");
            if(body.maxZ>wall.getZ()+1e-6&&body.minZ<wall.getZ()+1-1e-6){
                require(Breach.crawling(p)&&p.getPose()==Pose.SWIMMING
                    &&body.minX>=wall.getX()-1e-6&&body.maxX<=wall.getX()+1+1e-6
                    &&body.minY>=wall.getY()-1e-6&&body.maxY<=wall.getY()+1+1e-6,"cuerpo fuera de la abertura 1×1");
                crossing++;
            }
            if(outside&&!cable)require(p.position().subtract(prior).distanceToSqr(drift)<1e-12,"desplazamiento exterior desigual");
            farthest=Math.max(farthest,p.position().distanceTo(Vec3.atCenterOf(rail)));
            if(cable)require(farthest<=12.01,"el cable excedió 12 bloques, longitud="+farthest);
            if(n==39)require(!Breach.canOpen(level,gate,p),"apertura durante la descompresión");
        }
        require(pulled&&crossing>2&&coast>=8&&p.getZ()>wall.getZ()+2&&OrbitalStation.roomAt(team,p.blockPosition())<0,
            "no completó la expulsión, cruce="+crossing+" deriva="+coast);
        require(!Breach.pulling(p)&&!Breach.crawling(p)&&p.getForcedPose()==null&&p.getPose()!=Pose.SWIMMING,
            "postura de arrastre retenida en el exterior");
        require(cable?caught>=0&&farthest>=11.95:farthest>12.5,"alcance incorrecto, cable="+cable+" distancia="+farthest);
        System.out.println("ISS LEAK path cable="+cable+" crossing="+crossing+" coast="+coast+" initial="+drift+" maxDistance="+farthest);
        if(!cable)brake();
    }
    private void leak(boolean cable){
        approach(cable);
        int oxygen=team.getInt("issO2");
        attempt(GameType.CREATIVE);
        p.setGameMode(GameType.SURVIVAL);
        p.setDeltaMovement(Vec3.ZERO);
        if(cable){
            wallAnchor();
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Orbital.item("ancla_eva")));
        }
        trajectory(cable);
        p.getPersistentData().remove("moAnchor");p.getPersistentData().remove("moOutside");
        p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
        Microgravity.clearDrift(p);
        approach();
        require(!Breach.pressurized(team,room)&&!Worlds.air(p),"sector sin presión");
        require(Bulkhead.closed(level,gate,axis)&&!level.getBlockState(gate).getCollisionShape(level,gate).isEmpty(),
            "mamparo sin cierre físico");
        require(OrbitalStation.sealed(level,team,OrbitalStation.parent(team,room)),"fuga al otro lado del mamparo");
        door(false,false);
        for(int i=0;i<team.getInt("rooms");i++)if(i!=room)require(Breach.pressurized(team,i),"fuga propagada a "+i);
        int lost=oxygen-team.getInt("issO2");
        require(lost>0&&lost<=400,"pérdida de oxígeno no acotada");

        // Reponer la misma pieza desde el interior, con un ítem real en supervivencia.
        p.setDeltaMovement(Vec3.ZERO);p.setShiftKeyDown(true);
        var replacement=new ItemStack(panel.getBlock());
        p.setItemInHand(InteractionHand.MAIN_HAND,replacement);
        var hit=new BlockHitResult(Vec3.atBottomCenterOf(wall),Direction.UP,wall.below(),false);
        require(!replacement.isEmpty()&&p.canReach(hit.getBlockPos(),0),"repuesto al alcance");
        var result=p.gameMode.useItemOn(p,level,replacement,InteractionHand.MAIN_HAND,hit);
        p.setShiftKeyDown(false);
        require(result.consumesAction()&&p.getMainHandItem().isEmpty()&&level.getBlockState(wall).is(panel.getBlock()),
            "reparación con pieza real "+result);
        int energy=team.getInt("issFE");
        for(int n=0;n<120;n++)tick();
        require(OrbitalStation.sealed(level,team,room)&&Breach.pressurized(team,room),"no recuperó la presión");
        require(energy-team.getInt("issFE")==600&&oxygen-team.getInt("issO2")==400,"coste de represurización");
        require(Worlds.air(p),"el jugador sigue sin aire tras la reparación");
        System.out.println("ISS LEAK sector="+room+" cable="+cable+" lostO2="+lost+" rechargeFE="+(energy-team.getInt("issFE")));
    }
}
