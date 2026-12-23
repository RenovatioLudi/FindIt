# Changelog

## 0.1.1
- The jars now include the license file.

## 0.1.0
- Initial port of GTNewHorizons/FindIt 1.5.1 to Minecraft 1.20.1 (Forge, Fabric) and 1.21.1, 26.1.2, 26.2, 26.3 and 26.4 (NeoForge, Fabric).
- Added Y (Search For Block Nearby) and T (Search For Item In Nearby Inventories) keybinds in container screens, reading the hovered item from JEI, NEI Rewrite, or container slots.
- Added blinking red block outlines (with double-chest merging and thin-block fallback), blinking purple ground-item outlines (with spin, bob, and per-frame interpolation), pink no-clip see-through dust particles (`UseParticleHighlighter`), tinted container slot highlights, and optional view rotation (`EnableRotateView`).
- Item search also looks inside modded storage that is not a vanilla container, such as GregTech crates.
- Added `config/findit.properties` with GTNH defaults and English, Russian, and Simplified Chinese translations.
- Made networking optional on both sides so clients can still join servers without FindIt.
