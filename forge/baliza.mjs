// Módulo científico del RV-01. La primera caja se conserva libre para las
// tomas de Mekanism que inserta conexiones.mjs en los cinco lados de servicio.
export function lunarRelay({put,pic,shift}){
 const root='assets/mekorbital/',id='baliza_rv';
 const front='rv_telemetria',film='rv_aislante',solar='rv_celdas';
 const dark=0x203439,mint=0x75f6db;
 pic('block/'+front,32,16,(x,y)=>{
  const edge=Math.min(x,31-x,y,15-y);
  if(!edge)return 0x101820;
  if(edge===1)return y===1||x===1?0x3e5a62:0x728690;
  const r=Math.hypot(x-9,y-10);
  if(r<1.6)return 0xfaffd3;
  if(y<10&&Math.abs(x-9)<=10-y+1&&[4,7].includes(Math.round(r)))return mint;
  if(x===17)return 0x3b5c60;
  // Croquis topográfico del sitio. Las lecturas cuantitativas van en el panel.
  const h=Math.round(8+2*Math.sin(x*.78)+1.4*Math.sin(x*.51));
  if(x>=19&&x<=28&&y===h)return 0xffdb80;
  if(x>=19&&x<=28&&y>h&&y<=12)return 0x405755;
  return (x%4===0||y%4===0)?0x234046:dark;
 });
 pic('block/'+film,16,16,(x,y)=>{
  if(!x||!y||x===15||y===15)return 0x6d431f;
  if(x===1||y===1)return 0xffde82;
  const fold=Math.abs((x+2*y)%10-5);
  return shift(fold<2?0xbb7129:fold===2?0xffcd61:0xe9a246,((x*17+y*11)%17)-8);
 });
 pic('block/'+solar,16,16,(x,y)=>{
  if(!x||!y||x===15||y===15)return 0x82969e;
  if(x===7||x===8||y%4===0)return 0x6579a6;
  return shift(0x263e75,(x+y)%4===0?11:0);
 });

 let textures={particle:'mekorbital:block/mat_alloy'},elements=[];
 function save(key){
  put(root+'models/block/'+key+'.json',{parent:'minecraft:block/block',textures,elements});
  textures={particle:'mekorbital:block/mat_alloy'};elements=[];
 }
 function box(from,to,mat,detail={},rotation=null){
  const faces={};
  for(const d of ['north','south','east','west','up','down']){
   const key=detail[d]??mat;
   const light=key===front?8:key==='mat_lime'||key==='mat_pale'?15:0;
   textures[key]='mekorbital:block/'+key;
   const face={texture:'#'+key,uv:[0,0,16,16]};
   if(light)face.forge_data={block_light:light,sky_light:light,ambient_occlusion:false};
   faces[d]=face;
  }
  const e={from,to,faces};
  if(rotation)e.rotation=rotation;
  elements.push(e);
 }
 box([2,2.5,2],[14,13,14],'mat_alloy',{south:'mat_dk',down:'mat_mech',up:'mat_cast'});
 for(const x of [0,13])for(const z of [0,13]){
  box([x,0,z],[x+3,1,z+3],'mat_dk',{up:'mat_bolt'});
  box([x+.5,1,z+.5],[x+2.5,5,z+2.5],'mat_hydraulic');
  box([x+.25,5,z+.25],[x+2.75,12.75,z+2.75],film);
  box([x,12.75,z],[x+3,14,z+3],'mat_trim',{up:'mat_bolt'});
 }
 // Pantalla orientada hacia la rampa de acceso del campamento.
 box([3,6.25,14],[13,12.25,15.45],'mat_wire',{south:front});
 box([3.5,3.5,14],[12.5,5.75,15.15],'mat_cast',{south:'mat_keys'});
 for(const x of [0,12.5]){
  box([x,13.25,3],[x+3.5,14.25,13],'mat_wire',{up:solar});
  box([x+.8,12.2,6.5],[x+2.7,13.25,9.5],'mat_bolt');
 }
 // Receptor sobre la bisagra izquierda. El paso del cable superior queda libre.
 box([1.1,14.25,7],[2.5,15.5,9],'mat_dk');
 const tilt={axis:'x',angle:22.5,origin:[1.8,15.5,8]};
 box([.1,15.25,6.2],[3.5,15.75,9.8],'mat_alloy',{up:'mat_skin'},tilt);
 box([.45,15.75,5.95],[3.15,16.23,6.35],'mat_skin',{},tilt);
 box([.45,15.75,9.65],[3.15,16.23,10.05],'mat_skin',{},tilt);
 box([1.55,15.75,7.75],[2.05,16.75,8.25],'mat_bolt',{},tilt);
 box([1.35,16.75,7.55],[2.25,17.4,8.45],'mat_lime',{},tilt);
 box([13.5,14.25,7.25],[15,15,8.75],'mat_bolt');
 box([13.95,15,7.7],[14.55,17.6,8.3],'mat_trim');
 box([13.7,17.6,7.45],[14.8,18.4,8.55],'mat_pale');
 save(id);

 // En M-01 la baliza es de aproximación. Cuatro montantes protegen el
 // difusor y dejan visible el testigo desde los cuatro puntos cardinales.
 box([3,0,3],[13,2,13],'mat_cast',{up:'mat_bolt'});
 box([4,2,4],[12,3,12],'mat_wire');
 box([5,3,5],[11,5.5,11],'mat_alloy');
 box([4.5,5.5,4.5],[11.5,6.5,11.5],film);
 box([5.25,6.5,5.25],[10.75,11.5,10.75],'mat_pale');
 for(const x of [4.5,10.5])for(const z of [4.5,10.5])
  box([x,6.5,z],[x+1,11.5,z+1],'mat_wire');
 box([4.5,11.5,4.5],[11.5,12.5,11.5],'mat_trim');
 box([5.5,12.5,5.5],[10.5,13,10.5],'mat_lime');
 save('orb_baliza_lunar');

 // El radomo conserva el gálibo del original. Las franjas de cada nivel
 // comparten bordes sin superponerse. El perfil se redondea hacia arriba.
 function cap(y,top,r,mat){
  const a=Math.round(.45*r),b=Math.round(.8*r);
  for(const [z,Z,w] of [[-r,-b,a],[-b,-a,b],[-a,a,r],[a,b,b],[b,r,a]]){
   if(z<Z)box([8-w,y,8+z],[8+w,top,8+Z],mat);
  }
 }
 box([0,0,0],[16,3,16],'mat_alloy',{up:'mat_cast'});
 box([2,3,2],[14,9,14],'mat_vent',{up:'mat_wire'});
 for(const s of [-1,1]){
  const x=8+s*6;
  box([x-.75,3,5],[x+.75,9,11],film);
  box([5,3,x-.75],[11,9,x+.75],film);
 }
 cap(9,10.5,10,'mat_dk');
 cap(10.5,12,13,'mat_alloy');
 cap(12,13,12,'mat_wire');
 for(const s of [-1,1]){
  const x=8+s*12;
  box([x-.2,12,5],[x+.2,13,11],'mat_lime');
  box([5,12,x-.2],[11,13,x+.2],'mat_lime');
 }
 cap(13,15,12,'mat_satin');
 cap(15,17,11,'mat_white');
 cap(17,19,9,'mat_white');
 cap(19,20.5,6,'mat_white');
 cap(20.5,21,3,'mat_satin');
 save('orb_cupula_lunar');
}
