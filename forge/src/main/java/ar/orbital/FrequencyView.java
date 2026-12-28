package ar.orbital;

import java.util.Locale;
import mekanism.common.util.MekanismUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import static ar.orbital.PanelScreen.*;

final class FrequencyView {
    private static final ResourceLocation SIGNAL=MekanismUtils.getResource(MekanismUtils.ResourceType.GUI,"frequency.png");
    private static final int AMBER=0xffffbd83;
    private static final int[] STEP={1000,100,10,1};
    private static final String[] DEVICES={"Controlador","Escritorio","Parabólica"};
    private static final String[] KEYS={"freqPad","freqDesk","freqDish"};
    private static final String[] ICONS={"controlador","escritorio","parabola"};
    static void init(PanelScreen p){
        for(int col=0;col<4;col++){
            p.control(10+35*col,54,30,16);p.control(10+35*col,94,30,16);
        }
        p.control(10,114,135,16);
        for(int i=0;i<3;i++)p.control(260,60+24*i,44,16);
        p.control(15,187,134,20);p.control(160,187,141,20);
    }
    static String digits(int n){return String.format(Locale.ROOT,"%04d",n);}
    private static void adjust(PanelScreen p,int delta){
        p.dial=Math.max(1,Math.min(9999,p.dial+delta));
    }
    // La rueda y los botones sólo editan la propuesta local. No se envían paquetes al girar.
    static boolean scroll(PanelScreen p,double x,double y,double delta){
        if(p.dial>=1&&delta!=0&&y>=54&&y<110&&x>=10&&x<145){
            int col=(int)(x-10)/35;
            if(x-10-35*col<30)adjust(p,delta>0?STEP[col]:-STEP[col]);
        }
        return true;
    }
    private static void dial(PanelScreen p,GuiGraphics g,String value,int current){
        for(int col=0;col<4;col++){
            int x=10+col*35,step=STEP[col];
            p.button(g,"+",x,54,30,16,false,()->adjust(p,step));
            p.button(g,"−",x,94,30,16,false,()->adjust(p,-step));
            p.panel(g,x,71,30,22);
            String digit=value.substring(col,col+1);
            boolean hover=p.over(x,54,30,56);
            g.pose().pushPose();
            g.pose().translate(p.getGuiLeft()+x+15,p.getGuiTop()+82,0);
            g.pose().scale(2,2,1);
            g.drawString(p.getFont(),digit,-p.getFont().width(digit)/2,-4,hover?white:cyan,false);
            g.pose().popPose();
            if(hover)p.tip="Rueda o botones · ±"+number(step)+"\nCanales de 0001 a 9999. Confirmá abajo para aplicar.";
        }
        if(current>0&&current!=p.dial){
            p.button(g,"Volver a "+digits(current),10,114,135,16,false,()->p.dial=current);
            if(p.over(10,114,135,16))p.tip="Descartá el cambio sin modificar la red.";
        }else p.word(g,"Ajustá con la rueda",12,118,135,soft);
    }
    static void draw(PanelScreen p,GuiGraphics g){
        var t=p.m.state;
        int current=t.getInt("frequency");
        if(p.dial<1)p.dial=Math.max(1,current);
        String value=digits(p.dial);
        boolean changed=p.dial!=current,linked=t.getBoolean("linked");
        p.panel(g,8,27,301,21);
        p.word(g,current>0?"Canal local · "+digits(current):"Sin canal local",14,33,136,cyan);
        p.word(g,changed?"Sin aplicar · "+value:linked?"Red sincronizada":"Red sin enlazar",160,33,143,changed||!linked?AMBER:white);
        dial(p,g,value,current);
        p.panel(g,154,54,155,76);
        for(int i=0;i<3;i++){
            int y=60+24*i;
            boolean found=t.contains(KEYS[i]);
            int channel=t.getInt(KEYS[i]+"Band");
            p.icon(g,ICONS[i],1,159,y);
            p.word(g,DEVICES[i],180,y+4,78,white);
            String label=!found?"—":channel==0?"Libre":digits(channel);
            boolean copy=found&&channel>0&&channel!=p.dial;
            if(copy)p.button(g,label,260,y,44,16,false,()->p.dial=channel);
            else p.word(g,label,282-p.getFont().width(label)/2,y+4,40,found&&channel==p.dial?cyan:AMBER);
            if(p.over(154,y-2,155,21)){
                p.tip=DEVICES[i]+" · "+(found?BlockPos.of(t.getLong(KEYS[i])).toShortString():
                    "Buscá el equipo dentro del alcance y sincronizá.");
                if(copy)p.tip+="\nPulsá "+label+" para copiar el canal al dial.";
                if(i==2)p.tip+="\nRequiere una base de 3 × 3 carcasas de acero y cielo libre.";
            }
        }
        p.panel(g,8,135,301,18);
        String note=t.getString("tuneNote");
        p.word(g,note.isBlank()?"Sincronizá los tres equipos":note,14,140,289,linked?cyan:AMBER);
        boolean dish=t.contains("freqDish"),sky=t.getBoolean("dishSky");
        boolean active=linked&&sky&&t.getBoolean("dishActive"),powered=t.getBoolean("dishPowered");
        String status=!dish?"—":!linked?"sin enlace":active?"activa":powered?"en espera":"sin energía";
        g.blit(SIGNAL,p.getGuiLeft()+8,p.getGuiTop()+154,0,0,18,18,18,18);
        p.word(g,"Parábola · "+status,28,159,120,active||powered?ink:0xff883714);
        p.word(g,"Cielo · "+(!t.contains("dishSky")?"—":sky?"despejado":"obstruido"),161,159,144,sky?ink:0xff883714);
        if(p.over(8,154,141,17))p.tip=dish?"Parabólica · "+energy(t.getInt("dishFE"))+" locales"+
            "\nSeguimiento · "+energy(Frequencies.TRACK_FE)+"/s. En espera · "+energy(0)+"."+
            "\nConectá un cable universal al lateral de la base.\nEl escritorio aporta la reserva de la red.":"Vinculá la parabólica con Sincronizar.";
        if(p.over(154,154,155,17))p.tip="Dejá libre la vertical de la parabólica para transmitir.";
        p.word(g,"Alcance · "+Frequencies.RANGE+" bloques desde el controlador",11,173,294,soft);
        if(p.over(8,171,301,13))p.tip="La radio transmite órdenes. Usá tubos para la carga.";
        p.button(g,"Sincronizar",15,187,134,20,true,()->p.send("sync/"+p.dial));
        p.button(g,"Solo este equipo",160,187,141,20,false,()->p.send("tune/"+p.dial));
        if(p.over(15,187,134,20))p.tip="Aplicá "+value+" al controlador, al escritorio y a la parabólica de tu equipo.";
        if(p.over(160,187,141,20))p.tip="Aplicá "+value+" únicamente a esta máquina.\nSi los canales difieren se pierde el enlace.";
    }
}
