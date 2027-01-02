"""Draws every texture and writes the block, item, recipe and loot files. Run it again after changing something."""
import json, math, os, random
from PIL import Image, ImageDraw
R = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources')
A, D, MC = f'{R}/assets/godborn', f'{R}/data/godborn', f'{R}/data/minecraft'
def js(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True); json.dump(data, open(path, 'w'), indent=2)
def png(path, img):
    path = f'{A}/textures/{path}.png'; os.makedirs(os.path.dirname(path), exist_ok=True); img.save(path)
def clamp(v): return max(0, min(255, int(v)))
def shade(c, k): return tuple(clamp(x * k) for x in c[:3]) + (255,)
def noise(c, amt, seed, w=16, h=16):
    r = random.Random(seed); im = Image.new('RGBA', (w, h))
    for x in range(w):
        for y in range(h): im.putpixel((x, y), shade(c, 1 + r.uniform(-amt, amt)))
    return im

# ---------------------------------------------------------------- blocks
M = (232, 228, 220); V = (196, 192, 190)
def veins(im, seed, n=2):
    r = random.Random(seed)
    for _ in range(n):
        x, y = r.randrange(16), 0
        while y < 16:
            im.putpixel((x % 16, y), V + (255,)); x += r.choice((-1, 0, 1, 1)); y += 1
    return im
marble = veins(noise(M, .018, 1), 5); png('block/marble', marble)
b = veins(noise(M, .02, 2), 9, 1)
for y in range(16):
    for x in range(16):
        row = y // 8; joint = (x + (8 if row else 0)) % 16
        if y % 8 == 7 or joint == 15: b.putpixel((x, y), shade((178, 172, 164), 1))
        elif y % 8 == 0 or joint == 0: b.putpixel((x, y), shade((246, 243, 237), 1))
png('block/marble_bricks', b)
s = Image.new('RGBA', (16, 16))
for x in range(16):
    k = [.80, .97, 1.05, .93][x % 4]
    for y in range(16): s.putpixel((x, y), shade(M, k + random.Random(x * 99 + y).uniform(-.012, .012)))
png('block/marble_pillar_side', s)
t = noise(M, .018, 3); d = ImageDraw.Draw(t)
d.rectangle((0, 0, 15, 15), outline=shade(M, .8)); d.rectangle((3, 3, 12, 12), outline=shade(M, .87)); d.rectangle((6, 6, 9, 9), fill=shade(M, .92)); png('block/marble_pillar_top', t)
T = (201, 106, 62); r = Image.new('RGBA', (16, 16)); rnd = random.Random(4)
tone = {(c, w): rnd.uniform(.92, 1.08) for c in range(4) for w in range(2)}
for x in range(16):
    for y in range(16):
        k = [.78, 1.06, 1.14, .94][x % 4] * tone[(x // 4, y // 8)]
        if y % 8 == 7: k *= .68
        if y % 8 == 0: k *= 1.07
        r.putpixel((x, y), shade(T, k))
png('block/roof_tiles', r)
top = marble.copy(); d = ImageDraw.Draw(top); G = (226, 178, 66)
d.rectangle((0, 0, 15, 15), outline=G + (255,)); d.rectangle((1, 1, 14, 14), outline=shade(G, .7))
d.ellipse((4, 4, 11, 11), fill=(40, 34, 40, 255), outline=shade(G, .9)); d.point([(6, 6), (9, 7), (7, 9)], fill=(110, 220, 230, 255)); png('block/altar_top', top)
side = marble.copy(); d = ImageDraw.Draw(side)
for x0 in (0, 6, 12):                                        # a Greek key pattern
    d.line([(x0, 4), (x0 + 4, 4)], fill=G + (255,)); d.line([(x0 + 4, 4), (x0 + 4, 1)], fill=G + (255,)); d.line([(x0 + 4, 1), (x0 + 1, 1)], fill=G + (255,)); d.point((x0 + 1, 2), fill=G + (255,))
d.line([(0, 5), (15, 5)], fill=shade(G, .65)); png('block/altar_side', side)

# ---------------------------------------------------------------- symbols: draw big shapes, then shrink them to crisp pixels
def symbol(size, color, draw, scale=8):
    big = Image.new('L', (size * scale, size * scale)); dr = ImageDraw.Draw(big); u = size * scale / 32
    class P:
        def poly(s, pts, f=255): dr.polygon([(x * u, y * u) for x, y in pts], fill=f)
        def oval(s, x0, y0, x1, y1, f=255): dr.ellipse((x0 * u, y0 * u, x1 * u, y1 * u), fill=f)
        def box(s, x0, y0, x1, y1, f=255): dr.rectangle((x0 * u, y0 * u, x1 * u, y1 * u), fill=f)
        def line(s, pts, w, f=255): dr.line([(x * u, y * u) for x, y in pts], fill=f, width=int(w * u), joint='curve')
    draw(P()); m = big.resize((size, size), Image.BOX).point(lambda v: 255 if v > 110 else 0); im = Image.new('RGBA', (size, size)); px = m.load()
    on = lambda x, y: 0 <= x < size and 0 <= y < size and px[x, y] > 0
    for x in range(size):
        for y in range(size):
            if on(x, y):
                k = 1.18 - .5 * y / size
                if not on(x - 1, y) or not on(x, y - 1): k += .28
                elif not on(x + 1, y) or not on(x, y + 1): k -= .25
                im.putpixel((x, y), shade(color, k))
            elif any(on(x + a, y + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): im.putpixel((x, y), (18, 16, 24, 255))
    return im
def bolt(p): p.poly([(19, 1), (6, 18), (14, 18), (10, 31), (26, 12), (17, 12), (23, 1)])
def trident(p):
    p.line([(16, 6), (16, 31)], 3); p.line([(6, 7), (6, 14), (10, 18), (22, 18), (26, 14), (26, 7)], 3)
    for x in (6, 16, 26): p.poly([(x - 4, 9), (x, 1), (x + 4, 9)])
def helm(p):
    p.poly([(6, 14), (8, 7), (13, 3), (19, 3), (24, 7), (26, 14), (26, 29), (19, 31), (18, 19), (14, 19), (13, 31), (6, 29)])
    p.poly([(9, 15), (15, 17), (14, 20), (9, 19)], 0); p.poly([(23, 15), (17, 17), (18, 20), (23, 19)], 0); p.poly([(5, 10), (1, 3), (9, 7)]); p.poly([(27, 10), (31, 3), (23, 7)])
def spear(p):
    p.line([(5, 29), (23, 9)], 3); p.poly([(19, 8), (30, 1), (25, 14)]); p.line([(27, 29), (9, 9)], 3); p.poly([(13, 8), (2, 1), (7, 14)])
def owl(p):
    p.oval(6, 5, 26, 31); p.poly([(6, 12), (5, 1), (14, 7)]); p.poly([(26, 12), (27, 1), (18, 7)])
    p.oval(8, 9, 15.5, 16.5, 0); p.oval(16.5, 9, 24, 16.5, 0); p.oval(10.3, 11.3, 13.4, 14.4); p.oval(18.6, 11.3, 21.7, 14.4); p.poly([(14, 17), (18, 17), (16, 21)], 0)
    for y in (23, 27): p.line([(11, y), (13, y + 1.5), (16, y), (19, y + 1.5), (21, y)], 1.2, 0)
def hammer(p):
    p.line([(8, 29), (19, 13)], 4); p.poly([(10, 7), (17, 1), (30, 12), (24, 19)])
for name, color, f in (('zeus', (255, 214, 70), bolt), ('poseidon', (70, 176, 226), trident), ('hades', (158, 98, 220), helm),
                       ('ares', (222, 66, 56), spear), ('athena', (196, 208, 228), owl), ('hephaestus', (238, 134, 52), hammer)):
    png(f'gui/{name}', symbol(32, color, f))
RED, GRN, BLU, GLD = (226, 92, 80), (112, 202, 108), (92, 186, 234), (244, 196, 82)
def sword(p): p.line([(7, 25), (27, 5)], 5); p.line([(6, 17), (15, 26)], 4)
def swords(p): p.line([(5, 27), (27, 5)], 4); p.line([(27, 27), (5, 5)], 4)
def skull(p): p.oval(4, 2, 28, 24); p.box(10, 20, 22, 30); p.oval(8, 10, 14, 17, 0); p.oval(18, 10, 24, 17, 0)
def heart(p): p.oval(2, 4, 17, 19); p.oval(15, 4, 30, 19); p.poly([(3, 14), (29, 14), (16, 30)])
def shield(p): p.poly([(4, 4), (28, 4), (28, 17), (16, 31), (4, 17)]); p.oval(11, 9, 21, 19, 0)
def drop(p): p.poly([(16, 1), (26, 18), (6, 18)]); p.oval(5, 11, 27, 31)
def boot(p): p.poly([(8, 2), (19, 2), (19, 18), (29, 22), (29, 29), (8, 29)])
def wing(p): p.poly([(3, 27), (6, 9), (29, 3), (24, 11), (26, 13), (19, 18), (20, 21), (12, 23), (12, 27)])
def dodge(p): p.poly([(4, 6), (16, 16), (4, 26)]); p.poly([(16, 6), (28, 16), (16, 26)])
def sun(p):
    p.oval(9, 9, 23, 23)
    for i in range(8): a = i * math.pi / 4; p.line([(16 + 9 * math.cos(a), 16 + 9 * math.sin(a)), (16 + 15 * math.cos(a), 16 + 15 * math.sin(a))], 3.5)
def glass(p): p.poly([(5, 3), (27, 3), (18, 16), (27, 29), (5, 29), (14, 16)])
def wreath(p): p.oval(3, 3, 29, 31); p.oval(10, 8, 22, 24, 0); p.box(12, 0, 20, 13, 0)
for name, color, f in (('might', RED, sword), ('fury', RED, swords), ('monster_slayer', RED, skull), ('vitality', GRN, heart), ('bronze_skin', GRN, shield),
                       ('ichor', GRN, drop), ('swiftness', BLU, boot), ('winged_sandals', BLU, wing), ('reflexes', BLU, dodge), ('divinity', GLD, sun), ('focus', GLD, glass), ('favored', GLD, wreath)):
    png(f'gui/skill_{name}', symbol(16, color, f))
# items
def horn(p): p.poly([(4, 27), (4, 17), (14, 15), (21, 10), (25, 1), (29, 12), (24, 22), (14, 28)])
def idol(p): p.oval(8, 10, 24, 30); p.poly([(9, 15), (2, 11), (2, 2), (7, 8), (13, 11)]); p.poly([(23, 15), (30, 11), (30, 2), (25, 8), (19, 11)]); p.box(11, 16, 14, 19, 0); p.box(18, 16, 21, 19, 0)
def egg(p): p.oval(6, 2, 26, 30)
png('item/minotaur_horn', symbol(16, (226, 212, 184), horn)); png('item/bull_idol', symbol(16, (236, 180, 62), idol))
e = symbol(16, (122, 78, 50), egg); [e.putpixel(q, (226, 212, 184, 255)) for q in ((6, 5), (9, 4), (7, 9), (10, 11), (5, 11))]; png('item/minotaur_spawn_egg', e)
ax = symbol(16, (128, 86, 50), lambda p: p.line([(3, 29), (27, 5)], 4))
ax.alpha_composite(symbol(16, (206, 176, 104), lambda p: (p.poly([(9, 1), (21, 9), (14, 17), (5, 15), (3, 8)]), p.poly([(31, 23), (23, 11), (15, 18), (17, 27), (24, 29)])))); png('item/labrys', ax)

# ---------------------------------------------------------------- the finished art replaces the simple drawings above
def symbol_png(name, im): png('item/' + name, im)
ART = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'art')
for kind in ('block', 'gui', 'entity'):
    for f in sorted(os.listdir(f'{ART}/{kind}')): png(f'{kind}/{f[:-4]}', Image.open(f'{ART}/{kind}/{f}').convert('RGBA'))
def olives(p): p.oval(3, 12, 16, 27); p.oval(15, 8, 28, 23); p.line([(8, 13), (16, 4), (22, 9)], 2)
def bottle(p): p.box(13, 2, 19, 10); p.poly([(13, 9), (19, 9), (25, 16), (25, 30), (7, 30), (7, 16)])
def jug(p): p.box(11, 3, 21, 7); p.oval(6, 6, 26, 30); p.line([(24, 9), (29, 14), (24, 20)], 2.5)
def cake(p): p.poly([(16, 4), (30, 16), (16, 28), (2, 16)])
def loaf(p): p.oval(3, 8, 29, 27)
def eye(p): p.oval(3, 6, 29, 27); p.oval(11, 10, 22, 22, 0); p.oval(14, 13, 19, 19)
symbol_png('olives', symbol(16, (128, 158, 70), olives)); symbol_png('olive_oil', symbol(16, (222, 196, 84), bottle)); symbol_png('wine', symbol(16, (142, 62, 128), jug))
symbol_png('baklava', symbol(16, (226, 164, 78), cake)); symbol_png('heros_loaf', symbol(16, (214, 142, 74), loaf)); symbol_png('cyclops_eye', symbol(16, (244, 226, 190), eye))
def dates(p): p.oval(3, 13, 13, 29); p.oval(12, 15, 21, 31); p.oval(19, 12, 29, 28); p.line([(8, 14), (16, 4), (24, 13)], 2); p.line([(16, 4), (16, 15)], 2)
def spice(p): p.poly([(16, 5), (29, 24), (3, 24)]); p.box(2, 24, 30, 29)
def stinger(p): p.poly([(4, 30), (3, 18), (10, 8), (22, 2), (30, 3), (20, 9), (15, 18), (14, 29)])
def blade(p): p.poly([(8, 20), (13, 9), (22, 3), (31, 1), (27, 10), (20, 17), (13, 23)]); p.line([(6, 15), (17, 26)], 4)
symbol_png('dates', symbol(16, (150, 82, 48), dates)); symbol_png('honeyed_dates', symbol(16, (236, 166, 62), dates)); symbol_png('sun_spice', symbol(16, (236, 112, 48), spice)); symbol_png('scorpion_stinger', symbol(16, (244, 170, 70), stinger))
k = symbol(16, (104, 80, 92), lambda p: p.line([(3, 29), (12, 20)], 4)); k.alpha_composite(symbol(16, (170, 220, 110), blade)); symbol_png('venom_blade', k)
for n, c, dots in (('giant_scorpion_spawn_egg', (92, 72, 86), (244, 170, 70, 255)), ('scorpling_spawn_egg', (150, 116, 110), (244, 170, 70, 255)), ('cyclops_spawn_egg', (206, 152, 120), (84, 56, 44, 255)), ('townsfolk_spawn_egg', (252, 244, 230), (232, 92, 120, 255))):
    e = symbol(16, c, egg); [e.putpixel(q, dots) for q in ((6, 5), (9, 4), (7, 9), (10, 11), (5, 11))]; symbol_png(n, e)

# ---------------------------------------------------------------- blockstates, models, items
g = 'godborn:block/'
def cube(n): js(f'{A}/models/block/{n}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': g + n}}); js(f'{A}/blockstates/{n}.json', {'variants': {'': {'model': g + n}}})
PLAIN = ['desert_plaster', 'desert_brick', 'plaster', 'scorched_plaster', 'fieldstone', 'paving', 'frieze']
for n in ['marble', 'marble_bricks', 'roof_tiles', 'teal_tiles'] + PLAIN: cube(n)
def stairs(n, tex):
    for suf, par in (('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')):
        js(f'{A}/models/block/{n}{suf}.json', {'parent': 'minecraft:block/' + par, 'textures': {k: g + tex for k in ('bottom', 'top', 'side')}})
    v = {}; rot = {'east': 0, 'south': 90, 'west': 180, 'north': 270}
    for f, y in rot.items():
        for half in ('bottom', 'top'):
            for shape in ('straight', 'inner_left', 'inner_right', 'outer_left', 'outer_right'):
                yy = y
                if half == 'bottom' and shape.endswith('left'): yy += 270
                if half == 'top' and shape.endswith('right'): yy += 90
                yy %= 360; m = {'model': g + n + ('' if shape == 'straight' else '_' + shape.split('_')[0])}
                if half == 'top': m['x'] = 180
                if yy: m['y'] = yy
                if half == 'top' or yy: m['uvlock'] = True
                v[f'facing={f},half={half},shape={shape}'] = m
    js(f'{A}/blockstates/{n}.json', {'variants': v})
def slab(n, full):
    for suf in ('', '_top'): js(f'{A}/models/block/{n}{suf}.json', {'parent': 'minecraft:block/slab' + suf, 'textures': {k: g + full for k in ('bottom', 'top', 'side')}})
    js(f'{A}/blockstates/{n}.json', {'variants': {'type=bottom': {'model': g + n}, 'type=top': {'model': g + n + '_top'}, 'type=double': {'model': g + full}}})
stairs('marble_stairs', 'marble'); stairs('roof_tile_stairs', 'roof_tiles'); slab('marble_slab', 'marble'); slab('roof_tile_slab', 'roof_tiles'); slab('paving_slab', 'paving'); slab('teal_tile_slab', 'teal_tiles')
for suf in ('', '_horizontal'): js(f'{A}/models/block/marble_pillar{suf}.json', {'parent': 'minecraft:block/cube_column' + suf, 'textures': {'end': g + 'marble_pillar_top', 'side': g + 'marble_pillar_side'}})
js(f'{A}/blockstates/marble_pillar.json', {'variants': {'axis=y': {'model': g + 'marble_pillar'}, 'axis=z': {'model': g + 'marble_pillar_horizontal', 'x': 90}, 'axis=x': {'model': g + 'marble_pillar_horizontal', 'x': 90, 'y': 90}}})
def el(a, b, side, uv, top='#top'):
    f = {k: {'texture': side, 'uv': uv} for k in ('north', 'south', 'east', 'west')}; f['up'] = {'texture': top}; f['down'] = {'texture': '#stone'}; return {'from': a, 'to': b, 'faces': f}
js(f'{A}/models/block/altar.json', {'parent': 'minecraft:block/block', 'textures': {'top': g + 'altar_top', 'trim': g + 'altar_side', 'stone': g + 'marble', 'column': g + 'marble_pillar_side', 'particle': g + 'marble'},
    'elements': [el([1, 0, 1], [15, 3, 15], '#stone', [1, 8, 15, 11], '#stone'), el([3, 3, 3], [13, 11, 13], '#column', [3, 3, 13, 11], '#stone'), el([0, 11, 0], [16, 15, 16], '#trim', [0, 1, 16, 5])]})
js(f'{A}/blockstates/altar.json', {'variants': {'': {'model': g + 'altar'}}})
# things that face a direction; they're drawn facing south
TURN = {'south': 0, 'west': 90, 'north': 180, 'east': 270}
def turned(m, f): return {'model': g + m, **({'y': TURN[f]} if TURN[f] else {})}
def part(a, b, tex, front=None, uv=None):
    f = {k: {'texture': tex} for k in ('north', 'south', 'east', 'west', 'up', 'down')}
    if front: f['south'] = {'texture': front, 'uv': uv or [0, 0, 16, 16]}
    return {'from': a, 'to': b, 'faces': f}
SHOPS = ['bakery', 'olive_press', 'winery', 'mill', 'beekeeper', 'stable', 'caravan', 'spice', 'glass', 'dye']
for n in SHOPS:
    js(f'{A}/models/block/{n}_sign.json', {'parent': 'minecraft:block/block', 'textures': {'front': g + n + '_sign', 'wood': g + 'wood', 'particle': g + 'wood'},
        'elements': [part([0, 0, 0.5], [16, 16, 2], '#wood', '#front')]})
    js(f'{A}/blockstates/{n}_sign.json', {'variants': {f'facing={f}': turned(n + '_sign', f) for f in TURN}})
GODS = ['zeus', 'poseidon', 'hades', 'ares', 'athena', 'hephaestus', 'hera', 'demeter', 'apollo', 'artemis', 'aphrodite', 'hermes', 'dionysus', 'hestia']
for n in GODS:
    js(f'{A}/models/block/patron_banner_{n}.json', {'parent': 'minecraft:block/block', 'textures': {'front': g + 'patron_banner_' + n, 'gold': g + 'gold', 'particle': g + 'gold'},
        'elements': [{'from': [1, -12, 1], 'to': [15, 15, 1.5], 'faces': {'south': {'texture': '#front', 'uv': [0, 0, 8, 16]}, 'north': {'texture': '#front', 'uv': [8, 0, 0, 16]}}}, part([-1, 14, 0.5], [17, 15.5, 2], '#gold')]})
    js(f'{A}/models/block/patron_statue_{n}.json', {'parent': 'minecraft:block/block', 'textures': {'gold': g + 'gold', 'mark': g + 'patron_statue_' + n, 'stone': g + 'marble', 'particle': g + 'gold'}, 'elements': [
        part([1, 0, 1], [15, 4, 15], '#stone'), part([4.5, 4, 5.5], [7.5, 13, 10.5], '#gold'), part([8.5, 4, 5.5], [11.5, 13, 10.5], '#gold'), part([4, 11, 5], [12, 16, 11], '#gold'),
        part([4, 16, 5], [12, 23, 11], '#gold', '#mark'), part([5, 23, 5], [11, 29, 11], '#gold'), part([4.5, 27, 4.5], [11.5, 30, 11.5], '#gold'), part([1, 15, 6], [4, 23, 10], '#gold'), part([12, 20, 6], [15, 30, 10], '#gold'),
        part([13, 4, 7], [14, 32, 9], '#gold')]})
for n in ('patron_banner', 'patron_statue'): js(f'{A}/blockstates/{n}.json', {'variants': {f'facing={f},god={x}': turned(f'{n}_{x}', f) for f in TURN for x in GODS}})
js(f'{A}/models/block/notice_board.json', {'parent': 'minecraft:block/block', 'textures': {'front': g + 'notice_board', 'wood': g + 'wood', 'roof': g + 'roof_tiles', 'particle': g + 'wood'}, 'elements': [
    part([-6, 0, 7], [-4, 26, 9], '#wood'), part([20, 0, 7], [22, 26, 9], '#wood'), part([-6, 8, 7.5], [22, 24, 8.5], '#wood', '#front'), part([-8, 25, 4], [24, 27, 12], '#roof'), part([-8, 27, 6], [24, 29, 10], '#roof')]})
js(f'{A}/blockstates/notice_board.json', {'variants': {f'facing={f}': turned('notice_board', f) for f in TURN}})
TOWN = [n + '_sign' for n in SHOPS] + ['patron_banner', 'patron_statue', 'notice_board']
FOOD = ['olives', 'olive_oil', 'wine', 'baklava', 'heros_loaf', 'dates', 'honeyed_dates', 'sun_spice']
blocks = ['altar', 'marble', 'marble_bricks', 'marble_pillar', 'marble_stairs', 'marble_slab', 'roof_tiles', 'roof_tile_stairs', 'roof_tile_slab', 'paving_slab', 'teal_tiles', 'teal_tile_slab'] + PLAIN + TOWN
for n in blocks: js(f'{A}/items/{n}.json', {'model': {'type': 'minecraft:model', 'model': g + n + ('_athena' if n.startswith('patron') else '')}})
SHIPS = {'fishing_skiff': 'Fishing Skiff', 'merchant_ship': 'Merchant Ship', 'war_trireme': 'War Trireme', 'argo': 'The Argo', 'charons_ferry': "Charon's Ferry", 'poseidons_chariot': "Poseidon's Chariot"}
ITEMS = ['bull_idol', 'minotaur_horn', 'minotaur_spawn_egg', 'labrys', 'cyclops_eye', 'cyclops_spawn_egg', 'townsfolk_spawn_egg', 'scorpion_stinger', 'venom_blade', 'giant_scorpion_spawn_egg', 'scorpling_spawn_egg'] + FOOD + list(SHIPS)
for n in ITEMS:
    js(f'{A}/items/{n}.json', {'model': {'type': 'minecraft:model', 'model': 'godborn:item/' + n}})
    js(f'{A}/models/item/{n}.json', {'parent': 'minecraft:item/' + ('handheld' if n in ('labrys', 'venom_blade') else 'generated'), 'textures': {'layer0': 'godborn:item/' + n}})
title = lambda n: n.replace('_', ' ').title()
lang = {f'block.godborn.{n}': title(n) for n in blocks}
lang.update({f'item.godborn.{n}': title(n) for n in ITEMS})
lang.update({'block.godborn.altar': 'Altar of the Gods', 'entity.godborn.minotaur': 'The Minotaur', 'entity.godborn.cyclops': 'The Cyclops', 'entity.godborn.townsfolk': 'Townsperson', 'entity.godborn.giant_scorpion': 'The Giant Scorpion', 'entity.godborn.scorpling': 'Scorpling', 'item.godborn.heros_loaf': "Hero's Loaf", 'item.godborn.cyclops_eye': "Cyclops' Eye", 'itemGroup.godborn': 'Godborn', 'key.category.godborn.godborn': 'Godborn',
             'key.godborn.menu': 'Godborn Menu', 'key.godborn.power_1': 'First Power', 'key.godborn.power_2': 'Second Power'})
import shutil
for n in SHIPS: shutil.copy(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'art', 'item', n + '.png'), f'{A}/textures/item/{n}.png')
for n, t in SHIPS.items(): lang['item.godborn.' + n] = lang['entity.godborn.' + n] = t
js(f'{A}/lang/en_us.json', lang)

# ---------------------------------------------------------------- recipes, loot, tags, world
it = 'minecraft:'; gb = 'godborn:'
def shaped(n, pat, key, count=1, cat='building'): js(f'{D}/recipe/{n}.json', {'type': it + 'crafting_shaped', 'category': cat, 'key': key, 'pattern': pat, 'result': {'count': count, 'id': gb + n}})
shaped('marble', ['CCC', 'CQC', 'CCC'], {'C': it + 'calcite', 'Q': it + 'quartz'}, 8)
shaped('marble_bricks', ['##', '##'], {'#': gb + 'marble'}, 4)
shaped('marble_pillar', ['#', '#'], {'#': gb + 'marble'}, 2)
shaped('roof_tiles', ['TTT', 'TBT', 'TTT'], {'T': it + 'terracotta', 'B': it + 'brick'}, 8)
for n, m in (('marble_stairs', 'marble'), ('roof_tile_stairs', 'roof_tiles')): shaped(n, ['#  ', '## ', '###'], {'#': gb + m}, 4)
for n, m in (('marble_slab', 'marble'), ('roof_tile_slab', 'roof_tiles'), ('paving_slab', 'paving'), ('teal_tile_slab', 'teal_tiles')): shaped(n, ['###'], {'#': gb + m}, 6)
for n, m, c in (('marble_bricks', 'marble', 1), ('marble_pillar', 'marble', 1), ('marble_stairs', 'marble', 1), ('marble_slab', 'marble', 2), ('roof_tile_stairs', 'roof_tiles', 1), ('roof_tile_slab', 'roof_tiles', 2), ('paving_slab', 'paving', 2), ('teal_tile_slab', 'teal_tiles', 2)):
    js(f'{D}/recipe/{n}_stonecutting.json', {'type': it + 'stonecutting', 'ingredient': gb + m, 'result': {'count': c, 'id': gb + n}})
shaped('altar', ['GFG', ' Q ', 'QQQ'], {'G': it + 'gold_ingot', 'F': it + 'flint_and_steel', 'Q': [gb + 'marble', gb + 'marble_bricks', it + 'quartz_block']}, 1, 'misc')
shaped('bull_idol', ['B B', 'GLG', ' G '], {'B': it + 'bone', 'G': it + 'gold_ingot', 'L': it + 'leather'}, 1, 'misc')
for n in blocks:
    e = {'type': it + 'item', 'name': gb + n}
    if n.endswith('slab'): e['modifier'] = [{'type': it + 'set_count', 'condition': {'type': it + 'match_block', 'blocks': gb + n, 'state': {'type': 'double'}}, 'count': 2}, {'type': it + 'explosion_decay'}]
    js(f'{D}/loot_table/blocks/{n}.json', {'type': it + 'block', 'pools': [{'rolls': 1, 'entries': [e]}]})
def item(n, w=1, lo=None, hi=None):
    e = {'type': it + 'item', 'name': n, 'weight': w}
    if lo: e['modifier'] = {'type': it + 'set_count', 'count': {'type': it + 'uniform', 'min': lo, 'max': hi}}
    return e
js(f'{D}/loot_table/entities/minotaur.json', {'type': it + 'entity', 'pools': [{'rolls': 1, 'entries': [item(gb + 'labrys')]}, {'rolls': 1, 'entries': [item(gb + 'minotaur_horn', 1, 1, 2)]}, {'rolls': 1, 'entries': [item(it + 'gold_ingot', 1, 6, 14)]}]})
js(f'{D}/loot_table/chests/labyrinth.json', {'type': it + 'chest', 'pools': [{'rolls': {'type': it + 'uniform', 'min': 5, 'max': 8}, 'entries': [
    item(it + 'gold_ingot', 20, 2, 6), item(it + 'bread', 15, 2, 5), item(it + 'honey_bottle', 10, 1, 3), item(it + 'arrow', 15, 6, 16), item(it + 'golden_apple', 8), item(it + 'diamond', 6, 1, 3),
    item(it + 'emerald', 10, 2, 5), item(it + 'bone', 12, 2, 6), item(it + 'book', 8, 1, 3), item(gb + 'bull_idol', 5)]}]})
js(f'{MC}/tags/block/mineable/pickaxe.json', {'values': [gb + n for n in blocks if n not in TOWN or n == 'patron_statue']}); js(f'{MC}/tags/block/mineable/axe.json', {'values': [gb + n for n in TOWN if n != 'patron_statue']})
js(f'{MC}/tags/block/stairs.json', {'values': [gb + 'marble_stairs', gb + 'roof_tile_stairs']}); js(f'{MC}/tags/block/slabs.json', {'values': [gb + 'marble_slab', gb + 'roof_tile_slab', gb + 'paving_slab', gb + 'teal_tile_slab']})
js(f'{MC}/tags/item/axes.json', {'values': [gb + 'labrys']})
js(f'{D}/worldgen/structure/labyrinth.json', {'type': gb + 'labyrinth', 'biomes': '#minecraft:is_overworld', 'spawn_overrides': {'monster': {'bounding_box': 'piece', 'spawns': []}}, 'step': 'surface_structures', 'terrain_adaptation': 'beard_thin'})
js(f'{D}/worldgen/structure_set/labyrinths.json', {'placement': {'type': it + 'random_spread', 'salt': 49120773, 'separation': 12, 'spacing': 32}, 'structures': [{'structure': gb + 'labyrinth', 'weight': 1}]})

# ---------------------------------------------------------------- towns
q = lambda n: it + n
L, W = '#minecraft:logs', '#minecraft:wool'
shaped('fishing_skiff', [' W ', 'PSP', 'PPP'], {'W': W, 'S': q('stick'), 'P': '#minecraft:planks'}, 1, 'misc')
shaped('merchant_ship', ['WWW', 'CSC', 'LLL'], {'W': W, 'C': q('chest'), 'S': gb + 'fishing_skiff', 'L': L}, 1, 'misc')
shaped('war_trireme', ['WWW', 'XSC', 'LLL'], {'W': W, 'X': q('crossbow'), 'C': q('copper_block'), 'S': gb + 'fishing_skiff', 'L': L}, 1, 'misc')
shaped('argo', ['WWW', 'GSB', 'LLL'], {'W': W, 'G': q('gold_block'), 'B': '#minecraft:beds', 'S': gb + 'merchant_ship', 'L': L}, 1, 'misc')
shaped('charons_ferry', ['BBB', 'ASA', 'OOO'], {'B': q('bone_block'), 'A': q('soul_lantern'), 'O': q('crying_obsidian'), 'S': gb + 'fishing_skiff'}, 1, 'misc')
shaped('poseidons_chariot', ['NHN', 'GSG', 'CCC'], {'N': q('nautilus_shell'), 'H': q('heart_of_the_sea'), 'G': q('gold_ingot'), 'C': q('prismarine_crystals'), 'S': gb + 'fishing_skiff'}, 1, 'misc')
def many(n, pat, key, count=1): shaped(n, pat, key, count)
many('plaster', ['CCC', 'CSC', 'CCC'], {'C': q('calcite'), 'S': q('sand')}, 8); many('fieldstone', ['CS', 'SC'], {'C': q('cobblestone'), 'S': q('sandstone')}, 4); many('paving', ['##', '##'], {'#': gb + 'fieldstone'}, 4)
many('desert_plaster', ['SSS', 'SCS', 'SSS'], {'C': q('calcite'), 'S': q('sand')}, 8); many('desert_brick', ['CS', 'SC'], {'C': q('terracotta'), 'S': q('sandstone')}, 4); many('teal_tiles', ['TTT', 'TDT', 'TTT'], {'T': gb + 'roof_tiles', 'D': q('cyan_dye')}, 8)
many('frieze', ['BOB', 'MMM'], {'B': q('blue_dye'), 'O': q('orange_dye'), 'M': gb + 'marble'}, 3)
many('patron_banner', ['GGG', 'WWW', 'WWW'], {'G': q('gold_nugget'), 'W': q('blue_wool')}); many('patron_statue', [' G ', 'GGG', ' M '], {'G': q('gold_block'), 'M': gb + 'marble'}); many('notice_board', ['PPP', 'PBP', 'S S'], {'P': '#minecraft:planks', 'B': q('paper'), 'S': q('stick')})
for n, x in zip(SHOPS, ('bread', 'bowl', 'sweet_berries', 'wheat', 'honeycomb', 'leather', 'saddle', 'sugar', 'glass', 'red_dye')): many(n + '_sign', ['SSS', 'PXP', 'PPP'], {'S': q('stick'), 'P': '#minecraft:planks', 'X': q(x)})
def chest(n, lo, hi, entries): js(f'{D}/loot_table/chests/{n}.json', {'type': q('chest'), 'pools': [{'rolls': {'type': q('uniform'), 'min': lo, 'max': hi}, 'entries': entries}]})
chest('town', 3, 6, [item(q('bread'), 15, 1, 4), item(q('emerald'), 8, 1, 3), item(gb + 'olives', 15, 2, 6), item(q('apple'), 10, 1, 4), item(q('string'), 8, 1, 4), item(q('gold_nugget'), 8, 2, 8), item(q('book'), 5), item(q('leather'), 6, 1, 3)])
chest('temple', 4, 7, [item(q('gold_ingot'), 12, 1, 5), item(q('emerald'), 10, 2, 5), item(q('honey_bottle'), 10, 1, 3), item(gb + 'wine', 6), item(q('golden_apple'), 5), item(q('experience_bottle'), 8, 2, 5), item(q('diamond'), 3, 1, 2), item(gb + 'bull_idol', 2)])
chest('bakery', 3, 6, [item(q('bread'), 15, 2, 6), item(q('wheat'), 15, 4, 12), item(q('sugar'), 8, 2, 6), item(q('egg'), 6, 1, 4), item(gb + 'baklava', 5, 1, 2), item(gb + 'heros_loaf', 2)])
chest('olive_press', 3, 5, [item(gb + 'olives', 15, 4, 12), item(gb + 'olive_oil', 6, 1, 2), item(q('glass_bottle'), 10, 2, 5)])
chest('winery', 3, 5, [item(q('sweet_berries'), 15, 4, 12), item(gb + 'wine', 6, 1, 2), item(q('glass_bottle'), 10, 2, 5)])
chest('granary', 3, 6, [item(q('wheat'), 15, 8, 24), item(q('wheat_seeds'), 12, 6, 16), item(q('hay_block'), 6, 1, 3), item(q('bread'), 6, 1, 3)])
js(f'{D}/loot_table/entities/cyclops.json', {'type': q('entity'), 'pools': [{'rolls': 1, 'entries': [item(gb + 'cyclops_eye')]}, {'rolls': 1, 'entries': [item(q('emerald'), 1, 8, 16)]}, {'rolls': 1, 'entries': [item(q('mutton'), 1, 3, 7)]}, {'rolls': 1, 'entries': [item(q('golden_apple'), 1, 1, 2)]}]})
chest('caravan', 3, 6, [item(gb + 'dates', 15, 3, 8), item(q('leather'), 10, 2, 5), item(q('string'), 10, 2, 6), item(q('saddle'), 3), item(q('emerald'), 8, 2, 5), item(gb + 'sun_spice', 5, 1, 2), item(q('gold_ingot'), 6, 1, 4), item(q('compass'), 3)])
chest('glassworks', 3, 5, [item(q('sand'), 12, 6, 16), item(q('glass'), 15, 4, 12), item(q('glass_bottle'), 10, 2, 6), item(q('tinted_glass'), 4, 1, 4), item(q('spyglass'), 2)])
chest('dye_works', 3, 6, [item(q(c + '_dye'), 10, 3, 8) for c in ('red', 'yellow', 'blue', 'cyan', 'purple', 'orange')] + [item(q('string'), 8, 2, 6)])
chest('spice_market', 3, 5, [item(gb + 'sun_spice', 10, 1, 3), item(gb + 'dates', 15, 3, 8), item(gb + 'honeyed_dates', 6, 1, 2), item(q('emerald'), 6, 1, 3), item(q('sugar'), 10, 3, 8)])
js(f'{D}/loot_table/entities/giant_scorpion.json', {'type': q('entity'), 'pools': [{'rolls': 1, 'entries': [item(gb + 'scorpion_stinger')]}, {'rolls': 1, 'entries': [item(gb + 'venom_blade')]}, {'rolls': 1, 'entries': [item(q('emerald'), 1, 10, 20)]}, {'rolls': 1, 'entries': [item(q('golden_apple'), 1, 1, 2)]}]})
js(f'{D}/loot_table/entities/scorpling.json', {'type': q('entity'), 'pools': [{'rolls': 1, 'entries': [item(q('spider_eye'), 1, 1, 1), item(q('emerald'), 1, 1, 1), {'type': q('empty'), 'weight': 2}]}]})
LANDS = {'olive_hills': ('plains', 'sunflower_plains', 'meadow'), 'oasis_town': ('desert',)}
for town, lands in LANDS.items():
    for ruined in (False, True):
        js(f"{D}/worldgen/structure/{town}{'_ruined' if ruined else ''}.json", {'type': gb + 'town', 'town': town, 'ruined': ruined, 'biomes': [q(b) for b in lands], 'spawn_overrides': {} if ruined else {'monster': {'bounding_box': 'piece', 'spawns': []}}, 'step': 'surface_structures', 'terrain_adaptation': 'beard_thin'})
# Each land has its own grid, so a desert always gets desert towns. Towns keep away from villages.
GRID = {'olive_hills': ('towns', 73190264, 32, 17), 'oasis_town': ('desert_towns', 51806337, 20, 11)}
for town, (name, salt, spacing, apart) in GRID.items():
    js(f'{D}/worldgen/structure_set/{name}.json', {'placement': {'type': q('random_spread'), 'salt': salt, 'separation': apart, 'spacing': spacing, 'exclusion_zone': {'chunk_count': 8, 'other_set': q('villages')}},
        'structures': [{'structure': gb + town + x, 'weight': w} for x, w in (('', 3), ('_ruined', 2))]})
