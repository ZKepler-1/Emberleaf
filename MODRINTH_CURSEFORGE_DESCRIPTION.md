# Modrinth & CurseForge Listing Copy — Emberleaf v1.0.0

## Project Summary (108 characters — strictly < 115 chars)

```text
Breathe life into MC 26.3 at zero FPS cost: falling leaves, wind, embers, fireflies & rain rings. Pure Java.
```

*(Character count: `108` — fits Modrinth & CurseForge summary limits cleanly without truncation.)*

---

## Project Links (Modrinth / CurseForge Sidebar)

- **Source Code:** `https://github.com/ZKepler-1/Emberleaf`
- **Issue Tracker:** `https://github.com/ZKepler-1/Emberleaf/issues`
- **GitHub Releases (with SHA-256 & SLSA Provenance):** `https://github.com/ZKepler-1/Emberleaf/releases/tag/v1.0.0`

---

## Full Store Description (Markdown — Ready to Paste)

> **BREATHE LIFE INTO MINECRAFT 26.3. PAY ZERO FPS.**
>
> One lightweight, 100% client-side, 100% Pure Java 25 mod that replaces 4–5 heavy ambience mods with a single **zero-allocation particle engine** built natively for **Minecraft 26.3 RenderPearl**, **Sodium**, and **Iris Shaders**.

### Why Players & Modpack Authors Switch to Emberleaf

- **0 bytes/frame Hot Path:** Pre-allocated Struct-of-Arrays (SoA) engine with O(1) swap-remove — verified at **0 bytes allocated** across 5,000 frames in automated soak tests.
- **0.01–0.03 ms CPU Cost:** Coalesces directly into Minecraft `26.3`'s native RenderPearl particle batches — **FPS parity (~0% real loss)** in Vanilla and Iris Shaders, and `< 1%` even on `-Xmx2G` PCs.
- **Strictly Vanilla+ Pixel-Art:** Crisp `8×8` & `16×16` sprites packed into the vanilla particle atlas — zero giant blurry circles, zero visual clutter, 100% Resource Pack friendly.
- **Zero Dependencies & Zero Native Binaries:** Pure Java 25, 100% client-side, safe on any Vanilla or SMP server, works on both **Fabric** and **NeoForge**.

---

### Five All-in-One Vanilla+ Ambience Modules

- **Falling Leaves & Global Wind** — Automatic `#minecraft:leaves` support (Oak, Birch, Spruce, Jungle, Mangrove, Cherry, Pale Oak, Azalea & modded trees) with accurate biome tinting, gentle wind gusts, ground settling, and brief water floating.
- **Hearth Embers** — Rising glowing embers from lit Campfires, Soul Campfires, lit Furnaces/Blast Furnaces/Smokers, Lava, Fire, Soul Fire, and subtle sparks from Torches & Lanterns.
- **Living Fireflies & Cave Motes** — Bioluminescent night fireflies that pulse softly, **gently disperse when you walk nearby**, and fade smoothly if rain or daylight returns — plus subtle underground cave dust and Lush Cave / Deep Dark spores.
- **Water & Weather Micro-Life** — Horizontal concentric **rain water rings**, soft **waterfall mist**, and wind-carried **snow drift** in cold biomes.
- **Frame-Budget Auto-Governor** — Automatically scales ambient spawn density smoothly if your frametime or RAM pressure spikes, protecting your FPS on laptops and `-Xmx2G` setups.

---

### Instant Before/After & Built-In Config UI

- **`/emberleaf compare`** *(plus an optional unbound keybind in Controls)* — Switch instantaneously between **Vanilla (Before)** and **Emberleaf (After)** in a single frame with zero stutter.
- **`/emberleaf config`** *(also accessible via **Mod Menu** on Fabric and **Mods → Config** on NeoForge)* — Switch between 4 presets (**Subtle Vanilla+**, **Cinematic**, **Low-End Potato**, **Disabled**) and toggle every module live.
- **Smart Ecosystem Awareness:** Automatically detects overlapping visual mods (*Falling Leaves*, *Particular*, *Visuality*, *Subtle Effects*) with a single dismissible banner in `/emberleaf config` (never spams chat!).

---

### Verified `1080p` Benchmarks (Minecraft `26.3`, Cold-JVM)

*Note: Emberleaf is a visual mod and does not increase FPS on its own. Vanilla and Shader results reflect **FPS parity within normal Cold-JVM variance (~0% real loss)** thanks to `0.01–0.03 ms/frame` CPU cost and `0 bytes` hot-path allocation. The `-35.3%` allocation and `-33.3%` GC reduction in the last row comes from pairing with the optional **Ferrum Hypernova** optimization mod.*

| Setup (`1920×1080`, GTX 1660 SUPER, JDK 25) | Baseline | + Emberleaf (`Subtle Vanilla+`) | Measured Impact | Emberleaf CPU |
|---|---:|---:|---|---:|
| **Vanilla (`-Xmx3G`)** | `473.95 FPS` | `504.06 FPS` | **FPS parity (`~0%` real loss)** | **`0.01 ms`** |
| **Low-RAM (`-Xmx2G`)** | `462.82 FPS` | `458.91 FPS` | **`-0.84%`** (`< 1%` budget held) | **`0.01 ms`** |
| **Sodium 0.9.4 + Iris 1.12.3 (`MakeUp-UltraFast`)** | `141.79 FPS` | `148.09 FPS` | **FPS parity (`~0%` real loss)** | **`0.03 ms`** |
| **+ Optional Combo: Ferrum Hypernova `1.0.0`** | `141.79 FPS` | `148.34 FPS` | **FPS parity + `-35.3%` alloc · `-33.3%` GCs** *(via Ferrum)* | **`0.02 ms`** |

Full benchmark methodology & raw data: [BENCHMARK_RESULTS.md](https://github.com/ZKepler-1/Emberleaf/blob/main/BENCHMARK_RESULTS.md)

---

### Recommended Companion: Pair with Ferrum Hypernova

Want smoother frame pacing and dramatically lower memory allocation alongside Emberleaf? Pair it with our sister optimization engine **[Ferrum Hypernova](https://modrinth.com/project/ferrum-hypernova)** — Emberleaf automatically detects Ferrum, displays a green synergy badge in `/emberleaf config`, and benefits from **`-35.3%` lower allocation rate** and **`-33.3%` fewer GCs** in our `1080p` Iris Shader tests.

---

### Compatibility & Links

- **Minecraft:** `26.3` (Fabric `0.20.1+` / NeoForge `26.3.0.119+`)
- **Verified Compatible With:** Sodium `0.9.4+`, Iris Shaders `1.12.3+` (tested live with `MakeUp-UltraFast`), Lithium `0.26.6+`, FerriteCore `9.0.0+`, **Ferrum Hypernova `1.0.0+`**, Mod Menu `21.0.2+`.
- **Languages:** English (`en_us`) & Português Brasileiro (`pt_br`).
- **Source & Issues:** [GitHub Repository](https://github.com/ZKepler-1/Emberleaf) · [Issue Tracker](https://github.com/ZKepler-1/Emberleaf/issues) · [Releases](https://github.com/ZKepler-1/Emberleaf/releases)

---

## Version Changelog — v1.0.0 (Ready to Paste in Modrinth & CurseForge Versions Tab)

```markdown
### Emberleaf v1.0.0 — Initial Release (Minecraft 26.3 · Fabric & NeoForge)

**Highlights**
- **100% Pure Java 25 & 100% Client-Side:** Zero native binaries, zero JVM flags, safe on any Vanilla or modded SMP server.
- **Zero-Allocation Struct-of-Arrays (SoA) Particle Engine:** Pre-allocated primitive arrays with O(1) swap-remove, frustum/distance culling, and RenderPearl batch coalescing (`0 bytes` allocated across 5,000 frames in automated soak tests; `0.01–0.03 ms/frame` measured in-game).
- **Full Sodium 0.9.4+ & Iris Shaders 1.12.3+ Compatibility:** Coalesces into vanilla particle layers with native OIT and emissive lightmap support (verified live on `MakeUp-UltraFast` with zero water, sky, shadow, or depth artifacts).

**Five Vanilla+ Ambience Modules**
- **Falling Leaves & Global Wind:** Supports `#minecraft:leaves` (including modded trees) with accurate biome & block tinting, organic gusts, ground settling, and brief water floating.
- **Hearth Embers:** Glowing warm and Soul embers from lit campfires, soul campfires, lit furnaces/blast furnaces/smokers, lava, fire/soul fire, and subtle sparks from torches & lanterns.
- **Living Fireflies & Cave Motes:** Bioluminescent night fireflies that disperse gently when approached and fade smoothly in rain/daylight, plus subtle underground cave dust and Lush Cave / Deep Dark spores.
- **Water & Weather Micro-Life:** Horizontal concentric rain ripples on water surfaces, soft waterfall mist, and wind-carried cold-biome snow drift.
- **Frame-Budget Auto-Governor:** Smoothly scales ambient spawn density under heavy load or `-Xmx2G` heap pressure to preserve FPS.

**Quality of Life & Synergy**
- **Native `/emberleaf config` Screen** (plus Mod Menu on Fabric and **Mods → Config** on NeoForge) with 4 presets (`Subtle Vanilla+`, `Cinematic`, `Low-End Potato`, `Disabled`), live module toggles, and real-time particle/CPU telemetry.
- **Instant Before/After Compare (`/emberleaf compare` + optional unbound keybind)** for zero-stutter Vanilla vs Emberleaf toggling.
- **Ecosystem Synergy:** Green synergy badge when paired with **Ferrum Hypernova**, plus a single dismissible overlap notice in `/emberleaf config` if *Falling Leaves*, *Particular*, *Visuality*, or *Subtle Effects* are installed (zero chat spam).
- **Full Localization:** English (`en_us`) and Português Brasileiro (`pt_br`).

**Checksums & Provenance:** Verified builds and `SHA256SUMS.txt` available on [GitHub Release v1.0.0](https://github.com/ZKepler-1/Emberleaf/releases/tag/v1.0.0).
```
