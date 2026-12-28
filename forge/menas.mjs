// Relieve de las inclusiones, de la cara en sombra (0) al reflejo (3).
// Las rocas de fondo usan la paleta del basalto, la anortosita y el megarregolito de estilo.mjs.
const ores = [
  {
    key:'lunar_ilmenite', metal:'iron', drop:'minecraft:raw_iron',
    rock:0x45464b, mineral:[0x554742,0x8c7059,0xb89479,0xe0c2a4],
    // Láminas estrechas con el borde oxidado.
    veins:[
      [1,2,'..32','2210','10..'], [10,1,'..2','321','10.'],
      [5,5,'...2','.321','2210','10..'], [12,7,'.2','21','00'],
      [1,11,'.32','210'], [7,11,'...3','.221','310.','0...']
    ],
    alternate:[
      [2,1,'..32','.210','10..'], [9,3,'.32.','2210','00..'],
      [1,7,'.32','210'], [5,7,'..2','.31','10.'],
      [11,8,'..23','.210','10..'], [4,12,'.332','210.','0...']
    ]
  },
  {
    key:'lunar_bauxite', metal:'aluminum', drop:'mekorbital:alumina',
    rock:0xa5a5aa, mineral:[0x704334,0xa85f43,0xc9875b,0xe7b883],
    // Nódulos ocres agrupados en la roca clara.
    veins:[
      [2,1,'.32.','2210','.10.'], [11,3,'32.','210','.0.'],
      [6,6,'.32.','2211','1100','.0..'], [1,8,'21','10'],
      [10,10,'.22.','3210','.10.'], [4,12,'32.','210','.0.']
    ],
    alternate:[
      [1,3,'.32','211','10.'], [6,1,'32.','211','.0.'],
      [11,5,'.32.','3211','2100'], [4,7,'.22.','3210','.10.'],
      [8,11,'32.','210','.0.'], [1,12,'32','10']
    ]
  },
  {
    key:'lunar_osmium', metal:'osmium', drop:'mekanism:raw_osmium',
    rock:0x656568, mineral:[0x3f526a,0x6a87ac,0x9eb6ce,0xd0ddeb],
    // Cristales azul acero con facetas angulosas.
    veins:[
      [2,2,'32..','121.','.10.','..0.'], [9,1,'2.','31','10'],
      [11,5,'32.','211','.10'], [5,7,'23..','211.','.210','..10'],
      [1,11,'2..','310','.10'], [10,12,'32..','211.','..10']
    ],
    alternate:[
      [1,3,'32..','221.','.110'], [6,1,'23.','211','.10'],
      [12,3,'32.','110'], [8,7,'32.','211','..0'],
      [2,10,'23..','121.','.110','..00'], [11,11,'32.','121','.10']
    ]
  },
  {
    key:'lunar_copper', metal:'copper', drop:'minecraft:raw_copper',
    rock:0x737377, mineral:[0x76402d,0xba6544,0xe3744e,0xf99675,0x345e56,0x3b7d6b,0x50b698,0x879164],
    // Cobre rojizo con manchas de pátina en los bordes.
    veins:[
      [1,2,'.32.','6210','54..'], [8,1,'.65','654','.4.'],
      [11,5,'32..','2175','.154'], [5,6,'.32','210','.4.'],
      [1,10,'.6.','657','450'], [8,11,'.321','6210','54..']
    ],
    alternate:[
      [3,1,'32.','217','.54'], [10,2,'653.','5210','40..'],
      [1,6,'.6.','650','40.'], [6,7,'..32','.671','540.'],
      [12,10,'32.','215','.04'], [3,12,'632.','5510','.4..']
    ]
  },
  {
    key:'lunar_tin', metal:'tin', drop:'mekanism:raw_tin',
    rock:0x707074, mineral:[0x555961,0xa9acb2,0xd0d3d5,0xf3f4f3],
    // Cristales plateados en escalera, con caras largas y reflejos estrechos.
    veins:[
      [1,2,'32..','221.','.110'], [7,1,'32','20','10'],
      [11,4,'332.','1210','..0.'], [4,7,'..32','3210','10..'],
      [1,11,'32','21','10'], [9,10,'32..','221.','.210','..0.']
    ],
    alternate:[
      [2,1,'332','110'], [9,2,'.32.','3210','10..'],
      [1,6,'32.','21.','110'], [6,6,'32..','221.','.110'],
      [12,9,'32','20','10'], [4,11,'.332','2210','10..']
    ]
  },
  {
    key:'lunar_gold', metal:'gold', drop:'minecraft:raw_gold',
    rock:0x737277, mineral:[0x976223,0xe89f15,0xfae551,0xfffbb2],
    // Pepitas pequeñas y brillantes a lo largo de una fractura discontinua.
    veins:[
      [1,2,'32.','210','.0.'], [6,1,'2','0'], [10,3,'.32.','2210','10..'],
      [4,6,'.32','210','10.'], [11,9,'32.','210'], [1,11,'32','10'],
      [6,11,'.2.','321','10.']
    ],
    alternate:[
      [3,1,'.2.','321','10.'], [11,2,'32','10'], [1,6,'32.','210'],
      [7,5,'32.','221','.10'], [11,8,'.32','210','10.'],
      [3,11,'.32.','2110','.0..'], [9,13,'2','0']
    ]
  }
];

function texture({key,rock,mineral,veins,alternate},pic,shift,alt){
  // Grano determinista y de bajo contraste, sin alterar el azar del mundo.
  let seed=alt?rock^0x43bc74a1:rock;
  const random=n=>{
    seed=(Math.imul(seed,1664525)+1013904223)>>>0;
    return (seed>>>8)%n;
  };
  const grain=new Int8Array(256), vein=new Int8Array(256).fill(-1);
  for(let i=0;i<42;i++){
    const x=random(16),y=random(16),w=1+random(4),h=1+random(2),value=random(19)-9;
    for(let v=y;v<Math.min(y+h,16);v++)
      for(let u=x;u<Math.min(x+w,16);u++)grain[16*v+u]=value;
  }
  for(const [x,y,...rows] of alt?alternate:veins)rows.forEach((row,v)=>{
    for(let u=0;u<row.length;u++)if(row[u]!=='.')vein[16*(y+v)+x+u]=Number(row[u]);
  });
  pic('block/'+key+(alt?'_alt':''),16,16,(x,y)=>{
    const i=y*16+x;
    if(vein[i]>=0)return shift(mineral[vein[i]],random(7)-3);
    const edge=vein[i-16]>=0?-13:vein[i+16]>=0?8:0;
    return shift(rock,grain[i]+edge+random(13)-6);
  });
}

export function lunarOres({put,pic,shift}){
  const assets='assets/mekorbital/',data='data/mekorbital/',recipes=data+'recipes/lunar/';
  const ids=predicate=>ores.filter(predicate).map(({key})=>'mekorbital:'+key);
  const tag=(path,values)=>put('data/'+path+'.json',{replace:false,values});
  // datos.mjs ya incluye todo Orbital.terrain en mineable/pickaxe.
  tag('minecraft/tags/blocks/needs_stone_tool',ids(o=>o.metal!=='gold'));
  tag('minecraft/tags/blocks/needs_iron_tool',ids(o=>o.metal==='gold'));
  for(const kind of ['blocks','items']){
    const root='forge/tags/'+kind+'/';
    for(const {metal,key} of ores){
      tag(root+'ores/'+metal,['mekorbital:'+key]);
      if(['iron','gold','copper'].includes(metal))
        tag('minecraft/tags/'+kind+'/'+metal+'_ores',['mekorbital:'+key]);
    }
    // Forge y Mekanism ya incluyen las otras cinco etiquetas en #forge:ores.
    tag(root+'ores',['#forge:ores/aluminum']);
    tag(root+'ore_rates/singular',ids(o=>o.metal!=='copper'));
    tag(root+'ore_rates/dense',ids(o=>o.metal==='copper'));
  }
  for(const ore of ores){
    const {key,drop,metal}=ore,id='mekorbital:'+key,model='mekorbital:block/'+key,variants=[];
    // Dos disposiciones por mena y caras contiguas distintas. La luz siempre viene de arriba.
    for(const alt of [false,true]){
      texture(ore,pic,shift,alt);
      const suffix=alt?'_alt':'',a=model+suffix,b=alt?model:model+'_alt';
      put(assets+'models/block/'+key+suffix+'.json',{parent:'minecraft:block/cube',
        textures:{particle:a,up:a,down:b,north:a,south:a,east:b,west:b}});
      for(const y of [0,90,180,270])variants.push({model:a,y});
    }
    put(assets+'models/item/'+key+'.json',{parent:model});
    put(assets+'blockstates/'+key+'.json',{variants:{'':variants}});
    // Una sola tirada. Toque de seda conserva la mena y excluye la bonificación de Fortuna.
    put(data+'loot_tables/blocks/'+key+'.json',{
      type:'minecraft:block',random_sequence:'mekorbital:blocks/'+key,
      pools:[{name:'main',rolls:1,entries:[{type:'minecraft:alternatives',children:[
        {type:'minecraft:item',name:id,conditions:[{
          condition:'minecraft:match_tool',
          predicate:{enchantments:[{enchantment:'minecraft:silk_touch',levels:{min:1}}]}
        }]},
        {type:'minecraft:item',name:drop,functions:[
          ...(metal==='copper'?[{function:'minecraft:set_count',count:{type:'minecraft:uniform',min:2,max:5},add:false}]:[]),
          {function:'minecraft:apply_bonus',enchantment:'minecraft:fortune',formula:'minecraft:ore_drops'},
          {function:'minecraft:explosion_decay'}
        ]}
      ]}]}]
    });
  }
  // La enriquecedora de Mekanism admite las otras cinco etiquetas directamente.
  put(recipes+'bauxite_enriching.json',{
    type:'mekanism:enriching',input:{ingredient:{item:'mekorbital:lunar_bauxite'}},
    output:{item:'mekorbital:alumina',count:2}
  });
  // Osmio y estaño ya tienen horno y alto horno por etiqueta. La alúmina tiene horno en aluminio.json.
  function cook(key,item,result,experience,blast){
    const type=blast?'blasting':'smelting';
    put(recipes+key+'_'+type+'.json',{
      type:'minecraft:'+type,category:'misc',ingredient:{item},result,experience,cookingtime:blast?100:200
    });
  }
  for(const blast of [false,true]){
    cook('ilmenite','mekorbital:lunar_ilmenite','minecraft:iron_ingot',.7,blast);
    cook('bauxite','mekorbital:lunar_bauxite','mekorbital:aluminio',.5,blast);
    cook('copper','mekorbital:lunar_copper','minecraft:copper_ingot',.7,blast);
    cook('gold','mekorbital:lunar_gold','minecraft:gold_ingot',1,blast);
  }
  cook('alumina','mekorbital:alumina','mekorbital:aluminio',0,true);
}
