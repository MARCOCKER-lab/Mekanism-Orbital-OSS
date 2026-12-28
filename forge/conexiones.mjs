// El color sugiere un uso. Las capacidades y el aislamiento de cada cara los decide Machine.
// Las dos capas recortadas del conector son las del paquete de recursos de Mekanism.
const tipos = {
 fe:     {led:[8,8,16,16]},
 fluido: {led:[0,8,8,16],  icono:'face_puerto_fluido', uv:[5,5,11,11]},
 gas:    {led:[8,0,16,8],  icono:'face_puerto_gas',    uv:[5,5,11,11]},
 datos:  {led:[0,0,8,8],   icono:'face_puerto_datos',  uv:[4.5,5,10.5,11]}
};
const atlas = {ports:'mekanism:block/models/ports',ports_led:'mekanism:block/models/ports_led'};
const completo = [0,0,16,16];
const caras = ['north','south','east','west','up','down'];
const normal = {north:2,south:2,east:0,west:0,up:1,down:1};
const positivo = d => d==='south'||d==='east'||d==='up';
const limite = (e,d) => (positivo(d)?e.to:e.from)[normal[d]];
// Coordenadas de pantalla de cada cara. V crece hacia abajo, también en la cara trasera.
function punto(d,u,v,p){
 switch(d){
  case 'south':return [u,16-v,p];
  case 'north':return [16-u,16-v,p];
  case 'east':return [p,16-v,16-u];
  case 'west':return [p,16-v,u];
  case 'up':return [u,p,v];
  case 'down':return [u,p,16-v];
 }
}
function rectangulo(e,d){
 const [x,y,z]=e.from,[X,Y,Z]=e.to;
 switch(d){
  case 'south':return [x,16-Y,X,16-y];
  case 'north':return [16-X,16-Y,16-x,16-y];
  case 'east':return [16-Z,16-Y,16-z,16-y];
  case 'west':return [z,16-Y,Z,16-y];
  case 'up':return [x,z,X,Z];
  case 'down':return [x,16-Z,X,16-z];
 }
}
function caja(d,p,[u,v,U,V],fondo=p){
 const a=punto(d,u,v,p),b=punto(d,U,V,fondo);
 return {from:a.map((n,i)=>Math.min(n,b[i])),to:a.map((n,i)=>Math.max(n,b[i])),faces:{}};
}

function conectar(id,m){
 const textura=t=>{
  m.textures[t]??=atlas[t]??'mekorbital:block/'+t;
  return '#'+t;
 };
 function plano(d,p,r,t,uv=completo,luz=0){
  const e=caja(d,p,r);
  e.faces[d]={texture:textura(t),uv};
  if(luz){e.shade=false;e.forge_data={block_light:luz,sky_light:luz};}
  m.elements.push(e);
 }
 // Partir únicamente la cara visible, conservando su escala UV a ambos lados del hueco.
 // Con una placa dibujada encima del cubo parpadearían los dos materiales al girar.
 function marco(d,p,[x,y,X,Y],[i,j,I,J],t,[a,b,A,B]=completo){
  if(i<x||j<y||I>X||J>Y)throw Error('Toma fuera del panel de '+id+' / '+d);
  const u=n=>a+(A-a)*(n-x)/(X-x),v=n=>b+(B-b)*(n-y)/(Y-y);
  for(const [l,s,r,h] of [[x,y,X,j],[x,J,X,Y],[x,j,i,J],[I,j,X,J]]){
   if(r>l&&h>s)plano(d,p,[l,s,r,h],t,[u(l),v(s),u(r),v(h)]);
  }
 }
 function toma(d,p,t,tam=8){
  const a=8-tam/2,b=8+tam/2,c=8-tam/4,h=8+tam/4;
  const borde=[a,a,b,b],centro=[c,c,h,h];
  if(t==='mixta'){
   // Una sola boca en el eje del tubo. La gota y las burbujas quedan a los costados.
   plano(d,p,borde,'ports',[0,0,8,8]);
   plano(d,p,[a,a,8,b],'ports_led',[0,8,4,16],15);
   plano(d,p,[8,a,b,b],'ports_led',[12,0,16,8],15);
  }else{
   // FE conserva el centro oscuro de machine_back_port. Sólo las otras tomas llevan pictograma.
   const {led,icono,uv}=tipos[t];
   if(icono)marco(d,p,borde,centro,'ports',[0,0,8,8]);
   else plano(d,p,borde,'ports',[0,0,8,8]);
   plano(d,p,borde,'ports_led',led,15);
   if(icono)plano(d,p,centro,icono,uv,11);
  }
 }
 function manguito(d,p,hueco,fondo,apoyo){
  const canto=caja(d,p,hueco,fondo);
  for(const lado of caras)if(lado!==apoyo&&normal[lado]!==normal[d])
   canto.faces[lado]={texture:textura('mat_wire'),uv:completo};
  m.elements.push(canto);
 }
 function insertar(e,d,t,{tam=8,p=positivo(d)?16:0,material}={}){
  const cara=e?.faces[d];
  if(!cara||cara.rotation||e.rotation)throw Error('Revisar la superficie de '+id+' / '+d);
  const a=8-tam/2,b=8+tam/2,hueco=[a,a,b,b],fondo=limite(e,d);
  delete e.faces[d];
  marco(d,fondo,rectangulo(e,d),hueco,material??cara.texture.slice(1),cara.uv);
  // En el escritorio y el reactor la carcasa está retraída. Cerrar los cuatro cantos
  // hasta el plano donde termina el transmisor, sin invadir el bloque vecino.
  if(p!==fondo)manguito(d,p,hueco,fondo);
  toma(d,p,t,tam);
 }
 function bloque(from,to,mat){
  const e={from,to,faces:{}};
  for(const lado of caras)e.faces[lado]={texture:textura(mat),uv:completo};
  m.elements.push(e);
  return e;
 }
 if(id==='puerto_calor'){
  // El disipador del reactor es pasivo. Aletas de cobre oscuras, sin conector ni LED.
  m.elements=[];
  const radiador=bloque([0,0,0],[16,16,16],'mat_cast');
  for(const d of ['north','south','east','west']){
   const p=limite(radiador,d);
   delete radiador.faces[d];
   marco(d,p,completo,[2,2,14,14],'mat_cast');
   for(const [x,X] of [[2,4],[5,11],[12,14]])
    plano(d,p,[x,2,X,14],'mat_vent',[x,1,X,13]);
   for(const x of [4,11])
    plano(d,p,[x,2,x+1,14],'conn_puerto_calor',[2.8,2.8,3.9,13.2]);
  }
  return;
 }
 m.render_type='minecraft:cutout';
 const cuerpo=m.elements[0];
 if(id.startsWith('puerto_')){
  // Extensiones de las partidas anteriores y bocas de los tanques del reactor.
  m.elements=[];
  const panel=bloque([0,0,0],[16,16,16],'mat_cast');
  for(const d of caras)insertar(panel,d,id.slice(7));
 }else if(id==='parabola'){
  // El pie sólo admite cable por los cuatro lados. Cada manguito cubre
  // los dos escalones y apoya en la base, sin una segunda cara sobre ella.
  const eje=m.elements.find(e=>e.from[1]===8&&e.to[1]===12);
  for(const d of ['north','south','east','west']){
   const p=limite(cuerpo,d);
   manguito(d,p,[4,4,12,12],limite(eje,d),'down');
   toma(d,p,'fe');
  }
 }else if(id.startsWith('terminal_')||id==='puesto_radio'){
  // La pantalla de decoracion.mjs mira al norte. Partir las tres franjas
  // de la espalda que atraviesa la toma, respetando las UV de cada franja.
  const paneles=m.elements.filter(e=>e.to[2]===16&&e.from[1]<12&&e.to[1]>4);
  for(const e of paneles){
   const cara=e.faces.south,rect=rectangulo(e,'south');
   delete e.faces.south;
   marco('south',16,rect,[4,Math.max(4,rect[1]),12,Math.min(12,rect[3])],
     cara.texture.slice(1),cara.uv);
  }
  toma('south',16,'fe');
 }else if(id==='controlador'){
  // controlador.mjs ya deja libres los huecos de los seis conectores.
  m.textures.particle='mekorbital:block/mat_launch_side';
  for(const [d,t] of [['up','fe'],['north','fe'],['down','datos'],['west','fluido'],['east','gas'],['south','mixta']]){
   const p=positivo(d)?16:0,frente=d==='south';
   toma(d,p,t,frente?6:8);
  }

 }else if(id==='laminador'){
  // Los bloques auxiliares de la conformadora retransmiten la conexión al bloque central.
  insertar(cuerpo,'north','fe',{p:-16});
  for(const d of ['east','west']){
   const p=d==='east'?32:-16;
   const columna=m.elements.find(e=>limite(e,d)===p&&e.from[2]===0&&e.to[2]===16&&e.to[1]===32);
   insertar(columna,d,d==='east'?'gas':'datos',{p});
  }
 }else if(id==='escritorio'){
  // La tapa y la pantalla son independientes de la columna de servicio.
  const pie=m.elements.find(e=>e.faces.south.texture==='#mat_vent');
  insertar(pie,'north','fe',{tam:6});
  insertar(pie,'south','datos',{tam:6});
  insertar(pie,'east','gas',{tam:6});
  insertar(pie,'west','datos',{tam:6});
  insertar(cuerpo,'down','fe');
 }else if(id==='garaje_lunar'){
  const trasera=m.elements.find(e=>e.from[2]===0&&e.faces.north.texture==='#mat_monitor');
  trasera.to[2]=cuerpo.from[2];
  trasera.from[1]=4;trasera.to[1]=13;
  delete trasera.shade;delete trasera.forge_data;
  insertar(trasera,'north','datos',{material:'mat_cast'});
  for(const d of ['east','west']){
   const columna=m.elements.find(e=>e.from[1]===4&&limite(e,d)===(d==='east'?16:0));
   insertar(columna,d,d==='east'?'gas':'fe');
  }
  insertar(cuerpo,'up','fe');insertar(cuerpo,'down','datos');
 }else{
  // WorkshopDisplay anima ambas caras de las máquinas de proceso. Mantenerlas libres.
  const agua=id==='fundidor_hielo'||id==='nucleo';
  insertar(cuerpo,'up','fe');
  insertar(cuerpo,'west',agua?'fluido':'datos');
  insertar(cuerpo,'east','gas');
  insertar(cuerpo,'down',agua?'fluido':'datos');
  if(['banco','nucleo','banco_energia','baliza_rv','esclusa'].includes(id))
   insertar(cuerpo,'north',id==='nucleo'?'datos':'fe',{material:'mat_cast'});
 }
 m.elements=m.elements.filter(e=>Object.keys(e.faces).length);
}

export function conexiones({put,read,devices}){
 for(const id of [...devices,'puerto_calor']){
  const ruta='assets/mekorbital/models/block/'+id+'.json';
  const m=JSON.parse(read('src/main/resources/'+ruta));
  conectar(id,m);
  const usadas=new Set(m.elements.flatMap(e=>Object.values(e.faces).map(f=>f.texture.slice(1))));
  for(const t of Object.keys(m.textures))if(t!=='particle'&&!usadas.has(t))delete m.textures[t];
  put(ruta,m);
 }
}
