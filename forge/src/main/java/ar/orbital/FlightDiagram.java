package ar.orbital;

import net.minecraft.client.gui.GuiGraphics;

/** Perfil de las etapas en el visor del controlador. El eje horizontal mide 130 píxeles. */
final class FlightDiagram {
    enum Stack { JOINED, SPLIT, FIRST, SECOND }
    private static final int EDGE=0xff84e5c0, STEEL=0xffb8d2d4, LIT=0xfff1ffff;
    private static final int SHADE=0xff769596, JOINT=0xff4b6568, TILE=0xff273d43;
    private final PanelScreen panel;
    private final GuiGraphics graphics;
    private final int left, mid;

    private FlightDiagram(PanelScreen panel,GuiGraphics graphics,int x,int y) {
        this.panel=panel;
        this.graphics=graphics;
        left=x;
        mid=y;
    }

    static void draw(PanelScreen panel,GuiGraphics graphics,String key,int x,int y,Stack stack) {
        var d=new FlightDiagram(panel,graphics,x,y);
        boolean light=Launch.light(key);
        int joint=light?75:67;
        if (stack!=Stack.SECOND) {
            int start=switch(stack) {
                case FIRST -> (130-joint)/2;
                case SPLIT -> 1;
                default -> 5;
            };
            d.booster(start,joint,light);
        }
        if (stack!=Stack.FIRST) {
            int start=switch(stack) {
                case SECOND -> (130-(120-joint))/2;
                case SPLIT -> 9+joint;
                default -> 5+joint;
            };
            if (light) d.falcon(start,Launch.dragon(key));
            else d.starship(start);
        }
    }

    private void line(int x,int y,int w,int h,int color) {
        panel.rect(graphics,left+x,mid+y,w,h,color);
    }

    private void body(int x,int w,int radius) {
        if (radius==0) { line(x,0,w,1,LIT); return; }
        line(x,-radius,w,2*radius+1,SHADE);
        line(x,-radius,w,2*radius-1,STEEL);
        line(x,-radius+1,w,1,LIT);
    }

    private void booster(int x,int length,boolean light) {
        int r=light?3:4;
        body(x+5,length-9,r);
        for(int dy=-3;dy<=3;dy+=3) {
            line(x,dy-1,3,2,SHADE);
            line(x+3,dy-1,2,2,JOINT);
        }
        line(x+5,-r,2,2*r+1,JOINT);
        for (int i=1;i<6;i++) line(x+6+(length-12)*i/6,-r,1,2*r+1,SHADE);
        line(x+length-5,-r,5,2*r+1,TILE);
        line(x+length-3,-r,1,2*r+1,EDGE);
        if (light) {
            line(x+6,-r-1,15,1,SHADE);
            line(x+6,r+1,15,1,SHADE);
        } else {
            line(x+length-8,-7,4,3,SHADE);
            line(x+length-8,5,4,3,SHADE);
            line(x+12,1,length-24,1,LIT);
        }
    }

    private void starship(int x) {
        body(x,38,4);
        for (int i=1;i<6;i++) line(x+i*5,-4,1,9,SHADE);
        for (int i=0;i<5;i++) body(x+38+3*i,3,4-i);
        line(x,2,44,3,TILE);
        line(x+44,2,3,1,TILE);
        for (int i=0;i<4;i++) {
            line(x+2*i,-8+i,5,1,SHADE);
            line(x+2*i,8-i,5,1,JOINT);
        }
        line(x+33,-6,6,2,SHADE);
        line(x+33,5,6,2,JOINT);
        line(x+1,-4,1,9,EDGE);
    }

    private void falcon(int x,boolean crew) {
        body(x,22,3);
        line(x+4,-3,1,7,SHADE);
        line(x+20,-3,2,7,JOINT);
        body(x+22,13,5);
        if (crew) {
            line(x+22,-5,9,11,TILE);
            line(x+23,-4,7,1,EDGE);
            line(x+32,-5,1,11,JOINT);
        }
        for (int i=0;i<5;i++) body(x+35+2*i,2,5-i);
    }
}
