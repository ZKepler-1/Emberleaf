# Emberleaf v1.0.0 — Benchmark & Verification Results (`1080p`)

## Test Environment

- **Minecraft:** Java Edition `26.3` (official deobfuscated release)
- **Mod Loaders:** Fabric Loader `0.20.1` + Fabric API `0.168.0+26.3` | NeoForge `26.3.0.119`
- **JVM:** OpenJDK `25.0.5.1+2-LTS` (Eclipse Temurin 25, G1GC, zero special JVM flags)
- **GPU / Driver:** NVIDIA GeForce GTX 1660 SUPER (OpenGL 3.3.0 NVIDIA 610.88)
- **Resolution & Settings:** `1920×1080`, Fancy graphics, `renderDistance=12`, `simulationDistance=10`, VSync OFF, `particles=All`
- **Shader Stack:** Sodium `0.9.4+mc26.3` + Iris `1.12.3+mc26.3` + `MakeUp-UltraFast-9.1d.zip` (+ Ferrum Hypernova `1.0.0+mc26.3-fabric-purejava.jar`)
- **Methodology:** Cold-JVM process per trial, deterministic world seed with mixed Oak/Birch/Spruce/Cherry canopy, lit campfires/soul campfire/furnaces, lake + waterfall, smooth deterministic camera orbit, `14s` warmup + `16s` measurement window.

---

## 1. Automated Zero-Allocation & Engineering Verification (`:common:test`)

All **21 JUnit 5 tests** pass on JDK 25:

| Suite | Assertion | Result |
|---|---|---|
| `ParticleEngineZeroAllocTest` | `ThreadMXBean.getThreadAllocatedBytes` across **5,000 full ticks + camera extractions + scalar quad emissions** (2,048 active particles with continuous spawn/swap-remove churn, `>40M` vertices) | **PASS — `0 bytes` allocated** |
| `MultiLoaderIsolationTest` | Zero Fabric/NeoForge imports in `:common`, zero cross-loader leaks, zero `.dll/.so/.dylib` binaries in repository & built JARs | **PASS** |
| `WindPhysicsAndCullingTest` | O(1) swap-remove field coherence, storm wind boost, scalar quad rotation bit-exact match vs JOML `Quaternionf`, `+Y` upward normal on flat rain ripples, distance culling, firefly player-approach dispersion | **PASS** |
| `FrameBudgetGovernorTest` | Smooth throttling under sustained frame spikes & `-Xmx2G` heap pressure, hysteresis recovery, Ferrum synergy CPU headroom | **PASS** |
| `ConfigPersistenceTest` | JSON round-trip, range clamping, preset switching, schema auto-migration | **PASS** |
| `ParticleAssetsTest` & `LocalizationAndSynergyTest` | All 17 pixel-art sprites (`8×8`/`16×16`) + `128×128` icon integrity; 100% key parity between `en_us.json` and `pt_br.json` | **PASS** |

---

## 2. Live `1920×1080` Cold-JVM Benchmarks

> **Credibility Note:** Emberleaf is a visual ambience mod — it does **not** increase FPS by itself. When an Emberleaf run measures slightly above baseline (e.g. `504.06` vs `473.95 FPS` in Vanilla or `148.09` vs `141.79 FPS` with Shaders), that difference reflects normal Cold-JVM / OS / GPU-boost run-to-run variance and confirms **FPS parity (`~0%` real FPS loss)**, backed directly by the measured **`0.01–0.03 ms/frame`** Emberleaf CPU time and **`0 bytes`** hot-path allocation. In Matrix C, the **`-35.3%` allocation rate** and **`-33.3%` GC count** reductions are credited to the optional **[Ferrum Hypernova](https://modrinth.com/project/ferrum-hypernova)** optimization companion.

### Matrix A — Vanilla `1080p` (`-Xmx3G`) vs Emberleaf (`Subtle Vanilla+`)

| Configuration | Trial 1 FPS | Trial 2 FPS | Mean FPS | 1% Low FPS | Median Frame | Alloc Rate | GCs (Time) | Avg Active Particles | Emberleaf CPU |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| **Vanilla Baseline** (`disabled`) | `463.05` | `484.84` | **`473.95`** | `181.45` | `1.92 ms` | `394.95 MiB/s` | `30.0 (187 ms)` | `0` | `0.00 ms` |
| **Emberleaf (`Subtle Vanilla+`)** | `486.04` | `522.08` | **`504.06`** | `191.34` | `1.77 ms` | `382.08 MiB/s` | `28.5 (182 ms)` | `159.1` (peak `243`) | **`0.01 ms`** |
| **Interpretation** | — | — | **FPS parity (`~0%` loss)** | **Parity** *(within variance)* | **Parity** | **Parity** *(0 bytes hot path)* | **Parity** | — | **`0.01 ms/frame`** |

*(Additional `Cinematic` stress run at `353.8` avg / `417` peak active particles recorded `0.03 ms` Emberleaf CPU and `36` GCs matching Vanilla baseline `36` GCs.)*

### Matrix B — Low-RAM Stress (`1080p`, `-Xmx2G`)

| Configuration | Trial 1 FPS | Trial 2 FPS | Mean FPS | 1% Low FPS | Median Frame | Alloc Rate | GCs (Time) | Avg Active Particles | Emberleaf CPU |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| **Vanilla `-Xmx2G`** | `545.05` | `380.58` | **`462.82`** | `171.32` | `1.93 ms` | `375.46 MiB/s` | `27.5 (176.5 ms)` | `0` | `0.00 ms` |
| **Emberleaf (`Subtle Vanilla+`) `-Xmx2G`** | `468.05` | `449.76` | **`458.91`** | `166.96` | `1.97 ms` | `384.40 MiB/s` | `29.5 (183.0 ms)` | `156.9` (peak `208`) | **`0.01 ms`** |
| **Delta** | — | — | **`-0.84%`** | `-2.5%` | `+0.04 ms` | `+2.4%` | `+2.0 (+6.5 ms)` | — | **`0.01 ms/frame`** |

### Matrix C — Sodium `0.9.4` + Iris `1.12.3` (`MakeUp-UltraFast`) vs + Emberleaf + Ferrum Hypernova (`1080p`, `-Xmx3G`)

| Configuration (`MakeUp-UltraFast-9.1d.zip`, warm shader cache) | Avg FPS | 1% Low FPS | Median Frame | P99 Frame | Alloc Rate | GCs (Time) | Avg Active Particles | Emberleaf CPU |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| **Sodium + Iris Shaders Baseline** | `141.79` | `70.95` | `6.65 ms` | `14.10 ms` | `389.96 MiB/s` | `30 (180 ms)` | `0` | `0.00 ms` |
| **+ Emberleaf (`Subtle Vanilla+`)** | `148.09` *(parity)* | `73.16` *(parity)* | `6.47 ms` | `13.67 ms` | `393.89 MiB/s` *(+1.0%)* | `30 (188 ms)` | `139.9` (peak `154`) | **`0.03 ms`** |
| **+ Emberleaf + Ferrum Hypernova `1.0.0`** | `148.34` *(parity)* | `74.53` | `6.39 ms` | `13.42 ms` | **`252.34 MiB/s` (-35.3% via Ferrum)** | **`20 (144 ms)` (-33.3% via Ferrum)** | `150.9` (peak `193`) | **`0.02 ms`** |

### Matrix D — NeoForge `26.3.0.119` Live Client Verification

- Clean client launch on **NeoForge `26.3.0.119`** (`-Xmx2G`) with **0 mod-loading warnings** and **0 Mixin errors**.
- Live world verification: `176.34` average active particles (`230` peak), **`0.03 ms`** Emberleaf CPU, native **Mods → Config** (`IConfigScreenFactory`) wired cleanly.

---

## 3. Visual Audit Checklist (Real `1080p` Captures)

All screenshots in `modrinth-gallery/v1.0.0/` were visually inspected:
- **Vanilla & Iris Shaders Before/After:** Crisp pixel-art leaves, glowing night fireflies, warm & soul embers, zero sky/water/shadow/depth/OIT shader artifacts on `MakeUp-UltraFast`.
- **Biome & Tree Tinting:** Oak, Birch, Spruce, and Cherry leaves display accurate tints (cherry petals remain naturally pink without green tinting).
- **Rain Water Rings:** Horizontal concentric ripples sit cleanly on water surfaces without Z-fighting on both Vanilla and Iris reflective water shaders.
- **Native Config Screen:** Clean layout displaying presets, toggles, live telemetry, and the green **Ferrum Hypernova** synergy badge when paired.
