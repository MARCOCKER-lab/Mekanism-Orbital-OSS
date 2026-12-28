// Piezas de montaje y obra lunar. Comparte la paleta del taller.
export function variety({pic,put,shift,blocks}){
 // Cuatro placas de regolito y una cuaderna forman un cimiento. Las juntas
 // de compactación siguen visibles entre los montantes del cimiento.
 function surface(id,paint){
  pic('block/mat_'+id,16,16,(x,y)=>{
   const u=Math.min(x,15-x),v=Math.min(y,15-y);
   const grain=(Math.imul(x*413+y*97+x*y*499,1597334677)>>>16)%9-4;
   return shift(paint(x,y,u,v),grain);
  });
 }
 function regolith(x,y){
  const bands=[0xb4b3b4,0x919195,0x8b8c90,0x67686e];
  return shift(bands[y%4],((x>>2)+(y>>2))%2?3:-2);
 }
 surface('placa_canto',regolith);
 surface('placa_cara',(x,y,u,v)=>{
  if(!u||!v)return x===15||y===15?0x696970:0xb6b6b7;
  if(u===2&&v===2)return 0x78787d;
  const aggregate=(x*3+y*11+(x>>1)*(y>>1))%19;
  return aggregate<2?0x8a8b8e:aggregate===8?0xababae:0x97979b;
 });
 surface('cimiento_canto',(x,y,u,v)=>{
  if((u===1||u===2)&&(v===2||v===3))return u===1&&v===2?0xdddeda:0x303337;
  if(!v||!u||u===3)return 0x393b3e;
  if(v===1||u===1)return 0x9da3a3;
  if(u===2)return 0x63686b;
  return shift(regolith(x,y),-19);
 });
 surface('cimiento_cara',(x,y,u,v)=>{
  if(!u||!v)return 0x383b3c;
  if(u===2&&v===2)return 0x292c2d;
  if(u===1||v===1)return 0xa1a6a6;
  if(u<3||v<3)return 0x616768;
  if(u===v&&u<5)return 0x4b5154;
  if(u+v>=13)return 0x24282a;
  if(u>=4&&v>=4&&u+v>=10)return u+v===10?0x575d60:0xb1b5b5;
  return 0x808184;
 });
 surface('panel_blanco',(x,y,u,v)=>{
  if(!u||!v)return x===15||y===15?0xa6afb0:0xf1f4ed;
  if(u===2&&v===2)return 0x868e90;
  if(v===1&&u>=5)return 0xc0c9ca;
  if(v===2&&u>=5)return 0xf4f7ef;
  return 0xdfe5e2;
 });
 surface('revestimiento',(x,y,u,v)=>{
  if(!u||!v)return 0x5b5f61;
  if(u===2&&v===2)return 0x45494b;
  if(u+v<=5)return 0x83898c;
  if(u===1||v===1)return x>13||y>13?0x92999b:0xc3c8ca;
  if((v===3&&u>=5)||(u===3&&v>=5))return 0x91989a;
  return 0xadb2b3;
 });

 const dirs=['north','south','east','west','up','down'];
 function model(id,particle,build){
  if(!blocks.includes(id))return;
  const path='mekorbital:block/mat_',textures={particle:path+particle},elements=[];
  function box(x,y,z,X,Y,Z,mat,opts={}){
   const faces={};
   for(const d of dirs){
    const src=typeof mat==='string'?mat:mat[d]??mat.all;
    if(!src)continue;
    textures[src]=path+src;
    const w=d==='west'||d==='east'?Z-z:X-x,h=d==='up'||d==='down'?Z-z:Y-y;
    faces[d]={texture:'#'+src,uv:opts.full||mat[d]?[0,0,16,16]:[0,0,w,h]};
   }
   const el={from:[x,y,z],to:[X,Y,Z],faces};
   if(opts.rot)el.rotation=opts.rot;
   if(opts.lit){el.shade=false;el.forge_data={block_light:15,sky_light:15};}
   elements.push(el);
  }
  build(box);
  put('assets/mekorbital/models/block/'+id+'.json',{parent:'minecraft:block/block',textures,elements});
 }
 const full={full:true};
 for(const id of ['placa','cimiento']){
  const face=id+'_cara',edge=id+'_canto';
  model(id,edge,b=>b(0,0,0,16,16,16,{up:face,down:face,all:edge},full));
 }
 for(const id of ['panel_blanco','revestimiento'])model(id,id,b=>b(0,0,0,16,16,16,id));
 model('orb_aerador','slot',b=>b(0,0,0,16,16,16,{up:'vent',down:'cast',all:'slot'}));

 // Los perfiles de las torres se repiten verticalmente. El desfase entre
 // diagonales evita caras coincidentes incluso en el cruce de las riostras.
 for(const id of ['estructura','orb_celosia']){
  const mast=id==='orb_celosia';
  model(id,mast?'white':'alloy',b=>{
   for(const y of [0,14])b(0,y,0,16,y+2,16,mast?'bolt':'wire');
   for(const x of [0,13])for(const z of [0,13])b(x,2,z,x+3,14,z+3,mast?'white':'alloy');
   if(mast)b(6,2,6,10,14,10,'wire');
   for(const edge of [2,12])for(const angle of [-45,45]){
    const d=edge+Math.sign(angle)*.125;
    const rot=axis=>({rot:{origin:[8,8,8],axis,angle,rescale:false}});
    b(7,0,d,9,16,d+2,mast?'trim':'bolt',rot('z'));
    b(d,0,7,d+2,16,9,mast?'trim':'bolt',rot('x'));
   }
  });
 }
 // Los brazos solares se montan a lo largo de X y los puentes entre brazos
 // a lo largo de Z. Los extremos tienen que empalmar sobre ambos ejes.
 model('bastidor','trim',b=>{
  for(const y of [0,13])for(const q of [0,13]){
   b(0,y,q,16,y+3,q+3,'trim');b(q,y,3,q+3,y+3,13,'trim');
  }
  for(const x of [0,13])for(const z of [0,13])b(x,3,z,x+3,13,z+3,'bolt');
  b(0,6,6,16,10,10,'wire');
  b(6,6,0,10,10,6,'wire');b(6,6,10,10,10,16,'wire');
  for(const y of [3,10])b(6,y,0,10,y+3,16,'alloy');
 });
 // Cabrestante central, tambor de cable y poleas laterales.
 model('grua','stripe',b=>{
  b(0,0,0,16,2,16,'wire');
  b(0,14,0,16,16,16,{up:'cast',all:'stripe'});
  for(const x of [1,12]){
   b(x,2,2,x+3,14,14,{all:'stripe',east:'hazard',west:'hazard'});
   b(x===1?0:15,5,5,x===1?1:16,11,11,'dk');
  }
  for(const x of [4,11])b(x,3,3,x+1,13,13,'alloy');
  for(const x of [5,7,9]){
   b(x,3.75,3.75,x+1,12.25,12.25,'bolt');
   b(x+1,4,4,x+2,12,12,'wire');
  }
 });
 model('apoyo','alloy',b=>{
  b(0,0,0,16,3,16,{up:'cast',all:'wire'});
  b(2,3,2,14,7,14,'alloy');
  b(1,7,1,15,9,15,'stripe');
  for(const x of [3,9])for(const z of [3,9])b(x,9,z,x+4,13,z+4,'trim');
  b(0,13,0,16,16,16,{up:'cast',all:'dk'});
 });
 model('adaptador_ligero','trim',b=>{
  b(0,0,0,16,2,16,'wire');
  b(1,2,1,15,5,15,'alloy');b(2,5,2,14,9,14,'trim');
  b(3,9,3,13,12,13,'wire');b(2,12,2,14,13,14,'stripe');
  for(const z of [2,11])b(2,13,z,14,16,z+3,'white');
  for(const x of [2,11])b(x,13,5,x+3,16,11,'white');
 });
 model('estante','alloy',b=>{
  for(const x of [0,14])for(const z of [0,14])b(x,0,z,x+2,16,z+2,'alloy');
  for(const y of [0,7,14]){
   b(0,y,2,16,y+2,14,'wire');
   for(const z of [0,14])b(2,y,z,14,y+2,z+2,y===14?'stripe':'bolt');
  }
  for(const x of [2,6,10])b(x,2,3,x+3,6,13,'trim');
  b(2,9,3,14,10,13,'alloy');b(3,10,4,13,11,12,'bolt');
  b(3,11,4,13,12,12,'trim');
 });
 // Dos bandas de guiado dentro de la silueta seleccionable de la pasarela.
 model('orb_luz_ruta','wire',b=>{
  b(4,0,4,12,2,12,'wire');b(6,2,6,10,9,10,'bolt');
  for(const y of [9,13]){
   b(5,y,5,11,y+1,11,'wire');
   b(6,y+1,6,10,y+3,10,'glow',{lit:true});
  }
  b(6,12,6,10,13,10,'wire');
 });
}
