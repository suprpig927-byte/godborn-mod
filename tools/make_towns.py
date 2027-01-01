"""Builds every town building as a Minecraft structure file, plus the layout saying where each one stands.
Inside a building, x goes right, y goes up (0 is the ground itself), z comes towards you: fronts face +z (south)."""
import gzip, os, random, struct, math
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'data', 'godborn')

M, G = 'minecraft:', 'godborn:'
AIR = M + 'air'

# ---------------------------------------------------------------- writing structure files
def _s(t): b = t.encode(); return struct.pack('>H', len(b)) + b
def _tag(v):
    if isinstance(v, bool): return 1, struct.pack('>b', v)
    if isinstance(v, int): return 3, struct.pack('>i', v)
    if isinstance(v, str): return 8, _s(v)
    if isinstance(v, dict): return 10, b''.join(bytes([_tag(x)[0]]) + _s(k) + _tag(x)[1] for k, x in v.items()) + b'\0'
    if isinstance(v, (list, tuple)):
        parts = [_tag(x) for x in v]; return 9, bytes([parts[0][0] if parts else 0]) + struct.pack('>i', len(parts)) + b''.join(p[1] for p in parts)
    raise TypeError(v)

class Build:
    all = {}
    def __init__(s, name, w, d, clear=0, floor=None):
        s.name, s.w, s.d, s.b, s.nbt = name, w, d, {}, {}; Build.all[name] = s; s.r = random.Random(name)
        for x in range(w):
            for z in range(d):
                for y in range(1, clear + 1): s.b[x, y, z] = AIR
                if floor: s.set(x, 0, z, floor)
    def set(s, x, y, z, block, nbt=None):
        if 0 <= x < s.w and 0 <= z < s.d:
            s.b[x, y, z] = block if ':' in block else M + block
            s.nbt.pop((x, y, z), None)
            if nbt: s.nbt[x, y, z] = nbt
    def fill(s, x0, y0, z0, x1, y1, z1, block):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1): s.set(x, y, z, block)
    def get(s, x, y, z): return s.b.get((x, y, z), AIR)
    def connect(s):
        """Joins fences to whatever is beside them, since blocks are placed exactly as written."""
        for (x, y, z), st in list(s.b.items()):
            n = st.split('[')[0]
            if not n.endswith('_fence'): continue
            on = []
            for d, a, c in (('north', 0, -1), ('south', 0, 1), ('east', 1, 0), ('west', -1, 0)):
                o = s.get(x + a, y, z + c).split('[')[0]
                if o.endswith(('_fence', '_fence_gate', '_planks', '_log', 'hay_block', 'fieldstone', 'plaster')): on.append(d + '=true')
            s.b[x, y, z] = n + (f"[{','.join(on)}]" if on else '')
    def write(s):
        s.connect()
        pal, blocks = {}, []
        for (x, y, z), st in sorted(s.b.items(), key=lambda e: (e[0][1], e[0][2], e[0][0])):
            e = {'state': pal.setdefault(st, len(pal)), 'pos': [x, y, z]}
            if (x, y, z) in s.nbt: e['nbt'] = s.nbt[x, y, z]
            blocks.append(e)
        palette = []
        for st in pal:
            n, _, p = st.partition('['); e = {'id': n}
            if p: e['properties'] = dict(q.split('=') for q in p.rstrip(']').split(','))
            palette.append(e)
        root = {'DataVersion': DATA_VERSION, 'size': [s.w, max(y for _, y, _ in s.b) + 1, s.d], 'palette': palette, 'blocks': blocks, 'entities': []}
        p = f'{ROOT}/structure/olive_hills/{s.name}.nbt'; os.makedirs(os.path.dirname(p), exist_ok=True)
        with gzip.GzipFile(p, 'wb', mtime=0) as f: f.write(b'\x0a' + _s('') + _tag(root)[1])

# ---------------------------------------------------------------- pieces shared by many buildings
PL, FS, TILE, SLAB, PAVE, PIL, FRZ, WALL = (G + n for n in ('plaster', 'fieldstone', 'roof_tiles', 'roof_tile_slab', 'paving', 'marble_pillar', 'frieze', 'marble'))
MS, MST = G + 'marble_slab', G + 'marble_stairs'
def chest(loot='town'): return {'id': M + 'chest', 'LootTable': G + 'chests/' + loot}
def leaf(kind='azalea'): return f'{M}{kind}_leaves[persistent=true]'
def column(b, x, z, y0, y1): b.fill(x, y0, z, x, y1, z, PIL + '[axis=y]')
def slope(b, x0, x1, z0, z1, y, axis, wall=PL, closed=True):
    """A gently sloping tiled roof. axis 'x': the ridge runs along x."""
    n = (z1 - z0 if axis == 'x' else x1 - x0) + 1
    lo, hi = (x0, x1) if axis == 'x' else (z0, z1)
    for i in range((n + 1) // 2):
        for a in range(lo, hi + 1):
            for c in {i, n - 1 - i}:
                p = (a, z0 + c) if axis == 'x' else (x0 + c, a)
                if i % 2 == 0:
                    b.set(p[0], y + i // 2, p[1], SLAB + '[type=bottom]')
                    if i: b.set(p[0], y + i // 2 - 1, p[1], SLAB + '[type=top]')
                else: b.set(p[0], y + i // 2, p[1], TILE)
        if closed:
            for a in (lo + 1, hi - 1):
                for c in range(i + 1, n - 1 - i):
                    p = (a, z0 + c) if axis == 'x' else (x0 + c, a)
                    if i % 2: b.set(p[0], y + i // 2, p[1], wall)
                    elif b.get(p[0], y + i // 2, p[1]) == AIR: b.set(p[0], y + i // 2, p[1], wall)
def window(b, x, y, z, side):
    b.set(x, y, z, 'glass_pane' + ('[east=true,west=true]' if side == 'z' else '[north=true,south=true]'))
    for s in (-1, 1):
        q = (x + s, z + 1) if side == 'z' else (x + 1, z + s)
        if b.get(q[0], y, q[1]) == AIR: b.set(q[0], y, q[1], f"spruce_trapdoor[facing={'south' if side == 'z' else 'east'},half=bottom,open=true]")
def door(b, x, z, kind='oak'):
    for h, y in (('lower', 1), ('upper', 2)): b.set(x, y, z, f'{kind}_door[facing=north,half={h},hinge=left,open=false]')
    b.set(x, 0, z + 1, PAVE)
def room(name, w, d, h, roof, sign=None, floors=1, extra_w=0, extra_d=0):
    """A house with a one-block yard all round, so the roof can hang over the walls."""
    b = Build(name, w + 2 + extra_w, d + 2 + extra_d, h + (w if roof == 'z' else d) // 2 + 3)
    for x in range(1, w + 1):
        for z in range(1, d + 1):
            b.set(x, 0, z, 'spruce_planks')
            if x in (1, w) or z in (1, d):
                for y in range(1, h + 1): b.set(x, y, z, FS if y == 1 else PL)
    for c in ((1, 1), (w, 1), (1, d), (w, d)): b.fill(c[0], 1, c[1], c[0], h, c[1], FS)
    dx = 1 + w // 2; door(b, dx, d)
    for f in range(floors):
        y = 2 + f * 3
        for x in range(2, w): (x % 2 == dx % 2 and (f or x != dx)) and window(b, x, y, d, 'z')
        for z in range(3, d - 1, 2): window(b, w, y, z, 'x')
        if f: b.fill(2, y - 1 - 0, 2, w - 1, y - 1, d - 1, 'spruce_planks')
    if floors > 1:
        for y in range(1, 5): b.set(2, y, 2, 'ladder[facing=south]')
    slope(b, 0, w + 1, 0, d + 1, h + 1, roof)
    b.set(dx - 1, 3, d + 1, 'wall_torch[facing=south]') if not sign else b.set(dx + 1, 3, d + 1, f'{G}{sign}_sign[facing=south]')
    b.set(1, 1, d + 1, 'flower_pot' if False else 'potted_azure_bluet')
    b.set(dx, h, d // 2 + 1, 'lantern[hanging=true]')
    return b
def vines(b, x, z, h):
    for y in range(1, h + 1): b.set(x, y, z, leaf('flowering_azalea') if y < h else leaf('flowering_azalea'))
def tree(b, x, z, kind):
    if kind == 'cypress':
        b.set(x, 1, z, 'spruce_log[axis=y]')
        for y in range(2, 7): b.set(x, y, z, 'spruce_leaves[persistent=true]')
        for y in range(2, 5):
            for a, c in ((1, 0), (-1, 0), (0, 1), (0, -1)): b.set(x + a, y, z + c, 'spruce_leaves[persistent=true]')
    else:
        b.set(x, 1, z, 'oak_log[axis=y]'); b.set(x, 2, z, 'oak_log[axis=y]')
        for a in (-1, 0, 1):
            for c in (-1, 0, 1):
                for y in (3, 4):
                    if y == 3 or abs(a) + abs(c) < 2: b.set(x + a, y, z + c, leaf() if (a + c + y) % 3 else leaf('oak'))
        b.set(x, 3, z, 'oak_log[axis=y]')

# ---------------------------------------------------------------- the buildings
def home(name, w, d, roof, floors=1):
    b = room(name, w, d, 4 if floors == 1 else 7, roof, floors=floors)
    up = 5 if floors > 1 else 1
    b.set(w - 1, up, 2, 'red_bed[facing=east,part=head]'); b.set(w - 2, up, 2, 'red_bed[facing=east,part=foot]')
    b.set(2, 1, d - 1, 'crafting_table'); b.set(w - 1, 1, d - 1, 'chest[facing=west]', chest('town')); b.set(3, 1, d - 1, 'potted_dandelion')
    vines(b, w + 1, d, 4 if floors == 1 else 6)
    return b
home('home_a', 7, 6, 'x'); home('home_b', 7, 6, 'z'); home('home_c', 7, 6, 'x', 2)

def temple():
    w, d = 17, 21; b = Build('temple', w, d, 14)
    for l in range(3): b.fill(l, l // 2 if l < 2 else 1, l, w - 1 - l, l // 2 if l < 2 else 1, d - 1 - l, WALL if l != 1 else WALL)
    b.fill(0, 0, 0, w - 1, 0, d - 1, WALL); b.fill(1, 1, 1, w - 2, 1, d - 2, MS + '[type=bottom]'); b.fill(2, 1, 2, w - 3, 1, d - 3, PAVE)
    for i in range(3, w - 3, 2):
        for z in (3, d - 4): column(b, i, z, 2, 7)
    for z in range(3, d - 3, 2):
        for x in (3, w - 4): column(b, x, z, 2, 7)
    for x in range(5, w - 5):
        for z in range(6, d - 6):
            if x in (5, w - 6) or z in (6, d - 7): b.fill(x, 2, z, x, 7, z, PL)
    m = w // 2
    for y, h in ((2, 'lower'), (3, 'upper')): b.set(m, y, d - 7, f'birch_door[facing=north,half={h},hinge=left,open=false]')
    b.set(m - 1, 5, d - 6, 'gold_block' if False else 'wall_torch[facing=south]'); b.set(m + 1, 5, d - 6, 'wall_torch[facing=south]')
    b.fill(3, 8, 3, w - 4, 8, d - 4, FRZ)
    slope(b, 2, w - 3, 2, d - 3, 9, 'z')
    b.set(m, 2, 8, G + 'altar'); b.set(m, 7, 9, 'lantern[hanging=true]'); b.set(6, 2, 7, 'chest[facing=south]', chest('temple')); b.set(w - 7, 2, 7, 'chest[facing=south]', chest('temple'))
    for x in (6, w - 7): b.set(x, 2, d - 8, 'lectern[facing=north]' if x == 6 else 'bookshelf')
    for x in (1, w - 2): b.set(x, 1, d - 2, WALL); b.set(x, 2, d - 2, 'campfire[facing=south,lit=true]')
temple()

def plaza():
    n = 19; b = Build('plaza', n, n, 7, PAVE); c = n // 2
    for x in range(n):
        for z in range(n):
            q = math.hypot(x - c, z - c)
            if 3 < q < 4.3: b.set(x, 1, z, MS + '[type=bottom]'); b.set(x, 0, z, WALL)
            elif q <= 3: b.set(x, 0, z, 'water[level=0]'); b.set(x, -0, z, 'water[level=0]')
    b.fill(c - 1, 0, c - 1, c + 1, 1, c + 1, WALL); b.set(c, 2, c, WALL); b.set(c, 3, c, G + 'patron_statue[facing=south,god=athena]')
    for x, z in ((c - 1, c), (c + 1, c), (c, c - 1), (c, c + 1)): b.set(x, 2, z, MS + '[type=bottom]')
    for x, z in ((2, 2), (n - 3, 2), (2, n - 3), (n - 3, n - 3)):
        b.fill(x, 1, z, x, 4, z, 'dark_oak_fence'); b.set(x, 5, z, 'lantern'); b.set(x, 4, z + 1, G + 'patron_banner[facing=south,god=athena]')
    b.set(c + 4, 1, n - 2, G + 'notice_board[facing=south]')
    for x, col in ((2, 'red'), (n - 7, 'yellow')):          # two market stalls
        for a in (x, x + 4):
            b.fill(a, 1, 6, a, 2, 6, 'oak_fence')
        for a in range(5): b.set(x + a, 3, 6, ('white' if a % 2 else col) + '_carpet' if False else ('white' if a % 2 else col) + '_wool'); b.set(x + a, 3, 7, ('white' if a % 2 else col) + '_wool')
        for a in (1, 2, 3): b.set(x + a, 1, 6, 'barrel[facing=up]')
        b.set(x + 2, 2, 6, 'potted_red_tulip' if col == 'red' else 'melon')
plaza()

def bakery():
    b = room('bakery', 7, 6, 4, 'x', 'bakery', extra_w=5)
    for x in range(10, 14):
        for z in range(2, 7): b.set(x, 0, z, FS)
    b.fill(10, 1, 2, 13, 1, 5, 'bricks'); b.fill(10, 2, 2, 13, 2, 5, 'bricks'); b.fill(11, 3, 3, 12, 3, 4, 'bricks')
    b.set(11, 2, 5, 'smoker[facing=south,lit=true]'); b.set(12, 2, 5, 'smoker[facing=south,lit=true]'); b.set(11, 4, 3, 'bricks'); b.set(11, 5, 3, 'campfire[facing=south,lit=true]')
    b.set(10, 1, 6, 'barrel[facing=up]'); b.set(13, 1, 6, 'hay_block[axis=y]')
    for x in (2, 3): b.set(x, 1, 2, 'furnace[facing=south]')
    b.set(5, 1, 2, 'barrel[facing=up]'); b.set(6, 1, 2, 'chest[facing=south]', chest('bakery')); b.set(2, 1, 5, 'spruce_slab[type=top]'); b.set(3, 1, 5, 'cake')
bakery()
def shed(name, w, d, sign, h=4):
    b = Build(name, w + 2, d + 2, h + 5)
    b.fill(1, 0, 1, w, 0, d, FS); b.fill(1, 1, 1, w, h, 1, 'spruce_planks')
    for x in (1, w // 2 + 1, w): b.fill(x, 1, d, x, h, d, 'stripped_oak_log[axis=y]')
    for x in (1, w): b.fill(x, 1, 1, x, h, 1, 'stripped_oak_log[axis=y]')
    b.fill(1, h, d, w, h, d, 'stripped_oak_log[axis=x]')
    slope(b, 0, w + 1, 0, d + 1, h + 1, 'x', 'spruce_planks')
    b.set(w // 2 + 1, 3, d + 1, f'{G}{sign}_sign[facing=south]'); b.set(w // 2, h, d // 2 + 1, 'lantern[hanging=true]')
    return b
def press():
    b = shed('olive_press', 8, 6, 'olive_press'); b.fill(2, 1, 2, 4, 1, 4, 'smooth_stone'); b.set(3, 2, 3, 'grindstone[face=floor,facing=east]'); b.set(2, 2, 3, 'smooth_stone_slab[type=bottom]'); b.set(4, 2, 3, 'smooth_stone_slab[type=bottom]')
    for x, z in ((6, 2), (7, 2), (7, 3), (6, 5), (7, 5)): b.set(x, 1, z, 'decorated_pot[facing=south]', {'id': M + 'decorated_pot'})
    b.set(5, 1, 2, 'barrel[facing=up]', {'id': M + 'barrel', 'LootTable': G + 'chests/olive_press'}); b.set(5, 1, 5, 'composter')
press()
def winery():
    b = shed('winery', 10, 6, 'winery')
    for x in (2, 5):
        for a in range(3):
            for c in range(3): b.set(x + a, 1, 2 + c, 'spruce_planks' if (a, c) != (1, 1) else 'purple_wool')
        b.set(x + 1, 2, 3, 'purple_carpet')
    for x in (8, 9, 10):
        for z in (2, 3): b.set(x, 1, z, 'barrel[facing=south]')
        b.set(x, 2, 2, 'barrel[facing=south]')
    b.set(8, 2, 2, 'barrel[facing=south]', {'id': M + 'barrel', 'LootTable': G + 'chests/winery'})
winery()
def round_tower(name, r, h, n):
    b = Build(name, n, n, h + 10); c = n // 2
    for y in range(0, h + 1):
        for x in range(n):
            for z in range(n):
                q = math.hypot(x - c, z - c)
                if q < r + .3: b.set(x, y, z, (FS if y < 2 else PL) if q > r - .8 else 'spruce_planks' if y == 0 else AIR)
    return b, c
def cone(b, c, r, y):
    k = 0
    while r > -.3:
        for x in range(b.w):
            for z in range(b.d):
                q = math.hypot(x - c, z - c)
                if r - 1.3 < q < r + .3: b.set(x, y + k, z, 'hay_block[axis=y]')
        r -= 1; k += 1
def granary(name, h):
    b, c = round_tower(name, 3, h, 9); cone(b, c, 4, h + 1)
    for y in range(1, h): b.set(c, y, c - 2, 'ladder[facing=south]')
    for x in (c - 1, c, c + 1):
        for y in (1, 2): b.set(x, y, c - 1, 'hay_block[axis=y]') if x != c else None
    door(b, c, c + 3); b.set(c - 1, 1, c + 1, 'barrel[facing=up]', {'id': M + 'barrel', 'LootTable': G + 'chests/granary'}); b.set(c, h, c, 'hay_block[axis=x]')
granary('granary_a', 7); granary('granary_b', 8)
def mill():
    b, c = round_tower('mill', 3, 10, 13); cone(b, c, 4, 11); door(b, c, c + 3); z = c + 5
    b.set(c, 9, c + 3, 'stripped_oak_log[axis=z]'); b.set(c, 9, c + 4, 'stripped_oak_log[axis=z]'); b.set(c, 9, z, 'stripped_oak_log[axis=z]')
    for a, v in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
        for i in range(1, 6):
            b.set(c + a * i, 9 + v * i, z, 'stripped_oak_log[axis=y]')
            if i > 1: b.set(c + a * (i - 1), 9 + v * i, z, 'white_wool')
            if i > 2: b.set(c + a * (i - 2), 9 + v * i, z, 'white_wool')
    b.set(c, 1, c, 'grindstone[face=floor,facing=south]'); b.set(c - 1, 1, c - 1, 'hay_block[axis=y]'); b.set(c + 1, 1, c - 1, 'barrel[facing=up]', {'id': M + 'barrel', 'LootTable': G + 'chests/granary'}); b.set(c + 1, 3, c + 4 - 0, G + 'mill_sign[facing=south]')
    for y in range(1, 10): b.set(c, y, c - 2, 'ladder[facing=south]')
mill()
def stable():
    b = Build('stable', 12, 15, 9, 'grass_block[snowy=false]'); s = shed('_', 10, 5, 'stable', 4); del Build.all['_']
    for (x, y, z), v in s.b.items(): b.set(x, y, z, v) if v != AIR else None
    for x in (4, 7): b.fill(x, 1, 2, x, 1, 4, 'oak_fence')
    for x in (2, 5, 9): b.set(x, 1, 2, 'hay_block[axis=x]')
    for x in range(1, 11):
        for z in (14, 7):
            if z == 14 or x in (1, 10): b.set(x, 1, z, 'oak_fence[east=true,west=true]')
    for z in range(6, 15):
        for x in (1, 10): b.set(x, 1, z, 'oak_fence[north=true,south=true]')
    b.set(5, 1, 14, 'oak_fence_gate[facing=south]'); b.set(3, 1, 12, 'water_cauldron[level=3]')
stable()
def apiary():
    b = Build('apiary', 9, 7, 4, 'grass_block[snowy=false]')
    for x in range(1, 9, 2):
        for z in (1, 4): b.set(x, 1, z, 'beehive[facing=south,honey_level=5]', {'id': M + 'beehive'})
    for x in range(9):
        for z in (0, 2, 3, 5, 6):
            if b.r.random() < .55: b.set(x, 1, z, b.r.choice(('poppy', 'dandelion', 'pink_tulip', 'azure_bluet', 'cornflower')))
    b.fill(8, 1, 3, 8, 2, 3, 'oak_fence'); b.set(8, 3, 3, 'oak_planks'); b.set(8, 3, 4, G + 'beekeeper_sign[facing=south]')
apiary()
def wheat(name, n=17):
    b = Build(name, n, n, 2)
    for x in range(n):
        for z in range(n):
            if x in (0, n - 1) or z in (0, n - 1): b.set(x, 0, z, 'coarse_dirt' if b.r.random() < .3 else 'dirt_path'); continue
            if z == n // 2: b.set(x, 0, z, 'water[level=0]'); continue
            b.set(x, 0, z, 'farmland[moisture=7]'); b.set(x, 1, z, 'wheat[age=%d]' % b.r.choice((7, 7, 7, 7, 6)))
    for x in (3, n - 4): b.set(x, 0, n // 2, 'spruce_slab[type=top]')
    return b
for i in 'ab': wheat('wheat_' + i)
b = wheat('wheat_scarecrow'); b.b = {k: v for k, v in b.b.items()}; b.set(5, 0, 5, 'dirt'); b.set(5, 1, 5, 'oak_fence'); b.set(5, 2, 5, 'hay_block[axis=x]'); b.set(4, 2, 5, 'oak_fence[east=true]'); b.set(6, 2, 5, 'oak_fence[west=true]'); b.set(5, 3, 5, 'carved_pumpkin[facing=south]')
def vineyard():
    b = Build('vineyard', 15, 17, 3, 'grass_block[snowy=false]')
    for z in range(1, 17, 3):
        for x in range(15):
            b.set(x, 1, z, 'oak_fence' if x % 4 == 0 else 'sweet_berry_bush[age=3]'); b.set(x, 2, z, leaf() if x % 4 else 'oak_fence')
            if x % 4 == 0: b.set(x, 3, z, leaf())
vineyard()
def grove():
    b = Build('grove', 15, 11, 5, 'grass_block[snowy=false]')
    for x, z in ((2, 2), (7, 2), (12, 2), (4, 7), (9, 7), (13, 8)): tree(b, x, z, 'olive')
grove()
def cypress():
    b = Build('cypress', 3, 3, 7, None); tree(b, 1, 1, 'cypress')
cypress()

# ---------------------------------------------------------------- where everything stands, measured from the middle of the square
# piece name, x, z, then who lives there: job@x,z inside the piece
LAYOUT = '''
road -62 -10 -2 1
road 10 76 -2 1
road -2 1 -46 -10
road -2 1 10 72
plaza -9 -9 resident@4,15 resident@14,12
temple -28 -31 resident@8,19
cypress -32 -20
cypress -31 -13
cypress -10 -24
cypress -10 -15
bakery 5 -19 baker@8,8
olive_press 20 -12 olive_presser@5,7
winery 20 -24 vintner@6,7
home_b 32 -13 resident@4,7
home_a 33 -25
home_c 5 -30 resident@4,7
home_b -11 -42
home_a 6 -42 resident@4,7
home_a -20 4 resident@4,7
stable -33 3 horse_trader@5,7 horse@3,9 horse@7,11 horse@8,9
home_c -44 4 resident@4,7
home_a -40 -14 resident@4,7
home_b -50 -15
mill -48 15 miller@6,11
grove -35 19
apiary -18 15 beekeeper@6,6 bee@3,3 bee@5,3
granary_a 39 4
granary_b 49 4 resident@4,8
vineyard 44 -20
vineyard 60 -20
wheat_scarecrow 4 14 farmer@8,8
wheat_a 21 14
wheat_b 4 31 !cyclops@8,8 !sheep@3,3 !sheep@13,4 !sheep@5,13 !sheep@12,12
wheat_a 21 31 farmer@4,12
wheat_b 40 15
wheat_a 57 15 farmer@10,4
wheat_b 40 32
wheat_a 57 32
wheat_a 4 50
wheat_b 21 50
wheat_b -20 27 farmer@8,4
wheat_a -20 44
wheat_a -37 32
wheat_b -37 49
'''
DATA_VERSION = 5023
if __name__ == '__main__':
    for x in Build.all.values(): x.write()
    os.makedirs(f'{ROOT}/town', exist_ok=True); open(f'{ROOT}/town/olive_hills.txt', 'w').write(LAYOUT.strip() + '\n')
    boxes = []
    for l in LAYOUT.strip().split('\n'):
        p = l.split()
        if p[0] != 'road': q = Build.all[p[0]]; boxes.append((p[0], int(p[1]), int(p[2]), int(p[1]) + q.w, int(p[2]) + q.d))
    for i, a in enumerate(boxes):
        for c in boxes[i + 1:]:
            if a[1] < c[3] and c[1] < a[3] and a[2] < c[4] and c[2] < a[4]: print('OVERLAP', a, c)
    print(len(Build.all), 'buildings,', len(boxes), 'placed,', sum(len(Build.all[x[0]].b) for x in boxes), 'blocks')
