package ar.orbital;

import net.minecraft.client.gui.GuiGraphics;

/** Lector de la propia terminal. Recibe únicamente los dos centroides redondeados
 * o el error de centrado; ni la semilla ni el resto del mapa salen del servidor. */
final class OrbitalScopeDisplay {
    private static final int DARK=0xff0a191b, GRID=0xff1b3939, MINT=0xff79f7c1, GOLD=0xffffc465;
    private OrbitalScopeDisplay(){}
    static void draw(PanelScreen p,GuiGraphics g,String detail,boolean en){
        String[] parts=detail.split(",",-1);
        if(parts.length!=5)return;
        int x,y,u,v;
        try{x=Integer.parseInt(parts[1]);y=Integer.parseInt(parts[2]);u=Integer.parseInt(parts[3]);v=Integer.parseInt(parts[4]);}
        catch(NumberFormatException bad){return;}
        if(Math.max(Math.abs((long)x),Math.abs((long)y))>255||Math.max(Math.abs((long)u),Math.abs((long)v))>255)return;
        p.rect(g,11,49,89,64,DARK);
        p.rect(g,99,49,1,64,GRID);
        for(int i=-3;i<=3;i++){
            p.rect(g,55+8*i,53,1,57,GRID);p.rect(g,26,81+8*i,59,1,GRID);
        }
        if("a".equals(parts[0])){
            int offsetX=55+x*8,offsetY=81-y*8;
            p.rect(g,43,81,9,1,MINT);p.rect(g,59,81,9,1,MINT);
            p.rect(g,55,69,1,9,MINT);p.rect(g,55,85,1,9,MINT);
            for(int i=0;i<32;i++){
                double a=Math.PI*i/16;
                p.rect(g,55+(int)Math.round(7*Math.cos(a)),81+(int)Math.round(7*Math.sin(a)),1,1,MINT);
            }
            dot(p,g,offsetX,offsetY,x==0&&y==0?MINT:GOLD);
            if(p.over(11,49,89,64))p.tip=en?"Vega · center the star inside the reticle":"Vega · centrá la estrella en la retícula";
        }else{
            p.word(g,"N",52,50,10,MINT);
            if("s".equals(parts[0])){
                int row=54+Math.min(16,Math.max(0,x))*3;
                p.rect(g,26,54,59,row-53,0x302ac295);p.rect(g,26,row,59,1,MINT);
                if(p.over(11,49,89,64))p.tip=en?"Scanning 128 × 128 m":"Barrido de 128 × 128 m";
                return;
            }
            if(u==-1){
                int dx=28+x*54/128,dy=54+y*54/128;
                p.rect(g,dx-6,dy-6,13,13,0x66eaad56);
                p.word(g,"?",dx-2,dy-4,8,GOLD);
            }else{
                if(x>=0)dot(p,g,28+x*54/128,54+y*54/128,MINT);
                if(u>=0)dot(p,g,28+u*54/128,54+v*54/128,GOLD);
            }
            if(p.over(11,49,89,64))p.tip=en?"North up · A green · B amber · ? unresolved":"Norte arriba · A verde · B ámbar · ? sin resolver";
        }
    }
    private static void dot(PanelScreen p,GuiGraphics g,int x,int y,int color){
        p.rect(g,x-2,y,5,1,color);p.rect(g,x,y-2,1,5,color);p.rect(g,x-1,y-1,3,3,color);
        p.rect(g,x,y,1,1,0xffffffff);
    }
}
