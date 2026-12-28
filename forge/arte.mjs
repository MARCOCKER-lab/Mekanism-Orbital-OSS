// Texturas, mallas de bloques y sonidos originales reproducibles.
import {put,read,items,blocks,devices,terrain} from './datos.mjs';
import {deflateSync} from 'node:zlib';
import {orbitalStyle} from './estilo.mjs';
const A='assets/mekorbital/';
const uint=n=>{const b=Buffer.alloc(4);b.writeUInt32BE(n>>>0);return b};
const crc=b=>{let c=~0;for(const byte of b){c^=byte;for(let i=0;i<8;i++)c=(c>>>1)^((c&1)?0xedb88320:0);}return ~c;};
function chunk(name,content){const bytes=Buffer.concat([Buffer.from(name),content]);return Buffer.concat([uint(content.length),bytes,uint(crc(bytes))]);}
function pic(f,w,h,cb){
 if(f.startsWith('block/')){
   const multiple=n=>{let k=1;while(n*k%16)k*=2;return k};
   const sx=multiple(w),sy=multiple(h),sample=cb;
   if(sx>1||sy>1){w*=sx;h*=sy;cb=(x,y)=>sample(Math.floor(x/sx),Math.floor(y/sy));}
 }
 let raw=Buffer.alloc(h*(w*4+1));
 for(let y=0;y<h;y++)for(let x=0;x<w;x++){
  let c=cb(x,y);if(c==null)continue;
  let i=y*(4*w+1)+1+x*4;raw[i]=c>>16;raw[i+1]=c>>8;raw[i+2]=c;raw[i+3]=255;
 }
 put(A+'textures/'+f+'.png',Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),chunk('IHDR',Buffer.concat([uint(w),uint(h),Buffer.from([8,6,0,0,0])])),chunk('IDAT',deflateSync(raw)),chunk('IEND',Buffer.alloc(0))]));
}
const hash=k=>[...k].reduce((n,c)=>(n*31+c.charCodeAt(0))>>>0,17);
const ink=0x222f3b,steel=0x7a929b,white=0xe4ebeb,mint=0x53d4cc,copper=0xcb8348,blue=0x275389,amber=0xf5b83b;
const shift=(c,n)=>[16,8,0].reduce((v,i)=>v+(Math.max(0,Math.min(255,((c>>i)&255)+n))<<i),0);
const colors=[mint,copper,blue,amber,0x7fd597,0xcb7698];
pic('shell',4,4,()=>0xffffff);
for(const k of items){
 const seed=hash(k),a=colors[seed%colors.length],b=colors[(seed+2)%colors.length];
 pic('item/'+k,16,16,(x,y)=>{
  const edge=Math.min(x,15-x,y,15-y),dx=x-7.5,dy=y-7.5,r=Math.hypot(dx,dy);
  if(/rueda|orejetas|sello|ventilador|motor|paso|envase/.test(k)){
   if(r>7.5||r<2)return null;
   return r>=6.3||r<=2.8?ink:r<4?a:(x+y)%3?steel:white;
  }
  if(/repetidor|telescopio|espia|l01|bus|pulso/.test(k)){
   if(x>=5&&x<11&&y>=4&&y<12)return x===5||x===10||y===4||y===11?ink:y===6?amber:white;
   if(y>4&&y<11)return y===5||y===10||x%3===0?copper:blue;
   if(x===7&&y>0&&y<=4)return mint;
   return null;
  }
  if(/chapa|aluminio|ligera|panel|manta|frente|tejido|pelicula|loseta|cubierta|escudo/.test(k)){
   let d=Math.abs(x-7.5)+Math.abs(y-6.5)*1.4;
   if(d<7.8)return d>6.5?ink:(x===8||y===6)?white:shift(k==='chapa'?steel:a,24);
   if(y>6&&d<12&&x>0&&x<15)return d>10?ink:steel;
   return null;
  }
  if(/so[nm]da|larguero|aporte|arnes|util|ancla|pasamanos/.test(k)){
   if(Math.abs(x+y-15)>2||edge<1)return null;
   return x<5||x>10?a:x+y===15?white:ink;
  }
  if(/casco|pecho|botas|pantalon/.test(k)){
   if(edge<1||Math.abs(dx)+Math.abs(dy)>10)return null;
   if(k.includes('casco')&&y>3&&y<9)return x>2&&x<13?(k.includes('eva')?amber:blue):ink;
   if((k.includes('botas')||k.includes('pantalon'))&&y>6&&Math.abs(dx)<2)return null;
   return edge===1||y===12?ink:x<5?steel:y===5?mint:white;
  }
  if(edge<1||Math.abs(dx)+Math.abs(dy)>11)return null;
  if(edge===1||Math.abs(dx)+Math.abs(dy)===11)return ink;
  if(y===2||x===2)return white;
  if(y>11||x>11)return steel;
  if(x>3&&x<12&&y>3&&y<12){
   if(x===4||x===11||y===4||y===11)return ink;
   return ((seed>>((x<8?x:15-x)+y))&1)?a:shift(ink,28);
  }
  return (x===3||y===3)?b:0xcbd5d8;
 });
 put(A+'models/item/'+k+'.json',{parent:'minecraft:item/generated',textures:{layer0:'mekorbital:item/'+k}});
}
for(const k of blocks){
 const seed=hash(k);
 pic('block/'+k,16,16,(x,y)=>{
  let edge=Math.min(x,15-x,y,15-y),r=Math.hypot(x-7.5,y-7.5);
  let noise=((Math.imul(x+107,12971)^Math.imul(y+seed,51811)^Math.imul(x*y+5,877))>>>0)%25-12;
  if(terrain.includes(k)){
   let c=[0x94969c,0x676975,0x40434e,0xcbcbd3,0x85818a,0x514f60,0x7eaebe,0x30303c][terrain.indexOf(k)];
   return shift(c,noise+(k==='ice_rich_regolith'&&noise>8?73:0)+(((x>>2)+(y>>2))%3)*5);
  }
  if(k==='bandera'){
   if(x===0)return steel;
   if(Math.hypot(x-8,y-8)<1.7||((x===8||y===8)&&Math.hypot(x-8,y-8)<3))return 0xf3b632;
   return y<5||y>=11?0x74acdf:white;
  }
  if(k==='ventana'||k==='vidrio_mirador')return edge<1?steel:x+y===8||x+y===9?0xa8d7eb:null;
  if(k==='ala_solar'||k==='panel_azul')return edge===0||x%4===0?copper:y%4===0?steel:shift(blue,noise);
  if(k==='huella')return x>3&&x<12&&y%4<2?ink:null;
  if(k==='cultivo')return y<12?(x*2+y)%5?0x4f9653:0x89c96f:ink;
  if(k==='luz_cabina')return edge===0?ink:0xfff1ce;
  if(k==='panel_blanco'||k==='manta_blanca')return y===15?steel:x<2&&y%5===1?0x92a1ab:shift(k==='panel_blanco'?white:0xc7cfd2,noise/2);
  if(k==='casco_iss')return y===0||x===0?0x8696a2:y===13?steel:x>11&&y===10?blue:shift(0xe0e8ef,noise/3);
  if(k==='suelo')return x<2||x>13?steel:y%4===0?0x617784:(x===2||x===13)&&y%3!==0?mint:0x354656;
  if(k==='pasamanos')return x<2||x>13?ink:y<5?0xffd772:copper;
  if(k==='litera')return x<6?white:y<4||y>11?0x23577b:0x478099;
  if(k==='baliza')return edge===0?ink:amber;
  if(devices.includes(k)&&!k.startsWith('puerto_')){
   if(!edge)return ink;
   if(edge===1)return steel;
   if(y===2||y===13)return white;
   if(y>=4&&y<11&&x>2&&x<13){
    if(y===4||x===3||x===12||y===10)return ink;
    return ((seed>>(x>>1))&1)&&y>5&&y<9?mint:0x314753;
   }
   return y===12&&x>8?(x===11?amber:ink):0xc0cdd1;
  }
  if(k==='riel'||k==='bus_datos')return x===3||x===12?mint:x>4&&x<11?ink:steel;
  if(k.startsWith('puerto_'))return r<2?ink:r<5?({puerto_fe:0x59ce79,puerto_fluido:blue,puerto_gas:0xb75457,puerto_calor:copper,puerto_datos:mint})[k]:steel;
  if(k==='refractario')return x%8===0||y%8===0?ink:shift(0x554449,noise);
  if(['estructura','bastidor','grua'].includes(k))return edge<2||Math.abs(x-y)<2||Math.abs(x+y-15)<2?steel:ink;
  if(k==='apoyo'||k==='cuna'||k==='cabezal')return edge===0?ink:(x+y)%8<4?amber:ink;
  if(k==='puerta_estanca')return r<3?blue:r<4?ink:edge<2?steel:white;
  return edge===0?0x53616b:edge===1?0x9daeb7:shift(['panel_blanco','casco_iss','manta_blanca','parabola'].includes(k)?white:k==='suelo'?0x40525c:steel,noise/3);
 });
 const mesh=[];
 function box(from,to,mat=k){
   let tex=mat==='self'?k:mat;
   mesh.push({from,to,faces:Object.fromEntries(['up','down','north','south','east','west'].map(f=>[f,{texture:'#'+tex,uv:[0,0,16,16]}]))});
 }
 if(k==='escritorio'){
   box([2,0,3],[14,2,13],'suelo');box([4,2,5],[12,12,11],'panel_blanco');box([1,11,1],[15,13,15],'panel_blanco');
   box([2,13,8],[14,14,14],'suelo');box([3,14,9],[13,14.6,13],'bus_datos');
   box([6,13,3],[10,21,5],'suelo');box([0,15,4],[16,25,6],'panel_blanco');box([1,16,6],[15,24,6.4],'escritorio');
   box([1,16,3.6],[15,24,4],'escritorio');box([12,12,15],[15,13,15.2],'baliza');
 }else if(k==='parabola'||k==='antena'){
   box([2,0,2],[14,4,14],'suelo');box([6,4,6],[10,k==='parabola'?21:22,10],'estructura');
   if(k==='parabola'){for(let i=-3;i<=3;i++)box([5+i*6,12+Math.abs(i)*3,0],[11+i*6,14+Math.abs(i)*3,16],'panel_blanco');box([7,11,7],[9,28,9],'antena');box([5,26,5],[11,29,11],'baliza');}
   else {box([-3,18,7],[19,20,9],'manta_blanca');box([7,14,-3],[9,16,19],'manta_blanca');box([6,22,6],[10,25,10],'baliza');}
 }else if(k==='bandera'){box([0,0,7],[1,30,8],'suelo');box([0,29,7],[22,30,8],'suelo');box([1,15,7.25],[22,29,7.75]);}
 else if(k==='ala_solar'){box([0,6,0],[16,10,16]);}
 else if(k==='riel'){box([0,0,0],[16,5,16]);box([6,4,6],[10,16,10],'suelo');}
 else if(['huella','pasamanos','bus_datos','litera','asiento'].includes(k)){
   if(k==='pasamanos')box([0,5,6],[16,8,10]);
   else box([0,0,0],[16,['huella','bus_datos'].includes(k)?.3:5,16]);
   if(k==='asiento')box([0,5,0],[16,15,3],'suelo');
   if(k==='litera'){box([0,5,0],[16,7,16],'manta_blanca');box([1,7,1],[15,9,5],'panel_blanco');}
 }
 let model={parent:'minecraft:block/cube_all',textures:{all:'mekorbital:block/'+k}};
 if(mesh.length){
  const textures={particle:'mekorbital:block/'+k};
  for(const e of mesh){const mat=e.faces.up.texture.slice(1);textures[mat]='mekorbital:block/'+mat;}
  model={parent:'minecraft:block/block',textures,elements:mesh};
 }
 if(['ventana','vidrio_mirador','huella'].includes(k))model.render_type='minecraft:cutout';
 put(A+'models/block/'+k+'.json',model);
 put(A+'models/item/'+k+'.json',{parent:'mekorbital:block/'+k});
 put(A+'blockstates/'+k+'.json',{variants:{'':{model:'mekorbital:block/'+k}}});
}
orbitalStyle({put,pic,blocks,items,devices,terrain,hash,shift});
for(const k of ['methane','aviation_fuel']){
 pic('item/'+k+'_bucket',16,16,(x,y)=>y<3||y>13||x<1+y*.17||x>14-y*.17?null:y<6?(k==='methane'?mint:amber):x<5?steel:white);
 put(A+'models/item/'+k+'_bucket.json',{parent:'minecraft:item/generated',textures:{layer0:'mekorbital:item/'+k+'_bucket'}});
 put(A+'blockstates/'+k+'.json',{variants:{'':{model:'mekorbital:block/'+k}}});
 put(A+'models/block/'+k+'.json',{textures:{particle:'mekorbital:block/ventana'}});
}

for(const s of ['eva','cabina'])for(const layer of [1,2])pic('models/armor/'+s+'_'+layer,256,128,(x,y)=>{
 const eva=s==='eva',id=(x>>6)+4*(y>>5),u=x%64,v=y%32;
 const c=[eva?0xe0e0da:0xc2c6c7,0x232931,0x626469,eva?0x9b9fa0:0x454952,eva?0xae3b25:0x27537f,eva?0xf1aa31:0x204862,0x6ef8c5,0x27272a,0x2b3236,0x60b9df,0xfff2d7,0xb1bcbf,0x434546,0xb68227][id]||0x454852;
 let n=(x*3091^y*4177^x*y*919)%11-5;
 if(id===5){
   let d=v%6,side=(u%9===1||u%9===8);
   return shift(eva?[0x9a5419,0xef9c16,0xfed86b,0xb15a09,0x834519,0x4d2f19][d]:[0x223746,0x538ba6,0x3c6e88,0x1e3c53,0x112838,0x101821][d],n+(side?-27:(u+v)%8===5?27:0));
 }
 if(id===8&&u>=1&&u<=5&&v>=1&&v<=4)return v===2?(u<4?0x6efbbe:0x0d1714):v===3?(u===5?0xff9043:u===3?0xffee80:0x839694):0x333339;
 if(id===9)return v%3===1?u%3===1?0xffc442:0xfafafa:0x6ac1ec;
 if(id===12)return v%2?0x28292b:0x787d80;
 if(id===11&&v%7===3)return 0x4982a9;
 return shift(c,n+((id===3||id===0)&&v%5===2?-10:0));
});
for(const [i,k] of ['casco_cabina','pecho','pantalon','botas','eva_casco','eva_pecho','eva_pantalon','eva_botas'].entries()){
 const eva=i>=4,band=eva?0xc54d35:0x295984,visor=eva?0xe59a2b:0x345878,shade=0x858c96,w=0xe1e4df;
 pic('item/'+k,16,16,(x,y)=>{
   let u=Math.min(x,15-x),r=Math.max(Math.abs(x-7.5),Math.abs(y-7.5));
   if(i%4===0){
    if(r>6.5||u+Math.min(y,15-y)<5)return null;
    if(u===1)return y===7?mint:ink;
    if(y>=5&&y<=10&&u>=3)return y===5||y===10||u===3?ink:y===6||x===5&&y===7?0xffe7b2:y===9?shift(visor,-48):visor;
    if(y===13&&u>5)return ink;
    return y===14||u===2?shade:y===3&&u===3?mint:u===3&&y>10?band:w;
   }
   if(i%4===1){
     if(y<2||y>14||u<1||u<4&&y>7||u>5&&y===2)return null;
     if(y===3&&u>=6||u===4||y===13)return ink;
     if(y>4&&y<10&&u>=5)return u===5||y===5||y===9?ink:y===6?mint:shade;
     return y===7||y===14?shade:y===6||y===11?band:w;
   }
   if(i%4===2){
     if(y<2||y>14||u<3||u===7&&y>6)return null;
     return y===2||y===14?ink:y===10||y===9||u===3?shade:y===4?band:w;
   }
   if(y<6||y>14||u<1||u===7||u<=2&&y<11)return null;
   return y>=13?ink:y===7?band:u===6||y===11?shade:w;
 });
}
import {lunarOres} from './menas.mjs';
lunarOres({put,pic,shift});
import {decor} from './decoracion.mjs';
decor({put,pic,blocks,items,devices,terrain,hash,shift});
import {flightIcons} from './iconos-vuelo.mjs';
flightIcons({pic,shift,items});
import {workshopIcons} from './iconos-taller.mjs';
workshopIcons({pic,shift,items});
import {compuerta} from './compuerta.mjs';
compuerta({put,pic,shift});
import {variety} from './diversidad.mjs';
variety({pic,put,shift,blocks,items});
import {stationArt} from './estacion.mjs';
stationArt({pic,put,shift,blocks,items});

// Argolla de amarre. El dorso queda a ras del mamparo sur y la luz se ve
// por encima del eje. El hueco del aro es real, incluso visto de costado.
if(blocks.includes('anclaje_mural')){
 const key='anclaje_mural',material='mekorbital:block/'+key;
 const metal=[0xe2e9e7,0xa6b4ba,0x73838d,0x404c57];
 const grip=[0xffe295,0xffbe48,0xe49324,0x9e5315];
 const clamp=[0x7f9298,0x546670,0x384650,0x222c36];
 const lamp=[0xc4ffe2,0x79ffca,0x51eeb0,0x2eae85];
 const plate=[0,0,10,10],screw=[11,0,15,4];
 const swatch=[metal,grip,clamp,lamp];
 pic('block/'+key,16,16,(x,y)=>{
  if(y>=10)return swatch[x>>2][Math.min(3,Math.max(0,y-11))];
  if(x>=10){
   const u=Math.abs(x-12.5),v=Math.abs(y-1.5);
   return u<1&&v<1?0x29343b:u+v>2?0x4c5960:y<2?metal[0]:metal[2];
  }
  const u=Math.min(x,9-x),v=Math.min(y,9-y);
  if(!u||!v)return y===9||x===9?0x202931:0x526069;
  if(u===1||v===1)return y===8||x===8?0x65717a:0xacb8bd;
  if(v===2||u===2)return 0x222c32;
  return y===3?0x152027:0x2d393f;
 });
 const elements=[];
 function part(from,to,paint,front=null,rotation=null){
  const faces={};
  for(const d of ['north','south','west','east','up','down']){
   const u=paint*4,v=d==='up'?11:d==='down'?14:12;
   const uv=d==='north'&&front?front:d==='north'?[u,11,u+4,15]:[u,v,u+4,v+1];
   faces[d]={texture:'#metal',uv};
   if(paint===3)faces[d].forge_data={block_light:15,sky_light:15,ambient_occlusion:false};
  }
  const e={from,to,faces};
  if(rotation)e.rotation=rotation;
  if(paint===3)e.shade=false;
  elements.push(e);
 }
 part([3,3,15],[13,13,16],2,plate);
 part([6,11.25,14.68],[10,12.65,15],2);
 part([6.45,11.6,14.5],[9.55,12.3,14.68],3);
 part([4,9.45,11.42],[12,10.8,12.8],0);
 for(const side of [-1,1]){
  for(const y of [4.4,11.6]){
   const x=8+side*3.6;
   part([x-.62,y-.62,14.7],[x+.62,y+.62,15],0,screw);
  }
  const collar=8+side*1.56,x=8+side*3;
  part([collar-.72,9,11.2],[collar+.72,11.23,15],2);
  part([collar-.52,9.5,11.1],[collar+.52,10.75,11.2],0,screw);
  part([x-.67,6.34,11.35],[x+.67,10.82,12.85],1);
  part([x-.78,9.25,11.25],[x+.78,11,13],0,screw);
  part([x-1.05*side-2,4.91,11.32],[x-1.05*side+2,6.25,12.88],1,null,
   {origin:[x-1.05*side,5.58,12.1],axis:'z',angle:side*45});
 }
 part([6.72,3.86,11.28],[9.28,5.21,12.92],1);
 put(A+'models/block/'+key+'.json',{parent:'minecraft:block/block',textures:{particle:material,metal:material},elements});
 // En la mano y en el inventario se centra la pieza, no el bloque de aire delante.
 const pose=(x,y,s,lift=0)=>{
  const a=x*Math.PI/180,b=y*Math.PI/180,z=5.5*s;
  return {rotation:[x,y,0],translation:[-Math.sin(b)*z,lift+Math.sin(a)*Math.cos(b)*z,-Math.cos(a)*Math.cos(b)*z],scale:[s,s,s]};
 };
 put(A+'models/item/'+key+'.json',{parent:material,display:{
  gui:pose(15,204,1.16),ground:pose(0,0,.5,3),fixed:pose(0,180,1),
  firstperson_righthand:pose(8,213,.64),firstperson_lefthand:pose(8,213,.64),
  thirdperson_righthand:pose(65,35,.5,1),thirdperson_lefthand:pose(65,35,.5,1)
 }});
}
// La manta es una superficie continua de aislamiento. Sin remaches ni juntas dibujadas.
pic('block/manta_blanca',16,16,()=>0xe5e9e9);
put('assets/mekorbital/models/block/manta_blanca.json',{parent:'minecraft:block/cube_all',textures:{all:'mekorbital:block/manta_blanca'}});
// Un mismo frente por defecto en Orient.initial y en los recursos conserva las partidas antiguas.
import {conexiones} from './conexiones.mjs';
import {lunarRelay} from './baliza.mjs';
lunarRelay({put,pic,shift});
conexiones({put,read,devices});
const cardinal=['north','east','south','west'];
for(const id of blocks){
 if(terrain.includes(id)||id==='compuerta_iss'||id==='cultivo')continue;
 const file=A+'blockstates/'+id+'.json';
 const original=JSON.parse(read('src/main/resources/'+file)).variants[''];
 if(!original)throw Error('Revisar modelo direccional '+id);
 const front=['terminal_iss','terminal_lunar','terminal_nave','puesto_radio','orb_rack_terreno','orb_rack_datos','puerta_estanca'].includes(id)?1:
    ['orb_rack_ciencias','orb_rack_aire'].includes(id)?3:devices.includes(id)?2:0;
 const variants={};
 for(let i=0;i<4;i++){
  const rotate=v=>({...v,y:((v.y||0)+90*(4+i-front))%360});
  if(id==='riel'){
   // Horizontal en el piso, vertical cuando el perfil se ancla a una cara de pared.
   variants['facing='+cardinal[i]+',vertical=false']=rotate(original);
   variants['facing='+cardinal[i]+',vertical=true']={...rotate(original),x:90};
  }else variants['facing='+cardinal[i]]=Array.isArray(original)?original.map(rotate):rotate(original);
 }
 put(file,{variants});
}
if(process.env.FFMPEG) await import('./audio.mjs');
