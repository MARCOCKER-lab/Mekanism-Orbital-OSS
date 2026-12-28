// Auditoría local de supervivencia para Forge 1.20.1. Solo lee archivos.
// node verificacion-recetas.mjs
// node verificacion-recetas.mjs falcon_carga repetidor
// node verificacion-recetas.mjs taller reactor base radio portico torre pesada m01 filtro eva_casco eva_pecho eva_pantalon eva_botas
// node verificacion-recetas.mjs --alunizaje=0  (directo y campaña completa, 0 a 5 cambios de motor del Falcon)
// Materiales comprados a Mekanism y Minecraft al nivel de insumos.json.
// El taller contabiliza la laminadora. Las otras CNC y moldes se indican por separado.
import {readFileSync, existsSync} from 'node:fs';
import {dirname, join} from 'node:path';
import {fileURLToPath} from 'node:url';
import {homedir} from 'node:os';
import {inflateRawSync} from 'node:zlib';
import {createHash} from 'node:crypto';
import assert from 'node:assert/strict';

const root=dirname(fileURLToPath(import.meta.url));
const read=path=>readFileSync(join(root,path),'utf8');
const java=name=>read('src/main/java/ar/orbital/'+name+'.java');
const compact=name=>java(name).replace(/\s/g,'');
const resource=name=>read('src/main/resources/'+name);
const files='data/mekorbital/recipes/';
const plans=java('Plans'), orbital=java('Orbital');
const recipe=id=>JSON.parse(resource(files+id+'.json'));
const strings=t=>[...t.matchAll(/"([a-z0-9_]+)"/g)].map(m=>m[1]);
const group=(src,name,kind)=>strings(src.split(name+'='+kind+'.of(')[1].split(');')[0]);
const set=name=>new Set(group(plans,name,'Set'));
const hidden=set('hidden'), hulls=set('hulls'), rolling=set('rolling');
const raw=JSON.parse(resource('orbital/insumos.json'));
for(const [,k,value] of plans.matchAll(/raw\.put\("(\w+)","([^"]+)"\)/g))raw[k]=value;
assert(orbital.includes('"mekanismadditions:white_glow_panel"'));
raw.luz='mekanismadditions:white_glow_panel';
const id=k=>raw[k]??'mekorbital:'+k;
const add=(dict,k,count=1)=>{dict[k]=(dict[k]??0)+count};
function materials(line){
  const result={};
  if(line!=='-')for(const token of line.trim().split(/\s+/)){
    const [key,n='1']=token.split('*');
    assert(Number.isSafeInteger(+n)&&+n>0,token);
    add(result,key,+n);
  }
  return result;
}
const jobs=new Map();
function define(key,mode,count,ticks,fe,inputs){
  jobs.set(key,{mode,count:+count,ticks:+ticks,fe:fe==='nativo'?0:+fe,needs:materials(inputs)});
}
for(const line of resource('orbital/taller.txt').split(/\r?\n/)){
  if(!line.trim()||/^[#\[]/.test(line))continue;
  const [out,mode,ticks,fe,items]=line.split('|'),[key,count='1']=out.split('*');
  if(key!=='traje')define(key,mode,count,ticks,fe,items);
}
for(const [,k,mode,n,t,fe,items] of plans.matchAll(/define\("(\w+)","(\w+)",(\d+),(\d+),(\d+),"([^"]+)"\);/g))
  define(k,mode,n,t,fe,items);
const registered=new Set([...jobs.keys()].filter(k=>!hidden.has(k)&&!hulls.has(k)));
assert(!jobs.has('desechable')&&!hulls.has('desechable'),'Variante de Starship retirada en el catálogo');
for(const category of ['machines','terrain','parts'])
  for(const k of group(orbital,category,'List'))registered.add(k);
for(const k of [...set('retiredTable'),...set('retiredBench'),'luz','parabolica'])jobs.delete(k);
raw.libro='minecraft:book';
define('manual','mesa',1,0,0,'libro acero');

// Comparar las rutas CNC efectivas con sus JSON. Los moldes no se consumen.
const cnc=JSON.parse(resource('orbital/mekmm.json'));
for(const c of cnc){
  assert(!set('retiredBench').has(c.id),'Receta CNC retirada aún presente en orbital/mekmm.json · '+c.id);
  const r=recipe(c.id);
  assert.equal(r.type,'mekmm:'+c.machine);
  assert.equal(r.input.amount??1,c.amount);
  assert.deepEqual(r.output,{item:id(c.id),count:c.count});
  assert.equal(r.mold?.ingredient.item,c.mold);
  assert.deepEqual(r.input.ingredient,c.material==='chapa'?{item:id('chapa')}:
    {tag:'forge:ingots/'+({acero:'steel',osmio:'osmium'})[c.material]});
  define(c.id,r.type,c.count,0,0,c.material+'*'+c.amount);
}
for(const k of [...set('retiredTable'),...set('retiredBench')])
  assert(!existsSync(join(root,'src/main/resources',files,k+'.json')),'JSON retirado aún presente · '+k);
for(const [k,j] of jobs){
  if(j.mode==='mesa'){
    const r=recipe(k),result={};
    const input=r.ingredients??[...r.pattern.join('')].filter(v=>v!==' ').map(v=>r.key[v]);
    assert(input.length<=9,k);
    for(const x of input)add(result,x.tag==='forge:ingots/steel'?id('acero'):x.item);
    assert.deepEqual(result,Object.fromEntries(Object.entries(j.needs).map(([s,n])=>[id(s),n])),k);
    assert.equal(r.result.item,id(k));assert.equal(r.result.count??1,j.count);
  }else if(j.mode==='horno'){
    const r=recipe(k);
    assert.equal(r.result,id(k));assert.equal(r.cookingtime,j.ticks);
    assert.deepEqual(j.needs,{[r.ingredient.item.split(':')[1]]:1});
  }
}
const alumina=recipe('alumina');
assert.equal(alumina.type,'mekanism:reaction');
assert.equal(alumina.itemInput.ingredient.item,id('arcilla'));
assert.equal(alumina.gasInput.gas,id('h2'));
assert.equal(alumina.fluidInput.tag,id('agua_mb'));
assert.equal(alumina.itemOutput.item,id('alumina'));
assert.equal(alumina.itemOutput.count,jobs.get('alumina').count);
assert.deepEqual(jobs.get('alumina').needs,{arcilla:alumina.itemInput.amount,
  agua_mb:alumina.fluidInput.amount,h2:alumina.gasInput.amount});

// Inventario de modelos y recetas en los JAR originales, sin extraerlos a disco.
// Índice ZIP estándar, sin ZIP64. Solo admite entradas JSON sin compresión o DEFLATE.
function scanJar(filename,visit){
  const data=readFileSync(filename),u32=n=>data.readUInt32LE(n),u16=n=>data.readUInt16LE(n);
  const end=data.lastIndexOf(Buffer.from([80,75,5,6]));
  assert(end>=0&&u16(end+10)!==65535,'ZIP incompatible '+filename);
  let pos=u32(end+16);
  for(let i=0;i<u16(end+10);i++){
    assert.equal(u32(pos),0x02014b50);
    const name=data.toString('utf8',pos+46,pos+46+u16(pos+28));
    const offset=u32(pos+42),size=u32(pos+20),method=u16(pos+10);
    pos+=46+u16(pos+28)+u16(pos+30)+u16(pos+32);
    if(!name.endsWith('.json'))continue;
    visit(name,()=>{
      assert.equal(u32(offset),0x04034b50);
      const from=offset+30+u16(offset+26)+u16(offset+28);
      const bytes=data.subarray(from,from+size);
      assert(method===0||method===8,name);
      return JSON.parse((method===0?bytes:inflateRawSync(bytes)).toString('utf8'));
    });
  }
}
const mods=join(root,'../Entrega/mods');
const jars=['Mekanism','MekanismAdditions','MekanismGenerators','MekanismTools']
  .map(m=>join(mods,m+'-1.20.1-10.4.16.80.jar'));
jars.push(join(mods,'mekmm-1.20.1-1.2.1.jar'));
const vanilla=process.env.MC_CLIENT_JAR??join(homedir(),'.gradle/caches/forge_gradle/minecraft_repo/versions/1.20.1/client.jar');
if(existsSync(vanilla))jars.push(vanilla);
else console.warn('Falta client.jar de Minecraft. Para revisar sus modelos definí MC_CLIENT_JAR.');
const models=new Set(),outputs=new Set(),native=new Map();
for(const jar of jars)scanJar(jar,(name,json)=>{
  const model=name.match(/^assets\/([\w-]+)\/models\/item\/([^/]+)\.json$/);
  if(model)models.add(model[1]+':'+model[2]);
  if(/^data\/(mek\w+|forge)\/(recipes\/(?!compat\/)|tags\/items\/)/.test(name)){
    const r=json();
    native.set(name,r);
    for(const x of [r.result,r.output,r.itemOutput]){
      const item=typeof x==='string'?x:x?.item;
      if(item)outputs.add(item);
    }
  }
});
for(const value of new Set([...Object.values(raw),...cnc.map(c=>'mekmm:cnc_'+c.machine),
   ...cnc.map(c=>c.mold).filter(Boolean),'mekanismtools:steel_paxel','mekanism:robit'])){
  if(value.startsWith('mekorbital:')||value===id('agua_mb')||value===id('h2'))continue;
  if(!value.startsWith('minecraft:')||existsSync(vanilla))assert(models.has(value),'Modelo ausente '+value);
  if(!value.startsWith('minecraft:'))assert(outputs.has(value),'Sin receta de origen '+value);
}
for(const [t,k] of Object.entries({'forge/ingots/steel':'acero','forge/ingots/osmium':'osmio',
  'forge/circuits/basic':'basico','mekanism/alloys/basic':'redstone'})){
  const [ns,...tag]=t.split('/');
  assert(native.get('data/'+ns+'/tags/items/'+tag.join('/')+'.json').values.includes(id(k)),t);
}

// Listas de obra físicas de Frames, incluyendo el bloque que coloca el jugador.
// La firma solo controla que no cambie la geometría sin revisar estas cantidades.
const geometry=java('Frames').split('static {')[1].split('static void place')[0].replace(/\/\/[^\n]*|\s/g,'');
assert.equal(createHash('sha256').update(geometry).digest('hex'),
  '57c45274ad05b679eb5e02f805321150968523c6c2504d8a4cf413ac8dd3df69',
  'Cambió la geometría de Frames. Revisá los insumos de obra.');
const shapes={
  bastidor:'banco soporte*7 cuna',
  reactor:'nucleo estructura*8 controlador puerto_gas*3 puerto_fluido puerto_fe puerto_calor revestimiento*11',
  base:'estructura*258 refractario*81 hormigon*163 apoyo*8 controlador baliza*4',
  portico:'estructura*244 riel*154 estante*12 mesa_giratoria*2 cuna escaner grua cabezal*2',
  torre:'estructura*412 riel*116 brazo_torre*2 almohadilla*2 umbilical*2 grua cuna revision pasarela',
  linea:'riel*70 erector adaptador_ligero carro cuna*2 cabezal*2',
  radio:'carcasa*9 escritorio parabola'
};
assert.deepEqual(jobs.get('plataforma').needs,materials(shapes.base));
assert.deepEqual(jobs.get('portico').needs,materials(shapes.portico));
assert.deepEqual(jobs.get('linea_ligera').needs,materials(shapes.linea));
assert.equal(Object.values(materials(shapes.linea)).reduce((sum,n)=>sum+n,0),77);
assert(!registered.has('mastil')&&!geometry.includes('"mastil"')&&!java('Catalog').includes('"mastil"'),
  'El mástil retirado sigue en el inventario, el taller o la plataforma');
for(const key of ['bus_datos','puerto_datos']){
  assert(registered.has(key),'Falta el registro legado de '+key);
  assert(!jobs.has(key)&&!group(java('Catalog'),'featured','List').includes(key),'Se ofrece una pieza retirada · '+key);
  for(const [name,job] of jobs)assert(!job.needs[key],name+' requiere una pieza retirada · '+key);
}
for(const [k,line] of Object.entries(shapes))define(k,'obra',1,0,0,line);
for(const k of ['captura','plataforma','linea_ligera'])jobs.delete(k);
assert.equal(raw.hormigon,'minecraft:light_gray_concrete');
assert.deepEqual(jobs.get('refractario').needs,{hormigon:1,ladrillo_nether:1});
const modeSkip=new Set(['obra','mesa','horno','prc','en_portico','en_linea']);
function machine(k,j){
  if(hulls.has(k))return 'controlador';
  if(hidden.has(k)&&k!=='agua_lunar_mb'||modeSkip.has(j.mode)||j.mode.startsWith('mekmm:'))return '';
  if(rolling.has(j.mode))return 'laminador';
  return ({compactador:'compactador',reactor:'nucleo',fundidor:'fundidor_hielo'})[j.mode]??'banco';
}
// El banco sólo procesa lotes que superan las nueve unidades de la mesa.
const oldBench=resource('orbital/banco_013.txt').trim().split(/\r?\n/);
assert.equal(oldBench.length,115);
const migrated=new Set();
for(const row of oldBench){
  const [out,mode,ticks,fe,parts]=row.split('|'),[key,count='1']=out.split('*');
  assert(!migrated.has(key)&&['banco','bastidor'].includes(mode)&&+ticks>0&&+fe>0,key);
  migrated.add(key);
  assert.deepEqual(jobs.get(key),{mode:'mesa',count:+count,ticks:0,fe:0,needs:materials(parts)},key);
  const r=recipe(key);
  assert((r.ingredients??Object.values(r.key)).every(x=>x.type==='forge:nbt'),'Protección de equipo · '+key);
  const unlock=JSON.parse(resource('data/mekorbital/advancements/recipes/'+key+'.json'));
  assert.deepEqual(unlock.rewards.recipes,[id(key)],key);
}
for(const [key,j] of jobs)if(machine(key,j)==='banco')
  assert(Object.values(j.needs).reduce((n,c)=>n+c,0)>9,'Cabe en 3×3 · '+key);
// Verificar tanto ciclos de materiales como de infraestructura.
const visited=new Set(),path=[];
function check(k){
  if(raw[k]||visited.has(k))return;
  assert(!path.includes(k),'Ciclo '+[...path,k].join(' → '));
  path.push(k);
  assert(jobs.has(k),'Falta receta o insumo '+path.join(' → '));
  const j=jobs.get(k),station=machine(k,j);
  for(const part of Object.keys(j.needs))check(part);
  if(station){
    check(station);
    if(j.mode==='bastidor'||j.mode==='revision')check('bastidor');
    if(j.mode==='reactor')check('reactor');
    if(station==='controlador'){
      for(const block of ['base','radio',j.mode])check(block);
      if(j.mode==='portico')check('torre');
    }
    if(!hulls.has(k)&&!['reactor','fundidor'].includes(j.mode))assert(registered.has(k),k);
  }
  path.pop();visited.add(k);
}
for(const k of jobs.keys())check(k);
const book=java('Book'),cargo=group(book,'cargo','List'),station=group(book,'station','List');
for(const k of cargo)if(k!=='expedicion')check(k);
for(const k of ['m01','r01','l01','palet','filtro','baliza'])check(k);
function flattened(key){
  const result={};
  function expand(k,factor){
    for(const [p,n] of Object.entries(jobs.get(k).needs)){
      if(hidden.has(p)&&jobs.has(p)){
        assert.equal(jobs.get(p).count,1,p);
        expand(p,n*factor);
      }else add(result,p,n*factor);
    }
  }
  expand(key,1);
  return result;
}
const eva=group(plans,'suits','List'), cabin=group(plans,'cabin','List');
assert.equal(eva.length,4);
for(const key of ['traje_eva','canje_eva']){
  assert(!jobs.has(key)&&!group(java('Catalog'),'featured','List').includes(key),'El canje antiguo figura en el catálogo');
  for(const [name,job] of jobs)assert(!job.needs[key],name+' requiere el paquete EVA antiguo');
}
const upgrades={};
for(const [i,key] of eva.entries()){
  const job=jobs.get(key);
  assert(job&&job.mode==='mesa'&&job.count===1&&job.ticks===0&&job.fe===0,key);
  assert.equal(job.needs[cabin[i]],1,'La mejora requiere su pieza de cabina · '+key);
  assert.equal(jobs.get('iss_esclusa').needs[key],2,'Esclusa de la ISS · '+key);
  for(const [part,n] of Object.entries(job.needs))add(upgrades,part,n);
}
assert.deepEqual(upgrades,materials('casco_cabina pecho pantalon botas oro vidrio*2 avanzado manta*4 tableta tanque_gas sello*2 piston*2 reforzada*2'));
const single=new Set([...cabin,...eva,
  ...strings(java('Gear').split('stacksTo(Set.of(')[1].split(').contains')[0]),
  'tableta','scuba','catalejo','tanque_gas','tanque_fluido']);
const stores=compact('Stores'),slots={};
const capacity=Number(stores.match(/intinputLimit\(\)\{[^}]*default->(\d+);/)?.[1]);
assert.equal(capacity,27,'El inventario debe reservar las últimas nueve ranuras para la salida');
assert(stores.includes('for(inti=27;i<(singleOutput()?28:36)&&!rest.isEmpty();i++)')&&stores.includes('for(inti=0;i<27&&left>0;i++)'));
assert(stores.includes('if(slot<0||slot>1||s.isEmpty()||!material(s))returnfalse;'),'La conformadora admite dos entradas');
for(const [k,j] of jobs)if(machine(k,j)){
  const limit=({laminador:2,compactador:2,fundidor_hielo:1,nucleo:0})[machine(k,j)]??capacity;
  const needs=hulls.has(k)?flattened(k):j.needs;
  let count=0;
  for(const [key,n] of Object.entries(needs)){
    assert(raw[key]||registered.has(key),'Sin ítem físico '+key+' para '+k);
    count+=Math.ceil(n/(single.has(key)?1:64));
  }
  assert(count<=limit,k+' necesita '+count+' entradas');
  slots[k]=count;
}
for(const [key,motors,total] of [['reposicion_a',33,140],['reposicion_b',3,134],['pesada',36,274]]){
  const manifest=flattened(key);
  assert.equal(manifest.motor,motors,'Motores de '+key);
  assert.equal(Object.values(manifest).reduce((a,b)=>a+b,0),total,'Cantidad de piezas de '+key);
}
const gas=(gas,amount)=>({gas,amount});
const fluid=(fluid,amount)=>({fluid,amount});
const water=native.get('data/mekanism/recipes/separator/water.json');
assert.deepEqual(water.input,{amount:2,tag:id('agua_mb')});
assert.deepEqual(water.leftGasOutput,gas(id('h2'),2));
assert.deepEqual(water.rightGasOutput,gas('mekanism:oxygen',1));
const co2=recipe('carbon_dioxide');
assert.equal(co2.input.ingredient.item,id('carbon_enriquecido'));
assert.deepEqual(co2.output,gas(id('carbon_dioxide'),1000));
const ethene=native.get('data/mekanism/recipes/reaction/substrate/water_hydrogen.json');
assert.deepEqual(ethene.itemInput,{amount:2,ingredient:{tag:'forge:fuels/bio'}});
assert.deepEqual(ethene.fluidInput,{amount:10,tag:id('agua_mb')});
assert.deepEqual(ethene.gasInput,gas(id('h2'),100));
assert.deepEqual(ethene.gasOutput,gas('mekanism:ethene',100));
assert.equal(ethene.itemOutput.item,id('sustrato'));
assert.equal(ethene.itemOutput.count??1,1);
const precursor=recipe('precursor');
assert.deepEqual(precursor.leftInput,gas('mekanism:ethene',1));
assert.deepEqual(precursor.rightInput,gas(id('h2'),1));
assert.deepEqual(precursor.output,gas(id('precursor'),1));
for(const [r,input,output] of [
  [native.get('data/mekanism/recipes/rotary/oxygen.json'),'mekanism:oxygen','mekanism:oxygen'],
  [recipe('rotary_methane'),id('methane'),id('methane')],
  [recipe('rotary_precursor'),id('precursor'),id('aviation_fuel')]
]){
  assert.deepEqual(r.gasInput,gas(input,1));
  assert.deepEqual(r.fluidOutput,fluid(output,1));
}
const reactor=jobs.get('metanacion');
assert.equal(reactor.ticks*reactor.fe,80000);
const heavy=jobs.get('pesada');
// More Machine ya tomó chapa y separador. Sólo los lotes activos de la
// conformadora usan el tiempo base de 45 segundos, sin mejoras de velocidad.
const press=[...jobs].filter(([k,j])=>machine(k,j)==='laminador');
const formingFE={panel:108000,aporte:54000,larguero:90000,ligera:90000,tejido:63000};
assert.deepEqual(new Set(press.map(([k])=>k)),new Set(Object.keys(formingFE)));
for(const [k,j] of press){
  assert.equal(j.ticks,45*20,'Tiempo base de conformadora · '+k);
  assert.equal(j.ticks*j.fe,formingFE[k],'Energía por lote de conformadora · '+k);
}
assert.equal(heavy.ticks,36000);assert.equal(heavy.fe,600);
assert.equal(jobs.get('reposicion_a').ticks,20400);assert.equal(jobs.get('reposicion_a').fe,600);
const launch=compact('Launch'),machineCode=compact('Machine');
const worlds=compact('Worlds'),direct=compact('DirectFlight'),gear=compact('Gear');
assert(machineCode.includes('store.gas[1]-=2000;store.gas[2]-=1000;'));
assert(machineCode.includes('m.store.gas[3]+=1000;m.store.fluid[0]+=500;'));
assert(stores.includes('G={"mekanism:oxygen","mekanism:hydrogen","mekorbital:carbon_dioxide","mekorbital:methane"}'));
assert(stores.includes('F={"minecraft:water","mekanism:oxygen","mekorbital:methane","mekorbital:aviation_fuel"}'));
const maxLiquid=+stores.match(/LIQUID=(\d+)/)[1],maxGas=+stores.match(/GAS=(\d+)/)[1];
const maxFE=+stores.match(/ENERGY=(\d+)/)[1];
assert(maxGas>=2000&&maxLiquid>=500&&maxFE>=reactor.fe*reactor.ticks,'No cabe un ciclo de metanación');
assert(compact('Book').includes('returncargo.indexOf(k)>=cargo.indexOf("huerta");'));
assert(cargo.indexOf('huerta')>cargo.indexOf('expedicion')&&cargo.includes('expedicion'));
const surface=cargo.slice(cargo.indexOf('huerta'));
const orbit=cargo.slice(0,cargo.indexOf('huerta')).filter(k=>k!=='expedicion');
assert(launch.includes('if(!light(vehicle))returnmission.equals("luna")||Book.surface(mission);'));
assert(launch.includes('if(dragon(vehicle))returnmission.equals("crew");'));
assert(launch.includes('returnmission.equals("robot")||Book.cargo.contains(mission)&&!Book.surface(mission)&&!mission.equals("expedicion");'));
assert(launch.includes('if(!compatible(m.vehicle,k))return'));
assert(worlds.includes('for(Stringk:Book.cargo)if(Launch.compatible(m.vehicle,k))a.add(k);a.add("robot");'));
assert(worlds.includes('if(Launch.dragon(m.vehicle))a.add("crew");'));
assert(worlds.includes('if(Launch.compatible(m.vehicle,"luna")){a.add("luna");'));
assert(worlds.includes('if(t.getBoolean("camp"))for(Stringk:Book.cargo)if(Book.surface(k))a.add(k);'));
assert(launch.includes('if(Book.surface(k)&&!t.getBoolean("camp"))return'));
assert(launch.includes('if(k.equals("cisterna")&&(!t.getBoolean("tanque_aux")||t.getInt("ch4")>=96000))return'));
assert(launch.includes('if(k.equals("capsula")||Book.surface(k))a.put("palet",1);'));
assert(launch.includes('if(k.equals("robot")){a.put("rv01",1);a.put("descensor",1);}'));
assert(launch.includes('if(k.equals("crew")&&t.getInt("issFilter")<1800)a.put("filtro",1);'));
assert(compact('OrbitalStation').includes('Book.inc(t,"issFilter",3600)'));
assert(launch.includes('if(k.equals("luna")){a.put("filtro",1);if(!t.getBoolean("camp"))a.put("m01",1);}'));
assert(launch.includes('booleanautomatic=m.state.contains("remoteDesk");'));
assert(launch.includes('Stringerr=check(m,automatic?null:p,m.mission);'));
assert(launch.includes('if(k.equals("luna")&&!automatic)DirectFlight.ignite(m,data);'));
assert(launch.includes('booleandirect=m.mission.equals("luna")&&!m.state.contains("remoteDesk");')&&
  launch.includes('if(direct&&DirectFlight.paused(m))return;')&&launch.includes('BoosterRecovery.tick(m);if(direct){'));
assert(launch.includes('if(m.flight==1799){DirectFlight.hold(m);return;}'));
assert(!launch.includes('Book.lunar(')&&!direct.includes('Book.lunar('));
assert(direct.includes('if(!p.isCreative()&&!Airlock.ready(p))return'));
const radio=compact('Frequencies');
assert(launch.includes('why=Frequencies.ready(m);')&&radio.includes('DESK_MIN=800;')&&radio.includes('if(desk.store.fe<DESK_MIN)return'));
assert(radio.includes('TRACK_FE=800;')&&radio.includes('Math.min(TRACK_FE,dish.store.fe)')&&radio.includes('if(!powered(desk,dish,net))returnfalse;'),
  'Revisá la energía de seguimiento de la parabólica');
assert(direct.includes('m.flight=1800+age;')&&direct.includes('Launch.tick(m);'));
assert(gear.includes('o2Capacity(){returneva?1200:300;}')&&gear.includes('energyCapacity(){returneva?30000:12000;}'));
assert(launch.includes('if(k.equals("luna"))return96;'));
assert(launch.includes('light(m.vehicle)?(dragon(m.vehicle)?10:12):18+(Book.units(k)+3)/4+(m.vehicle.equals("desechable")?0:4)'));
assert.equal(launch.split('intn=fuelMB(m,k);').length-1,2,'Consumo distinto entre prevuelo y encendido');
const boost=compact('BoosterRecovery'),boostConfig=compact('BoosterConfig');
assert(launch.includes('intbase=fuel(m,k)*1000;')&&
  launch.includes('returnBoosterRecovery.armed(m)?base+base*BoosterConfig.fuelPercent()/100:base;'));
assert(boost.includes('mk2(m)&&kit(m)')&&boost.includes('!Launch.light(m.vehicle)')&&boost.includes('&&unlocked(m);'));
assert(boostConfig.includes('defineInRange("fuelPercent",15,0,33)'));
assert(launch.includes('intextra=k.equals("cisterna")?Math.min(16000,96000-t.getInt("ch4")):0;'));
assert(launch.includes('if(m.store.fluid[1]<n+extra||m.store.fluid[light(m.vehicle)?3:2]<n)return'));
assert(launch.includes('if(m.store.fluid[2]<extra)return'));
assert(launch.includes('intox=k.equals("crew")||k.equals("luna")?6000:k.equals("iss_reciclaje")?12000:k.equals("expedicion")?12000:0;'));
assert(launch.includes('if(m.store.gas[0]<ox)return')&&launch.includes('if(m.store.fluid[0]<4000)return'));
assert(launch.includes('m.countdown=600;')&&launch.includes('if(m.store.fe<60000)return'));
assert(launch.includes('inttransfer=k.equals("cisterna")?Math.min(16000,96000-data.getInt("ch4")):0;'));
assert(launch.includes('m.store.fluid[0]-=4000;m.store.fluid[1]-=n+transfer;m.store.fluid[light(m.vehicle)?3:2]-=n;m.store.fluid[2]-=transfer;'));
assert(launch.includes('m.store.gas[0]-=k.equals("crew")||k.equals("luna")?6000:k.equals("iss_reciclaje")||k.equals("expedicion")?12000:0;'));
assert(launch.includes('m.consume(60000);m.flight=1;'));
assert(launch.includes('Math.min(10,m.state.getInt("transfer"))')&&launch.includes('m.consume(40)'));
assert(launch.includes('Book.inc(data,"ch4",n);Book.inc(data,"lox",n);Book.inc(m.state,"transfer",-n);'));
assert(launch.includes('if(m.mission.equals("cisterna"))m.store.insert(newItemStack(Orbital.item("cisterna")),false);'));
assert(launch.includes('land(m,"f");m.state.putBoolean("first",true);'));
assert(launch.includes('land(m,"b")')&&launch.includes('booleanrecovered=BoosterRecovery.dock(m);')&&
  launch.includes('putBoolean(recovered?"pair":"soloB",true)')&&!launch.includes('land(m,"a")'));
assert(launch.includes('n%5==0?6000:n%5<=2?1200:1800')&&launch.includes('BoosterRecovery.review(m)')&&boost.includes('returnm.consume(100);'));
assert(launch.includes('if(change)m.service+=1800;')&&launch.includes('bill.put("pata",4)')&&launch.includes('bill.merge("motor",1,Integer::sum)'));
for(const [key,ticks,parts] of [['rev_corta',1200,'-'],['rev_larga',1800,'-'],['quinta_f',6000,'pata*4'],['cambio',1800,'motor']]){
  assert.deepEqual(jobs.get(key),{mode:'revision',count:1,ticks,fe:100,needs:materials(parts)},key);
}
for(const key of hulls){
  const j=jobs.get(key);
  assert(j.ticks*j.fe<=maxFE,'No cabe la energía de montaje de '+key);
  if(j.mode==='linea')assert(!flattened(key).rv01&&!flattened(key).descensor,'El RV-01 debe viajar como carga independiente');
}
const units={};
for(const [,keys,count] of book.matchAll(/case\s+("[\w",\s]+")->(\d+);/g))
  for(const k of strings(keys))units[k]=+count;
const defaultUnits=+book.match(/default\s*->\s*(\d+);/)[1];
// Se verifica la capacidad de cada depósito por vuelo. El reactor se alimenta
// por ciclos de 2.000 H₂ y 1.000 CO₂, no con todo el hidrógeno de la misión.
function flight(k,stored=0,returnPercent=0){
  const falcon=orbit.includes(k)||k==='robot'||k==='crew';
  assert(falcon||surface.includes(k)||k==='luna','Misión no disponible · '+k);
  const base=1000*(falcon?(k==='crew'?10:12):k==='luna'?96:22+Math.ceil((units[k]??defaultUnits)/4));
  const n=falcon?base:base+Math.floor(base*returnPercent/100);
  const transfer=k==='cisterna'?Math.min(16000,96000-stored):0;
  if(k==='cisterna')assert(transfer>0,'El tanque orbital ya está lleno');
  const aviation=falcon?n:0,methane=falcon?transfer:n,lox=n+transfer;
  const oxygen=k==='crew'||k==='luna'?6000:k==='iss_reciclaje'?12000:0;
  assert(Math.max(4000,aviation,methane,lox)<=maxLiquid&&oxygen<=maxGas&&60000<=maxFE,'Capacidad de plataforma · '+k);
  return {aviation,methane,lox,oxygen,transfer};
}
for(const key of [...orbit,...surface,'robot','crew','luna'])flight(key);
assert.deepEqual(flight('repetidor'),{aviation:12000,methane:0,lox:12000,oxygen:0,transfer:0});
assert.deepEqual(flight('cisterna'),{aviation:12000,methane:16000,lox:28000,oxygen:0,transfer:16000});
assert.deepEqual(flight('cisterna',93000),{aviation:12000,methane:3000,lox:15000,oxygen:0,transfer:3000});
assert.throws(()=>flight('cisterna',96000),/tanque orbital/);
assert.throws(()=>flight('expedicion'),/Misión no disponible/);
assert.deepEqual(flight('red_lunar'),{aviation:0,methane:26000,lox:26000,oxygen:0,transfer:0});
assert.deepEqual(flight('luna'),{aviation:0,methane:96000,lox:96000,oxygen:6000,transfer:0});
assert.deepEqual(flight('luna',0,15),{aviation:0,methane:110400,lox:110400,oxygen:6000,transfer:0});
assert.deepEqual(flight('cisterna',0,15),flight('cisterna'));
for(const k of [...surface,'luna'])flight(k,0,33);
const fmt=x=>x.toLocaleString('es-AR');
const show=x=>Object.entries(x).sort(([a],[b])=>a.localeCompare(b)).map(([k,n])=>fmt(n)+' '+k).join(' · ')||'—';
function cost(order){
  const stock={},buy={},operations={},tools=new Set();
  let energy=0,ticks=0;
  function need(k,n){
    if(raw[k]){add(buy,k,n);return;}
    const j=jobs.get(k);
    assert(j,'Pedido desconocido '+k);
    const delta=n-(stock[k]??0);
    const batches=Math.max(0,Math.ceil(delta/j.count));
    stock[k]=batches*j.count-delta;
    if(!batches)return;
    const route=cnc.find(c=>c.id===k);
    if(route){
      tools.add('mekmm:cnc_'+route.machine);
      if(route.mold)tools.add(route.mold);
    }
    if(j.fe>0){energy+=j.fe*j.ticks*batches;ticks+=j.ticks*batches;}
    if(k==='metanacion'){
      add(buy,'h2',2000*batches);add(buy,'carbon_enriquecido',batches);
      add(operations,'mekanism:oxidizing',batches);
    }
    const station=machine(k,j);
    if(j.mode!=='obra'&&!j.mode.startsWith('en_'))add(operations,station||j.mode,batches);
    for(const [key,count] of Object.entries(j.needs))need(key,count*batches);
  }
  for(const [k,n] of Object.entries(order))need(k,n);
  return {energy,ticks,buy,operations,tools:[...tools],stock:Object.fromEntries(Object.entries(stock).filter(([,v])=>v>0))};
}
function earthMaterials(budget,route){
  for(const key of ['regolito','hielo_lunar'])assert(!budget.buy[key],route+' exige un material lunar · '+key);
}
for(const k of surface){
  assert(machine(k,jobs.get(k))==='banco'||migrated.has(k),'Carga lunar sin ruta de fabricación · '+k);
  earthMaterials(cost({reposicion_a:1,[k]:1,palet:1}),k);
}
// Reproducir el orden del ensayo integrado. La vía directa comparte el taller,
// el reactor y la red, pero no necesita instalar la línea ligera ni hacer escala.
const campaign=read('src/smoke/java/ar/orbital/CampaignCheck.java').replace(/\s/g,'');
const lunar=read('src/smoke/java/ar/orbital/LunarCheck.java').replace(/\s/g,'');
const satellites=['telescopio','espia','pulso_ficticio'],extensions=['iss_radio','iss_lab','iss_cupula','muelle'];
for(const list of [satellites,station,extensions])assert(campaign.includes('List.of('+list.map(k=>'"'+k+'"').join(',')+')'),'Revisá el orden de CampaignCheck · '+list);
assert(lunar.includes('Map.of("filtro",1,"m01",1)')&&lunar.includes('pad.service==1200'));
const falconFlights=['repetidor','robot',...satellites,...station,...extensions,
  'tanque_aux',...Array(6).fill('cisterna'),'capsula','crew'];
// L-01 se prueba aparte, desde el escritorio, luego del primer alunizaje.
const afterLanding=['l01'];
const distance=read('src/smoke/java/ar/orbital/DistanceCheck.java').replace(/\s/g,'');
assert(distance.includes('fly("l01",12000);')&&distance.includes('fly("luna",96000);')&&distance.includes('fly("red_lunar",26000);'),'Comprobá el consumo del ensayo remoto');
assert.deepEqual(new Set([...falconFlights.filter(k=>k!=='robot'&&k!=='crew'),...afterLanding]),new Set(orbit),'Falta una carga de Falcon');
assert(launch.includes('if(k.equals("l01")&&t.getBoolean("l01"))return'));
assert.deepEqual(flight('l01'),flight('repetidor'));
const expected=key=>{
  const value=campaign.match(new RegExp('\\b'+key+'==(\\d+)'));
  assert(value,'Falta el control de '+key+' en CampaignCheck');
  return Number(value[1]);
};
function firstLanding(withOrbit,replacements){
  const order=materials('taller reactor base radio portico torre pesada '+eva.join(' '));
  const flights=withOrbit?falconFlights:[];
  if(withOrbit)add(order,'linea');
  const totals={aviation:0,methane:0,lox:0,oxygen:0,transfer:0};
  function launchMission(k){
    const amounts=flight(k,totals.transfer);
    for(const [name,n] of Object.entries(amounts))add(totals,name,n);
  }
  // CampaignCheck mide únicamente el montaje final de vehículos y los lotes
  // de carga de Falcon. El presupuesto de supervivencia sí fabrica cada pieza.
  let buildFE=heavy.ticks*heavy.fe,loads=0,tableLoads=0,major=0,maintenance=0;
  function build(k){
    const job=jobs.get(k);
    assert.equal(job.count,1,k);
    if(migrated.has(k))tableLoads++;
    else if(!hulls.has(k)){
      assert.equal(machine(k,job),'banco',k);
      loads++;
    }
    buildFE+=job.ticks*job.fe;
    add(order,k);
  }
  function service(k){
    const job=jobs.get(k);
    maintenance+=job.ticks*job.fe;
    for(const [part,n] of Object.entries(job.needs))add(order,part,n);
  }
  for(const [i,k] of flights.entries()){
    build(k==='crew'?'estreno_dragon':i===0?'falcon_carga':'revuelo_carga');
    if(k==='robot'){build('rv01');build('descensor');}
    else if(k==='capsula'){build(k);build('palet');}
    else if(k==='cisterna'){if(!totals.transfer)build(k);} // Se recupera en la salida.
    else if(k!=='crew')build(k); // El reciclador conserva sus filtros al embarcar.
    launchMission(k);
    const cycle=(i+1)%5;
    if(cycle===0)major++;
    service(cycle===0?'quinta_f':cycle<=2?'rev_corta':'rev_larga');
  }
  assert(Number.isInteger(replacements)&&replacements>=0&&replacements<=major,
    'Cantidad de cambios de motor fuera de rango, usá un entero entre 0 y '+major);
  if(withOrbit){
    assert.equal(flights.length,expected('services'));
    assert.equal(major,expected('major'));
    assert.equal(order.revuelo_carga,23);
    assert.equal(order.cisterna,1);
    assert.equal(order.pata,20);
    for(const [key,value] of Object.entries({loads,tableLoads,buildFE,serviceFE:maintenance,...totals})){
      if(key!=='transfer')assert.equal(value,expected(key),'Diferencia con CampaignCheck · '+key);
    }
    assert.equal(totals.transfer,96000);
    assert.equal(totals.methane,totals.transfer);
  }
  for(let i=0;i<replacements;i++)service('cambio');
  // LunarCheck consume el combustible en Tierra. No usa el tanque orbital
  // ni cobra una revisión de la etapa B hasta después del regreso.
  launchMission('luna');
  add(order,'filtro');add(order,'m01');
  const {methane,aviation,lox,oxygen,transfer}=totals;
  const launches=flights.length+1,ignition=launches*60000,pumping=Math.ceil(transfer/10)*40;
  assert.equal(lox,aviation+methane);
  assert.equal(methane-transfer,96000);
  assert.equal(oxygen,withOrbit?24000:6000);
  assert.equal(pumping,withOrbit?384000:0);
  order.metanacion=methane/1000;
  const budget=cost(order);
  earthMaterials(budget,'El primer vuelo');
  assert.equal(budget.operations.controlador,launches);
  assert.equal(budget.operations.nucleo,order.metanacion);
  // Electrolizador, PRC de etileno, infusor químico y condensación 1:1.
  const separator=(lox+oxygen)*water.input.amount/water.rightGasOutput.amount;
  const prc=aviation/ethene.gasOutput.amount;
  assert(Number.isInteger(prc));
  const h2Flight=prc*ethene.gasInput.amount+aviation*precursor.rightInput.amount+2*methane;
  const h2Produced=separator*water.leftGasOutput.amount/water.input.amount;
  assert.equal(h2Produced-h2Flight,2*oxygen);
  const h2Workshop=budget.buy.h2-2*methane;
  assert(h2Workshop>=0);
  const evaWater=1200*water.input.amount/water.rightGasOutput.amount;
  const h2Balance=h2Produced+evaWater*water.leftGasOutput.amount/water.input.amount-h2Flight-h2Workshop;
  assert(h2Balance>=0,'Falta H₂ aun aprovechando el separador del EVA');
  const energy=budget.energy+ignition+pumping+maintenance;
  return {order,budget,withOrbit,totals,launches,major,replacements,ignition,pumping,maintenance,
    separator,prc,evaWater,h2Balance,energy,buildFE,loads,tableLoads};
}
function printRoute(r){
  const {withOrbit,totals,launches,major,replacements,ignition,pumping,maintenance,separator,prc,h2Balance,energy}=r;
  const {methane,aviation,lox,oxygen,transfer}=totals;
  console.log(withOrbit?'\nCampaña opcional completa · '+(launches-1)+' vuelos de Falcon y 1 de Starship':
    '\nPrimer alunizaje directo · 1 Starship con M-01 y filtro, un piloto con EVA, sin escala en la ISS');
  if(withOrbit){
    console.log('Una primera etapa de Falcon · '+major+' revisiones mayores · '+replacements+' '+(replacements===1?'cambio':'cambios')+' de motor · 1 cisterna para 6 vuelos');
    console.log('Se conservan en órbita '+fmt(transfer)+' mB por líquido. El último vuelo carga su propio metano y LOX en Tierra.');
    console.log('Control de CampaignCheck · '+r.loads+' cargas de banco, '+r.tableLoads+' de mesa y '+launches+' montajes finales · '+fmt(r.buildFE)+' FE incluidos en el taller');
  }
  console.log('Plataforma · '+fmt(methane)+' mB de metano · '+fmt(aviation)+' mB de combustible de aviación · '+
    fmt(lox)+' mB de LOX · '+fmt(oxygen)+' O₂ gaseoso para misiones · '+fmt(4000*launches)+' mB de agua');
  console.log('Separador para vuelos · '+fmt(separator)+' mB de agua · metanación por lotes con '+fmt(2*methane)+' H₂ y retorno de '+fmt(methane/2)+' mB de agua');
  if(prc)console.log('PRC de etileno · '+fmt(prc*ethene.fluidInput.amount)+' mB de agua y '+fmt(prc*ethene.itemInput.amount)+
    ' biocombustibles · '+fmt(prc)+' sustratos aprovechables en el taller');
  console.log('Para el EVA procesá otros '+fmt(r.evaWater)+' mB de agua en el separador. Tras abastecer vuelos, traje, reactor y taller sobran '+fmt(h2Balance)+' mB de H₂.');
  console.log('Energía adicional · encendidos '+fmt(ignition)+' FE · bombeo '+fmt(pumping)+' FE · revisiones Falcon '+fmt(maintenance)+' FE');
  console.log('Total parcial con taller y metanación hasta el alunizaje · '+fmt(energy)+' FE');
  console.log('Para una carga completa del EVA reservá 1.200 mB de O₂ gaseoso y 30.000 FE. El escritorio conserva 800 FE. La parabólica consume 800 FE por segundo de seguimiento.');
  console.log('Se excluyen conexiones, consumo continuo y recargas. La primera revisión de B queda pendiente al volver a Tierra.');
}
const args=process.argv.slice(2);
const landing=args[0]?.startsWith('--alunizaje');
if(landing)assert(args.length===1&&/^--alunizaje(=\d+)?$/.test(args[0]),'Usá --alunizaje=0 hasta --alunizaje=5');
const directRoute=firstLanding(false,0);
const fullRoute=firstLanding(true,landing?Number(args[0].split('=')[1]??0):0);
const orders=landing?[directRoute,fullRoute]:
  (args.length?[materials(args.join(' '))]:[{portico:1},{pesada:1},materials('pesada m01 filtro '+eva.join(' ')),{falcon_carga:1,repetidor:1}])
    .map(order=>({order,budget:cost(order)}));
console.log('Sin ciclos ni insumos huérfanos en '+visited.size+' planos y obras. '+jars.length+' JAR leídos.');
console.log('Entradas de controlador sobre '+capacity+' · '+show(Object.fromEntries([...hulls].map(k=>[k,slots[k]]))));
console.log('Máximo en las máquinas de Orbital · '+Math.max(...Object.values(slots))+'/'+capacity);
console.log('Super Heavy · 33 motores entre 140 piezas. Starship con Super Heavy · 36 motores entre 274 piezas.');
console.log('Despegue · 4.000 mB de agua y 60.000 FE. Capacidades por líquido y gas · '+fmt(maxLiquid)+' / '+fmt(maxGas));
for(const [k,label] of [['repetidor','Falcon de carga'],['iss_reciclaje','Falcon con reciclador'],['cisterna','Falcon con cisterna llena'],
    ['crew','Falcon con Dragon'],['luna','Starship lunar'],['red_lunar','Starship con red lunar y palet tras desplegar M-01']]){
  const {aviation,methane,lox,oxygen,transfer}=flight(k);
  console.log(label+' · '+fmt(lox)+' mB de LOX'+(aviation?' · '+fmt(aviation)+' mB de combustible de aviación':'')+
    (methane?' · '+fmt(methane)+' mB de metano':'')+(oxygen?' · '+fmt(oxygen)+' O₂ gaseoso':'')+
    (transfer?' · trasvase de '+fmt(transfer)+' mB por línea por '+fmt(transfer/10*40)+' FE':''));
}
console.log('Solo trabajo de Orbital en serie. Se excluyen los tiempos y energía de CNC, Mekanism y horno.');
console.log('Super Heavy con Torre Mk2 y kit · '+fmt(flight('luna',0,15).methane)+' mB de metano y de LOX en vuelo lunar con reserva predeterminada.');
console.log('Conformadora de casco (laminador) · 45 s por lote sin mejoras. Los equipos y moldes CNC se reutilizan.');
console.log('Energía por lote de conformadora en FE · '+show(formingFE));
for(const route of orders){
  const {order,budget:p}=route;
  if(landing)printRoute(route);
  console.log('\nPedido · '+show(order));
  for(const key of Object.keys(order))if(hulls.has(key))console.log('Por montaje de '+key+' · '+show(flattened(key)));
  console.log('Trabajo · '+fmt(p.energy)+' FE · '+fmt(p.ticks)+' ticks');
  console.log('Insumos brutos de taller y reactor · '+show(p.buy));
  console.log('Sobrantes · '+show(p.stock));
  console.log('Operaciones · '+show(p.operations));
  if(p.tools.length)console.log('CNC y moldes requeridos, reutilizables · '+p.tools.join(' · '));
}

