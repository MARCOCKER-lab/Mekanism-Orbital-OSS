package ar.orbital;

import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static ar.orbital.OrbitalYard.*;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class OrbitalYardTests {
    private static void check(boolean value,String message){
        if(!value)throw new IllegalStateException(message);
    }
    @GameTest(template="empty")
    public static void yardService(GameTestHelper h){
        exercise();
        h.succeed();
    }
    static void exercise(){
        var t=new CompoundTag();
        t.putInt("repetidor",1);t.putBoolean("espia",true);t.putInt("satFE",85000);
        t.putInt("issFE",500000);t.putBoolean("signal",true);
        var old=t.copy();
        check(active(t,"repetidor")==1&&previewId(t,null)==3&&t.equals(old),"lectura de un mundo anterior");
        var launch=UUID.randomUUID();
        launched(t,"espia",launch);launched(t,"espia",launch);
        check(fleet(t).size()==2&&previewId(t,launch)==2,"recibo repetido");
        long start=approach(0,1);
        check(start>0&&approach(start,1)==start&&approach(start+WINDOW,1)==start+ORBIT,"ventana por matrícula");
        check(reserve(t,1,true,0)&&!reserve(t,2,false,1),"dos operadores no pueden reservar el mismo brazo");
        advance(t,start-1,true);
        check(t.getInt("issFE")==500000&&t.getBoolean("signal"),"sin coste hasta aproximación");
        advance(t,start,true);
        check(!t.getBoolean("signal")&&t.getInt("repetidor")==0&&t.getInt("satFE")==0
                &&t.getInt("issFE")==500000-MANUAL,"último repetidor fuera de servicio");
        t=t.copy();advance(t,start+200,true);
        check(OrbitalYardEva.latch(yard(t),1,start+215)&&!OrbitalYardEva.latch(yard(t),1,start+218),"dos cierres distintos");
        var miss=t.copy();advance(miss,start+2600,true);advance(miss,start+2800,true);
        check(miss.getInt("repetidor")==1&&miss.getInt("satFE")==85000&&active(miss,"repetidor")==1
                &&fleet(miss).getCompound(0).getInt("flights")==1,"fallar la captura recupera una sola copia");
        check(OrbitalYardEva.latch(yard(t),2,start+220),"segundo cierre");
        advance(t,start+340,true);
        check(yard(t).getString("phase").equals("dock"),"paneles plegados");
        yard(t).putString("target","termica");phase(yard(t),"refit",start+340,400);
        t=t.copy();advance(t,start+740,true);
        check(!thermal(t)&&yard(t).getString("service").equals("termica"),"la cámara no emite durante la revisión");
        phase(yard(t),"release",start+740,200);
        t=t.copy();advance(t,start+940,false);
        check(yard(t).getBoolean("prepaid")&&!thermal(t),"salida bloqueada conserva el pago");
        phase(yard(t),"release",start+940,200);advance(t,start+1140,true);advance(t,start+1200,true);
        check(thermal(t)&&active(t,"termica")==1&&t.getInt("repetidor")==0
                &&fleet(t).getCompound(0).getInt("flights")==2,"identidad y vueltas tras el relevo");
        t.putInt("issFE",0);
        check(reserve(t,2,false,0),"reservar sin energía equivale a esperar carga");
        advance(t,approach(0,2),true);
        check(t.getBoolean("espia")&&yard(t).getString("phase").isEmpty(),"corte de energía sin perder el observador");
        t.putInt("issFE",AUTO);
        reserve(t,2,false,0);advance(t,approach(0,2),false);
        check(t.getBoolean("espia")&&t.getInt("issFE")==AUTO,"sin grúa no hay cobro");
        reserve(t,2,false,0);long pass=approach(0,2);
        advance(t,pass,true);advance(t,pass+200,true);advance(t,pass+320,true);
        check(yard(t).getString("phase").equals("dock")&&!t.getBoolean("espia")&&t.getInt("issFE")==0,"captura con brazo");
        var other=new CompoundTag();other.putInt("repetidor",3);other.putInt("satFE",470003);
        other.putInt("issFE",AUTO);other.putBoolean("espia",true);
        launched(other,"repetidor",UUID.randomUUID());
        check(fleet(other).size()==4&&active(other,"espia")==3,"migración antes de la siguiente entrega");
        reserve(other,1,false,0);advance(other,start,true);
        check(other.getInt("repetidor")==2&&other.getInt("satFE")==313336,"al retirar uno solo se aparta su carga");
        advance(other,start+200,false);
        check(other.getInt("repetidor")==3&&other.getInt("satFE")==470003,"una avería no multiplica la carga");
        check(thermal(t)&&!thermal(other),"equipos independientes");
        var observers=new CompoundTag();observers.putBoolean("espia",true);
        prepare(observers);
        launched(observers,"espia",UUID.randomUUID());
        check(fleet(observers).size()==2&&active(observers,"espia")==2,"dos observadores tras migrar");
        var demo=new CompoundTag();rehearsal(demo);
        check(fleet(demo).size()==3&&demo.getInt("repetidor")==3&&demo.getInt("satFE")==660000,"primera visita");
        demo.putBoolean("demo",true);demo.putInt("issFE",AUTO);
        reserve(demo,3,false,0);advance(demo,approach(0,3),true);
        var back=demo.copy();rehearsal(back);
        check(back.equals(demo)&&back.getInt("repetidor")==2&&back.getInt("satFE")==440000,"revisita durante operación");
    }
}
