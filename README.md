![banner](./images/banner.png)

<div>
    <h1 align="center" style="display: block; margin-bottom: 10px;">The Simulated Project
        <div>
            <a href="https://discord.gg/createaeronautics">
                <img alt="Discord" src="https://img.shields.io/discord/937435293294919690?logo=Discord&logoColor=1C1C1C&label=%20&labelColor=5865F2&color=2C2C2C">
            </a>
            <a href="https://modrinth.com/project/create-aeronautics">
                <img src="https://img.shields.io/modrinth/dt/create-aeronautics?logo=modrinth&amp;label=&amp;suffix=%20&amp;style=flat&amp;color=242629&amp;labelColor=5CA424&amp;logoColor=1C1C1C" alt="Modrinth Download"/>
            </a>
            <a href="https://www.curseforge.com/minecraft/mc-mods/create-aeronautics">
                <img src="https://img.shields.io/curseforge/dt/676721?logo=curseforge&amp;label=&amp;suffix=%20&amp;style=flat&amp;color=242629&amp;labelColor=F16436&amp;logoColor=1C1C1C" alt="CurseForge Download"/>
            </a>
        </div>
    </h1>
    <p>
        A suite of mods extending Create with physics-based contraptions. Our aim with these mods is to provide a cohesive and seamless way to interact with physics objects in Minecraft. Planes, cars, and weird insect machines are all made fully possible using Create Simulated!
        
Crowdin: https://crowdin.com/project/create-aeronautics
    </p>
    <h1></h1>
    <div>
        <img src="./images/simulated_banner.png">
        <div align="center">
            <p>
                Simulated is the core of the project. It provides assembly, redstone components, and all tools necessary for interacting with simulated contraptions.
            </p>
        </div>
        <h1></h1>
        <img src="./images/aeronautics_banner.png">
        <div align="center">
            <p>
                Aeronautics enables all manner of flying contraptions with hot air, propellers, and magic floating rocks.
            </p>
        </div>
        <h1></h1>
        <img src="./images/offroad_banner.png">
        <div align="center">
            <p>
                Offroad allows you to put almost anything that looks like a wheel to use in making land vehicles.
            </p>
        </div>
        <h1></h1>
    </div>
    <div align="center">
        <a href="https://github.com/ryanhcode/sable">
            <img alt="powered by sable" src="./images/sable_512h.png" width="250">
        </a>
    </div>
</div>

## Fabric project layout

This port targets Minecraft 26.1.2 on Fabric and requires Java 25 (see
`PORTING-26.1.md` for the full version table). Use Fabric Loader 0.20.1 or
later, Fabric API 0.155.3+26.1.2 or later, Create Fly 26.1.2-6.0.9-4,
Forge Config API Port 26.1.5, and Team Reborn Energy 5.0.0.

Distribution mirrors upstream — **two mods**:

1. **Sable** — the standalone physics library mod (sub-levels on Rapier).
   Built by `:sable:jar` to `sable/build/libs/Sable-<mc>+<version>.jar`.
   It carries the sable-companion classes unpacked inside it, like upstream.
2. **Create Aeronautics** — the bundled mod: Aeronautics is the outer jar,
   Simulated and Offroad are Fabric nested JARs inside it. It depends on
   Sable and Create (Create Fly here) as normal mods, exactly like upstream.

Each mod is a normal Gradle subproject with its sources under
`<mod>/src/main`, and generated data under `<mod>/src/generated`:

- `sable` — mod 1 above, sources only used by the other mods at compile time
- `simulated` — nested inside the Aeronautics bundle
- `offroad` — nested inside the Aeronautics bundle
- `aeronautics` — outer jar of the bundle

Build both distributable mods with:

```shell
./gradlew buildMods
```

`buildMods` runs `:sable:jar` and `buildBundledJar`. The bundled artifact
(`Aeronautics-<mc>+<version>.jar`) is written to `build/libs/`; these tasks
are separate from the normal `build`.

Versioning is ours, clean slate: `<Mod>-<minecraft_version>+<mod_version>`
(starting at `1.0.0`); the last number grows with every edit/fix.

## Ponder port tests

Every Ponder structure from Simulated, Offroad, and Aeronautics is automatically registered as a
Fabric server GameTest. The test loads the real structure into the game, validates every referenced
block, property, entity, and block-entity payload, then compares the placed result with the Ponder
NBT. New `.nbt` Ponder structures are discovered automatically.

Run the complete suite with:

```shell
./gradlew :aeronautics:runGameTest
```

A normal `build`, `assemble`, or `buildMods` does not run the in-game suite. GameTests are
explicit so packaging is never followed by a forced Minecraft test launch.

A non-zero exit means at least one reference no longer builds identically on the port. The server
log names the Ponder fixture, relative block position, expected value, and actual value. These tests
validate the reference structure itself; mechanic-specific assertions can be added as handwritten
GameTests that reuse the same fixtures.

Physics-heavy fixtures run in separate batches. Reviewed placement-time transitions (for example,
a bearing moving its assembled blocks on tick zero) are recorded in
`aeronautics/src/gametest/resources/ponder-runtime-overrides.snbt`; every entry is guarded by
the original Ponder state, so changing a fixture makes a stale override fail.

To run one generated case, pass its complete GameTest id:

```shell
./gradlew :aeronautics:runGameTest \
  -PponderGameTestFilter=aeronautics-gametest:generated_ponder_game_tests_ponder_simulated_redstone_redstone_magnet
```

Maintainers can capture current placed structures with `-PupdatePonderFixtures`, then use
`mergePonderNbtRuntime` and `generatePonderRuntimeOverrides` to create reviewable migration output
under `aeronautics/build/ponder-migration/`. These tasks do not replace the source fixtures.