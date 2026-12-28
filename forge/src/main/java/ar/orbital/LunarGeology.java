package ar.orbital;

/** Geología local de la Luna. Sólo calcula bloques del área pedida, sin cargar chunks vecinos. */
final class LunarGeology {
    enum Material {
        FISSURE(null), ILMENITE("lunar_ilmenite"), BAUXITE("lunar_bauxite"), OSMIUM("lunar_osmium"),
        COPPER("lunar_copper"), TIN("lunar_tin"), GOLD("lunar_gold");
        final String id;
        Material(String id){this.id=id;}
    }

    // Compartir las mismas posiciones que el relieve evita una segunda red de cráteres.
    private static long crater(int i,int j,int cell,long seed){
        return mix(i*2685821657736338717L+j*501125321L+cell+seed);
    }
    private static double center(int grid,int cell,long a,int shift){
        return cell*(grid+((a>>>shift)&255)/256.0);
    }
    private static double radius(long a,int cell){
        return cell*(.19+((a>>>8)&255)/1024.0);
    }
    static long mix(long n){n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;n=(n^(n>>>27))*0x94d049bb133111ebL;return n^(n>>>31);}
    static int height(int x,int z,long seed){
        double u=x+(seed&8191),v=z+((seed>>>15)&8191);
        double h=69+9*Math.sin(u*.017)+5*Math.cos(v*.024)+2*Math.sin((u+v)*.07);
        for(int cell=112;cell>=14;cell/=2){
            int gx=Math.floorDiv(x,cell),gz=Math.floorDiv(z,cell);
            for(int i=gx-1;i<=gx+1;i++)for(int j=gz-1;j<=gz+1;j++){
                long a=crater(i,j,cell,seed);
                if((a&7)<4)continue;
                double r=radius(a,cell);
                double dx=x-center(i,cell,a,16),dz=z-center(j,cell,a,32);
                double q=(dx*dx+dz*dz)/(r*r);
                if(q<1.6){
                    double d=Math.sqrt(q);
                    h+=r*(d<.86?-.28*(1-q/.7396):.103*Math.max(0,1-Math.abs(d-1)/.24));
                    if(cell>=56&&d<.2)h+=r*(.2-d);
                }
            }
        }
        return Math.max(20,(int)Math.round(h));
    }

    private final int x0,z0,size;
    private final Material[][] columns;

    LunarGeology(int x0,int z0,int size,long seed){
        this.x0=x0;this.z0=z0;this.size=size;
        columns=new Material[size*size][];
        for(int cell=112;cell>=14;cell/=2){
            // Grieta central o veta en la pared interior (radio < 0,44 celdas, distancia <= 0,70 r).
            int margin=(int)Math.ceil(cell*.31)+5;
            int x1=Math.floorDiv(x0+size-1+margin,cell),z1=Math.floorDiv(z0+size-1+margin,cell);
            for(int i=Math.floorDiv(x0-margin,cell);i<=x1;i++)
                for(int j=Math.floorDiv(z0-margin,cell);j<=z1;j++){
                    long a=crater(i,j,cell,seed);
                    if((a&7)<4)continue;
                    deposit(i,j,cell,a,seed);
                    if(cell>=28)impact(i,j,cell,a,seed);
                }
        }
    }

    // Una tirada independiente del yacimiento profundo. No cambia el relieve ni sus grietas.
    private void impact(int i,int j,int cell,long a,long seed){
        long roll=mix(a^0x2d36f846ab1380e7L);
        if((roll&15)>=(cell==28?2:cell==56?6:8))return;
        double angle=(roll>>>16&1023)*(Math.PI*2/1024);
        double r=radius(a,cell)*(.5+(roll>>>26&15)/75.0);
        double cx=center(i,cell,a,16),cz=center(j,cell,a,32);
        double rx=r*Math.cos(angle),rz=r*Math.sin(angle);
        int kind=(int)(roll>>>4)&7;
        Material ore=kind==0?Material.GOLD:kind<4?Material.TIN:Material.COPPER;
        outcrop(cx+rx,cz+rz,ore,roll,seed);
        // En algunos impactos grandes hay otra inclusión al otro lado del cráter.
        if(cell==112&&(roll&0x180)==0)
            outcrop(cx-rx,cz-rz,ore==Material.COPPER?Material.TIN:Material.COPPER,mix(roll),seed);
    }

    private void outcrop(double cx,double cz,Material ore,long roll,long seed){
        int x=(int)Math.round(cx),z=(int)Math.round(cz);
        if(x<x0-1||z<z0-1||x>=x0+size+1||z>=z0+size+1)return;
        // Una punta visible o enterrada hasta cuatro bloques. El filón continúa hacia adentro.
        int depth=(roll&0x200)==0?1:2+((int)(roll>>>10)&3);
        int y=height(x,z,seed)-depth;
        put(x,y,z,ore);
        if(ore==Material.GOLD&&(roll&0x1000)==0)return;
        put(x,y-1,z,ore);
        if(ore==Material.GOLD||(roll&0x2000)==0)return;
        int sign=(roll&0x4000)==0?1:-1;
        int bx=(roll&0x8000)==0?x+sign:x,bz=bx==x?z+sign:z;
        int by=y-1;
        if(by>=height(bx,bz,seed))return;
        put(bx,by,bz,ore);
        if((roll&0x40000000L)!=0)put(bx,by-1,bz,ore);
    }

    private void deposit(int i,int j,int cell,long a,long seed){
        long roll=mix(a^0x54e57c8932a17d65L);
        // Unos pocos cráteres concentran minerales. Hay también grietas estériles.
        boolean vein=(roll&15)<(cell==14?3:cell==28?5:8);
        boolean fissure=((roll>>>8)&7)<(vein?3:1);
        if(!vein&&!fissure)return;
        double offset=radius(a,cell)*.30;
        int x=(int)Math.round(center(i,cell,a,16)+offset*(((roll>>>24)&255)-128)/128);
        int z=(int)Math.round(center(j,cell,a,32)+offset*(((roll>>>32)&255)-128)/128);
        if(x<x0-4||z<z0-4||x>=x0+size+4||z>=z0+size+4)return;
        int h=height(x,z,seed);
        int kind=(int)(roll>>>4)&15;
        Material ore=kind==0?Material.OSMIUM:kind<=(h>68?9:5)?Material.BAUXITE:Material.ILMENITE;
        int depth=switch(ore){
            case OSMIUM -> 26+((int)(roll>>>40)&15);
            case BAUXITE -> 16+((int)(roll>>>40)&7);
            default -> 12+((int)(roll>>>40)&7);
        };
        int y=Math.max(6,h-depth);
        int sign=(roll&0x800)==0?1:-1;
        int dx=(roll&0x1000)==0?sign:0,dz=dx==0?sign:0;
        if(fissure){
            int end=2+((int)(roll>>>13)&1);
            for(int t=-3;t<=end;t++){
                int wall=t>=2?1:0;
                int high=Math.abs(t)>2?1:t==0?3:2;
                for(int v=0;v<high;v++){
                    put(x+t*dx-wall*dz,y+v,z+t*dz+wall*dx,Material.FISSURE);
                    if(Math.abs(t)<=1)put(x+t*dx-dz,y+v,z+t*dz+dx,Material.FISSURE);
                }
            }
        }
        if(!vein)return;
        // Una veta compacta en la pared. Osmio de 1–2 bloques, demás minerales de 2–5.
        int count=ore==Material.OSMIUM?1+((int)(roll>>>14)&1):2+((int)(roll>>>14)&3);
        int ax=x+dz,az=z-dx,dy=(roll&0x10000)==0?1:-1;
        put(ax,y,az,ore);
        if(count>=2)put(ax+dx,y,az+dz,ore);
        if(count>=3)put(ax,y+dy,az,ore);
        if(count>=4)put(ax+dz,y,az-dx,ore);
        if(count>=5)put(ax-dx,y,az-dz,ore);
    }

    private void put(int x,int y,int z,Material material){
        if(x<x0||z<z0||x>=x0+size||z>=z0+size||y<4||y>=256)return;
        int index=(x-x0)*size+(z-z0);
        Material[] column=columns[index];
        if(column==null)columns[index]=column=new Material[256];
        if(column[y]==null||column[y]==Material.FISSURE||shallow(material))column[y]=material;
    }

    private static boolean shallow(Material ore){
        return ore==Material.COPPER||ore==Material.TIN||ore==Material.GOLD;
    }

    Material[] column(int x,int z,int h){
        Material[] column=columns[(x-x0)*size+(z-z0)];
        // Nunca abrir el suelo, aun donde dos cráteres se superponen.
        if(column!=null){
            for(int y=Math.max(0,h-9);y<h;y++)if(!shallow(column[y]))column[y]=null;
            java.util.Arrays.fill(column,h,column.length,null);
        }
        return column;
    }
}
