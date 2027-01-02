"""GB and GBA: checks that no control overlaps another. It translates the Kotlin layout on the fly, so keep that code simple."""
import pathlib
CONSOLE=pathlib.Path(__file__).resolve().parents[3]/"lemuroid-app/src/main/java/com/swordfish/lemuroid/app/mobile/feature/game/console"
import re,math
src=open(CONSOLE/'ConsoleLayout.kt').read()
class S:
    def __init__(s,w,h): s.width,s.height=w,h
class Rc:
    def __init__(s,l,t,r,b): s.left,s.top,s.right,s.bottom=l,t,r,b
    width=property(lambda s:s.right-s.left)
rnd=lambda x:math.floor(x+.5)
def run(kindname,scr,sh,name,w,h,**cut):
    i=src.index(f'private fun {name}('); i=src.index('{\n',i); j=src.index('\n        }\n',i); b=src[i+2:j]
    b=re.sub(r'(\d)f\b',r'\1',b); b=b.replace('val (w, h) = window','').replace('kind.screens.first()','scr').replace('ConsolePosture.','')
    b=re.sub(r'if \((.*?)\) (.*?) else (.*)',r'(\2 if \1 else \3)',b)
    b=re.sub(r'\.takeIf \{ kind.hasShoulders \}',' if kind.hasShoulders else None',b); b=b.replace('return ConsoleLayout(','out=dict(').replace('val ','').replace('emptyList()','[]').replace('null','None').replace('listOf(','L_(')
    b='\n'.join(l.strip() if not l.startswith(' '*16) else l for l in b.split('\n'))
    def gs(s,a,c):
        e=min(a/s.width,c/s.height); e=math.floor(e) if e>=1 else e; return S(s.width*e,s.height*e)
    c=lambda x,y,a,d:Rc(x-a/2,y-d/2,x+a/2,y+d/2)
    k=type('K',(),dict(hasShoulders=sh)); env=dict(w=w,h=h,window=S(w,h),kind=k,scr=scr,gameSize=gs,rect=lambda l,t,s:Rc(l,t,l+s.width,t+s.height),Rect=Rc,centered=c,square=lambda x,y,s:c(x,y,s,s),round=rnd,max=max,min=min,L_=lambda*a:list(a),COVER=0,OPEN=0,CLAMSHELL=0,CLASSIC=0,**cut)
    exec(b,env); o=env['out']; B=[(n,o[n]) for n in 'lens dpad face left right select start menu rewind fast'.split() if o[n]]
    ov=lambda p,q:p.left<q.right-1 and q.left<p.right-1 and p.top<q.bottom-1 and q.top<p.bottom-1
    print(kindname,name,'x%g'%(o['game'].width/scr.width),[f'{a}x{d}' for i,(a,p) in enumerate(B) for d,q in B[i+1:] if ov(p,q)]+[a for a,p in B if a!='lens' and (p.left<0 or p.right>w or p.bottom>h)] or 'ok')
for n,s,sh in(('GB',S(160,144),False),('GBA',S(240,160),True)):
    run(n,s,sh,'cover',968,2376,cutoutTop=90); run(n,s,sh,'open',1856,2160,cutoutTop=90); run(n,s,sh,'clamshell',2160,1856,cutoutTop=0); run(n,s,sh,'classic',2376,968,cutoutLeft=90,cutoutRight=0)
