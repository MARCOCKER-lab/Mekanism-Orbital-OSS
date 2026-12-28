import assert from 'node:assert/strict';
import {readFileSync,writeFileSync} from 'node:fs';
const path = name => new URL(name,import.meta.url);
const read = name => readFileSync(path(name),'utf8');
const write = (name,s) => writeFileSync(path(name),s+'\n','utf8');
const base=JSON.parse(read('insumos.json'));
const recipes=new Map();
function part(s) {
  const m=/^([a-z_0-9]+)(?:\*([1-9]\d*))?$/.exec(s);
  assert(m,'Insumo inválido '+s);
  return [m[1],Number(m[2]??1)];
}
function parse(s) {
  const p=s==='-'?[]:s.split(' ').map(part);
  assert.equal(p.length,new Set(p.map(([k])=>k)).size,'Ingrediente repetido en '+s);
  return Object.fromEntries(p);
}
let group;
for(const row of read('taller.txt').split(/\r?\n/)) {
  if(!row||row.startsWith('#')) continue;
  if(row.startsWith('[')){group=row.slice(1,-1);continue;}
  const [product,process,t,e,ins]=row.split('|');
  const [id,count]=part(product);
  assert(!recipes.has(id)&&!(id in base),id);
  assert(/^\d+$/.test(t)&&/^(\d+|nativo)$/.test(e),row);
  recipes.set(id,{group,process,count,ticks:+t,energy:e==='nativo'?null:+e,inputs:parse(ins)});
}
const order=[],active=new Set(),used=new Map();
function check(id) {
  if(id in base||order.includes(id))return;
  assert(recipes.has(id),'Sin receta '+id);
  assert(!active.has(id),'Ciclo '+[...active,id].join(' → '));
  active.add(id);
  for(const key of Object.keys(recipes.get(id).inputs)) {
    if(!used.has(key))used.set(key,[]);
    used.get(key).push(id);
    check(key);
  }
  active.delete(id);order.push(id);
}
for(const id of recipes.keys())check(id);
// Cada rama aporta demanda antes de redondear una única vez el lote de su insumo.
function bill(items) {
  const need=parse(items),left={},jobs={};
  let fe=0,ticks=0,native=0;
  for(const id of [...order].reverse()) {
    if(!need[id]) continue;
    const r=recipes.get(id),n=Math.ceil(need[id]/r.count);
    jobs[id]=n;
    if(n*r.count>need[id])left[id]=n*r.count-need[id];
    if(r.energy===null)native+=n;
    else {fe+=n*r.ticks*r.energy;ticks+=n*r.ticks;}
    for(const [k,v] of Object.entries(r.inputs)) need[k]=(need[k]??0)+n*v;
    delete need[id];
  }
  assert(Object.keys(need).every(id=>id in base));
  return {need,left,jobs,fe,ticks,native};
}
assert.deepEqual(bill('anillo*12').need,{acero:348,osmio:12,infundida:60,hdpe:12,slime:12});
assert.equal(bill('reapilar').fe,2880000);
assert.equal(bill('pesada').jobs.anillo,12);
assert.equal(bill('cimiento*4').need.regolito,64);
assert(!bill('taller').jobs.caja);
assert.equal(bill('rev_corta*2 reapilar').need.acero,undefined);
const fmt=n=>n.toLocaleString('es-AR');
const list=obj=>Object.entries(obj).sort().map(([k,n])=>fmt(n)+' '+k).join(' · ')||'—';
const processes={mesa:'Manual',obra:'Formación física',en_linea:'Dentro del montaje',en_portico:'Dentro del montaje',horno:'Tolva o red de objetos',prc:'Ítems, gas y líquido',bastidor:'Cuna y manifiesto',portico:'Manifiesto',linea:'Manifiesto',revision:'Orden por serie'};
let rows=['# Recetario industrial · 1.0','','Cada encabezado agrupa operaciones de juego propuestas. Los identificadores de las piezas nuevas llevan el prefijo mekorbital. Las filas de obra y montaje son listas de materiales. Cero ticks indica que se colocan en el mundo o que el tiempo ya está incluido en el ciclo superior. Los tiempos de horno son ticks de la receta de horno convencional. En máquina eléctrica rigen sus propios ajustes. Gas en unidades de Mekanism y agua en mB.','',
'Los procesos de esta tabla solo producen la salida indicada. Los coproductos, reactivos nativos y conversiones se detallan en [Integración](03-Integracion.md). Las compras se resuelven con los identificadores al pie. Para fabricar una pieza en el banco se necesita el útil de su familia, reutilizable.','','[Volver al plan](README.md) · [Costes por misión](02-Costes.md)'];
group=null;
for(const [id,r] of recipes) {
  if(group!==r.group) {
    group=r.group;
    rows.push('','## '+group,'','| Salida | Insumos | Proceso | Ticks | FE/t | Automatización | Se usa en |','|---|---|---|---:|---:|---|---|');
  }
  rows.push('| '+[r.count+' '+id,list(r.inputs),r.process,fmt(r.ticks),r.energy??'nativo',processes[r.process]??'Red de objetos',(used.get(id)??['Instalación o misión']).join(', ')].join(' | ')+' |');
}
rows.push('','## Insumos de partida','','| Clave | Identificador |','|---|---|',...Object.entries(base).map(([k,v])=>'| '+k+' | '+v+' |'));
write('../01-Recetas.md',rows.join('\n'));
const plans=[];
function add(name,items,cargo=null,heavy=0,light=0,flights=0){
  const report=bill(items);
  const water=2000*heavy+2100*light,back=500*heavy;
  plans.push({name,items,cargo,heavy,light,flights,water,back,...report});
}
function shipment(name,items,units){
  assert(units>0&&units<=16);
  add(name,items,units,22+Math.ceil(units/4),0,1);
}
add('Taller básico','taller');
add('Línea ligera y plataforma común','linea_ligera plataforma colector parabolica escritorio revision bus_datos*32');
add('Ampliación pesada recuperable','reactor portico torre captura');
add('Infraestructura terrestre completa','taller linea_ligera plataforma colector parabolica escritorio revision reactor portico torre captura bus_datos*32');
add('Doce anillos','anillo*12');
add('Pesada nueva desechable','desechable');
add('Pesada nueva recuperable','pesada');
add('Primer despegue con radio y vehículo nuevo','pesada repetidor',2,23,0,1);
add('Segundo despegue con otra radio','rev_corta*2 reapilar repetidor',2,23,0,1);
add('Solo vuelve A, rehacer B','rev_corta reposicion_b');
add('Solo vuelve B, rehacer A','rev_corta reposicion_a');
add('Quinto regreso de ambas sin motor','quinta_a quinta_b');
add('Quinto regreso de ambas con un cambio','quinta_a quinta_b cambio');
add('Quinto regreso de ambas con dos cambios','quinta_a quinta_b cambio*2');
add('Quinto del propulsor Falcon','quinta_f');
add('RV-01 solo','rv01');
add('Baliza y descenso','descensor');
add('Falcon de reconocimiento nuevo por destino','falcon_carga',null,0,12,1);
add('Falcon con Dragon y dos trajes de cabina','falcon_dragon traje*2',null,0,10,1);
add('Segundo viaje con Dragon y trajes conservados','revuelo_dragon rev_corta*2',null,0,10,1);
add('Dos trajes EVA y sus accesorios','eva_casco*2 eva_pecho*2 eva_pantalon*2 eva_botas*2 ancla_eva*2 maniobra*2');
const iss=[
  ['02 · Núcleo','iss_centro',12],['03 · Nodo frontal','iss_nodo',10],
  ['04 · Potencia','iss_energia',12],['05 · Reciclaje','iss_reciclaje',14],
  ['06 · Hábitat H-01','iss_habitat',12],['07 · Hábitat H-02','iss_habitat',12],
  ['08 · Esclusa y refugio','iss_esclusa',16],['10 · Nodo de servicio','iss_nodo',10],
  ['11 · Radio','iss_radio',12],['12 · Potencia extra','iss_energia',12],
  ['13 · Laboratorio','iss_lab',14],['14 · Cúpula','iss_cupula',10],
  ['15 · Muelle lunar','muelle',16]
];
for(const [name,item,units] of [['Radio','repetidor',2],['Telescopio','telescopio',4],['Espía','espia',3],['Pulso ficticio','pulso_ficticio',6],...iss])shipment(name,item,units);
const issFuel=iss.reduce((n,[,,u])=>n+22+Math.ceil(u/4),0);
add('ISS ampliada y muelle · 13 vuelos','iss_centro iss_nodo*2 iss_energia*2 iss_reciclaje iss_habitat*2 iss_esclusa iss_radio iss_lab iss_cupula muelle',null,issFuel,0,13);
shipment('Tanque externo vacío','tanque_aux',16);
shipment('Cápsula y plataforma exterior','capsula palet',16);
shipment('Primera carga de superficie','m01 r01 l01 bandera filtro*7 baliza*2',16);
shipment('Primera salida sin auto · espacio libre para suministros','m01 l01 bandera filtro*7 baliza*2',14);
add('Bastidor cisterna reutilizable','cisterna');
add('Seis viajes de abastecimiento · equipo disponible','reapilar*6 rev_corta*4 rev_larga*4 quinta_a quinta_b almohadilla*2',null,252,0,6);
add('L-01','l01');add('M-01','m01');add('Auto R-01','r01');
add('Cimientos en superficie','cimiento*4');
add('Ocho lechos de cultivo en superficie','raices*8');
for(const [n,i,u] of [
  ['Red eléctrica','red_lunar',16],['Nodo permanente','nodo_lunar',16],['Invernadero','huerta',12],
  ['Módulo de radio','radio_lunar',12],['Garaje por tramo','garaje',16],['Tractor','tractor',12],
  ['Excavadora','excavadora',16],['Camión','camion',16],['Prospector','prospector',12],
  ['Planta de tratamiento','planta',12],['Taller de campaña','taller_lunar',14],
  ['Hábitat adicional','habitat_lunar',12],['Laboratorio lunar','lab_lunar',14],
  ['Remolque y cuatro cuadernas para cimientos','bogie cuaderna*4',4]
])shipment(n,i+' palet',u);
const links=['# Presupuestos por misión','','[Plan](README.md) · [Recetas](01-Recetas.md) · [Datos de cálculo](modelo/presupuestos.json)','',
'Cada fila se calcula por separado desde el almacén de piezas nativas. Se redondea una sola vez por receta dentro de cada pedido. El desglose inferior incluye materiales, sobrantes, fluidos y operaciones nativas. Los subtotales y sus componentes se solapan.','',
'**Lectura.** FE y tiempo suman trabajo de máquinas de Orbital en serie, incluido el montaje cuando figura en el pedido. En paralelo baja el tiempo de pared. Quedan fuera la red y máquinas de Mekanism, carga inicial de baterías, llenado de gas respirable, operación continua, esperas, cableado del terreno y abastecimiento. La metanación se cuantifica aparte a 80.000 FE por lote. Los depósitos y baterías fabricados salen vacíos.','',
'Una fila de carga independiente presupone un lanzador disponible, con ambas recuperaciones. Solo se imputan carga y lotes de vuelo desde Tierra. Para repetir con las mismas etapas, sumá revisiones y reapilado. La columna de acero cuenta lingotes directos, sin desarmar carcasas ni máquinas compradas. La marcha ISS ↔ Luna usa lo entregado en órbita.','',
'| Pedido | Bodega | Acero | Trabajo (ticks) | FE de taller | Lotes pesados | Lotes Falcon |','|---|---:|---:|---:|---:|---:|---:|'];
for(const p of plans)links.push('| '+[p.name,p.cargo??'—',fmt(p.need.acero??0),fmt(p.ticks),fmt(p.fe),p.heavy,p.light].join(' | ')+' |');
links.push('','## Cómo combinar presupuestos','',
'El vuelo 1 del plan de estación pone en servicio el repetidor. Los siete envíos 2 a 8 habilitan la visita. El 9 lleva a la tripulación en Dragon. Los seis cargamentos 10 a 15 amplían la estación. Los trece viajes de módulos consumen '+issFuel+' lotes, aparte del repetidor y Dragon. El reconocimiento corre en paralelo con su propio Falcon. El ejemplo de segundo lanzamiento con otra radio es una comparación económica independiente.','',
'La campaña de seis cisternas arranca con etapas listas y cero ciclos. Incluye las revisiones de los regresos 1 a 5, dos almohadillas tras diez capturas y seis apilados. El sexto regreso queda pendiente para el vuelo siguiente. Se presupuestan cero motores sorteados. Por cada resultado positivo sumá una orden cambio. El bastidor de cisterna vuelve vacío y se cobra una sola vez.','',
'La primera carga lunar incluye siete filtros extra, además del instalado en M-01. Los envíos posteriores incluyen una nueva plataforma separable. Cada expedición normal tras la primera repone 84 lotes en cinco entregas de 16 y una de 4. Los vuelos de carga, tripulación y cisternas se cuentan por separado.','',
'## Desglose por pedido');
for(const p of plans){
  links.push('','### '+p.name,'','- Pedido de taller · '+list(parse(p.items)),'- Retirar · '+list(p.need),'- Guardar sobrantes · '+list(p.left),'- Operaciones con coste energético nativo · '+fmt(p.native));
  if(p.flights)links.push('- Abastecimiento · '+fmt(p.water)+' mB de agua bruta para propelentes, '+fmt(p.back)+' mB de retorno, '+p.heavy+' carbonos enriquecidos, '+4*p.light+' trigos y '+10*p.light+' sustratos recuperados. Sumar '+fmt(4000*p.flights)+' mB de agua de plataforma. Metanación adicional de '+fmt(p.heavy*80000)+' FE.');
}
write('../02-Costes.md',links.join('\n'));
write('presupuestos.json',JSON.stringify(plans,null,2));
console.log(recipes.size+' operaciones, '+Object.keys(base).length+' insumos y '+plans.length+' presupuestos. Grafo sin ciclos. ISS = '+issFuel+' lotes.');
for(const i of [3,7,8,17,18])console.log(plans[i].name,plans[i].fe,plans[i].ticks,plans[i].need.acero);
