// Equipamiento interior. Los frentes miran al norte y el distintivo al pasillo central.
export function decor({put,pic,blocks,items,devices,terrain,hash,shift}){
 const root='assets/mekorbital/', path='mekorbital:block/';
 const ink=0x111d23,slate=0x273a42,ivory=0xe6eeee,mint=0x54efbe,sky=0x65c6ff,amber=0xffbd58;
 const colors={
  orbita:sky,terreno:amber,enlace:0xd098ed,circuito:mint,
  muestras:0x92d880,viveres:0xe79274,ranura:0xeeae4f
 };
 const font={
  0:'75557',1:'26227',2:'71747',3:'71717',4:'55711',5:'74717',6:'74757',7:'71111',8:'75757',9:'75717',
  A:'25755',B:'65656',C:'74447',D:'65556',E:'74647',G:'74557',I:'72227',L:'44447',
  H:'55755',M:'57755',N:'57775',O:'75557',P:'75744',R:'75655',S:'74717',T:'72222',U:'55557',V:'55552'
 };
 function texture(id,w,h,base,draw,grain=0){
  const pixels=Array(w*h).fill(base);
  function dot(x,y,c){if(x>=0&&x<w&&y>=0&&y<h)pixels[x+y*w]=c;}
  function rect(x,y,a,b,c){for(let j=0;j<b;j++)for(let i=0;i<a;i++)dot(x+i,y+j,c);}
  function label(word,x,y,c){
   for(let letter of word){
    if('ÁÉÍÓÚ'.includes(letter)){dot(x+1,y-2,c);dot(x+2,y-3,c);letter=letter.normalize('NFD')[0];}
    for(let j=0;j<5;j++)for(let i=0;i<3;i++)if((Number(font[letter][j])>>(2-i))&1)dot(x+i,y+j,c);
    x+=4;
   }
  }
  draw({dot,rect,label});
  const seed=hash(id);
  pic('block/int_'+id,w,h,(x,y)=>{
   const c=pixels[x+y*w];
   return grain?shift(c,((Math.imul(seed+31*x+97*y,0x89f9c33)>>>10)%(grain*2+1))-grain):c;
  });
 }
 function model(id,make,cutout=false){
  const textures={particle:path+'mat_armor'},elements=[];
  function box(x,y,z,X,Y,Z,m,lit=false){
   const faces={};
   for(const side of ['north','south','west','east','up','down']){
    const key=typeof m==='string'?m:m[side]||m.all;
    if(!key)continue;
    const mat=key.startsWith('@')?'int_'+key.slice(1):'mat_'+key;
    textures[mat]=path+mat;
    faces[side]={texture:'#'+mat,uv:[0,0,16,16]};
   }
   elements.push({from:[x,y,z],to:[X,Y,Z],faces,...(lit?{shade:false,forge_data:{block_light:15,sky_light:15}}:{})});
  }
  make(box);
  const output={parent:'minecraft:block/block',textures,elements,...(cutout?{render_type:'minecraft:cutout'}:{})};
  put(root+'models/block/'+id+'.json',output);
  return output;
 }
 const badges={
  orbita:['ÓRBITA',['       ++','  +++ +  ',' +   +   ','+  ++ +  ','+ +#  +  ','++    +  ',' +   +   ','+ +++    ']],
  terreno:['LUNA',['   +++   ',' ++   ++ ',' + +   + ','+  ++   +','+     + +','+ ++    +',' +  +  + ','  +++++  ']],
  enlace:['RADIO',['+   #   +',' + + + + ',' +  +  + ','+   +   +','   +++   ','  + + +  ',' +  +  + ','    +    ']],
  circuito:['AIRE',['  ++  ++ ',' ++    ++','+      + ','+++   +++','+++   +++',' +      +','++    ++ ',' ++  ++  ']],
  muestras:['LAB',['  +++++  ','   + +   ','   + +   ','  +   +  ',' +  #  + ',' +++++++ ','+###++##+',' +++++++ ']],
  viveres:['VÍVERES',['   +++   ','  +++    ',' ++      ','+++    # ','+++      ',' ++    ++','  ++++++ ','   ++++  ']],
  ranura:['CARGA',['   +++   ',' ++ # ++ ','+   +   +',' ++   ++ ','+  +++  +','+   +   +',' ++ + ++ ','   +++   ']]
 };
 for(const [name,[word,icon]] of Object.entries(badges)){
  const accent=colors[name];
  texture('sello_'+name,32,32,0xc6cbcc,({dot,rect,label})=>{
   rect(0,0,32,1,ivory);rect(0,31,32,1,0x6b777e);
   rect(0,1,1,30,0x869398);rect(31,1,1,30,ivory);
   for(const x of [2,29])for(const y of [2,29])dot(x,y,slate);
   for(let y=0;y<16;y++)for(let x=0;x<18;x++){
    if(Math.min(x,17-x)+Math.min(y,15-y)>2)dot(x+7,y+2,ink);
   }
   icon.forEach((row,y)=>[...row].forEach((ch,x)=>{
    if(ch!==' ')dot(11+x,6+y,ch==='#'?ivory:accent);
   }));
   label(word,Math.floor((33-word.length*4)/2),22,ink);
   rect(10,29,12,1,shift(accent,-36));
  },2);
  texture('tira_'+name,16,16,accent,()=>{},2);
 }

 // Cartas esquemáticas fijas, sin cifras que puedan confundirse con la telemetría.
 for(const k of ['orbita','terreno','enlace']){
  texture('mapa_'+k,32,24,ink,({dot,rect})=>{
   for(let x=2;x<31;x+=6)rect(x,0,1,24,0x1a3039);
   for(let y=2;y<23;y+=6)rect(0,y,32,1,0x1a3039);
   if(k==='orbita'){
    for(let y=0;y<24;y++)for(let x=0;x<32;x++){
     let a=x-15,b=y-11,d=Math.hypot(a,b);
     if(d<7.9){
      let c=d>7.1?sky:a+b>3?0x1c456d:0x297fba;
      if(d<7&&Math.cos(x*.97)+Math.sin(y*.81)+Math.sin((x+y)*.66)>.74)c=a+b>3?0x296d72:0x51bd95;
      dot(x,y,c);
     }
     let f=(a*.92-b*.39)**2/191+(b*.92+a*.39)**2/21;
     if(Math.abs(f-1)<.17&&(b>0||d>=7.8))dot(x,y,mint);
    }
    rect(24,3,3,3,ivory);rect(22,4,7,1,sky);dot(25,4,ink);
    rect(4,18,3,2,amber);dot(5,17,amber);
   }else if(k==='terreno'){
    for(let y=0;y<24;y++)for(let x=0;x<32;x++){
     const a=Math.hypot(x-9,y-6),b=Math.hypot(x-25,y-18);
     let d=Math.min(a,b*.79)+1.07*Math.sin((x+y)*.54)+.55*Math.cos(y*.9);
     if(d<4)dot(x,y,0x354046);
     if(d>0&&d%3<.88)dot(x,y,d<6?0xa99165:0x5d6261);
    }
    for(let x=5;x<=26;x++)dot(x,Math.round(18-(x-5)*.48+Math.sin(x*.51)),amber);
    rect(4,17,3,3,ivory);rect(25,7,3,3,mint);
    rect(15,9,1,5,ivory);rect(13,11,5,1,ivory);dot(15,11,ink);
   }else{
    for(let x=1;x<31;x++){
     let strength=Math.floor(1.8+11*Math.exp(-((x-18)**2)/12)+4*Math.exp(-((x-8)**2)/7));
     rect(x,20-strength,1,strength,0x4e406b);dot(x,19-strength,colors.enlace);
     dot(x,22,x%5===0?ivory:slate);
    }
    rect(18,2,1,18,mint);rect(16,2,5,1,mint);rect(2,3,6,1,colors.enlace);
    rect(2,5,4,1,ivory);rect(25,4,4,1,sky);rect(27,2,1,5,sky);
   }
  });
 }
 texture('bolsa',16,16,0xb3a285,({rect,dot})=>{
  rect(0,0,16,1,0xe2cfad);rect(0,15,16,1,0x6c6154);
  rect(1,1,14,2,0x847460);rect(5,4,6,5,ivory);rect(6,5,4,1,ink);rect(6,7,2,1,slate);
  for(let x of [2,13]){rect(x,1,1,14,0x625c54);dot(x,10,amber);}
 },4);
 texture('colcha',16,16,0x326489,({rect,dot})=>{
  for(let x of [1,6,11]){rect(x,0,1,16,0x2a5574);rect(x+1,0,1,16,0x3a7199);}
  for(let y of [1,14])for(let x=0;x<16;x+=2)dot(x,y,0x729db1);
 },3);

 // El marco y los aparatos se mantienen dentro del bloque del rack.
 for(const name of Object.keys(badges)){
  const id=name==='ranura'?'orb_ranura':'orb_rack_'+name;
  const stripe='@tira_'+name;
  model(id,b=>{
   b(0,0,0,16,16,16,{west:'armor',east:'@sello_'+name,south:'armor',up:'skin',down:'wire'});
   b(0,0,0,1.3,16,16,{north:'trim',east:'wire'});
   b(14.7,0,0,16,16,16,{north:'trim',west:'wire'});
   b(1.3,0,0,14.7,1.65,16,{north:'bolt',up:'wire'});
   b(1.3,14.35,.03,14.7,16,16,{north:'trim',down:'wire'});
   b(1.3,1.65,10,14.7,14.35,16,{north:'dk'});
   b(2.1,14.24,.34,13.9,14.36,5.5,{down:'pale'},true);
   b(3,14.74,.01,13,15.29,.04,{north:stripe});
   if(['orbita','terreno','enlace'].includes(name)){
    b(1.65,3.85,2,14.35,14.18,8,'wire');
    b(2.1,4.42,1.88,13.9,13.48,2.04,{north:'@mapa_'+name},true);
    b(2.12,1.66,.53,13.88,3.49,6,{all:'alloy',up:'keys'});
    b(2.87,2.4,.39,6.32,2.91,.55,'dk');
    for(let i=0;i<3;i++)b(10+i,2.43,.31,10.54+i,2.93,.56,i===0?'pale':stripe,i===0);
   }else if(name==='circuito'){
    b(3,11,5,13,12,6,'bolt');
    b(7.4,10.5,5,8.6,14.35,6,'alloy');
    for(let x of [2.36,9.36]){
     b(x,2.15,1.85,x+4.28,11.37,6.4,'bolt');
     b(x+.41,2.49,1.65,x+3.87,11.02,6.6,'trim');
     b(x+1.55,3.21,1.49,x+2.73,9.82,1.66,'dk');
     b(x+1.84,3.42,1.38,x+2.44,x<7?8.42:6.75,1.49,x<7?stripe:'blue',true);
     b(x+.86,11.37,2.52,x+3.42,12.5,5.68,'wire');
     b(x+1.48,12.5,3.1,x+2.8,13.94,5.11,'stripe');
    }
    b(2.1,1.67,.67,13.9,2.85,7,'alloy');
   }else if(name==='muestras'){
    b(1.3,8.96,1.62,14.7,9.5,9.8,'alloy');
    b(1.65,9.5,3.23,14.35,14,8,'wire');
    b(2.31,10.1,3.09,13.69,13.39,3.26,{north:'monitor'},true);
    for(let i=0;i<3;i++){
     const x=2.52+i*3.92;
     b(x,2.35,2.61,x+2.92,7.86,6.24,'trim');
     b(x+.35,2.87,2.5,x+2.57,5.74+i*.55,2.64,[stripe,'blue','grip'][i]);
     b(x,7.34,2.47,x+2.92,8.4,6.3,'alloy');
     b(x+.46,7.68,2.36,x+2.46,8.08,2.51,stripe);
    }
    b(1.5,1.65,1.68,14.5,2.62,8,'bolt');
   }else if(name==='viveres'){
    b(1.3,7.87,.77,14.7,8.45,9.92,'alloy');
    for(let i=0;i<3;i++){
     const x=1.88+i*4.18;
     b(x,1.72,1.15+i*.23,x+3.75,7.53,8.28,'@bolsa');
    }
    for(let i=0;i<3;i++){
     const y=8.48+i*1.82;
     b(2.15,y,2-i*.17,13.85,y+1.62,9.14,i===1?'trim':'@colcha');
    }
    for(let x of [4.1,10.56])b(x,8.44,1.23,x+1.34,14.34,1.65,'wire');
   }else{
    for(const y of [1.71,8.16]){
     b(1.82,y,1.65,14.18,y+5.91,9.55,'cast');
     b(2.12,y+4.04,1.49,13.88,y+4.66,1.74,'wire');
     for(let x of [3.14,11.36]){
      b(x,y+.15,1.27,x+1.56,y+5.85,1.69,'dk');
      b(x-.13,y+3.64,1.05,x+1.69,y+4.91,1.32,stripe);
     }
     b(6,y+2.08,1.21,10,y+2.86,1.74,'trim');
    }
   }
  });
 }

 // La cartografía lunar se monta en la pared oeste, con el mapa al este.
 put(root+'blockstates/orb_rack_terreno.json',{variants:{'':{model:path+'orb_rack_terreno',y:90}}});

 // La misma bandeja mantiene su orientación y su variedad al recibir luz.
 for(const [k,c] of Object.entries({hoja:0x40915c,brote:0x86be59,tallo:0x356348,enves:0x5bab60})){
  texture(k,16,16,c,({rect,dot})=>{
   rect(7,0,2,16,shift(c,14));
   for(let y=2;y<15;y+=5)for(let i=0;i<5;i++){
    dot(8+i,y+i,shift(c,-16));dot(7-i,y+i,shift(c,-16));
   }
  },4);
 }
 const crop=(variant,lit)=>'cultivo'+(variant?'_b':'')+(lit?'_lit':'');
 for(const variant of [0,1])for(const lit of [false,true]){
  model(crop(variant,lit),b=>{
   b(.25,0,.25,15.75,2.1,15.75,'wire');
   b(.18,2.1,.18,15.82,3.96,15.82,{all:'trim',up:'dk'});
   for(const x of [.21,14.51]){
    b(x,3.96,.2,x+1.28,5.35,15.8,'alloy');
    b(x+.36,5.35,2.63,x+.92,5.49,13.37,lit?'glow':'grip',lit);
    for(const z of [1.3,13.6])b(x+.1,5.35,z,x+1.18,15.33,z+1.1,'wire');
    b(x,14.28,.82,x+1.28,15.63,15.18,'trim');
   }
   for(const z of [3.88,10.28]){
    b(1.49,14.43,z,14.51,15.42,z+1.84,'trim');
    b(1.93,13.86,z+.1,14.07,14.43,z+1.74,lit?'pale':'grip',lit);
   }
   b(7.38,3.96,.34,8.62,4.54,15.66,'bolt');
   for(const x of [4.53,11.47])for(const z of [4.42,11.58]){
    const flip=((x<8)!==(z<8))!==(variant!==0);
    const top=flip?9.18:7.62;
    b(x-2.33,3.96,z-2.33,x+2.33,4.98,z+2.33,'wire');
    b(x-1.76,4.98,z-1.76,x+1.76,5.27,z+1.76,'grip');
    b(x-.38,5.27,z-.38,x+.38,top+1,z+.38,'@tallo');
    b(x-2.64,top-1.76,z-.73,x-.2,top-.44,z+1.36,'@hoja');
    b(x+.17,top-1.09,z-1.07,x+2.69,top+.14,z+1.26,'@enves');
    const from=flip?z-2.59:z-.18;
    b(x-1.17,top-.06,from,x+1.24,top+1.2,from+2.74,'@hoja');
    b(x-.72,top+.68,z-.73,x+.86,top+2.35,z+.88,'@brote');
   }
  });
 }
 const trays={};
 for(const [i,face] of ['north','east','south','west'].entries())for(const lit of [false,true])
  trays['facing='+face+',lit='+lit]=[0,1].map(v=>({model:path+crop(v,lit),y:90*i}));
 put(root+'blockstates/cultivo.json',{variants:trays});

 // Dos mitades autónomas. La cabecera queda al norte. Ninguna cara
 // atraviesa otra celda aunque una partida antigua tenga solo la cabecera.
 const bed={parent:'minecraft:block/block',textures:{},elements:[]};
 for(const head of [true,false]){
  const part=model(head?'litera':'orb_pie_litera',b=>{
   b(0,0,0,16,3.16,16,'wire');
   const start=head?1.04:0,end=head?16:15.73;
   b(0,3.16,start,16,4.24,end,'alloy');
   b(.28,4.24,start,15.72,6.53,end,'white');
   b(.66,6.53,head?8.53:0,15.34,9.27,head?16:15.73,'@colcha');
   if(head){
    b(0,3.16,0,16,11,1.04,'wire');
    b(1,9.45,1.04,15,10.74,1.75,'trim');
    b(3,9.65,1.75,13,10.32,1.89,'pale',true);
    b(1.29,6.53,1.52,14.71,8.88,7.38,'skin');
    b(.72,9.27,8.53,15.28,9.76,10.92,'trim');
   }else b(0,3.16,15.73,16,9.56,16,'bolt');
   const z=head?12.82:8.88;
   b(.48,9.27,z,15.52,9.7,z+1.34,'wire');
   b(15.34,3.5,z,15.78,9.7,z+1.34,'wire');
   b(14.01,9.7,z-.18,15.49,10,z+1.52,'bolt');
  });
  // El inventario representa el conjunto, sin reutilizar el modelo de dos
  // bloques en el mundo ni prolongarlo a través de una pared.
  const center=([x,y,z])=>[x,y,z+(head?-8:8)];
  Object.assign(bed.textures,part.textures);
  for(const e of part.elements)bed.elements.push({...e,from:center(e.from),to:center(e.to)});
 }
 const pose=(pitch,yaw,y,s)=>({rotation:[pitch,yaw,0],translation:[0,y,0],scale:[s,s,s]});
 bed.display={gui:pose(27,42,1.2,.41),ground:pose(0,0,1.9,.24),fixed:pose(0,180,1,.4),
  firstperson_righthand:pose(12,37,1,.29),firstperson_lefthand:pose(12,37,1,.29),
  thirdperson_righthand:pose(60,38,1,.24),thirdperson_lefthand:pose(60,38,1,.24)};
 put(root+'models/item/litera.json',bed);

 // El agarre mira al corredor. Ambas ménsulas terminan a ras del mamparo sur.
 model('pasamanos',box=>{
  const b=(x,y,z,x1,y1,z1,...f)=>box(x,y,16-(16-z)*.48,x1,y1,16-(16-z1)*.48,...f);
  for(const x of [3,13]){
   b(x-1.94,4,14.92,x+1.94,11,16,'wire');
   b(x-1.58,4.42,14.63,x+1.58,10.59,14.92,'bolt');
   for(const y of [4.85,9.49])b(x-.38,y,14.4,x+.38,y+.69,14.63,'dk');
   b(x-1.13,6.25,8.34,x+1.13,8.82,14.64,'alloy');
   b(x-1.36,5.82,6.08,x+1.36,9,9.97,'wire');
   b(x-.72,6.8,5.99,x+.72,7.93,6.08,'trim');
  }
  b(4.36,6.31,6.35,11.64,8.68,8.76,'stripe');
  for(const x of [4.81,10.8])b(x,6.26,6.29,x+.39,8.74,8.83,'trim');
 });

 // Los frentes se modelan hacia el norte. Tras el giro miran al pasillo.
 // En especial, ningún riel ni monitor atraviesa las caras Z del vidrio.
 function face(id,y){
  put(root+'blockstates/'+id+'.json',{variants:{'':{model:path+id,y}}});
 }
 for(const k of ['datos','aire','ciencias']){
  const id='orb_rack_'+k;
  model(id,b=>{
   b(0,0,1.23,16,16,16,{all:'skin',north:'rack_'+k});
   for(const x of [0,14.48]){
    b(x,0,.18,x+1.52,16,1.23,'trim');
    for(const y of [1.7,12.95])b(x+.07,y,.04,x+1.45,y+1.35,.18,'bolt');
   }
   if(k==='datos'){
    b(2.06,4.44,.43,13.94,12.11,1.23,'dk');
    b(2.57,5.16,.21,13.43,11.41,.43,{north:'monitor'},true);
    b(3,3.12,.42,13,3.95,1.26,'wire');
    b(9.72,3.32,.31,12.51,3.75,.42,'pale',true);
   }
  });
  face(id,k==='datos'?90:270);
 }
 for(const [id,screen] of Object.entries({
  terminal_iss:'@mapa_orbita',terminal_nave:'map',terminal_lunar:'@mapa_terreno',puesto_radio:'@mapa_enlace'
 })){
  model(id,b=>{
   b(0,0,0,16,1.32,16,'wire');
   b(0,1.32,0,16,5.88,16,{all:'skin',north:'vent'});
   b(0,5.88,0,16,6.7,16,'alloy');
   b(0,6.7,5.68,16,16,16,{all:'skin',north:'wire'});
   b(1.08,7.33,5.31,14.92,15.33,5.68,'dk');
   b(1.62,7.87,5.18,14.38,14.81,5.31,{north:screen},true);
   b(1.24,6.7,.65,12.19,7.05,4.86,{all:'dk',up:'keys'});
   for(const z of [1.07,2.57,4.07])b(13.07,6.7,z,14.76,7.1,z+.83,z<2?'pale':'bolt',z<2);
  });
  face(id,90);
 }

 // El doble chevrón está grabado en el pavimento. Las dos líneas laterales
 // continúan en umbrales y cruces sin indicar una dirección inexistente.
 const route={orb_piso_guia:null,orb_estribo:0,orb_cubierta_frontal:1,orb_fuste:2,orb_casco_rover:3};
 for(const [id,turn] of Object.entries(route)){
  texture(id,16,16,0x41494e,({rect,dot})=>{
   for(const x of [0,13]){
    rect(x,0,3,16,0x222d32);rect(x+1,0,1,16,0x25847c);
    for(const y of [1,9])rect(x+1,y,1,5,mint);
   }
   for(const y of [0,15])rect(3,y,10,1,0x323a3e);
   if(turn===null){
    for(const y of [4,8,12])rect(5,y,6,1,0x30393f);
   }else{
    for(const offset of [2,8])for(let i=0;i<4;i++)for(const side of [-1,1])for(let j=0;j<2;j++){
     let x=side>0?8+i:7-i,y=offset+i+j;
     for(let n=0;n<turn;n++)[x,y]=[15-y,x];
     dot(x,y,offset===2?ivory:mint);
    }
   }
  },2);
  model(id,b=>{
   b(0,0,0,16,16,16,{down:'cast',east:'alloy',west:'alloy',north:'alloy',south:'alloy'});
   b(0,15.96,0,16,16,16,{up:'@'+id},true);
  });
 }

 // Jambas, luminarias y placas empotradas. Los cantos de la estructura
 // terminan en el mismo plano que el vidrio, incluso en los módulos antiguos.
 const sectors=['ISS','NÚCLEO','NODO','AIRE','HÁBITAT','EVA','RADIO','LAB','MUELLE','CÚPULA'];
 for(const [n,title] of sectors.entries()){
  const key=n?'modulo0'+n:'marca_iss';
  texture(key,44,14,ink,({rect,label})=>{
   rect(1,1,42,1,0x425d64);rect(1,12,42,1,0x253741);
   rect(2,3,10,8,0x23556a);
   label(n?'0'+n:'01',3,5,mint);
   label(title,14+Math.floor((30-title.length*4)/2),5,ivory);
  });
  model('orb_'+key,b=>{
   b(0,0,0,16,16,16,{up:'satin',down:'satin'});
   b(0,0,.21,16,16,15.79,{north:'satin',south:'satin'});
   b(.21,0,0,15.79,16,16,{west:'satin',east:'satin'});
   for(const east of [false,true]){
    const plaque=(x,y,z,X,Y,Z,material,lit=false)=>{
     if(east)b(z,y,x,Z,Y,X,{west:material,east:material},lit);
     else b(x,y,z,X,Y,Z,{north:material,south:material},lit);
    };
    plaque(.31,4.45,.11,15.69,11.56,15.89,'wire');
    plaque(.51,5.14,0,15.49,10.86,16,'@'+key,true);
    plaque(4.24,3.55,.07,11.76,4.03,15.93,'pale',true);
   }
  });
 }
 for(const right of [false,true]){
  model(right?'orb_derecho':'orb_izquierdo',b=>{
   const x=right?0:14.75;
   b(0,0,0,16,16,15.94,'satin');
   b(x,0,15.94,x+1.25,16,16,{south:'wire'});
  });
  model(right?'orb_borde_este':'orb_borde_oeste',b=>{
   const inside=right?'west':'east';
   b(0,0,0,16,16,16,{all:'skin',[inside]:'service'});
  });
 }
 model('orb_montante',b=>{
  b(0,0,0,16,16,16,{all:'armor',north:'satin',south:'satin'});
 });
 model('orb_tobera_luz',b=>{
  b(0,0,.05,16,16,15.95,'satin');
  b(5,4,0,11,5,16,{north:'pale',south:'pale'},true);
 });
 model('orb_ventana_lunar',b=>{
  b(0,0,0,16,16,16,{north:'glass',south:'glass',all:'satin'});
  for(const y of [.03,14.47])b(.04,y,.18,15.96,y+1.5,15.82,'wire');
 },true);
}
