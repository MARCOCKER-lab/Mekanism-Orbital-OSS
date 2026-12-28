// Materiales del reactor. Los puertos de la dependencia se aplican en conexiones.mjs.
export function methanation({tex,model}){
 const black=0x141618, graphite=0x292b2d, seam=0x393b3e, steel=0x575b5e,
   gray=0x797c80, bright=0xa7acae, copper=0xb3733c, brass=0xeca755, mint=0x68ffc4;
 const mat=(id,bg,draw,w=16,h=16)=>tex('mat_reactor_'+id,bg,draw,w,h,2);

 // El fondo de la cámara también muestra la vasija en el inventario y a distancia.
 // En el mundo la versión animada, más grande, ocupa el volumen entre éste y el marco.
 tex('mat_chem',black,({r})=>{
   r(9,6,14,20,0x1d2326);
   for(const y of [8,21]){
     r(8,y,16,3,seam);r(8,y,16,1,steel);
     r(13,y-1,6,5,graphite);
   }
   r(12,10,8,12,graphite);r(13,10,1,12,steel);r(18,10,1,12,seam);
   for(const y of [9,21]){
     r(12,y,8,2,steel);r(13,y,5,1,gray);
   }
   for(const y of [12,18]){r(12,y,8,2,0x7b482f);r(13,y,5,1,copper);}
   r(14,15,4,2,0x216556);r(14,15,3,1,mint);
 },32,32,2);
 mat('lock',seam,({r,rim,px})=>{
   rim(0,0,8,8,gray,black,steel);
   rim(1,1,6,6,bright,seam,gray);
   rim(2,2,4,4,graphite,bright,black);r(3,3,2,2,steel);px(3,3,gray);
 },8,8);
 mat('feed',black,({r})=>{
   r(0,1,4,14,0x154247);r(1,1,2,14,0x2b7376);r(1,1,1,14,0x32a5af);
   for(const y of [0,14]){r(0,y,4,2,steel);r(0,y,4,1,gray);}
 },4,16);
 mat('socket',black,({r})=>{
   r(1,0,14,2,0x213b37);r(1,0,1,2,0x328f75);r(1,0,1,1,mint);
   for(let x=3;x<15;x+=3)r(x,0,1,2,graphite);
 },16,2);
 mat('rail',seam,({r})=>{
   r(0,0,16,1,gray);r(1,1,14,1,steel);r(0,3,16,1,black);
   for(const x of [1,13]){r(x,1,2,2,graphite);r(x,1,2,1,gray);}
 },16,4);
 mat('jacket',steel,({r})=>{
   r(0,0,1,16,gray);r(3,0,1,16,graphite);
   for(const y of [2,12]){r(0,y,4,2,copper);r(0,y,4,1,brass);}
 },4,16);
 model('nucleo',b=>{
   const full={full:true};
   b(0,0,0,16,16,12.5,{all:'cast',south:'chem'},full);
   // Dos montantes empotrados. Las ventanas de caudal terminan en z=15.5.
   for(const x of [0,12]){
     for(const y of [0,12])
       b(x,y,12.5,x+4,y+4,16,{all:'wire',south:'reactor_lock'});
     b(x+1,4,12.5,x+3,12,15.5,{all:'dk',south:'reactor_feed'});
     for(const u of [x,x+3])
       b(u,4,12.5,u+1,12,15.875,{all:'dk',south:'reactor_jacket'});
   }
   // Los indicadores de avance y temperatura quedan detrás de los labios del marco.
   for(const y of [0,13]){
     b(4,y,12.5,12,y+1,16,{all:'wire',south:'reactor_rail'});
     b(4,y+1,12.5,12,y+2,15.5,{all:'dk',south:'reactor_socket'});
     b(4,y+2,12.5,12,y+3,16,{all:'wire',south:'reactor_rail'});
   }
 });

 // Envolvente 3×3×3. Estos tres modelos sólo sustituyen los perfiles de la
 // estructura en la malla del reactor. Las tapas de las conexiones siguen libres.
 mat('end',graphite,({r,rim,px})=>{
   rim(0,0,16,16,steel,black,graphite);rim(1,1,14,14,gray,seam,steel);
   rim(2,2,12,12,0x676b6d,0x505356,0x5b6063);
   for(const x of [2,13])for(const y of [2,13])px(x,y,seam);
   r(6,2,4,1,seam);
 });
 mat('guard',seam,({r,rim})=>{
   rim(0,0,16,4,gray,black,steel);r(1,1,14,1,0x686c6f);
   for(const x of [2,12])r(x,1,2,2,graphite);
 },16,4);
 mat('brace',graphite,({r,rim,px})=>{
   rim(0,0,16,12,steel,black,seam);
   rim(1,1,14,10,gray,graphite,0x484c50);rim(3,2,10,8,black,gray,graphite);
   for(const y of [3,5,7]){r(4,y,8,1,0x171a1d);r(4,y+1,8,1,steel);}
   for(const x of [2,13])for(const y of [2,9])px(x,y,black);
 },16,12);
 mat('band',graphite,({r})=>{
   r(0,0,16,1,gray);r(0,15,16,1,black);
   for(const y of [1,12]){
     r(0,y,16,3,steel);r(0,y,16,1,0x6b7074);r(0,y+2,16,1,seam);
   }
   r(0,5,16,6,black);r(0,6,16,4,0x232829);r(0,9,16,1,0x384547);
   for(const x of [1,13]){r(x,4,2,8,steel);r(x,4,1,8,gray);}
   r(4,6,8,4,0x153a35);r(5,7,6,2,0x53a48f);r(5,7,6,1,mint);
 });
 mat('column',graphite,({r})=>{
   for(const x of [0,13]){
     r(x,0,3,16,seam);r(x+1,0,1,16,steel);
   }
   for(const x of [3,8]){
     r(x,0,5,16,black);r(x+1,0,3,16,steel);
     r(x+1,0,1,16,gray);r(x+2,0,1,16,bright);
   }
   for(const y of [1,12]){
     r(2,y,12,3,0x493427);r(2,y,12,2,copper);r(3,y,10,1,brass);
   }
 });
 const sides=(material,cap='reactor_end')=>({
   north:'reactor_'+material,south:'reactor_'+material,west:'reactor_'+material,east:'reactor_'+material,
   up:cap,down:cap
 });
 model('reactor_corner',b=>{
   // Placas de sujeción salientes sin rebasar el volumen de colisión.
   b(0,0,0,16,3,16,sides('guard'));
   b(.25,3,.25,15.75,13,15.75,sides('brace'));
   b(0,13,0,16,16,16,sides('guard'));
 });
 model('reactor_beam',b=>b(0,0,0,16,16,16,sides('band')));
 model('reactor_riser',b=>b(0,0,0,16,16,16,sides('column')));
}
