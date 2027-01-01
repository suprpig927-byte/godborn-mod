# Godborn

You're a demigod. Discover your godly parent, earn their favor, grow stronger and hunt the monsters of myth with your friends.

**Minecraft Java 26.4.1, NeoForge 26.4.1, Java 25.** In multiplayer, the server and every player need the mod.

## Playing

| Key | Does |
|---|---|
| G | God menu at first, then your skill tree |
| R | First power |
| V | Second power (level 3) |

- **Choose a parent** when the menu opens, or let the Fates pick at random. The choice is permanent.
- **Earn favor** by slaying monsters, or by right-clicking an Altar of the Gods with an offering. Each god has favorites. Every level gives a skill point.
- **Villages** in newly explored land are built in plaster and stone with marble columns and orange tiled roofs.
- **Olive Hills** is the first full Greek town: a temple, a market square, huge wheat fields and shops with their own trades (`/locate structure godborn:olive_hills`). Look for it in plains, meadows and forests.
- **Patron gods:** every town follows a god, shown on its banners and statue. In your own parent's town, prices are lower and offerings count double.
- **Monster hunts:** right-click the notice board in the square, follow the directions, kill the beast, then return to any notice board to be paid. Friends nearby on the same hunt share the kill.
- **Burned Olive Hills** is the same town in ruins (`/locate structure godborn:olive_hills_ruined`), with a Cyclops living in the fields. Kill it and the town rebuilds itself one building at a time while you're near.
- **Beating the Cyclops:** run when it lifts its club, keep moving when it throws (smoke shows where the boulder lands), and shoot it in the eye to blind it.
- **Labyrinths** appear across the Overworld with the Minotaur in the middle (`/locate structure godborn:labyrinth`). You can also call it by offering a Bull Idol at an altar.
- **Beating the Minotaur:** when it paws the ground, get a wall or pillar behind you and dodge. Crashing stuns it, and it takes double damage while stunned.

| God | Powers | Blessing | Weakness |
|---|---|---|---|
| Zeus | Thunderbolt, Wind Leap | Immune to lightning, stronger in rain | Weaker without open sky |
| Poseidon | Tidal Wave, Riptide | Breathes water, swims fast, stronger when wet | Weaker in deserts and the Nether |
| Hades | Shadow Step, Raise Dead | Night vision, stronger at night and in the Nether | Weaker in sunlight |
| Ares | Blood Rush, War Cry | Hits harder when hurt | Can't heal during War Cry |
| Athena | Owl's Insight, Aegis | Takes 12% less damage | 10% less weapon damage |
| Hephaestus | Forge Fire, Automaton | Fireproof | 8% slower |

### Recipes

- **Altar:** gold, flint and steel, gold / marble in the middle / three marble. Quartz blocks and marble bricks work too.
- **Bull Idol:** bone, empty, bone / gold, leather, gold / gold in the middle.
- **Marble:** 8 calcite around 1 quartz. **Roof Tiles:** 8 terracotta around 1 brick.

### Testing commands (operators)

`/godborn god zeus`, `/godborn favor`, `/godborn cooldowns`, `/godborn reset`

## Planned

1. The other towns and their ruins: Harbor Town, Oasis Town, Snow Peaks and Cretan Palace
2. The Great City, one per world
3. Ascension, then challenging the gods in their own realms: Zeus, Athena, Poseidon, Hades and Ares
4. More pantheons, such as Norse and Egyptian
5. Maybe later: rivalries between gods

## Building

Every push builds the mod and tests it on a server (see the Actions tab). The jar is the `godborn` download on a finished run. On your own computer: `./gradlew build`, then look in `build/libs`.

Textures, models, recipes and loot come from `tools/make_assets.py`. Town buildings come from `tools/make_towns.py`.
