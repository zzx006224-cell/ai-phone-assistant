# 策略 v2：step(o,s) -> (方向 or None, 是否按住普攻, [点按(x,y) 或 拖动(x,y,dx,dy)], 说明)。保存即热更新
# 依据：官网后羿技能说明 + KPL 昭珏后羿第一视角：站射程边缘持续普攻、撤退也边走边打、一二技能好了就放、大招远距离先手、中期跟团
import math,heapq
S1=(1950,1000);S2=(2092,695);ULT=(2358,610);HEAL=(1772,1130);REC=(1600,1130);HOME=(1432,1130)
BASE=(80,195)
BOT=[BASE,(150,193),(218,191),(250,182),(262,160),(263,125),(263,87),(262,48),(252,20)]
MID=[BASE,(105,170),(125,152),(148,130),(170,107),(192,84),(207,60),(233,38),(252,20)]
TOP=[BASE,(76,165),(75,120),(75,60),(76,25),(95,14),(131,12),(175,12),(221,13),(252,20)]
RIV=[(250,182),(238,165),(222,145),(195,125),(170,107),(140,85),(112,60),(90,38),(76,25)]
TOW=[(263,148),(264,87),(262,48),(252,17),(192,82),(207,58),(233,36),(131,9),(175,9),(221,9)]
RNG=450
CAMP=[(98,93),(114,121),(125,94),(106,60),(148,162),(176,167),(203,171),(196,40),(174,65),(231,80),(215,105),(222,107)]
def track(L,new,t,keep,r=190):       # 目标跟踪：特效挡住血条的短暂丢失不算消失
    used=set()
    for v in new:
        c=[(math.hypot(q['v'][0]-v[0],q['v'][1]-v[1]),i) for i,q in enumerate(L) if i not in used]
        c=min(c,default=(1e9,0))
        if c[0]<r:
            q=L[c[1]]; used.add(c[1]); q['v']=v[:2]; q['t']=t
        elif v[2]<0: continue
        else: q=dict(v=v[:2],t=t,h=[],t0=t); L.append(q); used.add(len(L)-1)
        q['h'].append((t,v[2]))
        while t-q['h'][0][0]>2: q['h'].pop(0)
        w=sorted(x[1] for x in q['h'][-9:]); q['hp']=w[len(w)//2]
    L[:]=[q for q in L if t-q['t']<keep]
    return L
def rate(h):                        # 每秒掉血比例（取首尾各三分之一的中位数，抗抖动）
    if len(h)<9 or h[-1][0]-h[0][0]<.6: return None
    k=len(h)//3; a=sorted(x[1] for x in h[:k])[k//2]; b=sorted(x[1] for x in h[-k:])[k//2]
    return max(0,(a-b)/((h[-1][0]-h[0][0])*2/3))
def unit(x,y):
    n=math.hypot(x,y); return (x/n,y/n) if n>1e-6 else (.6,-.8)
def mix(a,b,k): return unit(a[0]+k*b[0],a[1]+k*b[1])
def rd(v):          # 屏幕相对位置 -> 真实距离（按攻击范围圈的透视拟合，450=普攻射程）
    u=min(900,-v[1]/1.3); z=u/(306-.24*u); return 450*math.hypot(v[0]*(1+.24*z)/436,z)
def D(a,b): return math.hypot(a[0]-b[0],a[1]-b[1])
def every(s,k,dt,t):
    if t-s.get(k,-99)>=dt: s[k]=t; return True
    return False
def smooth(p,d,dt):          # 限制转向速度，掉头约 0.12 秒，去掉一帧一变的抖动
    if not p: return d
    a=math.atan2(p[1],p[0]); b=math.atan2(d[1],d[0]); e=(b-a+math.pi)%(2*math.pi)-math.pi; m=26*min(dt,.05)
    a+=max(-m,min(m,e)); return (math.cos(a),math.sin(a))
# ---- 路网 ----
NET=[];ADJ={}
def _add(p):
    p=(round(p[0]),round(p[1]))
    if p not in ADJ: ADJ[p]=set(); NET.append(p)
    return p
for L in (BOT,MID,TOP,RIV):
    for a,b in zip(L,L[1:]):
        n=max(1,round(D(a,b)/6)); q=_add(a)
        for i in range(1,n+1):
            r=_add((a[0]+(b[0]-a[0])*i/n,a[1]+(b[1]-a[1])*i/n)); 
            if r!=q: ADJ[q].add(r); ADJ[r].add(q)
            q=r
def snap(p): return min(NET,key=lambda q:D(p,q))
def lane(x,y):
    p=(x,y); return min(D(p,q) for q in NET)
def route(pos,goal,alive):
    a=snap(pos); b=snap(goal); dist={a:0}; pv={}; h=[(0,a)]
    while h:
        c,u=heapq.heappop(h)
        if u==b: break
        if c>dist[u]: continue
        for v in ADJ[u]:
            k=c+D(u,v)+(60 if any(D(v,TOW[q])<19 for q in alive) else 0)
            if k<dist.get(v,1e9): dist[v]=k; pv[v]=u; heapq.heappush(h,(k,v))
    r=[b]
    while r[-1]!=a: r.append(pv[r[-1]])
    return r[::-1]
def nav(s,t,pos,goal,alive,key):
    c=s.setdefault('nav',{}).get(key)
    if not c or t-c[0]>.3 or D(c[1],goal)>6: c=(t,goal,route(pos,goal,alive)); s['nav'][key]=c
    r=c[2]; i=min(range(len(r)),key=lambda j:D(r[j],pos))
    if D(r[i],pos)>9: q=r[i]
    else: q=r[min(len(r)-1,i+2)]
    if D(goal,pos)<14: q=goal
    return unit(q[0]-pos[0],(q[1]-pos[1]))
def step(o,s):
    t=o['t']; hp=o['hp']; acts=[]; s.setdefault('t00',t)
    pos=s.setdefault('pos',BASE); p=o['pos']; n=o['n']
    # ---- 自己的位置：绿圈；被队友头像盖住时用最近的蓝圈顶替 ----
    if 22<=n<60:              # 绿圈被塔/头像挡掉一部分：同一处稳定 0.5 秒就采信
        w=s.get('wk'); 
        if not w or D(w[1],p)>5: w=s['wk']=[t,p]
        w[1]=p
        if t-w[0]>.5: n=60
    else: s['wk']=None
    if n>=60:
        far=D(p,pos)>=25; j=s['jump']=s.get('jump',0)+1 if far else 0
        if not far or j>12: pos=p; s['jump']=0
    else:
        c=[m[:2] for m in o['mb'] if D(m,pos)<11]
        if c: pos=min(c,key=lambda m:D(m,pos))
        else:
            k=s.get('ld'); dt=min(.05,t-s.get('pt',t))
            if k: 
                q=(pos[0]+k[0]*7*dt,pos[1]+k[1]*7*dt)
                if lane(*q)<12: pos=q
        if s.get('H0'):          # 敌人小地图坐标 - 屏幕相对位置 = 自己坐标
            q=[(m[0]-v[0]/23,m[1]-v[1]/22) for m in o['mm'] for v in s['H0']]; q=min(q,key=lambda m:D(m,pos),default=None)
            if q and D(q,pos)<22: pos=(pos[0]*.8+q[0]*.2,pos[1]*.8+q[1]*.2)
    s['pos']=pos=(round(pos[0],2),round(pos[1],2)); s['pt']=t
    if hp<=.01:
        s['z']=s.get('z',0)+1; s['hv']=[]
        if s['z']>70:
            if s['z']==71: s.update(pos=BASE,ret=False,h=[],tw=[])
            s['ld']=None; s['lift']=t+.1; return None,False,[],'dead'
        return unit(BASE[0]-pos[0]-1,BASE[1]-pos[1]+1),False,[],'blind'
    s['z']=0
    h=s.setdefault('h',[]); h.append((t,hp))
    while t-h[0][0]>1: h.pop(0)
    drop=max(x[1] for x in h)-hp
    # ---- 塔 ----
    tw=s.setdefault('tw',[]); dead=s.setdefault('dead',set())
    if o['tw'][3]>=20 and every(s,'twt',.1,t): tw.append(o['tw']); del tw[:-60]
    if len(tw)==60:
        for q in range(10):
            if q!=3 and max(w[q] for w in tw)<=8: dead.add(q)
    alive=[q for q in range(10) if q not in dead]; tq=min(alive,key=lambda q:D(TOW[q],pos)); td=D(TOW[tq],pos)
    # ---- 屏幕目标 ----
    btn=lambda x,y:any(math.hypot(x-a,y-b)<66 for a,b in((1046,347),(1179,305),(975,498),(1165,495)))
    H=[];M=[];TB=[];CM=[]
    mh=s['mh']=[q for q in s.get('mh',[]) if t-q[0]<1.5]+[(t,m) for m in o['mm']] if s.get('mht')!=t else s['mh']; s['mht']=t
    for x,y,w,hh,f in o['red']:
        if y<48 and (930<x<1040 or f and w<16 and 690<x<900): continue        # 比分牌的红色数字、目标血条
        if f and not 4<=hh<=9: f=0
        if f and (s.get('cp') is not None or s.get('lm') in('open-camp','jungle','camp-in','jungle-in')) and not any(D(m,(pos[0]+(x+54-705)/23,pos[1]+(y-230)*1.3/22))<14 for m in o['mm']): continue   # 打野时，小地图上没有敌人就不是英雄
        if f and w<45 and math.hypot(x+54-705,(y-230)*1.3)>180 and not any(D(m,(pos[0]+(x+54-705)/23,pos[1]+(y-230)*1.3/22))<15 for _,m in s['mh']) and not abs(o.get('tgt',-1)-w/107)<.09 and not any(t-q['t']<1.2 and math.hypot(q['v'][0]-(x+54-705),q['v'][1]-(y-230)*1.3)<170 for q in s.get('TH',[]) if 't' in q): continue   # 残血条要有佐证：小地图 / 顶部目标血量 / 刚才就在跟踪它
        if f: H.append((x+54-705,(y-230)*1.3,min(1,w/107))); continue
        if btn(x+w/2,y) or (y<45 and 690<x+w/2<890) or (y<60 and x<480) or (y<210 and x+w>1228 and w<14): continue
        wx,wy=pos[0]+(x+18-705)/23,pos[1]+(y-275)*1.3/22; cd=min(D((wx,wy),q) for q in CAMP)
        if w<26 and 610<x+w/2<800 and 270<y<420: continue        # 自己脚下的 buff 特效
        if 2<=hh<=9 and w<=100 and cd<10 and lane(wx,wy)>6 and td>24: CM.append((x+30-705,(y-275)*1.3,min(1,w/88))); continue
        if w>=78 and 3<=hh<=7: TB.append((x+60-705,(y-250)*1.3))
        elif hh<=7 and w<=60: M.append((x+18-705,(y-275)*1.3,min(1,w/45)))
    M=[v for v in M if lane(pos[0]+v[0]/23,pos[1]+v[1]/22)<8 and all(math.hypot(v[0]-a[0],v[1]-a[1])>50 for a in H)]
    mins=[g for g in o['green'] if 8<=g[2]<=62 and not(630<g[0]+g[2]/2<775 and 195<g[1]<310)]
    TH=track(s.setdefault('TH',[]),H,t,.9); TM=track(s.setdefault('TM',[]),M,t,.7,110); TC=track(s.setdefault('TC',[]),CM,t,1.4,150)
    H=[(*q['v'],q['hp']) for q in TH]; M=[(*q['v'],q['hp']) for q in TM]
    H.sort(key=lambda v:math.hypot(v[0],v[1])); s['H0']=[v for v in H if math.hypot(v[0],v[1])<800]; s['hv']=[(round(rd(v)),round(v[2],2)) for v in H]
    for m in o['mm']:         # 血条在画面外的敌人用小地图补
        v=((m[0]-pos[0])*23,(m[1]-pos[1])*22,.601); d=math.hypot(v[0],v[1])
        if 200<d<800 and (v[1]<-260 or abs(v[0])>620) and all(math.hypot(v[0]-a[0],v[1]-a[1])>230 for a in H): H.append(v)
    H.sort(key=rd)
    dh=rd(H[0]) if H else 9999
    if H: s['ht']=t
    if H or M: s['ft']=t
    # ---- 当前普攻目标（屏幕顶部血条，精确） ----
    tg=o.get('tgt',-.01); gh=s.setdefault('gh',[])
    if tg<0:
        if gh and t-gh[-1][0]>.6: gh.clear()
    else:
        if gh and tg>gh[-1][1]+.12: gh.clear()          # 血量突然变高=换了目标
        gh.append((t,tg))
        while t-gh[0][0]>2.2: gh.pop(0)
    if not gh or not s.get('atk') or tg>=0 and abs(tg-s.get('gl',9))>.006: s['gd']=t; s['gl']=tg      # 目标上次掉血时间
    idle=t-s.get('gd',t)>1.5                                                                          # 按着攻击却没伤害
    if idle and t-s['gd']>2.4: s['gd']=t
    gr=rate(gh); hitting=bool(gh) and s.get('atk') and (gr is None or gr>.012)   # 目标在，而且确实在掉血
    # ---- 小地图人数对比 ----
    E=[m[:2] for m in o['mm']]; F=[m[:2] for m in o['mb'] if D(m,(79,199))>16]
    ne=max(sum(D(m,pos)<30 for m in E),sum(math.hypot(v[0],v[1])<800 for v in H)); na=max(sum(D(m,pos)<32 for m in F),sum(1 for b in o['blue'] if b[4]))
    pw=s['pw']=na+1-ne
    back=nav(s,t,pos,BASE,[],'b'); side=1 if int(t/.6)%2 else -1; perp=lambda v:(-v[1]*side,v[0]*side)
    base=pos[0]<105 and pos[1]>172; el=t-s['t00']; sk=o['sk']; r1,r2,r3=sk[0]>20,sk[1]>25,sk[2]>25
    if every(s,'buy',2.5,t): acts+=[(2435,185),(2210,470),(1970,558),(1824,854)]
    if every(s,'buy2',9,t): acts+=[(2435,320)]
    if hp<.45 and t-s.get('ht',-99)<2 and (drop>.05 or hp<.3) and every(s,'heal',5,t): acts+=[HEAL]
    if hp<.6 and not base and every(s,'rec',6,t): acts+=[REC]
    def out(d,a,m):
        if not d: s['st']=[t,pos]
        # 卡墙检测：一直在推摇杆但 1.6 秒没挪动就横移绕开
        if d:
            w=s.setdefault('st',[t,pos])
            if D(pos,w[1])>2.5 or a or m in('wait','heal@base','recall') or d is None: s['st']=[t,pos]
            elif t-w[0]>1.6: s['un']=t+.8; s['us']=-s.get('us',1); s['st']=[t,pos]; s['lift']=t+.06
            if t<s.get('un',0): u=s['us']; d=mix(d,(-d[1]*u,d[0]*u),1.8); m+='~'
        s['ld']=d; s['atk']=a; s['lm']=m.strip('~')
        if t<s.get('lift',0): return None,False,[],'lift'
        return d,a,acts,m
    def ult(v): 
        k=unit(v[0],v[1]/1.3); s['ut']=t; acts.append((*ULT,k[0]*200,k[1]*200))
    # ---- 击杀评估：我打死他要几秒，他们打死我要几秒 ----
    hh2=s.setdefault('h2',[]); hh2.append((t,hp))
    while t-hh2[0][0]>1.6: hh2.pop(0)
    dist=lambda q:rd(q['v'])
    T=next((q for q in TH if q is s.get('lk') and dist(q)<RNG+330),None)
    if not T:
        c=[q for q in TH if dist(q)<RNG+230 and s.get('skip',(None,0))[0] is not q or t>s.get('skip',(None,0))[1] and dist(q)<RNG+230]
        T=min(c,key=lambda q:q['hp']+max(0,dist(q)-RNG)/500+dist(q)/3000,default=None)
    else:                                   # 射程里出现快死的，允许换目标收割
        c=[q for q in TH if dist(q)<RNG and q['hp']<.25 and q['hp']<T['hp']-.15]
        if c: T=min(c,key=lambda q:q['hp'])
    if T is not s.get('lk'): s['lk']=T; s['lkt']=t; s['win']=False; s['wt']=0; s['far']=t
    win=fin=False; ttk=ttd=0
    if T:
        d0=dist(T)
        if tg>=0 and abs(tg-T['hp'])<.22 and s.get('atk'): T['hp']=tg       # 顶部血条更准
        prior=.09+.00012*min(el,700); m=(gr if gr is not None and T['hp']==tg else rate(T['h'])) if t-s['lkt']>1.2 and d0<RNG+40 else None
        re=max(.03,m*.7+prior*.3) if m is not None else prior
        ttk=max(0,T['hp']-(.08 if r2 else 0)-(.2 if r3 and el>200 else 0))/re+max(0,d0-RNG)/130
        nh=max(1,sum(dist(q)<750 for q in TH)); mr=max(rate(hh2) or 0,.05*nh)/(1+.2*na)
        if td<18 and not o['esc'][tq]>=8: mr+=.18
        ttd=hp/mr; w=(ttk<ttd*(.95 if s['win'] else .75) or hp>.5 and hp>T['hp']-.1 and pw>=0 and ttd>8) and hp>.12; s['ct0']=t; s['cth']=T['hp']
        if w!=s['win'] and t-s.get('wt',0)>(.5 if s['win'] else .1): s['win']=w; s['wt']=t
        win=s['win']; fin=win and T['hp']<.4 and hp>.2 and pw>=-1
        if d0<RNG+20: s['far']=t
        elif t-s['far']>5: s['skip']=(T,t+3); s['lk']=None; T=None; win=fin=False   # 追 5 秒还够不着就放弃
    s['pw2']=(round(ttk,1),round(ttd,1),win)
    # ---- 回城 ----
    if (hp<.3 and not(s.get('cp') is not None and ne==0 and hp>.12)) or (hp<.5 and pw<=0 and not win) or (hp<.4 and not H and ne==0 and s.get('cp') is None): s['ret']=True
    if r1 or el<200: s['mt']=t
    dry=t-s.get('mt',t)>14
    if dry and ne==0 and not H and pos[1]<185 and hp<.999+1: s['ret']=s['dry']=True
    if r1: s['dry']=False
    if s.get('ret') and not s.get('dry') and (hp>.92 if base else hp>.75): s['ret']=False
    if t<s.get('noret',0) and hp>.3: s['ret']=False
    if s.get('ret') and not fin:
        if not base or 'bh' not in s or hp>s['bh'][1]+.03: s['bh']=(t,hp)
        if base and s.get('bh',(t,hp))[1]>=hp-.03 and t-s.get('bh',(t,hp))[0]>3 and hp<.9: s['nb']=t+8; s['bh']=(t,hp)     # 泉水里 3 秒不涨血=位置认错了
        if base and t>s.get('nb',0): return out(unit(math.cos(t*4),math.sin(t*4)),False,'heal@base')
        if t-s.get('ht',-99)>1.5 and ne==0 and td>30 and drop<.02 and not M:
            if t-s.get('rc',-99)>9.5: s['rc']=t; acts.append(HOME)
            if not s.get('rs') or t-s.get('rl',0)>5: s['rs']=t
            s['rl']=t
            if t-s['rs']>24 and hp>.3: s['noret']=t+25; s['ret']=False; s['rs']=None      # 回城两三次都没回到泉水，别耗着
            return None,False,[HOME] if HOME in acts else [],'recall'
        s['rc']=-99
        if H and r3 and dh<900 and t-s.get('ut',-9)>1: ult(H[0])
        if H and r2 and dh<450 and every(s,'s2',1,t): acts.append(S2)
        own=min(D(pos,q) for q in((218,190),(165,195),(120,195),(133,142),(116,160)))<11 and len(H)<=1+na
        kill=H and dh<RNG and (H[0][2]<.2 and pw>=0 or own and hp>.15 and (dh>200 or H[0][2]<.35))
        if own and H and r1 and every(s,'s1',.6,t): acts.append(S1)
        return out(mix(back,perp(back),.15),bool(kill),'flee')
    s['rc']=-99
    # ---- 塔 ----
    if drop>.07 and td<24 and not H: s['tp']=t+2.5
    if o['esc'][tq]>=8: s['wv']=t
    cover=t-s.get('wv',-9)<.8 or sum(D(m,TOW[tq])<17+3*min(2,na) for m in F)>=1
    siege=cover and hp>.5 and pw>=0 and t>s.get('tp',0)
    lim=16.5 if siege else 22 if cover and hp>.6 and t>s.get('tp',0) else 27
    if td<lim and not(fin and T['hp']<.25 and hp>.5 and td>11): 
        return out(unit(pos[0]-TOW[tq][0]+back[0]*6,pos[1]-TOW[tq][1]+back[1]*6),bool(H) and dh<RNG,'tower-out')
    tb=min((rd(v) for v in TB),default=9999)
    if not fin and tb<430 and td<42 and lim>17 and (drop>.02 or not cover):
        v=min(TB,key=lambda v:math.hypot(*v)); return out(mix(unit(-v[0],-v[1]),back,.5),bool(H) and dh<RNG,'tower-scr')
    # ---- 打英雄：锁定目标打到底 ----
    def hold(side_v,a,m,*_):    # 站死输出。实测每挪一小步普攻要断约 1 秒，伤害只剩 1/4，所以只在挨重击/被贴脸挨打时才挪
        need=drop>.14 or m=='kite-back' and drop>.04 or m=='fight-away' and drop>.06
        if need and t-s.get('hs',-9)>2.6: s['hs']=t
        return out(side_v if t-s.get('hs',-9)<.4 else None,a,m)
    H2=[v for v in H if math.hypot(v[0],v[1])<900]
    if T:
        v=unit(*T['v']); aw=(-v[0],-v[1]); near=min((dist(q) for q in TH),default=9999); inr=d0<=RNG+30
        if td<60 and aw[0]*back[0]+aw[1]*back[1]<0: q=(-v[1],v[0]); q=q if q[0]*back[0]+q[1]*back[1]>0 else (v[1],-v[0]); aw=mix(q,back,.5)
        good=win or (hp>.45 and pw>=0 and ttk<ttd*1.3)
        if r3 and d0>230 and (T['hp']>.12 or d0>RNG) and t-s.get('ut',-9)>1.2 and (good or hp<.5): ult(T['v'])
        s['as']=s.get('as',t) if inr else t
        if r2 and d0<600 and every(s,'s2',.6,t): acts.append(S2)
        if r1 and inr and t-s['as']>.6 and every(s,'s1',.6,t): acts.append(S1)
        if good and inr and el>420 and every(s,'act',6,t): acts.append((2351,374))          # 逐日之弓主动：加射程（没有这件装备时点的是空处）
        if not good:
            if pw<=-2 or hp<.35: return out(mix(back,perp(back),.12),False,'run')
            return hold(mix(back,aw,.4),inr,'kite-back',.85,.5)            # 边退边打，不是掉头就跑
        if d0>RNG-15:
            if win and (lane(*pos)<13 or na>=1 or T['hp']<.3): return out(v,inr,'chase')
            if inr: return out(None,True,'fight-stand')
            return out(mix(v,back,.2) if pw>=0 and td>30 else mix(perp(v),back,.3),False,'fight-in')
        if near<240 and not fin: return hold(mix(aw,back,.6),True,'fight-away',.8,.4)
        if near<340 or drop>.08: return hold(mix(perp(v),aw,.5),True,'fight-kite')
        return hold(perp(v),True,'fight-stand',1.0,.2)
    if H2 and r3 and 260<dh<900 and hp>.4 and pw>=0 and t-s.get('ut',-9)>1.2: ult(H2[0])
    if t-s.get('ht',-99)>1: s['as']=t
    ownt=min(D(pos,q) for q in((218,190),(165,195),(120,195),(133,142),(116,160)))<13
    if (pw<=-1 and ne>=2 and not(ownt and hp>.5 and ne<=3) or drop>.25) : s['gk']=t+.9
    if t<s.get('gk',0): return out(mix(back,perp(back),.12),False,'back')
    # ---- 远程大招：队友正在交战 ----
    if r3 and hp>.4 and el>150 and t-s.get('ut',-9)>3:
        c=[m for m in E if 24<D(m,pos)<100 and (any(D(m,f)<14 for f in F) or D(m,pos)<48)]
        if c: m=min(c,key=lambda m:D(m,pos)); ult(((m[0]-pos[0])*23,(m[1]-pos[1])*22))
    # ---- 敌人走出屏幕：照小地图追 ----
    if E and not s.get('ret') and pw>=0 and s.get('train')!='camp':
        g=min(E,key=lambda m:D(m,pos)); d=D(g,pos); etd=min((D(TOW[q],g) for q in alive),default=99); fresh=t-s.get('ct0',-99)<6; low=fresh and s.get('cth',1)<.3
        if t-s.get('hk',-99)>8 and s.get('h1',0)>0 and t-s['h1']>7: s['hk']=t; s['h1']=0           # 一次最多追 7 秒，追不上歇 8 秒
        if d<(40 if fresh else 30) and hp>(.4 if low else .5 if fresh else .7) and etd>(20 if low else 27) and sum(D(m,g)<22 for m in E)<=1+sum(D(m,g)<26 for m in F) and t-s.get('hk',-99)>8:
            if not s.get('h1') or t-s.get('hl',0)>2: s['h1']=t
            s['hl']=t; v=((g[0]-pos[0])*23,(g[1]-pos[1])*22)
            return out(unit(*v) if d<22 or lane(*pos)>9 else nav(s,t,pos,g,alive,'h'),rd(v)<RNG+60,'hunt')
    # ---- 推塔 / 清兵 ----
    if TB and siege and (not M or el>330 and len(M)<=2):
        v=TB[0]; d=rd(v); u=unit(*v)
        if r1 and every(s,'s1',1,t): acts.append(S1)
        return out(mix(u,perp(u),.4) if d>RNG-30 else None,d<RNG+30,'siege')
    group=el>330 or 0 in dead
    if s.get('train')=='duel' and E and not H2:
        g=min(E,key=lambda m:D(m,pos)); return out(nav(s,t,pos,g,alive,'d') if lane(*pos)<9 or D(g,pos)>20 else unit(g[0]-pos[0],g[1]-pos[1]),False,'go-duel')
    # ---- 打野怪：站在它的活动范围里打到死 ----
    bl=s.setdefault('bl',{}); cp=s.get('cp')
    wp=lambda q:(pos[0]+q['v'][0]/23,pos[1]+q['v'][1]/22)
    if gh: s['cg']=t; s['lg']=gh[-1][1]
    if cp is not None and (gh or TC and t-max(s.get('cg',0),s['ct'])<(1 if s.get('lg',1)<.1 and s.get('cg',0)>s['ct'] else 5)): s['cs']=t      # 还看得见野怪血条但没锁到：先靠近重新锁定，5 秒不行才算完
    if cp is not None and (t-s.get('cs',t)>.6 or t<bl.get(cp,0)): s.setdefault('clog',[]).append(('打完',cp,round(t-s['ct'],1),round(s['ch'],2))); bl[cp]=t+60; cp=s['cp']=None
    if cp is None and TC and s.get('train')!='duel' and (s.get('train') or el>150) and hp>.5 and not H2 and pw>=1 and (not M or not mins):
        q=min(TC,key=dist); k=min(range(len(CAMP)),key=lambda i:D(CAMP[i],wp(q)))
        if t>bl.get(k,0) and dist(q)<720: cp=s['cp']=k; s['cn']=1; s.setdefault('clog',[]).append(('开打',k,round(sum(x['hp'] for x in TC),2),len(TC))); s['ct']=t; s['cd']=t; s['ch']=9
    if cp is not None:
        q=min(TC,key=lambda q:q['hp']+dist(q)/600,default=None); d=dist(q) if q else 0; cur=tg if tg>=0 else q['hp'] if q else 9
        if cur<s['ch']-.015 or cur>s['ch']+.12 and cur<2: s['ch']=cur; s['cd']=t                       # 在掉血，或换到同营地下一只
        me=rate(hh2) or 0; left=(cur/max(gr or .05,.02)); lose=hp<.35 and hp/max(me,.01)<left*1.1
        if t-s['cd']>6 or t-s['ct']>45 or lose or hp<.12: s.setdefault('clog',[]).append(('放弃',cp,round(t-s['ct'],1),round(cur,2),'血',round(hp,2))); bl[cp]=t+45; s['cp']=None
        else:
            if r1 and cur>.15 and every(s,'s1',8,t): acts.append(S1)
            if r2 and d<RNG+60 and cur>.2 and every(s,'s2',8,t): acts.append(S2)
            # 必须站在野怪活动圈里（半径约 9 格），站圈外它会回血
            c=CAMP[cp]; dc=D(pos,c)
            if s.get('cw',(None,))[0]!=cp: s['cw']=[cp,dc,t,False]            # 营地, 最近距离, 上次靠近时间, 是否已走不动
            w=s['cw']
            if dc<w[1]-.8: w[1]=dc; w[2]=t
            if t-w[2]>1.6: w[3]=True
            up=len(gh)>20 and gh[-1][1]>min(x[1] for x in gh)+.03
            if up and w[3] and t-w[2]>5: w[1]=dc; w[2]=t; w[3]=False          # 回血了，再往里挤一次
            if dc>7.5 and not w[3]: return out(unit(c[0]-pos[0],c[1]-pos[1]),False,'camp-in')
            if not gh and q and t-max(s.get('cg',0),s['ct'])>.8 and d>120: return out(unit(*q['v']),True,'jungle-in')
            return out(unit(*q['v']) if q and d>RNG-10 and not hitting else None,True,'jungle')
    if M and s.get('atk') and s.get('lm') in('farm','siege','farm-in'):       # 站着打，但最近的血条 3 秒既不动也不掉：没打中 / 认错了（目标掉血可能是小兵打的）
        q=min(M,key=lambda v:rd(v)+80*v[2]); fm=s.get('fm')
        if not fm or math.hypot(q[0]-fm[0],q[1]-fm[1])>30 or abs(q[2]-fm[2])>.05 or t-fm[4]>1:
            if fm and abs(q[2]-fm[2])>.05: s['fc']=0
            fm=s['fm']=[q[0],q[1],q[2],t,t]
        fm[4]=t
        if t-fm[3]>3: s['fi']=t+.7; s['fc']=s.get('fc',0)+1; s['fm']=None
        if s.get('fc',0)>=3: s['nm']=t+6; s['fc']=0
    near_t=any(rd(v)<RNG+40 for v in M) and t>=s.get('nm',0) or any(rd(v)<RNG+90 for v in TB)
    if near_t and t>=s.get('fi',0) and hitting and s.get('lm') in('farm','siege','farm-in') and not H2: return out(None,True,s['lm'])          # 还在打的小兵/塔，打完再走
    if s.get('train')=='camp':       # 训练开关：挨个去打自己半区的野怪
        k=min((i for i in range(len(CAMP)) if t>bl.get(i,0) and CAMP[i][0]-CAMP[i][1]<45),key=lambda i:D(CAMP[i],pos),default=None)
        if k is not None:
            g=CAMP[k]; s['goal']=g; d=D(g,pos)
            if s.get('gk0')!=k: s['gk0']=k; s['g0t']=t
            if s.get('gn',(9,))[0]!=k: s['gn']=[k,d,t]
            if d<s['gn'][1]-.8: s['gn'][1]=d; s['gn'][2]=t
            if d<7.5 or d<18.5 and t-s['gn'][2]>1.6 or s.get('op') and d<19.5:                      # 满血野怪没有血条：先站定开火，血条出来就转入锁定
                s['op']=s.get('op') or t
                if t-s['op']<3.5: return out(None,True,'open-camp')
                bl[k]=t+30; s['op']=None; s.setdefault('clog',[]).append(('没打到',k,pos)); return out(None,False,'open-camp')
            s['op']=None
            if t-s['g0t']>16: bl[k]=t+30; s.setdefault('clog',[]).append(('走不到',k,pos))
            f=unit(g[0]-pos[0],g[1]-pos[1]) if d<34 else nav(s,t,pos,g,alive,'c')
            return out(f,False,'go-camp')
    if gh or s.get('lm') not in('farm','farm-in') or not s.get('atk'): s['ng']=t       # 清兵时一直没锁到目标=认错了，4 秒内不理
    if t-s.get('ng',t)>1.6: s['nm']=t+4; s['ng']=t
    if M and t>=s.get('nm',0):
        m=min(M,key=lambda v:rd(v)+80*v[2]); d=rd(m); u=unit(*m[:2])
        if d<RNG+150 or not group:
            if r2 and len(M)>=(4 if group else 3) and el>60 and every(s,'s2',20 if group else 10,t): acts.append(S2)
            if r1 and len(M)>=5 and every(s,'s1',22,t): acts.append(S1)
            if idle or t<s.get('fi',0): return out(u,True,'farm-in')
            if d<RNG-10: return hold(mix(perp(u),back,.3),True,'farm',1.1,.2)
            return out(mix(u,perp(u),.15),d<RNG+30,'farm')
    # ---- 跑图目标 ----
    if every(s,'gt',.7,t) or 'goal' not in s:
        best=None
        if group and F:
            for f in F:
                a=sum(D(f,q)<34 for q in F); e=sum(D(f,q)<34 for q in E); sc=a+1.1*min(e,2)-max(0,e-a-1)*1.5-D(f,pos)/70+(.7 if s.get('gf') and D(f,s['gf'])<16 else 0)
                if any(D(f,TOW[q])<12 for q in alive) and not e: sc-=.3
                if not best or sc>best[0]: best=(sc,f,a,e)
        if best and (best[3]>=1 and D(best[1],pos)<140 or best[2]>=3 and D(best[1],pos)>16):
            f=best[1]; s['gf']=f; k=unit(BASE[0]-f[0],BASE[1]-f[1]); w=9 if best[3] else 3
            s['goal']=(round(f[0]+k[0]*w),round(f[1]+k[1]*w)); s['gm']='team'
        else:
            ln=BOT if not group else (min((BOT,MID,TOP),key=lambda L:min(D(pos,NET_L) for NET_L in L)) if (M or mins) and td<60 else MID); s['goal']=(252,20); s['gm']='push'
            nx=[q for q in ((0,1,2,3) if ln is BOT else (4,5,6,3) if ln is MID else (7,8,9,3)) if q in alive]; s['goal']=TOW[nx[0]]; s['gf']=None
    goal=s['goal']
    if s['gm']=='push':
        ok=cover or mins or na>=1 and group
        line=(el<330 and not mins and not M and pos[0]-pos[1]>50) or td<(20 if cover else 33) or (not ok and pos[0]-pos[1]>88)       # 没掩护不过河
        if line: return out(mix(unit(math.cos(t*3),math.sin(t*3)),back,.4 if td>30 else 2),td<24,'wait')
    elif D(pos,goal)<7: return out(unit(math.cos(t*3),math.sin(t*3)),False,'wait')
    f=nav(s,t,pos,goal,alive,'g')
    return out(mix(f,perp(f),.1),False,s['gm'])
