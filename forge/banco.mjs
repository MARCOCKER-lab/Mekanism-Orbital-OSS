// La mesa se arma con siete soportes que pueden mirar hacia cualquier lado.
// Las marcas del plano de trabajo deben coincidir incluso al girarlos 90°.
export function bankMaterials(tex){
 const ink=0x16191b, deep=0x212529, dark=0x30353a, steel=0x494f54,
   blue=0x586167, face=0x666f74, hi=0x828a8e, trim=0xabb4b7,
   screen=0x0c1718, cyan=0x9dffd6, lamp=0x23c397, dim=0x276156,
   bronze=0xbe7725, amber=0xf5b448;
 const mat=(id,base,draw,w=16,h=16,n=3)=>tex('mat_bank_'+id,base,draw,w,h,n);
 const four=(px,x,y,c)=>{
   for(let i=0;i<4;i++){px(x,y,c);[x,y]=[15-y,x];}
 };
 for(const id of ['table','socket'])mat(id,0x343a3f,({px,r,rim})=>{
   // Carriles de registro continuos a la altura del eje de la boquilla.
   for(let i=0;i<16;i++){
     four(px,i,0,0x2a2f33);
     if(i>=6&&i<10)four(px,i,0,steel);
   }
   for(let i=0;i<4;i++){
     four(px,7,i,ink);four(px,8,i,0x687176);
   }
   for(let i=0;i<3;i++){
     four(px,2+i,2,0x747e82);four(px,2,2+i,0x747e82);
   }
   four(px,2,2,trim);four(px,4,4,deep);
   if(id==='socket'){
     rim(2,2,12,12,ink,hi,steel);
     for(let i=6;i<10;i++)four(px,i,2,amber);
   }else{
     for(let i of [7,8])four(px,i,6,0x50595d);
   }
 },16,16,2);
 mat('edge',dark,({r})=>{
   r(0,0,16,1,face);r(0,1,16,1,steel);r(0,3,16,1,ink);
   for(let x of [2,13])r(x,1,1,2,0x292d30);
 },16,4);
 mat('foot',deep,({r})=>{
   r(0,0,16,1,steel);r(0,3,16,1,ink);
   for(let x of [1,12])r(x,1,3,2,dark);
 },16,4);
 mat('panel',dark,({r,rim,px})=>{
   // Panel de servicio liso. Su centro admite una boca de 8 × 8.
   rim(0,0,16,16,steel,ink,deep);rim(1,1,14,14,hi,dark,blue);
   rim(2,2,12,12,steel,face,0x444a4f);
   for(let x of [3,12])for(let y of [3,12])px(x,y,ink);
   r(7,2,2,1,deep);
 },16,16,2);
 mat('console',deep,({r,rim,px})=>{
   // Inicio de la barra en u=3,v=13. WorkshopDisplay dibuja el avance encima.
   rim(0,0,16,16,hi,ink,dark);
   rim(1,1,14,14,face,deep,steel);
   rim(2,2,12,10,ink,hi,screen);
   r(3,3,10,1,0x1a2d2c);
   r(4,5,8,1,dim);r(5,5,5,1,cyan);
   r(4,7,3,1,lamp);r(8,7,4,1,dim);
   r(4,9,1,1,amber);r(6,9,6,1,steel);
   r(2,12,12,3,ink);r(3,13,10,1,0x21433e);
   for(let x of [1,14]){px(x,1,trim);px(x,12,blue);}
 },16,16,2);
 mat('spine',dark,({r})=>{
   r(3,0,2,16,ink);r(2,0,1,16,steel);r(5,0,1,16,steel);
   for(let y of [3,7,11])r(3,y,2,1,blue);
 },8,16);
 mat('track',steel,({r})=>{
   r(0,0,1,16,hi);r(3,0,1,16,deep);
   r(1,1,2,14,dark);r(1,3,1,10,ink);r(2,3,1,10,blue);
 },4,16);
 mat('bearing',steel,({r,rim,px})=>{
   rim(0,0,16,8,hi,ink,blue);
   rim(1,1,14,6,face,dark,steel);
   r(4,2,8,4,deep);r(5,3,6,2,dark);
   for(let x of [2,13]){px(x,2,trim);px(x,5,deep);}
 },16,8);
 mat('cap',steel,({r,rim,px})=>{
   rim(0,0,16,16,hi,deep,blue);
   rim(3,3,10,10,deep,hi,dark);
   rim(4,4,8,8,steel,ink,steel);
   for(let x of [2,13])for(let y of [2,13])px(x,y,dark);
   r(5,6,6,1,blue);r(5,9,6,1,deep);
 });
 mat('collar',dark,({r})=>{
   r(0,0,16,1,steel);r(0,3,16,1,ink);
   for(let x of [1,12]){r(x,1,3,2,deep);r(x,1,3,1,hi);}
 },16,4);
 mat('clamp',ink,({r})=>{
   r(0,0,16,1,steel);r(1,1,14,2,dark);
   for(let x of [2,11]){r(x,1,3,1,amber);r(x,2,3,1,bronze);}
 },16,4);
 mat('carriage',dark,({px,r,rim})=>{
   rim(0,0,16,16,hi,ink,face);
   rim(1,1,14,14,trim,dark,steel);rim(2,2,12,12,ink,blue,screen);
   // Mira de centrado con un solo punto de referencia.
   for(let x of [4,9])for(let y of [4,11])r(x,y,3,1,lamp);
   for(let x of [4,11])for(let y of [5,9])r(x,y,1,2,lamp);
   r(7,7,2,2,cyan);
   for(let x of [1,14])for(let y of [1,14])px(x,y,deep);
 },16,16,2);
}
