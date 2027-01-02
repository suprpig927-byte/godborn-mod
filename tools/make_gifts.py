"""The gods' gifts: twelve weapons and six relics. Writes their 3D models, materials, names and item files.
Each model is a list of boxes around x=0, z=0, with y going up from the bottom of the handle. Run after make_assets.py."""
import json, math, os, random
from PIL import Image
R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources'); A = f'{R}/assets/godborn'
ICONS = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'art', 'item')

# name: colour, how rough it looks, and whether it glows
MATS = {'gold': ((240, 186, 70), .13, 0), 'bronze': ((188, 120, 62), .15, 0), 'steel': ((204, 212, 224), .08, 0), 'iron': ((108, 108, 122), .13, 0), 'dark': ((58, 48, 70), .16, 0),
        'wood': ((122, 78, 46), .18, 0), 'leather': ((94, 52, 40), .2, 0), 'bone': ((232, 220, 190), .1, 0), 'feather': ((246, 246, 250), .07, 0), 'wing': ((92, 112, 158), .15, 0),
        'sea': ((36, 120, 138), .17, 0), 'coral': ((244, 112, 104), .13, 0), 'pearl': ((236, 244, 250), .05, 0), 'red': ((176, 36, 38), .16, 0), 'snake': ((92, 140, 74), .17, 0),
        'leaf': ((118, 152, 70), .17, 0), 'stone': ((126, 116, 116), .15, 0), 'cloth': ((58, 74, 148), .15, 0),
        'bolt': ((170, 240, 255), .1, 1), 'spark': ((255, 236, 130), .1, 1), 'tide': ((88, 244, 228), .1, 1), 'soul': ((190, 112, 255), .12, 1), 'rage': ((255, 74, 50), .13, 1),
        'wisdom': ((140, 255, 190), .08, 1), 'teal': ((34, 152, 140), .16, 0), 'wheat': ((232, 194, 92), .17, 0), 'rose': ((236, 92, 136), .14, 0), 'petal': ((255, 176, 204), .09, 0), 'silver': ((214, 224, 240), .07, 0), 'night': ((60, 70, 124), .15, 0),
        'wine': ((132, 38, 82), .17, 0), 'grape': ((150, 74, 168), .14, 0), 'sky': ((120, 200, 214), .1, 0), 'apple': ((255, 206, 80), .1, 0), 'bread': ((204, 140, 74), .15, 0), 'fruit': ((212, 62, 52), .12, 0),
        'eye': ((120, 255, 226), .1, 1), 'sun': ((255, 206, 72), .12, 1), 'moon': ((206, 226, 255), .08, 1), 'love': ((255, 128, 186), .1, 1), 'quick': ((206, 255, 120), .1, 1), 'revel': ((226, 110, 255), .12, 1), 'home': ((255, 170, 84), .15, 1),
        'ember': ((255, 142, 40), .16, 1), 'heat': ((255, 222, 110), .1, 1)}

def texture(name):
    c, rough, glow = MATS[name]; r = random.Random(name); im = Image.new('RGBA', (16, 16))
    row = [r.uniform(-.5, .5) * rough for _ in range(16)]; lump = [[r.uniform(-1, 1) for _ in range(4)] for _ in range(4)]
    for x in range(16):
        for y in range(16):
            k = 1 + row[y] * .7 + lump[y // 4][x // 4] * rough * .5 + r.uniform(-.5, .5) * rough * (.6 if glow else 1)
            im.putpixel((x, y), tuple(max(0, min(255, int(v * k))) for v in c) + (255,))
    return im

class Gift:
    def __init__(s): s.parts = []
    def box(s, x, y, w, h, d, mat, rz=0, at=None, z=0):
        """A box centred on x, starting at height y. rz turns it, in degrees, around the point 'at'."""
        s.parts.append((x - w / 2, y, z - d / 2, x + w / 2, y + h, z + d / 2, mat, rz, at or (x, y + h / 2))); return s
    def seg(s, p, q, w, d, mat, z=0, over=.15):
        """A box that runs from p to q."""
        n = math.hypot(q[0] - p[0], q[1] - p[1]); m = ((p[0] + q[0]) / 2, (p[1] + q[1]) / 2)
        return s.box(m[0], m[1] - n / 2 - over, w, n + 2 * over, d, mat, -math.degrees(math.atan2(q[0] - p[0], q[1] - p[1])), m, z)
    def line(s, pts, w0, w1, d, mat, z=0, over=.3):
        n = len(pts) - 1
        for i in range(n): s.seg(pts[i], pts[i + 1], w0 + (w1 - w0) * i / max(1, n - 1), d - i * .012, mat, z, over)
        return s
    def both(s, f):
        for k in (-1, 1): f(k)
        return s
    def shaft(s, lo, hi, mat, trim, w=1.5):
        s.box(0, lo, w, hi - lo, w, mat)
        for y in (lo, -3, 4.4, hi - 1.2): s.box(0, y, w + .7, 1.1, w + .7, trim)
        return s.box(0, -1.9, w + .35, 6.3, w + .35, 'leather')
    def grip(s, mat='leather', trim='gold', lo=-4, hi=5, pommel=2.6):
        s.box(0, lo, 1.7, hi - lo, 1.7, mat)
        for y in (lo + 1.6, lo + 4, lo + 6.4): s.box(0, y, 2, .6, 2, trim)
        return s.box(0, lo - 1.6, pommel, 2.2, pommel, trim)

def keraunos():
    g = Gift().shaft(-13, 13, 'gold', 'bronze')
    for z, w, m in ((0, 3, 'bolt'), (0, 1.5, 'feather')): g.line([(0, 13), (-3.4, 20), (1.6, 20.6), (-1.8, 26.4), (2.2, 26.8), (-.4, 31.6)], w, w * .45, 1.7 if m == 'bolt' else 2, m, z)
    g.both(lambda k: [g.seg((k * .6, 12 - i * 1.1), (k * (6.6 - i * 1.3), 17.5 - i * 2.3), 1.7, 1.1 - i * .08, 'feather' if i % 2 else 'wing') for i in range(4)])
    g.both(lambda k: g.line([(k * 2.4, 17), (k * 5.6, 20.5), (k * 4.4, 22.5), (k * 6.6, 26)], .7, .4, .7, 'bolt'))
    return g.line([(0, -13), (1.3, -14.2), (-.6, -14.6), (.4, -16)], 1.5, .8, 1.3, 'bolt')
def tempest_sickle():
    g = Gift().grip('cloth'); g.box(0, 5, 5.4, 1.5, 3, 'gold'); g.box(0, 6.2, 2.8, 2.6, 2.4, 'gold'); g.box(0, 6.9, 1.3, 1.3, 2.8, 'bolt')
    arc = [(-.4, 8), (-1.9, 12.5), (-1.7, 17.4), (.8, 21.8), (5, 24.4), (9.8, 24.4), (13.6, 21.8), (15.6, 17.8)]
    g.line(arc, 3.9, 1.4, 1.1, 'steel'); g.line([(x + .1, y + 1.2 if x > 3 else y) if x > 3 else (x - 1.5, y + .4) for x, y in arc], 1, .6, 1.5, 'gold')
    g.line([(1.2, 9.4), (.1, 13), (.4, 16.8), (2.6, 20.2), (5.8, 22.2), (9.2, 22.2), (12.2, 20.2), (14.6, 17.4)], .8, .5, 1.3, 'bolt')
    return g.both(lambda k: g.seg((k * 2, 5.6), (k * 4.8, 8.4), 1.2, 1.4, 'feather'))
def tidebreaker():
    g = Gift().shaft(-14, 15, 'sea', 'gold'); g.box(0, 14.4, 3.6, 2.6, 3, 'gold'); g.box(0, 15, 2, 2, 3.6, 'tide')
    g.box(0, 17, 1.7, 11, 1.4, 'steel'); g.box(0, 19, .7, 9, 1.7, 'tide'); g.line([(0, 27.4), (0, 31.4)], 1.2, 1.2, 1.1, 'steel'); g.both(lambda k: g.seg((k * 2.3, 26), (k * .2, 29.2), 1, 1.1, 'steel'))
    def prong(k):
        g.line([(0, 16.6), (k * 3.6, 17.2), (k * 5.8, 19.8), (k * 5.9, 24), (k * 5.3, 28.6)], 1.9, 1.1, 1.3, 'gold'); g.seg((k * 5.9, 23), (k * 5.2, 29.4), 1.1, 1.5, 'steel'); g.seg((k * 7.8, 23.4), (k * 5.9, 26.2), .9, 1.1, 'steel')
        g.seg((k * 1.5, 13.6), (k * 3.6, 10.6), 1, 1.1, 'coral'); g.seg((k * 3.6, 10.6), (k * 3, 8.6), .8, 1, 'coral')
    g.both(prong); return g.box(0, -15.6, 2.4, 2.4, 2.4, 'pearl')
def coral_blade():
    g = Gift().grip('sea', 'pearl')
    for i, a in enumerate((-64, -34, 0, 34, 64)): g.box(0, 5.2, 1.9, 4.4 if i % 2 else 5, 2.4 - abs(a) * .006, 'pearl' if i % 2 else 'coral', a, (0, 4.4))
    for i in range(7): y = 8.6 + i * 2.7; w = 4.9 - i * .48; g.box((-.35, .35)[i % 2], y, w, 2.9, 1.3 - i * .02, 'coral' if i % 2 else 'sea')
    g.seg((0, 27.2), (-.3, 30.6), 1.3, 1.1, 'coral'); g.box(0, 9, .9, 17, 1.7, 'tide')
    for y, k, n in ((10.6, 1, 3), (14, -1, 3), (17.6, 1, 2.6), (21, -1, 2.2), (24, 1, 1.8)): g.seg((k * 1.6, y), (k * (1.6 + n), y + n * .9), 1.1, 1, 'coral'); g.seg((k * (1.4 + n), y + n * .7), (k * (1.5 + n), y + n * 1.5), .8, .9, 'pearl')
    return g
def soul_reaper():
    g = Gift().shaft(-14, 24, 'dark', 'bone', 1.6); arc = [(1, 25), (-3.4, 26.4), (-8, 25.6), (-12, 22.6), (-14.6, 18.2), (-15.4, 13)]
    g.line(arc, 4.6, 1.5, 1, 'iron'); g.line([(-1.4, 23.6), (-4.4, 24), (-7.4, 23.2), (-10.4, 20.8), (-12.9, 17.2), (-14.6, 13)], 1, .6, 1.3, 'soul')
    g.line([(2, 27.4), (-3.4, 28.8), (-8.8, 27.8)], 1, .8, 1.4, 'bone')
    g.box(.8, 22.4, 4.4, 4.4, 3.8, 'bone'); g.box(.6, 20.6, 3, 2, 3, 'bone'); [g.box(.8 + k * 1.1, 24, 1.1, 1.2, 4, 'soul') for k in (-1, 1)]; [g.box(.6 + k, 20.5, .35, 1.6, 3.2, 'dark') for k in (-.6, .1, .8)]
    g.line([(3, 25.4), (5.2, 27), (5.6, 30)], 1.5, .9, 1.4, 'bone')
    for i, k in enumerate((1, -1, 1)): g.seg((k * .8, 12 - i * 2), (k * 2.4, 7.4 - i * 2.4), 1.5, .5, 'soul' if i == 1 else 'dark')
    return g.line([(0, -14), (0, -16)], 1, 1, 1, 'soul')
def bident():
    g = Gift().shaft(-14, 14, 'dark', 'gold'); g.box(0, 13, 4, 3.6, 3.4, 'bone'); [g.box(k, 14.4, .95, 1.1, 3.7, 'soul') for k in (-.95, .95)]; g.box(0, 12, 2.4, 1.3, 2.8, 'bone')
    def prong(k):
        g.line([(k * .8, 16), (k * 4.2, 17.4), (k * 5.6, 20.4), (k * 4.9, 24.4), (k * 3, 28), (k * 2.5, 31.5)], 2.1, 1, 1.5, 'dark'); g.line([(k * 3.4, 17.9), (k * 4.5, 20.6), (k * 3.9, 24), (k * 2.3, 27.4)], .6, .5, 1.8, 'soul')
        g.seg((k * 5.4, 19), (k * 8, 22), 1.1, 1.2, 'dark'); g.seg((k * 8, 21.6), (k * 7.7, 24.2), .8, 1, 'gold'); g.seg((k * 1, 10.6), (k * 3, 6.4), 1.3, .6, 'soul')
    return g.both(prong).box(0, -15.5, 2.2, 1.8, 2.2, 'soul')
def warbringer():
    g = Gift().grip('red', 'iron', -6, 5, 3); g.box(0, 5, 9, 2.1, 3.2, 'iron'); g.box(0, 4.6, 3.6, 3.4, 3.8, 'bronze'); g.box(0, 5.4, 1.7, 1.7, 4.2, 'rage')
    g.both(lambda k: g.line([(k * 4.2, 6), (k * 7, 7.2), (k * 8, 10.6)], 1.9, 1.1, 1.8, 'bone'))
    for i in range(7): g.box((.3, -.3)[i % 2], 7.2 + i * 2.9, 6.4 if i < 5 else 7.4 - (i - 5) * 1.6, 3.1, 1.3 - i * .02, 'iron' if i % 2 else 'steel')
    g.box(0, 27.2, 3.8, 2.6, 1.1, 'iron'); g.box(0, 29.4, 1.8, 2.4, 1, 'steel'); g.box(0, 8, 1.3, 17.6, 1.7, 'rage')
    [g.seg((k * .4, y), (k * 2.5, y + 1.8), .6, 1.66, 'rage') for k, y in ((1, 10.4), (-1, 13.6), (1, 17), (-1, 20.4))]; return g
def drakon_spear():
    g = Gift().shaft(-14, 16, 'wood', 'bronze')
    for i in range(7): k = 1 if i % 2 else -1; g.seg((k * 1.1, 5.8 + i * 1.5), (-k * 1.1, 7.3 + i * 1.5), 1.1, 2.3, 'snake')
    g.box(0, 15.6, 4.2, 4.4, 3.8, 'snake'); g.box(0, 18.4, 3.4, 2.2, 4.4, 'snake'); g.both(lambda k: (g.box(k * 1.5, 18, 1, 1, 4.6, 'rage'), g.seg((k * 1.9, 17), (k * 4.6, 14), 1.2, 1.3, 'bronze'), g.seg((k * 2, 19), (k * 4.4, 22), 1, 1, 'bone')))
    for y, w in ((20, 4), (22, 4.8), (24, 4), (26, 3), (28, 2), (30, 1)): g.box(0, y, w, 2.1, 1.1, 'steel')
    g.box(0, 20.4, .9, 9, 1.5, 'rage')
    for i in range(5): g.seg((-1.6 + i * .8, 14.6), (-2.6 + i * 1.3, 9.8 + i % 2), .9, .7, 'red', 1.1)
    return g.seg((0, -14), (0, -16), 1.1, 1.1, 'steel')
def pallas_spear():
    g = Gift().shaft(-14, 15, 'feather', 'gold'); g.box(0, 14.6, 3.6, 3.8, 3.2, 'gold'); [g.box(k * .85, 16, 1.2, 1.2, 3.5, 'wisdom') for k in (-1, 1)]; g.box(0, 15, .7, 1.1, 3.9, 'bronze')
    g.both(lambda k: [g.seg((k * 1.2, 16.4 - i * .9), (k * (7.2 - i * 1.2), 21 - i * 2.2), 1.6, 1 - i * .08, 'feather' if i % 2 == 0 else 'gold') for i in range(4)])
    for y, w in ((18.2, 2.2), (19.8, 3.4), (21.6, 4.2), (23.6, 3.7), (25.6, 2.9), (27.6, 2), (29.6, 1)): g.box(0, y, w, 2.1, 1.1, 'steel')
    g.box(0, 19, .8, 10.4, 1.5, 'wisdom'); g.both(lambda k: g.seg((k * .8, 14), (k * 1.9, 9), 1, .5, 'cloth', .9)); return g.box(0, -15.6, 2.2, 2, 2.2, 'gold')
def gorgon_aegis():
    g = Gift(); R_ = 10
    def row(rad, mat, z, d, cy=8, step=2):
        y = -rad
        while y < rad: m = min(abs(y), abs(y + step)) if y * (y + step) > 0 else 0; w = 2 * math.sqrt(max(0, rad * rad - ((y + step / 2) ** 2))); g.box(0, cy + y, w, step, d, mat, z=z); y += step
    row(R_, 'bronze', 0, 1.4); row(8.2, 'gold', .35, 1.5); row(7, 'sea', .7, 1.5)
    g.box(0, 3.6, 6, 7.4, 2, 'snake', z=1.8); g.box(0, 2.4, 4, 1.6, 1.8, 'snake', z=1.7)
    for k in (-1, 1): g.box(k * 1.6, 7, 1.7, 1.2, 2.3, 'wisdom', z=1.9); g.box(k * 1.7, 8.3, 2.1, .7, 2.5, 'leaf', -k * 14, z=1.9); g.seg((k * 1, 4.5), (k * .9, 2.9), .6, 2.5, 'bone', 1.8)
    g.box(0, 4.3, 3, .8, 2.3, 'red', z=1.8); g.box(0, 5.4, .9, 1.9, 2.6, 'snake', z=1.9)
    for a in (-100, -66, -33, 0, 33, 66, 100):
        t = math.radians(a); c, s_ = math.sin(t), math.cos(t); p = (c * 3, 8.6 + s_ * 2.2); q = (c * 5 + s_ * .8, 9 + s_ * 4.2); e = (c * 6.6 - s_ * .5, 9 + s_ * 5.9); g.line([p, q, e], 1.3, 1, 1.5, 'leaf', 1.6); g.box(e[0], e[1] - .7, 1.5, 1.5, 1.7, 'snake', z=1.9)
    g.box(0, 3, 1.5, 8, 1.2, 'leather', z=-1.9); g.box(0, 3, 1.5, 1.2, 1.8, 'gold', z=-1.2); return g.box(0, 10, 1.5, 1.2, 1.8, 'gold', z=-1.2)
def volcano_hammer():
    g = Gift().shaft(-9, 19, 'wood', 'bronze', 1.8); g.box(0, 18, 16, 8, 8, 'stone'); g.box(0, 17.4, 4.4, 9.2, 8.8, 'bronze')
    for k in (-1, 1): g.box(k * 8, 17.5, 1.8, 9, 9, 'bronze'); g.box(k * 9.4, 18.6, 1.4, 6.8, 6.8, 'iron'); g.line([(k * 2.4, 19.4), (k * 4, 21.4), (k * 3.8, 23.2), (k * 6.8, 25)], .9, .7, 8.25, 'ember'); g.seg((k * 4, 21.6), (k * 6.6, 19.6), .7, 8.24, 'heat')
    g.box(0, 20, 2.4, 4, 9.3, 'ember'); g.box(0, 26.4, 3, 2, 3, 'iron'); g.box(0, 28, 1.8, 1, 1.8, 'heat'); return g.box(0, -10.6, 3, 2.2, 3, 'bronze')
def furnace_blade():
    g = Gift().grip('leather', 'bronze', -5, 5); g.box(0, 5, 7.6, 2.4, 3.6, 'bronze'); g.both(lambda k: (g.box(k * 3.6, 4.4, 1.6, 3.8, 4, 'iron'), g.box(k * 3.6, 7.8, .9, 1, 1.4, 'ember')))
    for i in range(6): g.box(-.5 if i < 5 else 0, 7.4 + i * 3.2, 7 + (.5 if i % 2 else 0), 3.3, 1.5 - i * .02, 'iron')
    g.box(-1.2, 26.4, 5, 2.2, 1.3, 'iron'); g.box(-2.2, 28.3, 2.8, 1.8, 1.2, 'iron'); g.box(3.4, 8, 1, 19, 1, 'steel')
    for i in range(5): g.box(-.6, 9 + i * 3.4, 4, 1.6, 1.9, 'ember'); g.box(-.6, 9.4 + i * 3.4, 2.4, .8, 2.1, 'heat')
    [g.box(-4, y, 1.5, 2.2, 2.2, 'bronze') for y in (10, 15.4, 20.8)]; return g
# ---- relics
def storm_feather():
    g = Gift(); spine = [(3, -5), (1.6, 1), (.2, 8), (.3, 15), (2, 22)]
    for i in range(13):
        y = -.4 + i * 1.75; x = 1.7 - 1.6 * math.sin(min(1, i / 9) * math.pi / 2) + max(0, i - 8) * .42; n = 5.4 * math.sin(math.pi * min(1, (i + 2.2) / 15)) ** .7
        for k in (-1, 1): g.seg((x, y), (x + k * n, y + n * .95), 1.75, .8 - (i % 2) * .1, 'wing' if i > 8 else 'feather' if i % 4 else 'gold')
    g.line(spine, 1.2, .7, 1.3, 'gold'); g.line([(-5.6, 9), (-7.2, 12), (-6, 13), (-7.6, 16.6)], .7, .4, .7, 'bolt'); return g.line([(6, 2), (7.6, 5), (6.4, 6), (8.2, 9.6)], .7, .4, .7, 'bolt')
def tritons_conch():
    g = Gift(); pts = [(-3.4, 4, 10.4), (.6, 7.4, 8.6), (3.6, 10.2, 6.6), (6, 12.6, 4.8), (7.8, 14.6, 3.2), (9.2, 16.2, 1.8)]
    for i, (x, y, w) in enumerate(pts):
        g.box(x, y - w / 2, 4.3 - i * .35, w, w, 'pearl' if i % 2 else 'coral', 42, (x, y))
        for k in (-1, 1): g.box(x, y + k * (w / 2 + .5) - .9, 1.5, 1.8, 1.5, 'bone' if i < 4 else 'gold', 42, (x, y))
    g.box(-6.4, 1.4 - 3.6, 3, 7.2, 7.4, 'pearl', 42, (-6.4, 1.4)); g.box(-8.2, -.2 - 2, 2.4, 4, 4.4, 'gold', 42, (-8.2, -.2))       # the mouthpiece
    g.box(-2, .2, 8.4, 8, 2.4, 'pearl', 20, z=5.4); g.box(-2, 1.2, 6, 6, 2.8, 'coral', 20, z=5.5); g.box(-2, 2, 4, 4.4, 3.2, 'tide', 20, z=5.5)   # the opening
    return g
def helm_of_darkness():
    g = Gift(); g.box(0, 6, 10, 5, 10, 'dark'); g.box(0, 10.6, 8.6, 1.6, 8.6, 'dark'); g.box(0, -1, 10, 7.4, 1.6, 'dark', z=-4.2); g.both(lambda k: (g.box(k * 4.3, -1, 1.5, 7.4, 8.6, 'dark', z=-.3), g.box(k * 3.3, -2, 3, 5.6, 1.4, 'dark', z=4.5), g.box(k * 2.2, 4.2, 2.6, 1.3, .8, 'soul', k * 12, z=4.6)))
    g.box(0, 2, 1.5, 6, 1.9, 'gold', z=4.9); g.box(0, 6, 10.6, 1.1, 10.6, 'gold'); g.box(0, 3.4, 8, 3.2, .6, 'iron', z=3.6)
    g.both(lambda k: (g.line([(k * 4.6, 9), (k * 8, 10.6), (k * 9.6, 14), (k * 8.8, 18)], 2.2, 1, 2, 'bone')))
    for i in range(6): g.box(0, 12 + (1.5 - abs(i - 2) * .5), 1.5, 2.6, 1.9, 'soul' if i % 2 else 'dark', z=4 - i * 1.9); g.box(0, 11.4, 1.7, 2, 1.95, 'gold', z=4 - i * 1.9)
    return g
def girdle_of_war():
    g = Gift()
    for i in range(16):
        t = i * math.pi / 8; x, z = 8.6 * math.cos(t), 5.8 * math.sin(t); side = abs(math.cos(t)); g.box(x, 3 + .3 * (i % 2), 1.8 + 2.3 * (1 - side), 5.4, 1.7 + 2 * side, 'leather' if i % 2 else 'bronze', z=z)
    for k in (-1, 1): g.box(k * 5.2, 3.4, 1.2, 1.2, 1.4, 'rage', z=5.9); g.box(k * 5.2, 6.2, 1.2, 1.2, 1.4, 'rage', z=5.9); g.line([(k * 2.6, 7.4), (k * 4.6, 8.6), (k * 5, 11)], 1.3, .8, 1.3, 'bone', 6.6)
    g.box(0, 2, 6, 7.4, 2, 'gold', z=6.4); g.box(0, 3.2, 4, 5, 2.4, 'iron', z=6.6); g.box(0, 4.3, 2, 2.8, 3, 'rage', z=6.7)
    for i in range(5): g.box(-4 + i * 2, -3 + abs(i - 2) * .8, 1.8, 6 - abs(i - 2) * .8, .9, 'red' if i % 2 else 'bronze', z=5.9)
    return g
def olive_wreath():
    g = Gift(); r = 7.4; at = lambda t, k, far=r: (k * far * math.cos(t), 8 + far * math.sin(t))
    for k in (-1, 1):
        for i in range(8):
            t = math.radians(-78 + i * 20); p = at(t, k); g.seg(p, at(t + .36, k), 1, 1, 'wood')
            g.seg(p, at(t + .52, k, r + 2.6), 2, 1, 'leaf', .3); g.seg(p, at(t + .56, k, r - 2.4), 1.8, 1.1, 'gold' if i % 3 == 1 else 'leaf', -.3)
            if i % 3 == 0: q = at(t + .2, k, r + 1.2); g.box(q[0], q[1] - .8, 1.6, 1.6, 1.6, 'wisdom', z=.9)
    g.box(0, -1, 2.8, 2.6, 2.2, 'gold', z=.3); return g.both(lambda k: g.seg((k * .6, .2), (k * 2.8, -4.4), 1.5, .8, 'cloth'))
def ember_of_lemnos():
    g = Gift(); g.box(0, 3, 6.4, 7, 6.4, 'ember'); g.box(0, 2, 4.4, 9, 4.4, 'heat'); g.box(0, 4.6, 7.4, 3.6, 4.4, 'ember'); g.box(0, 4.6, 4.4, 3.6, 7.4, 'ember'); g.box(0, 10.4, 2.4, 2.4, 2.4, 'heat')
    for y in (-.8, 12.4): g.box(0, y, 10, 1.7, 10, 'bronze'); g.box(0, y + .35, 10.5, .9, 10.5, 'gold')
    for x in (-1, 1):
        for z in (-1, 1): g.box(x * 4.3, .6, 1.3, 12, 1.3, 'iron', z=z * 4.3)
    g.box(0, 14, 6, 1.4, 6, 'bronze'); g.both(lambda k: g.seg((k * 2.4, 15), (k * 1.6, 19), 1, 1, 'iron')); g.box(0, 18.4, 4.2, 1.2, 1.2, 'iron'); return g.box(0, -2.2, 7, 1.6, 7, 'iron')

# ---- Hera
def feather_eye(g, p, q, w=2.6):
    """A peacock feather from p to q, with an eye near its end."""
    g.seg(p, q, .6, .7, 'gold'); m = lambda t: (p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t)
    g.seg(m(.45), m(1), w * .75, .8, 'leaf'); g.seg(m(.62), m(1.06), w, 1, 'teal', .05); g.seg(m(.72), m(.98), w * .55, 1.3, 'night', .1); g.seg(m(.78), m(.92), w * .3, 1.6, 'eye', .1)
def peacock_scepter():
    g = Gift().shaft(-14, 14, 'feather', 'gold')
    for a in (-74, -46, -20, 20, 46, 74): t = math.radians(a); feather_eye(g, (math.sin(t) * 1.5, 15 + math.cos(t)), (math.sin(t) * 10.5, 16 + math.cos(t) * 12.5))
    feather_eye(g, (0, 16), (0, 30.5), 3.2); g.box(0, 13.4, 4.6, 4, 4, 'gold'); g.box(0, 14.4, 2, 2, 4.5, 'eye'); g.both(lambda k: g.seg((k * 1.4, 17), (k * 3, 19.4), 1.2, 3, 'gold')); return g.box(0, -15.6, 2.4, 2.2, 2.4, 'teal')
def argus_blade():
    g = Gift().grip('teal', 'gold'); g.both(lambda k: g.line([(k * 1, 6), (k * 4, 6.2), (k * 5.8, 8.6)], 1.8, 1.1, 2.2, 'gold')); g.box(0, 4.8, 3.4, 3.4, 3, 'gold'); g.box(0, 5.6, 1.6, 1.6, 3.5, 'eye')
    for i in range(7): w = 4.4 + .7 * math.sin(i * 1.1) - max(0, i - 4) * .7; g.box(0, 8 + i * 2.9, w, 3.1, 1.1 - i * .01, 'silver' if i % 2 else 'steel')
    g.box(0, 28, 1.9, 2.4, 1, 'silver'); g.box(0, 8, .8, 20, 1.3, 'gold')
    for i in range(5): y = 9.4 + i * 3.9; g.box(0, y, 2.6 - i * .2, 2.2, 1.5, 'teal'); g.box(0, y + .4, 1.7 - i * .1, 1.4, 1.8, 'eye'); g.box(0, y + .7, .6, .8, 2, 'dark')
    return g
def hesperides_apple():
    g = Gift()
    for y, w in ((0, 5), (1.4, 8), (3, 9.6), (5, 10), (7, 9.4), (8.8, 7)): g.box(0, y, w, 2.1, w, 'apple'); g.box(0, y + .1, w * .7, 1.9, w + .9, 'apple'); g.box(0, y + .1, w + .9, 1.9, w * .7, 'apple')
    g.box(0, 9.6, 1.1, 4.2, 1.1, 'wood'); g.seg((.4, 12), (5.4, 14.6), 2.6, .9, 'leaf'); g.seg((.4, 12.2), (-3.6, 14), 2, .8, 'leaf'); g.box(-2, 5.2, 2.2, 2.6, 1, 'sun', z=5.1); g.box(-2.4, 3, 1, 1.4, 1, 'sun', z=5); return g
# ---- Demeter
def harvest_flail():
    g = Gift().shaft(-12, 15, 'wood', 'bronze', 1.7); g.box(0, 14.4, 3, 2.6, 3, 'bronze'); g.line([(0, 17), (2.6, 19.6), (6.2, 20.4)], 1, 1, 1, 'iron')
    g.seg((7, 20.6), (13.4, 12.2), 4.2, 4.2, 'stone'); [g.seg((7 + 6.4 * t, 20.6 - 8.4 * t), (7.6 + 6.4 * t, 19.8 - 8.4 * t), 5, 5, 'bronze') for t in (0, .45, .9)]
    for t, k in ((.2, 1), (.2, -1), (.65, 1), (.65, -1)): x, y = 7.3 + 6.4 * t, 20.2 - 8.4 * t; g.seg((x + k * 1.8, y + k * 1.3), (x + k * 3.6, y + k * 2.7), 1.2, 1.4, 'gold')
    for k, L in ((-1, 7), (1, 6), (-1.7, 5)): g.line([(k * .5, 13), (k * 2.4, 17), (k * 3.2, 17 + L)], .8, .7, .8, 'wheat'); [g.seg((k * 2.9, 16.6 + L * .3 + i * 1.5), (k * 2.9 + s_ * 1.4, 18 + L * .3 + i * 1.5), 1, 1, 'wheat') for i in range(3) for s_ in (-1, 1)]
    return g
def briar_staff():
    g = Gift(); g.line([(.4, -14), (-.5, -7), (.3, 0), (-.3, 7), (.6, 14)], 2, 1.9, 1.9, 'wood'); g.box(0, -1.9, 2.5, 6.3, 2.5, 'leather')
    for i in range(6): k = 1 if i % 2 else -1; y = 5 + i * 1.7; g.seg((k * 1.3, y), (-k * 1.3, y + 1.8), .9, 2.5, 'leaf'); g.seg((k * 1.2, y + .2), (k * 2.9, y + 1), .7, .7, 'bone')
    for k, e in ((-1, 26), (1, 29)): g.line([(k * .6, 13.4), (k * 4.4, 17), (k * 5.6, 21.4), (k * 3.2, e - 1), (k * .2, e)], 1.9, 1, 1.7, 'wood'); [g.seg(a, b, .9, .9, 'bone') for a, b in (((k * 5, 18), (k * 7.6, 19)), ((k * 5.6, 21.6), (k * 7.8, 23.6)), ((k * 4, 24), (k * 5.6, 26.4)))]; g.seg((k * 3.6, 16), (k * 6.6, 15), 2, .8, 'leaf')
    g.box(0, 18, 4.4, 4.4, 3.6, 'rose'); g.box(0, 18, 3.8, 3.8, 4.2, 'petal', 45, (0, 20.2)); g.box(0, 19.2, 1.9, 1.9, 4.8, 'sun'); return g
def cornucopia():
    g = Gift(); pts = [(-5.4, 4.6, 9), (-1.6, 3.2, 7.8), (1.8, 2.8, 6.4), (4.8, 3.6, 5), (7, 5.8, 3.8), (7.9, 8.6, 2.6), (7.2, 11, 1.6)]; ang = (8, 14, -4, -28, -60, -92, -120)
    for i, ((x, y, w), a) in enumerate(zip(pts, ang)): g.box(x, y - w / 2, 4, w, w, 'bread' if i % 2 else 'wheat', -a, (x, y))
    g.box(-7.6, .2, 1.8, 10.2, 10.2, 'wood', -6, (-7.6, 5)); g.box(-8.4, .9, 1, 8.6, 8.6, 'dark', -6, (-8.4, 5))
    for x, y, w, m, z in ((-9.6, 2, 3.8, 'fruit', 2), (-9.4, 5.6, 3.4, 'grape', -1.6), (-10.2, 1, 3.2, 'apple', -2), (-9.8, 6.4, 3, 'leaf', 2.4), (-12, .6, 3, 'grape', .6), (-12, 3.6, 2.8, 'bread', 0)): g.box(x, y, w, w, w, m, z=z)
    g.seg((-9, 8.6), (-13, 12), 1, .9, 'wheat'); g.seg((-9, 8), (-11, 13.4), 1, .9, 'wheat', 1); return g
# ---- Apollo and Artemis
def bow_shape(g, limb, trim, string, glow):
    """A bow standing up, with its belly towards +x and the grip at y=8."""
    for k in (-1, 1):
        y = lambda v: 8 + k * v
        g.line([(0, y(0)), (1.4, y(4)), (1, y(9)), (-2.4, y(14)), (-6.4, y(18)), (-6.2, y(21.6))], 2.4, 1.2, 1.9, limb); g.line([(1.9, y(3)), (2.1, y(8.6)), (-1, y(13.8))], .8, .7, 2.2, glow)
        g.box(1.2, y(6) - .7, 3, 1.4, 2.5, trim, -k * 2); g.box(-1.4, y(13) - .7, 2.5, 1.4, 2.3, trim, -k * 40); g.seg((-6.3, y(21)), (-7.4, y(22.6)), 1.2, 1.3, trim); g.seg((-6.5, y(20.6)), (-6.6, y(0)), .7, .5, string)
    return g.box(.2, 5.2, 2.6, 5.6, 2.5, 'leather')
def sunbow():
    g = bow_shape(Gift(), 'gold', 'bronze', 'sun', 'sun'); g.box(2.4, 5.6, 2.2, 4.8, 2.9, 'gold'); g.box(3, 6.6, 2.2, 2.8, 3.3, 'sun')
    return [g.seg((3.6 + math.cos(t) * 1.4, 8 + math.sin(t) * 1.8), (3.6 + math.cos(t) * 5, 8 + math.sin(t) * 5.4), .9, 1, 'sun') for t in (math.radians(a) for a in (-70, -35, 0, 35, 70))] and g
def moonbow():
    g = bow_shape(Gift(), 'silver', 'night', 'moon', 'moon'); g.line([(4.2, 2.6), (6, 4.8), (6.7, 8), (6, 11.2), (4.2, 13.4)], 1.9, 1.9, 1.5, 'moon'); g.line([(4.4, 4.2), (5.2, 8), (4.4, 11.8)], 1, 1, 1.9, 'silver')
    return g.both(lambda k: (g.line([(1.6, 8 + k * 9), (4.6, 8 + k * 10.6), (6, 8 + k * 13.4)], 1, .7, 1, 'bone'), g.seg((4.4, 8 + k * 10.4), (6.8, 8 + k * 10.2), .8, .9, 'bone')))
def golden_lyre():
    g = Gift(); g.box(0, -2, 7, 7, 3.6, 'wood'); g.box(0, -3, 5, 9, 3.2, 'bronze'); g.box(0, .2, 2.4, 2.4, 4.2, 'dark'); g.box(0, 5, 8.4, 1.6, 3.2, 'gold')
    g.both(lambda k: (g.line([(k * 3.4, 4.6), (k * 7, 8), (k * 7.6, 13), (k * 5.8, 18), (k * 7.4, 22.6)], 2.4, 1.5, 2.2, 'gold'), g.box(k * 7.6, 22, 2.2, 2.2, 2.4, 'sun'), g.seg((k * 7.2, 9), (k * 7.7, 13), .7, 2.6, 'sun')))
    g.box(0, 17, 14.6, 1.7, 2, 'gold'); [g.box(x, 4, .45, 14, .45, 'sun') for x in (-3.6, -1.8, 0, 1.8, 3.6)]; [g.box(x, 18.4, .9, 1.4, 1.2, 'bronze') for x in (-3.6, -1.8, 0, 1.8, 3.6)]; return g
def sun_disc():
    g = Gift(); cy = 7
    for i in range(12): t = i * math.pi / 6; r = 11.4 if i % 2 == 0 else 9.4; g.seg((math.cos(t) * 6, cy + math.sin(t) * 6), (math.cos(t) * r, cy + math.sin(t) * r), 2.2, 1.4, 'sun' if i % 2 else 'gold')
    for rad, m, d in ((7, 'gold', 2), (5.4, 'bronze', 2.6), (4.2, 'sun', 3.2)):
        y = -rad
        while y < rad - .1: g.box(0, cy + y, 2 * math.sqrt(max(.5, rad * rad - (y + .7) ** 2)), 1.41, d, m); y += 1.4
    g.both(lambda k: g.box(k * 1.5, 7.6, 1, 1.2, 3.7, 'bronze')); g.box(0, 5, 2.6, .7, 3.7, 'bronze'); return g
def moonfang():
    g = Gift().grip('night', 'silver', -3, 4, 2.2); g.box(0, 4, 6, 1.5, 2.6, 'silver'); g.both(lambda k: g.seg((k * 2.8, 4.6), (k * 4.8, 7), 1, 1.6, 'bone'))
    pts = [(-.4, 5), (-1.6, 9), (-1.8, 13), (-.6, 17), (2, 20.4), (5, 22.4)]; g.line(pts, 3.6, 1.2, 1.1, 'silver'); g.line([(x + .9 - i * .05, y - .1) for i, (x, y) in enumerate(pts[:5])], .8, .5, 1.5, 'moon'); g.box(0, 3.6, 2, 2, 3.2, 'moon'); return g
def silver_stag():
    g = Gift(); g.box(0, 5, 11, 5.4, 4.6, 'silver'); g.box(-4.6, 4.4, 3.4, 5, 4.9, 'silver')
    for x in (-4.4, 4): [g.box(x, -1, 1.3, 6.6, 1.3, 'silver', z=z) for z in (-1.4, 1.4)]; [g.box(x, -2, 1.6, 1.2, 1.6, 'night', z=z) for z in (-1.4, 1.4)]
    g.seg((4.4, 8.6), (7.4, 14), 3, 3.2, 'silver'); g.box(9, 12.6, 5.6, 3.2, 3, 'silver', -8); g.box(11.6, 12.4, 1.2, 1.4, 1.9, 'night'); g.box(8.6, 14, 1, 1, 3.3, 'moon'); g.seg((-5.6, 9), (-7.4, 10.6), 1.6, 1.6, 'feather')
    for z in (-1.2, 1.2): g.line([(7, 15.4), (5, 19), (6.2, 24)], 1, .8, .9, 'moon', z); g.seg((5.2, 19), (2, 21.6), .8, .8, 'moon', z); g.seg((5.6, 21.4), (9, 23.4), .8, .8, 'moon', z); g.seg((6, 17.4), (9.4, 18.8), .7, .7, 'moon', z)
    return g.box(0, -3, 15, 1.2, 7, 'night')
# ---- Aphrodite
def rose_whip():
    g = Gift().grip('rose', 'gold', -5, 5); pts = [(0, 6), (-.6, 11), (1.8, 15), (6.2, 16.2), (9.4, 13.2), (8.6, 9), (5, 7.6), (3, 10.2)]; g.line(pts, 1.7, .9, 1.5, 'leaf')
    for x, y, a, b in ((-.5, 9, -2.6, 10), (.2, 13, -2, 14.6), (4, 16, 3.6, 18.6), (8.4, 14.6, 10.6, 16), (9.2, 11, 11.4, 10.4), (7, 8, 7, 5.8)): g.seg((x, y), (a, b), .8, .8, 'bone')
    for x, y, r in ((1.4, 14.6, 1), (8.9, 14, 1.1), (3.6, 9.6, 1.3)): g.box(x, y - 1.6 * r, 3.2 * r, 3.2 * r, 2.6, 'rose'); g.box(x, y - 1.3 * r, 2.6 * r, 2.6 * r, 3.1, 'petal', 45, (x, y)); g.box(x, y - .6 * r, 1.2 * r, 1.2 * r, 3.6, 'love')
    return g.box(0, 4.6, 3.6, 2.4, 3.2, 'gold')
def heartpiercer():
    g = Gift().grip('petal', 'gold'); g.both(lambda k: g.line([(k * .6, 5.4), (k * 3.6, 7.8), (k * 5.2, 6), (k * 4, 2.4), (k * 1.2, -1.4)], 1.2, .9, 1.3, 'gold'))
    g.box(-1, 5.4, 2.4, 2.4, 2.8, 'love', 45, (-1, 6.9)); g.box(1, 5.4, 2.4, 2.4, 2.8, 'love', 45, (1, 6.9)); g.box(0, 4.4, 2.4, 2.4, 2.8, 'love', 45, (0, 5.6))
    for i in range(7): g.box(0, 8 + i * 3, 1.9 - i * .15, 3.1, .9, 'silver')
    g.box(0, 9, .6, 17, 1.2, 'love'); g.seg((0, 28), (0, 31.4), .7, .7, 'silver'); return g.both(lambda k: g.seg((k * .6, 8.4), (k * 2.6, 11.4), 1.3, .9, 'petal'))
def mirror_of_aphrodite():
    g = Gift(); g.box(0, -6, 1.8, 9, 1.8, 'gold'); g.box(0, -7.4, 2.8, 2, 2.6, 'rose'); g.both(lambda k: g.seg((k * .8, 2.4), (k * 3.4, 4.8), 1.3, 1.6, 'gold'))
    for rad, m, d in ((6.6, 'gold', 1.6), (5.2, 'silver', 2.1), (4.2, 'sky', 2.3)):
        y = -rad
        while y < rad - .1: g.box(0, 9.4 + y, 2 * math.sqrt(max(.5, rad * rad - (y + .6) ** 2)) * .92, 1.21, d, m); y += 1.2
    for a in range(0, 360, 45): t = math.radians(a + 22); x, y = math.cos(t) * 6.6, 9.4 + math.sin(t) * 6.9; g.box(x, y - 1.1, 2.2, 2.2, 2.2, 'rose' if a % 90 else 'petal', a); g.box(x, y - .45, .9, .9, 2.7, 'love')
    g.seg((-2, 8), (1, 12.4), .7, 2.6, 'feather'); return g.seg((.2, 7.4), (2.2, 10.4), .5, 2.6, 'feather')
# ---- Hermes
def caduceus():
    g = Gift().shaft(-13, 18, 'gold', 'bronze', 1.3); n = 9
    for k in (-1, 1):
        pts = [(k * 2.6 * math.cos(i * math.pi / 2.2) * (1 - i * .03), 5.4 + i * 1.6) for i in range(n)]; g.line(pts, 1.3, 1.1, 1.5, 'silver' if k > 0 else 'leaf', k * .5); x, y = pts[-1]; g.box(x, y - .2, 2.1, 1.8, 2.2, 'silver' if k > 0 else 'leaf', z=k * .5); g.box(x, y + .5, .6, .6, 2.7, 'quick', z=k * .5)
        [g.seg((k * 1, 20.4 - i * .9), (k * (9.4 - i * 1.7), 25 - i * 2), 1.6, 1.1 - i * .1, 'feather' if i % 2 == 0 else 'sky') for i in range(4)]
    g.box(0, 18.4, 3.2, 3.2, 3.2, 'gold'); g.box(0, 19, 2, 2, 3.8, 'quick'); return g.box(0, 21.4, 1.4, 2, 1.4, 'gold')
def harpe_of_hermes():
    g = Gift().grip('sky', 'gold'); g.both(lambda k: [g.seg((k * 1, 6 - i * .5), (k * (5.8 - i), 9 - i * 1.3), 1.3, 1.5 - i * .2, 'feather') for i in range(3)]); g.box(0, 4.8, 2.8, 2.8, 2.8, 'gold'); g.box(0, 5.4, 1.4, 1.4, 3.3, 'quick')
    for i in range(7): g.box(0, 7.6 + i * 2.8, 3.1 - i * .12, 3, 1.1 - i * .01, 'silver')
    g.line([(0, 27), (-.2, 30.6)], 1.9, 1.1, 1, 'silver'); g.line([(1, 19), (4, 21), (5.6, 24), (5, 27.4)], 2, .9, 1, 'silver'); g.line([(-.9, 8.4), (-.9, 26)], .6, .6, 1.4, 'quick'); return g.line([(2.4, 20.4), (4.3, 22.4), (4.6, 25)], .6, .5, 1.3, 'quick')
def talaria():
    g = Gift()
    for z in (-3.4, 3.4):
        g.box(.6, -1, 11.4, 1.3, 4.4, 'leather', z=z); g.box(5, .2, 2.4, 1.6, 4.6, 'gold', z=z); g.box(1, .2, 1.6, 3.4, 4.6, 'gold', z=z); g.box(-3, .2, 3.6, 7.4, 4.2, 'sky', z=z); g.box(-3, 6.6, 4, 1.2, 4.6, 'gold', z=z); g.box(-3, 3, 4, .9, 4.6, 'quick', z=z)
        for i in range(4): g.seg((-3.6, 3.4 + i * .8), (-10.4 + i * 1.5, 6.6 + i * 2.9), 2, .9 + i * .03, 'feather' if i % 2 == 0 else 'silver', z + (2.5 if z > 0 else -2.5))
    return g
# ---- Dionysus
def thyrsus():
    g = Gift().shaft(-14, 17, 'wood', 'gold')
    for i in range(6): k = 1 if i % 2 else -1; y = 5.6 + i * 1.9; g.seg((k * 1.2, y), (-k * 1.2, y + 2), .8, 2.3, 'leaf'); g.seg((k * 1, y + .4), (k * 3.6, y + 1.8), 2, .7, 'leaf')
    for i, w in enumerate((4, 6, 7, 6.8, 6, 4.6, 2.8)): g.box(0, 17 + i * 1.9, w, 2, w * .8, 'bread' if i % 2 else 'wood'); [g.box(x * w * .3, 17.4 + i * 1.9, w * .22, 1.2, w * .8 + .9, 'revel' if (i + x) % 3 == 0 else 'bread') for x in (-1, 0, 1)]
    for k in (-1, 1): [g.box(k * x, y, 2, 2, 2, m) for x, y, m in ((4.2, 13.6, 'grape'), (5.6, 12.2, 'revel'), (3.8, 11.8, 'grape'), (4.8, 10.4, 'grape'))]; g.seg((k * 1.4, 16.6), (k * 5, 15), 2.4, .8, 'leaf')
    g.both(lambda k: g.line([(k * .8, 9), (k * 2.4, 6), (k * 1.6, 3)], 1, .8, .6, 'wine')); return g
def panther_claws():
    g = Gift(); g.box(0, -3, 7, 7, 3.4, 'dark'); g.box(0, -3.6, 7.6, 1.4, 4, 'gold'); g.box(0, 3.4, 8.4, 3, 4, 'gold'); g.box(0, .2, 3, 2.4, 4, 'revel'); g.box(0, -1.9, 2, 1.2, 3.9, 'gold')
    for x, L in ((-3.2, 0), (0, 1.6), (3.2, 0)): g.line([(x, 6), (x * 1.25, 11 + L), (x * 1.2 + .5, 16 + L), (x * .9 + 1.6, 20.6 + L)], 2, .9, 1.4, 'silver'); g.line([(x * 1.2 + .5, 9), (x * 1.3 + .6, 13 + L), (x * 1.1 + 1.1, 17 + L)], .6, .5, 1.8, 'revel'); g.box(x, 5, 2.4, 2, 3, 'bronze')
    for x, y in ((-2, 2), (2.2, 2.4), (-2.4, -1.4), (2.4, -1)): g.box(x, y, 1.2, 1, 3.7, 'wheat')
    return g
def endless_kylix():
    g = Gift(); g.box(0, -3, 7, 1.3, 7, 'bronze'); g.box(0, -2, 2.2, 5, 2.2, 'dark'); g.box(0, 1, 3.4, 1.2, 3.4, 'gold')
    for y, w in ((3, 7), (4.6, 11), (6.2, 13.6), (7.8, 14.6)): g.box(0, y, w, 1.7, w * .8, 'bronze' if y != 6.2 else 'dark'); g.box(0, y, w * .8, 1.7, w, 'bronze' if y != 6.2 else 'dark')
    g.box(0, 9.1, 12.6, .7, 10, 'revel'); g.box(0, 9.1, 10, .7, 12.6, 'revel'); g.both(lambda k: (g.line([(k * 6.6, 5.6), (k * 10.4, 6.4), (k * 11.4, 9), (k * 8.6, 9.2)], 1.3, 1.2, 1.5, 'bronze'), g.box(k * 3.4, 6.5, 1.6, 1.1, 14.2, 'gold')))
    for x, y in ((-2, 10.4), (1.6, 11.6), (.2, 13.4)): g.box(x, y, 1.4, 1.4, 1.4, 'revel')
    return g.box(0, 6.4, 2.2, 1.3, 14.3, 'grape')
# ---- Hestia
def hearthkeeper():
    g = Gift().shaft(-12, 15, 'wood', 'bronze', 1.7); g.box(0, 14, 4, 2, 4, 'iron'); g.box(0, 15.6, 7.6, 1.6, 7.6, 'bronze')
    for a in (-1, 1): g.line([(a * 3.4, 16.4), (a * 5, 20.4), (a * 3.8, 25)], 1.4, 1, 1.6, 'iron'); g.box(0, 17, 1.4, 6, 1.4, 'iron', z=a * 3.8)
    g.box(0, 22, 8.4, 1.2, 8.4, 'bronze'); g.box(0, 17, 5, 5.2, 5, 'ember'); g.box(0, 20, 4, 5.4, 4, 'home'); g.box(.4, 24.6, 2.6, 4, 2.6, 'heat'); g.seg((-1.4, 24), (-2, 28.4), 1.5, 1.5, 'home'); return g.seg((1.2, 27), (.2, 31.4), 1.3, 1.3, 'home')
def skillet():
    g = Gift(); g.box(0, -6, 2, 14, 1.5, 'iron'); g.box(0, -4.4, 2.5, 9, 2, 'leather'); g.box(0, -7.4, 3, 2, 1.6, 'bronze'); g.box(0, 7, 3, 4, 2, 'iron')
    for rad, m, d, z in ((8.6, 'iron', 1.6, 0), (8.6, 'bronze', .8, 1.2)):
        y = -rad
        while y < rad - .1: g.box(0, 18.6 + y, 2 * math.sqrt(max(.5, rad * rad - (y + .8) ** 2)), 1.61, d, m, z=z); y += 1.6
    y = -7
    while y < 6.9: g.box(0, 18.6 + y, 2 * math.sqrt(max(.5, 49 - (y + .7) ** 2)), 1.41, 1.2, 'dark', z=1.3); y += 1.4
    for x, y, w in ((-1, 19, 6), (1.6, 17, 4)): g.box(x, y - w / 2, w, w * .8, .8, 'feather', z=2)
    g.box(-.8, 18.2, 2.6, 2.2, 1.6, 'sun', z=2.3); return g
def eternal_flame():
    g = Gift(); g.box(0, -3, 8, 1.4, 8, 'stone'); g.box(0, -1.8, 3.4, 4, 3.4, 'stone'); g.box(0, 2, 7, 1.6, 7, 'bronze'); g.box(0, 3.4, 10, 2.6, 10, 'bronze'); g.box(0, 5.2, 10.8, 1, 10.8, 'gold'); g.box(0, 5.6, 8, 1, 8, 'ember')
    g.box(0, 6, 6.4, 4, 6.4, 'ember'); g.box(0, 8.6, 5, 4.4, 5, 'home'); g.box(.5, 12, 3.2, 4, 3.2, 'heat'); g.box(.2, 15.4, 1.7, 3.4, 1.7, 'heat'); g.both(lambda k: g.seg((k * 2.8, 8), (k * 3.9, 13.6), 1.9, 1.9, 'home')); [g.seg((x, 8), (x * 1.3, 12), 1.5, 1.5, 'ember', z) for x, z in ((-1.5, 3), (1.6, 3.1), (1.4, -3))]; return g

GIFTS = {
 'keraunos': (keraunos, 'Keraunos', 'zeus'), 'tempest_sickle': (tempest_sickle, 'Tempest Sickle', 'zeus'), 'storm_feather': (storm_feather, 'Storm Feather', 'zeus'),
 'tidebreaker': (tidebreaker, 'Tidebreaker', 'poseidon'), 'coral_blade': (coral_blade, 'Coral Blade', 'poseidon'), 'tritons_conch': (tritons_conch, "Triton's Conch", 'poseidon'),
 'soul_reaper': (soul_reaper, 'Soul Reaper', 'hades'), 'bident': (bident, 'Bident of the Underworld', 'hades'), 'helm_of_darkness': (helm_of_darkness, 'Helm of Darkness', 'hades'),
 'warbringer': (warbringer, 'Warbringer', 'ares'), 'drakon_spear': (drakon_spear, 'Drakon Spear', 'ares'), 'girdle_of_war': (girdle_of_war, 'Girdle of War', 'ares'),
 'pallas_spear': (pallas_spear, 'Pallas Spear', 'athena'), 'gorgon_aegis': (gorgon_aegis, 'Gorgon Aegis', 'athena'), 'olive_wreath': (olive_wreath, 'Olive Wreath', 'athena'),
 'volcano_hammer': (volcano_hammer, 'Volcano Hammer', 'hephaestus'), 'furnace_blade': (furnace_blade, 'Furnace Blade', 'hephaestus'), 'ember_of_lemnos': (ember_of_lemnos, 'Ember of Lemnos', 'hephaestus'),
 'peacock_scepter': (peacock_scepter, 'Peacock Scepter', 'hera'), 'argus_blade': (argus_blade, 'Argus Blade', 'hera'), 'hesperides_apple': (hesperides_apple, 'Apple of the Hesperides', 'hera'),
 'harvest_flail': (harvest_flail, 'Harvest Flail', 'demeter'), 'briar_staff': (briar_staff, 'Briar Staff', 'demeter'), 'cornucopia': (cornucopia, 'Cornucopia', 'demeter'),
 'sunbow': (sunbow, 'Sunbow', 'apollo'), 'golden_lyre': (golden_lyre, 'Golden Lyre', 'apollo'), 'sun_disc': (sun_disc, 'Sun Disc', 'apollo'),
 'moonbow': (moonbow, 'Moonbow', 'artemis'), 'moonfang': (moonfang, 'Moonfang', 'artemis'), 'silver_stag': (silver_stag, 'Silver Stag', 'artemis'),
 'rose_whip': (rose_whip, 'Rose Whip', 'aphrodite'), 'heartpiercer': (heartpiercer, 'Heartpiercer', 'aphrodite'), 'mirror_of_aphrodite': (mirror_of_aphrodite, 'Mirror of Aphrodite', 'aphrodite'),
 'caduceus': (caduceus, 'Caduceus', 'hermes'), 'harpe_of_hermes': (harpe_of_hermes, 'Harpe of Hermes', 'hermes'), 'talaria': (talaria, 'Talaria', 'hermes'),
 'thyrsus': (thyrsus, 'Thyrsus', 'dionysus'), 'panther_claws': (panther_claws, 'Panther Claws', 'dionysus'), 'endless_kylix': (endless_kylix, 'Endless Kylix', 'dionysus'),
 'hearthkeeper': (hearthkeeper, 'Hearthkeeper', 'hestia'), 'skillet': (skillet, 'Skillet of Hestia', 'hestia'), 'eternal_flame': (eternal_flame, 'Eternal Flame', 'hestia')}
RELICS = ('storm_feather', 'tritons_conch', 'helm_of_darkness', 'girdle_of_war', 'olive_wreath', 'ember_of_lemnos', 'hesperides_apple', 'cornucopia', 'sun_disc', 'silver_stag', 'mirror_of_aphrodite', 'talaria', 'endless_kylix', 'eternal_flame')
BOWS = ('sunbow', 'moonbow')

def both_hands(third, first):
    """The same pose for either hand."""
    out = {}
    for name, (rot, move, size) in (('thirdperson', third), ('firstperson', first)):
        out[name + '_righthand'] = {'rotation': rot, 'translation': move, 'scale': [size] * 3}
        out[name + '_lefthand'] = {'rotation': [rot[0], -rot[1], -rot[2]], 'translation': move, 'scale': [size] * 3}
    return out
HOLD = both_hands(([0, -90, -35], [0, 3, 2.6], .85), ([0, -90, -20], [1.8, 1.9, 0], .44))
SMALL = both_hands(([90, 180, 0], [0, 3.5, 2], .5), ([0, -20, 0], [1.6, 2.6, 0], .34))
SHIELD = both_hands(([90, 180, 0], [0, 4, 1], .9), ([0, -12, 6], [1, 1.6, 0], .42))
BOW = both_hands(([0, -90, 90], [0, 2, 1], .8), ([0, 96, -6], [1.2, 2.4, 0], .5)); BOW['thirdperson_lefthand'] = BOW['thirdperson_righthand']; BOW['firstperson_lefthand'] = BOW['firstperson_righthand']

def model(name):
    parts = GIFTS[name][0]().parts; els = []
    for n, (x0, y0, z0, x1, y1, z1, mat, rz, at) in enumerate(parts):
        r = random.Random(n * 7 + len(name)); f = {}
        for side, (w, h) in {'north': (x1 - x0, y1 - y0), 'south': (x1 - x0, y1 - y0), 'east': (z1 - z0, y1 - y0), 'west': (z1 - z0, y1 - y0), 'up': (x1 - x0, z1 - z0), 'down': (x1 - x0, z1 - z0)}.items():
            w, h = min(16, max(.5, w)), min(16, max(.5, h)); u, v = r.randint(0, int(16 - w)), r.randint(0, int(16 - h)); f[side] = {'uv': [u, v, round(u + w, 2), round(v + h, 2)], 'texture': '#' + mat}
        e = {'from': [round(x0 + 8, 3), round(y0, 3), round(z0 + 8, 3)], 'to': [round(x1 + 8, 3), round(y1, 3), round(z1 + 8, 3)], 'faces': f}
        if rz % 360: e['rotation'] = {'origin': [round(at[0] + 8, 3), round(at[1], 3), 8], 'axis': 'z', 'angle': round((rz + 180) % 360 - 180, 2)}
        if MATS[mat][2]: e['light_emission'] = 15; e['shade_direction_override'] = 'up'
        assert min(e['from']) >= -17 and max(e['to']) <= 33, (name, n, e['from'], e['to'])
        e['from'] = [max(-16, v) for v in e['from']]; e['to'] = [min(32, v) for v in e['to']]        # the most the game allows
        els.append(e)
    used = sorted({p[6] for p in parts})
    return {'textures': {m: 'godborn:item/gift/' + m for m in used} | {'particle': 'godborn:item/gift/' + used[0]}, 'elements': els,
            'display': SMALL if name in RELICS else SHIELD if name == 'gorgon_aegis' else BOW if name in BOWS else HOLD}

def js(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True); json.dump(data, open(path, 'w'), indent=1)
if __name__ == '__main__':
    os.makedirs(f'{A}/textures/item/gift', exist_ok=True)
    for m in MATS: texture(m).save(f'{A}/textures/item/gift/{m}.png')
    lang = json.load(open(f'{A}/lang/en_us.json'))
    for n, (_, title, god) in GIFTS.items():
        js(f'{A}/models/item/{n}_in_hand.json', model(n)); js(f'{A}/models/item/{n}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'godborn:item/' + n}})
        js(f'{A}/items/{n}.json', {'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context', 'cases': [{'when': ['gui', 'ground', 'fixed', 'on_shelf'], 'model': {'type': 'minecraft:model', 'model': 'godborn:item/' + n}}],
            'fallback': {'type': 'minecraft:model', 'model': f'godborn:item/{n}_in_hand'}}})
        Image.open(f'{ICONS}/{n}.png').save(f'{A}/textures/item/{n}.png'); lang['item.godborn.' + n] = title
    js(f'{A}/lang/en_us.json', lang)
    js(f'{R}/data/minecraft/tags/item/swords.json', {'values': ['godborn:' + n for n in GIFTS if n not in RELICS]})
