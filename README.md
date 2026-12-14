<p align="center">
  <img src="src/main/resources/assets/novarium/novarium.png" alt="Novarium Logo" width="160" />
</p>

# Novarium

**Novarium** is a high-performance NVIDIA Mesh Shader rendering engine with built-in native atmospheric, portal, and cosmic shaders for **Minecraft Forge 1.20.1** (with **Embeddium**).

Based on [Nvidium](https://github.com/MCRcortex/nvidium) by **Cortex** (`LGPL-3.0`), Novarium brings ultra-fast GPU-driven Mesh Shader terrain rendering to Forge 1.20.1 alongside zero-shadow-map, zero-G-buffer native GLSL 460 shaders.

---

## Requirements
- **Minecraft:** `1.20.1`
- **Mod Loader:** `Forge 47+`
- **Dependency:** `Embeddium 0.3.0+`
- **GPU:** NVIDIA Turing (`GTX 16xx`) or newer (RTX 20 / 30 / 40 / 50 series) with `GL_NV_mesh_shader` support

---

## Built-in Shader Features (All Live-Toggleable)
- **Overworld Atmosphere & Lighting:** Smooth Half-Lambert sunlight with indirect ground bounce for shaded terrain, **Round Sun** with crisp corona & **3D Cratered Moon** with curved lunar phases (`Round` / `Square` toggle), high slender **Aurora Borealis** (`Off` / `Snowy Only` / `All Biomes`), multi-color **Shooting Meteors**, 30-second smooth-drying **Wet Ground, Puddles & After-Rain Rainbow**, thin forked lightning, **Night Nebulae**, **Dynamic Held Light**, and **Glowing Ores**.
- **Volumetric Clouds:** Choose between **Realistic** fluffy cumulus clouds (Beer-Lambert raymarch + silver lining) or crisp **Blocky** clouds (`Cloud Style` toggle).
- **Water & Lava Styles:** Switch live between **Realistic** (multi-octave waves, Fresnel reflections, sunlit caustics, and flowing basalt-crust magma) and **Blocky** (`Water & Lava Style` toggle).
- **The End Cosmos:** 360° starfield & shooting comets, **Gargantua Black Hole** with gravitational lensing, Doppler accretion disk & polar jets, **Void Maelstrom**, **Ender Dragon-reactive cosmic storm**, **End Void Mist**, and **Ender Dragon cosmic lighting** (compatible with Vanilla & Epic Fight).
- **Portals:**
  - **End Portal & End Gateway:** Custom GLSL 460 3D parallax cosmic vortex & starfield (0 MB extra VRAM).
  - **Nether Portal:** Procedural swirling Arcane Plasma with colored ground light spill and volumetric aura.
- **Nether Atmosphere:** Biome-tinted Nether fog, upward lava bounce light, glowing magma cracks, and lightweight volumetric **Nether Storm & Ash**.
- **Post-Processing:** Single-pass ACES Filmic tonemapping, vibrance color grading, subtle vignette, and fluid/void distortion.

---

## Building from Source
```bash
./gradlew build
```
The compiled jar will be generated in `build/libs/`.

---

## Credits & License
- **Original Engine:** [Nvidium](https://github.com/MCRcortex/nvidium) by **Cortex** — licensed under **LGPL-3.0**.
- **License:** This project remains licensed under **GNU Lesser General Public License v3.0 (LGPL-3.0)** — see [`LICENSE.txt`](LICENSE.txt).
