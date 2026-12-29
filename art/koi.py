"""Original koi artwork for Bounty List: two koi circling in ash-grey water with lily pads."""
import math, sys, random
random.seed(11)
INK, PAPER, RED, ASH1, ASH2, ASH3 = '#1E1B1A', '#F4F1EA', '#C43D30', '#CBC7BF', '#B3AEA6', '#928D86'

def bez(p, t):
    a, b, c, d = p; u = 1 - t
    return tuple(u**3*a[i] + 3*u*u*t*b[i] + 3*u*t*t*c[i] + t**3*d[i] for i in (0, 1))
def frame(p, t):
    x, y = bez(p, t); x1, y1 = bez(p, max(0, t-.01)); x2, y2 = bez(p, min(1, t+.01))
    L = math.hypot(x2-x1, y2-y1); tx, ty = (x2-x1)/L, (y2-y1)/L
    return x, y, tx, ty
def width(t, W):  # half width: blunt head, full shoulders, thin tail root
    pts = [(0, .0), (.03, .38), (.08, .62), (.16, .84), (.28, 1), (.42, .96), (.6, .74), (.78, .44), (.92, .24), (1, .19)]
    for (a, x), (b, y) in zip(pts, pts[1:]):
        if t <= b:
            k = (t-a)/(b-a); k = k*k*(3-2*k) if a > .03 else math.sqrt(k); return W*(x+(y-x)*k)
def path(pts, close=True):
    s = f'M{pts[0][0]:.1f} {pts[0][1]:.1f}'; n = len(pts)
    for i in range(n if close else n-1):
        p0, p1, p2, p3 = (pts[(i+j) % n] if close else pts[max(0, min(n-1, i+j))] for j in (-1, 0, 1, 2))
        s += f'C{p1[0]+(p2[0]-p0[0])/6:.1f} {p1[1]+(p2[1]-p0[1])/6:.1f} {p2[0]-(p3[0]-p1[0])/6:.1f} {p2[1]-(p3[1]-p1[1])/6:.1f} {p2[0]:.1f} {p2[1]:.1f}'
    return s + ('Z' if close else '')
def loc(p, t, along, side):
    x, y, tx, ty = frame(p, t); return x+tx*along-ty*side, y+ty*along+tx*side

def fin(p, t, side, L, spread, fill, line, w0):
    """a fan fin with rays, swept towards the tail"""
    base1, base2 = loc(p, t, -5, side*w0), loc(p, t+.07, 4, side*w0*.95)
    tips = []
    for i in range(6):
        a = math.radians(78 - i*spread/5); r = L*(1-.055*i) * (1 if i % 2 else .94)
        tips.append(loc(p, t, math.cos(a)*r, side*(w0+math.sin(a)*r)))
    o = f'<path d="{path([base1]+tips+[base2])}" fill="{fill}" stroke="{line}" stroke-width="1.3" stroke-linejoin="round"/>'
    m = ((base1[0]+base2[0])/2, (base1[1]+base2[1])/2)
    for q in tips: o += f'<path d="M{m[0]:.1f} {m[1]:.1f}L{m[0]+(q[0]-m[0])*.88:.1f} {m[1]+(q[1]-m[1])*.88:.1f}" stroke="{line}" stroke-width=".8" fill="none"/>'
    return o

def koi(p, W, body, line, patches, cid):
    n = 26; L = []; R = []
    for i in range(n+1):
        t = i/n; w = width(t, W); L.append(loc(p, t, 0, w)); R.append(loc(p, t, 0, -w))
    outline = path(L + R[::-1][:-1])
    o = f'<defs><clipPath id="{cid}"><path d="{outline}"/></clipPath></defs>'
    # tail: two long flowing lobes
    for s in (1, -1):
        r = width(1, W)
        lobe = [loc(p, 1, -4, s*r*.9), loc(p, 1, 22, s*17), loc(p, 1, 50, s*30), loc(p, 1, 80, s*30), loc(p, 1, 60, s*17), loc(p, 1, 38, s*7), loc(p, 1, 20, 0)]
        o += f'<path d="{path(lobe)}" fill="{body}" stroke="{line}" stroke-width="1.3" stroke-linejoin="round"/>'
        for k in (10, 16, 22): o += f'<path d="{path([loc(p,1,2,s*r*.4), loc(p,1,28,s*k*.62), loc(p,1,60,s*k*1.15)], False)}" fill="none" stroke="{line}" stroke-width=".8"/>'
    for s in (1, -1):
        o += fin(p, .24, s, W*2.0, 62, body, line, W*.72)
        o += fin(p, .62, s, W*1.05, 52, body, line, W*.5)
    o += f'<path d="{outline}" fill="{body}" stroke="{line}" stroke-width="1.6"/>'
    o += f'<g clip-path="url(#{cid})">'
    for t, side, rx, ry in patches:
        x, y, tx, ty = frame(p, t); x, y = loc(p, t, 0, side); a = math.degrees(math.atan2(ty, tx))
        blob = [(math.cos(k*math.pi/5)*rx*random.uniform(.82, 1.12), math.sin(k*math.pi/5)*ry*random.uniform(.82, 1.12)) for k in range(10)]
        o += f'<path transform="translate({x:.1f} {y:.1f}) rotate({a:.1f})" d="{path(blob)}" fill="{RED}"/>'
    # scales
    d = ''
    rows = 25
    for i in range(rows):
        t = .235 + i*(.70/rows); w = width(t, W); m = 4
        for j in range(-m, m+1):
            off = (j + (.5 if i % 2 else 0)) * w/3.6
            if abs(off) > w*1.02: continue
            h = w/3.6*.56; dep = 4.4*(.6+.4*w/W)
            a, b, c = loc(p, t, 0, off-h), loc(p, t, dep*1.7, off), loc(p, t, 0, off+h)
            d += f'M{a[0]:.1f} {a[1]:.1f}Q{b[0]:.1f} {b[1]:.1f} {c[0]:.1f} {c[1]:.1f}'
    o += f'<path d="{d}" fill="none" stroke="{line}" stroke-width=".85" opacity=".85"/></g>'
    # gill, dorsal fin, eyes, whiskers
    g = [loc(p, .19, -1, -W*.80), loc(p, .215, 4, -W*.3), loc(p, .215, 4, W*.3), loc(p, .19, -1, W*.80)]
    o += f'<path d="{path(g, False)}" fill="none" stroke="{line}" stroke-width="1.3"/>'
    dors = [loc(p, .32, 0, 0), loc(p, .42, 0, W*.17), loc(p, .54, 0, W*.24), loc(p, .66, 0, W*.10), loc(p, .54, 0, -W*.02), loc(p, .42, 0, -W*.05)]
    o += f'<path d="{path(dors)}" fill="{body}" stroke="{line}" stroke-width="1.2"/>'
    for s in (1, -1):
        e = loc(p, .085, 0, s*W*.50); o += f'<circle cx="{e[0]:.1f}" cy="{e[1]:.1f}" r="2.7" fill="{PAPER}" stroke="{INK}" stroke-width="1"/><circle cx="{e[0]:.1f}" cy="{e[1]:.1f}" r="1.3" fill="{INK}"/>'
        w = [loc(p, .02, 0, s*W*.26), loc(p, 0, -9, s*W*.62), loc(p, 0, -13, s*W*1.02)]
        o += f'<path d="{path(w, False)}" fill="none" stroke="{INK}" stroke-width="1.5" stroke-linecap="round"/>'
    return o

def ring(cx, cy, rx, ry, col, w, gap):
    a0 = random.uniform(0, 6.28); a1 = a0 + 6.28*(1-gap)
    pts = [(cx+math.cos(a0+(a1-a0)*k/24)*rx, cy+math.sin(a0+(a1-a0)*k/24)*ry) for k in range(25)]
    return f'<path d="{path(pts, False)}" fill="none" stroke="{col}" stroke-width="{w}" stroke-linecap="round"/>'
def pad(x, y, r, rot, col):
    c = [(math.cos(math.radians(a))*r, math.sin(math.radians(a))*r*.94) for a in range(18, 343, 27)]
    s = f'<g transform="translate({x} {y}) rotate({rot})"><path d="M0 0L{c[0][0]:.1f} {c[0][1]:.1f}' + ''.join(f'L{a:.1f} {b:.1f}' for a, b in c[1:]) + f'Z" fill="{col}" stroke="{col}" stroke-width="3" stroke-linejoin="round"/>'
    for a in range(40, 330, 36): s += f'<path d="M0 0L{math.cos(math.radians(a))*r*.82:.1f} {math.sin(math.radians(a))*r*.78:.1f}" stroke="{PAPER}" stroke-width=".9" opacity=".75"/>'
    return s + '</g>'

FILT = '''<filter id="wash" x="-20%" y="-20%" width="140%" height="140%"><feTurbulence type="fractalNoise" baseFrequency="0.03" numOctaves="4" seed="7" result="n"/><feDisplacementMap in="SourceGraphic" in2="n" scale="20"/></filter>
<filter id="ink" x="-10%" y="-10%" width="120%" height="120%"><feTurbulence type="fractalNoise" baseFrequency="0.08" numOctaves="3" seed="5" result="n"/><feDisplacementMap in="SourceGraphic" in2="n" scale="2.4"/></filter>'''

def hero():
    A = ((116, 92), (176, 30), (286, 48), (300, 128))       # white and red koi, head left
    B = ((280, 214), (222, 268), (112, 262), (96, 182))     # ink koi, head right
    o = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 390 300" width="1170" height="900"><defs>{FILT}</defs><g transform="translate(15.6 12) scale(.92)">'
    o += f'<g filter="url(#wash)"><ellipse cx="196" cy="156" rx="176" ry="118" fill="{ASH1}"/><ellipse cx="214" cy="164" rx="122" ry="80" fill="{ASH2}" opacity=".55"/><ellipse cx="104" cy="258" rx="86" ry="26" fill="{ASH1}"/><ellipse cx="346" cy="44" rx="60" ry="24" fill="{ASH1}"/></g>'
    o += '<g filter="url(#ink)">'
    for i, (rx, ry) in enumerate([(26, 17), (52, 34), (82, 55), (116, 78), (150, 101), (186, 126)]): o += ring(198, 154, rx, ry, PAPER if i % 2 else ASH3, 1.6+i*.25, .16+.03*i)
    for r in (16, 28, 41): o += ring(336, 238, r*1.4, r, ASH3, 1.4, .25)
    for r in (12, 22): o += ring(38, 66, r*1.4, r, ASH3, 1.4, .25)
    o += '</g>'
    o += pad(356, 60, 27, 150, ASH3) + pad(322, 30, 15, 60, ASH2) + pad(30, 232, 29, -40, ASH3) + pad(66, 266, 16, 120, ASH2)
    o += koi(A, 25, PAPER, INK, [(.10, 0, 12, 11), (.36, 6, 22, 15), (.62, -4, 16, 13), (.86, 2, 9, 9)], 'a')
    o += koi(B, 25, INK, '#D9D4CB', [(.09, 0, 7, 6)], 'b')
    o += ''.join(f'<circle cx="{x}" cy="{y}" r="{r}" fill="{c}"/>' for x, y, r, c in [(196,150,3,RED),(208,160,1.8,INK),(184,164,1.6,INK),(330,96,2.4,INK),(338,106,1.4,INK),(66,120,2.2,INK),(56,130,1.3,INK),(318,186,2.6,RED),(76,40,2.4,RED),(250,280,1.8,INK)])
    return o + '</g></svg>'

def water():
    o = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 390 150" width="1170" height="450" preserveAspectRatio="none"><defs>{FILT}</defs><g filter="url(#ink)">'
    for k, (y, c) in enumerate([(34, ASH2), (58, ASH3), (84, INK)]):
        pts = [(x, y+9*math.sin(x/390*2*math.pi*(1.5+.35*k)+k*1.9)) for x in range(-20, 421, 20)]
        o += f'<path d="{path(pts, False)}L420 170L-20 170Z" fill="{c}"/>'
    for k in range(4):
        y = 97+k*13; pts = [(x, y+8*math.sin(x/390*2*math.pi*2.2+3.8+k*.2)) for x in range(-20, 421, 20)]
        o += f'<path d="{path(pts, False)}" fill="none" stroke="{ASH1}" stroke-width="1.3"/>'
    return o + '</g></svg>'

if __name__ == '__main__':
    d = sys.argv[1]
    open(d+'/koi.svg', 'w').write(hero()); open(d+'/water.svg', 'w').write(water())
