"""Follows tools/shots.txt in a running game and saves a picture for every "shot" line. Used by the screenshot workflow."""
import re, subprocess, time
from mcrcon import MCRcon
sh = lambda *a: subprocess.run(a)
base = [0, 64, 0]
with MCRcon('127.0.0.1', 'test', port=25575, timeout=120) as m:
    def pos():
        q = re.search(r'\[(-?[\d.]+)d, (-?[\d.]+)d, (-?[\d.]+)d', m.command('data get entity Dev Pos')); return [float(t) for t in q.groups()]
    for c in open('tools/shots.txt'):
        c = c.strip()
        if not c or c[0] == '#': continue
        k, _, v = c.partition(' ')
        if k == 'wait': time.sleep(float(v))
        elif k == 'key': sh('xdotool', 'key', '--delay', '120', v); time.sleep(.7)
        elif k == 'mouse': sh('xdotool', 'mousemove', *v.split()); time.sleep(.4)
        elif k == 'click': sh('xdotool', 'click', v); time.sleep(.6)
        elif k == 'goto':      # a natural structure; everything after is measured from its middle, on the ground
            r = m.command('locate structure godborn:' + v); print('LOCATE', v, r, flush=True); a = re.search(r'\[(-?\d+), ~, (-?\d+)\]', r); X, Z = int(a[1]) + 7, int(a[2]) + 7
            m.command(f'tp Dev {X} 180 {Z}'); time.sleep(30); m.command(f'execute positioned {X + 7} 0 {Z} positioned over motion_blocking_no_leaves run tp Dev ~ ~ ~'); time.sleep(1)
            base = [X, pos()[1], Z]; print('BASE', base, flush=True)
        elif k == 'cam':       # stand here, look there
            x, y, z, a, b, d = [float(q) for q in v.split()]; m.command(f'tp Dev {base[0]+x} {base[1]+y} {base[2]+z} facing {base[0]+a} {base[1]+b} {base[2]+d}'); time.sleep(8)
        elif k == 'stage':     # a flat place in the sky with two walls, for filming a fight
            X, Z = int(base[0]), int(base[2]); f = lambda a, b, c, d, e, g, t: m.command(f'fill {X+a} {b} {Z+c} {X+d} {e} {Z+g} {t}')
            m.command(f'tp Dev {X+6} 206 {Z+6}'); time.sleep(3); f(-24, 199, -24, 24, 199, 24, 'minecraft:sandstone'); f(-24, 200, -24, 24, 200, 24, 'minecraft:sand'); f(-24, 201, -24, 24, 206, -24, 'godborn:desert_plaster'); f(-24, 201, -24, -24, 206, 24, 'godborn:desert_plaster')
            m.command(f'kill @e[type=godborn:{v}]'); time.sleep(2); m.command(f'summon godborn:{v} {X+4} 201 {Z+4}'); print(m.command(f'summon iron_golem {X-6} 201 {Z-8} {{attributes:[{{id:"minecraft:max_health",base:900}},{{id:"minecraft:attack_damage",base:0.1}},{{id:"minecraft:knockback_resistance",base:0.5}}],Health:900f}}'), flush=True)
        elif k == 'burst':     # name, count, creature, distance: quick pictures of a fight
            name, n, who, far = v.split(); far = float(far)
            for i in range(int(n)):
                b = f'@e[type=godborn:{who},limit=1,sort=nearest]'
                if i % 6 == 0: print(m.command(f'damage {b} 0.1 minecraft:mob_attack by @e[type=iron_golem,limit=1,sort=nearest]'), m.command(f'data get entity {b} Pos'), flush=True)
                m.command(f'execute as {b} at @s run tp Dev ~{5*far} ~{1.9*far} ~{4.2*far} facing ~ ~{1.0*far} ~'); time.sleep(.3); sh('import', '-window', 'root', f'shots/{name}_{i:02d}.png')
        elif k == 'shot': time.sleep(1); sh('import', '-window', 'root', f'shots/{v}.png')
        else: print(c, '=>', m.command(c), flush=True); time.sleep(.4)
