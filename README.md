# Wind & Seasons

A lightweight **Vanilla+** Fabric mod for **Minecraft 26.4.1** bringing physically simulated Overworld wind, a smooth 4-season cycle, a redstone **Wind Vane**, and optional **Xaero's Minimap** integration—designed from the ground up to stay fast alongside **Sodium**, **Iris**, shaders, and foliage resource packs.

---

## Features

### Dynamic Wind & Physics
- **Continuous Synoptic Wind + Gusts:** Smoothly drifting regional wind direction and Ornstein-Uhlenbeck wind gusts modulated by season and vanilla rain/thunder.
- **Outdoor Shelter & Altitude Scaling:** Real-time `O(1)` sky-exposure shelter calculation reduces wind indoors while strengthening winds on exposed peaks.
- **Physical Gameplay Interactions:**
  - Deflects airborne projectiles (arrows, tridents) proportionally to local wind.
  - Gently pushes boats on open water and tumbles exposed dropped items during storms.
  - Bends campfire smoke plumes downwind and slants rain/snow curtains diagonally.
- **Light, Shader-Friendly Ambient Effects:** Thin translucent wind streaks at high speeds, canopy leaf gusts & tall grass rustles with directional ambient sound, snow/sand ground drift, and respect for vanilla **Particles** Video Settings (`All` / `Decreased` / `Minimal`).

### 4-Season Cycle
- **Spring → Summer → Autumn → Winter:** Smoothly cycles across configurable season lengths (`daysPerSeason`, default `7` Minecraft days per season).
- **Climate-Aware Biome & Foliage Tinting:** Grass, foliage, and dry foliage shift smoothly across Overworld biomes (temperate, snowy, jungle, and gentler scaling in arid biomes), including vivid golden-amber **Birch** in Autumn and frosted **Spruce** in Winter.
- **Winter Snowfall & Spring Thaw:** Precipitation turns to snow and water freezes across temperate biomes (`baseTemperature <= 1.15`) during Winter, with Savanna & Badlands receiving seasonal Spring/storm rain (plus rare thin Winter thunderstorm snowfall without freezing rivers), smooth dithered river transitions, and Deserts staying dry year-round—melting naturally back when Spring arrives.
- **Crop Growth Modifiers:** Outdoor crop growth responds to the active season, while greenhouses / roof-sheltered farms retain protected growth rates in Winter.

### Redstone Wind Vane
- Craft a **Wind Vane** (`windseasons:wind_vane`) to measure outdoor wind in builds and contraptions:
  - Rotates to face the local wind direction (`NORTH`, `EAST`, `SOUTH`, `WEST`).
  - Emits a Redstone signal from **`0` to `15`** proportional to local wind strength.
- **Shaped Crafting Recipe:**
  ```
  [   ] [Copper Ingot] [   ]
  [   ] [ Iron Ingot ] [   ]
  [Iron] [  Redstone ] [Iron]
  ```

### Optional Xaero's Minimap Integration (Zero Hard Dependency)
Works completely standalone, or integrates automatically when **Xaero's Minimap** is installed:
- **Native Info Displays:** Registers `Season (Wind & Seasons)` and `Wind (Wind & Seasons)` inside Xaero's **Edit Info Displays** menu (customizable order, toggle, and colors).
- **360° Mini Wind Dial:** Sleek circular Beaufort-colored vector dart needle in the corner of Xaero's minimap that rotates smoothly with the minimap.
- **Auto-Hide Standalone HUD:** Automatically hides Wind & Seasons' standalone top-left HUD when Xaero's minimap is active to avoid overlap.
- **Seasonal Minimap Colors:** Refreshes minimap terrain colors when the season updates or changes via `/season`.

### Performance Engineering
- Immutable precomputed tint snapshots (`TintSnapshot`) read atomically by Sodium chunk-meshing threads.
- 3-wave staggered chunk tint refresh on season transitions to avoid frame hitches.
- Cached heightmap shelter checks on particles, throttled entity scans, zero-allocation server tick helpers, and cached Xaero Info Display `Component`s.

---

## Commands

| Command | Permission | Description |
| :--- | :--- | :--- |
| `/wind` / `/wind info` | Everyone | Show current Beaufort class, wind speed, compass direction, and local wind / Redstone level |
| `/wind set <strength> [angleDeg]` | Gamemaster | Lock wind strength (`0.0–1.5`) and optional direction (`0–360°`) |
| `/wind gust` | Gamemaster | Trigger an immediate wind gust |
| `/wind auto` | Gamemaster | Return wind to automatic simulation |
| `/season` / `/season info` | Everyone | Show active season, day progress, crop multipliers, and Winter snow state |
| `/season set <spring\|summer\|autumn\|winter>` | Gamemaster | Jump immediately to a season and unlock progression |
| `/season lock <spring\|summer\|autumn\|winter>` | Gamemaster | Lock the world to a specific season |
| `/season unlock` | Gamemaster | Resume natural season progression |
| `/season next` | Gamemaster | Advance to the next season |
| `/season day <1-365>` | Gamemaster | Set the current day inside the active season |

---

## Configuration (`config/windseasons.json`)

Generated automatically on first launch and sanitized on load:

| Key | Default | Description |
| :--- | :--- | :--- |
| `daysPerSeason` | `7` | Number of Minecraft days per season (`1–365`) |
| `enableWindPhysics` | `true` | Master toggle for physical wind forces |
| `enableArrowWind` | `true` | Deflect airborne arrows & tridents in wind |
| `enableBoatWind` | `true` | Push boats drifting on open water |
| `enableStormEntityPush` | `true` | Push exposed dropped items across open ground during strong storms |
| `enableSeasonSnow` | `true` | Enable Winter snow & freezing across precipitation biomes |
| `enableSpringThaw` | `true` | Naturally melt open-sky snow layers and ice after Winter |
| `enableCropModifiers` | `true` | Apply seasonal crop growth rates (with sheltered farm protection) |
| `enableSeasonColors` | `true` | Enable seasonal foliage & grass tinting |
| `enableAmbientParticles` | `true` | Enable ambient wind streaks, leaves, grass rustle, & slanted weather |
| `enableHud` | `true` | Show the compact standalone HUD |
| `autoHideHudWithXaero` | `true` | Hide standalone HUD automatically while Xaero's minimap is active |
| `enableXaeroWindCompass` | `true` | Render the 360° Mini Wind Dial on Xaero's minimap |
| `enableXaeroMinimapColors` | `true` | Trigger Xaero minimap tile color refresh on season changes |
| `windStrengthMultiplier` | `1.0` | Global wind intensity multiplier (`0.0–3.0`) |
| `hudX` / `hudY` | `8` / `8` | Standalone HUD screen position |

---

## Requirements

- **Minecraft:** `26.4.1`
- **Mod Loader:** Fabric Loader `>=0.20.1`
- **Java:** `25+`
- **Required:** Fabric API
- **Optional:** Xaero's Minimap (`26.4-26.6.4+`)

Must be installed on **both client and server** (adds the Wind Vane block and sync packets).

---

## Developer API & Building from Source

### Public API
External mods can sample local outdoor wind or read the current season name without a hard dependency via `dev.suneater.windseasons.api.WindApi`:
- `WindApi.sampleWind(Level, x, y, z, outVec)`
- `WindApi.getWindStrength(Level)`
- `WindApi.getSeasonName(Level)`
- `WindApi.computeSkyExposure(Level, bx, by, bz)`

### Building Locally
Third-party `compileOnly` jars are intentionally excluded from version control via `.gitignore`. Before running Gradle locally, place the following in `libs/`:
- `xaerominimap-fabric-26.4-26.6.4.jar`
- `xaerolib-fabric-26.4-1.8.12.jar` (extracted from `META-INF/jars/` inside Xaero's Minimap JAR)

Then run:
```bash
./gradlew build
```

---

## License

Licensed under the [MIT License](LICENSE).
