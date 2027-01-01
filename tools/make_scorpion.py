"""Draws the scorpions: writes their shape (client/ScorpionShape.java) and pictures (tools/art/entity). Run make_assets.py after it.
Coordinates are in pixels: x right, y up from the ground, z towards the viewer. The game counts y down and z away."""
import math, os
import numpy as np
from PIL import Image, ImageDraw
HERE = os.path.dirname(os.path.abspath(__file__)); W_, H_, TEX = 256, 128, 2
SHELL, PLATE, PALE, AMBER, DARK = (82, 62, 78), (116, 88, 100), (176, 134, 120), (255, 178, 70), (46, 34, 46)
PARTS, BOXES = {}, []
def part(name, parent, pivot, rot=(0, 0, 0)): PARTS[name] = (parent, pivot, rot)
def box(part, x, y, z, w, h, d, c, glow=False, edge=True): BOXES.append((part, x, y, z, w, h, d, c, glow, edge))
part('body', None, (0, 9, 0)); part('head', 'body', (0, 8.5, 7)); part('left_fang', 'head', (1.6, 7, 12.5)); part('right_fang', 'head', (-1.6, 7, 12.5))
# the body: overlapping plates, widest in the middle, with light glowing between them
box('body', -5.6, 5, -9.5, 11.2, 5, 17.5, SHELL); box('body', -4.6, 4.2, -8, 9.2, 1.2, 15, PALE)
for i, (z, w) in enumerate(((-10.2, 9.4), (-6.6, 12), (-3, 13.6), (.6, 13.6), (4.2, 12.4))):
    box('body', -w / 2, 8.2 + (.5 if 0 < i < 4 else 0), z, w, 3, 3.3, PLATE if i % 2 else SHELL); box('body', -w / 2 + 1, 8.6 + (.3 if 0 < i < 4 else 0), z + 3.2, w - 2, 2, .5, AMBER, True)
    box('body', -.8, 11.1 + (.5 if 0 < i < 4 else 0), z + .8, 1.6, .9, 1.9, DARK)
box('head', -5.2, 5.6, 7.4, 10.4, 5.2, 5.2, PLATE); box('head', -4.2, 10.4, 7.8, 8.4, 1, 4, SHELL); box('head', -3.6, 4.8, 8, 7.2, 1.2, 4.6, PALE)
for s in (-1, 1): box('head', s * 2.5 - 1, 8.1, 12.5, 2, 1.6, .5, AMBER, True); box('head', s * 4.2 - .5, 9.6, 12.4, 1, .9, .5, AMBER, True)
for s, n in ((-1, 'right'), (1, 'left')): box(n + '_fang', s * 1.6 - .9, 5, 12.2, 1.8, 2.4, 2.4, DARK); box(n + '_fang', s * 1.3 - .5, 3.6, 13.2, 1, 2, 1, PALE)
# the tail curls up and over the back
p = [0, 9.2, -9.5]; a = 0; parent = 'body'
for i, t in enumerate((32, 30, 31, 32, 33, 30)):
    w = 5.8 - i * .45; L = 5.6 - i * .12; part(f'tail{i}', parent, tuple(p), (t, 0, 0)); parent = f'tail{i}'
    box(parent, p[0] - w / 2, p[1] - w / 2, p[2] - L + .2, w, w, L, PLATE if i % 2 else SHELL); box(parent, p[0] - w / 2 + .5, p[1] + w / 2 - .3, p[2] - L + 1, w - 1, .9, L - 2, DARK); box(parent, p[0] - w / 2 + .6, p[1] - w / 2 + .6, p[2] - L - .1, w - 1.2, w - 1.2, .5, AMBER, True)
    p = [p[0], p[1], p[2] - L]
part('stinger', parent, tuple(p), (34, 0, 0)); x, y, z = p
box('stinger', x - 2.1, y - 2.1, z - 4.4, 4.2, 4.2, 4.5, PLATE); box('stinger', x - 1.3, y - 1.9, z - 7.4, 2.6, 2.6, 3.2, AMBER, True); box('stinger', x - .7, y - 2.3, z - 10.2, 1.4, 1.6, 3.2, (255, 214, 130), True)
for s, n in ((-1, 'right'), (1, 'left')):
    at = lambda x, w: x if s > 0 else -x - w
    for i in range(4):
        z = -6.5 + i * 3.7; l = f'{n}_leg{i}'; part(l, 'body', (s * 5.2, 8, z), (0, s * (30 - i * 20), s * 28)); box(l, at(5, 9.6), 7, z - 1, 9.6, 2, 2, PLATE if i % 2 else SHELL)
        part(f'{n}_shin{i}', l, (s * 14.2, 8, z), (0, 0, -s * 92)); box(f'{n}_shin{i}', at(14, 7), 7.2, z - .8, 7, 1.6, 1.6, SHELL); box(f'{n}_shin{i}', at(20.6, 6.4), 7.5, z - .5, 6.4, 1, 1, DARK)
    A, C, F = n + '_arm', n + '_claw', n + '_finger'
    part(A, 'body', (s * 4.6, 7.4, 9), (0, s * 58, 0)); box(A, s * 4.6 - 1.5, 6, 8.6, 3, 3, 9.6, PLATE); box(A, s * 4.6 - 1.8, 5.8, 15.6, 3.6, 3.4, 3.4, SHELL)
    part(C, A, (s * 4.6, 7.4, 18), (0, -s * 76, 0)); X = s * 4.6
    box(C, X - 2.9, 4.6, 17, 5.8, 5.6, 8, PLATE); box(C, X - 3.2, 9.6, 18, 6.4, 1.2, 6, SHELL); box(C, X - s * 1.9 - 1.1, 5.4, 24.6, 2.2, 3.8, 7.6, SHELL); box(C, X - s * 1.2 - .5, 6, 27, 1, 1.6, 4, PALE); box(C, X - 2, 6.6, 24.8, 4, 1.4, .4, AMBER, True)
    part(F, C, (X + s * 1.9, 7.4, 24.6)); box(F, X + s * 1.9 - 1.1, 5.4, 24.4, 2.2, 3.8, 8, PLATE); box(F, X + s * 1.1 - .5, 6, 26.6, 1, 1.6, 4.4, PALE)

def paint(c, W, H, r, k, glow):
    down = np.linspace(0, 1, H)[:, None]; v = .5 + .3 * (.55 - 1.1 * down) + .2 * (r.rand(H, W) - .5) if not glow else .7 + .3 * r.rand(H, W) - .3 * down
    cols = np.array([[q * (.66 + .6 * i / 5) for q in c] for i in range(6)]); t = cols[(np.clip(v, 0, .999) * 6).astype(int)] * k
    if W > 4 and H > 4 and not glow: t[0] *= 1.2; t[-1] *= .72; t[:, -1] *= .88; t[:, 0] *= 1.08
    return Image.fromarray(np.clip(t, 0, 255).astype('uint8')).convert('RGBA')
UV = {}; u = v = row = 0
for i in sorted(range(len(BOXES)), key=lambda i: -(BOXES[i][5] + BOXES[i][6])):
    w, h, d = BOXES[i][4:7]; W, H = math.ceil(2 * (w + d)) + 1, math.ceil(h + d) + 1
    if u + W > W_: u, v, row = 0, v + row, 0
    assert v + H <= H_, 'the picture is full'
    UV[i] = (u, v); u += W; row = max(row, H)
def skin(tint=None):
    im, gl = (Image.new('RGBA', (W_ * TEX, H_ * TEX)) for _ in 'ab')
    for i, (_, x, y, z, w, h, d, c, glow, e) in enumerate(BOXES):
        a, b = UV[i]; c = tint(c) if tint else c
        for j, (x0, y0, ww, hh, k) in enumerate(((d, 0, w, d, 1.08), (d + w, 0, w, d, .7), (0, d, d, h, .92), (d, d, w, h, 1), (d + w, d, d, h, .92), (2 * d + w, d, w, h, .9))):
            px, py = round((a + x0) * TEX), round((b + y0) * TEX); W, H = max(1, round((a + x0 + ww) * TEX) - px), max(1, round((b + y0 + hh) * TEX) - py)
            t = paint(c, W, H, np.random.RandomState(i * 7 + j), 1 if glow else k, glow); im.paste(t, (px, py)); glow and gl.paste(t, (px, py))
    return im, gl
n = lambda q: f'{round(q, 3):g}f'
java = ['package com.godborn.client;\n', 'import net.minecraft.client.model.geom.PartPose;', 'import net.minecraft.client.model.geom.builders.CubeListBuilder;', 'import net.minecraft.client.model.geom.builders.LayerDefinition;',
        'import net.minecraft.client.model.geom.builders.MeshDefinition;', 'import net.minecraft.client.model.geom.builders.PartDefinition;\n', '/** Written by tools/make_scorpion.py. Change the shape there, not here. */', 'final class ScorpionShape {', '    private ScorpionShape() {}\n',
        '    static LayerDefinition create() {', '        MeshDefinition mesh = new MeshDefinition();', '        PartDefinition root = mesh.getRoot();']
var = lambda p: 'root' if p is None else ''.join(t.title() if k else t for k, t in enumerate(p.split('_')))
for p, (parent, (px, py, pz), rot) in PARTS.items():
    qx, qy, qz = PARTS[parent][1] if parent else (0, 24, 0)
    cubes = ''.join(f'\n                .texOffs({UV[i][0]}, {UV[i][1]}).addBox({n(x - px)}, {n(py - y - h)}, {n(pz - z - d)}, {n(w)}, {n(h)}, {n(d)})' for i, (q, x, y, z, w, h, d, *_) in enumerate(BOXES) if q == p)
    a = [math.radians(t) for t in rot]
    java.append(f'        PartDefinition {var(p)} = {var(parent)}.addOrReplaceChild("{p}", CubeListBuilder.create(){cubes},\n                PartPose.offsetAndRotation({n(px - qx)}, {n(qy - py)}, {n(qz - pz)}, {n(a[0])}, {n(-a[1])}, {n(-a[2])}));')
java += [f'        return LayerDefinition.create(mesh, {W_}, {H_});', '    }', '}', '']
im, gl = skin()
if __name__ == '__main__':
    im.save(HERE + '/art/entity/giant_scorpion.png'); gl.save(HERE + '/art/entity/scorpion_glow.png')
    skin(lambda c: tuple(x * .55 + y * .45 for x, y in zip(c, (232, 176, 120))))[0].save(HERE + '/art/entity/scorpling.png')
    open(HERE + '/../src/main/java/com/godborn/client/ScorpionShape.java', 'w').write('\n'.join(java)); print(len(BOXES), 'boxes, picture used', v + row, 'of', H_)
