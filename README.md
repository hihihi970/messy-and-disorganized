# Messy and Disorganized

A grab-bag Fabric mod for **Minecraft 26.3**. The name is honest: lots of unrelated things, wild ideas, and every one of them actually works.

---

## Requirements

| Item | Version |
|---|---|
| Minecraft | 26.3 |
| Fabric Loader | 0.20.1 (minimum 0.19.3) |
| Fabric API | 0.165.0+26.3 or newer |
| Java | 25 |

Drop `Messy-and-Disorganized-x.x.x.jar` into `.minecraft/mods/`. Works on both client and server.

---

## What's inside

### Mobs

- **Chef Creeper** — 12 damage melee, random left/right cleaver swings, immune to explosions. Spawns **only** from spawners inside the Abandoned Restaurant, never in the wild. Drops 1 raw beef + 3 gunpowder + 2 cleavers.
- **Boxer Skeleton** — a skeleton that throws punches; beating it with knuckles unlocks its own advancement.
- **Wisdom Iron Golem** — places blocks, dodges, trips, and drops a smoking TNT on death.
- **Crazy Slime** — ignites a firework when it gets close, splits into three smaller slimes when killed.
- **Nameless Zombie** — fast, poisonous, flickers.
- **Berserk Iron Golem** — the nastier version, with telegraphed smashes and sweeps.

### Weapons and items

- **Cleaver** — 12 damage, 131 durability.
- **Knuckles** — 2 damage, 0.4 s combo, no knockback.
- **Spiked Knuckles** — 4.5 damage, degrades into plain Knuckles when worn out.
- **Peach Wood Sword**, **Ender Sodium Sword**, **Saw**, **Light Hammer** (the higher you fall from, the harder it hits).
- **Javelin** (throwable; killing from 50 blocks away unlocks an advancement), **Boomerang** (curves out and flies back to your hand).
- **Slime Shield** (bounces several mobs away at once), **Sealed Bags** (lava / water / air).
- **Sprayer**, **Mob Firework** (strap it to a mob and send it flying), **Firework Hook**, **Bottled Firework Rocket**, **Light Suppressor**, **Spikes**.

### Ender Sodium (new in 1.1.0)

- **Ender Sodium Ore** — a purple ore that generates underground and drops Ender Sodium.
- **Ender Sodium tools** — sword, pickaxe, shovel, axe and hoe, with damage and durability matching the same tier of vanilla tools.
- **Ender Sodium Spear** — 1.5× an iron spear's damage, otherwise identical to an iron spear.
- **Ender Sodium Javelin** — double an iron javelin's durability (500), same throw damage as an iron javelin. Hold right-click to charge: longer charge means higher speed. Hitting a mob costs 1 durability, it breaks at zero, and Loyalty brings it back to your hand.
- **Seven javelin tiers** (wood / stone / copper / iron / gold / diamond / netherite), all with charged throwing plus their own in-flight model and texture.

### Enchantments

- **Explosion Attachment** — hits explode without hurting you.
- **Lightning Attachment** — hits summon lightning.
- **Charge** — attacking dashes you forward and knocks enemies away.

### Structures

- **Abandoned Restaurant** — a ruined restaurant with a loot chest on the counter (7 kinds of food, 1–15 per slot) and a Cook Creeper spawner at each end.
- **Bedrock Arena** — a red-vs-blue team fight arena.

### Advancements

14 in total, including one hidden easter egg:

- **Even Kung Fu Fears a Cleaver** — kill a Boxer Skeleton with a Cleaver (hidden after "Who's The Boxer Now").

---

## Repository layout

```
java/                    Java sources (entities, items, rendering, mixins)
assets/zaluanwuzhang/    textures, models, language files
data/zaluanwuzhang/      loot tables, structures, recipes, advancements, enchantments
fabric.mod.json          mod metadata
zaluanwuzhang.mixins.json
tools/                   local build and validation scripts
docs/                    screenshots
```

## Building

There is no Gradle project — the jar is built by `tools/make_jar.py`, which calls `javac` directly:

```bash
python tools/make_jar.py
```

The paths to the JDK, the Minecraft client jar and the libraries are hard-coded for the build machine. On another machine you will need to edit the `src` / `out` / `javac` entries and provide Java 25 plus the matching client jar.

## License

MIT, see [LICENSE](LICENSE).
