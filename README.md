<div align="center">

# Webswing

**Momentum-based web swinging for Minecraft 1.21.1**

<a href="docs/showcase.mp4"><img src="docs/thumbnail.png" alt="Webswing showcase — click to watch" width="720"></a>

<sub>▶ <a href="docs/showcase.mp4"><b>Watch the showcase</b></a> · 57 seconds of swinging</sub>

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-62B47A?style=flat-square)
![Fabric](https://img.shields.io/badge/Loader-Fabric-DBD0B4?style=flat-square)
![Java 21](https://img.shields.io/badge/Java-21-E76F00?style=flat-square)
![License CC0-1.0](https://img.shields.io/badge/License-CC0--1.0-lightgrey?style=flat-square)

</div>

---

Not a grappling hook. The rope constrains you instead of winching you in, so gravity
turns into a pendulum, and the rope quietly shortens while you fall, which is what
lets successive swings *gain* height instead of decaying.

## Requirements

- Minecraft **1.21.1 exactly** — not 1.21.4, not 1.21.11. See [Version](#version) below.
- Fabric Loader 0.19.3+
- [Fabric API](https://modrinth.com/mod/fabric-api) for 1.21.1
- Java 21

## Install

Drop the jar from [Releases](../../releases) into your `mods` folder alongside Fabric API.
The mod does not care which launcher you use — any launcher that installs Fabric Loader
for 1.21.1 works, official or third-party.

**Official launcher:** run the [Fabric installer](https://fabricmc.net/use/installer),
pick **1.21.1**, launch the `fabric-loader-1.21.1` profile once, then drop the jars into
`%APPDATA%\.minecraft\mods`.

**TLauncher / third-party launchers:** in the version list pick **1.21.1**, then the
**Fabric** entry under it — not the newest Fabric build, which will be a different
Minecraft version. Install and launch it once so the profile creates its folders, then
put the jars in that profile's `mods` folder (TLauncher usually keeps this under
`%APPDATA%\.minecraft\mods`, or the version's own folder if you enabled per-version
directories).

### Version

The mod is compiled against 1.21.1 and declares `>=1.21.1 <1.21.2`, so Fabric refuses to
load it on any other version rather than crashing halfway through startup. This is
deliberate: the camera-roll mixin targets `GameRenderer.bobHurt`, and the jar is remapped
against 1.21.1 names, so a mismatched version fails at runtime, not at load. If you're on
a newer Minecraft, add a 1.21.1 Fabric profile rather than forcing the jar.

### Multiplayer

**The server needs this mod too.** The items are server-registered, and web shot and the
cobweb bomb are client-to-server packets, so on a vanilla or Fabric-without-Webswing
server you won't get the items at all. Singleplayer and LAN worlds hosted by a player who
has the mod are fine.

## Getting powers

Run `/spidey`. You get a **Suitcase**. Hold it and right-click to trade it for the
**Webslinger**. Carrying the webslinger anywhere in your inventory is what enables
everything below. `/spidey` reprints the controls any time.

| Key | Action |
| --- | --- |
| `R` | Fire web / release |
| `Space` | Reel in. Shortens the rope mid-swing, gains height |
| `Shift` | Pay out slack. Longer rope, wider arc |
| `G` | Web shot. Pins the mob you're looking at |
| `V` | Cobweb bomb. Packs a ball of cobweb around the impact |
| (none) | Passive: no fall damage |

Cobwebs placed by the bomb clean themselves up after 20 seconds, and it only fills
blocks that were already replaceable, so it won't eat your builds.

## Swing tips

- Aim at something **above** you. Anchors below you are rejected; you can't swing from below.
- You don't need to aim precisely. Swing assist fans 17 rays through a 26° cone and
  picks the anchor that gives the best arc.
- Release at the bottom of an arc to launch; the exit momentum is boosted.

## Building

```sh
./gradlew build
```

Output lands in `build/libs/`. To test in a dev client:

```sh
./gradlew runClient
```

Requires `JAVA_HOME` pointing at a JDK 21.

## Tuning

Feel is driven by constants at the top of `WebswingClient.java`: `STIFFNESS`,
`SWING_BOOST`, `AUTO_REEL`, `MAX_SPEED`, and `MAX_ROLL` for the camera bank.

## Assets

The thwip sound in `assets/webswing/sounds/` is a placeholder and is **not** covered
by this repository's license. Replace it with audio you own or that is licensed for
redistribution before publishing a build.

## License

Code is CC0-1.0. See [LICENSE](LICENSE).
