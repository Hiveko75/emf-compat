# EMF Compat: Essential

A small client-side mod that makes **[Essential](https://modrinth.com/mod/essential)** cosmetics follow player models animated by **[Entity Model Features](https://modrinth.com/mod/entity-model-features)**.

Without it, a player animation pack such as **[Fresh Animations: Player Extension](https://modrinth.com/resourcepack/fa-player-extension)** moves the head, body, arms and legs, but Essential still places hats, wings, capes and back items where the vanilla pose would have the body. The cosmetics float next to the model, or stay still while the body leans, breathes or swings its arms.

It also leaves out the elytra on a player who wears Essential wings, and lets **[Elytra Contrails](https://modrinth.com/mod/elytra-contrails-mod)** start its trails at the tips of those wings.

The Fabric targets share cosmetic classification, wing tracking and trail replacement. The part that follows EMF is the one of [upstream PR #83](https://github.com/victorkozhokin/emf-compat/pull/83) at [a52d53b](https://github.com/Hiveko75/emf-compat/commit/a52d53b954074f9b810ca067c5c7fe9dcf1ae373); the wings part and the 26.4 build exist in this fork only.

## Inspect cosmetic slots

Open the Essential wardrobe and wait for it to load. Return to a world and run
`/emfcompat catalog`. This client command writes a new UTF-8 file under
`logs/emf-compat-catalog-<timestamp>.json` in the game instance. Chat shows
the file name and number of entries. If export fails, check `logs/latest.log`.

The report covers every cosmetic in Essential's loaded catalog, including
unowned items. The server may omit unavailable items. No account, outfit
or ownership data is exported. Back and Wings entries come first, followed
by everything else. Each row keeps the cosmetic ID, English display name,
category IDs and labels, and equipment slot. The category flags match the
English name or ID, ignoring case. Unknown labels fall back to their IDs.

Look for `backCategory` and `matchesWingSlot` both set to true. The report
counts these rows in `backInWingsSlotCount`. The slot check uses the same
exact `WINGS` comparison as the renderer. Visibility, equipment and the
player's settings still determine whether the elytra is hidden in game.

## How it works

Minecraft 1.21.11 and the supported 26.x versions pose the player body once per frame, and EMF animates it straight after that. Essential's cosmetics layer then poses the model a second time before it reads where the parts are, which puts every part back into the vanilla pose. This addon keeps the EMF pose through that second call, so Essential reads the same pose the body is drawn with.

The addon only acts during Essential's player layer submission, when the render state matches and EMF reports an animated model. Direct calls for first-person arms and previews keep their usual behaviour.

### Wings and elytra

Essential draws its wings and the game draws the elytra, both on the same back. While a wings cosmetic is shown on a player, the elytra is not drawn. This changes the look only: the elytra stays in its slot and flies as before.

On 1.21.11 and 26.x, Elytra Contrails finds the wing tips by drawing the flying player a second time into a list of its own. The elytra stays in that draw, so the mod still decides by itself when a trail starts and ends. The addon measures the Essential wings in the same draw and gives the mod their tips: the outermost corner of the model on each side. Of two corners that reach equally far, the upper one counts. That corner is followed through the wing's animation. If no tip is found, the trails stay where the tips of the elytra would be.

Wings with two pairs, such as Essential's double angel, undead, warden and moth wings, get four trails, one from the tip of each wing. The addon finds the pairs in the bones of the model: on each side exactly two parts that begin near the body and reach about equally far, are built from a similar number of boxes and have their tips apart. If the two pairs are not separate bones, there are two trails.

On 1.21.1, Essential reads the animated model directly. The two pose setup options only apply to newer versions. Contrails 1.4.7.5 collects the elytra tips during the visible draw. The addon measures the queued wing geometry during that draw and updates the matching trail positions for that player and frame.

## Settings

In the EMF Compat settings, under **Essential**:

| Option | Default | What it does |
|---|---|---|
| Cosmetics follow EMF | On | Off puts back Essential's own behaviour |
| Method | Restore pose | How the EMF pose is kept, see below |
| Wings replace the elytra | On | Off draws the elytra together with Essential wings, as without this addon |
| Trails from the wing tips | On | Off starts the trails where the tips of the elytra would be |
| Four trails for double wings | On | Off gives all wings two trails, one on each side |

**Restore pose** lets Essential run its setup, including emote handling, then restores the EMF pose before cosmetics are placed. **Skip setup** omits the second setup call. Try Restore pose if emotes or cosmetics look wrong.

All of these respect the global EMF Compat switch. The wings options apply to every player you see, not only to yourself. On startup, the addon copies the previous `essential.cosmetics` setting to `essential.enabled` if the new key is unset.

## Requirements

- Minecraft 1.21.1, 1.21.11, 26.1.2, 26.2, 26.3 or 26.4.x with the corresponding Fabric API and addon JAR
- Entity Model Features 3.3.11 or later on 26.3, or 3.3.16 or later on the other targets
- EMF Compat Core 2.3.0 or later
- Optional Elytra Contrails matching the game version below
- Essential (the addon does nothing without it, and does not stop the game from starting)

The backports target Essential 1.5.3. They still need in-game verification.

| Minecraft | Elytra Contrails | Sampling |
|---|---|---|
| 26.3 and 26.4.x | 1.6.x | Private draw |
| 26.2 | 1.6.91 | Private draw |
| 26.1.2 | 1.5.1 | Private draw with a list result |
| 1.21.11 | 1.4.9 | Private draw with a configuration argument |
| 1.21.1 | 1.4.7.5 | Visible draw and frame cache |

## Building

Use JDK 25. The 1.21.x targets use Java 21 bytecode. The targets read `extensions/essential/fabric/src`. The 26.4 build uses a separate Gradle root and requires a checkout that preserves the `ports/26.4/extensions` symlink.

The four backports use the same root project as 26.3. Substitute the exact Minecraft version in both project names. For example, the 26.3 tasks are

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

The addon checks for both optional hooks at startup and logs a warning if a renderer target is missing. On 1.21.1 check the queued geometry callback in BedrockModel. On newer versions, verify that the player layer still calls the internal renderer and that the renderer still calls `PlayerModel.setupAnim` before reading the pose.
