// Dos hojas de 24 píxeles arrancan y frenan al final de la guía. La máscara de cada
// bloque recorta la chapa móvil, sin estirar la pintura ni duplicar ventanillas.
export function compuerta({put,pic,shift}){
 const A='assets/mekorbital/',B='mekorbital:block/',id='compuerta_iss';
 const black=0x162027,dark=0x2f3b42,mid=0x62717a,steel=0x8999a0,
       trim=0xb3bfc1,paint=0xe0e5e3,white=0xf5f8f6,teal=0x21e9ae,amber=0xffb343;
 function texture(name,n,base,draw){
  const pix=Array.from({length:n},()=>Array(n).fill(base));
  const r=(x,y,w,h,c)=>{for(let j=y;j<y+h;j++)for(let i=x;i<x+w;i++)pix[j][i]=c;};
  function plate(x,y,w,h,hi,lo,fill){
   r(x,y,w,h,fill);r(x,y,w,1,hi);r(x,y,1,h,hi);r(x,y+h-1,w,1,lo);r(x+w-1,y,1,h,lo);
  }
  draw(r,plate);
  pic('block/'+name,n,n,(x,y)=>shift(pix[y][x],((Math.imul(87413,x+721*y)>>>4)%7)-3));
 }
 texture(id+'_hoja',64,dark,(r,plate)=>{
  for(const origin of [0,24]){
   const x=origin+3;
   plate(origin,0,24,48,steel,black,mid);
   plate(origin+1,1,22,46,white,dark,paint);
   plate(x,4,18,39,trim,white,0xd2dcdf);
   // Doble marco hermético, vidrio ahumado y reflejo de la luz de cabina.
   plate(x+1,10,16,13,white,mid,dark);
   plate(x+2,11,14,11,mid,black,0x172f3d);
   r(x+3,12,12,1,0x658599);r(x+3,13,12,2,0x305366);
   for(let i=0;i<6;i++)r(x+10-i,13+i,2,1,0x406782);
   r(x+1,26,16,2,0x375968);r(x+1,28,16,1,white);
   plate(x+2,32,14,8,steel,white,trim);
   for(let k=0;k<3;k++)r(x+4,34+k*2,10,1,mid);
   for(let i=0;i<4;i++){
    r(x+1+i,2,1,1,steel);r(x+13+i,2,1,1,steel);
    r(x+1+i,45,1,1,steel);r(x+13+i,45,1,1,steel);
   }
   const edge=origin===0?20:26;
   for(const y of [6,31])for(let i=0;i<8;i++)r(edge,y+i,2,1,i%4<2?dark:amber);
  }
  r(23,0,2,48,black);r(22,0,1,48,steel);r(25,0,1,48,steel);
 });
 const travelPx=[0,2,7,12,17,22,24];
 const alphabet={A:'25755',B:'65656',C:'74447',E:'74647',I:'72227',R:'65655'};
 function text(r,label,cx,y,sx,sy){
  let x=cx-(label.length*4-1)*sx/2;
  for(const c of label){
   for(let j=0;j<5;j++)for(let k=0;k<3;k++)
    if((alphabet[c][j]>>(2-k))&1)r(x+k*sx,y+j*sy,sx,sy,white);
   x+=4*sx;
  }
 }
 function arrows(r,cx,cy,opening,col){
  // Las flechas muestran la maniobra que ejecutará el mando.
  for(let s of [-1,1]){
   for(let i=0;i<=8;i++){
    let x=cx+s*(opening?20-i:5+i);
    r(x-2,cy-i-1,4,3,col);r(x-2,cy+i-1,4,3,col);
   }
   r(s<0?cx-19:cx+4,cy-1,15,3,col);
  }
 }
 for(let signal=0;signal<3;signal++){
  const col=signal===0?teal:signal===1?amber:0x85caff;
  function screen(r,plate){
   plate(0,0,64,64,trim,dark,steel);plate(2,2,60,60,black,mid,0x0a191e);
   for(const x of [5,46]){r(x,5,13,3,col);r(x,5,13,1,white);}
   r(23,5,18,3,mid);r(5,56,54,3,col);
   if(signal!==2){
    arrows(r,32,21,signal===1,col);
    text(r,signal===0?'CERRAR':'ABRIR',32,36,2,3);
   }else for(let i=0;i<5;i++)r(10+i*10,21,5,21,col);
  }
  texture(id+'_mando_'+signal,64,black,screen);
  // Al retraerse las hojas queda expuesta una pantalla completa en el canto.
  // Con el paso cerrado se ven los dos pulsadores que flanquean la junta.
  texture(id+'_perfil_'+signal,64,mid,(r,plate)=>{
   if(signal===0){screen(r,plate);return;}
   plate(20,0,24,64,dark,steel,black);
   for(const x of [0,44]){
    plate(x,0,20,64,white,dark,paint);
    plate(x+1,7,18,50,steel,white,black);
    r(x+3,10,14,4,col);r(x+3,50,14,4,col);
    plate(x+3,18,14,28,trim,dark,mid);
    r(x+4,19,12,25,black);
    for(let k=0;k<5;k++)for(const s of [-1,1])
     r(x+9+(x===0?-1:1)*(k-2),31+s*(4-k),3,2,col);
   }
  });
 }
 // Dos rieles verticales, uno a cada lado del paso. Se leen de frente y al
 // girar sobre el umbral sin ocupar parte del ancho útil.
 texture(id+'_guia',32,paint,(r,plate)=>{
  plate(9,0,14,32,steel,dark,black);
  r(11,0,2,32,mid);r(19,0,2,32,mid);
  for(const x of [0,23]){
   plate(x,0,9,32,white,steel,paint);
   plate(x+1,3,7,26,steel,white,black);
   r(x+3,5,3,22,teal);r(x+4,6,1,20,white);
  }
 });
 const variants={},models=new Set();
 function build(name,fill){
  if(models.has(name))return;
  models.add(name);
  const textures={particle:B+'mat_armor'},elements=[];
  function box(x,y,z,X,Y,Z,face,edge=face,uv=[0,0,16,16],glow=false,flip=false){
   const faces={};
   for(const dir of ['north','south','west','east','up','down']){
    const front=dir==='north'||dir==='south',key=front?face:edge;
    textures[key]=B+key;
    const back=flip==='texto'?[16-uv[2],uv[1],16-uv[0],uv[3]]:[uv[2],uv[1],uv[0],uv[3]];
    faces[dir]={texture:'#'+key,uv:front?(flip&&dir==='north'?back:uv):[0,0,16,16]};
   }
   elements.push({from:[x,y,z],to:[X,Y,Z],faces,...(glow?{shade:false,forge_data:{block_light:15,sky_light:15}}:{})});
  }
  fill(box);
  put(A+'models/block/'+name+'.json',{parent:'minecraft:block/block',textures,elements});
 }
 function jamb(row,signal){
  const name=id+'_marco_'+row+(row===1?'_'+signal:'');
  build(name,box=>{
   box(2,0,0,14,16,16,'mat_skin','mat_armor');
   const profile=row===1?id+'_perfil_'+signal:id+'_guia';
   box(0,0,0,2,16,16,'mat_dk',profile,undefined,true);
   box(14,0,0,16,16,16,'mat_dk',profile,undefined,true);
  });
  return name;
 }
 function leaf(column,row,travel){
  const origin=16*(column-1),w=travelPx[travel];
  const empty=w<=Math.min(origin,32-origin);
  const name=empty?id+'_libre'+(row===1&&column===2?'':'_'+column+'_'+row):id+'_hoja_'+column+'_'+row+'_'+travel;
  build(name,box=>{
   // Labios de la guía y pilotos desplazados hacia el paso para que también
   // se vean en la aproximación frontal. El pulsador ocupa todo el canto central.
   if(column!==2&&row!==1){
    const u=column===1?0:14;
    for(const z of [1,12]){
     box(u,0,z,u+2,16,z+3,'mat_dk','mat_armor');
     box(u+.42,1,z-.08,u+1.58,15,z+3.08,'mat_lime','mat_lime',undefined,true);
    }
   }
   if(row!==1){
    const y=row===0?0:15.25;
    box(0,y,4.1,16,y+.75,4.9,'mat_dk','mat_alloy');
    box(0,y,11.1,16,y+.75,11.9,'mat_dk','mat_alloy');
   }
   for(const left of [true,false]){
    const x=Math.max(origin,left?0:48-w),X=Math.min(origin+16,left?w:48);
    if(x>=X)continue;
    const off=left?24-w:w-24,v=4*(2-row);
    box(x-origin,0,5,X-origin,16,11,id+'_hoja','mat_dk',[(x+off)/4,v,(X+off)/4,v+4],false,true);
    if(row===1){
     // El rótulo se divide en el límite de cada bloque, pero se desplaza
     // unido a la hoja. La cara opuesta conserva la lectura de izquierda a derecha.
     const start=(left?4:28)-off,a=Math.max(x,start),b=Math.min(X,start+16);
     if(a<b)box(a-origin,.4,4.82,b-origin,10.2,11.18,id+'_mando_'+(travel===6?1:2),
                  'mat_dk',[a-start,0,b-start,16],true,'texto');
    }
   }
  });
  return name;
 }
 for(let phase=0;phase<12;phase++)for(let column=0;column<5;column++)for(let row=0;row<3;row++){
  const travel=Math.min(phase,12-phase);
  const model=column===0||column===4?jamb(row,phase===0?0:phase===6?1:2):leaf(column,row,travel);
  for(const [i,facing] of ['north','east','south','west'].entries()){
   variants['column='+column+',facing='+facing+',phase='+phase+',row='+row]={model:B+model,y:i*90};
  }
 }
 put(A+'blockstates/'+id+'.json',{variants});
 put(A+'models/item/'+id+'.json',{parent:'minecraft:block/cube_all',textures:{all:B+id+'_mando_0'}});
}
