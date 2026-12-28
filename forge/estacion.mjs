// Mantas fotovoltaicas, disipadores, celosía y aislamiento de la ISS.
// Las láminas se extienden en XZ. Las barras de cobre siguen el eje del mástil (Z).
export function stationArt({pic,put,shift,blocks,items}){
 const ns='mekorbital:block/',dir='assets/mekorbital/models/block/';
 const directions=['north','south','east','west','up','down'];
 const surface=(name,fn,grain=0)=>{
  pic('block/iss_'+name,16,16,(x,y)=>{
   const tone=fn(x,y,Math.min(x,15-x),Math.min(y,15-y));
   const d=(Math.imul(x*4373+y*193+17*x*y,1597334677)>>>16)%(2*grain+1);
   return shift(tone,d-grain);
  });
 };

 // Dos columnas de células por bloque. El borde compartido se dibuja una
 // sola vez para que la retícula continúe al repetir el paño de 5 × 30.
 for(const sun of [true,false]){
  const swatch=sun
   ?[0xc77a27,0xda8b2e,0xcb7b26,0xd3892f]
   :[0x192440,0x202c48,0x1b2540,0x222944];
  surface(sun?'oro':'azul',(x,y)=>{
   const u=x%8,v=y%8;
   if(!u&&!v)return sun?0xffe197:0xdee4de;
   if(!u)return sun?0xffcd65:0x98a3b5;
   if(!v)return sun?0xf6af4d:0x818fa5;
   if(u===1)return sun?0x9e521e:0x0e152a;
   if(v===1)return sun?0xb96720:0x121d34;
   if(u===4)return sun?0xe79b42:0x3b4963;
   const base=swatch[(x>>3)+2*(y>>3)];
   return shift(base,(v%2?2:-4)+(u===7?6:0));
  });
 }
 surface('canto',(x,y,u)=>{
  if(u===1||u===6)return y%2?0x757476:0xefdfb8;
  return y%2?0x3b4048:0x959da3;
 });
 surface('radiador',(x,y,u,v)=>{
  if(!u)return x?0xabb7c2:0x6d7885;
  if(!y)return u===2?0x5a6c75:0xa9b9c3;
  if(v===1&&u===2)return 0x7c8e98;
  if(u===1)return 0xf9fbf5;
  if(x%4===0)return 0xcad5dc;
  return x%4===1?0xf0f4f4:0xe4eaeb;
 },2);
 surface('intercambiador',(x,y,u,v)=>{
  if(!u||!v)return 0x88969f;
  if(u===v&&u===2)return 0x42535f;
  if((x===4||x===11)&&v>=3||v===3&&u>=4)return 0x95a6b1;
  if((x===5||x===12)&&v>=4||v===4&&u>=5)return 0xeaf1ee;
  return 0xbfcbd0;
 },2);
 surface('larguero',(x,y)=>{
  if(y===7||y===8)return x%4===0?0x555d68:0x898f9a;
  return [0x637181,0xd9dcda,0xa5adb2,0x717b85][x%4];
 });
 surface('rodamiento',(x,y,u,v)=>{
  const r=Math.hypot(x-7.5,y-7.5);
  if(r>=7.7)return u===1&&v===1?0x424953:0xadb6b9;
  if(r>=6.5)return 0x353e47;
  if(r>=5.1)return u===v||x===7||y===7?0x58606a:0xd5dad8;
  if(r>=4.4)return 0x717d83;
  if(r>=3)return y<8?0xc3cacc:0x90999e;
  return r<1.6?0x252f3b:0x555f6a;
 },2);
 surface('cable',(x,y)=>{
  const insulator=y%8;
  if(x===1||x===14)return insulator===1?0x464b51:0xa0a9ac;
  return [0x3e4852,0x777f84,0x6b7482,0x414d58,0x252d36,0x9e9277,0x645b50,0x282f39][insulator];
 });

 // Costuras de la manta térmica, paneles de servicio y anillos de presión.
 surface('manta',(x,y,u,v)=>{
  if(!u||!v)return x===15||y===15?0xb9c1c4:0xf1f5ef;
  if(u===1&&v===1)return 0x919fa7;
  if((u===2&&v>=5)||(v===2&&u>=5))return 0xd3dadd;
  if(u+v===5)return 0xeef2ee;
  return u>2&&v>2?0xe4e8e5:0xdce2df;
 },3);
 surface('aislante',(x,y,u,v)=>{
  if(!u||!v)return x===15||y===15?0xabb4ba:0xedf2ed;
  if(u===1&&v===2)return 0x77858c;
  if(u===2&&v===2)return 0xc1c9ca;
  if(v===1&&u>=5)return y===1?0xb7bec1:0xcbd3d6;
  if(v===2&&u>=5)return y===2?0xe8ece9:0xf1f4ef;
  return y<11?0xd6dcdb:0xd2d9d9;
 },2);
 surface('casco',(x,y,u,v)=>{
  if(!u||!v)return x===15||y===15?0x79858b:0xdce1df;
  if(u===1&&v===1)return 0x606f78;
  if(u===2&&v===1)return 0xe8ece8;
  if(y===11)return 0x848f96;
  if(y===12)return 0xdee4e3;
  return shift(0xb6bfc1,[1,4,-1,0][y%4]);
 },2);
 surface('chasis',(x,y,u,v)=>{
  if(!u||!v)return 0x47515b;
  if(u===2&&v===2)return 0x323941;
  if(u===2&&v===3)return 0xdfe5e6;
  if(u===1||v===1)return x>13||y>13?0x717e87:0xcfd6d8;
  if(u<4)return 0x88949a;
  if(u===4)return 0x606c74;
  return [0xb0babc,0xe2e6e3,0xd9dddd][u-5];
 },2);
 surface('costilla',(x,y,u,v)=>{
  if(!u)return x===0?0xc2cacc:0x535d65;
  if(u===1)return 0x72808a;
  if(u===2&&v===2)return 0x38434b;
  if(!v)return 0x606c73;
  if(v===1)return y===1?0xd6dcdb:0x8b969d;
  return [0,0,0x939ea3,0xbcc5c7,0x6b7883,0x454f59,0x9ca8ad,0xbac3c6][u];
 },2);
 surface('aro',(x,y,u,v)=>{
  if(!u)return 0x515c66;
  if(u===2&&(y===1||y===6||y===11))return 0x3a454d;
  if(u===3&&(y===1||y===6||y===11))return 0xbfc9ce;
  return u===1?0xabb4b9:0x7c8890;
 },2);

 // Los materiales sin prefijo de la estación provienen del atlas del taller.
 // La luz mínima por cara conserva el contraste a medianoche orbital sin
 // emitir luz de bloque que altere la iluminación de las habitaciones.
 function model(key,particle,build){
  if(!blocks.includes(key))return;
  const asset=s=>ns+(s.startsWith('iss_')?'':'mat_')+s;
  const textures={particle:asset(particle)},elements=[];
  function b(x,y,z,X,Y,Z,mat,opt={}){
   const faces={};
   for(const d of directions){
    const src=typeof mat==='string'?mat:mat[d]??mat.all;
    if(!src)continue;
    textures[src]=asset(src);
    const w=d==='east'||d==='west'?Z-z:X-x,h=d==='up'||d==='down'?Z-z:Y-y;
    const face={texture:'#'+src,uv:opt.full||src==='iss_rodamiento'?[0,0,16,16]:[0,0,w,h]};
    const light=opt.light?.[d]??opt.light?.all;
    if(light)face.forge_data={block_light:light,sky_light:15,ambient_occlusion:false};
    faces[d]=face;
   }
   const box={from:[x,y,z],to:[X,Y,Z],faces};
   if(opt.flat)box.shade=false;
   if(opt.rot)box.rotation=opt.rot;
   elements.push(box);
  }
  build(b);
  put(dir+key+'.json',{parent:'minecraft:block/block',textures,elements});
 }
 const steel={light:{all:10}},shell={light:{all:11}};
 for(const gold of [true,false]){
  const top=gold?'iss_oro':'iss_azul',under=gold?'iss_azul':'iss_oro';
  model('orb_ala_'+(gold?'oro':'azul'),top,b=>{
   b(0,7,0,16,9,16,{up:top,down:under,all:'iss_canto'},
     {flat:true,light:{up:gold?15:13,down:gold?13:15,all:9}});
  });
 }
 model('orb_radiador_iss','iss_radiador',b=>{
  b(0,7,0,16,9,16,{up:'iss_radiador',down:'iss_intercambiador',all:'iss_canto'},
    {flat:true,light:{up:14,down:11,all:10}});
 });
 model('orb_larguero','iss_larguero',b=>{
  b(6,6,0,10,10,16,{up:'iss_larguero',down:'iss_larguero',all:'alloy'},steel);
  for(const x of [0,10])b(x,7,7, x+6,9,9,'bolt',steel);
 });
 // Rodamiento con eje Z y conectores al larguero. Sirve también de unión
 // entre la viga y la franja central de cada radiador.
 model('orb_giro_iss','iss_rodamiento',b=>{
  b(0,3,4,16,13,12,{up:'iss_chasis',all:'alloy'},steel);
  for(const z of [1,12]){
   b(2,2,z,14,14,z+3,{north:'iss_rodamiento',south:'iss_rodamiento',all:'trim'},shell);
   b(4,14,z,12,15,z+3,'wire',steel);
  }
  for(const z of [0,15])b(5,5,z,11,11,z+1,'wire',steel);
  b(4,13,4,12,15,12,'white',shell);
  b(6,15,5,10,16,11,'stripe',steel);
  b(3,0,4,13,3,12,'wire',steel);
 });
 model('orb_nucleo_solar','iss_casco',b=>{
  b(0,2,2,16,14,14,{west:'iss_rodamiento',east:'iss_rodamiento',all:'iss_casco'},shell);
  for(const z of [0,14])b(3,3,z,13,13,z+2,{north:'iss_rodamiento',south:'iss_rodamiento',all:'wire'},steel);
  for(const y of [0,14])b(4,y,4,12,y+2,12,'trim',shell);
 });
 model('orb_truss_iss','trim',b=>{
  for(const y of [0,14])for(const z of [0,14])b(0,y,z,16,y+2,z+2,'white',shell);
  for(const edge of [1,13.5])for(const angle of [-45,45]){
   const t=edge+Math.sign(angle)*.125;
   const brace=axis=>({...shell,rot:{origin:[8,8,8],angle,axis,rescale:false}});
   b(0,7,t,16,9,t+1.5,'trim',brace('z'));
   b(0,t,7,16,t+1.5,9,'trim',brace('y'));
  }
  b(0,4,5,16,12,11,{up:'iss_aislante',down:'alloy',all:'iss_cable'},steel);
  for(const z of [2,11])b(7,6,z,9,10,z+3,'bolt',steel);
 });

 for(const [id,mat] of [['manta_blanca','manta'],['casco_iss','casco'],['orb_chasis','chasis'],['orb_montante','costilla']]){
  const tex='iss_'+mat;
  model(id,tex,b=>b(0,0,0,16,16,16,tex,{light:{up:11}}));
 }
 // El revestimiento interior comparte una junta horizontal fina entre paños.
 // Las seis caras reciben la luz ambiente y la de los paneles de Additions.
 surface('revestido',(_,y)=>y===15?0xdfded8:0xe6e5df);
 model('orb_revestido','iss_revestido',b=>b(0,0,0,16,16,16,'iss_revestido'));
 for(const side of ['este','oeste'])for(const ring of [true,false]){
  const id='orb_'+(ring?'aro_':'oreja_')+side;
  model(id,ring?'iss_aro':'iss_manta',b=>{
   for(let i=0;i<5;i++){
    const east=side==='este',offset=i*3.2;
    const mat=ring
      ?{up:i===2?'trim':'bolt',all:'iss_aro'}
      :{up:'iss_manta',all:i===0?'iss_casco':'iss_aislante'};
    b(east?0:offset,i*3.2,0,east?16-offset:16,(i+1)*3.2,16,mat,shell);
   }
  });
 }
}
