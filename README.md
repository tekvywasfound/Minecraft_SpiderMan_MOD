# Webswing

Momentum-based web swinging for Minecraft **1.21.1** (Fabric).

Not a grappling hook. The rope constrains you instead of winching you in, so gravity
turns into a pendulum, and the rope quietly shortens while you fall — which is what
lets successive swings *gain* height instead of decaying.

## Requirements

- Minecraft 1.21.1
- Fabric Loader 0.19.3+
- [Fabric API](https://modrinth.com/mod/fabric-api)
- Java 21

## Install

Drop the jar from [Releases](../../releases) into your `mods` folder alongside Fabric API.

## Getting powers

Run `/spidey`. You get a **Suitcase** — hold it and right-click to trade it for the
**Webslinger**. Carrying the webslinger anywhere in your inventory is what enables
everything below. `/spidey` reprints the controls any time.

| Key | Action |
| --- | --- |
| `R` | Fire web / release |
| `Space` | Reel in — shortens the rope mid-swing, gains height |
| `Shift` | Pay out slack — longer rope, wider arc |
| `G` | Web shot — pins the mob you're looking at |
| `V` | Cobweb bomb — packs a ball of cobweb around the impact |
| — | Passive: no fall damage |

Cobwebs placed by the bomb clean themselves up after 20 seconds, and it only fills
blocks that were already replaceable, so it won't eat your builds.

## Swing tips

- Aim at something **above** you. Anchors below you are rejected — you can't swing from below.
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

Feel is driven by constants at the top of `WebswingClient.java` — `STIFFNESS`,
`SWING_BOOST`, `AUTO_REEL`, `MAX_SPEED`, and `MAX_ROLL` for the camera bank.

## Assets

The thwip sound in `assets/webswing/sounds/` is a placeholder and is **not** covered
by this repository's license. Replace it with audio you own or that is licensed for
redistribution before publishing a build.

## License

Code is CC0-1.0. See [LICENSE](LICENSE).
