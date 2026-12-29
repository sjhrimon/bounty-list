import random, math
import koi as K
from playwright.sync_api import sync_playwright
from PIL import Image
TH={ # base, deep, light line, wave1, wave2, wave3
 'red':('#C9432F','#A93322','#E0705A','#B9B2A8','#8E8780','#1E1B1A'),
 'green':('#5E7F55','#486643','#86A57A','#B9BDAE','#86907D','#1C241B'),
 'indigo':('#36507F','#273C64','#6480B0','#B4BAC6','#7C879C','#151C2B'),
 'gold':('#2A2522','#1D1917','#8A6A2C','#C79A3E','#8F6A24','#110E0D'),
 'grey':('#7C766F','#635E58','#A39C93','#C4BEB4','#918A82','#1E1B1A'),
}
def make(n):
    random.seed(5); base,deep,line,w1,w2,w3=TH[n]
    o=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 390 844" width="780" height="1688"><defs>{K.FILT}<filter id="grain"><feTurbulence type="fractalNoise" baseFrequency=".7" numOctaves="2" seed="3"/><feColorMatrix values="0 0 0 0 1  0 0 0 0 1  0 0 0 0 1  0 0 0 .9 -.42"/></filter></defs><rect width="390" height="844" fill="{base}"/>'
    o+=f'<g filter="url(#wash)" fill="{deep}"><ellipse cx="60" cy="120" rx="150" ry="90" opacity=".7"/><ellipse cx="350" cy="430" rx="130" ry="170" opacity=".6"/><ellipse cx="70" cy="640" rx="150" ry="100" opacity=".6"/></g>'
    o+='<g filter="url(#ink)">'
    for cx,cy,rs in ((215,250,(40,78,120,166,214)),(120,590,(36,72,112,156))):
        for i,r in enumerate(rs): o+=K.ring(cx,cy,r*1.18,r,line,1.5+.3*i,.14+.04*i)
    o+='</g>'
    A=((84,112),(170,4),(330,84),(300,300)); B=((322,560),(300,720),(90,720),(92,500))
    o+=K.pad(352,70,36,150,w2)+K.pad(316,28,18,40,w1)+K.pad(28,420,34,-40,w2)+K.pad(66,466,17,110,w1)
    o+=K.koi(A,43,K.PAPER,K.INK,[(.10,0,20,19),(.36,10,36,26),(.62,-6,27,22),(.86,3,14,14)],'a')
    o+=K.koi(B,43,K.INK,'#D9D4CB',[(.09,0,11,10)],'b')
    o+='<g filter="url(#ink)">'
    for k,(y,c) in enumerate(((752,w1),(778,w2),(804,w3))):
        p=[(x,y+11*math.sin(x/390*2*math.pi*(1.4+.3*k)+k*1.9)) for x in range(-20,421,20)]; o+=f'<path d="{K.path(p,False)}L420 870L-20 870Z" fill="{c}"/>'
    o+='</g><rect width="390" height="844" filter="url(#grain)" opacity=".16"/></svg>'
    return o
if __name__=='__main__':
    with sync_playwright() as p:
        b=p.chromium.launch(); g=b.new_page(viewport={'width':780,'height':1688})
        for n in TH:
            g.set_content('<body style="margin:0">'+make(n)); g.screenshot(path=f'{n}.png'); Image.open(f'{n}.png').convert('RGB').save(f'bg-{n}.webp',quality=82)
    s=Image.new('RGB',(5*300,650))
    for i,n in enumerate(TH): s.paste(Image.open(f'{n}.png').convert('RGB').resize((295,638)),(i*300,0))
    s.save('bgs.png')
