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
        elif k == 'gift':      # god, gift, how many normal hits first: try it out on some husks and report what happened
            god, gift, hits = v.split(); X, Z = int(base[0]), int(base[2])
            for q in ('kill @e[type=husk]', 'kill @e[type=item]', 'effect clear Dev', 'effect give Dev minecraft:resistance infinite 4 true', f'execute as Dev run godborn god {god}', 'execute as Dev run godborn cooldowns', 'clear Dev', f'item replace entity Dev weapon.mainhand with godborn:{gift}', f'tp Dev {X} 201 {Z+8} 180 8'): m.command(q)
            time.sleep(1.5)
            for a, b in ((0, 0), (-3, -2), (3, -2), (1, -5), (-5, 9)): m.command(f'summon husk {X+a}.5 201 {Z+b+5.5} {{NoAI:{1 if hits != "0" else 0}b,PersistenceRequired:1b,Tags:["t"],attributes:[{{id:"minecraft:max_health",base:70}}],Health:70f,equipment:{{}}}}')
            hp = lambda: re.findall(r'(\d+\.\d+)f', m.command('execute as @e[type=husk,tag=t] run data get entity @s Health'))
            time.sleep(.6); sh('import', '-window', 'root', f'shots/g_{gift}_0.png')
            for i in range(int(hits)): sh('xdotool', 'click', '1'); time.sleep(1.1)
            if int(hits): print('HITS', gift, hp(), flush=True); sh('import', '-window', 'root', f'shots/g_{gift}_1.png')
            sh('xdotool', 'click', '3')
            for i in (2, 3, 4): time.sleep(.12); sh('import', '-window', 'root', f'shots/g_{gift}_{i}.png')
            time.sleep(1.2); print('USED', gift, hp(), m.command('data get entity Dev Health'), m.command('data get entity Dev active_effects')[:300], flush=True)
        elif k == 'power':     # god, key, whether the husks can move: use a power and report what happened
            god, key, alive = v.split(); X, Z = int(base[0]), int(base[2])
            for q in ('kill @e[type=husk]', 'kill @e[type=item]', 'kill @e[type=wolf]', 'effect clear Dev', 'clear Dev', 'effect give Dev minecraft:resistance infinite 4 true', f'execute as Dev run godborn god {god}', *['execute as Dev run godborn favor'] * (0 if key == 'r' else 2), 'execute as Dev run godborn cooldowns', f'tp Dev {X} 201 {Z+8} 180 8'): m.command(q)
            time.sleep(1.5)
            for a, b in ((0, 0), (-3, -2), (3, -2), (1, -5), (-5, 9)): m.command(f'summon husk {X+a}.5 201 {Z+b+4.5} {{NoAI:{1 - int(alive)}b,PersistenceRequired:1b,Tags:["t"],attributes:[{{id:"minecraft:max_health",base:70}}],Health:70f}}')
            hp = lambda: re.findall(r'(\d+\.\d+)f', m.command('execute as @e[type=husk,tag=t] run data get entity @s Health'))
            time.sleep(.5); sh('xdotool', 'key', key)
            for i in range(3): time.sleep(.15); sh('import', '-window', 'root', f'shots/p_{god}_{key}_{i}.png')
            time.sleep(3 + 4 * int(alive)); sh('import', '-window', 'root', f'shots/p_{god}_{key}_3.png'); print('POWER', god, key, hp(), pos(), m.command('data get entity Dev Health'), m.command('data get entity Dev active_effects')[:330], flush=True)
        elif k == 'sea':       # a deep pool in the sky, 120 blocks across
            X, Z = int(base[0]), int(base[2]); m.command(f'tp Dev {X} 212 {Z}'); time.sleep(8)
            for y, t in [(y, 'minecraft:stone') for y in (192,)] + [(y, 'minecraft:' + v) for y in range(193, 201)]:
                r = m.command(f'fill {X-60} {y} {Z-60} {X+60} {y} {Z+60} {t}')
            for a, b, c, d in ((-61, -61, 61, -61), (-61, 61, 61, 61), (-61, -61, -61, 61), (61, -61, 61, 61)): m.command(f'fill {X+a} 192 {Z+b} {X+c} 202 {Z+d} minecraft:stone_bricks')
            print('SEA', r, flush=True)
        elif k == 'sail':      # ship, crew size: take it out for a test drive
            ship, crew = v.split(); X, Z = int(base[0]), int(base[2]); S = f'@e[type=godborn:{ship},limit=1,sort=nearest]'
            for q in ('kill @e[type=mannequin]', 'kill @e[type=drowned]', 'gamemode survival Dev', 'effect give Dev minecraft:resistance infinite 4 true', f'tp Dev {X+3} 202 {Z+40} 180 0', f'summon godborn:{ship} {X} 200.6 {Z+40} {{Rotation:[180f,0f]}}', f'ride Dev mount {S}'): print(m.command(q)[:120], flush=True)
            for i in range(int(crew)): m.command(f'summon mannequin {X} 204 {Z+40} {{Tags:["c{i}"],hide_description:true}}'); m.command(f'ride @e[tag=c{i},limit=1,sort=nearest] mount {S}')
            tap = lambda: (sh('xdotool', 'keydown', 'space'), time.sleep(.25), sh('xdotool', 'keyup', 'space')); img = lambda n: sh('import', '-window', 'root', f'shots/s_{ship}_{n}.png'); m.command(f'summon drowned {X} 200.3 {Z-8} {{NoAI:1b,NoGravity:1b,PersistenceRequired:1b,attributes:[{{id:"minecraft:max_health",base:200}}],Health:200f}}')
            time.sleep(2); img('0_view'); m.command('rotate Dev 225 14'); time.sleep(1.5); img('1_side'); print('START', ship, pos(), flush=True)
            if ship == 'war_trireme': m.command('rotate Dev 180 1'); time.sleep(.5); tap(); time.sleep(1.5); print('BOLT', m.command('data get entity @e[type=drowned,limit=1] Health'), flush=True)
            sh('xdotool', 'keydown', 'w'); time.sleep(2.5); img('2_going'); m.command('rotate Dev 215 20'); time.sleep(1.5); img('3_going'); print('SAILED', pos(), flush=True); time.sleep(3); print('RAM', m.command('data get entity @e[type=drowned,limit=1] Health'), pos(), flush=True)
            sh('xdotool', 'keydown', 'd'); time.sleep(3); img('4_turning'); print('TURNED', pos(), m.command(f'data get entity {S} Rotation'), flush=True); sh('xdotool', 'keyup', 'd'); time.sleep(6); sh('xdotool', 'keyup', 'w'); time.sleep(2); print('WALL', pos(), flush=True)
            if ship == 'poseidons_chariot':
                m.command('rotate Dev 0 60'); sh('xdotool', 'keydown', 'w'); time.sleep(1.2); img('5_dive'); print('DIVE', pos(), flush=True); sh('xdotool', 'keyup', 'w'); sh('xdotool', 'keydown', 'space'); time.sleep(2.5); sh('xdotool', 'keyup', 'space'); print('RISE', pos(), flush=True)
            sh('xdotool', 'key', 'F5'); sh('xdotool', 'key', 'F5'); time.sleep(.5); m.command(f'execute as Dev at @s rotated as {S} run rotate Dev ~ 5'); time.sleep(.5); img('5_helm')
            if ship in ('merchant_ship', 'argo'): sh('xdotool', 'key', 'e'); time.sleep(1); img('6_hold'); sh('xdotool', 'key', 'Escape'); time.sleep(.5)
            if ship == 'argo':
                tap(); time.sleep(.5); img('7_home'); m.command('gamerule immediate_respawn true'); print(m.command('kill Dev')); time.sleep(9); img('8_woke'); print('WOKE', pos(), m.command(f'data get entity {S} Pos'), m.command('data get entity Dev Health'), flush=True)
            sh('xdotool', 'keydown', 'Shift_L'); time.sleep(.4); sh('xdotool', 'keyup', 'Shift_L'); time.sleep(2); m.command('rotate Dev 200 25'); time.sleep(1); img('9_deck'); print('OFF', pos(), m.command(f'data get entity {S} Pos'), flush=True)
            m.command(f'kill {S}'); m.command('kill @e[type=item]')
        elif k == 'burst':     # name, count, creature, distance: quick pictures of a fight
            name, n, who, far = v.split(); far = float(far)
            for i in range(int(n)):
                b = f'@e[type=godborn:{who},limit=1,sort=nearest]'
                if i % 6 == 0: print(m.command(f'damage {b} 0.1 minecraft:mob_attack by @e[type=iron_golem,limit=1,sort=nearest]'), m.command(f'data get entity {b} Pos'), flush=True)
                m.command(f'execute as {b} at @s run tp Dev ~{5*far} ~{1.9*far} ~{4.2*far} facing ~ ~{1.0*far} ~'); time.sleep(.3); sh('import', '-window', 'root', f'shots/{name}_{i:02d}.png')
        elif k == 'shot': time.sleep(1); sh('import', '-window', 'root', f'shots/{v}.png')
        else: print(c, '=>', m.command(c), flush=True); time.sleep(.4)
