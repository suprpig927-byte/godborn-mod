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
        'wisdom': ((140, 255, 190), .08, 1), 'ember': ((255, 142, 40), .16, 1), 'heat': ((255, 222, 110), .1, 1)}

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

W = '+ '        # how each gift is described in its tooltip: hit, then use
GIFTS = {
 'keraunos': (keraunos, 'Keraunos', 'zeus'), 'tempest_sickle': (tempest_sickle, 'Tempest Sickle', 'zeus'), 'storm_feather': (storm_feather, 'Storm Feather', 'zeus'),
 'tidebreaker': (tidebreaker, 'Tidebreaker', 'poseidon'), 'coral_blade': (coral_blade, 'Coral Blade', 'poseidon'), 'tritons_conch': (tritons_conch, "Triton's Conch", 'poseidon'),
 'soul_reaper': (soul_reaper, 'Soul Reaper', 'hades'), 'bident': (bident, 'Bident of the Underworld', 'hades'), 'helm_of_darkness': (helm_of_darkness, 'Helm of Darkness', 'hades'),
 'warbringer': (warbringer, 'Warbringer', 'ares'), 'drakon_spear': (drakon_spear, 'Drakon Spear', 'ares'), 'girdle_of_war': (girdle_of_war, 'Girdle of War', 'ares'),
 'pallas_spear': (pallas_spear, 'Pallas Spear', 'athena'), 'gorgon_aegis': (gorgon_aegis, 'Gorgon Aegis', 'athena'), 'olive_wreath': (olive_wreath, 'Olive Wreath', 'athena'),
 'volcano_hammer': (volcano_hammer, 'Volcano Hammer', 'hephaestus'), 'furnace_blade': (furnace_blade, 'Furnace Blade', 'hephaestus'), 'ember_of_lemnos': (ember_of_lemnos, 'Ember of Lemnos', 'hephaestus')}
RELICS = ('storm_feather', 'tritons_conch', 'helm_of_darkness', 'girdle_of_war', 'olive_wreath', 'ember_of_lemnos')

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
            'display': SMALL if name in RELICS else SHIELD if name == 'gorgon_aegis' else HOLD}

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
