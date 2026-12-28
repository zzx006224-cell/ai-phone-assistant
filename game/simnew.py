import policy as policy
import random,collections,time,json
random.seed(1); C=collections.Counter(); still=collections.Counter(); n=0; tm=[]
R=random.randint
for g in range(30):
    s={}; hp=1; x,y=80,195; t=1000.*g
    for k in range(1500):
        t+=.033; hp=max(.02,min(1,hp+random.uniform(-.02,.019)))
        if k%150==0: x,y=random.choice(policy.NET)
        on=(k//120)%2
        red=[(R(290,1150),R(20,470),R(14,107),R(3,8),R(0,1)) for _ in range(R(0,4))] if on else []
        pt=lambda:(max(70,min(268,x+R(-60,60))),max(15,min(205,y+R(-60,60))),20)
        o=dict(t=t,t0=0,hp=hp if k%700>25 else 0,pos=(x,y),n=100,tw=[50 if k<900 else 0]*3+[50]*7,esc=[R(0,12)]*10,red=red,blue=[],green=[(500,300,30,3,0)]*on,mm=[pt() for _ in range(R(0,3))],mb=[pt() for _ in range(R(0,4))],sk=[R(0,50)]*3,lag=20,tgt=R(-30,100)/100)
        a=time.perf_counter(); d,atk,acts,m=policy.step(o,s); tm.append(time.perf_counter()-a); n+=1; C[m.strip('~')]+=1
        if d is None: still[m]+=1
        else: assert .9<(d[0]**2+d[1]**2)**.5<1.1,(d,m)
        for q in acts: assert all(-250<v<2800 for v in q),q
tm.sort(); print('steps',n,C.most_common()); print('still only in',dict(still),'step ms p50 %.2f p99 %.2f'%(tm[n//2]*1e3,tm[n*99//100]*1e3))
B=dict(t0=0,n=100,tw=[50]*10,esc=[0]*10,blue=[],green=[],mm=[],mb=[],sk=[40,50,58],lag=1,red=[])
def go(**k):
    s={'pos':k['pos'],'t00':-500,**k.pop('s',{})}
    for i in range(40): r=policy.step({**B,**k,'t':10+i*.03},s)
    return r
hero=lambda d,w=100:(651+d,230,w,7,1)

def run(f,sec=4,**k):          # 连续场景：f(i,t) 给出每帧的 red/hp，统计攻击是否中断
    s={'pos':k['pos'],'t00':-500}; R=[]
    for i in range(int(sec*60)):
        t=10+i/60; R.append((t,)+policy.step({**B,**k,'t':t,**f(i,t-10)},s))
    return R
def rep(n,R,skip=.5):
    a=[r[2] for r in R if r[0]>10+skip]; m=collections.Counter(r[4].strip('~') for r in R); print(n,'持续攻击 %.0f%%'%(100*sum(a)/len(a)),m.most_common(4)); return sum(a)/len(a),m
flick=lambda i:random.random()<.35 or 100<i%150<130          # 三成随机丢帧，外加每 2.5 秒整段丢 0.5 秒
P=(160,115)
a,m=rep('射程内打英雄(血条常被挡)',run(lambda i,t:dict(hp=1-.02*t,red=[] if flick(i) else [hero(400,100-18*t)]),pos=P)); assert a>.93
a,m=rep('残血逃跑要追',run(lambda i,t:dict(hp=.8,red=[hero(480+15*t,30)],mm=[(P[0]+(480+15*t)/23,P[1],20)]),pos=P)); assert m['chase']>150
R=run(lambda i,t:dict(hp=.8,sk=[36,56,59],red=[hero(480,14)]),pos=P); a,m=rep('假残血条不追不放大',R); assert m['chase']==0 and not any(q[:2]==policy.ULT for r in R for q in r[3])
a,m=rep('我残血但能先杀',run(lambda i,t:dict(hp=.28,red=[hero(400,12)],mm=[(P[0]+400/23,P[1],20)]),2,pos=P)); assert a>.9
a,m=rep('我残血打不过要走',run(lambda i,t:dict(hp=max(.2,.45-.12*t),red=[hero(300,107),hero(350,107)]),pos=P)); assert m['flee']+m['run']>150
a,m=rep('一打三不恋战',run(lambda i,t:dict(hp=max(.3,.8-.15*t),red=[hero(300),hero(360),hero(-300)]),pos=P)); assert m['fight-stand']<60
# 野怪：在 (145,160) 营地旁，血条会闪断；要一直打到血条消失
Q=(135,157); mon=lambda w:(705-30+int((145-135)*23),int(275+(160-157)*22/1.3),max(9,int(w)),6,0)
def camp(name,wall):          # 闭环：角色会按指令走（约 7 格/秒）；站在圈外(>9 格)打，野怪会回血
    s={'pos':Q,'t00':-500}; p=list(Q); h=1.; R=[]; C0=policy.CAMP[4]
    for i in range(60*22):
        t=10+i/60; x=(C0[0]-p[0])*23; y=(C0[1]-p[1])*22
        see=h>0 and abs(x)<620 and abs(y)<260
        r=policy.step({**B,'hp':1,'pos':(round(p[0]),round(p[1])),'t':t,'tgt':h if h>0 and R and R[-1][2] else -.01,
            'red':[(int(705-30+x),int(275+y/1.3),max(9,int(88*h)),6,0)] if see and not flick(i) else []},s); R.append((t,)+r)
        if r[0] and not(wall and policy.D(p,C0)<12): p[0]+=r[0][0]*7/60; p[1]+=r[0][1]*7/60
        if r[1] and h>0: h=h-.12/60 if policy.D(p,C0)<9 or wall else min(1,h+.05/60)
        if h<=0: break
    if not any(r[2] for r in R): print([(round(r[0]-10,2),r[4],r[1]) for r in R[::20]][:20],p,s.get('clog'))
    k=next(n for n,r in enumerate(R) if r[2]); a=sum(r[2] for r in R[k:])/len(R[k:])
    mv=sum(1 for r in R[k:] if r[1] is not None)/len(R[k:])
    print(name,'开打前走位 %.1fs 之后攻击 %.0f%% 移动 %.0f%% 剩血 %.2f 用时 %.1fs 离营地 %.1f'%(k/60,a*100,mv*100,h,len(R)/60,policy.D(p,C0)))
    assert h<=0 and a>.93 and mv<.1 and k<60*3.5,name
for v,w in(((443,0),451),((0,-240*1.3),445),((0,400*1.3),450)): assert abs(policy.rd(v)-w)<20,(v,policy.rd(v))
R=run(lambda i,t:dict(hp=1,tgt=1,red=[(651+300,240,30,4,0)]),pos=(150,125)); a,m=rep('打不动就往前压',R); assert m['farm-in']>40
R=run(lambda i,t:dict(hp=1,sk=[36,56,59],red=[(992,32,12,4,1)],mm=[(163,115,20)]),pos=(150,125)); a,m=rep('比分牌数字不是敌人',R); assert not any(q[:2]==policy.ULT for r in R if r[4][:5]=='fight' for q in r[3]) and not any(k.startswith('fight') or k=='chase' for k in m)
def leave(name,g,**k):      # 先对打 2 秒，然后敌人从上方走出屏幕，只剩小地图图标
    R=run(lambda i,t:dict(hp=.86,red=[hero(330,82)] if t<2 else [],mm=[(k['pos'][0]+14,k['pos'][1],20)] if t<2 else g),7,**k); return rep(name,[r for r in R if r[0]>13],0)[1]
m=leave('出屏继续追',[(150,95,20)],pos=(148,119)); assert m['hunt']>180
m=leave('躲进塔下不追',[(192,84,20)],pos=(170,107)); assert m['hunt']==0
m=leave('有帮手不追',[(150,95,20),(155,92,20),(146,90,20)],pos=(148,119)); assert m['hunt']==0
R=run(lambda i,t:dict(hp=1-.02*t,red=[] if flick(i) else [hero(320,100-10*t)]),6,pos=P); mv=sum(r[1] is not None for r in R[30:])/len(R[30:]); print('对打时移动帧占 %.0f%%'%(mv*100)); assert mv<.05
R=run(lambda i,t:dict(hp=1-.16*int(t/1.5),red=[hero(320,100-10*t)]),4,pos=P); mv=sum(r[1] is not None for r in R[30:] if r[4][:5]=='fight')/len(R[30:]); print('连吃重击时移动帧占 %.0f%%'%(mv*100)); assert .03<mv<.35
R=run(lambda i,t:dict(hp=1,tgt=-.01,red=[(651+300,240,30,4,0)]),8,pos=(150,125)); a,m=rep('假小兵不空射',R); assert a<.4
R=run(lambda i,t:dict(hp=.8,tgt=max(.1,.6-.12*t),red=[hero(330-20*t,107*max(.1,.6-.12*t))]),4,pos=P); a,m=rep('残血且图标被盖住也继续打',R); assert a>.93
R=run(lambda i,t:dict(hp=1,tgt=max(.1,.9-.05*t),red=[(651+300,240,30,4,0)]),14,pos=(150,125)); a,m=rep('血条不动=没打中，会挪位再放弃',R); assert m['farm-in']>60 and m['push']+m['wait']>60
camp('打野怪到死',False); camp('打野怪(被墙挡住)',True)
a,m=rep('清兵',run(lambda i,t:dict(hp=1,tgt=max(.05,1-(t%2)/2),red=[] if flick(i) else [(651+350,240,30,4,0)]),pos=(150,125))); assert a>.93
r=go(hp=1,pos=(263,165)); print('塔下无掩护',r); assert r[3].startswith('tower-out') and r[0][1]>0
r=go(hp=1,pos=(220,191),mb=[(150,120,20),(160,112,20)],mm=[(170,105,20)],s={'dead':{0}}); print('跟团',r); assert r[3]=='team'
