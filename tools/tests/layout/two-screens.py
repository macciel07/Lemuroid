"""DS and 3DS: checks that no control overlaps another and draws every posture in /tmp/dual.png (pip install cairosvg). It translates the Kotlin layout on the fly, so keep that code simple."""
import pathlib
CONSOLE=pathlib.Path(__file__).resolve().parents[3]/"lemuroid-app/src/main/java/com/swordfish/lemuroid/app/mobile/feature/game/console"
import re,math,sys
src=open(CONSOLE/'TwoScreenLayouts.kt').read()
class Size:
    def __init__(s,w,h): s.width,s.height=w,h
class Rect:
    def __init__(s,l,t,r=None,b=None):
        if isinstance(l,tuple): s.left,s.top=l; s.right=s.left+t.width; s.bottom=s.top+t.height
        else: s.left,s.top,s.right,s.bottom=l,t,r,b
    width=property(lambda s:s.right-s.left); height=property(lambda s:s.bottom-s.top)
class L(dict):
    def copy(s,**k): return L({**s,**k})
def conv(body):
    body=re.sub(r'//.*','',body); body=re.sub(r'(\d)f\b',r'\1',body); body=body.replace('Offset(','(').replace('val ','')
    body=re.sub(r'\.copy\(','.copy(',body); body=body.replace('ConsolePosture.','P.').replace('false','False').replace('true','True').replace('listOf(','L_(')
    body=body.replace('} else {','\x00ELSE').replace('return if (kind.hasStick) {','\x00IF')
    out=[];buf='';dep=0;ind=1
    for ln in body.split('\n'):
        t=ln.strip()
        if not t: continue
        if t.startswith('\x00IF'): out.append(' if kind.hasStick:'); ind=2; continue
        if t.startswith('\x00ELSE'): out.append(' else:'); continue
        if t=='}': continue
        buf+=' '+t; dep=buf.count('(')-buf.count(')')
        if dep==0 and not buf.rstrip().endswith('='):
            b=buf.strip()
            if ind==2 or b.startswith(('common.copy','base(')): b='return '+b.removeprefix('return ')
            out.append(' '*ind+b); buf=''
    return re.sub(r'if \((kind\.hasStick)\) (.*?) else (.*)',r'(\2 if \1 else \3)','\n'.join(out))
def fn(name):
    i=src.index('fun '+name+'('); a=src.index('{\n',i); d=0
    for j in range(a,len(src)):
        d+= {'{':1,'}':-1}.get(src[j],0)
        if d==0: break
    return conv(src[a+2:j])
class K:0
def make(kind,w,h):
    k=K(); k.hasStick=kind=='3DS'; whole=kind=='DS'; top=Size(256,192) if whole else Size(400,240); bottom=Size(256,192) if whole else Size(320,240)
    rnd=lambda x:math.floor(x+.5)
    def fit(s,aw,ah,wholePixels=whole):
        e=max(min(aw/s.width,ah/s.height),.1); e=math.floor(e) if wholePixels and e>=1 else e; make.scale.append(round(e,2)); return Size(rnd(s.width*e),rnd(s.height*e))
    def centered(x,y,a,b): return Rect(x-a/2,y-b/2,x+a/2,y+b/2)
    env=dict(w=w,h=h,top=top,bottom=bottom,kind=k,fit=fit,placed=lambda cx,y,s:Rect((rnd(cx-s.width/2),rnd(y)),s),centered=centered,square=lambda x,y,s:centered(x,y,s,s),round=rnd,max=max,min=min,Size=Size,Rect=Rect,L_=lambda *a:list(a),base=lambda p,u,f,s,l:L(u=u,game=f,second=s,lens=l),P=type('P',(),dict(COVER=0,OPEN=0,CLAMSHELL=0,CLASSIC=0)))
    return env
make.scale=[]
def run(kind,name,w,h,args=''):
    env=make(kind,w,h); code=f'def f({args.split("=")[0] if args else ""}):\n'+fn(('openWithStick' if kind=='3DS' else 'openWithoutStick') if name=='open' else name)
    if name=='classic': code='def f(cutoutLeft,cutoutRight):\n'+fn(name); 
    exec(code,env); make.scale.clear()
    r=env['f'](90,0) if name=='classic' else env['f'](90) if name=='cover' else env['f'](0) if name=='clamshell' else env['f']()
    keys=[k for k in r if k not in('u','game','second','lens','secondLens','speakers','hingeY','unit')]
    B=[(k,r[k]) for k in keys]; blk=[('jogo1',r['game']),('jogo2',r['second'])]+[(n,r[n]) for n in('lens','secondLens') if n in r]
    ov=lambda p,q:p.left<q.right-1 and q.left<p.right-1 and p.top<q.bottom-1 and q.top<p.bottom-1
    msg=[f'{a}x{b}' for i,(a,p) in enumerate(B) for b,q in B[i+1:]+blk if ov(p,q)]+[f'{a} FORA' for a,p in B if p.left<0 or p.top<0 or p.right>w or p.bottom>h]
    u=r['u']; near=lambda p,q:max(max(p.left,q.left)-min(p.right,q.right),max(p.top,q.top)-min(p.bottom,q.bottom))/u
    msg+=[f'{a}~{b} {near(p,q):.1f}u' for i,(a,p) in enumerate(B) for b,q in B[i+1:] if near(p,q)<3]
    print(kind,name,'escalas',make.scale,'PROBLEMAS' if msg else 'ok',msg)
    return r
def draw(r,w,h,ox,oy,c):
    u=r['u'];x=[f'<svg x="{ox}" y="{oy}" width="{w}" height="{h}" viewBox="0 0 {w} {h}"><rect width="{w}" height="{h}" fill="{c}"/>']
    R=lambda q,rx,f:x.append(f'<rect x="{q.left}" y="{q.top}" width="{q.width}" height="{q.height}" rx="{rx}" fill="{f}"/>')
    if 'hingeY' in r: x.append(f'<rect y="{r["hingeY"]-3*u}" width="{w}" height="{6*u}" fill="#333a"/>')
    for n in('lens','secondLens'):
        if n in r: R(r[n],24*u,'#14121C')
    R(r['game'],0,'#9ad7b2');R(r['second'],0,'#b9c8f0')
    for s in r.get('speakers',[]): R(s,8*u,'#0003')
    C=lambda q,f,k=1:x.append(f'<circle cx="{(q.left+q.right)/2}" cy="{(q.top+q.bottom)/2}" r="{q.width/2*k}" fill="{f}"/>')
    d=r['dpad'];a=d.width*.33;C(d,'#0003');cx,cy=(d.left+d.right)/2,(d.top+d.bottom)/2
    x.append(f'<rect x="{d.left+6*u}" y="{cy-a/2}" width="{d.width-12*u}" height="{a}" rx="{8*u}" fill="#eee"/><rect x="{cx-a/2}" y="{d.top+6*u}" width="{a}" height="{d.width-12*u}" rx="{8*u}" fill="#eee"/>')
    d=r['face'];C(d,'#0003');cx,cy=(d.left+d.right)/2,(d.top+d.bottom)/2;s=.4142*d.width;rr=(d.width-s)/2
    for dx,dy,t in((1,0,'A'),(0,1,'B'),(-1,0,'Y'),(0,-1,'X')): x.append(f'<circle cx="{cx+dx*rr}" cy="{cy+dy*rr}" r="{s/2-4*u}" fill="#eee"/><text x="{cx+dx*rr}" y="{cy+dy*rr+8*u}" font-size="{24*u}" text-anchor="middle" font-family="sans-serif">{t}</text>')
    if 'stick' in r: C(r['stick'],'#0004');C(r['stick'],'#eee',.62)
    for k,t in(('left','L'),('right','R'),('leftTrigger','ZL'),('rightTrigger','ZR')):
        if k in r: q=r[k];R(q,12*u,'#eee');x.append(f'<text x="{(q.left+q.right)/2}" y="{(q.top+q.bottom)/2+7*u}" font-size="{18*u}" text-anchor="middle" font-family="sans-serif">{t}</text>')
    for k in('select','start'): q=r[k];x.append(f'<rect x="{q.left+q.width*.16}" y="{(q.top+q.bottom)/2-18*u}" width="{q.width*.68}" height="{18*u}" rx="{9*u}" fill="#eee"/><text x="{(q.left+q.right)/2}" y="{(q.top+q.bottom)/2+17*u}" font-size="{10*u}" text-anchor="middle" font-family="sans-serif" fill="#222">{k.upper()}</text>')
    for k,f in(('menu','#0006'),('rewind','#2a6'),('fast','#a62')):
        if k in r: C(r[k],f,.85)
    x.append('</svg>');return ''.join(x)
o=[];P=[('cover',968,2376,0,0),('open',1856,2160,1010,0),('clamshell',2160,1856,2900,0),('classic',2376,968,1010,2200)]
for i,(kd,c) in enumerate((('DS','#AEB4BF'),('3DS','#3895CB'))):
    for n,w,h,x,y in P: o.append(draw(run(kd,n,w,h,'cutoutTop' if n in('cover','clamshell') else ''),w,h,x,y+i*3230,c))
import cairosvg
cairosvg.svg2png(bytestring=('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 5080 6440" width="1270" height="1610"><rect width="5080" height="6440" fill="#111"/>'+''.join(o)+'</svg>').encode(),write_to='/tmp/dual.png')
