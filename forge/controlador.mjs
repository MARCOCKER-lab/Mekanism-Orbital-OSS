// El controlador queda al ras de la plataforma. El bisel a 45° permite leer
// el visor tanto de pie sobre la losa como desde el frente de servicio.
export function controlador({tex,put}){
 const ink=0x14171a,black=0x1c2023,graphite=0x2d3237,iron=0x42484d,
       steel=0x646c72,edge=0x889297,alloy=0xaeb7b9,shine=0xdde3e2;
 const bronze=0xae6425,amber=0xf1ac39;
 const panel=(name,paint)=>tex('mat_'+name,iron,paint,32,32,2);
 function bolt({r,px},x,y){
   r(x,y,2,2,ink);
   px(x,y,steel);px(x+1,y+1,edge);
 }
 function casing({r,rim}){
   rim(0,0,32,32,steel,ink,graphite);
   rim(1,1,30,30,alloy,black,iron);
   rim(2,2,28,28,edge,graphite,steel);
   for(const x of [1,28]){
     r(x,2,3,28,iron);r(x,2,1,28,edge);r(x+2,2,1,28,black);
   }
 }
 function fins({r},x,y,w,n){
   r(x,y,w,n*2+1,ink);
   for(let i=0;i<n;i++){
     r(x,y+i*2,w,1,iron);r(x,y+i*2,w-1,1,steel);
   }
 }
 panel('launch_side',ops=>{
   const {r,rim}=ops;casing(ops);
   rim(4,1,24,30,edge,black,steel);
   rim(5,5,22,22,iron,edge,graphite);
   rim(7,7,18,18,ink,iron);
   for(const x of [2,28]){
     for(const y of [2,28])bolt(ops,x,y);
     for(const y of [9,20])r(x-1,y,3,2,edge);
   }
   for(const y of [2,27])fins(ops,8,y,16,1);
 });
 // Tapa con dos disipadores y marcas de eje hacia el centro de la plataforma.
 panel('stack',ops=>{
   const {r,rim}=ops;casing(ops);
   rim(2,1,28,24,edge,ink,iron);
   rim(7,7,18,18,ink,black);
   for(const x of [2,25]){
     fins(ops,x,7,5,8);
     r(x,3,5,2,graphite);
     bolt(ops,x+1,3);
   }
   for(const x of [8,20]){
     r(x,3,4,2,bronze);r(x,3,4,1,amber);
   }
   for(let i=0;i<3;i++)for(const x of [15-i,16+i]){
      r(x,2+i,1,2,alloy);r(x,2+i,1,1,shine);
   }
 });
 panel('launch_face',ops=>{
   const {r,rim,px}=ops;casing(ops);
   r(2,7,28,2,ink);r(3,7,26,1,edge);
   rim(9,9,14,14,ink,black,graphite);
   rim(3,23,26,8,graphite,edge,ink);
   // Teclas mecánicas y pulsador protegido en la bandeja inferior.
   for(const x of [5,9,13,17]){
     rim(x,25,3,4,steel,black,iron);r(x,26,3,2,edge);
     r(x,26,2,1,alloy);r(x,24,2,1,iron);
   }
   for(const x of [21,27]){r(x,24,1,6,bronze);r(x,24,1,4,amber);}
   rim(22,25,5,4,0xfb8750,0x702816,0xba4123);r(23,26,3,1,0xe45f35);
   for(const x of [1,29])for(const y of [8,27])bolt(ops,x,y);
   // Los símbolos coinciden con ambas mitades de la toma mixta.
   for(const x of [3,23]){
     rim(x,9,6,14,alloy,graphite,edge);rim(x+1,11,4,10,iron,steel,black);
     r(x+1,10,4,1,steel);r(x+1,20,4,1,x===3?0x269eac:bronze);
   }
   r(5,14,2,4,0x289eb6);r(4,16,4,2,0x289eb6);r(5,18,2,1,0x207b94);
   px(5,13,0x68dbe8);px(5,16,0xacffff);
   for(const [x,y] of [[26,13],[24,16],[26,17]]){
     r(x,y,2,2,0xd7793f);px(x,y,0xffbb74);
   }
 });
 // Gráfico fijo de trayectoria. Las marcas de estado reales están en el menú.
 tex('mat_launch_plot',ink,({r,px,rim})=>{
   rim(0,0,48,16,edge,black,graphite);
   rim(1,1,46,14,ink,iron,0x091b1d);
   for(let x=4;x<45;x+=4)r(x,2,1,12,0x0f2c2c);
   for(const y of [4,8,12])r(2,y,44,1,0x10302e);
   // Borde terrestre, atmósfera y ruta ascendente.
   for(let x=2;x<=15;x++){
     const y=9+Math.round((x-5)**2*.04);
     r(x,y,1,14-y,0x165068);px(x,y,0x3cbdd1);
   }
   r(3,11,5,2,0x228e86);r(5,12,5,2,0x25877c);r(11,12,2,1,0x78c2c7);
   for(let x=9;x<34;x++){
     const y=4+Math.round((x-29)**2/80);
     if(x<24||x%3!==0)px(x,y,x<24?0x43e9ac:0x21936b);
   }
   r(8,8,3,3,0x269e78);px(9,9,0xeaffee);
   // Nave y referencia de inserción.
   const sprite=['      AA','    ABBA','   ABBA ',' AAAAB  ','  AAB   ','   A    '];
   sprite.forEach((row,y)=>[...row].forEach((c,x)=>{
     if(c!==' ')px(x+17,y+2,c==='A'?0xa2ffdd:0x32b892);
   }));
   r(17,8,2,1,amber);px(16,9,bronze);
   r(32,3,3,3,0x51dfac);px(33,4,ink);
   for(let i=0;i<3;i++){
     r(37,3+i*4,7,2,0x183f3c);
     r(37,3+i*4,[6,4,3][i],2,[0x54e8ac,0x259879,amber][i]);
   }
   r(29,11,5,1,0x28675a);r(24,11,4,1,0x23493f);
 },48,16,1);

 const elements=[],textures={};
 const material=name=>{
   textures[name]='mekorbital:block/mat_'+name;
   return '#'+name;
 };
 // Plano recortado del atlas, con UV en unidades de bloque. La tapa y el
 // frente comparten el límite exacto del visor y las seis tomas quedan libres.
 function plane(side,p,uv,name,extra={}){
   const [x,y,X,Y]=uv;
   const [from,to]={
     up:[[x,p,y],[X,p,Y]],down:[[x,p,16-Y],[X,p,16-y]],
     north:[[16-X,16-Y,p],[16-x,16-y,p]],south:[[x,16-Y,p],[X,16-y,p]],
     west:[[p,16-Y,x],[p,16-y,X]],east:[[p,16-Y,16-X],[p,16-y,16-x]]
   }[side];
   elements.push({from,to,faces:{[side]:{texture:material(name),uv}},...extra});
 }
 for(const d of ['north','east','west','down','up']){
   const p=d==='east'||d==='up'?16:0,name=d==='up'?'stack':'launch_side';
   for(const rect of [[0,0,16,4],[0,4,4,12],[12,4,16,12],[0,12,16,d==='up'?12.5:16]])
     plane(d,p,rect,name);
 }
 for(const x of [0,15]){
   plane('up',16,[x,12.5,x+1,16],'stack');
   plane('south',16,[x,0,x+1,3.5],'launch_face');
 }
 for(const rect of [[0,3.5,16,5],[0,5,5,11],[11,5,16,11],[0,11,16,12],[0,15,16,16],[0,12,2,15],[14,12,16,15]])
   plane('south',16,rect,'launch_face');
 // Bandeja de pulsadores retraída medio píxel y cantos de ambas cavidades.
 plane('south',15.5,[2,12,14,15],'launch_face');
 for(const [d,x] of [['east',2],['west',14]]){
   plane(d,x,d==='east'?[0,12,.5,15]:[15.5,12,16,15],'wire');
   plane(d,d==='east'?1:15,d==='east'?[0,0,3.5,3.5]:[12.5,0,16,3.5],'dk');
 }
 plane('up',1,[2,15.5,14,16],'alloy');
 plane('down',4,[2,0,14,.5],'dk');
 // rescale mantiene la altura proyectada en 3,5 y lleva el borde alto a z=12,5.
 elements.push({
   from:[1,12.5,16],to:[15,16,16],
   rotation:{origin:[8,12.5,16],axis:'x',angle:-45,rescale:true},
   faces:{south:{texture:material('launch_plot'),uv:[0,0,16,16]}},
   shade:false,forge_data:{block_light:10,sky_light:10}
 });
 put('assets/mekorbital/models/block/controlador.json',{parent:'minecraft:block/block',textures,elements});
}
