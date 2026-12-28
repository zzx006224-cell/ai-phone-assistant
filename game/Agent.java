import android.graphics.*;import android.hardware.display.*;import android.media.*;import android.os.*;import android.view.*;
import java.io.*;import java.lang.reflect.*;import java.nio.*;import java.util.*;
// v2：三指触控（0 摇杆平滑、1 普攻长按、2 技能点按/拖动瞄准）；不再固定休眠，来帧即识别
public class Agent{
 static final int W=1400,H=630;static Object ig;static Method inj;static volatile long lastCmd;
 static final boolean[] dn=new boolean[3];static final float[] fx=new float[3],fy=new float[3];static long down;
 static float tx=290,ty=1015;static volatile boolean atk=false;static long atkT=0;
 static final ArrayDeque<float[]> q=new ArrayDeque<>();static float[] cur;static long curT,nextT=0;
 static void send(int act,int slot){int n=0;for(boolean b:dn)if(b)n++;if(n==0)return;
  MotionEvent.PointerProperties[] p=new MotionEvent.PointerProperties[n];MotionEvent.PointerCoords[] c=new MotionEvent.PointerCoords[n];int i=0,ix=0;
  for(int k=0;k<3;k++)if(dn[k]){if(k==slot)ix=i;p[i]=new MotionEvent.PointerProperties();p[i].id=k;p[i].toolType=MotionEvent.TOOL_TYPE_FINGER;c[i]=new MotionEvent.PointerCoords();c[i].x=fx[k];c[i].y=fy[k];c[i].pressure=1;c[i].size=1;i++;}
  int a=act==2?MotionEvent.ACTION_MOVE:n==1?(act==0?MotionEvent.ACTION_DOWN:MotionEvent.ACTION_UP):((act==0?MotionEvent.ACTION_POINTER_DOWN:MotionEvent.ACTION_POINTER_UP)|(ix<<8));
  MotionEvent e=MotionEvent.obtain(down,SystemClock.uptimeMillis(),a,n,p,c,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
  try{inj.invoke(ig,e,0);}catch(Exception x){System.out.println("E inj "+x.getCause());}e.recycle();}
 static void press(int s,float x,float y){if(dn[s])return;boolean any=dn[0]||dn[1]||dn[2];fx[s]=x;fy[s]=y;dn[s]=true;if(!any)down=SystemClock.uptimeMillis();send(0,s);}
 static void lift(int s){if(!dn[s])return;send(1,s);dn[s]=false;}
 static synchronized void joy(float x,float y){press(0,290,1015);tx=x;ty=y;}
 static synchronized void joyUp(){lift(0);}
 static synchronized void pump(){long t=SystemClock.uptimeMillis();
  if(dn[0]){float dx=tx-fx[0],dy=ty-fy[0];if(Math.abs(dx)+Math.abs(dy)>1.5f){fx[0]+=dx*.45f;fy[0]+=dy*.45f;send(2,0);}}   // 每 6ms 逼近一次，约 25ms 到位，转向连续
  if(atk&&!dn[1]&&t>atkT){press(1,2330,990);atkT=t+3500;}else if(dn[1]&&(!atk||t>atkT)){lift(1);atkT=t+20;}           // 长按连射，定时重按以重新选目标
  if(cur!=null){long d=t-curT;if(cur[2]!=0||cur[3]!=0){float k=Math.min(1,d/30f);fx[2]=cur[0]+cur[2]*k;fy[2]=cur[1]+cur[3]*k;send(2,2);if(d>=60){lift(2);cur=null;nextT=t+12;}}else if(d>=28){lift(2);cur=null;nextT=t+12;}}
  else if(t>=nextT){float[] a;synchronized(q){a=q.poll();}if(a!=null){cur=a;curT=t;press(2,a[0],a[1]);}}}
 static synchronized void rel(){synchronized(q){q.clear();}atk=false;cur=null;lift(2);lift(1);lift(0);}
 static byte[] buf;static int st;
 static int R(int x,int y){return buf[y*st+x*4]&255;}static int G(int x,int y){return buf[y*st+x*4+1]&255;}static int B(int x,int y){return buf[y*st+x*4+2]&255;}
 static void add(List<int[]> l,int s,int e,int y,int mn){int w=e-s;if(w<mn)return;for(int i=l.size()-1;i>=0;i--){int[] a=l.get(i);if(Math.abs(a[0]-s)<8&&y-a[1]>0&&y-a[1]<=a[3]+3){a[3]=y-a[1];if(w>a[2])a[2]=w;return;}}l.add(new int[]{s,y,w,1});}
 static final int[] MN={8,14,8};
 static void bars(StringBuilder o){List<int[]>[] L=new List[]{new ArrayList<int[]>(),new ArrayList<int[]>(),new ArrayList<int[]>()};
  for(int y=12;y<480;y++){int[] s0={-1,-1,-1},e0=new int[3];int i=y*st+280*4;for(int x=280;x<1230;x++,i+=4){int r=buf[i]&255,g=buf[i+1]&255,b=buf[i+2]&255,k=-1;
    if(r>160){if(g<100&&b<110&&r-g>85)k=0;}else if(b>190){if(r<120&&g>110&&g<190)k=1;}else if(g>140&&r<135&&b<115&&g-r>45)k=2;
    if(k>=0){if(s0[k]<0)s0[k]=x;else if(x-e0[k]>5){add(L[k],s0[k],e0[k]+1,y,MN[k]);s0[k]=x;}e0[k]=x;}}
   for(int k=0;k<3;k++)if(s0[k]>=0)add(L[k],s0[k],e0[k]+1,y,MN[k]);}
  for(int k=0;k<3;k++){o.append(" |");for(int[] a:L[k])if(a[3]>=2&&a[3]<=12){int f=0;if(a[3]>=3&&a[2]<=125){int N=0,d=0,w=0,cx=a[0]-15,cy=a[1]+3;for(int y=Math.max(0,cy-10);y<cy+11;y++)for(int x=cx-10;x<cx+11;x++)if((x-cx)*(x-cx)+(y-cy)*(y-cy)<=90){N++;int r=R(x,y),g=G(x,y),b=B(x,y);if(Math.max(r,Math.max(g,b))<75)d++;if(Math.min(r,Math.min(g,b))>165)w++;}if(d*100>=45*N&&w*100>=7*N)f=1;}
   o.append(' ').append(a[0]).append(',').append(a[1]).append(',').append(a[2]).append(',').append(a[3]).append(',').append(f);}}}
 static final int S=300;static final boolean[] mr=new boolean[S*230],mb=new boolean[S*230];static final int[][] OF=new int[3][24];
 static{for(int k=0;k<3;k++)for(int a=0;a<24;a++){double t=a*7%24*Math.PI/12;OF[k][a]=(int)Math.round((11+k)*Math.sin(t))*S+(int)Math.round((11+k)*Math.cos(t));}}
 static int ring(boolean[] m,int i){int b=0;for(int[] f:OF){int c=0;for(int a=0;a<24;a++)if(m[i+f[a]])c++;if(c>b)b=c;}return b;}
 static void rings(boolean[] m,int th,StringBuilder o){List<int[]> h=new ArrayList<>();
  for(int y=14;y<208;y+=2)for(int x=68;x<270;x+=2){int i=y*S+x,c=0;int[] f=OF[1];for(int a=0;a<24;a++){if(m[i+f[a]])c++;if(a==7&&c<2)break;}
   if(c>=8)for(int v=-1;v<=1;v++)for(int u=-1;u<=1;u++){int b=ring(m,i+v*S+u);if(b>=th)h.add(new int[]{b,x+u,y+v});}}
  Collections.sort(h,(p,q)->q[0]-p[0]);List<int[]> l=new ArrayList<>();for(int[] p:h){boolean k=true;for(int[] q:l)if(Math.hypot(p[1]-q[1],p[2]-q[2])<=9){k=false;break;}if(k){l.add(p);o.append(' ').append(p[1]).append(',').append(p[2]).append(',').append(p[0]);}}}
 static final int[][] T={{263,148},{264,87},{262,48},{252,17},{192,82},{207,58},{233,36},{131,9},{175,9},{221,9}},SK={{975,498},{1046,347},{1179,305}};
 static int sn=0;static String mini="";static int fc=0;
 static void minimap(){StringBuilder o=new StringBuilder();int n=0;int[] hx=new int[S],hy=new int[S];
  for(int y=0;y<224;y++){int i=y*st+50*4;for(int x=50;x<290;x++,i+=4){int r=buf[i]&255,g=buf[i+1]&255,b=buf[i+2]&255;mr[y*S+x]=r>135&&r-g>65&&r-b>55;mb[y*S+x]=b>165&&b-r>25&&g>120&&r>85&&b>=g;
    if(x>=62&&x<275&&y<215&&g>140&&g-r>55&&g-b>45){n++;hx[x]++;hy[y]++;}}}
  int px=0,py=0,c=0;for(int i=0;i<S;i++){c+=hx[i];if(c*2>=n){px=i;break;}}c=0;for(int i=0;i<S;i++){c+=hy[i];if(c*2>=n){py=i;break;}}
  o.append(" |").append(px).append(' ').append(py).append(' ').append(n).append(" |");
  for(int[] a:T){int k=0,e=0;for(int y=Math.max(0,a[1]-8);y<a[1]+8;y++)for(int x=a[0]-8;x<a[0]+8;x++)if(R(x,y)>170&&G(x,y)<90)k++;
   for(int y=Math.max(0,a[1]-16);y<a[1]+26;y++)for(int x=a[0]-20;x<a[0]+16;x++)if(B(x,y)>175&&G(x,y)>130&&R(x,y)<115)e++;o.append(' ').append(k).append(' ').append(e);}
  o.append(" |");rings(mr,13,o);o.append(" |");rings(mb,17,o);mini=o.toString();}
 static boolean red(int x,int y){int r=R(x,y),g=G(x,y),b=B(x,y);return r>120&&r-g>65&&r-b>60;}
 static int target(){int c=0;for(int a=0;a<24;a++){double t=a*Math.PI/12;boolean k=false;for(int r=17;r<=20&&!k;r++){int y=25+(int)Math.round(r*Math.sin(t));k=red(894+(int)Math.round(r*Math.cos(t)),Math.max(1,y));}if(k)c++;}
  if(c<18)return -1;int m=0;for(int y:new int[]{13,14,26}){int x=717,e=0;while(x<884&&e<3){if(red(x,y))e=0;else e++;x++;}m=Math.max(m,x-e-717);}return Math.min(100,m*100/165);}
 static void see(long t0,PrintStream out){int hp=0;for(int y=195;y<285;y++){int c=0,f=0;for(int x=645;x<765;x++){int r=R(x,y),g=G(x,y),b=B(x,y);if(g>140&&r<130&&b<110&&g-r>50){if(c==0)f=x;c++;}}if(f>0&&f<=658)hp=Math.max(hp,c);}
  StringBuilder o=new StringBuilder("F ");o.append(t0).append(' ').append(hp);
  for(int[] a:SK){int c=0,n=0;for(int y=a[1]-30;y<a[1]+8;y+=2)for(int x=a[0]-26;x<a[0]+27;x+=2){n++;if(Math.max(R(x,y),Math.max(G(x,y),B(x,y)))>185)c++;}o.append(' ').append(c*100/n);}
  bars(o);if(fc++%3==0)minimap();o.append(mini).append(" |").append(SystemClock.uptimeMillis()-t0).append(" |").append(target()).append('\n');byte[] z=o.toString().getBytes();out.write(z,0,z.length);out.flush();}
 public static void main(String[] z)throws Exception{Looper.prepareMainLooper();final PrintStream out=new PrintStream(new FileOutputStream(FileDescriptor.out),false);
  try{Class<?> g=Class.forName("android.hardware.input.InputManagerGlobal");ig=g.getMethod("getInstance").invoke(null);inj=g.getMethod("injectInputEvent",InputEvent.class,int.class);}
  catch(Exception e){Class<?> g=Class.forName("android.hardware.input.InputManager");ig=g.getMethod("getInstance").invoke(null);inj=g.getMethod("injectInputEvent",InputEvent.class,int.class);}
  ImageReader ir=ImageReader.newInstance(W,H,PixelFormat.RGBA_8888,3);
  Method cv=DisplayManager.class.getMethod("createVirtualDisplay",String.class,int.class,int.class,int.class,Surface.class);
  Object vd=cv.invoke(null,"hokview",W,H,0,ir.getSurface());out.println("I display "+(vd!=null));out.flush();
  final Object lk=new Object();final boolean[] fresh={false};HandlerThread ht=new HandlerThread("img");ht.start();ir.setOnImageAvailableListener(r->{synchronized(lk){fresh[0]=true;lk.notify();}},new Handler(ht.getLooper()));
  final boolean[] run={true};final boolean[] shot={false};final List<Integer> e2e=Collections.synchronizedList(new ArrayList<>());
  Thread in=new Thread(()->{try{BufferedReader r=new BufferedReader(new InputStreamReader(System.in));String s;while((s=r.readLine())!=null){lastCmd=SystemClock.uptimeMillis();String[] a=s.trim().split(" ");
    if(a[0].equals("J"))joy(Float.parseFloat(a[1]),Float.parseFloat(a[2]));else if(a[0].equals("U"))joyUp();else if(a[0].equals("A"))atk=a[1].equals("1");
    else if(a[0].equals("T")||a[0].equals("C")){float[] f={Float.parseFloat(a[1]),Float.parseFloat(a[2]),a.length>3?Float.parseFloat(a[3]):0,a.length>4?Float.parseFloat(a[4]):0};synchronized(q){if(q.size()<6){if(f[2]!=0||f[3]!=0)q.addFirst(f);else q.add(f);}}}
    else if(a[0].equals("E"))e2e.add((int)(lastCmd-Long.parseLong(a[1])));
    else if(a[0].equals("S"))shot[0]=true;else if(a[0].equals("Q"))break;}}catch(Exception e){System.out.println("E in "+e);}run[0]=false;synchronized(lk){lk.notify();}});in.setDaemon(true);in.setPriority(Thread.MAX_PRIORITY);in.start();
  Thread pt=new Thread(()->{while(run[0]){pump();if((dn[0]||dn[1])&&SystemClock.uptimeMillis()-lastCmd>1500)rel();try{Thread.sleep(6);}catch(Exception e){}}});pt.setPriority(Thread.MAX_PRIORITY);pt.start();
  while(run[0]){synchronized(lk){if(!fresh[0])lk.wait(200);fresh[0]=false;}Image im=ir.acquireLatestImage();if(im==null)continue;long t0=im.getTimestamp()/1000000;Image.Plane p=im.getPlanes()[0];ByteBuffer b=p.getBuffer();st=p.getRowStride();
   if(buf==null||buf.length<b.remaining())buf=new byte[b.remaining()];b.get(buf,0,b.remaining());im.close();
   if(shot[0]){shot[0]=false;int[] px=new int[W*H];for(int y=0;y<H;y++)for(int x=0;x<W;x++)px[y*W+x]=0xff000000|R(x,y)<<16|G(x,y)<<8|B(x,y);Bitmap bm=Bitmap.createBitmap(px,W,H,Bitmap.Config.ARGB_8888);
     try(FileOutputStream f=new FileOutputStream("/data/local/tmp/hokagent_"+(sn++%12)+".jpg")){bm.compress(Bitmap.CompressFormat.JPEG,75,f);}out.println("I shot");}
   see(t0,out);}
  rel();List<Integer> l=new ArrayList<>(e2e);Collections.sort(l);if(l.size()>0)out.println("I e2e 画面到指令 p50 "+l.get(l.size()/2)+" p95 "+l.get(l.size()*95/100)+" max "+l.get(l.size()-1)+" n"+l.size());out.flush();System.exit(0);}}
