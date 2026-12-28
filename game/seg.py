import json,collections,sys
R=[json.loads(l) for l in open(sys.argv[1] if len(sys.argv)>1 else 'rec.jsonl')]
seg=[];cur=None
for r in R:
    a=bool(r[5])
    if cur and cur[0]==a and r[0]-cur[2]<.5: cur[2]=r[0]; cur[3].append(r[1])
    else:
        cur=[a,r[0],r[0],[r[1]]]; seg.append(cur)
A=sorted(s[2]-s[1] for s in seg if s[0]); n=len(A)
if not n: print('没有攻击'); raise SystemExit
print('攻击段数',n,'中位时长',round(A[n//2],2),'不足1秒的占',f'{100*sum(x<1 for x in A)/n:.0f}%','超过4秒的段',sum(x>4 for x in A))
C=collections.Counter()
for x,y in zip(seg,seg[1:]):
    if x[0]: C[(x[3][-1],'->',y[3][0])]+=1
print('停手原因',C.most_common(14))
# 英雄残血却停手
k=0;ex=[]
for a,b in zip(R,R[1:]):
    if a[5] and a[8] and min(v[1] for v in a[8])<.35 and not b[5]: k+=1; ex.append((a[0],a[1],b[1],a[2],a[8][:2],b[8][:2]))
print('敌人血量<35%时停手',k); [print(e) for e in ex[:16]]
