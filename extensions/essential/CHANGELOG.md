# EMF Compat: Essential — Changelog

## 1.0.1

- Added Fabric support for Minecraft 1.21.1, 1.21.11, 26.1.2 and 26.2 alongside 26.3 and 26.4.x.
- Check both the Wings wardrobe category and the WINGS slot. Back cosmetics such as Warden Crawler keep the elytra and its normal contrail positions.

- The elytra is not drawn on a player who wears an Essential wings cosmetic ("Wings replace the elytra").
- Elytra Contrails starts its trails at the moving tips of the Essential wings ("Trails from the wing tips").
- Wings with two pairs leave four trails, one from the tip of each wing ("Four trails for double wings"). On both sides of the player they start at the same corner: where two corners reach equally far, the upper one counts. Until now it could be the upper one on the left and the lower one on the right.
- New hooks: the game's elytra layer, Elytra Contrails' wing tip search, Essential's `ModelInstance.render` and, for wings with two pairs, `Bone.render`. All are optional; without one of them that part stays as it was.

## 1.0.0

GitHub release `essential-1.0.0` of Hiveko's fork (21 Dec 2026), for Fabric 26.3 and 26.4.

### Changed since the first test builds

- Shared the Essential implementation and tests from upstream PR #83 between Fabric 26.3 and 26.4.x.
- Scoped pose handling to Essential's player layer and reused the pose buffer across draws.
- Preserved the previous cosmetics setting, added support for the global switch and added startup warnings for changed renderer targets.
- Added the compressed backpack icon.

### Added

- Essential cosmetics follow EMF player animations (head, body, arms, legs and the model root, scale included)
- "Cosmetics follow EMF" option in the EMF Compat settings
- "Method" option: Restore pose (default) or Skip setup, which leaves out Essential's second pose setup

### Technical

- The hook in Essential's cosmetics renderer has its own mixin config (`essential_emf_compat.essential.mixins.json`).
  Essential's loader adds Essential and its jar in its own preLaunch entrypoint, after Mixin has read the mixin
  configs, so a config naming Essential's classes from the start never finds them (the `@Pseudo` mixin was skipped
  without a message). The config is added once Essential is in place (preLaunch, or at the start of the client
  entrypoint) and Mixin is told to read it at once, as Essential's loader does for its own configs.

### Dependencies

- Minecraft 26.3, Fabric (also built for 26.4 as 1.0.0+26.4, same code)
- Entity Model Features 3.2.4 or newer
- EMF Compat: Core 2.3.0 or newer
- Written against the code of Essential 1.5.3 for Fabric 26.3; not tested in game yet. The hook in Essential
  was not checked against Essential for 26.4, whose code is only downloaded when the game starts.
