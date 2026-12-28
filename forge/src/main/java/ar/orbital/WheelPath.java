package ar.orbital;

import static java.lang.Math.*;

/** Barrido de las dos ruedas que quedan a la vista al avanzar o retroceder.
 * El paso de los tacos, la trocha y los ejes coinciden con GroundVehicles. */
final class WheelPath {
    private record Tyre(double center,double width,double pitch){}
    private record Axles(Tyre rear,double back,Tyre front,double nose){}
    private static Tyre tyre(double width,double radius){
        return new Tyre(.86+width/2,width,2*PI*radius/12);
    }
    private static Axles pair(double width,double radius,double back,double nose){
        var tyre=tyre(width,radius);
        return new Axles(tyre,back,tyre,nose);
    }
    private static final Tyre TRACK=new Tyre(1.04,.53,(4.76+2*PI*.36)/34);
    private static final Axles ROVER=pair(.22,.35,-1,1),
        BUGGY=pair(.34,.435,-1.08,1.08), TRUCK=pair(.39,.49,-1.8,1.13),
        MOBILE=pair(.35,.46,-2.04,1.2), PROBE=pair(.29,.4,-1.2,1.04),
        TRACTOR=new Axles(tyre(.55,.65),-.94,tyre(.39,.42),1.05),
        EXCAVATOR=new Axles(TRACK,-1.19,TRACK,1.19);

    interface Surface {
        void dot(int px,int y0,int y1,int pz,int darkness);
    }
    private Axles previous;
    private double x,y,z,heading;
    private final double[] distance=new double[2];

    void sample(String model,double nx,double ny,double nz,double yaw,Surface ground){
        Axles axles=switch(model){
            case "rv01"->ROVER;
            case "camion"->TRUCK;
            case "m01"->MOBILE;
            case "prospector"->PROBE;
            case "tractor"->TRACTOR;
            case "excavadora"->EXCAVATOR;
            case "r01"->BUGGY;
            default->null;
        };
        double angle=toRadians(yaw),dx=nx-x,dz=nz-z,len=dx*dx+dz*dz;
        // Se replica la posición cada dos ticks. No conectar saltos, teletransportes,
        // cambios de modelo, rebotes, ni la aceleración con las ruedas bloqueadas.
        int a=(int)round(y),b=(int)round(ny);
        if(axles!=null&&axles==previous&&len>1e-6&&len<=4&&abs(a-b)<=1
                &&abs(a-y)<.04&&abs(b-ny)<.04){
            int sign=dz*cos(angle)-dx*sin(angle)>=0?1:-1;
            Tyre tyre=sign>0?axles.rear:axles.front;
            double axle=sign>0?axles.back:axles.nose;
            double turn=IEEEremainder(angle-heading,2*PI);
            // Al virar en seco la rueda cambia de punto de apoyo. No arrastrar
            // una diagonal ficticia de lado a lado del vehículo.
            if(abs(turn)>min(.85,1.6*sqrt(len)))turn=0;
            double from=angle-turn;
            int pieces=max(1,(int)ceil(abs(turn)/.16));
            for(int side=0;side<2;side++){
                double offset=(side==0?-1:1)*tyre.center;
                double x0=x+offset*cos(from)-axle*sin(from),z0=z+offset*sin(from)+axle*cos(from);
                for(int i=1;i<=pieces;i++){
                    double t=i/(double)pieces,h=from+turn*t;
                    double x1=x+dx*t+offset*cos(h)-axle*sin(h),z1=z+dz*t+offset*sin(h)+axle*cos(h);
                    double length=hypot(x1-x0,z1-z0);
                    if(length>.0001){
                        strip(ground,tyre,a,b,x0,z0,x1,z1,length,sign,distance[side]+axle);
                        distance[side]+=length*sign;
                    }
                    x0=x1;z0=z1;
                }
            }
        }
        x=nx;y=ny;z=nz;heading=angle;previous=axles;
    }

    // Rasterizar en píxeles de 1/16 de bloque permite recortar cada cara sin que se
    // superpongan polígonos ni se extienda la huella sobre el vacío en las cornisas.
    private static void strip(Surface out,Tyre tyre,int a,int b,double x,double z,double endX,double endZ,
                              double length,int sign,double phase){
        double ux=(endX-x)/length,uz=(endZ-z)/length,w=tyre.width/2;
        int left=(int)floor((min(x,endX)-w)*16),right=(int)floor((max(x,endX)+w)*16);
        int start=(int)floor((min(z,endZ)-w)*16),end=(int)floor((max(z,endZ)+w)*16);
        for(int pz=start;pz<=end;pz++)for(int px=left;px<=right;px++){
            double rx=(px+.5)/16-x,rz=(pz+.5)/16-z;
            double side=abs(rx*uz-rz*ux),along=rx*ux+rz*uz;
            if(side>w||along<-.015625||along>length+.015625)continue;
            double tread=abs(IEEEremainder(phase+sign*along,tyre.pitch));
            int tone=tread<tyre.pitch*(tyre==TRACK?.31:.215)?108:42;
            out.dot(px,a,b,pz,side>w-.032?tone*3/4:tone);
        }
    }
}
