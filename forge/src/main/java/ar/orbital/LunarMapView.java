package ar.orbital;

import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import static ar.orbital.PanelScreen.*;
import static ar.orbital.LunarThermal.*;

/** Mapa de 21 x 21 celdas, alineado al norte, con cursor y lecturas de dos pasadas. */
final class LunarMapView {
    private static final int ICE=0xff9ddcff, AMBER=0xffffc87b, PALE=0xffb5d2cc;
    private static final int X=14,Y=52,S=5,L=GRID*S;
    private static final int[] COLOURS={
        0xff172036,0xff213350,0xff284966,0xff306278,0xff357989,0xff40a1a1,0xff69c9b3,0xff9ad5a1,
        0xffcada87,0xffe3c169,0xffe69653,0xffc66846,0xff973e42,0xff863a45,0xff833248,0xff7f304b,
        0xff7b2b49,0xff77253f,0xff842c3c,0xff963a35,0xffaa482f,0xffb85733,0xffcb693b,0xffd47940,
        0xffda8b44,0xffdf994e,0xffe5a75a,0xfff1b967,0xfff7cb7b,0xffffde91,0xffffeda8,0xfffff4cc
    };
    private static String tr(String key,Object...args){return Component.translatable("mekorbital.thermal."+key,args).getString();}
    static void init(PanelScreen p){
        p.control(128,85,101,18);p.control(231,85,78,18);
        p.control(8,179,117,18);p.control(128,179,78,18);p.control(208,179,101,18);
    }
    private static void button(PanelScreen p,GuiGraphics g,int x,int y,int w,String label,boolean ok,
                               String tip,Consumer<String> send,String id){
        p.button(g,label,x,y,w,18,ok,()->{if(ok)send.accept(id);});
        if(p.over(x,y,w,18))p.tip=tip;
    }
    private static int pixel(int pos,int middle){return Math.max(1,Math.min(L-2,L/2+Math.round((pos-middle)*S/(float)PITCH)));}
    private static void cross(PanelScreen p,GuiGraphics g,int x,int y,int color){
        p.rect(g,x-4,y-1,9,3,deep);p.rect(g,x-1,y-4,3,9,deep);
        p.rect(g,x-3,y,7,1,color);p.rect(g,x,y-3,1,7,color);
    }
    private static void graph(PanelScreen p,GuiGraphics g,String pixels,int[] v){
        int cx=v[1],cz=v[2],mode=v[3];
        p.panel(g,8,46,117,130);
        if(pixels.length()==GRID*GRID){
            for(int j=0;j<GRID;j++)for(int i=0;i<GRID;){
                char code=pixels.charAt(j*GRID+i);
                int k=i+1;
                while(k<GRID&&pixels.charAt(j*GRID+k)==code)k++;
                p.rect(g,X+i*S,Y+j*S,(k-i)*S,S,code=='!'?0xff343d41:COLOURS[(code-'A')&31]);i=k;
            }
            if(p.over(X,Y,L,L)){
                int ix=(p.mx-X)/S,iz=(p.my-Y)/S;
                int code=(pixels.charAt(iz*GRID+ix)-'A')&31;
                int value=mode==2?255-(8*code+4):8*code+4-150;
                p.tip="X "+(cx+PITCH*(ix-GRID/2))+"  Z "+(cz+PITCH*(iz-GRID/2))+
                    "\n"+(pixels.charAt(iz*GRID+ix)=='!'?tr("switch"):(mode==2?"ΔT ":"")+"≈ "+value+" °C · "+tr("pixel"));
                p.rect(g,X+ix*S,Y+iz*S,S,S,0x99ffffff);
            }
        }else{
            p.rect(g,X,Y,L,L,0xff14222b);
            for(int k=0;k<GRID;k+=3){
                p.rect(g,X+k*S,Y,1,L,0xff20383e);p.rect(g,X,Y+k*S,L,1,0xff20383e);
            }
            p.word(g,tr("empty"),X+8,Y+64,L-10,PALE);
        }
        int state=v[11];
        if(state>=0){
            int a=X+pixel(v[8],cx),b=Y+pixel(v[9],cz);
            int color=state==0?AMBER:state==1?cyan:0xfffb8989;
            int radius=Math.max(4,Math.round(v[10]*S/(float)PITCH));
            for(int k=0;k<24;k++){
                double t=k*Math.PI/12;
                int x=a+(int)Math.round(radius*Math.cos(t)),y=b+(int)Math.round(radius*Math.sin(t));
                if(x<X||y<Y||x>=X+L||y>=Y+L)continue;
                p.rect(g,x-1,y-1,3,3,deep);p.rect(g,x,y,1,1,color);
            }
            cross(p,g,a,b,color);
        }
        if((v[4]&8)!=0&&Math.abs(v[12]-cx)<HALF&&Math.abs(v[13]-cz)<HALF){
            int x=X+pixel(v[12],cx),z=Y+pixel(v[13],cz);
            p.rect(g,x-2,z-2,5,5,deep);p.rect(g,x-1,z-1,3,3,ICE);
            if(p.over(x-3,z-3,7,7))p.tip="RV-01 · X "+v[12]+"  Z "+v[13];
        }
        p.word(g,"N ↑",13,162,21,PALE);
        for(int i=0;i<32;i++)p.rect(g,36+i*2,163,2,5,COLOURS[i]);
        p.word(g,"+X",105,162,17,PALE);
        if(p.over(13,160,106,12))p.tip=tr(mode==2?"scale2":"scale");
    }
    static void draw(PanelScreen p,GuiGraphics g,String detail,Consumer<String> send,Runnable back){
        int sep=detail.indexOf(';');if(sep<=0)return;
        String[] raw=detail.substring(0,sep).split(",");if(raw.length!=17)return;
        int[] v=new int[17];
        try{for(int i=0;i<17;i++)v[i]=Integer.parseInt(raw[i]);}catch(NumberFormatException ex){return;}
        int mask=v[4],why=v[5],mode=v[3];
        boolean daylight=(mask&4)!=0,rover=(mask&8)!=0,signal=(mask&16)!=0,moving=(mask&32)!=0,stop=(mask&64)!=0;
        graph(p,g,detail.substring(sep+1),v);
        p.panel(g,128,46,181,36);
        p.word(g,tr("sector"+v[0])+"   X "+v[1]+"  Z "+v[2],133,51,172,white);
        p.word(g,tr(daylight?"sun":"shade")+"  ·  "+energy(v[16]),133,66,172,daylight?AMBER:ICE);
        button(p,g,128,85,101,tr("scan_power",energy(PRICE)),why==0,
            why==3?tr("required_power",energy(PRICE)):tr("cost"+why),send,"capture");
        button(p,g,231,85,78,tr("view"+mode),(mask&3)==3,tr("switch"),send,"layer");
        p.panel(g,128,106,181,70);
        if(v[7]==0){
            p.word(g,tr("find"),133,112,171,cyan);
            p.word(g,tr(why==1?"need1":why==2?"need2":why==3?"need3":"stage"+(mask&3)),133,127,171,white);
            p.word(g,tr("guide1"),133,143,171,PALE);
            p.word(g,tr("guide2"),133,158,171,PALE);
        }else{
            p.word(g,tr("target"+v[11])+"  "+(v[6]+1)+"/"+v[7],133,112,171,v[11]==1?cyan:AMBER);
            p.word(g,"X "+v[8]+"  Z "+v[9]+"   ±"+v[10]+" m",133,126,171,white);
            p.word(g,tr("equipment",(mask&128)!=0?"✓":"–",(mask&256)!=0?"✓":"–",v[15]),133,141,171,PALE);
            if(p.over(132,138,172,13))p.tip=tr("tighten");
            p.word(g,rover?"RV-01 · "+v[14]+" m · "+energy(v[14]*20L):tr("manual"),133,157,171,ICE);
        }
        button(p,g,8,179,117,tr("area"),true,tr("areas"),send,"sector");
        button(p,g,128,179,78,tr("target"),v[7]>1,tr("targets"),send,"next");
        String hint=!rover?"norover":!signal?"need2":stop?"stopTip":moving?"busy":v[11]!=0?"noPoint":"route";
        button(p,g,208,179,101,tr(stop?"stop":"send"),rover&&signal&&(stop||!moving&&v[11]==0),
            hint.equals("route")?tr("rover_power",energy(20)):tr(hint),send,stop?"stop":"rover");
    }
}
