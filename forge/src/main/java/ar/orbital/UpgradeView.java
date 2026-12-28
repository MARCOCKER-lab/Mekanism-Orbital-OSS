package ar.orbital;

import mekanism.client.SpecialColors;
import mekanism.client.gui.element.GuiInnerScreen;
import mekanism.client.gui.element.GuiInsetElement;
import mekanism.client.gui.element.button.DigitalButton;
import mekanism.client.gui.element.button.MekanismImageButton;
import mekanism.client.gui.element.custom.GuiSupportedUpgrades;
import mekanism.client.gui.element.progress.*;
import mekanism.client.gui.element.scroll.GuiUpgradeScrollList;
import mekanism.client.gui.element.slot.*;
import mekanism.client.gui.element.window.GuiWindow;
import mekanism.client.render.MekanismRenderer;
import mekanism.common.MekanismLang;
import mekanism.common.inventory.container.SelectedWindowData.WindowType;
import mekanism.common.util.MekanismUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** El menú de Orbital no es MekanismTileContainer. Enlaza los controles de la ventana
 * con las dos ranuras virtuales del componente y el canal validado del menú abierto. */
final class UpgradeView {
    private static final ResourceLocation ICON=MekanismUtils.getResource(MekanismUtils.ResourceType.GUI,"upgrade.png");
    private boolean inside;
    boolean open;
    private Popup window;
    boolean inside(){return inside;}
    int x(){return window.getRelativeX();}
    int y(){return window.getRelativeY();}
    void init(PanelScreen p){
        if(!p.m.upgrades.enabled())return;
        inside=p.getLeft()<26;
        if(inside){
            p.sideWidget(new MekanismImageButton(p,90,5,16,ICON,()->toggle(p),
                (btn,g,x,y)->btn.displayTooltips(g,x,y,MekanismLang.UPGRADES.translate())));
        }else{
            p.sideWidget(new GuiInsetElement<Void>(ICON,p,null,p.getWidth(),6,26,18,false){
                @Override protected void colorTab(GuiGraphics g){MekanismRenderer.color(g,SpecialColors.TAB_UPGRADE);}
                @Override public void onClick(double x,double y,int b){if(b==0)toggle(p);}
                @Override public void renderToolTip(GuiGraphics g,int x,int y){displayTooltips(g,x,y,MekanismLang.UPGRADES.translate());}
            });
        }
    }
    void close(){if(window!=null)window.close();}
    private void toggle(PanelScreen p){
        if(open){close();return;}
        if(p.sides.open)return;
        p.closePlans();
        window=new Popup(p);
        open=true;
        p.getMenu().upgrading=true;
        p.send("upgrades/open");
        p.addWindow(window);
    }
    private final class Popup extends GuiWindow {
        private final PanelScreen panel;
        private final GuiUpgradeScrollList list;
        private final DigitalButton remove;
        private static int heightForList(){return 76+12*GuiSupportedUpgrades.calculateNeededRows();}
        Popup(PanelScreen p){
            super(p,(p.getWidth()-156)/2,p.getHeight()==166?-18:22,156,heightForList(),WindowType.UPGRADE);
            panel=p;
            interactionStrategy=InteractionStrategy.ALL;
            var menu=p.getMenu();
            var component=p.m.upgrades.component();
            int x=relativeX,y=relativeY;
            list=addChild(new GuiUpgradeScrollList(p,x+6,y+18,66,50,component,this::selection));
            addChild(new GuiSupportedUpgrades(p,x+6,y+68,component.getSupportedTypes()));
            addChild(new GuiInnerScreen(p,x+72,y+18,59,50));
            addChild(new GuiProgress((IProgressInfoHandler)()->menu.installProgress/1000d,ProgressType.INSTALLING,p,x+134,y+37));
            addChild(new GuiProgress((IProgressInfoHandler)()->0,ProgressType.UNINSTALLING,p,x+134,y+59));
            addChild(new GuiVirtualSlot(this,SlotType.NORMAL,p,x+133,y+18,menu.upgradeInput));
            addChild(new GuiVirtualSlot(this,SlotType.NORMAL,p,x+133,y+73,menu.upgradeOutput));
            remove=addChild(new DigitalButton(p,x+73,y+54,56,12,MekanismLang.UPGRADE_UNINSTALL,()->{
                if(list.hasSelection())p.send("upgrade/"+(Screen.hasShiftDown()?"uninstallAll/":"uninstall/")+list.getSelection().getRawName());
            },getOnHover(MekanismLang.UPGRADE_UNINSTALL_TOOLTIP)));
            selection();
        }
        private void selection(){
            remove.active=list.hasSelection()&&panel.m.work==0;
        }
        @Override public void close(){
            if(window!=this)return;
            window=null;open=false;
            panel.getMenu().upgrading=false;
            panel.send("upgrades/close");
            super.close();
        }
        @Override public void renderForeground(GuiGraphics g,int mx,int my){
            super.renderForeground(g,mx,my);
            drawTitleText(g,MekanismLang.UPGRADES.translate(),5);
            if(list.hasSelection()&&panel.m.upgrades.count(list.getSelection())==0)list.clearSelection();
            selection();
            int x=relativeX+74,y=relativeY+21;
            if(list.hasSelection()){
                var type=list.getSelection();
                drawTextScaledBound(g,Component.translatable(type.getTranslationKey()),x,y,screenTextColor(),55);
                drawTextScaledBound(g,MekanismLang.UPGRADE_COUNT.translate(panel.m.upgrades.count(type),type.getMax()),x,y+11,screenTextColor(),55);
            }else drawTextScaledBound(g,MekanismLang.UPGRADE_NO_SELECTION.translate(),x,y,screenTextColor(),55);
            if(panel.m.work>0)drawTextScaledBound(g,Component.literal("Al finalizar el lote"),x,y+22,0xffefbd6a,55);
        }
    }
}
