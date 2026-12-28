package ar.orbital;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import mekanism.api.Upgrade;
import mekanism.client.gui.element.button.MekanismButton;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

/** Prueba temporal del mundo creado por Demo.create. Solo se compila con -Psmoke.
 * Las órdenes pasan por los widgets y por Wire. El servidor prepara y restaura la partida.
 */
final class ShopCheck {
    private static final BlockPos CONTROL=ClientSmoke.pos, AXIS=CONTROL.north(7),
        PRESS=AXIS.offset(8,0,9), BANK=AXIS.offset(12,0,9), REACTOR=AXIS.offset(16,1,9), RADIO=AXIS.offset(0,1,6), DISH=AXIS.offset(9,1,6);
    private static final List<BlockPos> DEVICES=List.of(BANK,REACTOR,RADIO,CONTROL,DISH,PRESS);
    private static final List<BlockPos> NETWORK=List.of(CONTROL,RADIO,DISH);
    private static final Map<String,Integer> INPUTS=Map.of("panel",4,"larguero",2,"sello",4);
    private static final List<Upgrade> UPGRADE_ROWS=List.of(Upgrade.SPEED,Upgrade.ENERGY,Upgrade.MUFFLING);
    private static final boolean CHECK_UPGRADES=Boolean.getBoolean("mekorbital.smoke")&&Boolean.getBoolean("mekorbital.demo")
        &&"1".equals(System.getenv("MEKORBITAL_UPGRADE_CHECK"));
    private enum Step {
        SETUP, OPEN, FORMER, HIGH, LOW, ACTIVE, EJECT_ON, EJECT_OFF, SIDETAB, BACKTAB, ENERGY, ENERGY_BACK, POPUP, PRESS_RETURN, SEARCH, TYPE, SELECT, LOAD, REVIEW, CANCELLED, COMMIT, START, BEGIN, PAUSE, PAUSED, RESUME, PRODUCT,
        STORAGE, COLLECT, RECEIVED, TYPE_SUPPORT, SOURCE, SUPPORT_CHOSEN, CHEST_ONLY, MACHINE_SOURCES, EMPTY_STORAGE, LEAVE, FRAME, FRAME_CHECK,
        LAYER_OPEN, LAYER_SELECT, LAYER_MARK, LAYER_DONE, FRAME_CLOSE,
        SIDES, GAS, ISOLATED, REOPEN, REOPENED, ESCAPE, FRAME_RETURN, REACT, CHEMISTRY, METHANE,
        UPGRADES, UPGRADE_CYCLE, UNLOAD, UPGRADE_DONE, REACTOR_RETURN,
        DESK, DESK_FREQUENCY, CONSULT, LINK, REMOTE, DESK_RETURN, DESK_LEAVE,
        CONTROL_PANEL, DIAL, APPLY, SYNCED, PREVIEW, MISSING,
        CONFIRM, OXYGEN, OXYGEN_RETURN, RADIO_TESTED, CLEANUP, FINISHED
    }
    private static Step step=Step.SETUP;
    private static int elapsed,pausedAt,stable;
    private static BlockPos focus;
    private static boolean hide;
    private static String error;
    private static CompletableFuture<Void> task;
    private static Snapshot backup;
    private record Device(CompoundTag tag,boolean dirty){}
    private record UpgradeBackup(Device reactor,ListTag inventory,int selected){}
    private static UpgradeBackup beforeUpgrades;
    private static int upgradeAction;
    private static String units;
    private record Snapshot(Map<BlockPos,Device> devices,ListTag inventory,int selected,Vec3 pos,float yaw,float pitch,
                            boolean flying,Vec3 velocity,String team,CompoundTag teamData,int next){}

    private static void require(boolean ok,String reason){
        if(!ok)throw new IllegalStateException(reason);
    }
    private static Machine device(MinecraftServer server,BlockPos pos){
        return (Machine)Objects.requireNonNull(server.overworld().getBlockEntity(pos),"Sin máquina en "+pos);
    }
    private static ServerPlayer player(MinecraftServer server,UUID id){
        return Objects.requireNonNull(server.getPlayerList().getPlayer(id),"Jugador desconectado");
    }
    private static void setup(MinecraftServer server,UUID id){
        var sp=player(server,id);
        var inv=sp.getInventory();
        var book=Book.get(server);
        var team=Worlds.team(sp);
        var machines=new LinkedHashMap<BlockPos,Device>();
        for(var pos:DEVICES){
            var m=device(server,pos);
            require(m.owner==null&&m.team.isEmpty()&&m.work==0&&m.countdown==0&&m.flight==0,"Demo no inicial en "+pos);
            machines.put(pos,new Device(m.saveWithoutMetadata().copy(),m.store.dirty));
        }
        // Usar la máquina de la demo sin arrancar lotes ni alterar sus insumos iniciales.
        var press=device(server,AXIS.offset(8,0,9));
        require(press.kind().equals("laminador")&&press.work==0,"Falta la conformadora de la demo");
        for(var job:Plans.jobs(press.kind())){
            var u=press.upgrades;
            require(u.ticks(job)==900&&u.ticks(job,0)==900&&u.cost(job)==job.cost()
                &&u.ticks(job,1)<900&&u.cost(job,1,1)<u.cost(job,1,0),"Tiempo o mejoras de conformadora · "+job.id());
        }
        System.out.println("ORBITAL SHOP FORMER · "+Plans.jobs(press.kind()).size()+" recipes, 900 ticks per batch, speed and energy");
        require(lunarPad(device(server,CONTROL),1)&&inv.countItem(Orbital.item("m01"))==0,
            "Se requiere la Starship de Demo.create para el primer vuelo lunar");
        for(int dx=-3;dx<=3;dx++)if(dx!=0)
            require(server.overworld().getBlockState(CONTROL.east(dx)).is(Orbital.block("hormigon")),
                "Falta hormigón junto al control · "+dx);
        for(int dx=-3;dx<=8;dx++)
            require(!server.overworld().getBlockState(RADIO.east(dx)).is(Orbital.block("bus_datos")),"Cable en la demo · "+dx);
        backup=new Snapshot(machines,inv.save(new ListTag()).copy(),inv.selected,sp.position(),sp.getYRot(),sp.getXRot(),
            sp.getAbilities().flying,sp.getDeltaMovement(),team,book.teams.contains(team)?book.teams.getCompound(team).copy():null,book.next);
        // Barra rápida y mochila, con una unidad de sobra en cada pila.
        int mainSlot=9;
        for(var e:INPUTS.entrySet()){
            int slot=e.getKey().equals("sello")?7:mainSlot++;
            require(inv.getItem(slot).isEmpty()&&inv.countItem(Orbital.item(e.getKey()))==0,"Material de prueba ya presente");
            inv.setItem(slot,new ItemStack(Orbital.item(e.getKey()),e.getValue()+1));
        }
        inv.setChanged();
        sp.inventoryMenu.broadcastChanges();
        press.store.inventory.setStackInSlot(1,new ItemStack(Orbital.item("infundida"),8));
        approach(sp,PRESS);
    }

    private static void approach(ServerPlayer sp,BlockPos target){
        sp.getAbilities().flying=true;
        sp.onUpdateAbilities();
        sp.setDeltaMovement(Vec3.ZERO);
        sp.teleportTo(sp.serverLevel(),target.getX()+.5,target.getY()+.01,target.getZ()+3.5,180,20);
    }
    private static void restore(MinecraftServer server,UUID id){
        var saved=backup;
        if(saved==null)return;
        var sp=player(server,id);
        if(sp.containerMenu!=sp.inventoryMenu)sp.closeContainer();
        for(var entry:saved.devices.entrySet()){
            var m=device(server,entry.getKey());
            m.load(entry.getValue().tag.copy());
            m.store.dirty=entry.getValue().dirty;
            m.sync();
        }
        var book=Book.get(server);
        if(saved.teamData!=null)book.teams.put(saved.team,saved.teamData.copy());
        else{
            book.teams.remove(saved.team);
            if(book.next==saved.next+1)book.next=saved.next;
        }
        book.setDirty();
        var inv=sp.getInventory();
        inv.load(saved.inventory.copy());
        inv.selected=saved.selected;
        inv.setChanged();
        sp.inventoryMenu.broadcastChanges();
        sp.getAbilities().flying=saved.flying;
        sp.onUpdateAbilities();
        sp.teleportTo(server.overworld(),saved.pos.x,saved.pos.y,saved.pos.z,saved.yaw,saved.pitch);
        sp.setDeltaMovement(saved.velocity);
        require(inv.save(new ListTag()).equals(saved.inventory),"Inventario sin restaurar");
        for(var entry:saved.devices.entrySet()){
            var m=device(server,entry.getKey());
            require(m.saveWithoutMetadata().equals(entry.getValue().tag),"Estado sin restaurar en "+m.getBlockPos());
        }
        require(book.next==saved.next&&Objects.equals(saved.teamData,book.teams.get(saved.team)),"Libro de equipo sin restaurar");
        System.out.println("ORBITAL SHOP RESTORED · "+DEVICES.size()+" machines, inventory, ownership, team and energy");
    }
    private static void checkBalance(Inventory inv,Machine bank,boolean loaded){
        require(bank.work==0&&bank.store.fe==Stores.ENERGY,"El aporte arrancó la receta o consumió energía");
        for(var entry:INPUTS.entrySet()){
            String key=entry.getKey();
            int moved=loaded?entry.getValue():0;
            require(bank.store.count(key)==moved,"Saldo del banco · "+key);
            require(inv.countItem(Orbital.item(key))==entry.getValue()+1-moved,"Saldo del inventario · "+key);
        }
        var seals=inv.getItem(7);
        require(seals.is(Orbital.item("sello"))&&seals.getCount()==(loaded?1:5),"Saldo de la barra rápida");
    }
    private static void prepareUpgrades(MinecraftServer server,UUID id){
        var sp=player(server,id);
        var inv=sp.getInventory();
        var reactor=device(server,REACTOR);
        require(CHECK_UPGRADES&&backup!=null&&sp.containerMenu instanceof Panel menu&&menu.machine==reactor
            &&reactor.work==0,"Las mejoras de prueba requieren el reactor inactivo en la demo automática");
        beforeUpgrades=new UpgradeBackup(new Device(reactor.saveWithoutMetadata().copy(),reactor.store.dirty),
            inv.save(new ListTag()).copy(),inv.selected);
        int slot=30;
        for(var type:UPGRADE_ROWS){
            var stack=UpgradeUtils.getStack(type);
            require(inv.getItem(slot).isEmpty()&&inv.countItem(stack.getItem())==0&&reactor.upgrades.count(type)==0,
                "Ya había una mejora o una ranura ocupada · "+type);
            inv.setItem(slot++,stack);
        }
        inv.setChanged();
        sp.containerMenu.broadcastChanges();
    }
    // Se instala una unidad por fila y se retiran en orden inverso, siempre por la interfaz.
    private static boolean upgradeBalance(Machine reactor,Inventory inv,int installed){
        for(int i=0;i<UPGRADE_ROWS.size();i++){
            var type=UPGRADE_ROWS.get(i);
            int level=i<installed?1:0;
            if(reactor.upgrades.count(type)!=level||inv.countItem(UpgradeUtils.getStack(type).getItem())!=1-level)
                return false;
        }
        return true;
    }
    private static void checkUpgradeStats(Machine reactor,int installed){
        var u=reactor.upgrades;
        var job=Plans.get("nucleo","metanacion");
        int speed=installed>=1?1:0,energy=installed>=2?1:0;
        int ticks=u.ticks(job),cost=u.cost(job);
        require(ticks==u.ticks(job,speed)&&cost==u.cost(job,speed,energy)&&u.capacity()==u.capacity(energy),
            "La vista previa no coincide con el reactor · "+installed);
        require(speed==1?ticks<job.ticks():ticks==job.ticks(),"Duración incorrecta · "+ticks);
        require(energy==1?u.capacity()>Stores.ENERGY&&cost<u.cost(job,1,0):u.capacity()==Stores.ENERGY,
            "Efecto energético incorrecto · "+cost+" FE/t");
        require(installed==3?u.volume(1)<1:u.volume(1)==1,"Volumen del silenciador incorrecto");
        require(reactor.work==0&&reactor.store.fe==Stores.ENERGY-80_000&&reactor.store.gas[3]==1000
            &&reactor.store.fluid[0]==500,"Cambió el lote al configurar mejoras");
        System.out.println("ORBITAL SHOP UPGRADES · "+installed+" installed, ticks="+ticks+", FE/t="+cost+
            ", capacity="+u.capacity()+", volume="+u.volume(1));
    }
    private static void restoreUpgrades(MinecraftServer server,UUID id){
        var sp=player(server,id);
        var inv=sp.getInventory();
        var reactor=device(server,REACTOR);
        var saved=Objects.requireNonNull(beforeUpgrades);
        require(upgradeBalance(reactor,inv,0),"El servidor no devolvió las tres mejoras");
        require(reactor.upgrades.component().getUpgradeOutputSlot().isEmpty(),"Quedó una mejora en la salida");
        inv.load(saved.inventory.copy());
        inv.selected=saved.selected;
        inv.setChanged();
        reactor.load(saved.reactor.tag.copy());
        reactor.store.dirty=saved.reactor.dirty;
        reactor.sync();
        sp.containerMenu.broadcastChanges();
        require(inv.save(new ListTag()).equals(saved.inventory)&&reactor.saveWithoutMetadata().equals(saved.reactor.tag),
            "No se restauró el inventario o el reactor tras las mejoras");
        beforeUpgrades=null;
    }
    private static String materialAction(PanelScreen p){
        for(var child:p.children())if(child instanceof MekanismButton b&&b.visible&&b.getRelativeX()==123&&b.getRelativeY()==198)
            return b.getMessage().getString();
        throw new IllegalStateException("Falta la acción de aporte");
    }
    private static void chestUntouched(MinecraftServer server,UUID id){
        var box=server.overworld().getBlockEntity(AXIS.offset(-4,0,10));
        var bank=device(server,BANK);
        var inv=player(server,id).getInventory();
        for(var e:Map.of("acero",32,"chapa",36).entrySet()){
            var item=Orbital.item(e.getKey());
            require(box instanceof Container chest&&chest.countItem(item)==e.getValue(),"Cambio en el cofre · "+e.getKey());
            require(inv.countItem(item)==0&&bank.store.count(e.getKey())==0,"Aporte sin piezas propias · "+e.getKey());
        }
    }
    private static boolean tuned(Minecraft mc,int value){
        return NETWORK.stream().allMatch(pos->mc.level.getBlockEntity(pos) instanceof Machine m
            &&m.state.getInt("frequency")==value);
    }
    private static void checkChannel(MinecraftServer server,UUID id,int value){
        String team=Worlds.team(player(server,id));
        for(var pos:NETWORK){
            var m=device(server,pos);
            require(m.state.getInt("frequency")==value&&team.equals(m.team),"Frecuencia o equipo incorrectos · "+m.kind());
        }
        for(var pos:List.of(BANK,REACTOR))
            require(device(server,pos).state.getInt("frequency")==0,"Se vinculó una máquina de fabricación");
        require(lunarPad(device(server,CONTROL),1),"Cambió el vuelo o la carga al ajustar frecuencia");
    }
    private static boolean lunarPad(Machine pad,int habitats){
        var s=pad.store;
        return pad.vehicle.equals("pesada")&&pad.countdown==0&&pad.flight==0&&s.count("m01")==habitats
            &&s.count("filtro")==1&&s.count("repetidor")==0&&s.fe==60_000&&s.gas[0]==6_000
            &&s.fluid[0]==4_000&&s.fluid[1]==96_000&&s.fluid[2]==96_000&&s.fluid[3]==0;
    }
    // Ejercicio separado de las vistas previas. Se arma y cancela en el mismo
    // tick del servidor, sin posibilidad de encendido aunque se pause el cliente.
    private static void checkTracking(MinecraftServer server,UUID id){
        var sp=player(server,id);
        var desk=device(server,RADIO);
        var dish=device(server,DISH);
        var pad=device(server,CONTROL);
        var net=Book.data(desk);
        int deskBefore=desk.store.fe,cost=Frequencies.TRACK_FE,local=cost/2;
        require(lunarPad(pad,1)&&deskBefore==Stores.ENERGY-40&&dish.store.fe==0
            &&net.getInt("repetidor")==0&&net.getInt("radioFE")==0,"Energía inicial de radio incorrecta");
        var cable=dish.getCapability(ForgeCapabilities.ENERGY,Direction.EAST).orElseThrow(IllegalStateException::new);
        require(cable.receiveEnergy(local,true)==local&&dish.store.fe==0&&cable.receiveEnergy(local,false)==local,
            "La conexión del pie no aceptó FE");
        Frequencies.tick(desk);
        require(!desk.live&&!dish.live&&dish.store.fe==local&&desk.store.fe==deskBefore,
            "Seguimiento o consumo sin misión");
        String issue=Launch.remote(pad,desk,sp,"luna");
        require(issue.isEmpty(),"No se pudo iniciar la prueba de seguimiento · "+issue);
        try{
            require(pad.countdown==600&&pad.flight==0&&!sp.isPassenger(),"Cuenta remota no iniciada");
            Frequencies.tick(desk);
            var view=desk.getUpdateTag().getCompound("state");
            require(desk.live&&dish.live&&view.getBoolean("dishActive")&&view.getInt("dishFE")==0,
                "La pantalla no recibió el seguimiento de la antena");
            require(dish.store.fe==0&&deskBefore-desk.store.fe==cost-local&&net.getInt("radioFE")==0,
                "La radio no combinó la toma local y el respaldo");
            Frequencies.tick(desk);
            require(deskBefore-desk.store.fe==cost-local,"Se pagó dos veces el mismo ciclo de radio");
        }finally{
            Worlds.action(pad,sp,"abortar");
        }
        Frequencies.tick(desk);
        require(lunarPad(pad,1)&&!pad.state.contains("remoteDesk")&&!net.contains("remoteFlights")
            &&!desk.live&&!dish.live&&deskBefore-desk.store.fe==cost-local&&!sp.isPassenger(),
            "La cancelación dejó actividad o alteró la carga");
        System.out.println("ORBITAL SHOP TRACKING PASSED · idle=0 FE, dish="+local+" FE, desk="+(cost-local)
            +" FE, canceled=0 FE, payload intact");
    }
    // Usar el traslado del propio menú. Llevar M-01 encima no debe habilitar el vuelo.
    private static void moveHabitat(MinecraftServer server,UUID id,boolean load){
        var sp=player(server,id);
        var pad=device(server,CONTROL);
        var menu=(Panel)sp.containerMenu;
        var item=Orbital.item("m01");
        require(menu.machine==pad&&lunarPad(pad,load?0:1),"Depósito lunar incorrecto antes del traslado");
        int slot=load?36:0,end=load?72:27;
        while(slot<end&&!menu.getSlot(slot).getItem().is(item))slot++;
        require(slot<end&&menu.quickMoveStack(sp,slot).is(item),"No se pudo trasladar M-01");
        require(lunarPad(pad,load?1:0)&&sp.getInventory().countItem(item)==(load?0:1),"Saldo incorrecto de M-01");
        pad.sync();
        menu.broadcastChanges();
    }
    private static void next(Step s){
        step=s;elapsed=stable=0;
    }
    private static void travel(Minecraft mc,MinecraftServer server,UUID id,BlockPos pos){
        mc.player.closeContainer();
        focus=pos;
        task=CompletableFuture.runAsync(()->approach(player(server,id),pos),server);
        next(Step.OPEN);
    }
    private static void click(PanelScreen p,int x,int y){
        click(p,x,y,0);
    }
    private static void click(PanelScreen p,int x,int y,int button){
        // El escritorio remoto solo admite Volver. El controlador nunca recibe clics de lanzamiento.
        require(!p.remote||x==278&&y==13&&button==0,"Solo se admite volver de la vista remota");
        require(!p.m.kind().equals("controlador")||y<180||p.tuning&&x==82&&y==197,
            "Intento de lanzamiento en prueba de vista previa");
        int px=p.getGuiLeft()+x,py=p.getGuiTop()+y;
        p.mouseClicked(px,py,button);
        p.mouseReleased(px,py,button);
    }
    private static Direction rear(Machine reactor){
        return reactor.getBlockState().getValue(Orient.FACE).getOpposite();
    }
    private static void checkGasPort(MinecraftServer server,boolean connected){
        var core=device(server,REACTOR);
        Direction back=rear(core);
        var port=device(server,REACTOR.relative(back,2));
        require(port.kind().equals("puerto_gas")&&port.connected()==core,"Puerto trasero del reactor mal enlazado");
        require(port.getCapability(Capabilities.GAS_HANDLER,back).isPresent()==connected,
            "La toma de gas trasera no siguió la pestaña de caras");
        for(Direction face:Direction.values()){
            int expected=face==back&&!connected?0:SideConfig.BOTH;
            require(SideConfig.mode(core,SideConfig.GAS,face)==expected
                &&SideConfig.mode(core,SideConfig.ITEM,face)==SideConfig.BOTH
                &&SideConfig.mode(core,SideConfig.FLUID,face)==SideConfig.OUT
                &&SideConfig.mode(core,SideConfig.ENERGY,face)==SideConfig.IN,"Cambio lateral inesperado · "+face);
        }
        require(core.work==0&&core.store.gas[1]==32_000&&core.store.gas[2]==16_000,
            "La configuración de caras alteró el reactor");
    }
    private static void selectMission(PanelScreen p,String id){
        int index=p.rows().indexOf(id);
        int row=index-p.scroll;
        require(p.tab==1&&!p.tuning&&index>=0&&row>=0&&row<5,"Misión ausente o fuera de vista · "+id);
        click(p,64,71+21*row);
        require(p.index==index&&p.rows().get(p.index).equals(id),"No se seleccionó la misión · "+id);
    }
    private static void use(Minecraft mc){
        if(mc.screen!=null||mc.gameMode==null||mc.player.position().distanceToSqr(Vec3.atCenterOf(focus))>20)return;
        var hit=new BlockHitResult(Vec3.atCenterOf(focus).add(0,0,.5),Direction.SOUTH,focus,false);
        var result=mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit);
        require(result.consumesAction(),"No se pudo abrir "+focus+" · "+result);
        next(focus.equals(PRESS)?Step.FORMER:focus.equals(BANK)?Step.SEARCH:focus.equals(REACTOR)?Step.FRAME:
            focus.equals(RADIO)?Step.DESK:Step.CONTROL_PANEL);
    }
    private static boolean steady(boolean condition){
        if(!condition){stable=0;return false;}
        return ++stable>=7;
    }
    private static void cleanup(Minecraft mc,MinecraftServer server,UUID id){
        if(mc.screen instanceof PanelScreen)mc.player.closeContainer();
        task=CompletableFuture.runAsync(()->restore(server,id),server);
        next(Step.CLEANUP);
    }

    static boolean tick(Minecraft mc,MinecraftServer server,UUID id){
        if(step==Step.FINISHED)return true;
        try{
            if(task!=null){
                if(!task.isDone())return false;
                var done=task;task=null;done.join();
            }
            if(step==Step.RADIO_TESTED){cleanup(mc,server,id);return false;}
            if(step==Step.CLEANUP){
                mc.options.hideGui=hide;
                if(error==null)System.out.println("ORBITAL SHOP CHECK PASSED");
                backup=null;next(Step.FINISHED);return true;
            }
            if(step==Step.SETUP){
                hide=mc.options.hideGui;mc.options.hideGui=false;
                focus=PRESS;
                task=CompletableFuture.runAsync(()->setup(server,id),server);
                next(Step.OPEN);return false;
            }
            if(++elapsed>500)throw new IllegalStateException("Tiempo agotado · "+(mc.screen instanceof PanelScreen p?
                p.m.kind()+" · "+p.m.status+" · "+p.m.progress+"/"+p.m.work+
                (p.m.kind().equals("controlador")?" · "+p.getMenu().checked+" · "+p.getMenu().preflight+
                    " · M-01 "+p.m.store.count("m01")+" · filtro "+p.m.store.count("filtro"):""):"sin panel"));
            if(elapsed<9)return false;
            if(step==Step.OPEN){use(mc);return false;}
            if(!(mc.screen instanceof PanelScreen p)||!p.m.getBlockPos().equals(focus))return false;
            var m=p.m;
            var s=m.store;
            switch(step){
                case FORMER->{
                    if(!steady(m.work==900&&m.live&&m.progress>10))break;
                    require(p.getWidth()==176&&p.getMenu().slots.stream().limit(73).filter(slot->slot.isActive()).count()==40,"Slots de conformadora");
                    ClientSmoke.shot(mc,"19-conformadora");
                    click(p,189,150);next(Step.HIGH);
                }
                case HIGH->{
                    if(!steady(s.redstone==1&&!m.live))break;
                    pausedAt=m.progress;
                    click(p,189,150);next(Step.LOW);
                }
                case LOW->{
                    if(!steady(s.redstone==2&&m.live&&m.progress>pausedAt))break;
                    click(p,189,150);next(Step.ACTIVE);
                }
                case ACTIVE->{
                    if(!steady(s.redstone==0&&m.live))break;
                    click(p,-13,18);next(Step.EJECT_ON);
                }
                case EJECT_ON->{
                    if(!steady(p.sides.open))break;
                    click(p,p.sides.x()+143,p.sides.y()+13);next(Step.EJECT_OFF);
                }
                case EJECT_OFF->{
                    if(!steady(s.eject))break;
                    click(p,p.sides.x()+143,p.sides.y()+13);next(Step.SIDETAB);
                }
                case SIDETAB->{
                    if(!steady(!s.eject))break;
                    require(p.sides.open&&p.getMenu().process,"No abrió las caras de la conformadora");
                    p.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE,0,0);next(Step.BACKTAB);
                }
                case BACKTAB->{
                    require(p.getWidth()==176&&p.getMenu().process,"No volvió al proceso");
                    System.out.println("ORBITAL FORMER · automatic, 2 inputs + 1 output, battery, redstone x3, sides");
                    units=PanelScreen.energy(40);
                    click(p,-13,150);next(Step.ENERGY);
                }
                case ENERGY->{
                    require(!units.equals(PanelScreen.energy(40)),"No cambió la unidad");
                    System.out.println("ORBITAL UNIT "+units+" -> "+PanelScreen.energy(40));
                    click(p,-13,150,1);next(Step.ENERGY_BACK);
                }
                case ENERGY_BACK->{
                    require(units.equals(PanelScreen.energy(40)),"No restauró la unidad");
                    click(p,188,18);next(Step.POPUP);
                }
                case POPUP->{
                    require(p.upgrades.open&&p.getWidth()==176&&p.getWindows().size()==1,"Ventana de mejoras");
                    ClientSmoke.shot(mc,"72-conformadora-mejoras");
                    click(p,p.upgrades.x()+8,p.upgrades.y()+8);
                    next(Step.PRESS_RETURN);
                }
                case PRESS_RETURN->{
                    require(!p.upgrades.open&&p.getMenu().process,"Cerrar ventana");
                    travel(mc,server,id,BANK);
                }
                case SEARCH->{
                    if(!steady(p.search!=null&&p.getWidth()==194&&mc.player.getInventory().countItem(Orbital.item("panel"))==5))break;
                    click(p,55,24);next(Step.TYPE);
                }
                case TYPE->{
                    ClientSmoke.shot(mc,"73-planos");
                    click(p,45,23);
                    for(char ch:"mamparo".toCharArray())p.charTyped(ch,0);
                    require("mamparo".equals(p.search.getText())&&p.rows().equals(List.of("mamparo")),"El filtro no seleccionó mamparo");
                    next(Step.SELECT);
                }
                case SELECT->{
                    click(p,15,60);
                    require(p.rows().get(p.index).equals("mamparo"),"Receta incorrecta");
                    next(Step.LOAD);
                }
                case LOAD->{
                    ClientSmoke.shot(mc,"20-banco");
                    click(p,23,108);
                    next(Step.REVIEW);
                }
                case REVIEW->{
                    require(p.materials!=null,"Aportar no abrió la vista previa");
                    checkBalance(mc.player.getInventory(),m,false);
                    require(materialAction(p).equals("Confirmar · 10 unidades"),"Total incorrecto en la vista previa");
                    ClientSmoke.shot(mc,"44-inventario");
                    click(p,65,207);
                    next(Step.CANCELLED);
                }
                case CANCELLED->{
                    require(p.materials==null&&p.rows().get(p.index).equals("mamparo"),"Volver perdió la selección");
                    checkBalance(mc.player.getInventory(),m,false);
                    task=CompletableFuture.runAsync(()->checkBalance(player(server,id).getInventory(),device(server,BANK),false),server);
                    click(p,23,108);
                    next(Step.COMMIT);
                }
                case COMMIT->{
                    require(p.materials!=null,"No volvió a abrir la vista previa");
                    checkBalance(mc.player.getInventory(),m,false);
                    System.out.println("ORBITAL SHOP MATERIAL PREVIEW · cancel preserved inventory, hotbar and bank");
                    click(p,226,207);
                    next(Step.START);
                }
                case START->{
                    if(!steady(INPUTS.entrySet().stream().allMatch(e->s.count(e.getKey())==e.getValue())))break;
                    require(p.materials==null,"Confirmar no volvió a la receta");
                    checkBalance(mc.player.getInventory(),m,true);
                    task=CompletableFuture.runAsync(()->checkBalance(player(server,id).getInventory(),device(server,BANK),true),server);
                    ClientSmoke.shot(mc,"21-banco-cargado");
                    System.out.println("ORBITAL SHOP BANK LOAD · 4 panel + 2 larguero + 4 sello, excess preserved");
                    next(Step.BEGIN);
                }
                case BEGIN->{
                    click(p,82,108);
                    next(Step.PAUSE);
                }
                case PAUSE->{
                    if(!m.live||m.progress<60)break;
                    require(m.work==300&&m.recipe.equals("mamparo"),"Proceso de mamparo incorrecto");
                    ClientSmoke.shot(mc,"22-mamparo-en-curso");
                    click(p,23,108);
                    next(Step.PAUSED);
                }
                case PAUSED->{
                    if(!m.paused||m.live)break;
                    pausedAt=m.progress;
                    next(Step.RESUME);
                }
                case RESUME->{
                    if(elapsed<20)break;
                    require(m.paused&&m.progress==pausedAt&&s.fe==Stores.ENERGY-200*pausedAt,"La pausa no conservó el ciclo");
                    click(p,23,108);
                    next(Step.PRODUCT);
                }
                case PRODUCT->{
                    var product=s.inventory.getStackInSlot(27);
                    if(!steady(m.work==0&&product.is(Orbital.item("mamparo"))))break;
                    require(product.getCount()==1&&s.fe==Stores.ENERGY-60_000&&INPUTS.keySet().stream().allMatch(k->s.count(k)==0),
                        "Saldo incorrecto al integrar el mamparo");
                    require(p.getMenu().full,"Salidas ocultas");
                    next(Step.STORAGE);
                }
                case STORAGE->{
                    require(p.getWidth()==194,"No volvió al banco");
                    ClientSmoke.shot(mc,"23-mamparo-salida");

                    next(Step.COLLECT);
                }
                case COLLECT->{
                    require(!p.storage,"No volvió al banco");
                    mc.gameMode.handleInventoryMouseClick(p.getMenu().containerId,27,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,mc.player);
                    next(Step.RECEIVED);
                }
                case RECEIVED->{
                    if(!steady(s.inventory.getStackInSlot(27).isEmpty()&&mc.player.getInventory().countItem(Orbital.item("mamparo"))==1))break;
                    System.out.println("ORBITAL SHOP MAMPARO · pause at "+pausedAt+", resume, 60000 FE, one collected");
                    task=CompletableFuture.runAsync(()->chestUntouched(server,id),server);
                    click(p,55,24);next(Step.TYPE_SUPPORT);
                }
                case TYPE_SUPPORT->{
                    click(p,45,23);
                    for(char ch:"parabola".toCharArray())p.charTyped(ch,0);
                    next(Step.SOURCE);
                }
                case SOURCE->{
                    require(p.rows().get(p.index).equals("parabola"),"No seleccionó la antena");
                    click(p,15,60);next(Step.SUPPORT_CHOSEN);
                }
                case SUPPORT_CHOSEN->{
                    click(p,23,108);
                    next(Step.CHEST_ONLY);
                }
                case CHEST_ONLY->{
                    require(p.materials!=null&&materialAction(p).equals("Ver entradas"),"Se ofrecieron insumos del cofre");
                    click(p,153,170);
                    next(Step.MACHINE_SOURCES);
                }
                case MACHINE_SOURCES->{
                    require(p.materials!=null&&p.children().stream().anyMatch(e->e instanceof MekanismButton b&&
                        b.visible&&b.getRelativeX()==111&&b.getRelativeY()==163&&
                        b.getMessage().getString().equals(MaterialView.tr("counts"))),"No agrupó los faltantes por máquina");
                    ClientSmoke.shot(mc,"70-por-maquina");
                    click(p,226,207);
                    next(Step.EMPTY_STORAGE);
                }
                case EMPTY_STORAGE->{
                    require(p.getMenu().full&&p.materials==null&&s.count("acero")==0&&s.count("chapa")==0,
                        "Sin materiales propios debe abrirse el depósito vacío");
                    task=CompletableFuture.runAsync(()->{
                        chestUntouched(server,id);
                        System.out.println("ORBITAL SHOP MATERIALS · chest untouched, no steel or sheet in inventory or bank");
                    },server);
                    next(Step.LEAVE);
                }
                case LEAVE->{
                    travel(mc,server,id,REACTOR);
                }
                case FRAME->{
                    if(!steady(s.gas[1]==32000&&s.gas[2]==16000))break;
                    click(p,-13,47);
                    next(Step.FRAME_CHECK);
                }
                case FRAME_CHECK->{
                    require(p.tab==2&&Frames.check(m,"nucleo",null).isEmpty(),"Estructura del reactor incompleta");
                    ClientSmoke.shot(mc,"24-reactor-obra");
                    click(p,64,53);
                    next(Step.LAYER_OPEN);
                }
                case LAYER_OPEN->{
                    require(p.materials!=null&&p.materials.guide instanceof LayerPlan,"No abrió el plano");
                    click(p,298,34); // De la base a la segunda capa del reactor.
                    next(Step.LAYER_SELECT);
                }
                case LAYER_SELECT->{
                    var back=rear(m);
                    var plan=(LayerPlan)p.materials.guide;
                    require(plan.click(83+back.getStepX()*24,113+back.getStepZ()*24),"Puerto ausente en el plano");
                    next(Step.LAYER_MARK);
                }
                case LAYER_MARK->{
                    ClientSmoke.shot(mc,"71-plano-reactor");
                    click(p,244,206);
                    next(Step.LAYER_DONE);
                }
                case LAYER_DONE->{
                    require(WorkshopPin.matches(m,REACTOR.relative(rear(m),2)),"Marca en una cara incorrecta");
                    WorkshopPin.clear();
                    click(p,42,206);
                    next(Step.FRAME_CLOSE);
                }
                case FRAME_CLOSE->{
                    require(p.materials==null&&p.tab==2,"No volvió a Obra");
                    boolean inside=p.sides.inside();
                    click(p,inside?117:-13,inside?13:18);
                    next(Step.SIDES);
                }
                case SIDES->{
                    require(p.sides.open&&!p.storage&&!p.getMenu().process,"No abrió la configuración lateral");
                    task=CompletableFuture.runAsync(()->checkGasPort(server,true),server);
                    click(p,p.sides.x()-13,p.sides.y()+71); // Gases
                    next(Step.GAS);
                }
                case GAS->{
                    require(p.sides.open&&SideConfig.mode(m,SideConfig.GAS,rear(m))==SideConfig.BOTH,
                        "Modo inicial de la cara trasera incorrecto");
                    click(p,p.sides.x()+56,p.sides.y()+103); // Atrás en la cruz
                    next(Step.ISOLATED);
                }
                case ISOLATED->{
                    require(p.sides.open,"Se cerró la pestaña al cambiar de modo");
                    if(!steady(SideConfig.mode(m,SideConfig.GAS,rear(m))==0))break;
                    task=CompletableFuture.runAsync(()->checkGasPort(server,false),server);
                    next(Step.REOPEN);
                }
                case REOPEN->{
                    ClientSmoke.shot(mc,"46-caras");
                    click(p,p.sides.x()+56,p.sides.y()+103,1); // Clic derecho en la fila Atrás
                    next(Step.REOPENED);
                }
                case REOPENED->{
                    require(p.sides.open,"Se cerró la pestaña al reabrir la cara");
                    if(!steady(SideConfig.mode(m,SideConfig.GAS,rear(m))==SideConfig.BOTH))break;
                    task=CompletableFuture.runAsync(()->checkGasPort(server,true),server);
                    next(Step.ESCAPE);
                }
                case ESCAPE->{
                    require(p.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE,0,0)&&mc.screen==p&&!p.sides.open,
                        "Esc no devolvió el control al panel del reactor");
                    next(Step.FRAME_RETURN);
                }
                case FRAME_RETURN->{
                    require(p.tab==2&&!p.sides.open&&Frames.check(m,"nucleo",null).isEmpty(),
                        "Se perdió la vista de obra al cerrar Caras");
                    System.out.println("ORBITAL SHOP SIDES · gas port both -> isolated -> both, other faces and channels unchanged, Esc restored structure");
                    click(p,36,33);
                    next(Step.REACT);
                }
                case REACT->{
                    require(p.tab==0,"No volvió al reactor");
                    click(p,44,59);
                    next(Step.CHEMISTRY);
                }
                case CHEMISTRY->{
                    if(!m.live||m.progress<65)break;
                    require(m.work==200&&s.gas[1]==30000&&s.gas[2]==15000,"Reserva de gases incorrecta");
                    ClientSmoke.shot(mc,"25-reactor");
                    next(Step.METHANE);
                }
                case METHANE->{
                    if(!steady(m.work==0&&s.gas[3]>0))break;
                    require(s.gas[3]==1000&&s.fluid[0]==500&&s.fe==Stores.ENERGY-80_000,"Salidas de metanación incorrectas");
                    ClientSmoke.shot(mc,"26-metano");
                    System.out.println("ORBITAL SHOP REACTOR · 2000 H2 + 1000 CO2, 1000 CH4 + 500 water, 80000 FE");
                    boolean inside=p.upgrades.inside();
                    click(p,inside?98:188,inside?13:16);
                    next(Step.UPGRADES);
                }
                case UPGRADES->{
                    require(p.upgrades.open&&!p.sides.open&&!p.storage&&m.upgrades.enabled(),"No abrió Mejoras del reactor");
                    if(!steady(p.getMenu().process&&!p.getMenu().full))break;
                    for(var type:UPGRADE_ROWS)
                        require(m.upgrades.component().getSupportedTypes().contains(type)&&m.upgrades.count(type)==0,
                            "Mejora ausente o instalada sin autorización · "+type);
                    ClientSmoke.shot(mc,"54-mejoras");
                    if(CHECK_UPGRADES){
                        upgradeAction=0;
                        task=CompletableFuture.runAsync(()->prepareUpgrades(server,id),server);
                        next(Step.UPGRADE_CYCLE);
                        break;
                    }
                    p.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE,0,0);
                    next(Step.REACTOR_RETURN);
                }
                case UPGRADE_CYCLE->{
                    require(p.upgrades.open&&!p.storage&&!p.sides.open,"Se cerró el panel durante el ensayo de mejoras");
                    int size=UPGRADE_ROWS.size(),installed=Math.min(upgradeAction,2*size-upgradeAction);
                    if(!steady(upgradeBalance(m,mc.player.getInventory(),installed)))break;
                    checkUpgradeStats(m,installed);
                    if(upgradeAction==size)ClientSmoke.shot(mc,"56-mejoras-activas");
                    if(upgradeAction==2*size){
                        task=CompletableFuture.runAsync(()->restoreUpgrades(server,id),server);
                        next(Step.UPGRADE_DONE);
                        break;
                    }
                    boolean add=upgradeAction<size;
                    int row=add?installed:installed-1;
                    int x=p.upgrades.x(),y=p.upgrades.y();
                    if(add){
                        click(p,8+(3+row)*18+6,126);
                        require(!p.getMenu().getCarried().isEmpty(),"No levantó mejora "+row);
                        click(p,x+141,y+26);
                        require(p.getMenu().getCarried().isEmpty(),"Entrada bloqueada "+row);
                        upgradeAction++;
                        next(Step.UPGRADE_CYCLE);
                    }else{
                        int target=new java.util.ArrayList<>(m.upgrades.component().getInstalledTypes()).indexOf(UPGRADE_ROWS.get(row));
                        click(p,x+18,y+24+target*12);
                        click(p,x+97,y+59);
                        next(Step.UNLOAD);
                    }
                }
                case UNLOAD->{
                    if(!steady(p.getMenu().upgradeOutput.hasItem()))break;
                    int row=2*UPGRADE_ROWS.size()-upgradeAction-1;
                    click(p,p.upgrades.x()+141,p.upgrades.y()+81);
                    click(p,8+(3+row)*18+6,126);
                    upgradeAction++;
                    next(Step.UPGRADE_CYCLE);
                }
                case UPGRADE_DONE->{
                    if(!steady(UPGRADE_ROWS.stream().allMatch(type->m.upgrades.count(type)==0
                        &&mc.player.getInventory().countItem(UpgradeUtils.getStack(type).getItem())==0)))break;
                    System.out.println("ORBITAL SHOP UPGRADE BUTTONS PASSED · virtual slots, inventory and reactor restored");
                    p.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE,0,0);
                    next(Step.REACTOR_RETURN);
                }
                case REACTOR_RETURN->{
                    require(!p.upgrades.open&&p.getMenu().process&&p.tab==0,"No volvió al proceso de metanación");
                    require(m.work==0&&s.gas[3]==1000&&s.fluid[0]==500&&s.fe==Stores.ENERGY-80_000,
                        "Abrir Mejoras modificó el resultado de metanación");
                    System.out.println("ORBITAL SHOP UPGRADES · speed, energy and muffling visible, reactor unchanged");
                    travel(mc,server,id,RADIO);
                }
                case DESK->{
                    if(!steady(tuned(mc,1)&&p.rows().get(p.index).equals("enlace")))break;
                    click(p,85,13);
                    next(Step.DESK_FREQUENCY);
                }
                case DESK_FREQUENCY->{
                    require(p.tuning&&p.dial==1,"Frecuencia inicial del escritorio");
                    task=CompletableFuture.runAsync(()->checkChannel(server,id,1),server);
                    click(p,85,13);
                    next(Step.CONSULT);
                }
                case CONSULT->{
                    require(!p.tuning,"No volvió a la consola de radio");
                    if(!steady(m.state.getBoolean("linked")&&m.state.getBoolean("dishPowered")
                        &&p.rows().get(p.index).equals("enlace")))break;
                    require(!m.live&&!m.state.getBoolean("dishActive")&&s.fe==Stores.ENERGY,
                        "La antena consume sin misión ni repetidores");
                    click(p,226,185);
                    next(Step.LINK);
                }
                case LINK->{
                    if(!steady(m.status.startsWith("Sin enlace")))break;
                    require(!m.live&&!m.state.getBoolean("dishActive")&&s.fe==Stores.ENERGY-40,
                        "La consulta debe gastar solo 40 FE y dejar la antena en reposo");
                    ClientSmoke.shot(mc,"27-radio");
                    System.out.println("ORBITAL SHOP RADIO · "+m.status);
                    click(p,130,35);
                    next(Step.REMOTE);
                }
                case REMOTE->{
                    require(p.remote&&!p.tuning&&!p.storage,"El escritorio no abrió Misión remota");
                    if(!steady(p.link.ready("luna"))){
                        if(elapsed==240)ClientSmoke.shot(mc,"55-remoto-pendiente");
                        break;
                    }
                    require(p.rows().equals(List.of("luna"))&&p.index==0&&tuned(mc,1),"Ruta o canal de la misión remota incorrectos");
                    ClientSmoke.shot(mc,"55-remoto");
                    click(p,278,13);
                    next(Step.DESK_RETURN);
                }
                case DESK_RETURN->{
                    require(!p.remote&&p.rows().get(p.index).equals("enlace"),"El escritorio perdió la selección de radio");
                    task=CompletableFuture.runAsync(()->{
                        checkChannel(server,id,1);
                        var pad=device(server,CONTROL);
                        require(!pad.state.contains("remoteDesk")&&pad.mission.isEmpty(),"El prevuelo remoto inició una misión");
                        System.out.println("ORBITAL SHOP REMOTE · lunar preflight ready, payload intact, countdown=0");
                    },server);
                    next(Step.DESK_LEAVE);
                }
                case DESK_LEAVE->{
                    travel(mc,server,id,CONTROL);
                }
                case CONTROL_PANEL->{
                    if(!steady(p.tab==1&&lunarPad(m,1)))break;
                    click(p,85,13);
                    next(Step.DIAL);
                }
                case DIAL->{
                    require(p.tuning&&tuned(mc,1),"Cambió el canal antes de confirmar");
                    if(elapsed%5!=0)break;
                    int n=elapsed/5-2;
                    require(p.dial==1+10*n,"Dial de frecuencia · "+p.dial);
                    if(n<4)click(p,94,62);
                    else{
                        click(p,130,62);
                        next(Step.APPLY);
                    }
                }
                case APPLY->{
                    require(p.tuning&&p.dial==42&&tuned(mc,1),"El dial no permite previsualizar el canal 42");
                    click(p,82,197);
                    next(Step.SYNCED);
                }
                case SYNCED->{
                    require(p.tuning,"Se cerró Frecuencia al sincronizar");
                    if(!steady(tuned(mc,42)))break;
                    task=CompletableFuture.runAsync(()->checkChannel(server,id,42),server);
                    ClientSmoke.shot(mc,"43-frecuencia");
                    click(p,85,13);
                    next(Step.PREVIEW);
                }
                case PREVIEW->{
                    require(!p.tuning&&tuned(mc,42),"Canal perdido al volver al control");
                    if(!steady(p.tab==1&&lunarPad(m,1)))break;
                    System.out.println("ORBITAL SHOP FREQUENCY · desk, control and dish 1 -> 42, workshop unchanged");
                    require(p.rows().equals(List.of("luna")),"Rutas de Starship sin campamento · "+p.rows());
                    selectMission(p,"luna");
                    task=CompletableFuture.runAsync(()->moveHabitat(server,id,false),server);
                    next(Step.MISSING);
                }
                case MISSING->{
                    require(p.rows().get(p.index).equals("luna"),"Se perdió la misión lunar al retirar M-01");
                    if(!steady(lunarPad(m,0)&&mc.player.getInventory().countItem(Orbital.item("m01"))==1
                        &&p.getMenu().checked.equals("luna")&&!p.getMenu().preflight.isEmpty()))break;
                    require(p.getMenu().preflight.equals(s.missing(Map.of("m01",1))),
                        "Se esperaba el rechazo por M-01 ausente · "+p.getMenu().preflight);
                    ClientSmoke.shot(mc,"28-mision-faltante");
                    task=CompletableFuture.runAsync(()->moveHabitat(server,id,true),server);
                    next(Step.CONFIRM);
                }
                case CONFIRM->{
                    require(p.rows().get(p.index).equals("luna"),"Se perdió la misión al reponer M-01");
                    if(!steady(lunarPad(m,1)&&mc.player.getInventory().countItem(Orbital.item("m01"))==0
                        &&p.getMenu().checked.equals("luna")&&p.getMenu().preflight.isEmpty()))break;
                    ClientSmoke.shot(mc,"28-mision");
                    click(p,274,93);
                    next(Step.OXYGEN);
                }
                case OXYGEN->{
                    require(p.materials!=null&&p.materials.guide instanceof OxygenFlow,"No abrió el circuito de oxígeno");
                    ClientSmoke.shot(mc,"72-oxigeno");
                    require(p.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE,0,0),"No cerró la ayuda de oxígeno");
                    next(Step.OXYGEN_RETURN);
                }
                case OXYGEN_RETURN->{
                    require(p.materials==null&&p.tab==1&&p.rows().get(p.index).equals("luna")&&lunarPad(m,1),
                        "La vista de oxígeno alteró el prevuelo");
                    System.out.println("ORBITAL SHOP GUIDES · sources, layer selection, gas port and oxygen routes PASSED");
                    System.out.println("ORBITAL SHOP MISSION · Luna only, M-01 in backpack rejected, loaded with filter approved, countdown=0");
                    task=CompletableFuture.runAsync(()->checkTracking(server,id),server);
                    next(Step.RADIO_TESTED);
                }
                default->throw new IllegalStateException("Paso inesperado");
            }
        }catch(RuntimeException failure){
            error=step+" · "+failure;
            System.err.println("ORBITAL SHOP CHECK FAILED · "+error);
            failure.printStackTrace();
            if(step==Step.CLEANUP)throw failure;
            cleanup(mc,server,id);
        }
        return false;
    }
}
