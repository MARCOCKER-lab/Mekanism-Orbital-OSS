import {via} from './via.mjs';
import {erector} from './erector.mjs';
import {cabezal} from './cabezal.mjs';
import {controlador} from './controlador.mjs';
import {bankMaterials} from './banco.mjs';
import {methanation} from './metanacion.mjs';
// Atlas original. Un píxel de bloque equivale a un dieciseisavo de metro.
export function orbitalStyle({put,pic,blocks,items,devices,terrain,hash,shift}){
 const D='assets/mekorbital/',B='mekorbital:block/';
 const black=0x161718,dark=0x292a2b,carbon=0x3a3b3b,base=0x4c4c4d,gray=0x69696a,steel=0x818282,edge=0x9fa1a0,
  light=0xc4c6c3,white=0xe1e3df,green=0x13edab,deep=0x086c55,ice=0xbcffed,
  blue=0x22618d,navy=0x143248,gold=0xe4982e,yellow=0xffcb57,red=0xd45335;
 const accents=[green,0x66ccff,0xc371e7,yellow,0xff683f,0xd0ee6d,0x73aeef,0xff835e];
 const font={0:'75557',1:'26227',2:'71747',3:'71717',4:'55711',5:'74717',6:'74757',7:'71111',8:'75757',9:'75717',A:'25755',B:'65656',C:'74447',D:'65556',E:'74647',F:'74644',G:'74557',H:'55755',I:'72227',J:'11152',K:'55655',L:'44447',M:'57755',N:'57775',O:'75557',P:'75744',Q:'75573',R:'75655',S:'74717',T:'72222',U:'55557',V:'55552',W:'55775',X:'55255',Y:'55222',Z:'71247','-':'00700','+':'02720',' ':'00000','/':'11244','>':'42124'};
 function tex(name,background,paint,w=16,h=16,noise=4,path='block/'){
   const arr=Array.from({length:h},()=>Array(w).fill(background));
   function px(x,y,c){if(x>=0&&x<w&&y>=0&&y<h)arr[y][x]=c;}
   function r(x,y,a,b,c){for(let i=x;i<x+a;i++)for(let j=y;j<y+b;j++)px(i,j,c);}
   function rim(x,y,a,b,hi,lo,fill){
     if(fill!==undefined)r(x,y,a,b,fill);
     r(x,y,a,1,hi);r(x,y,1,b,hi);r(x,y+b-1,a,1,lo);r(x+a-1,y,1,b,lo);
   }
   function txt(s,x,y,c){for(const ch of s){for(let j=0;j<5;j++)for(let i=0;i<3;i++)if(((font[ch]||font[' '])[j]>>(2-i))&1)px(x+i,y+j,c);x+=4;}}
   function oct(x,y,a,b,cut,c){for(let i=0;i<a;i++)for(let j=0;j<b;j++)if(Math.min(i,a-i-1)+Math.min(j,b-j-1)>=cut)px(x+i,y+j,c);}
   paint?.({px,r,rim,txt,oct});
   const seed=hash(name);pic(path+name,w,h,(x,y)=>{
      const c=arr[y][x];if(c==null)return null;
      let n=Math.imul(seed+Math.imul(x,97147)+Math.imul(y,85223),1597334677);n^=n>>>15;n=Math.imul(n,3266489917);
      return shift(c,((n>>>5)%(noise*2+1))-noise);
   });
 }
 const tint={dk:dark,bolt:steel,alloy:gray,wire:carbon,white:white,trim:light,bk:black,stripe:gold,lime:green,glow:ice,navy:navy,blue:blue,hot:red,grip:0x63533f};
 for(const [k,c] of Object.entries(tint))tex('mat_'+k,c,null,16,16,3);
 function plate(name,color,trim,fill){
  tex(name,color,({px,r,rim})=>{
    rim(0,0,16,16,shift(color,13),shift(color,-18));rim(1,1,14,14,shift(color,-4),shift(color,-8));
    for(let x of [1,14])for(let y of [1,14])px(x,y,trim);
    if(fill)fill({r,px,rim});
  });
 }
 plate('mat_skin',0xd7dad9,0x899193,({r})=>{r(6,1,4,1,0xb8bcbd);r(6,14,4,1,0xb8bcbd)});
 plate('mat_armor',0xa9aeaf,0x646567,({r})=>{r(0,11,16,1,0x717577);r(0,12,16,1,light);});
 plate('mat_mech',base,edge,({rim,r})=>{rim(3,3,10,10,dark,steel,carbon);for(const y of [4,7,10]){r(4,y,8,1,black);r(4,y+1,8,1,gray);}});
 plate('mat_service',0xbdbfbd,gray,({r,rim})=>{rim(2,3,12,10,steel,white,light);r(9,6,4,3,gray);r(10,7,2,1,black);r(4,5,3,1,blue)});
 tex('mat_floor',base,({r,rim})=>{rim(0,0,16,16,gray,carbon);for(let x of [1,12]){r(x,0,3,16,dark);r(x,0,1,16,gray);for(let i=0;i<4;i++)r(x+1,i*4+2,2,1,steel);}
   for(let i=0;i<4;i++){r(5,i*4+1,6,1,carbon);r(5,i*4+2,6,1,gray)}});
 tex('mat_lane',carbon,({r,px})=>{for(let i=0;i<16;i++){px(0,i,steel);px(15,i,steel);px(1,i,dark);px(14,i,dark);if(i%8!==0){px(2,i,deep);px(13,i,deep)}}
  for(let i=0;i<4;i++){r(4+i,10+i,1,2,light);r(11-i,10+i,1,2,light)}r(2,2,1,4,green);r(13,2,1,4,green);});
 tex('mat_warning',dark,({px,r})=>{for(let x=0;x<16;x++)for(let y=0;y<16;y++)if((x+y)%8<4)px(x,y,gold);r(0,0,16,1,steel);r(0,15,16,1,carbon);});
 tex('mat_grid',0x21305a,({r,px})=>{for(let x of [0,8])for(let y of [0,4,8,12]){r(x,y,8,4,0x121f36);r(x+1,y,6,4,0x273d77);r(x+1,y,6,1,0x415c93);r(x,y+1,8,2,0x20366f);px(x,y,0x827969)}});
 tex('mat_glass',null,({px,r,rim})=>{rim(0,0,16,16,carbon,gray);for(let i=2;i<6;i++){px(i,7-i,0xb2d3e0);px(i+8,24-i-8,0x749aab);}});
 tex('mat_tint',navy,({r,oct})=>{oct(0,0,16,16,3,0x1f4054);for(let i=0;i<9;i++)r(1+i,10-i,3,1,0x365c70);r(1,1,14,1,0x7094a0);r(0,14,16,2,0x102433);});
 tex('mat_vent',carbon,({r,rim})=>{rim(0,0,16,16,black,steel);for(let y=1;y<15;y+=3){r(1,y,14,1,dark);r(1,y+1,14,1,steel);r(1,y+2,14,1,base)}});
 tex('mat_sill',dark,({r,rim})=>{rim(0,0,16,16,steel,carbon);r(2,2,12,12,gray);r(3,2,10,12,base);r(3,4,10,8,black);r(4,5,8,6,deep);r(4,6,8,4,green);r(5,6,6,2,ice);});
 tex('mat_light',dark,({r,rim})=>{rim(0,0,16,16,steel,gray,carbon);for(let x of [2,9]){r(x,0,5,16,light);r(x+1,0,3,16,0xf5ffff);r(x,0,5,1,steel)}});
 tex('mat_monitor',black,({r,rim,px,txt})=>{
    rim(0,0,32,16,steel,carbon,dark);r(2,2,28,12,0x0d1b19);
    r(3,3,14,1,deep);r(26,3,3,1,green);r(19,5,1,8,deep);
    for(let i=0;i<13;i++){px(4+i,8+Math.round(2*Math.sin(i*.6)),green);px(4+i,11,deep);}
    for(let i=0;i<4;i++)r(21,6+i*2,3+i,1,i===2?gold:green);
 },32,16);
 tex('mat_map',dark,({r,rim,px,txt})=>{
  rim(0,0,48,24,gray,black,dark);r(2,2,44,20,0x0b1918);
  for(let x=3;x<46;x+=5)r(x,3,1,18,0x113029);for(let y=4;y<22;y+=5)r(3,y,42,1,0x113029);
  for(let x=0;x<28;x++)for(let y=0;y<17;y++){let u=x-14,v=y-8,d=u*u+v*v;if(d<=26)px(x+3,y+3,d<14?0x16888c:0x1ab3bd);
   if(Math.abs((u*.9+v*.39)**2/150+(v*.9-u*.39)**2/23-1)<.2)px(x+3,y+3,green)}
  r(6,7,3,3,ice);r(31,4,1,16,deep);txt('ISS',34,4,green);r(34,12,10,1,deep);r(34,15,8,1,green);r(34,18,5,1,gold);
 },48,24);
 tex('mat_keys',carbon,({r})=>{for(let y=2;y<15;y+=4)for(let x=1;x<31;x+=3){r(x,y,2,2,x>24?gray:steel);r(x,y+2,2,1,dark)}r(8,12,12,3,gray);r(26,6,3,3,green);},32,16);
 const captions={modulo01:'01 CORE',modulo02:'02 NODO',modulo03:'03 O2',modulo04:'04 HAB',modulo05:'05 EVA',modulo06:'06 COM',modulo07:'07 LAB',modulo08:'08 DOCK',modulo09:'09 SOL',marca_m01:'M-01',marca_iss:'ISS 01',letrero:'LUNA',toma_rover:'R-01',acceso:'ACCESO'};
 for(const [k,label] of Object.entries(captions)){
   tex('tag_'+k,carbon,({r,rim,txt})=>{
     rim(0,0,32,10,steel,black,0x243842);r(1,1,30,1,0x345363);
     txt(label,Math.floor((33-label.length*4)/2),3,white);r(1,8,6,1,green);r(25,8,6,1,green);
   },32,10,2);
 }
 for(const [i,k] of ['aire','ciencias','datos','valvula','banco','taller'].entries()){
   tex('mat_rack_'+k,base,({r,rim,px,oct})=>{
    rim(0,0,16,16,edge,dark,gray);rim(1,1,14,14,steel,base,base);rim(2,2,12,12,dark,steel,carbon);
    if(i===0||i===3){
      for(let x of [3,9]){r(x,3,4,10,black);r(x,4,4,8,steel);r(x+1,3,2,10,light);r(x,6,4,1,i===0?blue:gold);r(x,10,4,2,gray)}
      r(7,4,2,1,green);
    }else if(i===2||i===4){
      for(let y=3;y<14;y+=3){r(3,y,10,2,dark);r(4,y,5,1,steel);px(12,y,i===2?green:gold);px(10,y,deep)}
    }else{
      for(let x=3;x<13;x+=3)r(x,3,1,10,x===3?gold:black);
      rim(4,5,8,6,gray,dark,black);r(5,6,5,1,green);r(5,8,3,1,deep);
    }
   });
 }
 const dirs=['north','south','east','west','up','down'];
 function model(k,fn,cut=false){
  const el=[],textures={particle:B+'mat_mech'};
  function box(x,y,z,X,Y,Z,m,opts={}){
   let faces={};
   for(let d of dirs){
    const src=(typeof m==='string'?m:m[d]||m.all);
    if(!src)continue;
    const key=src.startsWith('@')?src.slice(1):'mat_'+src;
    textures[key]=B+key;
    const w=(d==='east'||d==='west')?Z-z:X-x,h=d==='up'||d==='down'?Z-z:Y-y;
    const full=opts.full||typeof m!=='string'&&m[d]||key.startsWith('tag_')||key.startsWith('face_');
    faces[d]={texture:'#'+key,uv:full?[0,0,16,16]:[0,0,Math.min(16,w),Math.min(16,h)]};
   }
   if([x,y,z].some(q=>q< -16)||[X,Y,Z].some(q=>q>32))throw Error('mesh outside block '+k);
   el.push({from:[x,y,z],to:[X,Y,Z],faces,...(opts.rot?{rotation:opts.rot}:{}),...(opts.glow?{shade:false,forge_data:{block_light:15,sky_light:15}}:{})});
  }
  fn(box);
  put(D+'models/block/'+k+'.json',{parent:'minecraft:block/block',textures,elements:el,...(cut?{render_type:'minecraft:cutout'}:{})});
 }
 const both=(a,b='alloy')=>({north:a,south:a,all:b});
 const led={glow:true,full:true},full={full:true};
 function cube(k,a,b=a,side=b){model(k,box=>box(0,0,0,16,16,16,{up:a,down:'mech',north:b,south:b,east:side,west:side}));}
 function squareMachine(k,index,mode,accent){
   const port=k.startsWith('puerto_'),id='face_'+k;
   tex(id,carbon,({r,rim,px,oct})=>{
      rim(0,0,16,16,gray,dark,base);rim(1,1,14,14,steel,carbon,gray);
      for(let x of [1,14])for(let y of [1,14])px(x,y,black);
      oct(1,2,14,12,2,carbon);oct(2,3,12,10,2,black);
      if(port){
        oct(2,2,12,12,3,dark);oct(3,3,10,10,2,steel);oct(4,4,8,8,2,base);oct(5,5,6,6,1,black);
        if(k==='puerto_fe'){r(8,5,2,2,accent);r(6,7,4,2,accent);r(6,9,2,2,accent);}
        if(k==='puerto_fluido'){r(7,5,2,5,accent);r(6,7,4,3,accent);px(7,7,ice)}
        if(k==='puerto_gas'){r(6,6,2,2,accent);r(9,7,1,2,accent);r(7,9,2,1,accent)}
        if(k==='puerto_datos')for(let x=5;x<=9;x+=2)r(x,6,1,4,accent);
        r(1,7,2,2,accent);r(13,7,2,2,accent);
      }else{
        switch(mode){
         case 0:
          for(let j of [4,9]){r(3,j,10,3,steel);r(4,j,8,1,edge);r(4,j+2,8,1,base);px(3,j+1,dark);px(12,j+1,dark)}
          r(5,7,6,1,light);break;
         case 1:
          for(let x of [3,10]){r(x,3,3,8,base);r(x+1,4,1,6,steel);r(x,5,3,2,accent);}
          r(5,9,6,2,steel);r(6,8,4,1,edge);break;
         case 2:
          oct(3,3,10,10,3,steel);oct(4,4,8,8,2,dark);oct(5,5,6,6,1,accent);oct(6,6,4,4,1,carbon);r(7,7,2,2,ice);break;
         case 3:
          r(3,4,10,6,0x112a28);for(let j=0;j<3;j++)r(4,5+j*2,3+(j+index)%5,1,j===1?deep:green);
          for(let j=0;j<4;j++)px(4+j*2,11,steel);r(10,11,2,1,accent);break;
         default:
          for(let j=3;j<12;j+=2){r(3,j,9,1,gray);px(12,j,accent)}
        }
        r(3,13,10,2,dark);r(4,13,5,1,base);r(10,13,2,1,green);
      }
   },16,16,5);
   tex('lid_'+k,base,({r,rim,px,oct})=>{
    rim(0,0,16,16,steel,carbon,gray);rim(2,2,12,12,base,steel,base);
    for(let x of [1,14])for(let y of [1,14])px(x,y,dark);
    if(port){oct(3,3,10,10,2,dark);oct(4,4,8,8,2,gray);oct(5,5,6,6,1,carbon);r(5,7,6,2,black);r(6,7,4,1,accent);}
    else if(mode===3||mode===2){rim(3,3,10,10,carbon,edge,gray);r(4,5,8,1,steel);r(5,9,6,1,carbon);r(10,10,2,1,accent);}
    else {for(let x of [3,9])for(let y of [4,6,8,10])r(x,y,4,1,dark);r(7,2,2,12,steel);}
   });
   tex('flank_'+k,carbon,({r,rim,px,oct})=>{
     rim(0,0,16,16,gray,dark,base);rim(1,1,14,14,gray,carbon,carbon);
     for(let x of [2,12]){r(x,2,2,12,base);r(x,3,1,10,steel);}
     oct(3,3,10,10,2,dark);oct(4,4,8,8,2,gray);oct(5,5,6,6,1,black);
     if(port||index%2)r(7,6,2,4,accent);else for(let j=0;j<3;j++)r(6,5+j*2,4,1,steel);
     r(4,13,8,1,base);r(6,13,4,1,accent);
   });
   cube(k,'@lid_'+k,'@'+id,'@flank_'+k);
 }
 const types={laminador:0,banco:1,nucleo:2,controlador:3,terminal_lunar:3,terminal_iss:3,terminal_nave:3,compactador:1,reciclador:2,garaje_lunar:1,planta_lunar:2,banco_energia:2,puesto_radio:3,escritorio:3};
 const ports={puerto_fe:0x34f586,puerto_fluido:0x318bf6,puerto_gas:0xffaf46,puerto_calor:0xf7582e,puerto_datos:0x9e88ff};
 [...devices,'puerto_calor','escaner','revision','colector','cargador','cabezal','mesa_giratoria'].forEach((k,i)=>squareMachine(k,i,types[k]??i%5,ports[k]??accents[i%accents.length]));

 // La conformadora tiene un volumen real de tres bloques de ancho y dos de alto.
 const pale=0xa8ffdb, graphite=0x373b3f, silver=0x858c90;
 tex('mat_cast',graphite,({r,rim,px})=>{
   rim(0,0,16,16,0x52585b,0x191b1e,0x292d30);rim(1,1,14,14,0x868d90,0x484d50,0x5a6064);
   rim(2,2,12,12,0x757a7d,0x666b70,0x707579);for(let x of [2,13])for(let y of [2,13])px(x,y,graphite);
 },16,16,6);
 tex('mat_slot',black,({r,rim})=>{rim(0,0,16,16,base,black,graphite);rim(1,1,14,14,silver,base,dark);for(let y=3;y<14;y+=3){r(3,y,10,1,black);r(3,y+1,10,1,base)}});
 tex('mat_hydraulic',dark,({r,rim})=>{rim(0,0,16,16,black,carbon,graphite);for(let x of [2,10]){
  r(x-1,0,6,16,black);r(x,0,4,16,base);r(x+1,0,2,16,steel);r(x+1,0,1,16,light);}
  r(0,0,16,2,base);r(0,14,16,2,carbon);r(1,13,14,1,silver);});
 tex('mat_piston',carbon,({r,rim,px})=>{
   rim(0,0,16,16,gray,black,graphite);rim(2,0,12,16,dark,base,carbon);rim(4,2,8,12,black,gray,dark);
   r(6,5,4,7,base);r(7,5,1,7,edge);r(5,3,6,1,pale);r(3,11,1,3,steel);r(12,11,1,3,steel);
 });
 tex('mat_hazard',0x29292a,({px,r})=>{for(let x=0;x<16;x++)for(let y=1;y<7;y++)if((x+Math.floor(y*.7))%8<4)px(x,y,y===1?0xf6c359:0xd69521);
   r(0,0,16,1,base);r(0,7,16,1,black);
 },16,8,7);
 for(let i=0;i<6;i++)tex('mat_icon'+i,black,({r,rim,px})=>{
   rim(0,0,16,16,graphite,black,0x53595b);rim(1,1,14,14,silver,base,graphite);rim(2,2,12,12,dark,base,0x101817);
   const mark=[
    ['........','##....##','###..###','.######.','..####..','...##...','........','........'],
    ['##....##','###..###','.##.##..','..###...','...###..','..##.##.','###..###','##....##'],
    ['..###...','.##.....','..##...#','###.##.#','.#..###.','.#...##.','..##..#.','...###..'],
    ['...###..','..###...','..##....','.######.','....###.','...###..','...##...','..#.....'],
    ['..####..','.##..##.','##....##','##....##','##....##','##....##','.##..##.','..####..'],
    ['....##..','...####.','......##','..####..','.######.','##....##','##...##.','.####...']
   ][i];for(let y=0;y<8;y++)for(let x=0;x<8;x++)if(mark[y][x]==='#')px(x+4,y+4,pale);
 });
 tex('mat_display',black,({r,rim,px})=>{
   rim(0,0,32,10,base,dark,black);
   for(let x of [3,6,24,27]){r(x,2,2,5,carbon);r(x,5+(x%2),1,3-(x%2),pale);}
   r(11,2,10,2,pale);r(14,1,4,1,pale);r(10,6,12,2,base);r(12,6,8,1,edge);
 },32,10);
 tex('mat_conveyor',carbon,({r,rim,px})=>{
   rim(0,0,32,8,steel,black,graphite);rim(5,1,22,6,dark,base,black);
   r(7,3,18,1,base);r(7,5,18,1,carbon);
   for(let i=0;i<3;i++){px(2+i,1+i,pale);px(2+i,6-i,pale);px(29-i,1+i,pale);px(29-i,6-i,pale)}
 },32,8,5);
 tex('mat_belt',base,({r,px,rim})=>{rim(0,0,16,16,gray,black,dark);for(let i=1;i<15;i+=4){r(i,3,3,10,graphite);r(i+1,4,1,6,gray)}});
 tex('mat_pale',pale);
 tex('mat_chapa',0xaab2b4,({r,px})=>{r(0,0,16,1,0xd7dfe0);r(0,15,16,1,0x7c868a);r(0,1,1,14,0xc4ced2);},16,16,6);
 model('laminador',b=>{
   b(-16,0,-16,32,27,.1,{north:'vent',south:'mech',east:'cast',west:'cast',up:'slot',down:'dk'},full);
   for(let x of [-14,2,18])b(x,27,-14,x+12,30,-2,'slot',full);
   b(-16,0,0,32,3,15,'dk');b(-15,1,1,31,5,14,'wire');b(-6,4,1,22,6,15,'cast',full);
   b(-15,5,0,31,31,2,'mech',full);
   for(let x of [-16,22]){
    b(x,0,0,x+10,32,16,both('slot','cast'),full);
    b(x+.5,.5,15.9,x+9.5,9,16.5,{all:'wire',south:'icon0'},full);
    b(x+.3,9,15.8,x+9.7,22.4,16.45,both('piston','wire'),full);
    b(x+.35,22.5,15.9,x+9.65,31.7,16.45,both('slot','wire'),full);
    b(x+1,22.2,4,x+9,31.8,12,{all:'dk',up:'cast'},full);
    b(x+2.6,19.2,16.45,x+7.4,20.05,16.6,'pale',led);
    for(let z of [1,13])b(x+.5,1,z,x+9.5,30,z+1,'dk');
   }
   b(-6,22.5,0,22,32,16,{all:'cast',north:'vent',south:'display'},full);
   b(-6,22,13,22,23,16.2,'wire');b(2.5,28.5,16.05,13.5,30,16.2,'pale',led);
   for(let x of [-2,9]){b(x,32-0.05,4,x+9,32,13,'slot',full);b(x,13,6,x+4,22,10,'alloy');b(x+1,13,9.95,x+2,22,10.1,'trim');}
   b(-5,0,15,21,4,32,{all:'belt',south:'conveyor'},full);
   for(let x of [-5,19])b(x,4,15,x+2,6.1,32,'wire');
   for(let z=15;z<31;z+=2){
     b(-3,4.1,z,19,5.7,z+1.8,'wire');b(-3,5.7,z+.2,19,6,z+1.3,'alloy');b(-3,6,z+.35,19,6.1,z+.79,'bolt');
   }
 });
 model('orb_matriz',b=>{
   b(-5.6,0,3,21.6,4,14,'dk');
   b(-4.8,1,13.85,20.8,4,14.1,both('hazard','wire'),full);
   b(-4.9,0,4,20.9,.8,13,'alloy');
   for(let x of [-1,10]){b(x,4,7,x+4,14,11,'alloy');b(x+.5,4,10.99,x+1.5,14,11.1,'trim');}
 });
 model('orb_rodillos',b=>{b(-2,0,1,18,.6,13,'chapa',full);b(-2,.6,1,18,.85,12,'chapa',full);});
 // Banco. WorkshopDisplay usa estas medidas sin reescalar. Los apoyos de 10 px
 // dejan 28 px entre caras. La corredera abraza la viga por arriba y abajo.
 bankMaterials(tex);
 model('orb_viga',b=>{
   for(let y of [.5,5]){
     b(-6,y,6,22,y+1.5,10,'bolt');
     b(-6,y+.45,10,22,y+1.05,10.25,'trim');
   }
   for(let x of [-3,4,10,17])b(x,2,7,x+2,5,9,'alloy');
   b(-6,2.5,5.5,22,3.5,6.25,'wire');
 });
 model('orb_columna',b=>{
   for(let y of [0,14])b(3.5,y,3.5,12.5,y+2,12.5,'wire');
   b(4,2,6.5,12,14,9.5,{all:'bank_spine',east:'bank_track',west:'bank_track'},full);
   for(let x of [5,9])for(let z of [4.5,9.5]){
     b(x,2,z,x+2,14,z+2,'bolt');
     const front=z<8?z-.2:z+2;
     b(x+.45,2,front,x+1.05,14,front+.2,'trim');
   }
 });
 model('orb_central',b=>{
   b(3,0,3,13,1,13,'dk');
   b(3,1,3,13,3,13,both('bank_collar','wire'),full);
   b(3,3,3,13,8,13,{all:'bank_bearing',up:'bank_cap',down:'dk'},full);
 });
 model('orb_cabezal',b=>{
   b(3,0,11,13,10,14.5,{south:'bank_carriage',all:'bank_track',up:'bank_collar',down:'dk'},full);
   b(3,0,1.5,13,10,5,{north:'bank_cap',all:'bank_track',up:'bank_collar',down:'dk'},full);
   b(3,8.5,5,13,10,11,{all:'wire',up:'bank_bearing'},full);
   b(3,0,5,13,2.5,11,'wire');
   b(3,-3,2,13,0,14,both('bank_clamp','dk'),full);
   for(let x of [4.5,10]){
     b(x,-9,6.5,x+1.5,-3,9.5,'bolt');
     b(x+.4,-9,9.5,x+.95,-3,9.7,'trim');
   }
   b(4,-11,4,12,-9,12,'wire');
   b(6,-12,6,10,-11,10,'alloy');
   for(let x of [4,11])b(x,-11.5,5,x+1,-11,11,'stripe');
 });
 model('banco',b=>{
  b(0,0,0,16,16,16,{all:'bank_panel',up:'bank_table',down:'dk',south:'bank_console'},full);
 });
 for(const k of ['controlador','terminal_nave','terminal_iss','terminal_lunar','puesto_radio','garaje_lunar']){
   model(k,b=>{
    b(.1,0,.1,15.9,16,15.9,{all:'@flank_'+k,up:'@lid_'+k,down:'mech',north:'monitor',south:'monitor'},full);
    b(0,1,0,16,4,16,both('display','dk'),full);b(0,13,0,16,15.6,16,both('belt','dk'),full);
    for(let x of [0,14]){b(x,4,0,x+2,13,16,'alloy');b(x+.4,5,16,x+1.6,9,16.1,'lime',led);}
    b(2,5,15.92,14,12.5,16,both('monitor','mech'),led);b(2,5,0,14,12.5,.08,both('monitor','mech'),led);
   });
 }
 model('escritorio',b=>{
  b(0,0,2,16,2,15,'wire');b(1,2,3,15,3,14,'alloy');b(2,3,3,14,12,12,both('vent','service'),full);
  b(-1,11,1,17,13,16,'wire');b(-1,13,1,17,14,16,'skin',full);
  b(2,14,9,14,14.55,15,'keys',full);
  for(let x of [0,15])b(x,14,10,x+1,14.5,13,'lime',led);
  b(6,14,3,10,22,6,'dk');b(-2,15,4,18,26,6,'cast',full);
  b(-1.4,15.6,6,17.4,25.45,6.6,both('map','wire'),led);b(10,11.8,16,14,12.6,16.2,'lime',led);
 });


 // Puertos con manguito de cuatro caras y ranura escalonada.
 for(const [k,tone] of Object.entries({...ports,puerto_fe:0x399853,puerto_gas:0xb0754d,puerto_fluido:0x326cb4,puerto_calor:0xb05029,puerto_datos:0x8d6ead})){
   tex('conn_'+k,0x242224,({r,rim,px})=>{
     rim(0,0,12,12,0x322f31,0x141214,0x211f20);rim(1,1,10,10,shift(tone,10),shift(tone,-10),0x171517);
     rim(2,2,8,8,tone,shift(tone,-4));rim(3,3,6,6,0x111013,0x252325);
     for(let x of [1,5,9])for(let y of [1,10])px(x,y,shift(tone,24));
   },12,12,7);
   tex('cap_'+k,carbon,({rim})=>{rim(0,0,16,16,base,dark,0x464347);rim(1,1,14,14,dark,base);rim(3,3,10,10,0xb58361,0x925f47,0x272325);rim(4,4,8,8,0x9f7458,0xb88462);});
   tex('mat_stud',0x606060,({r,rim})=>{rim(0,0,4,12,steel,carbon);r(0,2,4,1,gray);r(0,8,4,2,base);r(0,10,4,1,gray);},4,12);
   model(k,b=>{
     b(0,0,0,16,3,16,'dk');b(.5,3,.5,15.5,3.6,15.5,'wire');
     b(2,3,2,14,16,14,{all:'wire',up:'@cap_'+k,down:'dk'},full);
     for(let x of [1,12])for(let z of [1,12])b(x,3,z,x+3,13.6,z+3,{all:'stud',up:'alloy'},full);
     for(let i of [false,true]){
       let s=i?0:13.5;
       b(3,3,s+.48,13,13,s+2.02,'dk');
       b(3.5,3.5,s,12.5,12.5,s+2.5,both('@conn_'+k,'bk'),full);
       b(s+.48,3,3,s+2.02,13,13,'dk');
       b(s,3.5,3.5,s+2.5,12.5,12.5,{all:'bk',west:'@conn_'+k,east:'@conn_'+k},full);
     }
   });
 }
 model('parabola',b=>{
  b(0,0,0,16,4,16,'cast',full);b(2,4,2,14,8,14,'dk');
  b(3,8,3,13,12,13,{all:'hazard',up:'wire',down:'wire'},full);
  b(4,12,4,12,16,12,'hydraulic',full);
 });
 for(const k of ['estructura','bastidor','grua','orb_celosia']){
   model(k,b=>{
     for(let x of [0,13])for(let z of [0,13])b(x,0,z,x+3,16,z+3,'alloy');
     for(let y of [0,14])b(0,y,0,16,y+2,16,'wire');
     for(let edge of [2,12])for(let n of [45,-45]){
       const d=edge+(n>0?.125:-.125);
       b(7,0,d,9,16,d+2,'bolt',{rot:{origin:[8,8,8],axis:'z',angle:n,rescale:false}});
       b(d,0,7,d+2,16,9,'bolt',{rot:{origin:[8,8,8],axis:'x',angle:n,rescale:false}});
     }
   });
 }
 for(const k of ['cuna','soporte'])model(k,b=>{
   b(0,0,0,16,3,16,{up:'wire',down:'dk',all:'bank_foot'},full);
   b(1,3,1,15,14,15,{up:'dk',down:'dk',all:'bank_panel'},full);
   b(0,13,0,16,16,16,{up:k==='cuna'?'bank_socket':'bank_table',all:'bank_edge',down:'dk'},full);
   if(k==='cuna')b(2,16,3,14,17,13,{up:'bank_cap',down:'dk',all:'bolt'},full);
 });
 for(const k of ['apoyo','adaptador_ligero','carro','estante'])model(k,b=>{
   b(0,0,0,16,3,16,'wire');b(1,3,1,15,14,15,both('hydraulic','cast'),full);
   b(0,13,0,16,16,16,{up:'cast',all:'hazard'},full);
 });
 for(const k of ['pavimento','revestimiento','cimiento','suelo','placa','colector','manta_blanca','panel_blanco','casco_iss','radiador'])cube(k,
   ({pavimento:'cast',suelo:'floor',manta_blanca:'skin',panel_blanco:'skin',casco_iss:'armor',radiador:'vent',revestimiento:'armor',colector:'mech',cimiento:'cast'})[k]||'cast');
 model('bus_datos',b=>{b(0,0,4,16,2,12,'wire');b(0,1.9,6,16,2.5,7,'lime');b(0,1.9,9,16,2.5,10,'alloy');b(7,0,3,9,3,13,'alloy');});
 for(const k of ['baliza','orb_luz_ruta','orb_baliza_lunar'])model(k,b=>{
   b(3,0,3,13,2,13,'cast',full);b(5,2,5,11,7,11,'dk');b(6,7,6,10,11,10,k==='baliza'?'stripe':'pale',led);b(5,11,5,11,13,11,'wire');
 });


 for(const [k,tag] of Object.entries(captions)){
  model('orb_'+k,b=>{
    b(0,0,0,16,16,16,'armor',full);
    for(let z of [-2.2,16]){
     b(-9,1,z,25,14,z+2.2,'wire');
     b(-8,2,z-.01,24,12,z+2.21,both('@tag_'+k,'dk'),led);
     b(-10,0,z,26,1,z+2.2,'trim');b(-6,.1,z-.1,22,.9,z+2.3,'pale',led);
     for(let v of [-13,26])b(v,1,z,v+3,12,z+2,'bolt');
    }
  });
 }
 cube('orb_piso_guia','lane','cast');
 cube('orb_revestido','service','skin');
 cube('orb_chasis','cast','vent');
 cube('orb_fuste','alloy','hydraulic');
 cube('orb_valvula','cast','rack_valvula');
 cube('orb_plataforma_lunar','cast','mech');cube('orb_plataforma_aux','warning','wire');
 cube('orb_pasarela_lunar','lane','belt');
 cube('orb_base_rover','floor','vent');
 for(let k of ['aire','ciencias','datos'])model('orb_rack_'+k,b=>{
  b(0,0,0,16,16,16,{up:'armor',down:'alloy',all:'rack_'+k},full);
  for(let x of [0,14]){b(x,0,-1,x+2,16,17,'trim');b(x,3,-1.2,x+2,5,17.2,'alloy');}
  if(k==='datos')b(3,4,-1.25,13,12,17.25,both('monitor','dk'),led);
 });
 for(let [k,east] of [['orb_izquierdo',false],['orb_derecho',true]]){
  model(k,b=>{
    b(0,0,0,16,16,16,{all:'armor',south:'rack_datos',north:'rack_datos'},full);
    let x=east?-1:12;
    b(x,0,-2,x+5,16,18,'dk');b(x+1,0,-2.5,x+4,16,18.5,'bolt');
    let r=east?5:8;b(r,2,-2.6,r+2,14,18.6,'stripe');
    for(let y of [1,13])b(r-1,y,-2.7,r+3,y+2,18.7,'wire');
    b(x+1.5,4,-2.7,x+3.5,12,18.7,'pale',led);
  });
 }
 model('orb_techo_luz',b=>{
   b(0,0,0,16,16,16,'skin',full);b(2,-1,0,14,1,16,{all:'wire',down:'light'},led);
 });
 for(let k of ['orb_borde_oeste','orb_borde_este']){
  model(k,b=>{
   let east=k.endsWith('este')&&!k.endsWith('oeste');
   b(0,0,0,16,16,16,'service',full);
   for(let i=0;i<4;i++){
     let x=east?-2*(i+1):16+2*i;
     b(x,5+i*2,0,x+2.1,16,16,i===1?'pale':i===2?'dk':'trim',i===1?led:{});
   }
   b(east?-1:13,2,0,east?3:17,4,16,'bolt');
  });
 }
 model('orb_techo_lunar',b=>{b(0,0,0,16,9,16,{up:'skin',all:'armor'},full);});
 for(const side of ['este','oeste'])for(const rib of [true,false])model('orb_'+(rib?'aro_':'oreja_')+side,b=>{
   const east=side==='este';
   for(let i=0;i<5;i++){
     const x=east?0:i*3.1,w=16-i*3.1;
     b(x,i*3.18,0,x+w,(i+1)*3.18,16,rib?(i===2?'bolt':'wire'):(i===0?'alloy':i===1?'blue':'trim'));
   }
 });
 model('orb_montante',b=>{b(-2,0,0,18,16,16,{north:'cast',south:'cast',all:'hydraulic'},full);b(-2.25,12,0,18.25,14,16,'alloy')});
 model('orb_ventana_lunar',b=>{b(0,0,0,16,16,16,{north:'tint',south:'tint',west:'tint',east:'tint',all:'wire'},full);
   for(let y of [0,14])b(-.4,y,-.4,16.4,y+2,16.4,'wire');});
 model('ventana',b=>{b(0,0,0,16,16,16,'glass',full);for(let y of [0,14.4])b(-.25,y,-.25,16.25,y+1.6,16.25,'wire');},true);
 model('puerta_estanca',b=>{
   b(0,0,0,16,16,16,{all:'service',east:'rack_datos',west:'rack_datos'},full);
   for(let z of [0,14])b(-1,0,z,17,16,z+2,'stripe');
   b(-1.1,3,4,17.1,12,12,'sill',led);
 });
 model('orb_pie_lunar',b=>{b(0,0,0,16,3,16,'wire');b(2,3,2,14,5,14,'alloy');b(4,5,4,12,16,12,'hydraulic',full);b(2,13,2,14,16,14,'stripe');});
 model('orb_patin',b=>{b(0,4,0,16,12,16,'wire');b(1,7,-2,15,9,18,'alloy');});
 model('orb_pilar_solar',b=>{b(5,0,5,11,16,11,'alloy');b(4,5,4,12,8,12,'wire');b(7,0,4,9,16,5,'stripe');});
 model('orb_soporte_solar',b=>{b(5,0,5,11,8,11,'wire');b(0,6,5,16,10,11,'alloy');b(4,5,4,12,12,12,'cast',full);});
 model('orb_nucleo_solar',b=>{b(0,5,5,16,10,11,'bolt');b(4,1,1,12,15,15,'dk');b(5,0,4,11,16,12,'alloy');});
 model('ala_solar',b=>{b(0,7,0,16,9,16,{up:'grid',down:'wire',all:'bolt'},full);b(6,4,0,10,7,16,'alloy');});
 model('orb_panel_orbital',b=>{b(0,0,7,16,16,9,both('grid','bolt'),full);b(6,0,9,9,16,11,'alloy');});
 model('orb_guia_cable',b=>{b(0,0,5,16,2,11,'dk');b(0,2,6,16,3,7,'stripe');b(0,2,9,16,3,10,'alloy');});
 model('orb_cupula_lunar',b=>{
   b(0,0,0,16,6,16,'cast',full);b(2,6,2,14,11,14,'wire');
   for(let i=0;i<5;i++)b(-5+i*2,11+2*i,-5+i*2,21-i*2,13+2*i,21-i*2,i===0?'alloy':'trim');
 });
 model('orb_tobera_luz',b=>{b(0,0,0,16,16,16,'cast',full);b(.9,2,-1,15.1,6,17,'pale',led);b(1,8,-1,15,15,17,'slot',full);});
 model('pasamanos',b=>{b(0,6.5,6.5,16,8.5,8.5,'stripe');for(let x of [1,12])b(x,5,6,x+3,10,10,'wire');});
 model('litera',b=>{b(0,0,-7,16,4,21,'wire');b(0,4,-7,16,7,21,'skin');b(1,7,-7,15,10,1,'trim');b(0,7,4,16,11,21,'blue');b(0,7,4,16,11.1,6,'trim');});
 model('cultivo',b=>{b(0,0,0,16,4,16,'cast',full);b(1,4,1,15,6,15,'grip');for(let i=0;i<4;i++)b(1+i*4,6,1,4+i*4,10+(i%3),15,'@cultivo',full);});
 model('orb_plataforma_aux',b=>b(0,0,0,16,16,16,{up:'warning',all:'wire'},full));
 model('orb_ducto',b=>{b(1,6,0,6,10,16,'wire');b(7,6,0,14,10,16,'alloy');});
 for(let k of ['terminal_iss','terminal_lunar','puesto_radio'])model(k,b=>{
   b(0,0,0,16,12,16,both('rack_datos','service'),full);
   b(0,12,0,16,14,16,'trim');b(2,14,9,14,14.3,15,'keys',full);
   b(6,14,3,10,21,6,'dk');b(0,16,4,16,26,6,'wire');
   b(1,16.5,3.9,15,25.5,6.1,both(k==='terminal_lunar'?'monitor':'map','dk'),led);
 });
 for(const k of ['orb_toma_rover','orb_acceso'])model(k,b=>{
   b(0,0,0,16,16,16,both('cast','service'),full);b(2,4,-.4,14,13,16.4,both('@tag_'+k.slice(4),'dk'),led);
 });
 for(const k of ['orb_ventana_lunar','orb_botonera','orb_aleta','orb_rejilla','orb_aerador','orb_patines','orb_admision','orb_aleron','orb_ranura','orb_flanco','orb_cubierta_frontal','orb_consola','orb_bateria','orb_zapata','orb_calzada','orb_casco_rover']){
   if(blocks.includes(k)&&k!=='orb_ventana_lunar')cube(k,'cast',k==='orb_consola'?'monitor':'mech');
 }
 // Grano lunar irregular por inclusiones, con bandas de color cortas y sin patrón de cuadrícula.
 for(const [i,k] of terrain.entries()){
    const s=[0x89898c,0x656568,0x45464b,0xa5a5aa,0x7b797d,0x4c4b5b,0x879fa9,0x343239][i];
    tex(k,s,({r,px})=>{for(let n=0;n<42;n++){
       const seed=hash(k+'b'+n*217);let x=seed%16,y=(seed>>>13)%16;
       const v=(seed>>>5)%19-9;r(x,y,1+(seed>>>7)%4,1+(seed>>>3)%2,shift(s,v));
       if(n%4===0){px(x,y,shift(s,-17));px(x,y+1,shift(s,16));}
       if(i===6&&n%5===0)r(x,y,1,2,0xb4daf2);
    }},16,16,i===0?6:8);
 }


 // Atlas de metal cepillado, cerámica y paneles. El centro blanco es para luz y colores sólidos.
 pic('shell',128,128,(x,y)=>{
   if(Math.abs(x-64)<3&&Math.abs(y-64)<3)return 0xffffff;
   const u=x%64,v=y%64,rand=(Math.imul(15485863,x+991*y)>>>10)%9-4;
   if(x<64&&y<64){
     let n=[4,6,7,3,-2,-4,-6,-6,-4,-3,-2,0,1,2,3,2][u>>2]+(v*37%11>>2);
     if(u===0||v===63)n-=44;else if(u===1||v===0)n+=13;
     if((u===3||u===61)&&(v%8===3))n=-73;
     if(v===2&&u%7===2)n=-36;
     return shift(0xe4e6e5,n+rand);
   }
   if(x>=64&&y<64){
     const row=v%8,a=(u+4*(v>>3))%8;
     return shift(a===0||row===0?0x898989:row===1?0xededed:0xd7d7d7,rand+(Math.floor(u/8)*3+(v>>3)*11)%15);
   }
   if(x<64){
     const n=u===0||v===0?-65:u===1||v===1?7:u===63||v===63?-28:0;
     if([6,57].includes(u)&&[7,56].includes(v))return 0x848684;
     if(u>=27&&u<37&&v>56&&v<59)return 0xbabdbf;
     return shift(0xf1f2f1,rand+n+(v>>4));
   }
   return shift(0xe0e3e2,rand+(v%12===1?-37:v%12===2?16:0));
 });
 controlador({tex,put});
 methanation({tex,model});

 // Esclusa lunar clara. Las dos hojas comparten junta y marco. Solo un piloto por lado.
 tex('mat_satin',0xc6ccce,({r,px})=>{
   r(0,0,16,1,0xd6dbdb);r(0,15,16,1,0xa6afb3);
   px(1,1,0x959ea1);px(14,1,0x959ea1);
 },16,16,2);
 tex('mat_seal_door',0x828d94,({r,rim,px})=>{
   r(0,0,2,32,graphite);r(14,0,2,32,graphite);
   r(2,1,12,30,0xacb5b8);r(3,1,1,30,0xd6dbdc);
   r(12,1,1,30,0x929b9f);r(0,0,16,1,graphite);r(0,31,16,1,graphite);
   rim(4,4,8,7,graphite,steel,0x192c3a);r(5,5,6,1,0x5e8593);r(5,6,3,1,0x32576b);
   r(5,13,6,1,0x576269);r(6,13,4,1,pale);
   r(3,23,10,1,0x949fa4);r(4,24,8,1,0xbfcbcd);
   for(let x of [4,11])for(let y of [2,28])px(x,y,gray);
 },16,32,2);
 for(let [k,v] of [['orb_nodo_puerta',8],['orb_admision',0]]){
    model(k,b=>{b(0,0,0,16,16,16,both('seal_door','wire'),full);});
    const path=D+'models/block/'+k+'.json';
    // Las coordenadas UV se definen en la escala 0–16 de Minecraft.
    put(path,{textures:{particle:B+'mat_satin',s:B+'mat_satin',door:B+'mat_seal_door'},elements:[
      {from:[0,0,0],to:[16,16,16],faces:Object.fromEntries(dirs.map(d=>[d,['north','south'].includes(d)?
        {texture:'#door',uv:[0,v,16,v+8]}:{texture:'#s'}]))}]});
 }
 for(const k of ['orb_derecho','orb_izquierdo','orb_tobera_luz']){
   model(k,b=>{b(0,0,0,16,16,16,'satin',full);
      if(k==='orb_tobera_luz')b(5,4,15.99,11,5,16.12,'pale',led);
      else {let x=k==='orb_derecho'?0:14.5;b(x,0,15.98,x+1.5,16,16.13,'wire');}
   });
 }
 for(const k of ['orb_acceso','orb_marca_m01']){
   model(k,b=>{b(0,0,0,16,16,16,'satin',full);
       b(.9,4,-.1,15.1,11,16.1,both('@tag_'+k.slice(4),'wire'),full);});
 }
 model('orb_botonera',b=>{b(0,0,0,16,16,16,'satin',full);
   b(-.16,4,5,16.16,13,11,{west:'icon2',east:'icon2',all:'dk'},full);});
 model('orb_valvula',b=>{b(0,0,0,16,16,16,'satin',full);
   b(-.16,3,3,16.16,6,13,{west:'vent',east:'vent',all:'dk'},full);});


 // Item transforms for multi-block machinery
 for(const [k,s,y,angle] of [['laminador',.225,-1.5,27],['escritorio',.43,-1.8,24],['puesto_radio',.43,-1.8,24],['antena',.42,-1.65,34],['litera',.43,.8,38],['bandera',.46,-3.0,22],['terminal_iss',.43,-1.8,24],['terminal_lunar',.43,-1.8,24]]){
   const pose=(pitch,yaw,h,m=1)=>({rotation:[pitch,yaw,0],translation:[k==='bandera'?-1.25:0,h,0],scale:Array(3).fill(s*m)});
   put(D+'models/item/'+k+'.json',{parent:'mekorbital:block/'+k,display:{gui:pose(24,angle,y),ground:pose(0,0,2,.55),fixed:pose(0,180,y),firstperson_righthand:pose(10,40,0,.7),firstperson_lefthand:pose(10,40,0,.7),thirdperson_righthand:pose(65,40,1,.55),thirdperson_lefthand:pose(65,40,1,.55)}});
 }
 put(D+'models/block/pavimento.json',{parent:'minecraft:block/cube_all',textures:{all:'minecraft:block/light_gray_concrete'}});

 via({tex,model,full,led,both});
 erector({tex,model,full,led,both});
 cabezal({tex,model,full,led,both});
 // FIN DE MODELOS
}
