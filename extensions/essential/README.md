# EMF Compat: Essential

A small client-side mod that makes **[Essential](https://modrinth.com/mod/essential)** cosmetics follow player models animated by **[Entity Model Features](https://modrinth.com/mod/entity-model-features)**.

Without it, a player animation pack such as **[Fresh Animations: Player Extension](https://modrinth.com/resourcepack/fa-player-extension)** moves the head, body, arms and legs, but Essential still places hats, wings, capes and back items where the vanilla pose would have the body. The cosmetics float next to the model, or stay still while the body leans, breathes or swings its arms.

Both Fabric builds use the same Java sources, mixins, tests and icon as [upstream PR #83](https://github.com/victorkozhokin/emf-compat/pull/83) at [a52d53b](https://github.com/Hiveko75/emf-compat/commit/a52d53b954074f9b810ca067c5c7fe9dcf1ae373). The 26.4 build is maintained in this fork.

## How it works

Minecraft 26.3 and 26.4 pose the player body once per frame, and EMF animates it straight after that. Essential's cosmetics layer then poses the model a second time before it reads where the parts are, which puts every part back into the vanilla pose. This addon keeps the EMF pose through that second call, so Essential reads the same pose the body is drawn with.

The addon only acts during Essential's player layer submission, when the render state matches and EMF reports an animated model. Direct calls for first-person arms and previews keep their usual behaviour.

## Settings

In the EMF Compat settings, under **Essential**:

| Option | Default | What it does |
|---|---|---|
| Cosmetics follow EMF | On | Off puts back Essential's own behaviour |
| Method | Restore pose | How the EMF pose is kept, see below |

**Restore pose** lets Essential run its setup, including emote handling, then restores the EMF pose before cosmetics are placed. **Skip setup** omits the second setup call. Try Restore pose if emotes or cosmetics look wrong.

Both modes respect the global EMF Compat switch. On startup, the addon copies the previous `essential.cosmetics` setting to `essential.enabled` if the new key is unset.

## Requirements

- Minecraft 26.3 or 26.4.x with the corresponding Fabric API and addon JAR
- Entity Model Features 3.3.11 or later on 26.3, or 3.3.16 or later on 26.4.x
- EMF Compat Core 2.3.0 or later
- Essential (the addon does nothing without it, and does not stop the game from starting)

## Building

Use JDK 25. Both builds read `extensions/essential/fabric/src`. The 26.4 build uses a separate Gradle root and requires a checkout that preserves the `ports/26.4/extensions` symlink.

From the repository root, build 26.3 with

```sh
./gradlew --configure-on-demand :core-fabric-26.3:build
./gradlew --configure-on-demand :essential-fabric-26.3:build
```

For 26.4 and 26.4.1, run

```sh
cd ports/26.4
./gradlew --configure-on-demand :core-fabric-26.4:build
./gradlew --configure-on-demand :essential-fabric-26.4:build
```

The addon checks for both optional hooks at startup and logs a warning if a renderer target is missing. When upgrading Essential, verify that the player layer still calls the internal renderer and that the renderer still calls `PlayerModel.setupAnim` before reading the pose.
