# Changelog

## 1.0.2+26.4.1
- **Savanna & Badlands Weather:** Added realistic seasonal precipitation for Savanna & Badlands biomes (rain in Spring & during thunderstorms, rare thin 1-layer snowfall during Winter thunderstorms without freezing rivers); Deserts stay dry year-round.
- **Arid River & Smooth Transition Fix:** Prevented `river` and `beach` biomes cutting through Savanna, Badlands, and Deserts from freezing or snowing inappropriately, with deterministic patchy ice/snow transitions along Savanna/Badlands ↔ temperate borders.
- **Faster Natural Spring Ice Thaw:** Added `IceBlockMixin` and upgraded `tickSpringThaw` so seasonal river and lake ice melts smoothly once Winter ends while preserving permanent cold-biome ice.

## 1.0.1+26.4.1
- Removed storm wind push/drag on players for smoother movement during strong gales (wind physics on dropped items, arrows/tridents, boats, campfire smoke, and slanted rain/snow remain intact).
- Minor server tick optimization by skipping `tickStormEntityPush` on non-item-scan ticks.

## 1.0.0+26.4.1
Initial release of **Wind & Seasons** for Minecraft `26.4.1` (Fabric).

### Highlights
- **Dynamic Overworld Wind Engine:** Smooth directional drift, Ornstein-Uhlenbeck gusts, altitude scaling, and `O(1)` heightmap sky-exposure shelter detection.
- **Physical Wind Gameplay:** Arrow/trident deflection, boat drift, storm push on exposed dropped items, campfire smoke plume bending, slanted rain/snow curtains, and the craftable **Wind Vane** Redstone block (`0–15` output).
- **4-Season Cycle:** Spring, Summer, Autumn, and Winter with smooth cross-faded grass & foliage tints across Overworld biomes (including golden Autumn Birch & frosted Winter Spruce), Winter snow & freezing across precipitation biomes (`baseTemp <= 1.15`), natural Spring thaw, and seasonal crop modifiers with greenhouse shelter protection.
- **Shader & Performance Friendly Client Visuals:** Thin wind streaks, canopy leaf gusts, tall grass rustles, snow/sand drift, spatial ambient audio, Sodium-safe atomic tint snapshots, 3-wave staggered chunk tint refreshes, throttled particle heightmap probes, and full `ParticleStatus` (`All` / `Decreased` / `Minimal`) support.
- **Optional Xaero's Minimap Compatibility (`xaerominimap`):** Native `Season` and `Wind` Info Displays, 360° Beaufort-colored vector **Mini Wind Dial**, automatic standalone HUD hiding, and seasonal minimap terrain refresh with zero hard dependency.
- **Admin Commands & Public API:** `/wind` and `/season` commands plus `WindApi` for external mod integration.
