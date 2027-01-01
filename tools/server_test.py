"""Visits places the world made by itself on a test server, and checks that everything in them works. Used by the build."""
import re, sys, time
from mcrcon import MCRcon

fails = []
with MCRcon('127.0.0.1', 'test', port=25575, timeout=240) as m:
    def run(c, wait=1.0):
        r = m.command(c); print(c, '=>', r, flush=True); time.sleep(wait); return r
    def check(what, ok):
        print('PASS' if ok else 'FAIL', what, flush=True)
        if not ok: fails.append(what)
    def count(sel):
        r = run(f'execute if entity @e[{sel}]', 0.2); n = re.search(r'Count: (\d+)', r); return int(n[1]) if n else 0
    def find(name):
        r = run('locate structure godborn:' + name); p = re.search(r'\[(-?\d+), ~, (-?\d+)\]', r)
        check(f'the world has {name}', bool(p)); return (int(p[1]), int(p[2])) if p else None
    def load(p, low, high):
        run(f'forceload add {p[0] + low} {p[1] + low} {p[0] + high} {p[1] + high}', 25)
    near = lambda p, r: f'x={p[0] - r},y=-64,z={p[1] - r},dx={2 * r},dy=384,dz={2 * r}'

    def built(p, block):      # swaps one special block near the middle of town, which only works if it's there
        return bool(re.search(r'filled [1-9]', run(f'fill {p[0] + 4} 40 {p[1] + 4} {p[0] + 11} 319 {p[1] + 11} minecraft:gold_block replace godborn:{block}')))
    run('locate structure #minecraft:village')
    p = find('labyrinth')
    if p: load(p, -32, 48); check('the Minotaur is home', count(f'type=godborn:minotaur,{near(p, 60)}') == 1)
    p = find('olive_hills')
    if p:
        load(p, -64, 96)
        check('people live in Olive Hills', count(f'type=godborn:townsfolk,{near(p, 100)}') >= 12)
        check('the town has its statue', built(p, 'patron_statue'))
        check('the stable has horses', count(f'type=minecraft:horse,{near(p, 100)}') >= 3)
    p = find('olive_hills_ruined')
    if p:
        load(p, -64, 96)
        check('a Cyclops lives in the ruins', count(f'type=godborn:cyclops,{near(p, 100)}') == 1)
        check('nobody lives in the ruins', count(f'type=godborn:townsfolk,{near(p, 100)}') == 0)
        run(f'kill @e[type=godborn:cyclops,{near(p, 100)}]', 1)
        time.sleep(240)
        mended = run(f'fill {p[0] + 6} 55 {p[1] + 20} {p[0] + 9} 154 {p[1] + 78} minecraft:gold_block replace minecraft:coarse_dirt')
        check('the road was mended', 'No blocks were filled' in mended)
        check('killing it brings the people back', count(f'type=godborn:townsfolk,{near(p, 100)}') >= 12)
    run('summon godborn:minotaur 8 150 8'); run('setblock 8 149 8 godborn:altar')
    check('labyrinth treasure', 'Dropped' in run('loot spawn 8 150 8 loot godborn:chests/labyrinth'))
    for c in ('town', 'temple', 'bakery', 'olive_press', 'winery', 'granary'): check(c + ' treasure', 'Dropped' in run(f'loot spawn 8 150 8 loot godborn:chests/{c}', 0.2))
    check('cyclops treasure', 'Dropped' in run('loot spawn 8 150 8 loot godborn:entities/cyclops'))
    run('save-all flush', 5)
print('ALL GOOD' if not fails else 'FAILED: ' + '; '.join(fails)); sys.exit(1 if fails else 0)
