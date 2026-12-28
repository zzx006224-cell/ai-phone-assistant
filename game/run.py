import subprocess,threading,time,os,sys,traceback,json
import policy
H=os.path.dirname(os.path.abspath(__file__)); STOP=os.path.join(H,'stop')
if os.path.exists(STOP): os.remove(STOP)
LIM=float(sys.argv[1]) if len(sys.argv)>1 else sys.exit("用法：python run.py 秒数 [dry]，dry 只看不操作"); DRY='dry' in sys.argv; RESUME='resume' in sys.argv
W=os.name=="nt"; X="adb.exe" if W else "adb"; R=os.path.dirname(H); PH=os.environ.get("PHONE")
ADB=next((f for f in [os.environ.get("ADB",""),*(os.path.join(d,"platform-tools",X) for d in (os.environ.get("ANDROID_HOME",""),os.path.join(os.environ.get("LOCALAPPDATA",""),"Android","Sdk"),os.path.join(R,".runtime")) if d)] if f and os.path.isfile(f)),"adb")      # 和手机助手用同一个 adb
D=[ADB,*(["-s",PH] if PH else [])]
subprocess.run([*D,"push",os.path.join(H,"agent.zip"),"/data/local/tmp/hokagent.zip"],check=True,stdout=subprocess.DEVNULL)
if not (os.environ.get("ANY_SCREEN") or DRY) and "2800" not in subprocess.run([*D,"shell","wm size"],capture_output=True,text=True).stdout: sys.exit("按键位置是按 1260x2800 屏幕写的，这台手机不一样，直接运行会点错。改好 policy.py 和 run.py 里的坐标后，设 ANY_SCREEN=1 再运行")
A=[*D,"shell","CLASSPATH=/data/local/tmp/hokagent.zip app_process / Agent"]
p=subprocess.Popen(A,stdin=subprocess.PIPE,stdout=subprocess.PIPE,bufsize=0); rf=p.stdout; last=[None]; ev=threading.Event()
def rd():
    b=b''
    while True:
        c=os.read(rf.fileno(),65536)
        if not c: break
        b+=c; *L,b=b.split(b'\n')
        for l in L:
            l=l.decode('utf8','ignore').strip()
            if l.startswith('F '): last[0]=l; ev.set()      # 只留最新一帧，旧帧直接丢掉
            elif l: print(l[:200],flush=True)
    ev.set()
threading.Thread(target=rd,daemon=True).start()
def w(L): p.stdin.write(('\n'.join(L)+'\n').encode())
def parse(l):
    a=l[2:].split('|'); n=list(map(int,a[0].split())); m=list(map(int,a[4].split())); t=list(map(int,a[5].split()))
    g=lambda s:[tuple(map(int,q.split(','))) for q in s.split()]
    return dict(t=time.time(),t0=n[0],hp=n[1]/107,sk=n[2:5],pos=(m[0],m[1]),n=m[2],tw=t[::2],esc=t[1::2],red=g(a[1]),blue=g(a[2]),green=g(a[3]),mm=g(a[6]),mb=g(a[7]),lag=int(a[8]),tgt=int(a[9])/100)
s={'t00':time.time()-(400 if 'late' in sys.argv else 0)}; s.update(train=next((k for k in('camp','duel') if k in sys.argv),None)); T=time.time(); lp=lr=0; cnt=0; lags=[]; z=None; lm=''; mv=tot=at=0; tl=T; prev=None; rec=open('rec.jsonl','w',encoding='utf-8'); ck=0
if RESUME: time.sleep(1); w(['T 2394 74']); time.sleep(.4)
while time.time()-T<LIM and not os.path.exists(STOP) and p.poll() is None:
    if not ev.wait(.3):
        if not DRY: w(['N'])
        continue
    ev.clear(); l=last[0]; now=time.time()
    try:
        o=parse(l); d,atk,acts,msg=policy.step(o,s)
    except Exception: traceback.print_exc(); sys.stderr.flush(); time.sleep(.1); continue
    if d: d=prev=policy.smooth(prev,d,now-tl)
    if not DRY:
        C=[f"J {290+190*d[0]:.0f} {1015+190*d[1]:.0f}" if d else "U",f"A {int(atk)}"]
        C+=[('C ' if len(x)>2 else 'T ')+' '.join(f'{v:.0f}' for v in x) for x in acts]+[f"E {o['t0']}"]; w(C)
    if 'shot' in sys.argv and (msg in('jungle','chase','jungle-in') or msg.startswith(('fight','farm'))) and now-s.get('sh',0)>2: s['sh']=now; w(['S'])
    cnt+=1; lags.append(o['lag']); dt=now-tl; tl=now
    if msg!='dead': tot+=dt; mv+=dt if d else 0; at+=dt if atk else 0
    z=(z or now) if msg=='dead' else None
    if z and now-z>75: print('END'); break
    if now-lr>.1: lr=now; rec.write(json.dumps([round(now-T,2),msg,o['hp'],s.get('pos'),d and [round(v,2) for v in d],atk,acts,o['sk'],s.get('hv'),o['mm'],o['mb'],s.get('goal'),o['red'],o['tgt']])+'\n')
    if now-lp>1 or (msg!=lm and msg in('dead','recall')):
        P=s.get('pos',(0,0)); print(f"{now-T:.0f}s fps{cnt/max(.01,now-T):.0f} lag{sorted(lags[-30:])[len(lags[-30:])//2]}ms hp{o['hp']:.2f} pos({P[0]}, {P[1]}) sk{o['sk']} H{s.get('hv')} pw{s.get('pw')} tw{o['tw']} dead{sorted(s.get('dead',[]))} mm{[q[:2] for q in o['mm']]} mb{[q[:2] for q in o['mb']]} goal{s.get('goal')} {msg} 目标{o['tgt']:.2f} {s.get('pw2')} hero{[q for q in o['red'] if q[4]]}",flush=True)
        lp=now; rec.flush()
        while s.get('clog'): print('  ***',s['clog'].pop(0),flush=True)
    lm=msg
print('  ***',s.get('clog'))
try: w(['A 0','U','Q'])
except Exception: pass
time.sleep(.8); p.terminate(); L=sorted(lags) or [0]
print(f'lag p50 {L[len(L)//2]} p95 {L[len(L)*95//100]} max {L[-1]}'); print(f'exit frames{cnt} fps{cnt/(time.time()-T):.0f} moving{100*mv/max(tot,.01):.0f}% attack{100*at/max(tot,.01):.0f}%',flush=True)
