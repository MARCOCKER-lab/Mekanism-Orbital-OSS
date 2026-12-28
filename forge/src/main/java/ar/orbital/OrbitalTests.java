package ar.orbital;

import net.minecraftforge.gametest.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.core.*;
import net.minecraft.world.item.*;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import mekanism.api.Action;
import mekanism.api.chemical.gas.GasStack;
import mekanism.common.capabilities.Capabilities;
import java.util.*;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public class OrbitalTests {
    @GameTest(template="empty")
    public static void dragonLegacyHome(GameTestHelper h){
        var b=new Book();var crew=b.read("crew");var away=b.read("away");var idle=b.read("idle");
        long pad=new BlockPos(-602,67,54).asLong();
        for(var team:List.of(crew,away,idle))team.putLong("home",pad);
        crew.putBoolean("dragon",true);away.putBoolean("dragon",true);away.putLong("dragonHome",0L);
        var upgraded=Book.load(b.save(new net.minecraft.nbt.CompoundTag()).copy());
        upgraded.read("crew").putLong("home",new BlockPos(200,70,1).asLong());
        var restored=Book.load(upgraded.save(new net.minecraft.nbt.CompoundTag()).copy());
        h.assertTrue(restored.read("crew").getLong("dragonHome")==pad,"legacy Dragon keeps its launch pad");
        h.assertTrue(restored.read("away").contains("dragonHome")&&restored.read("away").getLong("dragonHome")==0,"existing pad preserved");
        h.assertTrue(!restored.read("idle").contains("dragonHome"),"no crew flight");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void formerInputs(GameTestHelper h){
        var pos=new BlockPos(2,2,2);
        h.setBlock(pos,Orbital.block("laminador"));
        var m=(Machine)h.getBlockEntity(pos);var s=m.store;
        for(var job:Plans.jobs("laminador")){
            int i=0;
            for(var part:job.needs().entrySet()){
                var stack=new ItemStack(Orbital.item(part.getKey()),part.getValue());
                h.assertTrue(s.io.insertItem(2,stack,true).getCount()==stack.getCount(),"hidden input");
                h.assertTrue(s.io.insertItem(i++,stack,false).isEmpty(),"input "+job.id());
            }
            h.assertTrue(i==2&&s.forming()==job,"ambiguous input "+job.id());
            for(i=0;i<2;i++)s.inventory.setStackInSlot(i,ItemStack.EMPTY);
        }
        var item=new ItemStack(Orbital.item("panel"));
        s.inventory.setStackInSlot(27,item.copyWithCount(item.getMaxStackSize()));
        h.assertTrue(!s.insert(item,true)&&s.inventory.getStackInSlot(28).isEmpty(),"hidden output");
        s.redstone=1;
        m.load(m.saveWithoutMetadata());
        h.assertTrue(m.blocked()&&s.redstone==1,"redstone persistence");
        h.setBlock(pos.west(),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK);
        h.assertTrue(!m.blocked(),"bare controller signal");
        h.setBlock(pos.west(),net.minecraft.world.level.block.Blocks.AIR);
        Volumes.install("laminador",h.getLevel(),m.getBlockPos(),m.getBlockState());
        h.assertTrue(Volumes.contacts(m).size()==42&&m.blocked(),"installed press without signal");
        h.setBlock(pos.west(2),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK);
        h.assertTrue(!m.blocked(),"high signal through west casing");
        s.redstone=2;
        h.assertTrue(m.blocked(),"low signal");
        h.setBlock(pos.east(2),net.minecraft.world.level.block.Blocks.CHEST);
        var chest=(net.minecraft.world.Container)h.getBlockEntity(pos.east(2));
        s.eject=true;s.ejectOutput();
        h.assertTrue(chest.isEmpty(),"redstone blocks ejection");
        h.setBlock(pos.west(2),net.minecraft.world.level.block.Blocks.AIR);
        h.assertTrue(!m.blocked(),"signal removed");
        var top=pos.above(2).north().west();
        h.setBlock(top,net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK);
        h.assertTrue(m.blocked(),"signal at upper corner");
        s.redstone=0;
        h.assertTrue(!m.blocked(),"disabled signal");
        var cable=h.getBlockEntity(pos.east()).getCapability(ForgeCapabilities.ENERGY,Direction.EAST);
        String east="side/0/"+Direction.EAST.ordinal()+"/";
        SideConfig.configure(m,east+"1");
        s.ejectOutput();
        h.assertTrue(chest.isEmpty()&&s.inventory.getStackInSlot(27).getCount()==item.getMaxStackSize(),"input-only east casing");
        SideConfig.configure(m,east+"2");
        s.ejectOutput();
        h.assertTrue(s.inventory.getStackInSlot(27).isEmpty()&&chest.countItem(item.getItem())==item.getMaxStackSize(),"ejection through east casing");
        h.assertTrue(cable.isPresent()&&cable.orElseThrow(IllegalStateException::new).receiveEnergy(5,false)==5&&s.fe==5,"power remains connected");
        SideConfig.configure(m,east+"0");
        h.setBlock(top,net.minecraft.world.level.block.Blocks.CHEST);
        s.inventory.setStackInSlot(27,item.copy());
        s.ejectOutput();
        h.assertTrue(((net.minecraft.world.Container)h.getBlockEntity(top)).countItem(item.getItem())==1
            &&s.inventory.getStackInSlot(27).isEmpty(),"upper corner ejection");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void collectWithFullInventory(GameTestHelper h){
        var pos=new BlockPos(2,2,2);
        h.setBlock(pos,Orbital.block("banco"));
        var m=(Machine)h.getBlockEntity(pos);
        var p=new net.minecraftforge.common.util.FakePlayer(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"CollectTest"));
        p.setPos(net.minecraft.world.phys.Vec3.atCenterOf(m.getBlockPos().south()));
        var inv=p.getInventory();
        for(int i=0;i<inv.items.size();i++)inv.setItem(i,new ItemStack(Items.STONE,64));
        var out=m.store.inventory;
        out.setStackInSlot(0,new ItemStack(Items.COPPER_INGOT,3));
        out.setStackInSlot(27,new ItemStack(Items.IRON_INGOT,5));
        out.setStackInSlot(35,new ItemStack(Items.GOLD_INGOT,4));
        m.press(p,"collect");
        h.assertTrue(out.getStackInSlot(27).getCount()==5&&out.getStackInSlot(35).getCount()==4
            &&inv.countItem(Items.IRON_INGOT)==0&&inv.countItem(Items.GOLD_INGOT)==0,"outputs retained when full");
        inv.setItem(0,new ItemStack(Items.IRON_INGOT,62));
        inv.setItem(35,new ItemStack(Items.GOLD_INGOT,60));
        m.press(p,"collect");
        h.assertTrue(inv.countItem(Items.IRON_INGOT)==64&&out.getStackInSlot(27).getCount()==3
            &&inv.countItem(Items.GOLD_INGOT)==64&&out.getStackInSlot(35).isEmpty(),"partial collection continues with later stacks");
        inv.setItem(9,ItemStack.EMPTY);
        m.press(p,"collect");
        m.press(p,"collect");
        h.assertTrue(inv.countItem(Items.IRON_INGOT)==67&&out.getStackInSlot(27).isEmpty()
            &&out.getStackInSlot(0).getCount()==3&&p.getOffhandItem().isEmpty(),"collect remainder once, inputs untouched");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=100)
    public static void industrial(GameTestHelper h){
        var l=h.getLevel();var pos=new BlockPos(2,2,2);
        h.setBlock(pos,Orbital.block("laminador"));var m=(Machine)h.getBlockEntity(pos);
        var power=m.getCapability(ForgeCapabilities.ENERGY,Direction.UP).orElseThrow(IllegalStateException::new);
        h.assertTrue(power.receiveEnergy(10800,true)==10800&&m.store.fe==0,"simulated FE");
        power.receiveEnergy(10800,false);
        var inv=m.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.WEST).orElseThrow(IllegalStateException::new);
        inv.insertItem(0,new ItemStack(Orbital.item("chapa"),3),false);
        inv.insertItem(1,new ItemStack(Orbital.item("infundida")),false);
        h.assertTrue(m.begin(Plans.get("laminador","panel"),null).isEmpty(),"job");
        for(int i=0;i<95;i++)Machine.tick(l,m.getBlockPos(),m.getBlockState(),m);
        h.assertTrue(m.progress==90&&m.store.fe==0&&!m.live,"cut at tick 90");
        var n=m.saveWithoutMetadata();m.load(n);
        h.assertTrue(m.progress==90&&m.store.count("chapa")==0,"saved reservation");
        h.assertTrue(m.work==900&&power.receiveEnergy(97_200,false)==97_200,"restan 810 ticks a 120 FE/t");
        h.succeedWhen(()->{
            // La reanudación y salida se dejan al servidor. Avanzar sólo el tramo central.
            for(int i=0;i<760&&m.live&&m.work>0&&m.progress<850;i++)
                Machine.tick(l,m.getBlockPos(),m.getBlockState(),m);
            h.assertTrue(m.store.inventory.getStackInSlot(27).is(Orbital.item("panel")),"curved panel");
            h.assertTrue(inv.extractItem(27,64,true).getCount()==1&&m.store.fe==0&&m.work==0,"one panel, no duplicate");
        });
    }
    @GameTest(template="empty")
    public static void volume(GameTestHelper h){
        var a=new BlockPos(2,1,2);var l=h.getLevel();
        h.setBlock(a,Orbital.block("laminador"));var m=(Machine)h.getBlockEntity(a);
        Volumes.install("laminador",l,m.getBlockPos(),m.getBlockState());
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)for(int y=0;y<2;y++){
            if(x==0&&y==0&&z==0)continue;
            var e=h.getBlockEntity(a.offset(x,y,z));
            h.assertTrue(e instanceof mekanism.common.tile.TileEntityBoundingBlock,"proxy "+x+y+z);
            h.assertTrue(((mekanism.common.tile.TileEntityBoundingBlock)e).getMainTile()==m,"center");
            var power=e.getCapability(ForgeCapabilities.ENERGY,Direction.SOUTH).orElseThrow(IllegalStateException::new);
            power.receiveEnergy(5,false);
        }
        h.assertTrue(m.store.fe==85,"shared FE");
        h.setBlock(a,net.minecraft.world.level.block.Blocks.AIR);
        h.assertTrue(l.isEmptyBlock(h.absolutePos(a.above())),"lifted");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void chemistry(GameTestHelper h){
        var pos=new BlockPos(2,2,2);h.setBlock(pos,Orbital.block("nucleo"));
        var m=(Machine)h.getBlockEntity(pos);
        var gas=m.getCapability(Capabilities.GAS_HANDLER,Direction.DOWN).orElseThrow(IllegalStateException::new);
        gas.insertChemical(new GasStack(Stores.chemical(1),2000),Action.EXECUTE);
        gas.insertChemical(new GasStack(Stores.chemical(2),1000),Action.EXECUTE);
        h.assertTrue(m.store.gas[1]==2000&&m.store.gas[2]==1000,"gas ports");
        for(var e:Frames.shapes.get("nucleo").entrySet())
            h.setBlock(pos.offset(e.getKey()),Orbital.block(e.getValue()));
        var powerPort=(Machine)h.getBlockEntity(pos.offset(0,1,-1));
        h.assertTrue(powerPort.getCapability(ForgeCapabilities.ENERGY,Direction.UP).orElseThrow(IllegalStateException::new).receiveEnergy(80000,false)==80000,"power at port");
        h.assertTrue(m.store.fe==80000,"reactor power");
        String reason=m.begin(Plans.get("nucleo","metanacion"),null);
        h.assertTrue(reason.isEmpty(),reason);
        for(int i=0;i<200;i++)Machine.tick(h.getLevel(),m.getBlockPos(),m.getBlockState(),m);
        h.assertTrue(gas.extractChemical(3,1000,Action.SIMULATE).getAmount()==1000,"methane");
        h.assertTrue(m.store.fluid[0]==500&&m.store.fe==0,"water and power");
        h.assertTrue(Stores.liquid(1)!=null&&Stores.liquid(2)!=null&&Stores.liquid(3)!=null,"fluid registry");
        h.succeed();
    }
    private static void tableAccessory(GameTestHelper h,net.minecraft.world.inventory.AbstractContainerMenu menu,String id,String... cells){
        var level=h.getLevel();
        var now=Plans.recipes.get(id);
        var stacks=NonNullList.withSize(9,ItemStack.EMPTY);
        for(int i=0;i<cells.length;i++)if(!cells[i].isEmpty())stacks.set(i,new ItemStack(Orbital.item(cells[i])));
        var grid=new net.minecraft.world.inventory.TransientCraftingContainer(menu,3,3,stacks);
        var matches=level.getRecipeManager().getRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,grid,level);
        h.assertTrue(matches.size()==1&&matches.get(0).getId().equals(Orbital.id(id)),"ambiguous table pattern "+id);
        var result=matches.get(0).assemble(grid,level.registryAccess());
        h.assertTrue(result.is(Orbital.item(id))&&result.getCount()==now.count(),"table output "+id);
        h.assertTrue(level.getServer().getAdvancements().getAdvancement(Orbital.id("recipes/"+id))!=null,"recipe book "+id);
        h.assertTrue(now.mode().equals("mesa")&&now.ticks()==0&&now.cost()==0&&
            Plans.current("banco",id,0)==null,"table route "+id);
        var paid=Plans.current("banco",id,1);
        h.assertTrue(paid!=null&&(paid.frame()||paid.mode().equals("banco"))&&paid.ticks()>0&&paid.cost()>0&&
            paid.count()==now.count()&&paid.needs().equals(now.needs()),"legacy bench order "+id);
        stacks.get(0).setHoverName(net.minecraft.network.chat.Component.literal("Personal"));
        h.assertTrue(!matches.get(0).matches(grid,level),"personal item consumed "+id);
    }
    @GameTest(template="empty")
    public static void recipes(GameTestHelper h){
        var menu=h.makeMockPlayer().inventoryMenu;
        tableAccessory(h,menu,"pasamanos","acero","infundida","acero");
        tableAccessory(h,menu,"anclaje_mural","acero","","","infundida","","","acero");
        tableAccessory(h,menu,"ancla_eva","acero","infundida","actuador","hilo","hilo","hilo");
        tableAccessory(h,menu,"bandera","larguero","celeste","tejido","ligera","pepita","tejido","","celeste","tejido");
        var separate=Set.of("banco","laminador","escritorio","pasamanos","anclaje_mural","ancla_eva","bandera");
        int moved=4;
        for(var job:Plans.recipes.values()){
            if(!job.mode().equals("mesa")||separate.contains(job.id()))continue;
            var parts=new ArrayList<String>();
            job.needs().forEach((key,n)->parts.addAll(Collections.nCopies(n,key)));
            Collections.reverse(parts);
            tableAccessory(h,menu,job.id(),parts.toArray(String[]::new));
            moved++;
        }
        h.assertTrue(moved==115,"table migrations "+moved);
        for(var job:Plans.jobs("banco"))
            h.assertTrue(job.needs().values().stream().mapToInt(Integer::intValue).sum()>9,"fits 3x3 "+job.id());
        for(var group:Plans.catalogue.values())for(var j:group){
            for(String k:j.needs().keySet())h.assertTrue(Orbital.item(k)!=Items.AIR,"missing "+k+" for "+j.id());
            if(!j.vehicle()&&!j.mode().equals("reactor")&&!j.mode().equals("fundidor"))
                h.assertTrue(Orbital.item(j.id())!=Items.AIR,"missing output "+j.id());
        }
        for(String k:List.of("banco","laminador","rotary_methane","rotary_precursor","alumina","aluminio","precursor","carbon_dioxide"))
            h.assertTrue(h.getLevel().getRecipeManager().byKey(Orbital.id(k)).isPresent(),"recipe "+k);
        for(String id:List.of("chapa","separador","revestimiento")){
            var recipe=h.getLevel().getRecipeManager().byKey(Orbital.id(id)).orElseThrow();
            String mill=id.equals("chapa")?"rolling_mill":id.equals("separador")?"lathe":"stamper";
            var serializer=net.minecraftforge.registries.ForgeRegistries.RECIPE_SERIALIZERS.getKey(recipe.getSerializer());
            h.assertTrue(new net.minecraft.resources.ResourceLocation("mekmm",mill).equals(serializer),"CNC "+serializer);
            h.assertTrue(Plans.get("laminador",id)==null&&Plans.get("banco",id)==null,"retired duplicate "+id);
            h.assertTrue(net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(new net.minecraft.resources.ResourceLocation("mekmm","cnc_"+mill)),mill);
        }
        for(var shape:Frames.shapes.values())for(String k:shape.values())if(!k.equals("aire"))h.assertTrue(Orbital.block(k)!=null,"shape "+k);
        for(var j:Plans.recipes.values())if(j.mode().equals("mesa"))h.assertTrue(h.getLevel().getRecipeManager().byKey(Orbital.id(j.id())).isPresent(),"table "+j.id());
        for(var j:Plans.jobs("controlador")){
            int slots=0;
            for(var e:j.needs().entrySet()){int size=new ItemStack(Orbital.item(e.getKey())).getMaxStackSize();slots+=(e.getValue()+size-1)/size;}
            h.assertTrue(slots<=27,j.id()+" needs "+slots+" input slots");
        }
        h.assertTrue(Frames.shapes.get("base").size()==675,"15x15x3");
        var line=Frames.shapes.get("linea");
        h.assertTrue(line.values().stream().filter(k->!k.equals("aire")).count()==77&&!line.containsValue("estructura"),"77 piezas de la línea Falcon");
        for(int x:new int[]{-3,3})for(int z=10;z<=40;z+=5)
            h.assertFalse(line.containsKey(new BlockPos(x,0,z)),"Las franjas laterales deben quedar libres");
        h.assertTrue(Plans.get("controlador","pesada").ticks()==36000,"30 min");
        h.assertTrue(Plans.get("controlador","falcon_carga").ticks()==9600,"8 min");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=600)
    public static void launch(GameTestHelper h){
        var l=h.getLevel();
        h.runAfterDelay(l.getGameTime()%10==9?2:1,()->{
            var axis=h.absolutePos(new BlockPos(0,0,112)).atY(216);String team="pad"+UUID.randomUUID();
            for(String group:List.of("base","radio","portico","torre","linea"))
                Frames.shapes.get(group).forEach((q,k)->{
                    var a=axis.offset(q);l.getChunkAt(a);
                    // Esta plataforma excede la plantilla de GameTest. Habitat.place
                    // conserva el NBT de bloques iguales en mundos de pruebas reutilizados.
                    if(Orbital.machines.contains(k)&&l.getBlockEntity(a) instanceof Machine old&&k.equals(old.kind()))
                        old.load(new Machine(a,old.getBlockState()).saveWithoutMetadata());
                    Frames.place(l,a,group,q,k,team);
                    if(k.equals("riel")){
                        var rail=l.getBlockState(a);
                        boolean upright=group.equals("torre")||group.equals("portico")&&q.getY()<61;
                        Direction face=group.equals("linea")?Direction.NORTH:
                            group.equals("portico")&&upright?Direction.SOUTH:Direction.EAST;
                        h.assertTrue(rail.getValue(AssemblyRail.VERTICAL)==upright&&rail.getValue(Orient.FACE)==face,
                            "Rail axis "+group+" "+q);
                        var shape=rail.getShape(l,a);
                        h.assertTrue(Math.abs(shape.max(face.getAxis())-(upright?.375:1))<1e-6,
                            "Rail profile "+group+" "+q);
                    }
                });
            var m=(Machine)l.getBlockEntity(axis.south(7));
            var d=(Machine)l.getBlockEntity(axis.south(6).above());
            m.store.fe=30000000;d.store.fe=1000000;
            var link=Frequencies.sync(m,null,1);h.assertTrue(link.isEmpty(),link);
            var j=Plans.get("controlador","pesada");
            h.assertTrue(Launch.prepare(m,j.id()).isEmpty(),"el controlador heredó una etapa del ensayo previo");
            h.assertTrue(j.needs().get("motor")==36&&j.needs().values().stream().mapToInt(i->i).sum()==274,
                "Super Heavy 33 + Starship 3");
            for(var e:j.needs().entrySet()){
                ItemStack stack=new ItemStack(Orbital.item(e.getKey()),e.getKey().equals("motor")?35:e.getValue());
                for(int i=0;i<27&&!stack.isEmpty();i++)stack=m.store.io.insertItem(i,stack,false);
                h.assertTrue(stack.isEmpty(),"capacity "+e.getKey());
            }
            String shortage=m.store.missing(j.needs());
            String diagnosis=m.begin(j,null);
            h.assertTrue(!shortage.isEmpty()&&diagnosis.equals(shortage)&&m.work==0&&m.store.count("motor")==35,
                "la falta de un motor debe impedir el montaje sin cobrar insumos · "+diagnosis+" vs "+shortage);
            ItemStack last=new ItemStack(Orbital.item("motor"));
            for(int i=0;i<27&&!last.isEmpty();i++)last=m.store.io.insertItem(i,last,false);
            h.assertTrue(last.isEmpty()&&m.store.count("motor")==36,"falta espacio para la última unidad");
            String start=m.begin(j,null);h.assertTrue(start.isEmpty(),start);
            h.assertTrue(m.store.count("motor")==0&&BoosterShop.job(m,j).needs().get("motor")==36,"reserva de 36 motores");
            for(int i=0;i<36000;i++){
                if(i==5263){var save=m.saveWithoutMetadata();m.load(save);h.assertTrue(m.progress==5263,"pose");}
                Machine.tick(l,m.getBlockPos(),m.getBlockState(),m);
            }
            h.assertTrue(m.store.fe==8400000&&m.vehicle.equals("pesada"),"vehicle "+m.status+" "+m.progress);
            var pipe=m.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.SOUTH).orElseThrow(IllegalStateException::new);
            for(int i=0;i<3;i++)pipe.fill(new FluidStack(Stores.liquid(i),i==0?4000:96000),IFluidHandler.FluidAction.EXECUTE);
            h.assertTrue(!Launch.check(m,null,"repetidor").isEmpty(),"Starship no admite el repetidor de Falcon");
            m.store.gas[0]=6000;
            m.store.io.insertItem(0,new ItemStack(Orbital.item("m01")),false);
            m.store.io.insertItem(1,new ItemStack(Orbital.item("filtro")),false);
            var error=Launch.check(m,null,"luna");h.assertTrue(error.isEmpty(),error);
            m.countdown=600;m.mission="luna";m.state.putUUID("launch",UUID.randomUUID());
            LaunchTickets.open(m,d);
            for(int i=0;i<3600;i++)Launch.tick(m);
            h.assertTrue(Book.data(m).getBoolean("camp")&&Book.data(m).getInt("modules")==1
                &&m.store.count("m01")==0&&m.store.count("filtro")==0&&m.store.gas[0]==0,"payload "+m.status);
            h.assertTrue(m.service==1200&&m.state.getBoolean("soloB")&&!m.state.getBoolean("pair")&&!m.state.hasUUID("aID")&&m.store.fluid[2]==0,"recover upper stage only");
            h.assertTrue(m.getUpdateTag().getCompound("state").getBoolean("soloB"),"persistent visible return");
            var upper=m.state.getUUID("bID");
            var arrival=m.saveWithoutMetadata();m.load(arrival);
            for(int i=0;i<1200;i++)Launch.maintain(m);
            h.assertTrue(m.service==0&&m.state.getBoolean("soloB"),"service upper stage only");
            var replace=Plans.get("controlador","reposicion_a");
            h.assertTrue(replace.ticks()==20400&&replace.needs().get("motor")==33,"replacement manifest");
            for(var e:replace.needs().entrySet()){
                ItemStack stack=new ItemStack(Orbital.item(e.getKey()),e.getValue());
                for(int i=0;i<27&&!stack.isEmpty();i++)stack=m.store.io.insertItem(i,stack,false);
                h.assertTrue(stack.isEmpty(),"capacity "+e.getKey());
            }
            h.assertTrue(m.begin(replace,null).isEmpty()&&upper.equals(m.state.getUUID("bID"))&&m.state.hasUUID("aID"),"new booster for the same ship");
            h.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=400)
    public static void station(GameTestHelper h){
        var pos=new BlockPos(3,2,3);h.setBlock(pos,Orbital.block("controlador"));
        var m=(Machine)h.getBlockEntity(pos);m.team="flight"+UUID.randomUUID();
        var t=Book.data(m);var l=h.getLevel().getServer().getLevel(Orbital.ORBIT);
        var cargo=new ArrayList<String>(Book.station);cargo.addAll(List.of("iss_radio","muelle","tanque_aux","repetidor","robot"));
        for(String key:cargo){
            m.mission=key;m.state.putUUID("launch",UUID.randomUUID());m.state.putUUID("vehicle",UUID.randomUUID());
            h.assertTrue(Worlds.deliver(m),"arrival "+key);
            h.assertTrue(Worlds.deliver(m),"replay "+key);
        }
        h.assertTrue(t.getInt("repetidor")==1&&t.getInt("beds")==8&&Book.station(t),"single receipt");
        h.assertTrue(OrbitalStation.modern(t)&&OrbitalStation.sealed(l,t,0),"hull");
        h.assertTrue(!t.getBoolean("informe")&&t.getInt("samples")==0,"survey pending");
        var origin=Book.site(t);var lunar=h.getLevel().getServer().getLevel(Orbital.MOON);
        h.assertTrue(lunar.isEmptyBlock(origin)&&lunar.isEmptyBlock(origin.above()),"safe landing");
        survey(h,m,origin,lunar,t,0);
    }
    static void survey(GameTestHelper h,Machine m,BlockPos origin,net.minecraft.server.level.ServerLevel lunar,net.minecraft.nbt.CompoundTag t,int elapsed){
        int i=t.getInt("samples");
        if(i<3){
            if(!t.contains("move")){
                t.putString("move","muestra"+(i+1));t.putInt("rvWait",0);
                t.putLong("rvGoal",origin.offset(new int[]{12,20,-9}[i],0,new int[]{8,-12,16}[i]).asLong());
            }
            Worlds.rover(lunar,t,100,h.getLevel().getServer(),m.team);
            h.assertTrue(elapsed<200,t.getString("rvStatus"));
            h.runAfterDelay(1,()->survey(h,m,origin,lunar,t,elapsed+1));return;
        }
        t.putBoolean("signal",true);
        t.putBoolean("informe",true);t.putInt("ch4",96000);t.putInt("lox",96000);
        h.assertTrue(t.getInt("samples")==3&&t.getBoolean("informe")&&t.getBoolean("rover"),"rover survey");
        var moon=h.getLevel().getServer().getLevel(Orbital.MOON);
        for(String key:List.of("m01","nodo_lunar","red_lunar","huerta","garaje","planta","radio_lunar"))
            h.assertTrue(Habitat.addLunar(moon,t,key,m.team),"base "+key);
        h.assertTrue(Habitat.sealed(moon,Book.site(t).north(12)),"lunar seal");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void transfer(GameTestHelper h){
        var pos=new BlockPos(2,2,2);h.setBlock(pos,Orbital.block("controlador"));
        var m=(Machine)h.getBlockEntity(pos);m.team="transport"+UUID.randomUUID();
        m.vehicle="pesada";m.mission="cisterna";var t=Book.data(m);
        t.putBoolean("tanque_aux",true);m.store.fe=0;
        for(int i=1;i<=6;i++){
            m.state.putUUID("launch",UUID.randomUUID());m.state.putBoolean("delivered",false);
            m.state.putInt("transfer",16000);m.flight=1800;
            Launch.tick(m);
            h.assertTrue(m.state.getInt("transfer")==16000,"power interlock");
            m.store.fe=64000;
            for(int q=0;q<1600;q++){
                if(q==713){var save=m.saveWithoutMetadata();m.load(save);}
                Launch.tick(m);
            }
            h.assertTrue(t.getInt("ch4")==16000*i&&t.getInt("lox")==16000*i&&m.store.fe==0,"delivery "+i);
        }
        var save=Book.get(h.getLevel().getServer()).save(new net.minecraft.nbt.CompoundTag());
        h.assertTrue(Book.load(save).read(m.team).getInt("ch4")==96000,"saved balance");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void moon(GameTestHelper h){
        var l=h.getLevel().getServer().getLevel(Orbital.MOON);h.assertTrue(l!=null,"moon dimension");
        var o=Habitat.surface(l,3,0);
        h.assertTrue(o.getY()>19,"moon height "+o.toShortString());
        for(int y=0;y<o.getY();y++){
            var s=l.getBlockState(new BlockPos(3,y,0));
            h.assertTrue(Orbital.terrain.contains(Orbital.key(s.getBlock()))||s.isAir()&&y>=4&&y<=o.getY()-8,"geology "+y);
        }
        h.assertTrue(h.getLevel().getServer().getLevel(Orbital.ORBIT)!=null,"orbit dimension");
        for(int t=0;t<14400;t++)h.assertTrue(Worlds.coverage(t,3),"radio");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=260)
    public static void cnc(GameTestHelper h){
        // Lotes independientes de los JSON generados. Las tres máquinas trabajan en paralelo.
        var checks=List.of(
            prepareCnc(h,new BlockPos(1,2,1),"rolling_mill","acero",2,ItemStack.EMPTY,"chapa",1),
            prepareCnc(h,new BlockPos(4,2,1),"lathe","osmio",1,ItemStack.EMPTY,"separador",2),
            prepareCnc(h,new BlockPos(4,2,4),"stamper","chapa",2,new ItemStack(Orbital.item("carcasa")),"revestimiento",1));
        h.succeedWhen(()->checks.forEach(Runnable::run));
    }
    private static Runnable prepareCnc(GameTestHelper h,BlockPos pos,String machine,String material,int amount,
                                       ItemStack mold,String product,int count){
        var id=new net.minecraft.resources.ResourceLocation("mekmm","cnc_"+machine);
        h.setBlock(pos,net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(id));
        var tile=(mekanism.common.tile.prefab.TileEntityProgressMachine<?>)h.getBlockEntity(pos);
        var slots=tile.getInventorySlots(null);
        var input=slots.get(0);
        var output=slots.get(mold.isEmpty()?1:2);
        var energy=tile.getEnergyContainers(null).get(0);
        var external=mekanism.api.AutomationType.EXTERNAL;
        var batch=new ItemStack(Orbital.item(material),amount);
        h.assertTrue(input.insertItem(batch.copy(),Action.EXECUTE,external).isEmpty(),"CNC input "+product);
        if(!mold.isEmpty())
            h.assertTrue(slots.get(1).insertItem(mold.copy(),Action.EXECUTE,external).isEmpty(),"CNC mold "+product);
        h.runAfterDelay(2,()->{
            h.assertTrue(tile.getOperatingTicks()==0&&output.isEmpty()&&ItemStack.matches(input.getStack(),batch),
                "CNC started without power "+product);
            h.assertTrue(energy.insert(energy.getMaxEnergy(),Action.EXECUTE,external).isZero(),"CNC charge "+product);
            // Al volver a mapear un JAR, ForgeGradle deja el timeout de GameTest en 100.
            // Avanzar la máquina nativa, sin tocar inventario, progreso ni receta.
            @SuppressWarnings("unchecked")
            var type=(net.minecraft.world.level.block.entity.BlockEntityType<net.minecraft.world.level.block.entity.BlockEntity>)tile.getType();
            var ticker=tile.getBlockState().getTicker(h.getLevel(),type);
            h.assertTrue(ticker!=null,"CNC server ticker "+product);
            for(int i=0;i<160&&output.isEmpty();i++)
                ticker.tick(h.getLevel(),tile.getBlockPos(),tile.getBlockState(),tile);
            h.assertTrue(tile.getOperatingTicks()>0||!output.isEmpty(),"CNC processing "+product);
        });
        var expected=new ItemStack(Orbital.item(product),count);
        return ()->{
            h.assertTrue(ItemStack.matches(output.getStack(),expected),"CNC "+product+" output "+output.getStack());
            h.assertTrue(input.isEmpty(),"CNC unconsumed "+material+" for "+product);
            h.assertTrue(energy.getEnergy().smallerThan(energy.getMaxEnergy()),"CNC energy "+product);
            if(!mold.isEmpty())h.assertTrue(ItemStack.matches(slots.get(1).getStack(),mold),"CNC lost mold "+product);
        };
    }
    @GameTest(template="empty")
    public static void ports(GameTestHelper h){
        var at=new BlockPos(1,2,2);
        h.setBlock(at,Orbital.block("controlador"));
        h.setBlock(at.east(),Orbital.block("puerto_fe"));
        h.setBlock(at.east(2),Orbital.block("puerto_gas"));
        h.setBlock(at.east(3),Orbital.block("puerto_datos"));
        h.setBlock(at.west(),Orbital.block("puerto_fluido"));
        var core=(Machine)h.getBlockEntity(at);
        var port=(Machine)h.getBlockEntity(at.east());
        var front=port.getCapability(ForgeCapabilities.ENERGY,Direction.SOUTH);
        var top=port.getCapability(ForgeCapabilities.ENERGY,Direction.UP);
        var cable=mekanism.common.integration.energy.EnergyCompatUtils.getLazyStrictEnergyHandler(port,Direction.SOUTH);
        h.assertTrue(cable.isPresent()&&!port.getCapability(Capabilities.GAS_HANDLER,Direction.SOUTH).isPresent(),"universal cable only");
        var fe=front.orElseThrow(IllegalStateException::new);
        h.assertTrue(fe.receiveEnergy(Integer.MAX_VALUE,true)==Stores.ENERGY&&core.store.fe==0,"FE simulation");
        h.assertTrue(fe.receiveEnergy(600,false)==600&&core.store.fe==600&&port.store.fe==0,"shared FE");
        h.assertTrue(!cable.orElseThrow(IllegalStateException::new).getEnergy(0).isZero(),"Mekanism reads shared FE");
        port.toggleSide(Direction.SOUTH);
        h.assertTrue(!front.isPresent()&&!cable.isPresent()&&top.isPresent(),"only isolated face invalidated");
        h.assertTrue(!port.getCapability(ForgeCapabilities.ENERGY,Direction.SOUTH).isPresent(),"isolated FE");
        port.toggleSide(Direction.SOUTH);
        var reconnected=port.getCapability(ForgeCapabilities.ENERGY,Direction.SOUTH);
        h.assertTrue(reconnected.isPresent()&&reconnected.orElseThrow(IllegalStateException::new).getEnergyStored()==600,"reconnected FE");
        var tube=h.getBlockEntity(at.east(2)).getCapability(Capabilities.GAS_HANDLER,Direction.SOUTH);
        var gas=tube.orElseThrow(IllegalStateException::new);
        var oxygen=new GasStack(Stores.chemical(0),Stores.GAS+1);
        h.assertTrue(gas.insertChemical(oxygen,Action.SIMULATE).getAmount()==1&&core.store.gas[0]==0,"oxygen simulation");
        h.assertTrue(gas.insertChemical(oxygen,Action.EXECUTE).getAmount()==1&&core.store.gas[0]==Stores.GAS,"oxygen capacity");
        h.assertTrue(gas.insertChemical(new GasStack(Stores.chemical(1),9),Action.EXECUTE).getAmount()==9,"gas separation");
        var pipe=h.getBlockEntity(at.west()).getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.SOUTH).orElseThrow(IllegalStateException::new);
        var water=new FluidStack(Stores.liquid(0),Stores.LIQUID+1);
        h.assertTrue(pipe.fill(water,IFluidHandler.FluidAction.SIMULATE)==Stores.LIQUID&&core.store.fluid[0]==0,"water simulation");
        h.assertTrue(pipe.fill(water,IFluidHandler.FluidAction.EXECUTE)==Stores.LIQUID&&pipe.drain(1,IFluidHandler.FluidAction.EXECUTE).isEmpty(),"water capacity");
        var items=h.getBlockEntity(at.east(3)).getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.SOUTH).orElseThrow(IllegalStateException::new);
        var filter=new ItemStack(Orbital.item("filtro"));
        h.assertTrue(items.insertItem(0,filter.copy(),false).isEmpty()&&items.extractItem(0,1,false).isEmpty(),"protected input");
        h.assertTrue(!items.insertItem(27,filter.copy(),false).isEmpty()&&core.store.insert(filter.copy(),false),"protected output");
        h.assertTrue(items.extractItem(27,-1,false).isEmpty()&&items.extractItem(27,64,false).getCount()==1,"one output");
        var saved=core.saveWithoutMetadata();
        core.store.gas[0]=0;core.store.fluid[0]=0;core.load(saved);
        h.assertTrue(core.store.gas[0]==Stores.GAS&&core.store.fluid[0]==Stores.LIQUID,"independent tank snapshot");
        saved.putInt("fe",Integer.MAX_VALUE);
        saved.putIntArray("gas",new int[]{-90});
        saved.putIntArray("fluid",new int[]{Integer.MAX_VALUE,-100});
        saved.getCompound("items").putInt("Size",1);
        core.load(saved);
        h.assertTrue(core.store.fe==Stores.ENERGY&&core.store.fluid[0]==Stores.LIQUID&&core.store.fluid[1]==0
            &&core.store.gas[0]==0&&core.store.inventory.getSlots()==36,"bounded saved contents");
        core.invalidateCaps();
        h.assertTrue(!tube.isPresent()&&!reconnected.isPresent()&&!top.isPresent(),"disconnected core");
        core.reviveCaps();
        h.assertTrue(port.getCapability(ForgeCapabilities.ENERGY,Direction.SOUTH).isPresent(),"restored core");
        var device=at.south(2);
        h.setBlock(device,Orbital.block("parabola"));
        var dish=h.getBlockEntity(device);
        h.assertTrue(!dish.getCapability(ForgeCapabilities.ENERGY,Direction.UP).isPresent()&&!dish.getCapability(Capabilities.GAS_HANDLER,Direction.UP).isPresent()
            &&!dish.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.UP).isPresent()&&!dish.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.UP).isPresent(),"reflector has no ports");
        for(var face:Direction.Plane.HORIZONTAL){
            h.assertTrue(dish.getCapability(ForgeCapabilities.ENERGY,face).isPresent()
                &&dish.getCapability(Capabilities.STRICT_ENERGY,face).isPresent()
                &&!dish.getCapability(Capabilities.GAS_HANDLER,face).isPresent()
                &&!dish.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()
                &&!dish.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent(),"antenna energy-only base · "+face);
        }
        h.assertFalse(((Machine)dish).getOffsetCapabilityIfEnabled(Capabilities.STRICT_ENERGY,Direction.EAST,BlockPos.ZERO.above()).isPresent(),
            "Mekanism cable should not attach to the dish reflector");
        h.setBlock(device,Orbital.block("terminal_lunar"));
        var terminal=h.getBlockEntity(device);
        h.assertTrue(terminal.getCapability(ForgeCapabilities.ENERGY,Direction.UP).isPresent()
            &&terminal.getCapability(Capabilities.GAS_HANDLER,Direction.UP).orElseThrow(IllegalStateException::new)
                .insertChemical(new GasStack(Stores.chemical(0),1000),Action.EXECUTE).isEmpty(),"life support");
        var reactorPos=device.east(2);
        h.setBlock(reactorPos,Orbital.block("nucleo"));
        h.setBlock(reactorPos.north().east(),Orbital.block("puerto_gas"));
        h.setBlock(reactorPos.north().below(),Orbital.block("puerto_fluido"));
        var reactor=(Machine)h.getBlockEntity(reactorPos);
        var products=h.getBlockEntity(reactorPos.north().east()).getCapability(Capabilities.GAS_HANDLER,Direction.EAST).orElseThrow(IllegalStateException::new);
        var returnPipe=h.getBlockEntity(reactorPos.north().below()).getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.DOWN).orElseThrow(IllegalStateException::new);
        products.insertChemical(new GasStack(Stores.chemical(1),2000),Action.EXECUTE);
        reactor.store.gas[3]=1000;reactor.store.fluid[0]=500;
        // El tubo de Mekanism simula sin tipo y luego extrae el gas identificado.
        GasStack methane=products.extractChemical(1500,Action.SIMULATE);
        h.assertTrue(methane.getType()==Stores.chemical(3)&&methane.getAmount()==1000&&reactor.store.gas[3]==1000,"methane simulation");
        h.assertTrue(products.extractChemical(methane,Action.EXECUTE).getAmount()==1000
            &&products.extractChemical(1500,Action.EXECUTE).isEmpty()&&reactor.store.gas[1]==2000,"only product extracted");
        h.assertTrue(returnPipe.drain(1000,IFluidHandler.FluidAction.SIMULATE).getAmount()==500
            &&returnPipe.drain(water,IFluidHandler.FluidAction.EXECUTE).getAmount()==500&&reactor.store.fluid[0]==0,"water return");
        h.succeed();
    }
}

