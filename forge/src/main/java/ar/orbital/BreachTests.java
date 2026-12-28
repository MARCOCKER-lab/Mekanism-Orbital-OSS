package ar.orbital;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class BreachTests {
    // Mismo reloj que el servidor, sin dejar a otras pruebas modificar los saldos.
    private static void simulate(ServerLevel l,String name,CompoundTag t,int ticks){
        for(int n=0;n<ticks;n++){
            Breach.tick(l,name,t,n);
            if(n%3==2)for(int i=1;i<t.getInt("rooms");i++)Bulkhead.advance(l,OrbitalStation.gate(t,i));
        }
    }

    private static void operate(ServerLevel l,BlockPos gate,Player p){
        var leaf=gate.above();
        var hit=new BlockHitResult(Vec3.atCenterOf(leaf),Direction.NORTH,leaf,false);
        var block=(Bulkhead)Orbital.block("compuerta_iss");
        block.use(l.getBlockState(leaf),l,leaf,p,InteractionHand.MAIN_HAND,hit);
    }

    @GameTest(template="empty",timeoutTicks=180)
    public static void issBackupBulkhead(GameTestHelper h){
        var server=h.getLevel().getServer();
        var l=server.getLevel(Orbital.ORBIT);
        var name="issDoor-"+UUID.randomUUID();
        var t=Book.get(server).read(name);
        var crew=h.makeMockPlayer();
        var origin=Book.iss(t);
        for(int x=-1;x<=0;x++)for(int z=0;z<=1;z++)
            for(int dx:new int[]{-8,8})for(int dz:new int[]{-8,8})
                l.getChunkAt(origin.offset(16*x+dx,0,16*z+dz));
        for(String k:new String[]{"iss_centro","iss_nodo","iss_reciclaje"})
            h.assertTrue(OrbitalStation.add(l,t,k,name),"ISS assembly "+k);
        var gate=OrbitalStation.gate(t,1);
        var backup=OrbitalStation.gate(t,2);
        var facing=OrbitalStation.direction(t,1);
        var other=OrbitalStation.direction(t,2);
        var leaf=gate.above();
        var post=leaf.relative(facing.getClockWise(),2);
        var frame=l.getBlockState(post);
        var plate=l.getBlockState(leaf);
        int oxygen=t.getInt("issO2"),energy=t.getInt("issFE");
        l.removeBlock(post,false);
        h.assertTrue(post.equals(OrbitalStation.breach(l,t,1)),"outer frame leak position");
        l.setBlockAndUpdate(post,frame);
        var block=(Bulkhead)Orbital.block("compuerta_iss");
        var missing=new BlockPos[]{leaf,gate,leaf.above(),leaf.relative(facing.getClockWise()),
            leaf.relative(facing.getCounterClockWise())};
        for(var pos:missing)l.removeBlock(pos,false);
        h.assertTrue(!Bulkhead.closed(l,gate,facing)&&OrbitalStation.breach(l,t,1)==null
            &&OrbitalStation.sealed(l,t,0),"interior leaf vented to space");
        for(var pos:missing){
            var c=new DirectionalPlaceContext(l,pos,Direction.DOWN,new ItemStack(block),Direction.UP);
            var piece=block.getStateForPlacement(c);
            h.assertTrue(piece!=null,"missing leaf placement");
            l.setBlockAndUpdate(pos,piece);
        }
        h.assertTrue(Bulkhead.closed(l,gate,facing),"detached repair lost door phase");

        operate(l,backup,crew);
        for(int n=0;n<6;n++)Bulkhead.advance(l,backup);
        operate(l,gate,crew);
        h.assertTrue(!Bulkhead.closed(l,gate,facing)&&Bulkhead.open(l,backup,other),"initial door motion");
        var hole=OrbitalStation.center(t,1).above(5);
        var roof=l.getBlockState(hole);
        l.removeBlock(hole,false);Breach.inspect(t,1);
        simulate(l,name,t,3);
        h.assertTrue(Bulkhead.closed(l,gate,facing)&&!Breach.canOpen(l,gate,crew),"opening not reversed");
        simulate(l,name,t,77);
        h.assertTrue(Breach.isolated(t,1)&&Bulkhead.open(l,backup,other)
            &&t.getInt("issO2")==oxygen-400,"initial isolation");

        // Una hoja suelta no puede seguir certificando el cierre de la conexión.
        l.removeBlock(leaf,false);Breach.inspect(t,1);
        simulate(l,name,t,21);
        h.assertTrue(!Breach.isolated(t,1)&&Bulkhead.closed(l,backup,other)
            &&!OrbitalStation.sealed(l,t,0)&&OrbitalStation.sealed(l,t,2),"secondary perimeter");
        h.assertTrue(!Breach.canOpen(l,backup,h.makeMockSurvivalPlayer()),"unprotected repair access");
        l.setBlockAndUpdate(hole,roof);Breach.inspect(t,1);
        simulate(l,name,t,70);
        h.assertTrue(!Breach.pressurized(t,1)&&t.getInt("issFE")==energy,"pump ran without a seal");
        var repair=block.getStateForPlacement(new DirectionalPlaceContext(l,leaf,Direction.DOWN,new ItemStack(block),Direction.UP));
        h.assertTrue(plate.equals(repair),"replacement mismatched the saved door");
        l.setBlockAndUpdate(leaf,repair);Breach.inspect(t,1);
        simulate(l,name,t,60);
        h.assertTrue(Breach.pressurized(t,1)&&t.getInt("issFE")==energy-600
            &&t.getInt("issO2")==oxygen-400,"wrong restoration cost");

        var core=origin.above(5);
        var glass=l.getBlockState(core);
        l.removeBlock(core,false);Breach.inspect(t,0);
        simulate(l,name,t,80);
        operate(l,gate,crew);
        simulate(l,name,t,18);
        h.assertTrue(Bulkhead.open(l,gate,facing)&&!Breach.canOpen(l,backup,crew),"two emergency passages");
        simulate(l,name,t,85);
        h.assertTrue(Bulkhead.closed(l,gate,facing)&&Breach.isolated(t,0),"emergency timeout");
        l.setBlockAndUpdate(core,glass);Breach.inspect(t,0);
        simulate(l,name,t,60);
        h.assertTrue(t.getBoolean("seal")&&Breach.pressurized(t,0)&&t.getInt("issO2")==oxygen-800
            &&t.getInt("issFE")==energy-1200,"core not restored");
        h.succeed();
    }
}
