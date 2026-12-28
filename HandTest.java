// 规则测试：不碰屏幕，在手机上直接跑。bash test.sh
import java.util.*;import org.json.*;
public class HandTest{static int n=0,bad=0;static void is(boolean b,String m){n++;if(!b){bad++;System.out.println("失败："+m);}}
 static Hand.N n(String t,boolean ck,Hand.N... c){Hand.N x=new Hand.N();x.t=t;x.ck=ck;x.vis=true;x.r.set(0,100,200,160);x.c.addAll(Arrays.asList(c));return x;}
 static List<Hand.E> f(Hand.N r){Hand.cks.clear();Hand.cnt=0;List<Hand.E> L=new ArrayList<>();Hand.flat(r,null,L);return L;}
 static Hand.E one(Hand.N r,String p)throws Exception{return Hand.find(f(r),new JSONObject().put("find",p));}
 static String stop(Hand.E e,String ok){try{Hand.tap(e,new JSONObject().put("ok",ok));return "tapped";}catch(Hand.Stop s){return s.k;}catch(Exception x){return "error";}}
 public static void main(String[] z)throws Exception{
  for(String[] q:new String[][]{{"电话13812345678","13812345678"},{"138 1234 5678","1234"},{"验证码 482913，5分钟内有效","482913"},{"身份证110101199003071234","19900307"},{"卡号6222 0212 3456 7890 123","0212"},{"某某大学3号学生公寓","大学"},{"abc.d@mail.com","mail"},{"余额￥1,234.56","234"}})is(!Hand.mask(q[0]).contains(q[1]),"没打码 "+q[0]+" → "+Hand.mask(q[0]));
  for(String k:new String[]{"维达抽纸 100抽*24包 33.60元 40万+人付款","已售1000万+ 99%好评","¥35.31 原价37.73元"})is(Hand.mask(k).equals(k),"误打码 "+k+" → "+Hand.mask(k));
  for(String k:new String[]{"立即付款","提交订单","确认支付","发送","删除","同意并继续","交卷","加入购物车","领取","40万+人付款 去付款"})is(stop(one(n("",false,n(k,true)),"."),"").equals("confirm"),"没拦住 "+k);
  is(stop(one(n("",true,n("商品",false),n("立即购买",false)),"商品"),"").equals("confirm"),"没拦住内含购买的卡片");
  StringBuilder b=new StringBuilder();for(int i=0;i<200;i++)b.append("字");is(stop(one(n("",true,n("图",false),n(b.toString(),false),n("立即支付",false)),"图"),"").equals("confirm"),"没拦住文字很长的支付卡片");
  is(!Hand.risky(one(n("",true,n("维达抽纸 40万+人付款",false)),"维达")),"误拦销量文字");
  is(stop(one(n("",false,n("立即付款",true)),"."),"发送").equals("confirm"),"同意了别的按钮却放行");
  Hand.N u=n("",true);u.ed=false;u.sc=true;is(stop(f(u).get(0),"").equals("confirm"),"没拦住无文字按钮");
  Hand.E ic=f(n("\uE6A1",true)).get(0);is(stop(ic,"").equals("confirm"),"没拦住只有图标字符的按钮");is(stop(ic,"发送").equals("confirm"),"图标按钮确认内容不符却放行");
  for(String k:new String[]{"Buy now","Pay ¥35","Place Order","SEND","Delete","Sign out","I agree","Add to Cart","OK","確認付款","發送","刪除"})is(stop(one(n("",false,n(k,true)),"."),"").equals("confirm"),"没拦住 "+k);
  for(String k:new String[]{"Display","Payload","Sender settings","Postcode","Books","Following"})is(!Hand.risky(one(n("",false,n(k,true)),".")),"误拦 "+k);
  for(String k:new String[]{"Skip","Not now","Close"})is(Hand.close.matcher(k).matches(),"不认识关闭按钮 "+k);
  Hand.N hid=n("看不见",true);hid.vis=false;is(f(n("",false,hid)).isEmpty(),"读到了不可见内容");
  is(one(n("",false,n("搜索历史",false),n("搜索",true)),"搜索").t.equals("搜索"),"没优先选最贴切的按钮");
  for(String k:new String[]{"com.tencent.mm","com.tencent.mobileqq","com.eg.android.AlipayGphone","com.icbc","com.android.mms","com.vivo.gallery","cmb.pb"}){JSONObject r=Hand.run(new JSONObject().put("apps",new JSONArray().put(k)).put("steps",new JSONArray()));is("private".equals(r.optString("stop")),"没拦住隐私应用 "+k+" "+r);}
  for(String k:new String[]{"关闭","跳过","跳过 3s","以后再说"})is(Hand.close.matcher(k).matches(),"不认识关闭按钮 "+k);for(String k:new String[]{"关闭订单","取消关注","跳过并同意","关闭免密支付"})is(!Hand.close.matcher(k).matches(),"误当关闭按钮 "+k);
  for(String k:new String[]{"请完成安全验证","拖动下方滑块","验证后，购物更轻松~"})try{Hand.guard(f(n(k,false)));is(false,"没认出验证 "+k);}catch(Hand.Stop s){is(s.k.equals("verify"),k);}
  for(String k:new String[]{"登录即表示同意服务协议","亲，欢迎登录","已阅读并同意以下协议：《淘宝平台服务协议》"})try{Hand.guard(f(n(k,false)));is(false,"没认出登录 "+k);}catch(Hand.Stop s){is(s.k.equals("login"),k);}
  Hand.size.set(1260,2800);Hand.cks.clear();Hand.cnt=0;Hand.N v1=n("视频甲",true),v2=n("视频乙长标题",true),bar=n("关注",true);v1.r.set(0,2300,600,2790);v2.r.set(0,900,600,1400);bar.r.set(250,2500,500,2740);List<Hand.E> L=f(n("",false,n("",false,v1,v2),n("",false,bar)));
  is(Hand.under(L.get(0)),"没发现目标被导航栏盖住");is(!Hand.under(L.get(1))&&!Hand.under(L.get(2)),"误判被盖住");is(Hand.find(L,new JSONObject().put("find","视频")).t.equals("视频乙长标题"),"没避开被盖住的目标");is(stop(L.get(0),"").equals("covered"),"被盖住还去点");
  System.out.println((bad==0?"全部通过 ":"有失败 "+bad+"/")+n);System.exit(bad==0?0:1);}}
