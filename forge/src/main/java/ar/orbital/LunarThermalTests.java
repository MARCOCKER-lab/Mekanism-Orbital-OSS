package ar.orbital;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class LunarThermalTests {
    @GameTest(template="empty")
    public static void thermalSurvey(GameTestHelper h){
        var t=new CompoundTag();
        var n=new CompoundTag();
        int half=BoosterConfig.nightTicks();
        long salt=423291L;
        LunarThermal.sweep(n,salt,0,0,half/2,true,false,false);
        h.assertTrue(n.getLongArray("dots").length==0,"El barrido diurno reveló un tubo");
        LunarThermal.sweep(n,salt,0,0,half+half/2,false,true,true);
        t.put("thermal0",n);
        var saved=new Book();
        saved.teams.put("team",t);
        t=Book.load(saved.save(new CompoundTag()).copy()).read("team");
        n=t.getCompound("thermal0");
        int r=LunarThermal.radius(true,n.getBoolean("camera"),n.getBoolean("lens"),0);
        h.assertTrue(r<LunarThermal.radius(true,true,false,0)&&LunarThermal.radius(true,true,true,3)<r,
            "La lente o el registro de radio no mejoraron la resolución");
        var targets=LunarThermal.points(t,n,0,0,r);
        long[] dots=n.getLongArray("dots");
        h.assertTrue(!targets.isEmpty()&&targets.size()==dots.length,"No se conservaron indicios térmicos");
        for(int view=0;view<3;view++)
            h.assertTrue(LunarThermal.image(n,view,targets,0,0).length()==441,"Mapa incompleto");
        for(int i=0;i<dots.length;i++){
            var mouth=BlockPos.of(dots[i]);var hint=targets.get(i);
            h.assertTrue(Math.hypot(mouth.getX()-hint.x(),mouth.getZ()-hint.z())<=r&&hint.state()==0,
                "La entrada no está en el área sugerida o apareció como confirmada");
            var pit=LunarThermalPit.at(mouth.getX(),mouth.getZ(),salt);
            h.assertTrue(pit!=null&&pit.bed()==mouth.getY(),"La detección difiere del generador");
            int x0=mouth.getX()&~15,z0=mouth.getZ()&~15;
            var geology=new LunarGeology(x0,z0,16,salt);
            for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
                int height=LunarGeology.height(x,z,salt);
                var column=geology.column(x,z,height);
                int top=height;
                while(top>0&&pit.hollow(x,top-1,z))top--;
                h.assertTrue(top==pit.surface(x,z,height),"No coincide el mapa de alturas");
                if(column!=null)for(int y=0;y<height;y++)if(column[y]!=null)
                    h.assertTrue(!pit.hollow(x,y,z),"Una galería anuló un depósito");
            }
            for(int u=0;u<=13;u++){
                int x=pit.lipX()+u*pit.dx(),z=pit.lipZ()+u*pit.dz(),y=pit.bed()+Math.max(0,6-u);
                h.assertTrue(!pit.hollow(x,y-1,z)&&pit.hollow(x,y,z)&&pit.hollow(x,y+1,z)
                    &&(u>=7)==pit.sheltered(x,y,z),"La galería no es transitable");
            }
        }
        t.putLongArray("thermalOpen",new long[]{dots[0]});
        var exact=LunarThermal.points(t,n,0,0,r).get(0);
        h.assertTrue(exact.state()==1&&exact.x()==BlockPos.getX(dots[0])&&exact.z()==BlockPos.getZ(dots[0])
                &&exact.radius()==0,"El rover no resolvió el eco");
        for(boolean sheltered:new boolean[]{false,true})for(BlockPos ship:new BlockPos[]{null,BlockPos.ZERO}){
            var sent=new SuitTelemetry(SuitTelemetry.State.VACUUM,0,true,null,ship,sheltered);
            var buf=new FriendlyByteBuf(Unpooled.buffer());
            try{
                sent.write(buf);
                h.assertTrue(sent.equals(SuitTelemetry.read(buf))&&!buf.isReadable(),"Telemetría de traje incompatible");
            }finally{buf.release();}
        }
        h.succeed();
    }
}
