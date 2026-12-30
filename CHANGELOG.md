# Changelog

## 0.1.2
- Y and T now work in the recipe viewer's recipe screen, including NEI Rewrite's recipe window.
- With NEI Rewrite on 26.1.2 to 26.4, Y and T now work over inventory slots.
- They no longer fire while you type in the recipe book or creative search box.
- They ignore presses with Ctrl, Shift or Alt held, unless the key is bound that way.
- With both searches on one key, items that are not blocks are searched for.
- Highlight particles are the original's size (they were twice as big).
- Dropped items are searched up to the original's height, and their outline sits around the item.
- On Fabric 1.20.1 and 1.21.1, sharing Y or T with another mod's key works better.

## 0.1.1
- The jars now include the license file.

## 0.1.0
- Initial port of GTNewHorizons/FindIt 1.5.1 to Minecraft 1.20.1 (Forge, Fabric) and 1.21.1, 26.1.2, 26.2, 26.3 and 26.4 (NeoForge, Fabric).
- Added Y (Search For Block Nearby) and T (Search For Item In Nearby Inventories) keybinds in container screens, reading the hovered item from JEI, NEI Rewrite, or container slots.
- Added blinking red block outlines (with double-chest merging and thin-block fallback), blinking purple ground-item outlines (with spin, bob, and per-frame interpolation), pink no-clip see-through dust particles (`UseParticleHighlighter`), tinted container slot highlights, and optional view rotation (`EnableRotateView`).
- Item search also looks inside modded storage that is not a vanilla container, such as GregTech crates.
- Added `config/findit.properties` with GTNH defaults and English, Russian, and Simplified Chinese translations.
- Made networking optional on both sides so clients can still join servers without FindIt.
