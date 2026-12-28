package ar.orbital;

import net.minecraft.client.gui.GuiGraphics;

/** Vista cenital de la traza real. +X al este y +Z al sur como en el mapa de Minecraft. */
final class LunarConvoyRadar {
    private String snapshot="";
    private final int[] xs=new int[481],zs=new int[481];
    private int count,truck=-1;
    private void project(String route){
        if(snapshot.equals(route))return;
        snapshot=route;truck=-1;count=Math.min(xs.length,route.length());
        int x=0,z=0,left=0,right=0,top=0,bottom=0;
        for(int i=0;i<count;i++){
            int b=route.charAt(i)-'!',dir=b&15;
            if(dir>8){count=0;return;}
            if((b&32)!=0)truck=i;
            x+=dir%3-1;z+=dir/3-1;
            xs[i]=x;zs[i]=z;left=Math.min(left,x);top=Math.min(top,z);right=Math.max(right,x);bottom=Math.max(bottom,z);
        }
        double k=Math.min(72d/Math.max(1,right-left),48d/Math.max(1,bottom-top));
        for(int i=0;i<count;i++){
            xs[i]=55+(int)Math.round((xs[i]-(right+left)*.5)*k);
            zs[i]=81+(int)Math.round((zs[i]-(top+bottom)*.5)*k);
        }
    }
    void draw(PanelScreen p,GuiGraphics g,String route,boolean en){
        project(route);if(count<2)return;
        p.rect(g,12,50,87,62,0xff101f23);
        for(int x=16;x<99;x+=10)p.rect(g,x,50,1,62,0xff1a2d33);
        for(int y=51;y<112;y+=10)p.rect(g,12,y,87,1,0xff1a2d33);
        for(int i=1;i<count;i++){
            int x=xs[i-1],y=zs[i-1],dx=xs[i]-x,dy=zs[i]-y,d=Math.max(Math.abs(dx),Math.abs(dy));
            for(int j=0;j<d;j++)p.rect(g,x+(dx*j)/d,y+(dy*j)/d,2,2,0xff4fa8a3);
        }
        for(int i=1;i<count;i++)if(((route.charAt(i)-'!')&16)!=0){
            p.rect(g,xs[i]-2,zs[i]-2,5,5,0xff101f23);p.rect(g,xs[i]-1,zs[i]-1,3,3,0xffffbc49);
        }
        p.rect(g,xs[0]-2,zs[0]-2,5,5,0xff69ffc4);p.rect(g,xs[0]-1,zs[0]-1,3,3,0xff101f23);
        if(truck>=0){
            int x=xs[truck],y=zs[truck];
            p.rect(g,x-3,y,7,1,0xffffffff);p.rect(g,x,y-3,1,7,0xffffffff);p.rect(g,x-1,y-1,3,3,0xffffffff);
        }
        if(p.over(12,50,87,62))p.tip=en?"North up\n§a□ Garage\n§6▪ Beacons\n§f+ Truck":
            "Norte arriba\n§a□ Garaje\n§6▪ Balizas\n§f+ Camión";
    }
}
