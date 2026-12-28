// 手机端唯一常驻程序：多指触控 + 读屏 + 整串步骤在手机上执行。只走 adb 标准输入输出，不开端口、不写文件；电脑断开即退出。
// 触控行：D id x y / M id x y / U id / X / K；任务行：一行 JSON {"id","apps":[..],"steps":[..]}
import android.accessibilityservice.*;import android.app.*;import android.content.*;import android.graphics.*;import android.net.*;import android.os.*;import android.view.*;import android.view.accessibility.*;
import java.io.*;import java.lang.reflect.*;import java.nio.charset.*;import java.util.*;import java.util.regex.*;import org.json.*;
public class Hand{
 static final String RISK="付款|支付|购买|下单|提交|结算|充值|开通|续费|订阅|发送|发布|发表|分享|删除|清空|注销|退出登录|同意|授权|允许|确认|确定|转账|红包|领取|关注|交卷|卸载|一键登录|加入购物车|加购"
  +"|購買|結帳|結算|儲值|訂閱|發送|傳送|發佈|發表|刪除|註銷|授權|允許|確認|確定|轉帳|領取|關注|追蹤|解除安裝"
  +"|\\b(pay|buy|purchase|check ?out|place order|order now|submit|send|post|publish|share|delete|remove|erase|clear all|sign out|log ?out|agree|accept|allow|authori[sz]e|confirm|transfer|subscribe|follow|uninstall|add to (cart|bag)|top up|donate|redeem)\\b|^\\s*(ok|yes)(\\s+(ok|yes))*\\s*$";
 static final Pattern risk=Pattern.compile(RISK,2),sales=Pattern.compile("\\d+(\\.\\d+)?万?\\+?人(付款|购买|加购|关注)"),
  verify=Pattern.compile("安全验证|滑动验证|拖动.{0,6}滑块|完成拼图|请完成.{0,4}验证|人机验证|验证后，|安全驗證|滑動驗證|verify (you are|you're) human|i'?m not a robot|security (check|verification)",2),login=Pattern.compile("登录即(表示|代表)|请先登录|手机号登录|输入密码|欢迎登录|输入手机号码?[/／]|已阅读并同意以下协议|請先登入|^(sign|log) in (to|with) |enter your password",2),
  close=Pattern.compile("^(关闭|跳过|跳过广告|以后再说|暂不|暂不需要|下次再说|我知道了|关闭弹窗|关闭广告|關閉|跳過|稍後再說|close|skip|skip ad|not now|maybe later|no thanks|dismiss)( ?\\d+ ?s?)?$",2),
  offline=Pattern.compile("网页打不开|无法访问此网站|网络(异常|错误|不给力|不可用|连接失败|未连接|开小差)|(请|后)?检查(你的|您的)?网络|无网络|加载失败|網路(異常|錯誤)|no internet|you.re offline|network error|check your (network|internet|connection)",2),loading=Pattern.compile("^(正在加载|加载中|努力加载|请稍候|请稍等|载入中|正在載入|載入中|loading|please wait)",2),
  secret=Pattern.compile("tencent\\.mm$|mobileqq|tencent\\.tim|\\.mms|messag|dialer|contacts|gallery|photo|album|alipay|wallet|bank|unionpay|cmb|icbc|ccb|abchina|boc|password|authenticator|email|gmail|health",2);
 static final String[][] MASK={{"(?<!\\d)1[3-9]\\d[ -]?\\d{4}[ -]?\\d{4}(?!\\d)","[手机号]"},{"(?<!\\d)\\d{17}[\\dXx](?!\\d)","[证件号]"},{"(?<!\\d)\\d{4}([ -]?\\d{4}){2,3}([ -]?\\d{1,3})?(?!\\d)","[长号码]"},
  {"[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+","[邮箱]"},{"(余额|零钱|可用额度|待还|资产)[^\\d]{0,6}[\\d,.]+","$1[金额]"},{"[^\\s,，|]{0,30}(公寓|宿舍|小区|号楼|单元|\\d+栋|\\d+号院|\\d+弄)[^\\s,，|]{0,12}","[地址]"}};
 static final Pattern[] MP=new Pattern[MASK.length];static{for(int i=0;i<MP.length;i++)MP[i]=Pattern.compile(MASK[i][0]);}
 static String mask(String s){if(s.contains("验证码")||s.contains("校验码")||s.contains("动态码"))s=s.replaceAll("\\d{4,8}","[验证码]");for(int i=0;i<MP.length;i++)s=MP[i].matcher(s).replaceAll(MASK[i][1]);return s;}
 static class Stop extends Exception{String k;Stop(String k,String m){super(m);this.k=k;}}

 // ---------- 触控 ----------
 static Object ig;static Method inj;static final TreeMap<Integer,float[]> P=new TreeMap<>();static long down;static volatile long last=now();
 static volatile long held=0;static long real(){return SystemClock.uptimeMillis();}
 static long now(){return real()-held;}      // 任务用的时间：来电暂停不算在内；触摸事件用 real()
 static boolean put(InputEvent e){try{return (Boolean)inj.invoke(ig,e,0);}catch(Exception x){return false;}}
 static boolean send(int act){int n=P.size(),i=0;MotionEvent.PointerProperties[] p=new MotionEvent.PointerProperties[n];MotionEvent.PointerCoords[] c=new MotionEvent.PointerCoords[n];
  for(Map.Entry<Integer,float[]> e:P.entrySet()){p[i]=new MotionEvent.PointerProperties();p[i].id=e.getKey();p[i].toolType=MotionEvent.TOOL_TYPE_FINGER;c[i]=new MotionEvent.PointerCoords();c[i].x=e.getValue()[0];c[i].y=e.getValue()[1];c[i].pressure=1;c[i++].size=1;}
  MotionEvent e=MotionEvent.obtain(down,real(),act,n,p,c,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);boolean r=put(e);e.recycle();return r;}
 static int idx(int id){return P.headMap(id).size();}
 static synchronized boolean touch(char k,int id,float x,float y){if(k=='X'){boolean r=true;while(!P.isEmpty())r&=up(P.lastKey());return r;}if(k=='U')return up(id);float[] v={x,y};
  if(k=='M'){if(!P.containsKey(id))return false;P.put(id,v);return send(MotionEvent.ACTION_MOVE);}
  if(P.containsKey(id))up(id);P.put(id,v);if(P.size()==1){down=real();return send(MotionEvent.ACTION_DOWN);}return send(MotionEvent.ACTION_POINTER_DOWN|idx(id)<<8);}
 static boolean up(int id){if(!P.containsKey(id))return true;boolean r=send(P.size()==1?MotionEvent.ACTION_UP:MotionEvent.ACTION_POINTER_UP|idx(id)<<8);P.remove(id);return r;}
 static void press(float x,float y,int ms)throws Exception{calm();if(!touch('D',9,x,y)){touch('X',0,0,0);throw new Stop("blocked","手机不允许模拟点击。小米/红米：开发者选项打开“USB 调试（安全设置）”；OPPO/一加/真我：开发者选项打开“禁止权限监控”；然后重新插线");}Thread.sleep(ms);touch('U',9,0,0);}
 static void drag(float x1,float y1,float x2,float y2,int ms)throws Exception{long t=now();touch('D',9,x1,y1);float k=0;while(k<1){Thread.sleep(8);mine();last=now();k=Math.min(1,(now()-t)/(float)ms);float s=1-(1-k)*(1-k);touch('M',9,x1+(x2-x1)*s,y1+(y2-y1)*s);}
  Thread.sleep(24);touch('M',9,x2,y2);touch('U',9,0,0);}                                   // 末尾停一下再抬手：不产生惯性，滚完立刻能读
 static void key(int c){long t=real();for(int a=0;a<2;a++)put(new KeyEvent(t,real(),a,c,0,0,-1,0,0,InputDevice.SOURCE_KEYBOARD));}

 // ---------- 用户自己在碰屏幕：立刻让开（只看有没有触摸，不读位置） ----------
 static volatile long finger=0;static long begin=0;static boolean yield=true;static volatile String fdev="";
 static void watch(){try{String d="";Set<String> D=new LinkedHashSet<>();for(String l:sh("getevent","-p").split("\n")){if(l.startsWith("add device"))d=l.substring(l.indexOf("/dev")).trim();else if(l.matches(".*\\b0035\\b.*value.*"))D.add(d);}
   for(String p:D){Thread w=new Thread(()->{try(DataInputStream i=new DataInputStream(new FileInputStream(p))){fdev=p;byte[] b=new byte[24];while(true){i.readFully(b);int t=b[16]&255|(b[17]&255)<<8,c=b[18]&255|(b[19]&255)<<8,v=b[20]&255|(b[21]&255)<<8|(b[22]&255)<<16|b[23]<<24;if(t==1&&c==0x14a&&v==1||t==3&&c==0x39&&v>=0)finger=now();}}catch(Throwable x){}});w.setDaemon(true);w.start();}}catch(Throwable x){}}
 static void mine()throws Stop{if(yield&&finger>begin){touch('X',0,0,0);throw new Stop("user","检测到你在操作手机，我已停手让开");}}

 // ---------- 来电：响铃时原地暂停，响完接着做；接通了就停手（只看有没有铃声和通话状态，不看是谁） ----------
 static Object audio;static long asked=0;static int phase=0;static boolean inCall=false;static String ringErr="";
 static int ring(){try{if(audio==null)audio=svc("audio","android.media.IAudioService$Stub");int m=(Integer)audio.getClass().getMethod("getMode").invoke(audio);if(m==2||m==3)return 2;if(m==1)return 1;
   for(Object c:(List<?>)audio.getClass().getMethod("getActivePlaybackConfigurations").invoke(audio)){android.media.AudioPlaybackConfiguration p=(android.media.AudioPlaybackConfiguration)c;if(p.getAudioAttributes().getUsage()==android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE&&(Boolean)c.getClass().getMethod("isActive").invoke(c))return 1;}ringErr="";}catch(Throwable x){ringErr=String.valueOf(x.getCause()!=null?x.getCause():x);}return 0;}
 static void calm()throws Exception{mine();if(real()-asked<150)return;asked=real();phase=ring();if(phase==0||phase==2&&inCall)return;touch('X',0,0,0);if(phase==2)throw new Stop("call","你正在通话，我先停手");
  long t=real(),f=now();say("HOLD");int quiet=0;try{while(quiet<5){Thread.sleep(160);mine();phase=ring();if(phase==2)throw new Stop("call","你接了电话，我已停手让开");quiet=phase==0?quiet+1:0;if(real()-t>60000)throw new Stop("call","一直有来电，我先停下，没有碰来电界面");}}finally{held+=real()-t;asked=real();rl=null;}}

 // ---------- 读屏 ----------
 static class N{String t="",h="",id="",pkg="",lab;Rect r=new Rect();boolean ck,ed,sc,pw,vis,fo,on,cb,uk;AccessibilityNodeInfo raw;int ord,end;List<N> c=new ArrayList<>();}
 static class E{N n,act;String t;int x,y;}
 static UiAutomation ua;static volatile int evn=0;static final Object bell=new Object();static List<Object[]> cover=new ArrayList<>();static String mode="";static Set<String> apps=new HashSet<>();static HandlerThread ht;
 static void connect(){if(ua!=null)return;try{if(ht==null){ht=new HandlerThread("ua");ht.start();}
   Object con=Class.forName("android.app.UiAutomationConnection").getDeclaredConstructor().newInstance();UiAutomation u=null;
   for(Constructor<?> k:UiAutomation.class.getDeclaredConstructors()){Class<?>[] q=k.getParameterTypes();Object[] a=new Object[q.length];boolean ok=true;for(int i=0;i<q.length;i++){if(q[i]==Looper.class)a[i]=ht.getLooper();else if(q[i]==int.class)a[i]=0;else if(q[i].isInstance(con))a[i]=con;else ok=false;}if(ok&&q.length>=2){k.setAccessible(true);u=(UiAutomation)k.newInstance(a);break;}}
   Method m=UiAutomation.class.getDeclaredMethod("connect",int.class);m.setAccessible(true);m.invoke(u,UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
   AccessibilityServiceInfo f=new AccessibilityServiceInfo();f.eventTypes=-1;f.feedbackType=16;f.notificationTimeout=0;f.flags=2|16|64;u.setServiceInfo(f);
   u.setOnAccessibilityEventListener(e->{int t=e.getEventType();if((t&(2048|4096|32|4194304))!=0){synchronized(bell){evn++;bell.notifyAll();}}});ua=u;mode="direct";
  }catch(Throwable x){ua=null;mode="bridge";}}
 static synchronized void free(){if(ua==null)return;try{Method m=UiAutomation.class.getDeclaredMethod("disconnect");m.setAccessible(true);m.invoke(ua);}catch(Throwable x){}ua=null;}
 static String s(CharSequence c){return c==null?"":c.toString();}
 static N node(AccessibilityNodeInfo a,int d){N n=new N();n.vis=a.isVisibleToUser();a.getBoundsInScreen(n.r);n.pw=a.isPassword();n.t=n.pw?"":s(a.getText()).trim();if(n.t.isEmpty()&&!n.pw)n.t=s(a.getContentDescription()).trim();n.h=s(a.getHintText());n.id=s(a.getViewIdResourceName());n.id=n.id.substring(n.id.lastIndexOf('/')+1);n.pkg=s(a.getPackageName());
  n.ck=a.isClickable();n.ed=a.isEditable();n.sc=a.isScrollable();n.fo=a.isFocused();n.on=a.isSelected()||a.isChecked();n.cb=a.isCheckable();if(n.ed)n.raw=a;n.uk=!n.cb&&s(a.getClassName()).matches(".*(RadioButton|CheckBox|Switch)");if(d<60)for(int i=0,k=a.getChildCount();i<k;i++){AccessibilityNodeInfo c=a.getChild(i);if(c!=null)n.c.add(node(c,d+1));}return n;}
 static N node(JSONObject a){N n=new N();n.vis=a.optBoolean("visible");JSONObject q=a.optJSONObject("rect");if(q!=null)n.r.set(q.optInt("x"),q.optInt("y"),q.optInt("x")+q.optInt("width"),q.optInt("y")+q.optInt("height"));n.pw=a.optBoolean("password");n.t=n.pw?"":a.optString("text").trim();if(n.t.isEmpty()&&!n.pw)n.t=a.optString("content-desc").trim();
  n.h=a.optString("hint");n.id=a.optString("resource-id");n.id=n.id.substring(n.id.lastIndexOf('/')+1);n.pkg=a.optString("package");n.ck=a.optBoolean("clickable");n.ed=a.optBoolean("editable");n.sc=a.optBoolean("scrollable");n.fo=a.optBoolean("focused");n.on=a.optBoolean("selected")||a.optBoolean("checked");n.cb=a.optBoolean("checkable");n.uk=!n.cb&&a.optString("type",a.optString("class")).matches(".*(RadioButton|CheckBox|Switch)");JSONArray c=a.optJSONArray("children");if(c!=null)for(int i=0;i<c.length();i++)n.c.add(node(c.optJSONObject(i)));return n;}
 // 读屏权限被 mobile-mcp 占着时，在手机内部向它要界面树（不停止它）
 static Object rpc(String m,JSONObject p)throws Exception{try(LocalSocket k=new LocalSocket()){k.connect(new LocalSocketAddress("mobilecli-server"));k.setSoTimeout(8000);byte[] b=new JSONObject().put("jsonrpc","2.0").put("id",1).put("method",m).put("params",p).toString().getBytes("UTF-8");
   OutputStream o=k.getOutputStream();o.write(("POST /rpc HTTP/1.1\r\nHost: x\r\nContent-Type: application/json\r\nContent-Length: "+b.length+"\r\n\r\n").getBytes());o.write(b);o.flush();
   InputStream i=new BufferedInputStream(k.getInputStream(),65536);int n=0;String l;while(!(l=line(i)).isEmpty())if(l.toLowerCase().startsWith("content-length:"))n=Integer.parseInt(l.substring(15).trim());byte[] r=new byte[n];int g=0,q;while(g<n&&(q=i.read(r,g,n-g))>0)g+=q;
   JSONObject j=new JSONObject(new String(r,"UTF-8"));if(j.has("error"))throw new Exception(m+" "+j.get("error"));return j.opt("result");}}
 static String line(InputStream i)throws IOException{StringBuilder b=new StringBuilder();int c;while((c=i.read())>=0&&c!='\n')if(c!='\r')b.append((char)c);return b.toString();}
 static boolean allowed(String p){return apps.contains(p);}
 // 旧系统没有新接口：逐级退回
 static void wipe(){if(Build.VERSION.SDK_INT>=34){ua.clearCache();return;}try{Class<?> c=Class.forName("android.view.accessibility.AccessibilityInteractionClient");Object o=c.getMethod("getInstance").invoke(null);for(Method m:c.getDeclaredMethods())if(m.getName().equals("clearCache")){m.setAccessible(true);if(m.getParameterCount()==0)m.invoke(o);else if(m.getParameterCount()==1)m.invoke(o,ua.getClass().getMethod("getConnectionId").invoke(ua));}}catch(Throwable x){}}
 static AccessibilityNodeInfo top(AccessibilityWindowInfo w){return Build.VERSION.SDK_INT>=33?w.getRoot(AccessibilityNodeInfo.FLAG_PREFETCH_DESCENDANTS_HYBRID|AccessibilityNodeInfo.FLAG_PREFETCH_UNINTERRUPTIBLE):w.getRoot();}
 static List<N> roots()throws Exception{List<N> R=new ArrayList<>();cover=new ArrayList<>();
  if(ua!=null){wipe();for(AccessibilityWindowInfo w:ua.getWindows()){AccessibilityNodeInfo a=w.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION?null:top(w);
    if(a!=null&&allowed(s(a.getPackageName())))R.add(node(a,0));else if(w.getType()!=AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY&&R.isEmpty()){Region g=new Region();if(Build.VERSION.SDK_INT>=33)w.getRegionInScreen(g);else{Rect q=new Rect();w.getBoundsInScreen(q);g.set(q);}cover.add(new Object[]{g,w.getType()});}}}      // 上层其他应用的窗口：不读内容，只记住遮挡范围
  else{Object h=((JSONObject)rpc("device.dump.ui",new JSONObject())).get("hierarchy");JSONArray a=h instanceof JSONArray?(JSONArray)h:new JSONArray().put(h);for(int i=0;i<a.length();i++){N n=node(a.getJSONObject(i));if(allowed(n.pkg))R.add(n);}}
  return R;}
 static void text(N n,StringBuilder b){if(!n.t.isEmpty())b.append(n.t).append(' ');for(N c:n.c)text(c,b);}
 static int cnt;static List<N> cks=new ArrayList<>();
 // 同一页面里后画的按钮（底部导航、悬浮按钮）盖住了目标中心：点下去会点到别人
 static boolean under(E e){N a=e.act!=null?e.act:e.n;for(N c:cks)if(c.ord>=a.end&&c.r.contains(e.x,e.y)&&!c.r.contains(a.r)&&(long)c.r.width()*c.r.height()<(long)size.x*size.y*6/10)return true;return false;}
 static void flat(N n,N act,List<E> L){n.ord=cnt++;walk(n,act,L);n.end=cnt;}
 static void walk(N n,N act,List<E> L){if(!n.vis&&n.c.isEmpty())return;if(n.ck){act=n;if(n.vis)cks.add(n);}if(n.vis&&n.r.width()>0&&n.r.height()>0&&(!n.t.isEmpty()||n.ed||n.sc||n.cb)){E e=new E();e.n=n;e.act=act;e.t=n.t;e.x=n.r.centerX();e.y=n.r.centerY();boolean dup=false;if(!n.ed&&!n.sc)for(int i=L.size()-1;i>=0&&i>L.size()-6;i--){E q=L.get(i);if(q.t.equals(e.t)&&Math.abs(q.x-e.x)<12&&Math.abs(q.y-e.y)<12)dup=true;}if(!dup)L.add(e);}for(N c:n.c)flat(c,act,L);}
 static int reads;static long rt;static int rv;static List<E> rl;   // 直连时：没有界面事件且不到 100 毫秒，直接用上次结果
 static List<E> read()throws Exception{calm();stay();last=now();int v=evn;if(ua!=null&&rl!=null&&!rl.isEmpty()&&v==rv&&last-rt<100)return rl;reads++;cnt=0;cks=new ArrayList<>();List<E> L=new ArrayList<>();for(N n:roots())flat(n,null,L);rv=v;rt=now();return rl=L;}
 static int sig(List<E> L){int h=L.size();for(E e:L)h=h*31+e.t.hashCode()*7+e.x*3+e.y;return h;}
 static boolean anyOn(N n){if(n.on)return true;for(N c:n.c)if(anyOn(c))return true;return false;}
 static boolean on(E e){return anyOn(e.act!=null?e.act:e.n);}
 static String pk(String q){try{return app(q);}catch(Exception x){return q;}}
 static boolean in(E e,JSONObject s){return e.x>=s.optInt("left",0)&&(!s.has("on")||on(e)==s.optBoolean("on"))&&(!s.has("pkg")||e.n.pkg.equals(pk(s.optString("pkg"))))&&e.y>=s.optInt("top",0)&&e.y<=s.optInt("bottom",99999)&&(!s.optBoolean("edit")||e.n.ed)&&(!s.optBoolean("click")||e.act!=null);}
 static E find(List<E> L,JSONObject s){String f=s.optString("find",null);Pattern p=f==null?null:Pattern.compile(f);String id=s.optString("id","");E b=null;for(E e:L){if(!in(e,s))continue;if(!id.isEmpty()&&!id.equals(e.n.id))continue;if(p!=null&&!p.matcher(e.t.isEmpty()?e.n.h:e.t).find())continue;if(b==null||score(e)<score(b))b=e;}return b;}
 static long score(E e){return (under(e)?5000000:0)+(e.act==null?1000000:0)+Math.min(e.t.length(),900)*1000L+Math.min(e.y,9999)/20;}
 static void nap(long ms)throws Exception{if(ua==null){Thread.sleep(15);return;}synchronized(bell){bell.wait(ms);}}
 static final Set<String> closed=new HashSet<>();
 static void guard(List<E> L)throws Stop{for(E e:L){if(verify.matcher(e.t).find())throw new Stop("verify","出现人工验证，需要用户自己处理");if(login.matcher(e.t.isEmpty()?e.n.h:e.t).find())throw new Stop("login","需要用户自己登录");}}
 static boolean has(List<E> L,Pattern p){for(E e:L)if(p.matcher(e.t).find())return true;return false;}
 static boolean sliver(E e){return e.n.r.height()<40;}      // 只从屏幕边缘露出一条缝，还不能点
 static boolean keyboard(){for(Object[] c:cover)if((Integer)c[1]==AccessibilityWindowInfo.TYPE_INPUT_METHOD)return true;return false;}
 static E await(JSONObject s,long ms)throws Exception{long T=now();List<E> L=null;int seek=s.optInt("seek",0),last=0;while(true){awake();L=read();E e=find(L,s);if(e!=null&&!(seek>0&&(under(e)||sliver(e))))return e;guard(L);
   if(seek>0&&now()-T>400){L=settle(1000,150);int g=sig(L);e=find(L,s);if(e!=null&&!under(e)&&!sliver(e))return e;if(keyboard()){key(4);Thread.sleep(350);continue;}if(g==last)seek=0;else{last=g;seek--;drag(size.x*.5f,size.y*.62f,size.x*.5f,size.y*.3f,220);T=Math.max(T,now()-ms+2000);}continue;}      // 不在这一屏：往下翻着找，到底为止
   if(L.isEmpty()&&now()-T>2500)throw new Stop("app","当前不在允许的应用里（可能有来电、弹窗或被切走）");
   if(s.optBoolean("popup",true))for(E q:L)if(q.act!=null&&close.matcher(q.t).matches()&&!risky(q)&&closed.add(q.t+q.y)){hit(q);break;}
   if(now()-T>1500&&has(L,offline))throw new Stop("offline","页面提示网络有问题，没有加载出来");
   if(now()-T>ms){String w=s.optString("find",s.optString("id"));if(has(L,loading))throw new Stop("loading","页面还在加载，没等到："+w);throw new Stop("timeout","没等到："+w);}nap(60);}}
 // 内容稳定满 need 毫秒才算好；有轮播图的页面永远不会静止，到 ms 为止
 static List<E> settle(long ms,int need)throws Exception{long T=now(),since=T;int a=0;while(true){List<E> L=read();int b=sig(L);if(b!=a||L.isEmpty()){a=b;since=now();}if(now()-since>=need||now()-T>ms)return L;if(ua==null)Thread.sleep(10);else nap(Math.max(5,need-(now()-since)));}}
 static String label(E e){StringBuilder b=new StringBuilder(e.t).append(' ');if(e.act!=null)text(e.act,b);return b.toString();}
 static boolean risky(E e){return risk.matcher(sales.matcher(label(e)).replaceAll("")).find();}
 static void hit(E e)throws Exception{if(under(e))throw new Stop("covered","目标被页面上的其他按钮挡住，需要先滚动");long T=now();while(true){Object[] c=null;for(Object[] g:cover)if(((Region)g[0]).contains(e.x,e.y)){c=g;break;}if(c==null)break;if(now()-T>3000)throw new Stop("covered","目标被其他窗口挡住");Thread.sleep(80);read();}press(e.x,e.y,28);}
 // 按钮可能正在移动（键盘弹出、动画）：隔一小会儿位置不变才点
 static E steady(E e,JSONObject s)throws Exception{for(int i=0;i<12;i++){Thread.sleep(45);rl=null;E q=find(read(),s);if(q!=null&&q.t.equals(e.t)&&Math.abs(q.x-e.x)<4&&Math.abs(q.y-e.y)<4)return q;if(q!=null)e=q;}return e;}
 static String btn,all;      // 等用户确认的按钮：原文，以及它里面的全部文字
 static void tap(E e,JSONObject s)throws Exception{String l=label(e).trim();if(!e.n.ed&&e.n.h.isEmpty()&&l.replaceAll("[\\p{Co}\\p{Cn}\\s]","").isEmpty()&&(e.t.isEmpty()||!s.optString("ok","").equals(e.t)))throw new Stop("confirm","没有文字的按钮，不自动点");if(risky(e)&&!s.optString("ok","").equals(e.t)){btn=e.t;all=l;throw new Stop("confirm","需要用户确认："+mask(e.t.isEmpty()?l:e.t));}hit(e);}

 // ---------- 系统 ----------
 static Object wm,am,pmgr;static Point size=new Point();
 static void fit()throws Exception{Point p=new Point();wm.getClass().getMethod("getBaseDisplaySize",int.class,Point.class).invoke(wm,0,p);int r=(Integer)wm.getClass().getMethod("getDefaultDisplayRotation").invoke(wm);size.set(r%2==1?Math.max(p.x,p.y):p.x,r%2==1?Math.min(p.x,p.y):p.y);}
 // 任务执行期间告诉系统“有人在用”，避免做到一半自动锁屏；不改系统设置，任务停了就照常息屏
 static long poke=0;static Object pm;static String pokeErr="";
 static void stay(){if(now()-poke<20000)return;poke=now();try{if(pm==null){IBinder b=(IBinder)Class.forName("android.os.ServiceManager").getMethod("getService",String.class).invoke(null,"power");pm=Class.forName("android.os.IPowerManager$Stub").getMethod("asInterface",IBinder.class).invoke(null,b);}
   for(Method m:pm.getClass().getMethods())if(m.getName().equals("userActivity")){if(m.getParameterCount()==4)m.invoke(pm,0,SystemClock.uptimeMillis(),0,0);else m.invoke(pm,SystemClock.uptimeMillis(),0,0);pokeErr="";break;}}catch(Throwable x){pokeErr=String.valueOf(x.getCause()!=null?x.getCause():x);}}
 static void awake()throws Exception{if((Boolean)wm.getClass().getMethod("isKeyguardLocked").invoke(wm))throw new Stop("locked","手机锁着，请用户解锁");if(!(Boolean)pmgr.getClass().getMethod("isInteractive").invoke(pmgr))throw new Stop("locked","屏幕已熄灭，请用户点亮");}

 // ---------- 按名字找应用 ----------
 static Map<String,String> names;      // 包名 → 桌面上的名字，只在本机缓存，只返回匹配的几条
 static synchronized void names()throws Exception{if(names!=null)return;Object[] R=new Object[1];java.util.concurrent.CountDownLatch d=new java.util.concurrent.CountDownLatch(1);      // 系统上下文只能在主线程建
  new Handler(Looper.getMainLooper()).post(()->{try{names=load();}catch(Throwable x){R[0]=x;}d.countDown();});if(!d.await(6,java.util.concurrent.TimeUnit.SECONDS)||names==null)throw new Stop("error","读不到应用列表，请改写包名 "+(R[0]==null?"":((Throwable)R[0]).getClass().getSimpleName()));}
 static Map<String,String> load()throws Exception{Class<?> c=Class.forName("android.app.ActivityThread");Constructor<?> k=c.getDeclaredConstructor();k.setAccessible(true);Object o=k.newInstance();Field f=c.getDeclaredField("sCurrentActivityThread");f.setAccessible(true);f.set(null,o);f=c.getDeclaredField("mSystemThread");f.setAccessible(true);f.setBoolean(o,true);
  Context x=(Context)c.getDeclaredMethod("getSystemContext").invoke(o);android.content.pm.PackageManager m=x.getPackageManager();Map<String,String> r=new LinkedHashMap<>();for(android.content.pm.ResolveInfo i:m.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0))r.putIfAbsent(i.activityInfo.packageName,String.valueOf(i.loadLabel(m)).trim());return r;}
 static List<String> like(String q)throws Exception{names();String w=q.replaceAll("\\s+","").toLowerCase();List<String> A=new ArrayList<>(),B=new ArrayList<>();for(Map.Entry<String,String> e:names.entrySet()){String l=e.getValue().replaceAll("\\s+","").toLowerCase();if(l.equals(w))A.add(e.getKey());else if(w.length()>1&&(l.contains(w)||e.getKey().toLowerCase().contains(w)))B.add(e.getKey());}return A.isEmpty()?B:A;}
 static String app(String q)throws Exception{if(q.matches("[A-Za-z][\\w]*(\\.[\\w]+)+"))return q;List<String> L=like(q);if(L.size()==1)return L.get(0);StringBuilder b=new StringBuilder();for(String p:L.subList(0,Math.min(5,L.size())))b.append(b.length()>0?"、":"").append(names.get(p)).append("(").append(p).append(")");throw new Stop("app",L.isEmpty()?"手机上没找到应用："+q:"有几个相近的应用，请写清楚是哪个："+b);}
 static Object svc(String n,String stub)throws Exception{IBinder b=(IBinder)Class.forName("android.os.ServiceManager").getMethod("getService",String.class).invoke(null,n);return Class.forName(stub).getMethod("asInterface",IBinder.class).invoke(null,b);}
 static final Map<String,String> comp=new HashMap<>();
 static String sh(String... c)throws Exception{java.lang.Process p=new ProcessBuilder(c).redirectErrorStream(true).start();ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[4096];int n;while((n=p.getInputStream().read(b))>0)o.write(b,0,n);return o.toString("UTF-8");}
 static void open(String pkg)throws Exception{if(!pkg.matches("[\\w.]+")||!allowed(pkg))throw new Stop("app","任务没有允许这个应用："+pkg);
  String c=comp.get(pkg);if(c==null){String[] l=sh("cmd","package","resolve-activity","--brief","-c","android.intent.category.LAUNCHER",pkg).trim().split("\n");c=l[l.length-1].trim();if(!c.contains("/"))throw new Stop("app","没装这个应用："+pkg);comp.put(pkg,c);}
  Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(ComponentName.unflattenFromString(c)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
  boolean ok=false;for(Method m:am.getClass().getMethods())if(m.getName().equals("startActivityAsUserWithFeature")){Class<?>[] q=m.getParameterTypes();Object[] a=new Object[q.length];int s=0,n=0;for(int k=0;k<q.length;k++){if(q[k]==String.class&&s++==0)a[k]="com.android.shell";else if(q[k]==Intent.class)a[k]=i;else if(q[k]==int.class)a[k]=0;}try{ok=(Integer)m.invoke(am,a)>=0;}catch(Throwable x){}break;}
  if(!ok)sh("am","start","-n",c,"-f","0x10200000");}
 static AccessibilityNodeInfo box;      // 刚点过的输入框
 static void fill(String t)throws Exception{if(ua!=null){long T=now();String why="没有选中的输入框";while(true){read();AccessibilityNodeInfo f=ua.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);if((f==null||!f.isEditable()||!allowed(s(f.getPackageName())))&&box!=null&&now()-T>250&&box.refresh()&&box.isEditable()&&box.isVisibleToUser()){f=box;f.performAction(AccessibilityNodeInfo.ACTION_FOCUS);}      // 焦点没跟过来：直接用刚点的那个框
     if(f!=null&&allowed(s(f.getPackageName()))){if(f.isPassword())throw new Stop("confirm","密码框只能由用户自己输入");
     Bundle b=new Bundle();b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,t);if(f.isEditable()&&f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b))break;why="输入框没有接受文字";}
    if(now()-T>2000)throw new Stop("timeout",why);Thread.sleep(60);rl=null;}}                       // 键盘弹出时输入框可能还没准备好：重试，不放弃
  else{for(N r:roots()){Deque<N> q=new ArrayDeque<>();q.add(r);while(!q.isEmpty()){N n=q.poll();if(n.fo&&n.pw)throw new Stop("confirm","密码框只能由用户自己输入");q.addAll(n.c);}}rpc("device.io.fill",new JSONObject().put("text",t));}
  long T=now();while(now()-T<1500){rl=null;for(E q:read())if(q.n.ed&&same(q.t,t))return;Thread.sleep(15);}throw new Stop("timeout","输入后没有看到文字");}
 static boolean same(String a,String b){return a.replaceAll("\\s+","").equals(b.replaceAll("\\s+",""));}
 static JSONArray show(List<E> L,int max)throws Exception{JSONArray a=new JSONArray();for(E e:L){if(e.t.isEmpty()&&!e.n.ed&&!e.n.cb)continue;if(a.length()>=max)break;a.put(e.x+","+e.y+(e.act!=null?" ":" · ")+(e.n.ed?"[输入] ":"")+(e.n.uk?"[选没选未知] ":e.n.cb?(e.n.on?"[已选] ":"[未选] "):e.act!=null&&on(e)?"[已选] ":"")+mask(e.t.isEmpty()?e.n.h:e.t));}return a;}

 // ---------- 执行整串步骤 ----------
 static void step(JSONObject s,JSONObject out)throws Exception{long sec=(long)(s.optDouble("sec",8)*1000);JSONObject u=s.optJSONObject("until");
  calm();switch(s.getString("do")){
   case "open":open(s.has("app")?app(s.getString("app")):apps.iterator().next());if(u!=null)await(u,sec);break;
   case "wait":await(s,sec);break;
   case "tap":if(s.has("x")){String w=s.optString("what","");int x=s.getInt("x"),y=s.getInt("y");List<E> L=read();if(L.isEmpty())throw new Stop("app","当前不在允许的应用里");guard(L);E g=null;for(E e:L)if((e.act!=null?e.act:e.n).r.contains(x,y)&&(g==null||(e.act!=null?e.act:e.n).r.width()<(g.act!=null?g.act:g.n).r.width()))g=e;
      if(w.isEmpty()||(risk.matcher(w).find()||g!=null&&g.act!=null&&risky(g))&&!s.optString("ok","").equals(w))throw new Stop("confirm","按坐标点需要写明点的是什么；敏感按钮要用户确认："+mask(w));for(Object[] c:cover)if(((Region)c[0]).contains(x,y))throw new Stop("covered","目标被其他窗口挡住");press(x,y,28);if(u!=null)await(u,sec);break;}
     {E e=steady(await(s,sec),s);tap(e,s);box=e.n.ed?e.n.raw:null;if(u==null)break;long T=now(),since=T;int a=0;boolean again=false;
     while(true){List<E> L=read();if(find(L,u)!=null)break;guard(L);int b=sig(L);if(b!=a){a=b;since=now();}if(!again&&now()-T>1000&&now()-since>400&&!risky(e)){again=true;E q=find(L,s);if(q!=null&&q.t.equals(e.t))hit(q);}        // 页面已稳定而按钮还在：点击被吞，只补点一次，敏感按钮不补
      if(now()-T>sec)throw new Stop("timeout","点了“"+mask(e.t)+"”但没等到："+u.optString("find"));nap(60);}break;}
   case "fill":fill(s.getString("text"));break;
   case "key":{String k=s.getString("key");if(k.equals("back"))key(4);else if(k.equals("home"))key(3);else throw new Stop("confirm","不支持的按键："+k);if(u!=null)await(u,sec);break;}
   case "scroll":{float a=size.y*.76f,b=size.y*.32f;boolean up=s.optString("to","down").equals("up");if(s.optBoolean("fling")){float x=size.x*.45f,y1=up?b:a,y2=up?a:b;touch('D',9,x,y1);for(int k=1;k<=8;k++){Thread.sleep(9);touch('M',9,x,y1+(y2-y1)*k/8f);}touch('U',9,0,0);break;}up=s.optString("to","down").equals("up");drag(size.x*.5f,up?b:a,size.x*.5f,up?a:b,s.optInt("ms",220));break;}
   case "read":{List<E> L=settle(s.optLong("ms",1500),120);guard(L);if(roots().isEmpty())throw new Stop("app","当前不在允许的应用里");out.put("screen",show(L,s.optInt("max",150)));break;}
   case "collect":{Pattern p=Pattern.compile(s.getString("find"));int n=s.optInt("screens",3),max=s.optInt("max",60),gaps=0;boolean up=s.optString("to","down").equals("up");Set<String> R=new LinkedHashSet<>(),old=null;float hi=size.y*.76f,lo=size.y*.32f,x=size.x*.5f;
     for(int i=0;i<n;i++){List<E> L=settle(1500,s.optInt("stable",150));guard(L);Set<String> all=new HashSet<>();for(E e:L){if(e.t.length()>1&&e.y>size.y*.12f&&e.y<size.y*.92f)all.add(e.t);if(!e.n.ed&&in(e,s)&&p.matcher(e.t).find())R.add(mask(e.t));}
      if(all.equals(old))break;                                                      // 翻不动了：到底
      if(old!=null&&!old.isEmpty()&&Collections.disjoint(all,old)){gaps++;awake();float m=(hi-lo)/2;drag(x,up?hi:lo,x,up?hi-m:lo+m,200);for(E e:settle(1500,150))if(!e.n.ed&&in(e,s)&&p.matcher(e.t).find())R.add(mask(e.t));drag(x,up?hi-m:lo+m,x,up?hi:lo,200);}   // 和上一屏没有重叠：往回补半屏
      old=all;if(R.size()>=max)break;if(i<n-1){awake();drag(x,up?lo:hi,x,up?hi:lo,s.optInt("ms",220));}}
     JSONArray a=new JSONArray();for(String q:R)if(a.length()<max)a.put(q);out.put(s.optString("as","items"),a);if(R.isEmpty()){List<E> L=read();guard(L);if(has(L,offline))throw new Stop("offline","页面提示网络有问题，没有加载出来");if(has(L,loading))throw new Stop("loading","页面还在加载，结果是空的不代表没有");out.put("empty",true);}if(gaps>0)out.put("gaps",gaps);break;}
   case "shot":{if(ua==null)throw new Stop("error","读屏权限被其他工具占用，暂时不能看图");List<E> L=settle(800,120);guard(L);if(roots().isEmpty())throw new Stop("app","当前不在允许的应用里");Bitmap b=ua.takeScreenshot();if(b==null)throw new Stop("private","这个页面禁止截图");b=b.copy(Bitmap.Config.ARGB_8888,false);int cut=(int)(Math.max(b.getWidth(),b.getHeight())*.035f),H=b.getHeight()-cut;float k=Math.min(1f,s.optInt("size",1100)/(float)Math.max(b.getWidth(),H));      // 裁掉状态栏，避免带出通知
     Bitmap c=Bitmap.createScaledBitmap(Bitmap.createBitmap(b,0,cut,b.getWidth(),H),Math.round(b.getWidth()*k),Math.round(H*k),true);ByteArrayOutputStream o=new ByteArrayOutputStream();c.compress(Bitmap.CompressFormat.JPEG,80,o);out.put("image",android.util.Base64.encodeToString(o.toByteArray(),2)).put("imageMap","屏幕坐标 x=图x*"+String.format(Locale.US,"%.4f",1/k)+"，y=图y*"+String.format(Locale.US,"%.4f",1/k)+"+"+cut);break;}
   case "sleep":Thread.sleep(Math.min(5000,s.optInt("ms",100)));break;
   default:throw new Stop("bad","不认识的步骤："+s.getString("do"));}}
 static JSONObject run(JSONObject q)throws Exception{JSONObject o=new JSONObject().put("id",q.opt("id"));JSONArray ms=new JSONArray();long T0=now(),h0=held;reads=0;rl=null;closed.clear();int i=0;JSONArray S=q.optJSONArray("steps");
  try{begin=now();btn=null;box=null;asked=0;inCall=q.optBoolean("duringCall");yield=q.optBoolean("yield",true);apps=new LinkedHashSet<>();if(q.has("find_app")){JSONArray r=new JSONArray();for(String p:like(q.getString("find_app"))){if(r.length()>=5)break;r.put(new JSONObject().put("name",names.get(p)).put("package",p).put("private",secret.matcher(p).find()));}return o.put("ok",true).put("found",r);}
   JSONArray a=q.getJSONArray("apps");for(int k=0;k<a.length();k++){String p=app(a.getString(k)),sv=q.optString("sensitive");if(!p.equals(a.getString(k)))o.put("apps",o.optString("apps")+a.getString(k)+"="+p+" ");if(secret.matcher(p).find()&&!p.equals(sv)&&!a.getString(k).equals(sv))throw new Stop("private","这是隐私应用，要用户点名同意才能读："+p);apps.add(p);}
   awake();fit();connect();for(;i<S.length();i++){long t=now();step(S.getJSONObject(i),o);ms.put(now()-t);}o.put("ok",true);
  }catch(Throwable x){Throwable c=x instanceof InvocationTargetException?x.getCause():x;o.put("ok",false).put("stop",x instanceof Stop?((Stop)x).k:"error").put("at",i).put("why",x instanceof Stop?x.getMessage():c.getClass().getSimpleName()+" "+(c instanceof JSONException?"":mask(s(c.getMessage()))));
   if(x instanceof Stop&&"timeout covered".contains(((Stop)x).k)||x instanceof Stop&&"loading offline".contains(((Stop)x).k))try{o.put("screen",show(read(),60));}catch(Throwable y){}}
  finally{touch('X',0,0,0);}
  return o.put("mode",mode).put("ms",ms).put("total",now()-T0).put("reads",reads).put("yield",!fdev.isEmpty()).put("button",btn==null?null:(Object)mask(btn)).put("contains",btn==null||all.equals(btn)?null:(Object)mask(all.length()>300?all.substring(0,300):all)).put("paused",held>h0?(Object)(held-h0):null).put("ringError",(Object)(ringErr.isEmpty()?null:ringErr)).put("stayAwakeError",(Object)(pokeErr.isEmpty()?null:pokeErr));}
 static synchronized void say(String s){System.out.println(s);System.out.flush();}
 public static void main(String[] z)throws Exception{Looper.prepareMainLooper();System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out),true,"UTF-8"));Class<?> c;try{c=Class.forName("android.hardware.input.InputManagerGlobal");}catch(Exception e){c=Class.forName("android.hardware.input.InputManager");}
  ig=c.getMethod("getInstance").invoke(null);inj=c.getMethod("injectInputEvent",InputEvent.class,int.class);wm=svc("window","android.view.IWindowManager$Stub");am=svc("activity","android.app.IActivityManager$Stub");pmgr=svc("power","android.os.IPowerManager$Stub");wm.getClass().getMethod("getBaseDisplaySize",int.class,Point.class).invoke(wm,0,size);say("READY");
  java.util.concurrent.LinkedBlockingQueue<String> Q=new java.util.concurrent.LinkedBlockingQueue<>();long[] idle={now()};boolean[] busy={false};
  Thread w=new Thread(()->{while(true){try{Thread.sleep(200);}catch(Exception e){}long t=now();if(!busy[0]&&t-last>2000)touch('X',0,0,0);if(!busy[0]&&t-idle[0]>30000)free();}});w.setDaemon(true);w.start();     // 30 秒没任务就交还读屏权限
  Thread r=new Thread(()->{while(true)try{String s=Q.take();busy[0]=true;String a;try{a=run(new JSONObject(s)).toString();}catch(Throwable x){a="{\"ok\":false,\"stop\":\"bad\",\"why\":\"任务格式不对\"}";}say(a);idle[0]=now();busy[0]=false;}catch(InterruptedException e){}});r.setDaemon(true);r.start();Thread fw=new Thread(Hand::watch);fw.setDaemon(true);fw.start();
  new Thread(()->{try{input(Q);}catch(Exception e){}touch('X',0,0,0);free();System.exit(0);}).start();Looper.loop();}     // 读屏组件要求主线程有消息循环
 static void input(Queue<String> Q)throws Exception{BufferedReader in=new BufferedReader(new InputStreamReader(System.in,"UTF-8"));String s;while((s=in.readLine())!=null){last=now();s=s.trim();if(s.isEmpty())continue;if(s.charAt(0)=='{'){Q.add(s);continue;}if(s.charAt(0)=='K')continue;
   try{String[] a=s.split(" ");boolean ok=touch(a[0].charAt(0),a.length>1?Integer.parseInt(a[1]):0,a.length>3?Float.parseFloat(a[2]):0,a.length>3?Float.parseFloat(a[3]):0);if(!ok)say("FAIL "+a[0]);}catch(Exception e){say("ERR 触控格式不对");}}}}
