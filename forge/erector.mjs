// Mecanismo de izado de Falcon. Las dos salidas del eje están a y=10/16
// y z=8/16, alineadas con las transmisiones de Portico.Falcon.mast.
export function erector({tex,model,full,both}){
 const ink=0x17191c, coal=0x282b30, cast=0x40454a, steel=0x656b70,
       edge=0x929a9f, silver=0xb9c0c2, amber=0xe8a337;

 // Bancada de fundición con un indicador de izado entre dos rejillas.
 tex('erector',coal,({r,px})=>{
   r(0,0,32,1,edge); r(0,1,32,1,cast); r(0,7,32,1,ink);
   for(const x of [1,21]){
     r(x,2,10,5,ink);
     for(const y of [3,5])r(x+1,y,8,1,steel);
   }
   r(12,1,8,6,ink);
   for(let i=0;i<3;i++){
     px(15-i,2+i,0x9afbd6); px(16+i,2+i,0x9afbd6);
   }
   r(15,4,2,2,0x4fc49c);
 },32,8,2);
 // Las orejas de apoyo tienen una cara de servicio lisa y una tapa
 // atornillada. La banda ámbar se limita al canto de la mordaza.
 tex('mat_iz_oreja',cast,({r,rim})=>{
   rim(0,0,8,16,edge,ink);
   r(1,1,6,14,steel);
   r(2,5,4,9,coal);r(3,5,1,8,edge);r(4,5,1,8,cast);
   r(1,2,6,2,amber);r(1,4,6,1,ink);
 },8,16,2);
 tex('mat_iz_caja',cast,({r,rim,px})=>{
   rim(0,0,16,16,edge,ink);
   rim(1,1,14,14,steel,coal);
   for(const x of [2,12])for(const y of [2,12]){
     r(x,y,2,2,ink);px(x,y,edge);
   }
 },16,16,2);
 tex('mat_iz_tapa',cast,({r,rim,px})=>{
   rim(0,0,8,16,steel,ink);rim(1,1,6,14,edge,coal,cast);
   for(const y of [3,10]){
     r(2,y,4,3,coal);r(3,y,2,2,edge);px(3,y,silver);
   }
 },8,16,2);
 // Cojinete octogonal con retén negro y extremo de acero rectificado.
 tex('mat_iz_eje',cast,({oct,r})=>{
   oct(0,0,16,16,4,ink);oct(1,1,14,14,4,edge);
   oct(2,2,12,12,3,steel);oct(3,3,10,10,3,coal);
   oct(5,5,6,6,1,silver);r(6,6,4,4,steel);
   r(7,1,2,2,amber);
 },16,16,1);
 // Estrías paralelas sobre los planos del rodillo. Los reflejos se
 // resuelven en las aristas de la malla, sin ruido sobre el metal.
 tex('mat_iz_tambor',cast,({r})=>{
   for(let x=0;x<16;x+=4){
     r(x,0,1,8,coal);r(x+1,0,1,8,silver);r(x+2,0,1,8,edge);
   }
 },16,8,1);
 model('erector',b=>{
   b(0,0,0,16,4,16,{...both('@erector','wire'),up:'iz_caja',down:'dk'},full);
   b(4.5,4,2,11.5,5,14,'bk');
   // Pies escalonados, dos horquillas y salidas exteriores del árbol.
   for(const left of [true,false]){
     const x=left ? .5 : 11.5;
     b(x,4,.5,x+4,6,15.5,'alloy');
     b(x,6,1,x+4,14,15,both('iz_oreja','iz_caja'),full);
     b(x,14,3,x+4,16,13,{up:'iz_tapa',all:'wire'});
     b(x+.5,15,2.5,x+3.5,16,3,'stripe');
     b(x+.5,15,13,x+3.5,16,13.5,'stripe');
     b(left?0:15.5,6,4,left ? .5 : 16,14,12,
       {east:'iz_eje',west:'iz_eje',all:'dk'},full);
   }
   // Eje transversal. Dos bridas macizas encierran el tambor estriado.
   for(const [x,X,d,mat] of [[4.5,5.5,0,'wire'],[5.5,10.5,.5,'iz_tambor'],[10.5,11.5,0,'wire']]){
     const face={all:mat,east:'alloy',west:'alloy'};
     b(x,5+d,6,X,15-d,10,face,full);
     b(x,6+d,4.5,X,14-d,6,face,full);
     b(x,6+d,10,X,14-d,11.5,face,full);
     b(x,8,3+d,X,12,4.5,face,full);
     b(x,8,11.5,X,12,13-d,face,full);
   }
 });
}
