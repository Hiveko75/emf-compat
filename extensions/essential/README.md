# EMF Compat: Essential

A small client-side mod that makes **[Essential](https://modrinth.com/mod/essential)** cosmetics follow player models animated by **[Entity Model Features](https://modrinth.com/mod/entity-model-features)**.

Without it, a player animation pack such as **[Fresh Animations: Player Extension](https://modrinth.com/resourcepack/fa-player-extension)** moves the head, body, arms and legs, but Essential still places hats, wings, capes and back items where the vanilla pose would have the body. The cosmetics float next to the model, or stay still while the body leans, breathes or swings its arms.

## How it works

Minecraft 26.3 and 26.4 pose the player body once per frame, and EMF animates it straight after that. Essential's cosmetics layer then poses the model a second time before it reads where the parts are, which puts every part back into the vanilla pose. This addon keeps the EMF pose through that second call, so Essential reads the same pose the body is drawn with.

It only acts on players whose model EMF animates, and only while the player is drawn in the world. First-person arms, Essential's own menus and players without EMF animations are not touched.

## Emotes

Essential pauses EMF animations on a player while an emote plays. That stays as it is: the emote moves the body and the cosmetics follow the emote.

## Settings

In the EMF Compat settings, under **Essential**:

| Option | Default | What it does |
|---|---|---|
| Cosmetics follow EMF | On | Off puts back Essential's own behaviour |
| Method | Restore pose | How the EMF pose is kept, see below |

**Restore pose** lets Essential set up the pose again as it always does, then puts the EMF pose back before the cosmetics are placed. **Skip setup** leaves Essential's extra pose setup out, because the model already holds the right pose at that point. That saves the repeated work, which is small either way. Restore pose is the default because Essential's emote code also runs during that setup; if emotes or cosmetics look wrong with Skip setup, switch back.

## Requirements

- Minecraft 26.3 or 26.4, Fabric
- Entity Model Features
- EMF Compat: Core
- Essential (the addon does nothing without it, and does not stop the game from starting)

## Notes

Essential is closed source. The addon hooks one call inside Essential's cosmetics renderer. If a later Essential release changes that code, the hook is skipped without an error and cosmetics behave as they do without this addon.
