package ar.orbital;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import mekanism.api.RelativeSide;
import mekanism.api.text.TextComponentUtil;
import mekanism.client.SpecialColors;
import mekanism.client.gui.GuiUtils;
import mekanism.client.gui.element.GuiInnerScreen;
import mekanism.client.gui.element.GuiInsetElement;
import mekanism.client.gui.element.button.BasicColorButton;
import mekanism.client.gui.element.button.MekanismImageButton;
import mekanism.client.gui.element.window.GuiWindow;
import mekanism.client.render.MekanismRenderer;
import mekanism.common.MekanismLang;
import mekanism.common.inventory.container.SelectedWindowData.WindowType;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.TileEntityBoundingBlock;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.text.BooleanStateDisplay.OnOff;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** GuiSideConfiguration requiere TileEntityMekanism. Esta ventana usa los mismos controles
 * y posiciones, con permisos de SideConfig y mensajes del menú de Orbital. */
final class SideView {
    private static final ResourceLocation GEAR=MekanismUtils.getResource(MekanismUtils.ResourceType.GUI,"configuration.png");
    private static final TransmissionType[] CHANNELS={TransmissionType.ITEM,TransmissionType.FLUID,TransmissionType.GAS,TransmissionType.ENERGY};
    private static final String[] LINKS={"Transportador logístico","Tubería mecánica","Tubo presurizado","Cable universal"};
    private static final DataType[] TYPES={DataType.NONE,DataType.INPUT,DataType.OUTPUT,DataType.INPUT_OUTPUT};
    private record Face(RelativeSide side,String name,int x,int y) {
        Direction direction(Machine m){
            var state=m.getBlockState();
            return side.getDirection(state.hasProperty(Orient.FACE)?state.getValue(Orient.FACE):Direction.SOUTH);
        }
    }
    private static final Face[] FACES={
        new Face(RelativeSide.TOP,"Arriba",68,46),
        new Face(RelativeSide.LEFT,"Izquierda",45,69),
        new Face(RelativeSide.FRONT,"Frente",68,69),
        new Face(RelativeSide.RIGHT,"Derecha",91,69),
        new Face(RelativeSide.BACK,"Atrás",45,92),
        new Face(RelativeSide.BOTTOM,"Abajo",68,92)
    };
    private boolean inside;
    boolean open;
    private Popup window;
    boolean inside(){return inside;}
    int x(){return window.getRelativeX();}
    int y(){return window.getRelativeY();}
    void init(PanelScreen p){
        // La parábola tiene tomas fijas y los puertos se administran desde el núcleo.
        if(!SideConfig.supported(p.m,SideConfig.ITEM))return;
        inside=p.getLeft()<26;
        if(inside){
            p.sideWidget(new MekanismImageButton(p,109,5,16,GEAR,()->toggle(p),
                (btn,g,x,y)->btn.displayTooltips(g,x,y,hint(p))));
        }else{
            p.sideWidget(new GuiInsetElement<Void>(GEAR,p,null,-26,6,26,18,true){
                @Override protected void colorTab(GuiGraphics g){MekanismRenderer.color(g,SpecialColors.TAB_CONFIGURATION);}
                @Override public void onClick(double x,double y,int button){if(button==0)toggle(p);}
                @Override public void renderToolTip(GuiGraphics g,int x,int y){displayTooltips(g,x,y,hint(p));}
            });
        }
    }
    private Component hint(PanelScreen p){
        if(open)return Component.literal("Cerrar configuración lateral");
        if(p.remote)return Component.literal("Volvé al panel local para configurar sus caras.");
        if(!p.getMenu().getCarried().isEmpty())return Component.literal("Guardá primero la pila del cursor.");
        return MekanismLang.SIDE_CONFIG.translate();
    }
    void close(){if(window!=null)window.close();}
    private void toggle(PanelScreen p){
        if(open){close();return;}
        open(p,SideConfig.ITEM);
    }
    void open(PanelScreen p,int channel){
        if(!p.getMenu().getCarried().isEmpty()||p.remote||!SideConfig.supported(p.m,channel))return;
        if(window!=null){window.select(channel);return;}
        p.upgrades.close();
        p.closePlans();
        window=new Popup(p,channel);
        open=true;
        p.addWindow(window);
    }
    private final class Popup extends GuiWindow {
        private final PanelScreen panel;
        private final GuiInsetElement<?>[] tabs=new GuiInsetElement<?>[CHANNELS.length];
        private final MekanismImageButton eject;
        private final ItemStack[] neighbors=new ItemStack[FACES.length];
        private final String[] ports=new String[FACES.length];
        private long lastScan=Long.MIN_VALUE;
        private int channel;

        Popup(PanelScreen p,int initialChannel){
            super(p,(p.getWidth()-156)/2,15,156,135,WindowType.SIDE_CONFIG);
            panel=p;
            interactionStrategy=InteractionStrategy.ALL;
            // El límite de GuiWindow no incluye las pestañas a la izquierda.
            if(getX()<26)move(26-getX(),0);
            Arrays.fill(neighbors,ItemStack.EMPTY);
            Arrays.fill(ports,"");
            int x=relativeX,y=relativeY;
            addChild(new GuiInnerScreen(p,x+41,y+25,74,12,()->List.of(canEject()?
                MekanismLang.EJECT.translate(OnOff.of(p.m.store.eject)):Component.literal("Sin expulsión")))
                .tooltip(()->canEject()?List.of(MekanismLang.AUTO_EJECT.translate(),Component.literal("Usa las caras con salida de objetos.")):
                    List.of(MekanismLang.CANT_EJECT_TOOLTIP.translate())));
            int row=0;
            for(int id=0;id<CHANNELS.length;id++)if(SideConfig.supported(p.m,id))addTab(id,row++);
            eject=addChild(new MekanismImageButton(p,x+136,y+6,14,getButtonLocation("auto_eject"),
                ()->{if(canEject())p.send("ejectItems");},getOnHover(MekanismLang.AUTO_EJECT)));
            addChild(new MekanismImageButton(p,x+136,y+95,14,getButtonLocation("clear_sides"),this::clear,
                (btn,g,mx,my)->btn.displayTooltips(g,mx,my,MekanismLang.SIDE_CONFIG_CLEAR.translate(),
                    Component.literal("Aislar las seis caras del canal actual."))));
            addChild(new MekanismImageButton(p,x+136,y+78,14,getButtonLocation("reset"),()->p.send("side/reset"),
                (btn,g,mx,my)->btn.displayTooltips(g,mx,my,Component.literal("Restablecer todos los canales"),
                    Component.literal("Reabre las seis caras en sus modos iniciales."))));
            for(int i=0;i<FACES.length;i++)addFace(i);
            select(initialChannel);
        }
        @Override public void move(int dx,int dy){
            super.move(Math.max(dx,26-getX()),dy);
        }
        @Override public void close(){
            if(window!=this)return;
            window=null;
            open=false;
            super.close();
        }
        @Override protected int getTitlePadEnd(){return super.getTitlePadEnd()+15;}
        @Override public void renderBackgroundOverlay(GuiGraphics g,int mx,int my){
            scan(panel.m);
            super.renderBackgroundOverlay(g,mx,my);
        }
        @Override public void renderForeground(GuiGraphics g,int mx,int my){
            super.renderForeground(g,mx,my);
            drawTitleText(g,MekanismLang.CONFIG_TYPE.translate(CHANNELS[channel]),5);
            drawCenteredText(g,MekanismLang.SLOTS.translate(),relativeX+80,relativeY+120,subheadingTextColor());
        }
        private boolean canEject(){return channel==SideConfig.ITEM&&panel.m.store.canEject();}
        private void select(int id){
            channel=id;
            lastScan=Long.MIN_VALUE;
            for(int i=0;i<tabs.length;i++)if(tabs[i]!=null)tabs[i].visible=i!=channel;
            eject.active=canEject();
        }
        private void addTab(int id,int row){
            var icon=MekanismUtils.getResource(MekanismUtils.ResourceType.GUI,CHANNELS[id].getTransmission()+".png");
            tabs[id]=addChild(new GuiInsetElement<Void>(icon,panel,null,relativeX-26,relativeY+2+28*row,26,18,true){
                @Override protected void colorTab(GuiGraphics g){
                    MekanismRenderer.color(g,switch(id){
                        case SideConfig.ITEM->SpecialColors.TAB_ITEM_CONFIG;
                        case SideConfig.FLUID->SpecialColors.TAB_FLUID_CONFIG;
                        case SideConfig.GAS->SpecialColors.TAB_GAS_CONFIG;
                        default->SpecialColors.TAB_ENERGY_CONFIG;
                    });
                }
                @Override public void onClick(double x,double y,int button){if(button==0)select(id);}
                @Override public void renderToolTip(GuiGraphics g,int x,int y){
                    String flow=switch(id){
                        case SideConfig.ITEM->panel.m.former()?"2 ranuras de entrada y 1 de salida":"27 ranuras de entrada y 9 de salida";
                        case SideConfig.FLUID->SideConfig.supports(panel.m,id,SideConfig.OUT)?"Sale agua":
                            "Entran agua, oxígeno líquido, metano líquido y combustible";
                        case SideConfig.GAS->SideConfig.supports(panel.m,id,SideConfig.OUT)?"Entran H₂ y CO₂. Sale metano.":"Entra oxígeno para el traje";
                        default->"Entrada de energía";
                    };
                    displayTooltips(g,x,y,TextComponentUtil.build(CHANNELS[id]),Component.literal(LINKS[id]),Component.literal(flow));
                }
            });
        }
        private void addFace(int index){
            Face face=FACES[index];
            addChild(new BasicColorButton(panel,relativeX+face.x,relativeY+face.y,22,
                ()->TYPES[SideConfig.mode(panel.m,channel,face.direction(panel.m))].getColor(),
                ()->change(face,false),()->change(face,true),
                (btn,g,x,y)->btn.displayTooltips(g,x,y,faceHint(index))){
                @Override public void drawBackground(GuiGraphics g,int mx,int my,float partial){
                    super.drawBackground(g,mx,my,partial);
                    ItemStack neighbor=neighbors[index];
                    if(!neighbor.isEmpty())GuiUtils.renderItem(g,neighbor,getRelativeX()+3,getRelativeY()+3,1,getFont(),null,true);
                }
            });
        }
        private List<Component> faceHint(int index){
            Face face=FACES[index];
            Direction d=face.direction(panel.m);
            int mode=SideConfig.mode(panel.m,channel,d);
            List<Component> lines=new ArrayList<>();
            lines.add(Component.literal(face.name+" · "+compass(d)));
            lines.add(TextComponentUtil.build(TYPES[mode].getColor(),SideConfig.label(mode)));
            if(!ports[index].isEmpty())lines.add(Component.literal(ports[index]));
            if(!neighbors[index].isEmpty())lines.add(neighbors[index].getHoverName());
            if(SideConfig.isolated(panel.m,d))lines.add(Component.literal("Se reabrirá solo este canal."));
            String next=SideConfig.label(SideConfig.next(panel.m,channel,d,false));
            String previous=SideConfig.label(SideConfig.next(panel.m,channel,d,true));
            lines.add(Component.literal("Clic → "+next));
            if(!next.equals(previous))lines.add(Component.literal("Clic derecho → "+previous));
            if(mode!=0)lines.add(Component.literal("Mayús + clic → aislar este canal"));
            return lines;
        }
        private void change(Face face,boolean reverse){
            Direction d=face.direction(panel.m);
            set(d,!reverse&&Screen.hasShiftDown()?0:SideConfig.next(panel.m,channel,d,reverse));
        }
        private void clear(){
            for(Face face:FACES)set(face.direction(panel.m),0);
        }
        private void set(Direction d,int mode){
            if(open&&mode!=SideConfig.mode(panel.m,channel,d))panel.send("side/"+channel+"/"+d.ordinal()+"/"+mode);
        }
        private void scan(Machine m){
            var level=m.getLevel();
            if(level==null)return;
            long now=level.getGameTime();
            if(lastScan!=Long.MIN_VALUE&&now>=lastScan&&now-lastScan<10)return;
            lastScan=now;
            BlockPos center=m.kind().equals("nucleo")?
                m.getBlockPos().offset(Frames.offset(m,"nucleo",new BlockPos(0,0,-1))):null;
            String portType=switch(channel){
                case SideConfig.GAS->"puerto_gas";
                case SideConfig.FLUID->"puerto_fluido";
                case SideConfig.ENERGY->"puerto_fe";
                default->"";
            };
            var contacts=m.former()?Volumes.contacts(m):List.<Volumes.Contact>of();
            for(int i=0;i<FACES.length;i++){
                var direction=FACES[i].direction(m);
                var pos=m.getBlockPos().relative(direction);
                ports[i]="";
                if(center!=null&&!portType.isEmpty()){
                    var port=center.relative(direction);
                    if(level.hasChunk(port.getX()>>4,port.getZ()>>4)&&level.getBlockEntity(port) instanceof Machine other
                        &&other.kind().equals(portType)&&other.connected()==m){
                        ports[i]=other.getDisplayName().getString();
                        pos=port.relative(direction);
                    }
                }
                // En una conformadora, la pieza contigua al controlador es parte de la propia máquina.
                while(level.hasChunk(pos.getX()>>4,pos.getZ()>>4)&&level.getBlockEntity(pos) instanceof TileEntityBoundingBlock b
                    &&m.getBlockPos().equals(b.getMainPos()))pos=pos.relative(direction);
                // Una conexión también puede estar en una esquina de la carcasa.
                if(!contacts.isEmpty()&&(!level.hasChunkAt(pos)||level.getBlockEntity(pos)==null)){
                    for(var contact:contacts){
                        if(contact.face()!=direction)continue;
                        var candidate=m.getBlockPos().offset(contact.offset());
                        if(level.hasChunkAt(candidate)&&level.getBlockEntity(candidate)!=null){
                            pos=candidate;
                            ports[i]="Carcasa · "+pos.toShortString();
                            break;
                        }
                    }
                }
                neighbors[i]=level.hasChunk(pos.getX()>>4,pos.getZ()>>4)?new ItemStack(level.getBlockState(pos).getBlock()):ItemStack.EMPTY;
            }
        }
        private static String compass(Direction d){
            return switch(d){
                case NORTH->"Norte";case SOUTH->"Sur";case WEST->"Oeste";case EAST->"Este";
                case UP->"+Y";case DOWN->"−Y";
            };
        }
    }
}
