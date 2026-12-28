import fs from 'node:fs';
import {gzipSync} from 'node:zlib';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
process.chdir(path.dirname(fileURLToPath(import.meta.url)));
const root='src/main/resources/';
export const put=(f,s)=>{
  const p=root+f;fs.mkdirSync(path.dirname(p),{recursive:true});
  fs.writeFileSync(p,typeof s==='string'||Buffer.isBuffer(s)?s:JSON.stringify(s,null,2)+'\n');
};
const data='data/mekorbital/',assets='assets/mekorbital/';
export const read=f=>fs.readFileSync(f,'utf8');
// La fila y la columna distinguen dos accesorios con los mismos materiales.
const tablePatterns={
 pasamanos:{pattern:['AIA'],keys:{A:'acero',I:'infundida'},unlock:'infundida'},
 anclaje_mural:{pattern:['A','I','A'],keys:{A:'acero',I:'infundida'},unlock:'infundida'},
 ancla_eva:{pattern:['AIP','HHH'],keys:{A:'acero',I:'infundida',P:'actuador',H:'hilo'},unlock:'actuador'},
 bandera:{pattern:['LCT','AOT',' CT'],keys:{L:'larguero',C:'celeste',T:'tejido',A:'ligera',O:'pepita'},unlock:'tejido'}
};
const java=read('src/main/java/ar/orbital/Orbital.java'),plans=read('src/main/java/ar/orbital/Plans.java');
const keys=t=>[...t.matchAll(/"([a-z0-9_]+)"/g)].map(m=>m[1]);
const retiredTable=keys(plans.split('retiredTable=Set.of(')[1].split(');')[0]);
const inactive=new Set([...keys(plans.split('retiredBench=Set.of(')[1].split(');')[0]),'luz','raices','revestimiento']);
const movedToTable=new Set();
const previous=read('../modelo/taller.txt')
 .replace('primera segunda cofia rv01 descensor','primera segunda cofia')
 .replace(/^desechable\|portico\|.*(?:\r?\n|$)/m,'')
 .replace('iss_habitat|bastidor|500|180|casco litera armario','iss_habitat|bastidor|500|180|casco litera*4 armario')
 .replace('pasamanos*4|banco|','anclaje_mural*4|banco|100|60|acero*2 infundida\npasamanos*4|banco|')
 .replace('|pavimento ladrillo_nether','|hormigon ladrillo_nether')
 // Las dos obras de la versión inicial incluían puertos que ahora son opcionales.
 .replace(/^portico\|obra\|.*$/m,'portico|obra|0|0|estructura*244 riel*154 estante*12 mesa_giratoria*2 cuna escaner grua cabezal*2')
 .replace(/^plataforma\|obra\|.*$/m,'plataforma|obra|0|0|refractario*81 estructura*258 apoyo*8 controlador baliza*4 hormigon*163')
 .trimEnd()+'\nbanco_energia|banco|240|150|banco_12 caja arnes\nala_solar*4|banco|120|120|ala\n';
const legacy=[];
const blueprint=previous.replace(/^((\w+)(?:\*\d+)?)\|(?:banco|bastidor)\|\d+\|\d+\|([^\r\n]+)$/gm,(line,out,id,needs)=>{
 const units=needs.split(' ').reduce((n,token)=>n+Number(token.split('*')[1]??1),0);
 if(inactive.has(id)||units>9)return line;
 movedToTable.add(id);
 legacy.push(line);
 return out+'|mesa|0|0|'+needs;
});
if(legacy.length!==movedToTable.size)throw Error('Falta una receta trasladada a la mesa');
put('orbital/banco_013.txt',legacy.join('\n')+'\n');
put('orbital/taller.txt',blueprint);
const raw={...JSON.parse(read('../modelo/insumos.json')),hormigon:'minecraft:light_gray_concrete'};
put('orbital/insumos.json',raw);
for(const f of fs.readdirSync('../modelo/ejemplos'))if(f.endsWith('.json')&&f!=='metanacion.json')
  put(data+'recipes/'+f,read('../modelo/ejemplos/'+f));
put(data+'recipes/loseta.json',{type:'minecraft:smelting',ingredient:{item:'mekorbital:preforma'},result:'mekorbital:loseta',experience:0,cookingtime:200});
put(data+'recipes/manual.json',{type:'minecraft:crafting_shapeless',ingredients:[{item:'minecraft:book'},{item:'mekanism:ingot_steel'}],result:{item:'mekorbital:manual'}});
// Las fichas de /mek y las recetas CNC se generan desde las mismas cantidades.
const cnc=[
 {id:'chapa',machine:'rolling_mill',material:'acero',amount:2,count:1},
 {id:'separador',machine:'lathe',material:'osmio',amount:1,count:2},
 {id:'revestimiento',machine:'stamper',material:'chapa',amount:2,count:1,mold:'mekanism:steel_casing'}
];
put('orbital/mekmm.json',cnc);
const metals={acero:'forge:ingots/steel',osmio:'forge:ingots/osmium'};
for(const {id,machine,material,amount,count,mold} of cnc){
 const input={ingredient:metals[material]?{tag:metals[material]}:{item:'mekorbital:'+material},amount};
 const recipe={type:'mekmm:'+machine,input,output:{item:'mekorbital:'+id,count}};
 if(mold)recipe.mold={ingredient:{item:mold}};
 put(data+'recipes/'+id+'.json',recipe);
}
// La compilación incremental puede conservar un JSON de la versión previa.
for(const id of retiredTable)fs.rmSync(root+data+'recipes/'+id+'.json',{force:true});
for (const line of blueprint.split(/\r?\n/)) {
 if(!line.includes('|mesa|'))continue;
 const [product,,,,list]=line.split('|'),[id,count]=product.split('*');
 if(['laminador','banco'].includes(id)||retiredTable.includes(id))continue;
 const item=k=>raw[k]||'mekorbital:'+k;
 const result={item:'mekorbital:'+id,count:Number(count||1)};
 // Forge compara exactamente la pila nueva del ítem. Protege equipo usado, cargado o personalizado.
 const ingredient=k=>movedToTable.has(id)?{type:'forge:nbt',item:item(k)}:{item:item(k)};
 const ingredients=list.split(' ').flatMap(tok=>{const [k,n]=tok.split('*');return Array(Number(n||1)).fill(ingredient(k))});
 if(ingredients.length>9)throw Error('No entra en la mesa: '+id);
 if(!tablePatterns[id]){
  put(data+'recipes/'+id+'.json',{type:'minecraft:crafting_shapeless',ingredients,result});
 }else{
  const {pattern,keys:parts}=tablePatterns[id];
  const key=Object.fromEntries(Object.entries(parts).map(([symbol,k])=>[symbol,ingredient(k)]));
  const material=[...pattern.join('')].filter(c=>c!==' ').map(c=>key[c].item);
  if(material.sort().join()!==ingredients.map(x=>x.item).sort().join())throw Error('Patrón distinto del plano de '+id);
  put(data+'recipes/'+id+'.json',{type:'minecraft:crafting_shaped',category:'misc',pattern,key,result});
 }
 if(!movedToTable.has(id))continue;
 const unlock=tablePatterns[id]?.unlock;
 const material=unlock?item(unlock):(ingredients.find(x=>x.item.startsWith('mekorbital:'))??ingredients[0]).item;
 put(data+'advancements/recipes/'+id+'.json',{
  parent:'minecraft:recipes/root',
  criteria:{
   material:{trigger:'minecraft:inventory_changed',conditions:{items:[{items:[material]}]}},
   known:{trigger:'minecraft:recipe_unlocked',conditions:{recipe:result.item}}
  },
  requirements:[['material','known']],rewards:{recipes:[result.item]}
 });
}
for(const dim of ['orbit','moon']){
 const luna=dim==='moon';
 put(data+'dimension_type/'+dim+'.json',{
  ultrawarm:false,natural:false,piglin_safe:false,respawn_anchor_works:false,bed_works:false,has_raids:false,
  has_skylight:true,has_ceiling:false,coordinate_scale:1,ambient_light:luna?.07:.18,min_y:0,height:256,logical_height:256,
  infiniburn:'#minecraft:infiniburn_overworld',effects:'mekorbital:space',monster_spawn_block_light_limit:0,monster_spawn_light_level:0,
  ...(luna?{}:{fixed_time:18000})
 });
 put(data+'dimension/'+dim+'.json',{type:'mekorbital:'+dim,generator:luna?{type:'mekorbital:moon',biome:'mekorbital:moon'}:
 {type:'minecraft:flat',settings:{biome:'minecraft:the_void',features:false,lakes:false,structure_overrides:[],layers:[{height:1,block:'minecraft:air'}]}}});
}
put(data+'worldgen/biome/moon.json',{has_precipitation:false,temperature:0,downfall:0,effects:{fog_color:526603,water_color:2934645,water_fog_color:1638457,sky_color:0},spawners:{},spawn_costs:{},carvers:{},features:[]});
const group=x=>keys(java.split(x+'=List.of(')[1].split(');')[0]);
export const devices=group('machines'), terrain=group('terrain'),blocks=[...devices,...terrain,...group('parts')];
const hidden=keys(plans.split('hidden=Set.of(')[1].split(');')[0]);
const products=blueprint.split(/\r?\n/).filter(x=>x.includes('|')&&!x.startsWith('#')).map(x=>x.split(/[|*]/)[0]);
// Los trabajos definidos después de registeredIds no generan objetos (Torre Mk2).
const registeredPlans=plans.split("registeredIds=List.copyOf")[0];
export const items=[...new Set([...products,...[...registeredPlans.matchAll(/define\("([a-z_0-9]+)"/g)].map(m=>m[1]),...group('specialItems'),'manual','muestra'])].filter(x=>![...hidden,...blocks,'parabolica','revuelo_carga','estreno_dragon','metanacion','lecho'].includes(x));
put(assets+'models/item/canje_eva.json',{parent:'minecraft:item/paper'});
const lang={},english={};
// Cada módulo aporta sus traducciones en idiomas/*.json. Los archivos derivados
// se regeneran con el resto del arte, sin editar tres copias a mano.
const dictionary=new Map();
const placeholders=text=>text.match(/%(?:\d+\$)?s/g)?.sort().join(',')??'';
for(const file of fs.readdirSync('idiomas').filter(f=>f.endsWith('.json')).sort()){
 const entries=JSON.parse(read('idiomas/'+file).replace(/^\uFEFF/,''));
 for(const [key,pair] of Object.entries(entries)){
  if(dictionary.has(key))throw Error('Traducción repetida en '+file+' y '+dictionary.get(key)+': '+key);
  if(!Array.isArray(pair)||pair.length!==2||pair.some(v=>typeof v!=='string'||!v.trim()))
    throw Error('Se requiere [español, inglés] en '+file+': '+key);
  if(placeholders(pair[0])!==placeholders(pair[1]))throw Error('Parámetros distintos en '+file+': '+key);
  dictionary.set(key,file);
  [lang[key],english[key]]=pair;
 }
}
function required(key){
 if(!dictionary.has(key))throw Error('Falta una traducción de '+key+' en idiomas/*.json');
 return lang[key];
}
export const names={};
for(const k of [...blocks,...items])names[k]=required((blocks.includes(k)?'block':'item')+'.mekorbital.'+k);
export const label=k=>names[k]??k;
for(const k of ['methane','aviation_fuel']){
 required('fluid_type.mekorbital.'+k);required('block.mekorbital.'+k);required('item.mekorbital.'+k+'_bucket');
}
for(const k of ['methane','carbon_dioxide','precursor'])required('gas.mekorbital.'+k);
for(const k of ['kit_retorno',...group('specialItems')]){
 for(const part of ['source','cost','use'])required('mekorbital.tip.'+k+'.'+part);
}
required('entity.mekorbital.vehiculo');required('biome.mekorbital.moon');
const tree=[
 ['costura','','chapa'],
 ['cohete','costura','motor'],
 ['despegue','cohete','controlador'],
 ['radio','despegue','repetidor'],
 ['cobertura','radio','antena'],
 ['precursor','radio','cofia'],
 ['huellas','precursor','rv01'],
 ['informe','huellas','sonda'],
 ['captura','despegue','brazo_torre'],
 ['reuso','captura','guia'],
 ['quinta','reuso','orejetas'],
 ['habitat','radio','iss_habitat'],
 ['acople','habitat','puerto'],
 ['eva','acople','eva_casco'],
 ['tanque','acople','tanque_aux'],
 ['orbita_lunar','tanque','ventana'],
 ['l01','orbita_lunar','l01'],
 ['alunizaje','l01','capsula'],
 ['campamento','alunizaje','m01'],
 ['base','campamento','nodo_lunar'],
 ['bandera','alunizaje','bandera'],
 ['auto','campamento','r01'],
 ['enlace','base','radio_lunar'],
 ['aire','base','huerta'],
 ['garaje','base','garaje'],
 ['mina','garaje','excavadora']
];
for(const [k,parent,icon] of tree){
 const key='advancement.mekorbital.'+k;
 required(key);required(key+'.desc');
 put(data+'advancements/'+k+'.json',{...(parent?{parent:'mekorbital:'+parent}:{}),display:{icon:{item:'mekorbital:'+icon},title:{translate:key},description:{translate:key+'.desc'},frame:['base','alunizaje','informe'].includes(k)?'challenge':'task',...(!parent?{background:'mekorbital:textures/block/suelo.png'}:{})},criteria:{real:{trigger:'minecraft:impossible'}}});
}
const soundMap={},soundIds=new Set(group('soundIds'));
for(const subtitle of dictionary.keys()){
 if(!subtitle.startsWith('subtitles.mekorbital.'))continue;
 const k=subtitle.slice('subtitles.mekorbital.'.length);
 if(!soundIds.delete(k))throw Error('Subtítulo sin sonido registrado: '+k);
 soundMap[k]={subtitle,sounds:['mekorbital:'+k]};
}
if(soundIds.size)throw Error('Sonidos sin subtítulos: '+[...soundIds].join(', '));
put(assets+'sounds.json',soundMap);
for(const locale of ['es_ar','es_es'])put(assets+'lang/'+locale+'.json',lang);
put(assets+'lang/en_us.json',english);
for(const k of blocks.filter(k=>!['lunar_bedrock','huella','cultivo','terminal_nave','terminal_iss','terminal_lunar','baliza_rv'].includes(k)))
 put(data+'loot_tables/blocks/'+k+'.json',{type:'minecraft:block',pools:[{rolls:1,entries:[{type:'minecraft:item',name:'mekorbital:'+(k==='orb_pie_litera'?'litera':k)}],conditions:[{condition:'minecraft:survives_explosion'}]}]});
put('data/minecraft/tags/blocks/mineable/pickaxe.json',{replace:false,values:blocks.map(k=>'mekorbital:'+k)});
// Plantilla vacía de GameTest en formato NBT, sin contenido de otros mods.
const short=n=>Buffer.from([n>>8,n&255]),int=n=>Buffer.from([n>>>24,n>>>16&255,n>>>8&255,n&255]),s=x=>Buffer.concat([short(x.length),Buffer.from(x)]);
const tag=(type,name,...v)=>Buffer.concat([Buffer.from([type]),s(name),...v]);
put(data+'structures/empty.nbt',gzipSync(tag(10,'',tag(3,'DataVersion',int(3465)),tag(9,'size',Buffer.from([3]),int(3),int(6),int(6),int(6)),tag(9,'palette',Buffer.from([10]),int(1),tag(8,'Name',s('minecraft:air')),Buffer.from([0])),tag(9,'blocks',Buffer.from([10]),int(0)),tag(9,'entities',Buffer.from([10]),int(0)),Buffer.from([0]))));
// ForgeGradle busca las estructuras por nombre de método al volver a mapear el JAR.
const sourceDir='src/main/java/ar/orbital/';
const empty=fs.readFileSync(root+data+'structures/empty.nbt');
for(const source of fs.readdirSync(sourceDir).filter(name=>name.endsWith('Tests.java'))){
 const tests=read(sourceDir+source);
 for(const [,k] of tests.matchAll(/public\s+static\s+void\s+(\w+)\s*\(\s*GameTestHelper\s+\w+\s*\)/g))
   put(data+'structures/'+k.toLowerCase()+'.nbt',empty);
}
console.log('Recursos:',blocks.length,'bloques,',items.length,'ítems,',tree.length,'avances.');
