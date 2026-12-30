# FindIt

[![CurseForge downloads](https://cf.way2muchnoise.eu/1891189.svg)](https://www.curseforge.com/minecraft/mc-mods/findit-modern)

A client-and-server quality of life mod ported from [GTNewHorizons/FindIt](https://github.com/GTNewHorizons/FindIt) (tag `1.5.1`) to Minecraft 1.20.1 (Forge, Fabric) and 1.21.1, 26.1.2, 26.2, 26.3 and 26.4 (NeoForge, Fabric). Not affiliated with the GTNH team.

## Usage
While a container screen (inventory, chest, etc.) or the recipe viewer's recipe screen is open, point at an item and press:

- **Y** (*Search For Block Nearby*): highlights nearby block entities matching that block.
- **T** (*Search For Item In Nearby Inventories*): highlights nearby containers holding that item (including modded storage such as GregTech crates), dropped matching items on the ground, and matching slots inside containers you open.

Both keys live under **Controls > Find-It Keys** and only act in those screens (never while typing in a search box or text field, and not with Ctrl, Shift or Alt held unless bound that way).

## Visuals and behaviour
- Found blocks blink with a red outline visible through walls (double chests merge into one box; thin blocks fall back to a full 1x1x1 box).
- With `UseParticleHighlighter=true`, found blocks show pink dust particles instead of outlines (no-clip, visible through walls).
- Dropped items on the ground blink with a purple outline that rotates and bobs with the item.
- Matching non-player slots inside an opened container draw a tinted highlight under the item.
- Optional `EnableRotateView=true` turns your view toward the nearest hit.
- Needs JEI or NEI Rewrite to read the item under the mouse. Without one the game still runs, but Y and T do nothing. Optional on the remote side: the client does nothing on servers without FindIt.

## Config
Settings live in `config/findit.properties` (loaded on both sides, matching the original's defaults):

- `SearchRadius` (`16`, min `1`): search radius in blocks.
- `SearchCooldown` (`10`, min `0`): per-player cooldown in ticks.
- `MaxResponseSize` (`20`, min `0`): maximum positions returned per search. As in the original, `0` means no limit for block and container searches, and ground items keep only the first match.
- `EnableRotateView` (`false`): turn the camera toward the nearest result.
- `UseParticleHighlighter` (`false`): show pink particles instead of block outlines.
- `SearchItemsOnGround` (`true`): also outline matching dropped items.
- `ItemHighlightingDuration` (`10`, min `1`): slot and ground-item highlight duration in seconds.
- `BlockHighlightingDuration` (`8`, min `1`): block outline duration in seconds.
- `ItemHighlightingColor` (`FFFF8726`): ARGB hex colour (no `0x`) for slot highlights.
- `ItemHighlightingEmptyItemStacks` (`true`): when true, a stack of the right item matches even with a count of 0. This only has an effect on 1.20.1. From 1.20.5 on, Minecraft turns any count-0 stack into air, so the option changes nothing there unless a storage mod keeps a placeholder stack with a positive count.

## Building
`tools/build.sh all` builds all six versions and puts dev jars in `dist/dev/`. `tools/build.sh 26.2` builds one version.

License: MIT.
