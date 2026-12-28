package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** Instrumentos disponibles desde la primera entrega, antes del vuelo de Dragon. */
final class OrbitalAnnexSurvey {
    private OrbitalAnnexSurvey(){}
    private static final String PHOTO="issPhoto", LAYOUT="issCabinFitting", AXIS="issCamera";
    private static final String[] DIR={"Centro","N","E","S","O","NE","SE","SO","NO"};
    private static final String[] ENG={"Center","N","E","S","W","NE","SE","SW","NW"};
    private static final int[] X={0,0,1,0,-1,1,1,-1,-1},Z={0,-1,0,1,0,-1,1,1,-1};

    static void furnish(ServerLevel l,CompoundTag t,BlockPos o){
        int mode=t.getInt(LAYOUT);
        if(mode==0)return;
        // Únicamente en un dormitorio recién entregado. Respeta las cuatro
        // literas, los armarios, las ventanas y las puertas de ambos costados.
        var at=o.offset(3,0,4);
        if(l.isEmptyBlock(at)){
            var state=mode==1?Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING,Direction.NORTH):
                    Blocks.CRAFTING_TABLE.defaultBlockState();
            l.setBlock(at,state,3);
        }
        t.remove(LAYOUT);
    }
    // Las entregas pueden llegar con días de diferencia. Cada sensor guarda la
    // última muestra física de SU módulo, antes de descargar la zona. Reaprovecha
    // la inspección escalonada de Breach, sin tickets ni recorridos extra.
    static void sample(CompoundTag t,int i,BlockPos hole,long time){
        if(!t.contains("issGauges"))t.put("issGauges",new CompoundTag());
        var readings=t.getCompound("issGauges");
        String id=Integer.toString(i);
        if(!readings.contains(id))readings.put(id,new CompoundTag());
        var entry=readings.getCompound(id);
        entry.putLong("at",time);
        if(hole!=null)entry.putLong("leak",hole.asLong());else entry.remove("leak");
    }

    /** La antigüedad del informe corresponde al sensor más antiguo. */
    static boolean record(ServerLevel l,CompoundTag t){
        if(l==null||!t.getBoolean("iss_centro"))return false;
        int n=t.getInt("rooms"),live=0,known=0,good=0;
        long now=l.getServer().overworld().getGameTime(),oldest=now;
        t.remove("issPressureHole");
        for(int i=0;i<n;i++){
            if(OrbitalStation.loaded(l,t,i)){
                sample(t,i,OrbitalStation.breach(l,t,i),now);
                live++;
            }
            var entry=t.getCompound("issGauges").getCompound(Integer.toString(i));
            if(!entry.contains("at"))continue;
            oldest=Math.min(oldest,entry.getLong("at"));known++;
            if(entry.contains("leak")){
                if(!t.contains("issPressureHole"))t.putLong("issPressureHole",entry.getLong("leak"));
            }else if(Breach.pressurized(t,i))good++;
        }
        t.putLong("issPressureTime",oldest);
        t.putInt("issPressureGood",good);
        t.putInt("issPressureKnown",known);
        t.putInt("issPressureRooms",n);
        return live==n;
    }
    static void tick(MinecraftServer server,CompoundTag t,long time){
        // El primer Falcon deja una foto de la plataforma al instalar el
        // núcleo. Si la Tierra se descargó, se espera la siguiente lectura.
        if(!t.contains(PHOTO+0)&&t.contains("home")&&t.getInt("issFE")>=2_000&&time%100==0)
            expose(server.overworld(),t,0);
    }

    // Una copia inalterable por encuadre. Ni la foto ni su consulta solicitan
    // chunks; las zonas sin telemetría permanecen transparentes en el mapa.
    static boolean expose(ServerLevel earth,CompoundTag t,int target){
        if(t.contains(PHOTO+target))return true;
        if(!t.contains("home")||t.getInt("issFE")<2_000)return false;
        var home=BlockPos.of(t.getLong(t.contains("issPhotoOrigin")?"issPhotoOrigin":"home"));
        var image=MapItemSavedData.createFresh(home.getX()+X[target]*128,home.getZ()+Z[target]*128,
                (byte)0,false,false,Level.OVERWORLD);
        int left=image.centerX-64,top=image.centerZ-64;
        if(!earth.hasChunkAt(home.offset(X[target]*128,0,Z[target]*128)))return false;
        int pixels=0;
        var p=new BlockPos.MutableBlockPos();
        for(int u=0;u<128;u+=16)for(int v=0;v<128;v+=16){
            var chunk=earth.getChunkSource().getChunkNow((left+u)>>4,(top+v)>>4);
            if(chunk==null)continue;
            for(int i=u;i<u+16;i++){
                int last=Integer.MIN_VALUE;
                for(int j=v;j<v+16;j++){
                    int x=left+i,z=top+j;
                    int y=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
                    if(y<earth.getMinBuildHeight())continue;
                    p.set(x,y,z);
                    var state=chunk.getBlockState(p);
                    var color=state.getFluidState().isEmpty()?state.getMapColor(earth,p):MapColor.WATER;
                    if(color==MapColor.NONE)color=MapColor.METAL;
                    var light=last==Integer.MIN_VALUE||last==y?MapColor.Brightness.NORMAL:
                            y>last?MapColor.Brightness.HIGH:MapColor.Brightness.LOW;
                    last=y;
                    image.setColor(i,j,color.getPackedId(light));pixels++;
                }
            }
        }
        if(pixels==0)return false;
        int id=earth.getFreeMapId();
        var snapshot=image.locked();
        snapshot.setDirty();
        earth.setMapData(MapItem.makeKey(id),snapshot);
        t.putLong("issPhotoOrigin",home.asLong());
        t.putInt(PHOTO+target,id);
        t.putInt(PHOTO+target+"Pct",100*pixels/(128*128));
        Book.inc(t,"issFE",-2_000);
        return true;
    }
    private static void print(ProjectBoard b,int target){
        boolean en=b.english();
        var inv=b.p.getInventory();
        int slot=-1;
        for(int i=0;i<inv.items.size();i++)if(inv.items.get(i).is(Items.MAP)&&!inv.items.get(i).hasTag()){
            slot=i;break;
        }
        if(!b.p.isCreative()&&slot<0){b.result(en?"Bring an empty map":"Llevá un mapa vacío");return;}
        if(inv.getFreeSlot()<0){b.result(en?"Free an inventory slot":"Hacé lugar en el inventario");return;}
        if(!expose(b.p.server.overworld(),b.t,target)){
            b.result(en?"Need 2 kFE and loaded terrain":"Se necesitan 2 kFE y terreno cargado");return;
        }
        int id=b.t.getInt(PHOTO+target);
        var photo=new ItemStack(Items.FILLED_MAP);
        photo.getOrCreateTag().putInt("map",id);
        photo.setHoverName(Component.literal((en?"ISS · Earth · ":"ISS · Tierra · ")+(en?ENG:DIR)[target]));
        if(!inv.add(photo)){b.result(en?"No space":"Sin espacio");return;}
        if(!b.p.isCreative())inv.removeItem(slot,1);
        inv.setChanged();
        b.result((en?"Earth image · ":"Imagen terrestre · ")+b.t.getInt(PHOTO+target+"Pct")+" %");
    }
    static void camera(ProjectBoard b,ServerLevel orbit){
        var t=b.t;boolean en=b.english();
        if(!t.getBoolean("iss_centro")||!t.contains("home"))return;
        boolean link=b.m.getLevel().dimension()==Orbital.ORBIT||t.getBoolean("signal");
        int views=t.getInt("powerSets")<1?1:OrbitalAnnex.panorama(orbit,t)?9:5;
        int target=Math.floorMod(t.getInt(AXIS),views);
        if(b.action("pan",(en?"Aim · ":"Orientar · ")+(en?ENG:DIR)[target],
                en?"200 FE. Energy unlocks four directions. Five side windows in a pressurized annex add diagonals.":
                "200 FE. Energía habilita cuatro direcciones. Un anexo presurizado con 5 vidrios laterales habilita diagonales.",
                link&&views>1&&t.getInt("issFE")>=200)){
            Book.inc(t,"issFE",-200);
            t.putInt(AXIS,(target+1)%views);
            b.result((en?"Lens · ":"Cámara · ")+(en?ENG:DIR)[(target+1)%views]);
        }
        if(b.action("photo",en?"Print photo":"Imprimir imagen",
                en?"One empty map per copy. The camera only sees loaded terrain. First exposure uses 2 kFE.":
                "Un mapa vacío por copia. Solo se registra el terreno cargado. Cada encuadre nuevo usa 2 kFE.",
                link&&t.getInt("issFE")>0))print(b,target);
    }

    static void show(ProjectBoard b,ServerLevel orbit){
        var t=b.t;boolean en=b.english();
        int n=t.getInt("iss");
        b.line("ISS · "+n+"/7 · "+t.getInt("issFE")/1000+" kFE · "+t.getInt("issO2")+" O₂");
        if(n==0){b.line(en?"Launch the core on a cargo Falcon 9":"Enviá el núcleo con el Falcon 9 de carga");return;}
        boolean link=b.m.getLevel().dimension()==Orbital.ORBIT||t.getBoolean("signal");
        b.line(link?(en?"Live link":"Enlace activo"):(en?"No signal · wait for coverage":"Sin señal · esperá la cobertura"));
        b.line(t.contains(PHOTO+0)?(en?"Home · photo ready":"Base · imagen disponible"):
                (en?"Camera waiting for the launch area":"Cámara en espera de la zona de lanzamiento"));
        camera(b,orbit);
        if(t.getBoolean("iss_reciclaje")&&t.contains("issPressureTime")){
            long age=Math.max(0,(b.time-t.getLong("issPressureTime"))/20);
            int missing=t.getInt("issPressureRooms")-t.getInt("issPressureKnown");
            String status=(en?"Last reading · ":"Última lectura · ")+t.getInt("issPressureGood")+"/"+t.getInt("issPressureKnown");
            b.line(status+(en?" sealed · ":" estancos · ")+age+" s"+(missing>0?" · "+missing+(en?" unknown":" sin datos"):""));
            if(t.contains("issPressureHole"))b.line((en?"Leak · ":"Fuga · ")+BlockPos.of(t.getLong("issPressureHole")).toShortString());
        }
        if(b.action("pressure",en?"Pressure test":"Probar presión",
                en?"Requires recycling and 400 FE. If unloaded, uses the last recorded seal test.":
                "Requiere Reciclaje y 400 FE. Con zonas descargadas verás el último ensayo de sellado.",
                link&&t.getBoolean("iss_reciclaje")&&t.getInt("issFE")>=400)){
            if(record(orbit,t)){
                Book.inc(t,"issFE",-400);
                b.result(en?"Readings updated":"Lectura actualizada");
            }else b.result(en?"Station unloaded · check the log":"ISS descargada · consultá la última lectura");
        }
        int mode=Math.floorMod(t.getInt(LAYOUT),3);
        String[] choices=en?new String[]{"Standard","Barrel","Crafting"}:new String[]{"Estándar","Barril","Mesa"};
        b.line((en?"Next quarters · ":"Próximo hábitat · ")+choices[mode]);
        boolean inbound=t.hasUUID("inboundStation");
        if(b.action("quarters",en?"Choose furniture":"Elegir muebles",
                inbound?(en?"Delivery in transit":"Envío en tránsito"):
                en?"Choose for the next delivery only. Preserves every existing bunk.":
                "Elegí para el próximo envío. Conserva las cuatro literas y los módulos existentes.",link&&!inbound)){
            t.putInt(LAYOUT,(mode+1)%3);
            b.result((en?"Next cabin · ":"Próximo dormitorio · ")+choices[(mode+1)%3]);
        }
        if(n>=7)b.line(en?"Board Dragon to build from orbit":"Viajá en Dragon para ampliar la ISS en órbita");
    }
}
