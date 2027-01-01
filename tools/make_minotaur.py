"""Draws the Minotaur: writes his shape (client/MinotaurShape.java) and his two pictures (tools/art/entity). Run make_assets.py after it.
Coordinates here are in pixels: x right, y up from the ground, z towards the viewer. The game counts y down and z away."""
import math, os
import numpy as np
from PIL import Image, ImageDraw
HERE = os.path.dirname(os.path.abspath(__file__)); SIZE, TALL, TEX = 256, 128, 2        # 2 picture pixels for every model pixel
GOLD, CLOTH, FUR, MANE, SKIN, HORN, HOOF, WOOD, STEEL = (240, 184, 78), (196, 48, 62), (150, 84, 54), (92, 46, 38), (204, 138, 100), (248, 232, 200), (64, 42, 46), (112, 70, 54), (206, 212, 222)
c4 = lambda c, k=1: tuple(int(max(0, min(255, v * k))) for v in c) + (255,)
mix = lambda a, b, t=.5: tuple(x * (1 - t) + y * t for x, y in zip(a, b))
PARTS, BOXES, seed = {}, [], [0]
def part(name, parent, pivot, rot=(0, 0, 0)): PARTS[name] = (parent, pivot, rot)
def box(part, x, y, z, w, h, d, c, kind='skin', front=None, glow=None): BOXES.append((part, x, y, z, w, h, d, c, kind, front, glow))

part('hips', None, (0, 13, 0)); part('torso', 'hips', (0, 13, 0), (9, 0, 0)); part('head', 'torso', (0, 27, 3), (-4, 0, 0)); part('jaw', 'head', (0, 25.4, 5))
part('right_ear', 'head', (-4, 30, 1)); part('left_ear', 'head', (4, 30, 1)); part('kilt', 'hips', (0, 13, 3)); part('tail', 'hips', (0, 14, -3.4), (14, 0, 0)); part('tuft', 'tail', (0, 7, -3.4))
part('right_arm', 'torso', (-8, 25, 0), (-20, 0, -7)); part('left_arm', 'torso', (8, 25, 0), (4, 0, 9))
part('right_forearm', 'right_arm', (-10, 18.5, 0), (-20, 0, 0)); part('left_forearm', 'left_arm', (10, 18.5, 0), (-16, 0, 0)); part('axe', 'right_forearm', (-10, 11, 0), (52, 0, 12))
part('right_leg', None, (-3.6, 13, 0), (-4, 4, 0)); part('left_leg', None, (3.6, 13, 0), (-4, -4, 0)); part('right_shin', 'right_leg', (-3.6, 7, 0), (4, 0, 0)); part('left_shin', 'left_leg', (3.6, 7, 0), (4, 0, 0))

def chest(d, W, H):
    k, q = c4(SKIN, .66), c4(SKIN, 1.17); m = W // 2
    d.line([(m, 3), (m, H - 2)], fill=k); d.line([(2, H // 2 + 1), (m - 3, H // 2 + 3)], fill=k); d.line([(m + 3, H // 2 + 3), (W - 3, H // 2 + 1)], fill=k); d.line([(3, 3), (m - 4, 4)], fill=q); d.line([(m + 4, 4), (W - 4, 3)], fill=q)
    for a, b in (((6, 7), (12, 12)), ((9, 6), (14, 10))): d.line([a, b], fill=c4(mix(SKIN, (255, 214, 196), .7)))           # old scars
def belly(d, W, H):
    for y in (3, 7): d.line([(3, y), (W - 4, y)], fill=c4(SKIN, .7))
    d.line([(W // 2, 0), (W // 2, H)], fill=c4(SKIN, .68))
def face(d, W, H):
    y = H // 2 - 2
    for a, s in ((1, 1), (W - 5, -1)):
        d.rectangle((a, y - 1, a + 3, y + 2), fill=c4(MANE, .35)); d.rectangle((a + 1, y, a + 2, y + 1), fill=(255, 178, 48, 255)); d.point((a + (2 if s > 0 else 1), y + 1), fill=(40, 12, 8, 255))
        d.line([(a, y - 2), (a + 3, y - 1 if s > 0 else y - 2)], fill=c4(MANE, .7)) if s > 0 else d.line([(a, y - 1), (a + 3, y - 2)], fill=c4(MANE, .7))
def eyes(d, W, H):
    y = H // 2 - 2
    for a in (1, W - 5): d.rectangle((a, y - 1, a + 3, y + 2), fill=(120, 8, 0, 255)); d.rectangle((a + 1, y, a + 2, y + 1), fill=(255, 90, 30, 255))
def nose(d, W, H):
    for a in (2, W - 5): d.rectangle((a, 2, a + 2, 4), fill=(38, 22, 24, 255))
def split(d, W, H): d.rectangle((W // 2 - 1, 0, W // 2, H), fill=c4(HOOF, .5))
def teeth(d, W, H): d.line([(1, 0), (W - 2, 0)], fill=(236, 226, 200, 255))
SNOUT = mix(SKIN, (232, 176, 146), .5)
for S, s in (('right', -1), ('left', 1)):
    x = s * 3.6; L, K = S + '_leg', S + '_shin'
    box(L, x - 2.9, 6.5, -2.9, 5.8, 7, 6, FUR, 'fur'); box(K, x - 2.2, 2.6, -3.4, 4.4, 4.6, 4.6, FUR, 'fur'); box(K, x - 2.6, 1.6, -3.5, 5.2, 1.9, 5.3, MANE, 'fur'); box(K, x - 2.4, 0, -2.8, 4.8, 1.9, 5.7, HOOF, front=split)
    x = s * 10; A, F = S + '_arm', S + '_forearm'
    box(A, x - 2.7, 18.5, -2.9, 5.4, 8, 5.8, SKIN); box(F, x - 2.3, 12.2, -2.5, 4.6, 6.6, 5, SKIN); box(F, x - 2.7, 13, -2.9, 5.4, 3.6, 5.8, GOLD, 'metal'); box(F, x - 2.8, 14.4, -3, 5.6, .8, 6, CLOTH); box(F, x - 2.1, 9.8, -2.2, 4.2, 2.8, 4.4, SKIN)
box('torso', -5.5, 13, -3, 11, 6, 6.2, SKIN, front=belly); box('torso', -7.5, 18.5, -3.8, 15, 8, 8, SKIN, front=chest)
box('torso', -6.5, 18, -5.8, 13, 9.4, 3.2, MANE, 'fur'); box('torso', -5.2, 25.6, -4.4, 10.4, 3.4, 7, MANE, 'fur'); box('torso', -3.4, 13.6, -4.3, 6.8, 5, 2, MANE, 'fur')
for i in range(7): box('torso', -6.6 + i * 1.75, 25 - i * 1.05, 4.15 - (.9 if i > 6 else 0), 2.1, 1.6, .5, WOOD)
box('torso', -1.4, 21.2, 4.4, 2.8, 2.8, .6, GOLD, 'metal')
box('hips', -6, 12.3, -3.7, 12, 2.1, 7.5, GOLD, 'metal'); box('hips', -1.5, 12, 3.7, 3, 2.8, .7, GOLD, 'metal')
for i in range(5): u = .7 if i in (0, 4) else 0; box('kilt', -5.9 + i * 2.4, 7.2 + u, 3.1, 2.2, 5.4 - u, .9, CLOTH, 'cloth'); box('kilt', -5.95 + i * 2.4, 6.6 + u, 3.05, 2.3, .8, 1, GOLD, 'metal')
for i in range(4): box('hips', -5.6 + i * 2.9, 7.4, -4.1, 2.6, 5.2, .9, CLOTH, 'cloth'); box('hips', -5.65 + i * 2.9, 6.8, -4.15, 2.7, .8, 1, GOLD, 'metal')
for x in (-6.5, 5.6): box('hips', x, 7.6, -3.2, .9, 4.9, 6.3, CLOTH, 'cloth'); box('hips', x - .05, 7, -3.25, 1, .8, 6.4, GOLD, 'metal')
box('right_arm', -13.4, 23.6, -3.6, 6.6, 3.4, 7.2, GOLD, 'metal'); box('right_arm', -13.9, 22.2, -3.4, 2, 2.4, 6.8, GOLD, 'metal'); box('right_arm', -11.5, 26.8, -.8, 1.6, 2, 1.6, HORN); box('right_arm', -13.6, 26.4, -.7, 1.4, 1.7, 1.4, HORN)
box('tail', -.5, 7, -3.9, 1, 7, 1, FUR, 'fur'); box('tuft', -1, 4, -4.4, 2, 3.4, 2, MANE, 'fur')
box('head', -4.2, 26, -1.5, 8.4, 8, 7.5, FUR, 'fur', face, eyes); box('head', -3.4, 25, 5.5, 6.8, 4.4, 4.2, SNOUT); box('head', -3.1, 25.8, 9.6, 6.2, 3.4, .8, mix(SNOUT, (90, 50, 44), .25), front=nose)
box('head', -4.5, 31.2, 5.2, 9, 1.4, 1.5, MANE, 'fur'); box('head', -2.6, 31.5, 3.4, 5.2, 3.4, 3.1, MANE, 'fur'); box('head', -3, 27, -3.6, 6, 7.4, 2.4, MANE, 'fur')
box('jaw', -2.6, 23.9, 5, 5.2, 1.5, 4, mix(SNOUT, FUR, .3), front=teeth); box('jaw', -1.6, 21.6, 6, 3.2, 2.4, 2, MANE, 'fur')
for x, y, w, h in ((-1.3, 23.5, 2.6, .6), (-1.5, 24, .6, 1.9), (.9, 24, .6, 1.9)): box('head', x, y, 10.35, w, h, .5, GOLD, 'metal')
for S, s in (('right', -1), ('left', 1)):
    at = lambda x, w: x if s > 0 else -x - w
    box(S + '_ear', at(4, 3.6), 29.4, .6, 3.6, 1.9, 1.2, FUR, 'fur')
    for x, y, z, w, h, d, k in ((3.9, 31.6, .6, 3.2, 2.9, 2.9, .82), (6.8, 32.2, .9, 3, 2.5, 2.4, .9), (9.2, 33, 1.3, 2.2, 3.6, 2, 1), (9.6, 36.3, 1.9, 1.5, 2.6, 1.5, 1.05)): box('head', at(x, w), y, z, w, h, d, tuple(v * k for v in HORN), 'horn')
    box('head', at(6.7, .8), 32, .7, .8, 2.9, 2.8, GOLD, 'metal')
box('axe', -10.6, -3, -.6, 1.2, 33, 1.2, WOOD); box('axe', -11.2, 22, -1, 2.4, 6.4, 2, GOLD, 'metal')
for y in (9.3, 13, -3.4): box('axe', -10.9, y, -.9, 1.8, .9, 1.8, GOLD, 'metal')
for s in (-1, 1):
    for a, w, y, h, c in ((1.1, 1.6, 23, 4.4, GOLD), (2.6, 1.6, 22, 6.4, GOLD), (4.1, 1.5, 20.6, 9.2, STEEL), (5.5, .8, 19.6, 11.2, (236, 240, 246))): box('axe', -10 + (a if s > 0 else -a - w), y, -.45, w, h, .9, c, 'metal')

# ---------------------------------------------------------------- painting
def tones(c, n, lo, hi): return np.array([[v * (lo + (hi - lo) * i / (n - 1)) for v in c] for i in range(n)])
def hide(c, W, H, kind):
    seed[0] += 1; r = np.random.RandomState(seed[0]); down = np.linspace(0, 1, H)[:, None]
    if kind == 'metal': v = .5 + .3 * (.6 - 1.2 * down) + .05 * r.rand(H, W); cols = tones(c, 6, .66, 1.18)
    elif kind == 'fur': v = .42 * r.rand(1, W).repeat(H, 0) + .34 * r.rand(H, W) + .25 - .22 * down; cols = tones(c, 6, .68, 1.24)
    elif kind == 'cloth': v = .62 + .2 * np.sin(np.arange(W) * 1.9)[None] - .2 * down + .06 * r.rand(H, W); cols = tones(c, 5, .74, 1.1)
    elif kind == 'horn': v = .6 + .25 * ((np.arange(W) % 3) > 0)[None] - .25 * down + .1 * r.rand(H, W); cols = tones(c, 5, .76, 1.04)
    else: v = .62 + .2 * (r.rand(H, W) - .5) - .34 * down; cols = tones(c, 6, .78, 1.12)
    t = cols[(np.clip(v, 0, .999) * len(cols)).astype(int)]
    if W > 4 and H > 4 and kind != 'fur': t[0] *= 1.1; t[-1] *= .84; t[:, -1] *= .92
    return Image.fromarray(np.clip(t, 0, 255).astype('uint8')).convert('RGBA')
skin, glow = (Image.new('RGBA', (SIZE * TEX, TALL * TEX)) for _ in 'ab')
UV = {}; u = v = row = 0
for i in sorted(range(len(BOXES)), key=lambda i: -(BOXES[i][5] + BOXES[i][6])):
    w, h, d = BOXES[i][4:7]; W, H = math.ceil(2 * (w + d)) + 1, math.ceil(h + d) + 1
    if u + W > SIZE: u, v, row = 0, v + row, 0
    assert v + H <= TALL, 'the picture is full'
    UV[i] = (u, v); u += W; row = max(row, H)
for i, (_, x, y, z, w, h, d, c, kind, front, gl) in enumerate(BOXES):
    a, b = UV[i]
    for name, x0, y0, ww, hh, k in (('top', d, 0, w, d, 1.06), ('bottom', d + w, 0, w, d, .7), ('right', 0, d, d, h, .92), ('front', d, d, w, h, 1), ('left', d + w, d, d, h, .92), ('back', 2 * d + w, d, w, h, .9)):
        px, py = round((a + x0) * TEX), round((b + y0) * TEX); W, H = max(1, round((a + x0 + ww) * TEX) - px), max(1, round((b + y0 + hh) * TEX) - py)
        im = hide(tuple(q * k for q in c), W, H, kind)
        if name == 'front' and front: front(ImageDraw.Draw(im), W, H)
        skin.paste(im, (px, py))
        if name == 'front' and gl: e = Image.new('RGBA', (W, H)); gl(ImageDraw.Draw(e), W, H); glow.paste(e, (px, py))

# ---------------------------------------------------------------- the shape, as the game wants it
n = lambda q: f'{round(q, 3):g}f'
java = ['package com.godborn.client;\n', 'import net.minecraft.client.model.geom.PartPose;', 'import net.minecraft.client.model.geom.builders.CubeListBuilder;', 'import net.minecraft.client.model.geom.builders.LayerDefinition;',
        'import net.minecraft.client.model.geom.builders.MeshDefinition;', 'import net.minecraft.client.model.geom.builders.PartDefinition;\n', '/** Written by tools/make_minotaur.py. Change the shape there, not here. */', 'final class MinotaurShape {', '    private MinotaurShape() {}\n',
        '    static LayerDefinition create() {', '        MeshDefinition mesh = new MeshDefinition();', '        PartDefinition root = mesh.getRoot();']
var = lambda p: 'root' if p is None else ''.join(t.title() if k else t for k, t in enumerate(p.split('_')))
for p, (parent, (px, py, pz), rot) in PARTS.items():
    qx, qy, qz = PARTS[parent][1] if parent else (0, 24, 0)
    cubes = ''.join(f'\n                .texOffs({UV[i][0]}, {UV[i][1]}).addBox({n(x - px)}, {n(py - y - h)}, {n(pz - z - d)}, {n(w)}, {n(h)}, {n(d)})' for i, (q, x, y, z, w, h, d, *_) in enumerate(BOXES) if q == p)
    a = [math.radians(t) for t in rot]
    java.append(f'        PartDefinition {var(p)} = {var(parent)}.addOrReplaceChild("{p}", CubeListBuilder.create(){cubes},\n                PartPose.offsetAndRotation({n(px - qx)}, {n(qy - py)}, {n(qz - pz)}, {n(a[0])}, {n(-a[1])}, {n(-a[2])}));')
java += [f'        return LayerDefinition.create(mesh, {SIZE}, {TALL});', '    }', '}', '']
if __name__ == '__main__':
    skin.save(HERE + '/art/entity/minotaur.png'); glow.save(HERE + '/art/entity/minotaur_eyes.png')
    open(HERE + '/../src/main/java/com/godborn/client/MinotaurShape.java', 'w').write('\n'.join(java)); print(len(BOXES), 'boxes, picture used', v + row, 'of', TALL)
