# Dry Twigs

A NeoForge 1.21.1 mod about tinder-dry things: blocks that burn far faster and throw fire much further,
plus three new dry, flammable blocks.

## Faster, hungrier fire

Configured blocks burn faster and spread fire much harder:

- **burn**: how quickly fire consumes the block.
- **spread**: how strongly the block pulls fire onto the air around it.
- **tick speed**: how often fire next to it updates.

Out of the box:

| Blocks | Where | burn | spread | tick speed |
|---|---|---|---|---|
| `#minecraft:leaves` | the Nether only | ×5 | ×10 | ×3 |
| `#drytwigs:tinder` (thorns, twig bundle) | every dimension | ×3 | ×5 | ×2 |

## Blocks

- **Thorns**: a thin, non-solid briar placed face by face like glow lichen. It has tiny hooked wooden thorns
  sticking out of its surface. Anything that moves through it gets pricked, like a sweet berry bush, but only
  near the faces that carry thorns. It is flammable, and breaking it crunches.
- **Twig Bundle**: a slab-height mess of sticks. The first mob to walk on it crunches it flat to snow-layer
  height with a loud *snap*. If that mob is a player, every hostile mob within 32 blocks is alerted to them:
  - Mobs close enough to track the player target them.
  - Mobs further away head for the spot.
  - Brain-driven mobs (piglins, hoglins and so on) walk toward the noise.
  - Neutral mobs are left alone.
  - Sculk sensors hear it too.
- **Brush Pile**: a full block of the same stuff. It softens falls like a hay bale and is very flammable.
  While it burns, it spits glowing lava embers out of its top, and **a new fire starts wherever each ember
  lands**.

### Recipes

| Result | Recipe |
|---|---|
| 6 Thorns | Sticks in an X (corners and centre) |
| 3 Twig Bundles | 6 sticks (2 rows of 3) |
| 1 Brush Pile | 2 twig bundles stacked |
| 2 Twig Bundles | 1 brush pile |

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

A block has to be flammable already for `burn` and `spread` to change anything.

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

Other options:

- Thorn damage.
- Twig bundle alerts:
  - on/off
  - radius
  - whether sneaking avoids the crunch
  - whether non-player mobs crunching it also send hostiles to investigate
- Ember chance, count, launch speed and ignite chance.

Embers respect the `doFireTick` gamerule and rain.

## Building

```
./gradlew build             # jar in build/libs
./gradlew runGameTestServer # automated in-game tests
```

`tools/` holds the deterministic Python generators for the textures, the thorns model and the JSON data.
