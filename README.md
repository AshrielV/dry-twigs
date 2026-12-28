# Dry Twigs

A NeoForge 1.21.1 mod about tinder-dry things: blocks that burn far faster and throw fire much further,
plus moss, melons and cobwebs that burn, new dry, flammable blocks, a flower that won't burn, and spore blossoms that hold fire back.

## Faster, hungrier fire

Configured blocks burn faster and spread fire much harder:

- **burn**: how quickly fire consumes the block.
- **spread**: how strongly the block pulls fire onto the air around it.
- **tick speed**: how often fire next to it updates.

Out of the box:

| Blocks | Where | burn | spread | tick speed |
|---|---|---|---|---|
| `#minecraft:leaves` | the Nether only | ×5 | ×10 | ×3 |
| `#drytwigs:tinder` (thorns, bursting thorns, twig bundle) | every dimension | ×3 | ×5 | ×2 |

These are only the default rules. Change or remove them in the [config](#configuration): without its rule,
tinder burns at the same rate as vanilla vines and grass.

## Vanilla blocks that now burn

Fire and lava can set these alight:

| Block | Burns like |
|---|---|
| Moss block, moss carpet | slow to catch, quickly eaten (the values pale moss has in later Minecraft versions) |
| Cobweb | grass: gone in a flash |
| Melon | planks |

A melon that burns up explodes weakly, at a ghast fireball's strength. It hurts anything close by and breaks
soft blocks such as dirt, but not stone, and it doesn't blow the fire out. Set the strength with
`melon.explosionPower`; 0 turns it off.

### Any other block

Two block tags, empty by default, let a data pack do the same to any block of any mod:

| Tag | What it does |
|---|---|
| `#drytwigs:flammable` | Fire and lava can set these blocks alight, and they burn like planks. A block that burns already keeps its own speed. To make one burn faster, add it to `#drytwigs:tinder` as well, or give it a [fire rule](#configuration). |
| `#drytwigs:shatters` | Fire breaks these blocks: as soon as it has consumed one of them, or any block beside one, that one shatters with a crack of glass and flying shards, and drops nothing. They need not burn themselves. Broken in any other way they drop what they always do. |

For example, `data/drytwigs/tags/block/shatters.json` in a data pack: `{"values": ["minecraft:sea_lantern"]}`.
Both tags are read again by `/reload`.

## Blocks

- **Thorns**: a thin, non-solid briar placed face by face like glow lichen. Tiny hooked thorns, drawn as
  little flat planes, stand out from its surface.
  - Anything moving through it is slowed and pricked like a sweet berry bush, but with no knockback, and only
    near the faces that carry thorns.
  - Pathfinding mobs route around it.
  - Spiders and cave spiders are immune by default (configurable).
- **Bursting Thorns**: looks exactly like thorns, apart from a rare, slow green drip from its front.
  - A block update next to it, or breaking it, makes it spray tiny thorn shards away from its surface.
  - The shards fly out low and fast, 6–7 blocks on flat ground, and prick what they hit. Whoever is standing in
    the thorns takes the full spray. Each shard that hits a player has a small chance (10% by default) to give them
    Poison I for 5 seconds. The rest lodge in the ground for a moment, then vanish.
  - Bursting spends it, leaving ordinary thorns behind. Neighbouring bursting thorns can set each other off.
  - It can't be crafted. Silk touch collects it without a burst.
- **Twig Bundle**: a slab-height mess of sticks.
  - The first mob to walk on it crunches it flat to snow-layer height with a loud *snap*. After that it can
    be walked through.
  - If a player crunched it, every hostile mob within 32 blocks is alerted to them.
  - Sneaking players don't crunch it. Neither does anything Bane of Arthropods affects (the
    `#minecraft:sensitive_to_bane_of_arthropods` tag), so other mods' arthropods tread quietly too.
  - Mobs path around it like magma: it costs them a lot, but they'll still cross it if there is no other way.
  - **Leaf disguise:** right-click it with any leaves to cover it in that leaf texture (biome-tinted). A
    disguised bundle isn't avoided. When it collapses, the leaves go flying and are gone.
- **Brush Pile**: a full block of the same stuff. It softens falls like a hay bale and is very flammable.
  While it burns, it spits glowing lava embers out of its top.
  - A new fire starts wherever each ember lands.
  - An ember that hits a mob or player sets it on fire, unless it's fire-immune.
- **Bursting Log**: a smouldering log with a slowly pulsing side texture. When broken or burned, it bursts
  with a crack and flings 4–8 embers in every direction. It can't be crafted.

- **Crackle Flower**: a papery, yellow-stained rose on a brown woody stem.
  - It gives off light level 7 and sheds the odd fleck of white ash, which drifts slowly up and away.
  - It doesn't burn, and neither does its item: a dropped flower survives fire. Lava still destroys it.
  - It grows on solid stone and dirt type blocks, logs and brush piles (the `#drytwigs:crackle_flower_ground` tag).
  - Dropped on any of those, it plants itself again after lying still for a moment (1.5 seconds). A dropped
    stack plants one flower; the rest stay as items.
  - It burns like coal in a furnace, and one flower and a stick make four torches.
  - It counts as a small flower: bees like it, and in suspicious stew it gives fire resistance. It can also be
    composted, or put in a flower pot, where it keeps its glow and its ash.

### Spore blossoms

Spore blossoms protect the area they fill with particles: 10 blocks to each side, from the blossom's own layer
down to 9 below it.

- Once a second, each blossom puts out the fire nearest to it in that area, soul fire included.
- That stops small outbreaks, but a big blaze can spread faster than a blossom can smother it. Several
  blossoms work together.
- Campfires, lava and burning mobs aren't affected. With `doFireTick` off, blossoms leave fires alone.

Blossoms don't scan blocks to find fire. The mod keeps a list of the fires near blossoms and updates it as
blocks change. This also works at every height in very tall worlds that load the sections of a chunk
separately, such as those of Better Cubic Chunks.

### Burning mobs

Burning mobs (never players) have a small chance each tick to set the ground under them alight.

- By default: every hostile mob in the Nether.
- Which mobs, which dimensions and the chance are configurable.

### Drops

Thorns, twig bundles and brush piles drop a few sticks unless broken with shears or silk touch. Bursting
thorns need silk touch.

### Recipes

| Result | Recipe |
|---|---|
| 6 Thorns | Sticks in an X (corners and centre) |
| 3 Twig Bundles | 6 sticks (2 rows of 3) |
| 1 Brush Pile | 2 twig bundles stacked |
| 2 Twig Bundles | 1 brush pile |
| 4 Torches | 1 crackle flower and 1 stick |

## Embers and Living Wind

Embers are drawn with the vanilla `minecraft:lava` particle sprite and fly like lava particles. Each one is
a lightweight server-side object, though, not a client particle.

Living Wind pushes client particles around, so a purely client-side particle would drift away from the spot
where the server started its fire. Because the server decides where each ember goes, the place you see it
land is the place the fire starts, for every player.

With the server edition of [Living Wind](https://github.com/MacatMovie/Living_Wind) (`livingwind`)
installed, embers are carried by its wind through `WindApi.getAt`. There is no hard dependency; the mod uses
reflection.

The client-only edition (`livingwind_client`) simulates wind separately for each player, so it can't steer
anything authoritative. With it, embers fly un-blown. Tune or disable the push with
`brush_pile_embers.livingWindStrength`.

## Configuration

The config file is `config/drytwigs-common.toml`. It can also be edited in-game from the mod list.

Fire rules are strings of the form:

```
target | dimensions | burn | spread [| tick_speed]
```

| Part | Accepted values |
|---|---|
| `target` | `#namespace:tag`, `@namespace` (or `namespace:*`) for every block of a mod, or `namespace:block` |
| `dimensions` | `*`, or a comma list such as `minecraft:the_nether,minecraft:overworld`. Prefix an entry with `!` to exclude it (`!minecraft:the_end` alone means "everywhere but the End"). |
| `burn` / `spread` / `tick_speed` | Multipliers. When several rules match a block, the highest value of each multiplier wins. |

A block has to be flammable already for `burn` and `spread` to change anything. Multipliers below 1 slow a block
down, and a `burn` of 0 means fire never consumes it.

Examples:

```toml
rules = [
  "#minecraft:leaves | minecraft:the_nether | 5.0 | 10.0 | 3.0",
  "#drytwigs:tinder | * | 3.0 | 5.0 | 2.0",
  "@biomesoplenty | minecraft:overworld | 2.0 | 2.0",
  "minecraft:hay_block | !minecraft:the_end | 4.0 | 4.0 | 2.0"
]
```

To give the brush pile the tinder treatment, add it to the `drytwigs:tinder` block tag with a datapack, or
add a rule for `drytwigs:brush_pile`.

Burning-mob rules use the same idea, with the format `mobs | dimensions | chance_per_tick`.

- `mobs` can be:
  - `hostile` (any monster)
  - `*` (any mob)
  - `#namespace:tag` (an entity type tag)
  - `@namespace` or `namespace:*` (every mob from a mod)
  - `namespace:entity` (a single mob)
- The default rule is:

```toml
rules = ["hostile | minecraft:the_nether | 0.01"]
```

Thorn immunity (`thorns.immuneMobs`) takes the same mob entries. The default is spiders and cave spiders.

Other options:

- Thorn damage.
- Shard count, damage and poison chance.
- Twig bundle alerts:
  - on/off
  - radius
  - whether non-player mobs crunching it also send hostiles to investigate
- Ember options:
  - chance, count, launch speed and ignite chance
  - how long they set mobs on fire for
- How many embers a bursting log throws.
- How strongly a burnt melon explodes.
- Spore blossom fire suppression: on/off, and how many fires each blossom puts out per second.

Embers respect the `doFireTick` gamerule and rain.

## Building

```
./gradlew build             # jar in build/libs
./gradlew runGameTestServer # automated in-game tests
```

`tools/` holds the deterministic Python generators for the textures, the thorns model and the JSON data.
