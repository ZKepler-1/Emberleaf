# Emberleaf

**Breathe life into Minecraft 26.3. Pay zero FPS.**

Emberleaf is a **100% client-side, 100% Pure Java 25** Vanilla+ ambience mod for **Minecraft Java Edition `26.3`** (**Fabric** & **NeoForge**). It brings falling leaves with global wind, glowing hearth embers, reactive night fireflies, cave motes & spores, rain water rings, waterfall mist, and snow drift — powered by a **zero-allocation Struct-of-Arrays (SoA) particle engine** engineered directly for Minecraft `26.3`'s RenderPearl pipeline, Sodium `0.9.4+`, Iris Shaders `1.12.3+`, and **Ferrum Hypernova**.

- **Zero Native Binaries:** 100% Pure Java 25 (no `.dll`, `.so`, `.dylib`, no JVM flags).
- **100% Client-Side & SMP Safe:** Join any Vanilla or modded server with zero server-side installation.
- **Strictly Vanilla+ Pixel-Art:** Crisp `8×8` and `16×16` deterministic textures packed directly into Minecraft's particles atlas — fully overridable by Resource Packs.

---

## Five Vanilla+ Ambience Modules

1. **Falling Leaves & Global Wind** — Automatically supports `#minecraft:leaves` (Oak, Birch, Spruce, Jungle, Acacia, Dark Oak, Mangrove, Cherry, Pale Oak, Azalea, plus modded trees) with accurate biome & block-tint resolution, smooth gusts, gentle settling, and brief water floating.
2. **Hearth Embers** — Rising warm and Soul embers from lit Campfires, Soul Campfires, lit Furnaces/Blast Furnaces/Smokers, exposed Lava, Fire/Soul Fire, and subtle occasional sparks from Torches & Lanterns. Emissive glow cools smoothly and extinguishes in water/rain.
3. **Living Fireflies & Cave Motes** — Bioluminescent fireflies at night in natural biomes that pulse organically and **disperse gently when you walk close**, plus ultra-subtle underground cave dust and Lush Cave / Deep Dark spores.
4. **Water & Weather Micro-Life** — Flat horizontal concentric **rain ripples** on exposed water surfaces, subtle **waterfall mist** at vertical water impacts, and wind-carried **snow drift** in cold biomes.
5. **Frame-Budget Auto-Governor** — Continuously monitors frame time, Emberleaf's own CPU time (`0.01–0.03 ms/frame`), and heap pressure (for `-Xmx2G` PCs), smoothly scaling spawn rate when needed so your FPS stays untouched.

---

## Quality of Life & Instant Before/After Compare

- **Native Config Screen (`/emberleaf config`):** Zero extra dependencies required (also integrates with **Mod Menu** on Fabric and **Mods → Config** on NeoForge). Includes 4 one-click presets (**Subtle Vanilla+**, **Cinematic**, **Low-End Potato**, **Disabled**), live per-module toggles, and live particle/CPU/governor telemetry.
- **Instant Before/After (`/emberleaf compare`):** Toggle between Vanilla and Emberleaf in a single frame with zero stutter — plus an optional unbound keybind in Controls (`Emberleaf` category) for recording clean showcase clips.
- **Ecosystem Synergy:**
  - Automatically detects **[Ferrum Hypernova](https://modrinth.com/project/ferrum-hypernova)** and shows a green synergy badge in `/emberleaf config` while unlocking extra CPU/GC headroom.
  - Detects overlapping visual mods (*Falling Leaves*, *Particular*, *Visuality*, *Subtle Effects*, *Effective*) with a single dismissible banner in the config screen (zero chat spam) and a one-click button to mute overlapping leaves.
- **Full Localization:** `en_us` and `pt_br`.

---

## Verified Performance (`1920×1080`, Cold-JVM)

Emberleaf is an ambience mod — it does **not** claim to increase FPS on its own. Because its Struct-of-Arrays engine costs only **`0.01–0.03 ms/frame`** with **`0 bytes` allocated** in the hot path, all standalone Vanilla and Iris Shader runs stay at **statistical FPS parity within run-to-run Cold-JVM variance (~0% real FPS loss)**, while pairing with the optional **[Ferrum Hypernova](https://modrinth.com/project/ferrum-hypernova)** optimization mod delivers the measured `-35.3%` allocation and `-33.3%` GC reduction.

See [BENCHMARK_RESULTS.md](BENCHMARK_RESULTS.md) for the complete dataset and methodology.

| Scenario (`1080p`) | Baseline | With Emberleaf (`Subtle Vanilla+`) | Measured Impact | Emberleaf CPU | Allocation / GC Note |
|---|---|---|---|---|---|
| **Vanilla `3G`** | `473.95 FPS` | `504.06 FPS` | **FPS parity (`~0%` real loss)** *(within Cold-JVM variance)* | **`0.01 ms`** | `≈ 0` overhead (`382.1` vs `395.0 MiB/s`) |
| **Low-RAM `-Xmx2G`** | `462.82 FPS` | `458.91 FPS` | **`-0.84%`** (`< 1%` budget held) | **`0.01 ms`** | `+2.4%` (`+6.5 ms` GC over `16s`) |
| **Sodium + Iris (`MakeUp-UltraFast`)** | `141.79 FPS` | `148.09 FPS` | **FPS parity (`~0%` real loss)** *(within Cold-JVM variance)* | **`0.03 ms`** | `+1.0%` (`0` extra GCs) |
| **Sodium + Iris + Emberleaf + Ferrum** | `141.79 FPS` | `148.34 FPS` (`1% 74.5`) | **FPS parity + smoother GC** *(combo)* | **`0.02 ms`** | **`-35.3%` alloc · `-33.3%` GCs** *(via Ferrum Hypernova)* |

Automated hot-path proof (`ParticleEngineZeroAllocTest`): **`0 bytes` allocated** across `5,000` full simulation + extraction + vertex emission frames (`>40,000,000` vertices).

---

## Links

- **Source Code:** https://github.com/ZKepler-1/Emberleaf
- **Issue Tracker:** https://github.com/ZKepler-1/Emberleaf/issues
- **Releases & SHA-256 Checksums:** https://github.com/ZKepler-1/Emberleaf/releases

---

## Building from Source

Requires **JDK 25** (Eclipse Temurin 25 LTS recommended).

```bash
./gradlew clean :common:test :fabric:build :neoforge:build verifyReleaseJars
```

Verified release JARs and SHA-256 checksums are written to `dist/`:
- `emberleaf-1.0.0+mc26.3-fabric.jar`
- `emberleaf-1.0.0+mc26.3-neoforge.jar`
- `SHA256SUMS.txt`

## License

MIT License — see [LICENSE](LICENSE).
