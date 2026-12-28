package ar.orbital;

import java.util.List;
import java.util.function.Consumer;
import mekanism.common.registries.MekanismBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static java.lang.Math.*;

/**
 * Una noche al este de M-01. Se graba solo bajo petición en un mundo efímero.
 * El reloj de misión se avanza en cortes de montaje. El saldo, el cable, las
 * luces y el movimiento del R-01 son los del servidor, no lecturas dibujadas.
 */
final class DawnFilm implements Studio.Scene {
    private static final int GAP=61, EAST=64;
    private final CompoundTag colony=new CompoundTag();
    private String team,low,restored,lowNetwork,highNetwork;
    private int capacity;
    private BlockPos base,farm,control,gap,post;
    private long start;
    private int night,action,elapsed=-1,id=-1,waitFrames,pass=-1;
    private PanelScreen panel;
    private Craft rover;
    private ListTag inventory;
    private int selected;
    private record Pose(Vec3 pos,float yaw){}
    private final Pose[] path=new Pose[185];

    public String name(){return "amanecer";}
    public int seconds(){return 48;}

    private static void require(boolean ok,String why){
        if(!ok)throw new IllegalStateException("AMANECER · "+why);
    }
    private static double soft(double t){t=max(0,min(1,t));return t*t*(3-2*t);}
    private static Vec3 foot(BlockPos p){return Vec3.atBottomCenterOf(p);}
    private static void view(Studio s,Vec3 o,double x,double y,double z,double tx,double ty,double tz){
        s.view(o.x+x,o.y+y,o.z+z,o.x+tx,o.y+ty,o.z+tz);
    }
    private static void arrange(Entity e,Vec3 v,float yaw,float pitch){
        e.setPos(v);
        e.xo=e.xOld=v.x;e.yo=e.yOld=v.y;e.zo=e.zOld=v.z;
        e.setXRot(pitch);e.xRotO=pitch;e.setYRot(yaw);e.yRotO=yaw;
    }
    private static void go(ServerPlayer p,ServerLevel moon,BlockPos where,float yaw){
        var u=foot(where);
        p.teleportTo(moon,u.x,u.y+.01,u.z,yaw,0);
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
    }

    // Elegir relieve de cráter real sin abrir los chunks de todas las candidatas.
    private static BlockPos location(ServerLevel l){
        long seed=Moon.salt(l.getChunkSource().randomState());
        int best=Integer.MIN_VALUE;
        BlockPos choice=null;
        for(int lane=2;lane<=10;lane++)for(int z=-225;z<=225;z+=10){
            int x=lane*2048,h=Moon.height(x,z,seed),end=Moon.height(x+64,z,seed);
            int floor=Moon.height(x+34,z-14,seed);
            int score=3*min(14,h-floor)-3*abs(end-h);
            for(int i=0;i<=64;i+=8){
                int y=Moon.height(x+i,z+4,seed);
                score-=abs(y-h);
                score-=2*max(0,Moon.height(x+i,z-2,seed)-h);
            }
            for(int j=-8;j>=-24;j-=8)score-=2*abs(Moon.height(x,z+j,seed)-h);
            // Mantener libre la visual hacia el limbo inferior de la Tierra, también
            // en el plano rasante del cierre. El disco está al noroeste del módulo.
            int hidden=0;
            for(int d=12;d<=162;d+=4)for(int dx:new int[]{-5,1,7}){
                int ridge=Moon.height(x+12+dx-(int)round(d*.35),z-4-d,seed);
                hidden=max(hidden,ridge-h-(int)(d*.032));
            }
            score-=18*hidden;
            if(score>best){choice=new BlockPos(x,h,z);best=score;}
        }
        return choice;
    }

    // Explanar sólo los cimientos, la rodada y el acceso al poste. Se deja
    // intacto el interior del cráter sobre el que cruza el tendido.
    private void prepare(ServerLevel l){
        var soil=Orbital.block("lunar_regolith").defaultBlockState();
        for(int x=-6;x<=EAST+5;x++)for(int z=-20;z<=15;z++){
            boolean track=x>=4&&z>=1&&z<=10;
            boolean pad=x<=8||x>=56&&z>=-6||x<=15&&z>=-10;
            boolean trench=x>=4&&x<=EAST&&z>=-3&&z<=-1;
            if(!track&&!pad&&!trench)continue;
            BlockPos q=base.offset(x,0,z);
            int surface=Habitat.surface(l,q.getX(),q.getZ()).getY();
            int trim=min(surface,q.getY());
            for(int y=q.getY();y<surface;y++)l.setBlock(q.atY(y),Blocks.AIR.defaultBlockState(),2);
            for(int y=trim;y<q.getY();y++)l.setBlock(q.atY(y),soil,2);
            l.setBlock(q.below(),soil,2);
        }
    }
    private void cableway(ServerLevel moon){
        var root=base.offset(4,1,-2);
        post=base.offset(EAST,1,-2);
        gap=base.offset(GAP,0,-2);
        var wire=MekanismBlocks.BASIC_UNIVERSAL_CABLE.getBlock().defaultBlockState();
        for(int x=4;x<=EAST;x++){
            var v=base.offset(x,0,-2);
            for(var side:List.of(v.north(),v.south()))
                moon.setBlock(side,Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState(),3);
            if(x!=GAP)moon.setBlock(v,wire,3);
        }
        Habitat.place(moon,root,"banco_energia",team);
        Habitat.place(moon,post,"banco_energia",team);
        for(Direction d:Direction.Plane.HORIZONTAL)Habitat.place(moon,post.relative(d),"ala_solar",team);
    }

    public void start(MinecraftServer server,ServerPlayer p){
        require(server.isSameThread()&&server.isSingleplayer()&&server.getPlayerCount()==1&&p.isCreative(),"sesión de estudio");
        var l=server.getLevel(Orbital.MOON);
        require(l!=null,"falta la Luna");
        team="studio-dawn-"+p.getUUID();
        night=BoosterConfig.nightTicks();
        start=2L*night-2400;
        base=location(l);farm=base.north(14);
        go(p,l,base.south(7).above(16),180);
        p.getAbilities().flying=true;p.onUpdateAbilities();
        selected=p.getInventory().selected;inventory=p.getInventory().save(new ListTag());
        p.getInventory().clearContent();p.getInventory().selected=0;
        for(String k:Plans.suits){
            var piece=(Gear)Orbital.item(k);
            var stack=new ItemStack(piece);
            if(piece.getEquipmentSlot()==EquipmentSlot.CHEST){
                var air=stack.getOrCreateTag();air.putInt("o2",1100);air.putInt("fe",22600);
                air.putInt("filter",1700);air.putBoolean("used",true);
            }
            p.setItemSlot(piece.getEquipmentSlot(),stack);
        }
        prepare(l);
        colony.putLong("site",base.south(12).asLong());
        for(String name:List.of("m01","nodo_lunar","huerta"))
            require(Habitat.addLunar(l,colony,name,team),name+" en "+colony.getString("obstruction"));
        control=Habitat.control(colony);
        cableway(l);
        colony.putBoolean("permanent",true);
        colony.putInt("baseFE",304000);colony.putInt("growth",180);colony.putInt("trays",8);
        colony.putInt("co2",240);
        require(LunarGrid.tick(l,colony,team,start)==0,"energía sin conexión");
        progress(p,0);
        var f=LunarNight.forecast(colony,start);
        require(f.first()==1&&f.seconds()==75&&f.dawn()==120&&f.energyLeft()==-180000,"saldo de arranque "+f);
        low=LunarReport.snapshot(colony,f).encode();
        capacity=LunarNight.capacity(colony);
        lowNetwork=Worlds.readings(colony,"baseFE","baseO2","filters","water","trays","growth","test");
        p.getAbilities().flying=false;p.onUpdateAbilities();
        go(p,l,base.offset(10,0,5),-90);
        rover=Craft.spawn(l,team,"r01",p.blockPosition());rover.canUpdate(false);rover.setYRot(-90);id=rover.getId();
        require(p.startRiding(rover,true),"asiento del R-01");
        System.out.println("AMANECER · base "+base+" · puesto "+post+" · corte previsto "+f.seconds()+" s · alba "+f.dawn()+" s");
    }

    // La colonia privada impide que el tiempo de codificación de vídeo altere
    // el balance. Los controladores físicos leen la última muestra confirmada.
    private void progress(ServerPlayer p,int second){
        while(elapsed<second){
            long time=start+20L*++elapsed;
            LunarNight.step(colony,time,night,LunarGrid.feed(colony,time),1,true);
            require(LunarNight.habitable(colony,time,true),"soporte vital "+elapsed);
            Book.inc(colony,"baseO2",-1);Book.inc(colony,"filters",-1);Book.inc(colony,"co2",1);
        }
        var snapshot=colony.copy();snapshot.putBoolean("camp",false);
        Book.get(p.server).teams.put(team,snapshot);
        if(p.level().getBlockEntity(farm.offset(-1,0,-1)) instanceof Machine m)
            WorkshopEffects.facility(m,p.level().getGameTime());
        else throw new IllegalStateException("Control de cultivos ausente");
    }
    private void drive(ServerPlayer p){
        path[0]=new Pose(rover.position(),-90);
        for(int i=1;i<path.length;i++){
            double a=i/(double)(path.length-1);
            p.zza=(float)(.85*soft(i/12d)*soft((path.length-i)/14d));
            p.setYRot((float)(-90+11*sin(2*PI*a)));
            rover.tick();rover.positionRider(p);
            path[i]=new Pose(rover.position(),rover.getYRot());
        }
        p.zza=0;
        double d=rover.getX()-path[0].pos.x;
        require(d>46&&d<54&&rover.battery()<100000,"recorrido del R-01 "+d);
        System.out.println("AMANECER · R-01 "+d+" m · "+rover.battery()+" FE");
    }
    private void park(ServerPlayer p){
        p.stopRiding();
        go(p,p.serverLevel(),base.offset(GAP,0,0),180);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(MekanismBlocks.BASIC_UNIVERSAL_CABLE.getBlock()));
        progress(p,45);
        require(colony.getInt("nightMode")==1&&!colony.getBoolean("huertaLit"),"reserva de emergencia");
    }
    private void repair(ServerPlayer p){
        var l=p.serverLevel();
        progress(p,54);
        require(l.isEmptyBlock(gap),"poste ya conectado");
        var hit=new BlockHitResult(Vec3.atCenterOf(gap).subtract(0,.5,0),Direction.UP,gap.below(),false);
        p.setGameMode(GameType.SURVIVAL);
        try{
            var result=p.getMainHandItem().useOn(new UseOnContext(p,InteractionHand.MAIN_HAND,hit));
            require(result.consumesAction()&&p.getMainHandItem().isEmpty(),"colocación del cable "+result);
            p.swing(InteractionHand.MAIN_HAND,true);
        }finally{p.setGameMode(GameType.CREATIVE);}
        long time=start+20*55;
        int supply=LunarGrid.tick(l,colony,team,time);
        require(supply==200&&LunarGrid.online(colony).contains(post),"servicio solar "+supply+" "+colony.getString("gridFault"));
        int stock=colony.getInt("baseFE");
        progress(p,55);
        var f=LunarNight.forecast(colony,time);
        require(colony.getBoolean("huertaLit")&&stock==colony.getInt("baseFE")&&f.first()==0,"recuperación "+f);
        restored=LunarReport.snapshot(colony,f).encode();
        highNetwork=Worlds.readings(colony,"baseFE","baseO2","filters","water","trays","growth","test");
        System.out.println("AMANECER · cable consumido · depósito "+stock+" FE · entrada "+supply+" FE/t · pronóstico "+f);
    }
    private void finish(ServerPlayer p){
        int previous=colony.getInt("baseFE");
        progress(p,126);
        require(colony.getInt("baseFE")>previous&&colony.getBoolean("huertaLit"),"recarga al amanecer");
        System.out.println("ORBITAL DAWN PASSED risk=75 dawn=120 rover=true wire=1 supply=200 restored=8 FE="+colony.getInt("baseFE"));
        p.getInventory().load(inventory);p.getInventory().selected=selected;
    }

    private boolean cue(Studio s,int stamp,Consumer<ServerPlayer> operation){
        if(action>=stamp)return false;
        action=stamp;s.command(operation);return true;
    }
    private int lamps(Studio s){
        int n=0;
        for(int side:new int[]{-1,1})for(int z:new int[]{-2,0,1,2}){
            var state=s.mc.level.getBlockState(farm.offset(side,0,z));
            if(state.getBlock() instanceof GreenhouseLights&&state.getValue(BlockStateProperties.LIT))n++;
        }
        return n;
    }
    private boolean ready(Studio s){
        var level=s.mc.level;
        if(!(level.getBlockEntity(control) instanceof Machine)||!level.hasChunkAt(post))return false;
        if(lamps(s)!=8)return false;
        view(s,foot(base),29,90,11,30,0,-8);
        if(++waitFrames>150)return true;
        if(waitFrames<36)return false;
        for(int x=-1;x<6;x++)for(int z=-2;z<=1;z++){
            if(!s.mc.levelRenderer.isChunkCompiled(base.offset(x*16,-1,z*16)))return false;
        }
        return true;
    }
    private void report(Studio s,boolean live,int page){
        if(panel==null){
            var m=(Machine)s.mc.level.getBlockEntity(control);var inv=s.mc.player.getInventory();
            panel=new PanelScreen(new Panel(1,inv,m),inv,m.getDisplayName());
            panel.init(s.mc,s.mc.getWindow().getGuiScaledWidth(),s.mc.getWindow().getGuiScaledHeight());
        }
        if(pass!=page){
            pass=page;
            panel.projects.preview("night",live?restored:low,live?"La huerta recuperó la luz del puesto este.":"Sin el puesto este no alcanza para toda la noche.");
            LunarForecastView.page(panel,page);
        }
        panel.m.state.putInt("baseCapacity",capacity);
        panel.m.display=new String[]{"","","",live?highNetwork:lowNetwork};
        s.panel(panel);
    }

    private boolean road(Studio s,double u){
        if(!(s.mc.level.getEntity(id) instanceof Craft car)||s.mc.player.getVehicle()!=car)return false;
        double q=u*(path.length-1);
        int i=(int)q;
        Pose a=path[i],b=path[min(path.length-1,i+1)];
        Vec3 v=a.pos.lerp(b.pos,q-i);
        float yaw=(float)(a.yaw+(b.yaw-a.yaw)*(q-i));
        arrange(car,v,yaw,0);car.tickCount=10+i;
        double angle=toRadians(yaw);
        var player=s.mc.player;
        arrange(player,v.add(-.38*cos(angle),.82,-.38*sin(angle)),yaw,4);
        player.yHeadRot=player.yHeadRotO=yaw;
        RoverTracks.sample(car);
        if(u<.38){
            double f=u/.38;
            view(s,v,-7.3+1.6*f,3.2+3*f,2.1-1.5*f,1.2,1.03,-.9);
            return s.cut(13);
        }else if(u<.74){
            double f=(u-.38)/.36;
            view(s,v,6.3-3.8*f,17+6*f,2.8-3*f,1,0,-4);
            return s.cut(17);
        }else{
            double f=soft((u-.74)/.26);
            view(s,v,-5.2,3.08+1.3*f,1.34+.45*f,2.6,1.28,-1.8-1.65*f);
            return s.cut(20);
        }
    }

    public boolean shot(Studio s,double time,float partial){
        if(s.mc.level.dimension()!=Orbital.MOON)return false;
        if(time>=13&&cue(s,13,this::drive)||time>=23&&cue(s,23,this::park)
                ||time>=29&&cue(s,29,this::repair)||time>=44&&cue(s,44,this::finish))return false;
        long clock=start+round(20*(time<13?time:time<23?13+3.2*(time-13):time<29?45+1.5*(time-23):
                                        time<40?55+time-29:66+60*soft((time-40)/5)));
        s.mc.level.setGameTime(clock);
        s.mc.gameRenderer.lightTexture().tick();
        s.mc.gameRenderer.lightTexture().updateLightTexture(0);
        if(time==0&&!ready(s))return false;
        if(time<6){
            double u=soft(time/6);
            view(s,foot(farm),17-8.5*u,8-5.6*u,15-8*u,-1,1.5,-1);
            return s.cut(0);
        }
        if(time<13){
            double u=(time-6)/7;
            view(s,foot(control),1.04-.51*u,1.03-.22*u,2.15-.46*u,0,.62,.04);
            report(s,false,0);
            return s.cut(6);
        }
        if(time<23)return road(s,(time-13)/10);
        if(time<26){
            if(lamps(s)!=0)return false;
            double u=(time-23)/3;
            view(s,foot(farm),-.15+.28*u,1.28-.21*u,2.65-.7*u,.58,.72,-.62);
            return s.cut(23);
        }
        if(time<32){
            if(s.mc.player.isPassenger())return false;
            var player=s.mc.player;
            arrange(player,foot(gap.south(2)),180,28);
            player.yHeadRot=player.yHeadRotO=180;
            double u=soft((time-26)/6);
            if(time<29){
                view(s,foot(gap),-3.1+.99*u,2.89-.41*u,2.46-.56*u,.32,.72,.74);
                return s.cut(26);
            }
            if(!s.mc.level.getBlockState(gap).is(MekanismBlocks.BASIC_UNIVERSAL_CABLE.getBlock()))return false;
            if(time==29)player.swing(InteractionHand.MAIN_HAND);
            view(s,foot(gap),-2.55-3.2*(u-.5),2.62+3.2*(u-.5),1.95+4.8*(u-.5),.68+2.1*(u-.5),.74,.28);
            return s.cut(29);
        }
        if(time<35){
            double u=(time-32)/3;
            view(s,foot(post),1.6+1.8*u,1.8-.87*u,4.15-1.37*u,0,.73,0);
            return s.cut(32);
        }
        if(time<40){
            double u=(time-35)/5;
            view(s,foot(control),.54+.51*u,.81+.13*u,1.84+.4*u,0,.62,.04);
            report(s,true,2);
            return s.cut(35);
        }
        if(lamps(s)!=8)return false;
        if(time<44){
            double u=soft((time-40)/4);
            view(s,foot(farm),-.15+.28*u,1.28-.21*u,2.65-1.91*u,.58,.72,-.62);
            return s.cut(40);
        }
        double u=soft((time-44)/4);
        view(s,foot(farm),8.5+6*u,1.86+1.35*u,7+6.2*u,-1.7,1.85,-2);
        return s.cut(44);
    }
}
