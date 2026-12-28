package ar.orbital;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.network.chat.Component;

final class Demo {
    static void sign(ServerLevel l,BlockPos pos,String... lines){
        l.setBlockAndUpdate(pos,Blocks.BIRCH_SIGN.defaultBlockState());
        if(l.getBlockEntity(pos) instanceof SignBlockEntity sign){
            var text=sign.getFrontText();
            for(int i=0;i<lines.length;i++)text=text.setMessage(i,Component.literal(lines[i]));
            sign.setText(text,true);sign.setWaxed(true);
        }
    }
    static void installCNC(ServerLevel l,BlockPos q,String type){
        var id=new net.minecraft.resources.ResourceLocation("mekmm","cnc_"+type);
        var machine=net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(id);
        var state=Objects.requireNonNull(machine).defaultBlockState();
        if(state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING))
            state=state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,net.minecraft.core.Direction.SOUTH);
        l.setBlockAndUpdate(q,state);
        var tile=l.getBlockEntity(q);
        tile.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY,net.minecraft.core.Direction.DOWN)
            .ifPresent(power->power.receiveEnergy(900000,false));
    }
    static void station(MinecraftServer server,ServerPlayer p,BlockPos pos){
        create(server,p,pos);
        var l=server.overworld();
        var m=(Machine)l.getBlockEntity(pos);m.claim(p);
        String team=Worlds.team(p);m.team=team;
        var t=Book.get(server).read(team);
        var orbit=server.getLevel(Orbital.ORBIT);
        var cargo=new ArrayList<>(Book.station);
        cargo.addAll(List.of("iss_radio","iss_lab","iss_cupula","muelle","tanque_aux","robot","repetidor","capsula","expedicion"));
        for(String k:cargo){
            m.mission=k;m.state.putUUID("launch",UUID.randomUUID());m.state.putUUID("vehicle",UUID.randomUUID());
            if(!Worlds.deliver(m))System.out.println("ISS DEMO skipped "+k+" "+t.getString("obstruction"));
        }
        m.mission="";m.sync();
        t.putLong("home",pos.asLong());t.putBoolean("dragon",true);t.putBoolean("informe",true);
        t.putInt("ch4",96000);t.putInt("lox",96000);t.putInt("repetidor",3);
        t.putInt("radioFE",2880000);t.putLong("radioPos",pos.north().above().asLong());
        t.putLong("radioTick",l.getGameTime());t.putBoolean("signal",true);
        var desk=(Machine)l.getBlockEntity(pos.north().above());desk.claim(p);desk.sync();
        Frequencies.sync(m,p,1);
        for(String key:Plans.suits){
            var piece=(Gear)Orbital.item(key);var stack=new ItemStack(piece);
            if(piece.getEquipmentSlot()==net.minecraft.world.entity.EquipmentSlot.CHEST){
                var tag=stack.getOrCreateTag();tag.putInt("o2",1200);tag.putInt("fe",30000);
                tag.putInt("filter",1800);tag.putBoolean("used",true);
            }
            p.setItemSlot(piece.getEquipmentSlot(),stack);
        }
        p.getInventory().setItem(5,new ItemStack(Orbital.item("ancla_eva")));
        var o=Book.iss(t);p.teleportTo(orbit,o.getX()+.5,o.getY()+.01,o.getZ()+.5,0,6);
        p.setRespawnPosition(Orbital.ORBIT,o,0,true,false);
        p.sendSystemMessage(Component.literal("§aISS · Nodo y cúpula al sur. Reciclaje y laboratorio al oeste. Esclusa al este. Terminal de vuelo en la pared norte del núcleo."));
        System.out.println("ORBITAL ISS PLAYER READY "+o+" sections="+t.getInt("iss")+" dome="+t.getBoolean("iss_cupula"));
    }
    static void create(MinecraftServer server,ServerPlayer p,BlockPos pos){
        var l=server.overworld();
        l.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(0,server);
        l.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false,server);
        l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);
        l.setDayTime(1800);
        var o=pos.north(7);
        for(int z=-13;z<=47;z++)for(int x=-17;x<=27;x++){
            if(z>14&&Math.abs(x)>6)continue;
            int radius=Math.max(Math.abs(x),Math.abs(z));
            if(radius<=7)continue;
            for(int y=-3;y<0;y++){
                var b=y<-1?Blocks.GRAY_CONCRETE:Math.abs(x)==5&&z>=10||radius==8?Blocks.YELLOW_CONCRETE:
                        z%6==0||x%6==0?Blocks.GRAY_CONCRETE:Blocks.LIGHT_GRAY_CONCRETE;
                l.setBlock(o.offset(x,y,z),b.defaultBlockState(),2);
            }
        }
        for(String group:List.of("base","radio","portico","torre","linea"))
            Frames.shapes.get(group).forEach((q,k)->Frames.place(l,o.offset(q),group,q,k,""));
        for(var q:List.of(o.offset(9,1,6),o.offset(0,1,6))){
            Machine tile=(Machine)l.getBlockEntity(q);Volumes.install(tile.kind(),l,q,tile.getBlockState());
        }
        Machine control=(Machine)l.getBlockEntity(pos),desk=(Machine)l.getBlockEntity(o.offset(0,1,6));
        desk.store.fe=30000000;desk.sync();
        control.recipe="pesada";control.vehicle="pesada";control.status="Starship · lista para la Luna";
        for(String k:List.of("vehicle","aID","bID"))control.state.putUUID(k,UUID.randomUUID());
        control.store.fe=60_000;control.store.gas[0]=6_000;
        control.store.fluid[0]=4_000;
        control.store.fluid[1]=control.store.fluid[2]=96_000;
        if(!Book.data(control).getBoolean("camp"))
            control.store.inventory.setStackInSlot(0,new ItemStack(Orbital.item("m01")));
        control.store.inventory.setStackInSlot(1,new ItemStack(Orbital.item("filtro")));
        control.sync();
        String link=Frequencies.sync(control,null,1);
        if(!link.isEmpty())throw new IllegalStateException(link);
        String why=Launch.check(control,null,"luna");
        if(!why.isEmpty())throw new IllegalStateException(why);
        for(int x=-4;x<=4;x++)for(int z=8;z<=9;z++)l.setBlock(o.offset(x,-1,z),Blocks.CYAN_CONCRETE.defaultBlockState(),2);
        sign(l,o.offset(-2,0,9),"1 · Radio","Frecuencia 1","Antena y base","sincronizadas");
        sign(l,o.offset(2,0,9),"2 · Control","debajo del PC","Misión > Luna","Volar a la Luna");
        for(int i=0;i<3;i++){
            var target=o.offset(8+4*i,i==2?1:0,9);
            Habitat.place(l,target,List.of("laminador","banco","nucleo").get(i),"");
            var machine=(Machine)l.getBlockEntity(target);
            Volumes.install(machine.kind(),l,target,machine.getBlockState());machine.store.fe=30000000;machine.store.gas[0]=25000;
            if(i==0){
                machine.store.inventory.setStackInSlot(0,new ItemStack(Orbital.item("chapa"),24));
                // La aleación se toma del cofre. La primera tanda empieza al insertarla.
            }
            if(i==2){machine.store.gas[1]=32000;machine.store.gas[2]=16000;}
            for(String group:Frames.groups(machine))for(var e:Frames.shapes.get(group).entrySet())
                Habitat.place(l,target.offset(e.getKey()),e.getValue(),"");
            machine.sync();
        }
        installCNC(l,o.offset(5,0,9),"rolling_mill");
        installCNC(l,o.offset(4,0,9),"lathe");
        installCNC(l,o.offset(3,0,9),"stamper");
        sign(l,o.offset(6,0,10),"3 · Taller","Conformadora","Chapa arriba","Aleación abajo");
        sign(l,o.offset(14,0,10),"4 · Banco","con bastidor","Rueda para","más recetas");
        sign(l,o.offset(18,0,10),"5 · Reactor","Metanación","16 lotes","disponibles");
        var bin=o.offset(-4,0,10);
        l.setBlockAndUpdate(bin,Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING,net.minecraft.core.Direction.SOUTH));
        if(l.getBlockEntity(bin) instanceof ChestBlockEntity chest){
            int index=0;
            for(var line:List.of("manual","bandera","ancla_eva","filtro*12","chapa*36","infundida*16","acero*32","osmio*12","carcasa*4",
                    "eva_casco","eva_pecho","eva_pantalon","eva_botas","casco_cabina","pecho","pantalon","botas","paxel","repetidor")){
                var parts=line.split("[*]");var stack=new ItemStack(Orbital.item(parts[0]),parts.length>1?Integer.parseInt(parts[1]):1);
                if(stack.isEmpty())throw new IllegalStateException("Falta "+line);
                if(parts[0].equals("eva_pecho")){
                    var t=stack.getOrCreateTag();t.putInt("o2",1200);t.putInt("fe",30000);t.putInt("filter",1800);t.putBoolean("used",true);
                }
                chest.setItem(index++,stack);
            }
        }
        var spawn=pos.south(2);l.setDefaultSpawnPos(spawn,180);
        p.teleportTo(l,spawn.getX()+.5,spawn.getY()+.01,spawn.getZ()+.5,180,3);
        p.getInventory().setItem(1,new ItemStack(Orbital.item("manual")));
        // El cofre de suministros contiene las cuatro piezas EVA y la mochila cargada.
        p.getInventory().setItem(3,new ItemStack(Orbital.item("bandera")));
        p.getInventory().setItem(4,new ItemStack(Orbital.item("filtro"),8));
        System.out.println("DEMO PAD READY "+pos);
    }
}
