package ar.orbital;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;

import java.util.UUID;
import java.util.function.Consumer;
import static java.lang.Math.*;

/** Rodaje de Falcon 9 en la partida descartable. El montaje usa el reloj del
 * controlador. En órbita seguimos la carga con los modelos del cliente. */
final class FalconFilm implements Studio.Scene {
    private static final String VEHICLE="falcon_carga", LOAD="pulso_ficticio";
    private static final BlockPos CONTROL=new BlockPos(0,-57,7), BENCH=CONTROL.offset(12,0,2);
    private static final int DECK=CONTROL.getY()+1;
    private static final Plans.Job FALCON=Plans.get("controlador",VEHICLE), CAP=Plans.get("banco","cofia");
    private static final int RAISE=1200, LINE=FALCON.ticks()-RAISE;
    private CompoundTag original, ready, working;
    private PanelScreen panel;
    private final Consumer<RenderLevelStageEvent> orbitalPass=this::orbit;
    private boolean travelling, registered;
    private int lastVent=-1;
    private UUID payloadId;
    private Craft payload;
    private Vec3 anchor;
    private double orbitTime=Double.NaN;

    public String name(){return "falcon";}
    public int seconds(){return 76;}

    public void start(MinecraftServer server,ServerPlayer p){
        var level=server.overworld();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
        Demo.create(server,p,CONTROL);
        // El cartel de misión de la plantilla apunta a la Luna.
        level.removeBlock(CONTROL.offset(2,0,2),false);
        level.removeBlock(CONTROL.offset(14,0,3),false);
        // El puente alto de Starship cruza la trayectoria de la cámara de
        // ascenso. La línea, el erector, las tomas y la red se conservan.
        for(var relative:Frames.shapes.get("portico").keySet())
            if(relative.getY()>0)level.removeBlock(CONTROL.north(7).offset(relative),false);
        p.getAbilities().flying=true;
        p.onUpdateAbilities();
        p.teleportTo(level,.5,260,.5,180,0);

        var bench=(Machine)level.getBlockEntity(BENCH);
        var m=(Machine)level.getBlockEntity(CONTROL);
        m.refresh(p);
        original=m.saveWithoutMetadata().copy();
        stock(bench,CAP,ItemStack.EMPTY);
        run(bench,CAP,p);
        var fairing=bench.store.inventory.extractItem(27,1,false);
        if(!fairing.is(Orbital.item(CAP.id())))throw new IllegalStateException("Falta la cofia en la salida del banco");
        m.recipe=m.vehicle=m.mission="";
        m.status="Insumos listos";
        m.store.fe=FALCON.ticks()*FALCON.cost()+60_000;
        m.store.fluid[1]=m.store.fluid[3]=12_000;
        m.store.fluid[2]=m.store.gas[0]=0;
        stock(m,FALCON,fairing);
        m.refresh(p);
        ready=m.saveWithoutMetadata().copy();
        run(m,FALCON,p);
        m.store.inventory.setStackInSlot(0,new ItemStack(Orbital.item(LOAD)));
        String why=Launch.check(m,p,LOAD);
        if(!why.isEmpty()||!m.vehicle.equals(VEHICLE)||m.store.fe!=60_000)
            throw new IllegalStateException("Prevuelo de Falcon · "+why+" · "+m.status);
        m.sync();
        System.out.println("FALCON FILM READY · cofia, "+FALCON.ticks()+" ticks de línea y prevuelo de "+LOAD);
    }

    private static void stock(Machine m,Plans.Job job,ItemStack fairing){
        var slots=m.store.inventory;
        for(int i=0;i<27;i++)slots.setStackInSlot(i,ItemStack.EMPTY);
        int slot=0;
        for(var part:job.needs().entrySet()){
            int n=part.getValue();
            while(n>0){
                ItemStack stack=part.getKey().equals(CAP.id())?fairing:new ItemStack(Orbital.item(part.getKey()));
                if(slot>=27||stack.isEmpty())throw new IllegalStateException("Insumo de "+job.id()+" · "+part.getKey());
                stack.setCount(min(n,stack.getMaxStackSize()));
                slots.setStackInSlot(slot++,stack);
                n-=stack.getCount();
            }
        }
    }

    private void run(Machine m,Plans.Job job,ServerPlayer p){
        String problem=m.begin(job,p);
        if(!problem.isEmpty())throw new IllegalStateException(job.id()+" · "+problem);
        if(job==FALCON)working=m.saveWithoutMetadata().copy();
        for(int i=0;i<job.ticks()&&m.work>0;i++)
            Machine.tick(m.getLevel(),m.getBlockPos(),m.getBlockState(),m);
        if(m.work>0)throw new IllegalStateException(job.id()+" · "+m.status);
    }

    private void transfer(ServerPlayer p){
        var m=(Machine)p.server.overworld().getBlockEntity(CONTROL);
        Launch.request(m,p,LOAD);
        for(int i=0;i<600&&m.countdown>0;i++)Launch.tick(m);
        if(m.flight!=1)throw new IllegalStateException("Falló el encendido de Falcon · "+m.status);
        // Saltar al hito de entrega. La reserva y el recibo pertenecen al mismo lanzamiento.
        m.flight=1800;
        Launch.tick(m);
        var book=Book.data(m);
        var orbit=p.server.getLevel(Orbital.ORBIT);
        if(!m.state.getBoolean("delivered")||!book.getBoolean(LOAD)||!book.hasUUID("probe_"+LOAD))
            throw new IllegalStateException("Falló la entrega de "+LOAD+" · "+m.status);
        payloadId=book.getUUID("probe_"+LOAD);
        // Filmar la separación por delante del satélite real para que no aparezca
        // dos veces. Los dos puntos están en la misma zona de seguimiento.
        anchor=Vec3.atBottomCenterOf(Book.iss(book)).add(22,23,92);
        System.out.println("FALCON FILM DELIVERY PASSED · "+LOAD+" · "+payloadId);
        m.load(original);
        m.sync();
        p.teleportTo(orbit,anchor.x,anchor.y+56,anchor.z-40,0,0);
    }

    private void console(Studio s,Machine source,double t){
        boolean active=t>=10.5;
        if(panel==null||active&&panel.m.work==0){
            var m=new Machine(CONTROL,source.getBlockState());
            m.load(active?working:ready);
            m.setLevel(s.mc.level);
            var inventory=s.mc.player.getInventory();
            panel=new PanelScreen(new Panel(1,inventory,m),inventory,m.getDisplayName());
            panel.init(s.mc,s.mc.getWindow().getGuiScaledWidth(),s.mc.getWindow().getGuiScaledHeight());
            panel.selectTab(0);
            panel.index=panel.rows().indexOf(VEHICLE);
            if(panel.index<0)throw new IllegalStateException("El menú no ofrece Falcon de carga");
        }
        if(active){
            panel.m.progress=source.progress;
            panel.m.store.fe=working.getInt("fe")-source.progress*FALCON.cost();
        }
        s.panel(panel);
    }

    // El último minuto corresponde al traslado, giro y asiento del erector.
    // Antes de ese minuto, Portico.Falcon.line mide las uniones sobre LINE.
    private static int assembly(double t){
        if(t<10.5)return 0;
        if(t<30){
            double u=t<12?.04*(t-10.5)/1.5:
                     t<17?.04+.24*(t-12)/5:
                     t<23?.28+.30*(t-17)/6:
                     t<26?.58+.13*(t-23)/3:
                     t<28?.71+.15*(t-26)/2:.86+.14*(t-28)/2;
            return (int)round(LINE*u);
        }
        double u=t<33?.32*(t-30)/3:t<38?.32+.58*(t-33)/5:.9+.1*(t-38);
        return LINE+(int)round(RAISE*Hull.clip(u));
    }

    private static double animate(Machine m,Machine bench,double t,float partial){
        bench.recipe=CAP.id();
        bench.live=t>=4&&t<8;
        bench.work=bench.live?CAP.ticks():0;
        bench.progress=(int)(bench.work*(t-4)/4);
        bench.receivedAt=bench.getLevel().getGameTime()+1;
        m.live=false;
        m.paused=false;
        m.receivedAt=m.getLevel().getGameTime();
        m.recipe=VEHICLE;
        m.vehicle=t>=39?VEHICLE:"";
        m.mission=LOAD;
        m.work=t<39?FALCON.ticks():0;
        m.progress=t<39?assembly(t):0;
        m.countdown=t<39||t>=45?0:(int)ceil(t<42?600-180*(t-39):20*(45-t));
        m.flight=t<45?0:max(1,(int)round(1+20*(t-45)-partial));
        return Launch.rise(m.flight)+partial*(Launch.rise(m.flight+1)-Launch.rise(m.flight));
    }

    // X y Z absolutos. Las dos alturas se miden sobre los apoyos de los motores.
    private static void view(Studio s,double x,double y,double z,double tx,double ty,double tz){
        s.view(x,DECK+y,z,tx,DECK+ty,tz);
    }

    public boolean shot(Studio s,double t,float partial){
        if(t>=56){
            if(!travelling){
                travelling=true;
                panel=null;
                s.command(this::transfer);
                return false;
            }
            if(s.mc.level.dimension()!=Orbital.ORBIT)return false;
            if(t>=71){
                // El último plano sigue a la entidad entregada por Worlds.deliver.
                // Sólo fijamos su reloj de apertura en la copia del cliente.
                if(registered){
                    MinecraftForge.EVENT_BUS.unregister(orbitalPass);
                    registered=false;
                }
                if(payload==null){
                    var probes=s.mc.level.getEntitiesOfClass(Craft.class,new AABB(anchor,anchor).inflate(120),
                        c->c.getUUID().equals(payloadId)&&c.type().equals("orb_"+LOAD));
                    if(probes.isEmpty())return false;
                    payload=probes.get(0);
                    System.out.println("FALCON FILM PROBE TRACKED · "+payload.getUUID());
                }
                s.cut(71);
                var pos=payload.position();
                double u=Hull.ease((t-71)/5);
                payload.getEntityData().set(Craft.TIME,(int)round(160*deployment(t)));
                s.view(pos.x-2.2+4.4*u,pos.y+5.21-.69*u,pos.z-7.8-.55*u,pos.x-.29,pos.y+1.27,pos.z);
                return true;
            }
            if(!registered){
                MinecraftForge.EVENT_BUS.addListener(orbitalPass);
                registered=true;
            }
            orbitTime=t;
            track(s,t);
            return true;
        }
        if(s.mc.level.dimension()!=Level.OVERWORLD
            ||!(s.mc.level.getBlockEntity(CONTROL) instanceof Machine m)
            ||!(s.mc.level.getBlockEntity(BENCH) instanceof Machine bench)
            ||!s.mc.level.hasChunkAt(CONTROL.south(37)))return false;
        double rise=animate(m,bench,t,partial);
        if(t<4){
            s.cut(0);
            double u=Hull.ease(t/4);
            view(s,17.6-3.5*u,15.5-6.3*u,39.5-4.5*u,.5,3.6,20.3+1.4*u);
        }else if(t<8){
            s.cut(4);
            double u=Hull.ease((t-4)/4);
            view(s,13.9-2.5*u,1.57-.5*u,12.45-.87*u,12.5,.46,8.57);
        }else if(t<12){
            s.cut(8);
            view(s,1.4,1.36,10.7,.5,.12,7.45);
            console(s,m,t);
        }else if(t<17){
            s.cut(12);
            double u=Hull.ease((t-12)/5);
            view(s,9.1+.8*u,7.6-2.6*u,10.1+8*u,.5,3.55,16.4+1.15*u);
        }else if(t<23){
            // Cada pasada recorre 360 grados. En la segunda miramos desde
            // el lado opuesto para ver el retorno del cabezal bajo el tubo.
            int joint=(int)((t-17)/2);
            s.cut(17+2*joint);
            double u=(t-17)/2-joint,z=14.5+2.5*joint;
            if(joint==0)view(s,5.5-.7*u,5.1+1.65*u,z-1.5+1.12*u,.86,3.94,z);
            if(joint==1)view(s,-4.8+.7*u,3.5-.83*u,z+.57-1.32*u,.08,3.49,z);
            if(joint==2)view(s,5.5+2.1*u,7.15-.78*u,z+.27+2.4*u,.5,3.7,z+1.75*u);
        }else if(t<26){
            s.cut(23);
            double u=Hull.ease((t-23)/3);
            view(s,8.15-1.1*u,5.1-.94*u,26.9-3.5*u,.5,3.48,23.75-.93*u);
        }else if(t<30){
            s.cut(26);
            double u=Hull.ease((t-26)/4);
            view(s,4.6-3.8*u,7.4-2*u,34.2-.6*u,.5,3.55,27.8-.8*u);
        }else if(t<33){
            s.cut(30);
            double u=(t-30)/3,z=20.5-11.5*Hull.ease(u);
            // Subir sobre la parábola al llegar a la base. Desde el lateral
            // bajo el plato ocultaría la unión del carro y el mástil.
            view(s,14.8-3*u,9.5+7*u,z+3.3-3*u,.5,3.15,z);
        }else if(t<39){
            s.cut(33);
            double u=Hull.ease((t-33)/5),down=Hull.ease(t-38);
            double a=.5*PI*(1-u);
            view(s,18.6-3.5*u,18.8-12*u,-5.3-12.9*u,.5,3.55-2.79*u+8.5*cos(a)-.76*down,.5+8.5*sin(a));
        }else if(t<42){
            s.cut(39);
            double u=Hull.ease((t-39)/3);
            view(s,-13.4+4*u,13.2-4.2*u,21.7-.4*u,.5,8.3,1.2);
        }else if(t<45){
            s.cut(42);
            double u=Hull.ease((t-42)/3);
            view(s,-5.6+1.1*u,1.7-.83*u,-6.9+.73*u,.5,1.72,.5);
            int second=(int)t;
            if(second!=lastVent){
                lastVent=second;
                for(int side:new int[]{-1,1})for(int i=0;i<18;i++)
                    s.mc.level.addParticle(ParticleTypes.CLOUD,true,.5+side*3,DECK-.25,.5,
                        .096*side+.04*cos(i),.025+.02*sin(i*6),.083*sin(i));
            }
        }else if(t<48){
            s.cut(45);
            double u=(t-45)/3;
            view(s,7.47+1.2*u,1.25+1.74*u,-5.83-2.13*u,.5,1.65,.5);
        }else if(t<52){
            s.cut(48);
            double u=(t-48)/4;
            view(s,-8.4+3.8*u,3.12+.46*rise,-24.6-3.5*u,.5,8.15+.79*rise,.5);
        }else{
            s.cut(52);
            double u=(t-52)/4;
            view(s,17.9-4.4*u,rise+5.4-14*u,-24.2-3*u,.5,rise+4.25,.5);
        }
        return true;
    }

    // La base del módulo es el origen de la cámara de seguimiento.
    // La Tierra de SpaceSky está en la dirección (-0.41, -0.41, 0.89).
    private static double deployment(double t){return Hull.clip((t-68.5)/5.7);}
    private void track(Studio s,double t){
        double x=anchor.x,y=anchor.y,z=anchor.z;
        if(t<61){
            s.cut(56);
            double u=Hull.ease((t-56)/5);
            s.view(x-2.7+5.4*u,y+1.8,z-22+3*u,x+3.04+1.47*u,y-4.25+1.9*u,z);
        }else if(t<66){
            s.cut(61);
            double u=Hull.ease((t-61)/5);
            s.view(x-2.8+4.9*u,y+2.65,z-10-2.6*u,x+.3+u,y-.21,z);
        }else{
            s.cut(66);
            double u=Hull.ease((t-66)/5);
            s.view(x+3.5-4.1*u,y+2.24-.7*u,z-8.6-.54*u,x+1.44-.8*u,y-.15+.51*u,z);
        }
    }

    private static void roll(Hull h,double angle){
        h.pose.mulPose(Axis.ZP.rotationDegrees((float)angle));
    }

    private void orbit(RenderLevelStageEvent event){
        if(Double.isNaN(orbitTime)||event.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        double t=orbitTime;
        // Sólo este fotograma. En la siguiente escena el observador ya no dirige el vuelo.
        orbitTime=Double.NaN;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.level.dimension()!=Orbital.ORBIT)return;
        var eye=event.getCamera().getPosition();
        var pose=event.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        var h=new Hull(pose,buffers,LightTexture.pack(13,15));
        double free=max(t-57.5,0),gap=.72*free+.26*free*free;
        double opening=max(t-62,0),eject=max(t-67,0),retreat=.82*eject+.18*eject*eject;
        double bank=31+39*Hull.ease((t-56)/9);
        h.at(anchor.x-eye.x,anchor.y-eye.y,anchor.z-eye.z);
        roll(h,bank);
        if(t<66){
            h.at(.11*free*free,-3-gap,.045*free*free);
            roll(h,-27*Hull.ease((free-.5)/5));
            h.at(0,-11,0);
            Portico.falconBooster(h);
            h.back();h.back();
        }
        h.at(0,-3-retreat,0);
        FalconHull.upper(h,gap>0);
        h.back();
        if(t<67)for(int side:new int[]{-1,1}){
            double spread=1.14*opening+.25*opening*opening;
            h.at(side*spread,-.35*opening*opening,side*.15*opening);
            roll(h,-side*21*opening);
            FalconHull.fairing(h,side);
            h.back();
        }
        h.at(0,0,0);
        roll(h,-bank*Hull.ease(eject/4));
        // La luz de la etapa se pierde al alejarse. Al cambiar a la entidad
        // del juego ya se ve sólo la iluminación de la dimensión.
        int light=LightTexture.pack((int)round(13*(1-Hull.ease(eject/4))),15);
        OrbitalPayload.draw(new Hull(pose,buffers,light),LOAD,deployment(t));
        h.back();
        buffers.endBatch(RenderType.entityCutoutNoCull(Hull.TEXTURE));
        // Una sola campana en vacío. Se reutiliza la geometría de la llama de Falcon.
        double power=Hull.ease((t-59.3)/1.1)-Hull.ease((t-64.7)/1.2);
        if(power>.001){
            h.at(0,-3.16,0);
            var flame=new Plume(pose,buffers,t*20,true);
            double length=min(gap*.75,5.8)*power;
            for(int layer=0;layer<3;layer++)for(int j=0;j<16;j++)for(int n=0;n<10;n++){
                double len=length*(layer==0?.75:1);
                flame.ring(0,0,0,layer,j,n,len,power);
                flame.ring(0,0,0,layer,j,n+1,len,power);
                flame.ring(0,0,0,layer,j+1,n+1,len,power);
                flame.ring(0,0,0,layer,j+1,n,len,power);
            }
            buffers.endBatch(RenderType.entityTranslucent(Hull.TEXTURE));
            h.back();
        }
        h.back();
    }
}
