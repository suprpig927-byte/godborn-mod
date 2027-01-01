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
    town = 'olive_hills'      # the town that new buildings belong to
    def __init__(s, name, w, d, clear=0, floor=None):
        s.name, s.w, s.d, s.b, s.nbt, s.town = name, w, d, {}, {}, Build.town; Build.all[s.town, name] = s; s.r = random.Random(name)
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
                if o.endswith(('_fence', '_fence_gate', '_planks', '_log', 'hay_block', 'fieldstone', 'plaster', 'desert_brick')): on.append(d + '=true')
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
        p = f'{ROOT}/structure/{s.town}/{s.name}.nbt'; os.makedirs(os.path.dirname(p), exist_ok=True)
        with gzip.GzipFile(p, 'wb', mtime=0) as f: f.write(b'\x0a' + _s('') + _tag(root)[1])

# ---------------------------------------------------------------- pieces shared by many buildings
PL, FS, TILE, SLAB, PAVE, PIL, FRZ, WALL = (G + n for n in ('plaster', 'fieldstone', 'roof_tiles', 'roof_tile_slab', 'paving', 'marble_pillar', 'frieze', 'marble'))
SHUTTER = 'spruce_trapdoor'
MS, MST = G + 'marble_slab', G + 'marble_stairs'
def chest(loot='town'): return {'id': M + 'chest', 'LootTable': G + 'chests/' + loot}
def leaf(kind='azalea'): return f'{M}{kind}_leaves[persistent=true]'
def column(b, x, z, y0, y1): b.fill(x, y0, z, x, y1, z, PIL + '[axis=y]')
def slope(b, x0, x1, z0, z1, y, axis, wall=None, closed=True):
    """A gently sloping tiled roof. axis 'x': the ridge runs along x."""
    wall = wall or PL; n = (z1 - z0 if axis == 'x' else x1 - x0) + 1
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
        if b.get(q[0], y, q[1]) == AIR: b.set(q[0], y, q[1], f"{SHUTTER}[facing={'south' if side == 'z' else 'east'},half=bottom,open=true]")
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
    b = Build('stable', 12, 15, 9, 'grass_block[snowy=false]'); s = shed('_', 10, 5, 'stable', 4); del Build.all[Build.town, '_']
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
LAYOUTS = {'olive_hills': LAYOUT}

# ================================================================ Oasis Town: flat roofs, teal tiles and a lake
Build.town = 'oasis_town'; PL, FS, TILE, SLAB, SHUTTER = G + 'desert_plaster', G + 'desert_brick', G + 'teal_tiles', G + 'teal_tile_slab', 'warped_trapdoor'
SAND, SMOOTH, TRIM = 'sand', 'smooth_sandstone', 'smooth_sandstone_slab[type=bottom]'
temple(); plaza()
def awning(b, x0, x1, y, z, depth, col):
    """Striped cloth that slopes down towards you."""
    for x in range(x0, x1 + 1):
        for k in range(depth): b.set(x, y - k // 2, z + k, ('white' if (x - x0) % 2 else col) + ('_wool' if k % 2 == 0 else '_carpet') if False else ('white' if (x - x0) % 2 else col) + '_wool')
def box_house(b, x0, z0, w, d, y0, h, floor=SMOOTH):
    """Four plaster walls under a flat roof with a raised edge. Returns the height of the roof."""
    x1, z1 = x0 + w - 1, z0 + d - 1
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            edge = x in (x0, x1) or z in (z0, z1)
            b.set(x, y0, z, floor if not edge or y0 == 0 else PL); b.set(x, y0 + h + 1, z, PL if edge else SMOOTH)
            for y in range(y0 + 1, y0 + h + 1): b.set(x, y, z, (FS if y == 1 else PL) if edge else AIR)
            if edge: b.set(x, y0 + h + 2, z, TRIM)
    return y0 + h + 1
def flat(name, w, d, floors=1, pergola=False, sign=None, extra_w=0, extra_d=0, bed=True):
    b = Build(name, w + 2 + extra_w, d + 2 + extra_d, 4 * floors + 6); dx = 1 + w // 2; top = 0
    for f in range(floors):
        y = f * 4; top = box_house(b, 1, 1, w, d, y, 3)
        for x in range(2, w): (x % 2 == dx % 2 and (f or x != dx)) and window(b, x, y + 2, d, 'z')
        for z in range(3, d, 2): window(b, w, y + 2, z, 'x')
    door(b, dx, d, 'warped')
    for y in range(1, top + 1): b.set(2, y, 2, 'ladder[facing=south]')                 # up to the roof
    b.set(2, top, 2, 'warped_trapdoor[facing=south,half=top,open=false]')
    if pergola:
        for x in (1, w):
            for z in (1, d): b.fill(x, top + 1, z, x, top + 3, z, 'spruce_fence')
        for x in range(1, w + 1):
            for z in range(1, d + 1):
                if x % 2: b.set(x, top + 4, z, 'spruce_slab[type=bottom]')
                elif b.r.random() < .5: b.set(x, top + 4, z, leaf('flowering_azalea' if b.r.random() < .75 else 'azalea'))
        b.set(w // 2 + 1, top + 1, 3, 'orange_carpet'); b.set(w // 2 + 2, top + 1, 3, 'red_carpet'); b.set(w - 1, top + 1, d - 1, 'potted_cactus')
    for y in range(1, top + (0 if pergola else 1)): b.set(w, y, d + 1, leaf('flowering_azalea'))
    b.set(w + 1, top - 1, d, leaf('flowering_azalea')); b.set(w + 1, top - 2, d, leaf('flowering_azalea'))
    if sign: b.set(dx + 1, 3, d + 1, f'{G}{sign}_sign[facing=south]')
    b.set(dx - 1, 3, d + 1, 'wall_torch[facing=south]'); b.set(1, 1, d + 1, 'potted_cactus')
    b.set(dx, 3, d // 2 + 1, 'lantern[hanging=true]')
    if bed: b.set(w - 1, 1, 2, 'cyan_bed[facing=east,part=head]'); b.set(w - 2, 1, 2, 'cyan_bed[facing=east,part=foot]'); b.set(w - 1, 1, d - 1, 'chest[facing=west]', chest('town')); b.set(2, 1, d - 1, 'crafting_table'); b.fill(3, 1, 3, w - 2, 1, 4, 'orange_carpet')
    return b
flat('flat_a', 7, 6, 1, True); flat('flat_b', 7, 6, 2); flat('flat_c', 7, 6)
def villa():
    """Two stacked boxes, a wind tower that cools the rooms, and a shaded roof terrace."""
    b = flat('villa', 9, 7); t = box_house(b, 1, 1, 5, 5, 4, 3); b.set(3, 5, 5, 'warped_door[facing=north,half=lower,hinge=left,open=false]'); b.set(3, 6, 5, 'warped_door[facing=north,half=upper,hinge=left,open=false]')
    window(b, 5, 6, 3, 'x'); b.set(2, 5, 2, AIR); b.set(4, 5, 2, 'barrel[facing=up]')
    for y in range(4, 12):
        for x in (7, 8, 9):
            for z in (1, 2, 3):
                if (x, z) == (8, 2): b.set(x, y, z, AIR)
                elif 8 <= y <= 10 and (x == 8 or z == 2): b.set(x, y, z, 'iron_bars[east=true,west=true]' if x == 8 else 'iron_bars[north=true,south=true]')
                else: b.set(x, y, z, PL)
    b.fill(6, 12, 0, 10, 12, 4, SLAB + '[type=bottom]'); b.fill(7, 12, 1, 9, 12, 3, TILE)
    awning(b, 6, 9, 7, 4, 3, 'red'); b.set(6, 5, 6, 'spruce_fence'); b.set(6, 6, 6, AIR) ; b.set(9, 5, 6, 'spruce_fence'); b.set(7, 5, 6, 'potted_azure_bluet'); b.fill(7, 5, 4, 8, 5, 5, 'red_carpet')
    awning(b, 2, 4, 4, 8, 1, 'yellow')
villa()
def caravan():
    """An inn for travelers and their camels: a walled courtyard with stalls along the back."""
    w, d = 19, 15; b = Build('caravan_inn', w, d, 8, PAVE); m = w // 2
    for x in range(w):
        for z in range(d):
            if x in (0, w - 1) or z in (0, d - 1):
                if z == d - 1 and abs(x - m) < 2: continue
                h = 5 if z == 0 or x == 0 else 3
                b.fill(x, 1, z, x, h, z, PL); b.set(x, 1, z, FS)
                if (x + z) % 2 == 0: b.set(x, h + 1, z, PL)
    for i, x in enumerate(range(1, w - 2, 4)):                                        # the stalls
        awning(b, x, x + 2, 4, 1, 3, ('red', 'yellow', 'blue', 'red', 'yellow')[i % 5]); b.fill(x + 3, 1, 1, x + 3, 3, 1, 'spruce_planks') if x + 3 < w - 1 else None
        b.set(x, 1, 1, 'hay_block[axis=x]'); b.set(x + 2, 1, 1, ('barrel[facing=up]', 'chest[facing=south]')[i % 2], {'id': M + ('barrel', 'chest')[i % 2], 'LootTable': G + 'chests/caravan'})
    for x in (m - 2, m + 2): b.fill(x, 1, d - 1, x, 6, d - 1, PL); b.set(x, 1, d - 1, FS); b.set(x, 7, d - 1, SLAB + '[type=bottom]')
    b.fill(m - 1, 5, d - 1, m + 1, 5, d - 1, FRZ); b.fill(m - 1, 6, d - 1, m + 1, 6, d - 1, MS + '[type=bottom]'); b.set(m + 2, 4, d - 2, AIR)
    b.fill(m - 1, 1, 6, m + 1, 1, 8, MS + '[type=bottom]'); b.fill(m - 1, 0, 6, m + 1, 0, 8, WALL); b.set(m, 0, 7, 'water[level=0]'); b.set(m, 1, 7, AIR)           # a trough
    for x, z in ((1, 12), (2, 12), (1, 11), (16, 12), (17, 12), (17, 11)): b.set(x, 1, z, 'barrel[facing=up]' if (x + z) % 2 else 'spruce_planks')
    b.set(1, 2, 12, 'barrel[facing=up]'); b.set(17, 2, 12, 'yellow_wool'); b.set(15, 1, 12, 'campfire[facing=south,lit=true]')
    for x in (1, w - 2): b.set(x, 4, 7, 'lantern') if False else b.set(x, 3, 7, 'wall_torch[facing=east]' if x == 1 else 'wall_torch[facing=west]')
def caravan_sign():
    b = Build.all['oasis_town', 'caravan_inn']; c = Build('caravan_inn', b.w, b.d + 1); c.b.update(b.b); c.nbt.update(b.nbt); c.fill(0, 1, b.d, b.w - 1, 6, b.d, AIR); [c.set(b.w // 2 + a, 1, b.d - 1, 'spruce_fence_gate[facing=south]') for a in (-1, 0, 1)]; c.set(b.w // 2, 5, b.d, G + 'caravan_sign[facing=south]')
    for x in (b.w // 2 - 2, b.w // 2 + 2): c.set(x, 4, b.d, 'wall_torch[facing=south]')
caravan(); caravan_sign()
COLORS = ('red', 'yellow', 'blue', 'lime', 'purple', 'orange', 'cyan', 'white', 'magenta')
def glassworks():
    b = flat('glassworks', 7, 6, sign='glass', extra_w=7, bed=False)
    for x in range(10, 16):
        for z in range(1, 8): b.set(x, 0, z, FS)
    b.fill(11, 1, 2, 14, 2, 5, 'bricks'); b.fill(12, 3, 3, 13, 3, 4, 'bricks'); b.set(12, 1, 5, 'blast_furnace[facing=south,lit=true]'); b.set(13, 1, 5, 'blast_furnace[facing=south,lit=true]'); b.set(12, 4, 3, 'bricks'); b.set(12, 5, 3, 'campfire[facing=south,lit=true]')
    for i, x in enumerate(range(10, 16)): b.set(x, 1, 7, 'spruce_slab[type=top]'); b.set(x, 2, 7, COLORS[i] + '_stained_glass') if i % 2 == 0 else b.set(x, 2, 7, COLORS[i] + '_candle[candles=3,lit=true]')
    b.set(2, 1, d_ := 5, 'furnace[facing=east]'); b.set(6, 1, 2, 'chest[facing=south]', chest('glassworks')); b.set(5, 1, 2, 'sand'); b.set(7 - 1, 1, 5, 'barrel[facing=up]')
glassworks()
def dyeworks():
    b = Build('dye_works', 14, 17, 6)
    for row, z in enumerate((0, 2)):                                                  # cloth drying on the line
        for x in (0, 6, 12): b.fill(x, 1, z, x, 4, z, 'spruce_fence')
        for x in range(13): b.set(x, 5, z, 'spruce_fence')
        for x in range(13):
            if x % 6 == 0: continue
            c = COLORS[(x // 2 + x // 6 + row * 4) % 9]; b.fill(x, 3 - (x // 2) % 2, z, x, 4, z, c + '_wool')
    b.fill(0, 1, 5, 12, 1, 16, SMOOTH)
    for i in range(9):
        cx, cz = 2 + (i % 3) * 4, 7 + (i // 3) * 4
        for a in (-1, 0, 1):
            for c in (-1, 0, 1): b.set(cx + a, 1, cz + c, COLORS[i] + '_concrete' if a == 0 or c == 0 else 'terracotta')
    for x in range(0, 13): b.set(x, 1, 4, 'sandstone_stairs[facing=south,half=bottom,shape=straight]')
    b.fill(13, 1, 15, 13, 2, 15, 'spruce_fence'); b.set(13, 3, 15, 'spruce_planks'); b.set(13, 3, 16, G + 'dye_sign[facing=south]')
    b.set(12, 2, 5, 'cauldron'); b.set(0, 2, 5, 'barrel[facing=up]', {'id': M + 'barrel', 'LootTable': G + 'chests/dye_works'})
dyeworks()
def spices():
    b = Build('spice_market', 17, 6, 6, PAVE); hot = ('orange', 'red', 'yellow', 'lime', 'brown', 'pink', 'purple')
    for j in range(3):
        x0 = 1 + j * 5
        for x in (x0, x0 + 4): b.fill(x, 1, 1, x, 4, 1, 'spruce_fence'); b.fill(x, 1, 4, x, 2, 4, 'spruce_fence')
        for x in range(x0, x0 + 5):
            for k in range(4): b.set(x, 5 - k // 2 - (1 if k == 3 else 0), 1 + k, ('white' if (x - x0) % 2 else ('yellow', 'red', 'blue')[j]) + '_wool')
        for i in range(3): b.set(x0 + 1 + i, 1, 3, hot[(i + j * 3) % 7] + '_concrete_powder'); b.set(x0 + 1 + i, 1, 4, 'spruce_trapdoor[facing=south,half=bottom,open=true]')
        b.set(x0 + 2, 1, 1, 'barrel[facing=up]', {'id': M + 'barrel', 'LootTable': G + 'chests/spice_market'} if j == 1 else None)
    b.set(8, 3, 5, G + 'spice_sign[facing=south]')
spices()
def palm(b, x, z, h, y=1):
    b.fill(x, y, z, x, y + h - 1, z, 'jungle_log[axis=y]'); t = y + h; L = leaf(); b.set(x, t, z, L)
    for a, c in ((1, 0), (-1, 0), (0, 1), (0, -1)): b.set(x + a, t, z + c, L); b.set(x + 2 * a, t, z + 2 * c, L); b.set(x + 3 * a, t - 1, z + 3 * c, L)
    for a in (-1, 1):
        for c in (-1, 1): b.set(x + a, t, z + c, L); b.set(x + 2 * a, t - 1, z + 2 * c, L)
for n, h in (('palm_a', 5), ('palm_b', 6)): palm(Build(n, 7, 7), 3, 3, h)
def lake():
    """Its first two layers are under the ground, so the ground is layer 2."""
    w, d = 27, 23; b = Build('lake', w, d); cx, cz = w // 2, d // 2
    for x in range(w):
        for z in range(d):
            q = math.hypot((x - cx) / 11.5, (z - cz) / 9.5) + .05 * math.sin(x * 1.3 + z * .8)
            if q > 1.12: continue
            for y in range(3, 7): b.b[x, y, z] = AIR
            if q > .93: b.set(x, 1, z, 'dirt'); b.set(x, 2, z, 'moss_block'); continue
            b.set(x, 0, z, 'clay' if b.r.random() < .3 else 'sand'); b.set(x, 1, z, 'water[level=0]' if q < .78 else 'sand'); b.set(x, 2, z, 'water[level=0]')
    for x, z in ((3, 6), (6, 3), (13, 1), (20, 3), (24, 8), (23, 17), (17, 21), (9, 21), (3, 15)):
        if b.get(x, 2, z) == M + 'moss_block': palm(b, x, z, 5 + (x + z) % 2, 3)
    for (x, y, z), v in list(b.b.items()):
        if y == 2 and v == M + 'moss_block' and b.get(x, 3, z) == AIR:
            wet = any(b.get(x + a, 2, z + c).startswith(M + 'water') for a, c in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if wet and b.r.random() < .35: b.set(x, 2, z, 'sand'); b.set(x, 3, z, 'sugar_cane[age=0]'); b.set(x, 4, z, 'sugar_cane[age=0]')
            elif b.r.random() < .25: b.set(x, 3, z, b.r.choice(('moss_carpet', 'blue_orchid', 'flowering_azalea')))
lake()
def field(name, crops, n=17):
    b = Build(name, n, n, 2)
    for x in range(n):
        for z in range(n):
            if x in (0, n - 1) or z in (0, n - 1): b.set(x, 0, z, 'cut_sandstone' if (x + z) % 4 == 0 else SMOOTH); continue
            if z == n // 2: b.set(x, 0, z, 'water[level=0]'); continue
            b.set(x, 0, z, 'farmland[moisture=7]'); b.set(x, 1, z, crops[(z - 1) // 4 % len(crops)])
    for x in (3, n - 4): b.set(x, 0, n // 2, 'spruce_slab[type=top]')
field('grain', ('wheat[age=7]',)); field('greens', ('carrots[age=7]', 'potatoes[age=7]')); field('melons', ('beetroots[age=3]', 'carrots[age=7]'))
LAYOUTS['oasis_town'] = '''
road -62 -10 -2 1
road 10 76 -2 1
road -2 1 -46 -10
road -2 1 10 72
plaza -9 -9 resident@4,15 resident@14,12
temple -28 -31 resident@8,19
caravan_inn 11 -20 caravan_master@13,8 camel@4,5 camel@8,4 camel@13,5 camel@4,10
glassworks -26 3 glassblower@12,8
villa -38 3 resident@4,8
dye_works 11 4 dyer@6,3
spice_market 27 4 spice_merchant@8,2 resident@4,5
lake 4 24 !giant_scorpion@13,11 !scorpling@6,11 !scorpling@20,11
villa 33 -14 resident@4,8
flat_b 5 -33 resident@4,7
flat_a 15 -32
flat_c 25 -32 resident@4,7
flat_b 35 -27
flat_a 45 -13 resident@4,7
flat_c 55 -13
flat_b 46 3 resident@4,7
flat_a 56 3 resident@4,7
flat_c -48 4
flat_a -39 -13 resident@4,7
flat_b -49 -14 resident@4,7
flat_c -11 -42 resident@4,7
greens -21 15 farmer@8,8
grain -39 15 !scorpling@8,8
greens -21 33 !scorpling@8,8
grain -39 33 farmer@4,4
grain 36 14 farmer@8,8
melons 54 14
greens 36 32 !scorpling@8,8
grain 4 49 farmer@8,4
palm_a -32 -40
palm_b -10 -24
palm_a 54 33
palm_b -47 -24
palm_a 64 -22
palm_b 24 49
palm_a -50 25
palm_b 34 51
palm_a -12 52
'''
DATA_VERSION = 5023
if __name__ == '__main__':
    import shutil
    for x in Build.all.values(): x.write()
    os.makedirs(f'{ROOT}/town', exist_ok=True)
    for town, layout in LAYOUTS.items():
        open(f'{ROOT}/town/{town}.txt', 'w').write(layout.strip() + '\n'); boxes = []
        for l in layout.strip().split('\n'):
            p = l.split()
            if p[0] == 'road': boxes.append(('road', int(p[1]), int(p[3]), int(p[2]) + 1, int(p[4]) + 1))
            else: q = Build.all[town, p[0]]; boxes.append((p[0], int(p[1]), int(p[2]), int(p[1]) + q.w, int(p[2]) + q.d))
        for i, a in enumerate(boxes):
            for c in boxes[i + 1:]:
                if a[1] < c[3] and c[1] < a[3] and a[2] < c[4] and c[2] < a[4] and town != 'olive_hills': print('OVERLAP', a, c)
        print(town, len(boxes), 'placed,', sum(len(Build.all[town, x[0]].b) for x in boxes if x[0] != 'road'), 'blocks')
