package ar.orbital;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;
import static ar.orbital.LunarConvoy.*;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class LunarConvoyTests {
    @GameTest(template="empty")
    public static void iceConvoy(GameTestHelper h){
        var server=h.getLevel().getServer();var l=server.getLevel(Orbital.MOON);
        var start=new BlockPos(66,225,163);var dock=start.south(4);var beacon=start.east(9).south(3);
        Worlds.track(l,start);l.getChunkAt(start);
        h.runAfterDelay(5,()->{
            var player=new FakePlayer(l,new GameProfile(UUID.randomUUID(),"IceRoute"));
            var team=Worlds.team(player);var book=Book.get(server);
            h.assertTrue(l.isEmptyBlock(dock)&&l.isEmptyBlock(beacon),"ice route fixture");
            for(int i=0;i<=9;i++)h.assertTrue(l.isEmptyBlock(start.east(i).below()),"ice road occupied");
            Habitat.place(l,dock,"garaje_lunar",team);
            Habitat.place(l,beacon,"baliza",team);
            var garage=(Machine)l.getBlockEntity(dock);
            var floor=Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
            for(int i=0;i<=9;i++)l.setBlock(start.east(i).below(),floor,3);
            l.setBlock(start.east(2).below(),Blocks.STONE_SLAB.defaultBlockState(),3);
            var truck=Craft.spawn(l,team,"camion",start);
            try{
                var control=new ProjectBoard(garage,player,"record");show(control);
                h.assertTrue(LunarConvoyRoad.center(l,start.east(2)).y==start.getY()-.5,"slab contact");
                var t=book.read(team);var r=t.getCompound(KEY);
                h.assertTrue(r.getString("phase").equals(RECORD),"record unavailable · "+control.message);
                for(int i=1;i<=9;i++){
                    truck.setPos(LunarConvoyRoad.center(l,start.east(i)));
                    LunarConvoyRoad.record(truck,player);
                }
                LunarConvoyRoad.finish(l,r,beacon,team);
                h.assertTrue(r.getString("phase").equals(READY)&&r.getLongArray("path").length==10,"beacon missing");
                var cargo=new ItemStack(Orbital.block("ice_rich_regolith"),13);
                LunarConvoyRoad.deposit(r,cargo);
                h.assertTrue(cargo.isEmpty()&&stack(r,"silo").getCount()==13,"escrow duplicated");
                truck.setPos(start.getX()+.5,start.getY(),start.getZ()+.5);
                truck.energy(cost(9)+RESERVE-1);show(new ProjectBoard(garage,player,"go"));
                h.assertTrue(!active(r),"ignored energy reserve");
                truck.energy(cost(9)*2+RESERVE);
                show(new ProjectBoard(garage,player,"repeat"));
                h.assertTrue(active(r)&&!truck.shouldBeSaved()&&truck.battery()==cost(9)+RESERVE,"one truck must be owned by ledger");
                l.removeBlock(start.east(7).below(),false);
                tick(server,team,t,20);
                h.assertTrue(r.getInt("next")==0&&!r.contains("load")&&r.getString("note").contains("vía"),"broken bridge crossed");
                l.setBlock(start.east(7).below(),floor,3);
                l.removeBlock(beacon,false);tick(server,team,t,40);
                h.assertTrue(r.getInt("next")==0&&r.getString("note").contains("baliza"),"missing beacon ignored");
                Habitat.place(l,beacon,"baliza",team);
                var intrusion=start.east(4).south().above();
                l.setBlock(intrusion,floor,3);
                try{
                    h.assertTrue(!LunarConvoyRoad.inspect(l,r,0,2).isEmpty(),"truck body crossed obstruction");
                }finally{l.removeBlock(intrusion,false);}
                for(int i=3;i<18&&!r.contains("load");i++)tick(server,team,t,20L*i);
                h.assertTrue(stack(r,"load").getCount()==LOT&&stack(r,"silo").getCount()==5,"loading split");
                // Simular deserialización sin modificar otras campañas del mismo servidor de pruebas.
                t=Book.load(book.save(new CompoundTag()).copy()).read(team);
                book.teams.put(team,t);r=t.getCompound(KEY);
                h.assertTrue(active(r)&&load(r)&&stack(r,"silo").getCount()==5,"load repeated after reload");
                var id=truck.getUUID();truck.discard();
                tick(server,team,t,340);
                h.assertTrue(l.getEntity(id) instanceof Craft,"truck not restored from manifest");
                truck=(Craft)l.getEntity(id);
                h.assertTrue(truck.team.equals(team)&&truck.battery()==cost(9)+RESERVE&&!truck.shouldBeSaved(),
                    "restored truck changed owner, charge or persistence");
                h.assertTrue(LunarConvoyMap.encode(r).length()==10,"route preview lost on reload");
                for(int slot=27;slot<36;slot++)garage.store.inventory.setStackInSlot(slot,new ItemStack(Items.DIRT,64));
                for(int i=18;i<=27;i++)tick(server,team,t,20L*i);
                h.assertTrue(r.getString("phase").equals(DOCK)&&stack(r,"load").getCount()==LOT,"full output lost cargo");
                garage.store.inventory.setStackInSlot(27,ItemStack.EMPTY);
                for(int i=28;i<=55;i++)tick(server,team,t,20L*i);
                h.assertTrue(!active(r)&&truck.shouldBeSaved()&&truck.battery()==RESERVE,"parking and reserve");
                h.assertTrue(!r.contains("silo")&&!r.contains("load")&&r.getInt("runs")==2&&r.getInt("delivered")==13
                    &&garage.store.inventory.getStackInSlot(27).getCount()==13,"duplicate or missing delivery");
                for(int slot=27;slot<36;slot++)garage.store.inventory.setStackInSlot(slot,ItemStack.EMPTY);
            }finally{
                truck.discard();book.teams.remove(team);
                l.removeBlock(dock,false);l.removeBlock(beacon,false);
                for(int i=0;i<=9;i++)l.removeBlock(start.east(i).below(),false);
            }
            h.succeed();
        });
    }
}
