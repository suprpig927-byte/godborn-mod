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
    o = find('oasis_town')
    if o:
        load(o, -64, 96)
        check('people live in Oasis Town', count(f'type=godborn:townsfolk,{near(o, 100)}') >= 12)
        check('the inn has camels', count(f'type=minecraft:camel,{near(o, 100)}') >= 3)
        check('the lake has water', bool(re.search(r'filled [1-9]', run(f'fill {o[0] + 20} 50 {o[1] + 40} {o[0] + 30} 200 {o[1] + 48} minecraft:gold_block replace minecraft:water'))))
        run('forceload remove all')
    ruins = {n: find(n + '_ruined') for n in ('olive_hills', 'oasis_town')}
    for n, boss in (('olive_hills', 'cyclops'), ('oasis_town', 'giant_scorpion')):
        p = ruins[n]
        if not p: continue
        load(p, -64, 96)
        check(f'the {boss} lives in {n}', count(f'type=godborn:{boss},{near(p, 100)}') == 1)
        check(f'nobody lives in ruined {n}', count(f'type=godborn:townsfolk,{near(p, 100)}') == 0)
        if n == 'oasis_town': check('scorplings roam the ruins', count(f'type=godborn:scorpling,{near(p, 100)}') >= 3)
        run(f'kill @e[type=godborn:{boss},{near(p, 100)}]', 1); run(f'kill @e[type=godborn:scorpling,{near(p, 100)}]', 1)
    time.sleep(240)
    for n, hole in (('olive_hills', 'coarse_dirt'), ('oasis_town', 'sand')):
        p = ruins[n]
        if not p: continue
        if n == 'olive_hills':
            mended = run(f'fill {p[0] + 6} 55 {p[1] + 20} {p[0] + 9} 154 {p[1] + 78} minecraft:gold_block replace minecraft:{hole}')
            left = re.search(r'filled (\d+)', mended); check('the road was mended', not left or int(left[1]) < 6)     # a few natural patches may sit under it
        check(f'the people are back in {n}', count(f'type=godborn:townsfolk,{near(p, 100)}') >= 12)
    run('forceload add 0 0 16 16', 3)
    for ship in ('fishing_skiff', 'merchant_ship', 'war_trireme', 'argo', 'charons_ferry', 'poseidons_chariot'):
        run(f'summon godborn:{ship} 8 150 8', 0.5); check(f'{ship} launches', count(f'type=godborn:{ship}') == 1); run(f'kill @e[type=godborn:{ship}]', 0.5)
    run('summon godborn:minotaur 8 150 8'); run('setblock 8 149 8 godborn:altar')
    check('labyrinth treasure', 'Dropped' in run('loot spawn 8 150 8 loot godborn:chests/labyrinth'))
    for c in ('town', 'temple', 'bakery', 'olive_press', 'winery', 'granary', 'caravan', 'glassworks', 'dye_works', 'spice_market'): check(c + ' treasure', 'Dropped' in run(f'loot spawn 8 150 8 loot godborn:chests/{c}', 0.2))
    check('scorpion treasure', 'Dropped' in run('loot spawn 8 150 8 loot godborn:entities/giant_scorpion'))
    check('cyclops treasure', 'Dropped' in run('loot spawn 8 150 8 loot godborn:entities/cyclops'))
    run('save-all flush', 5)
print('ALL GOOD' if not fails else 'FAILED: ' + '; '.join(fails)); sys.exit(1 if fails else 0)
