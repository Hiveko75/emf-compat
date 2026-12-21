EMF Compat: Essential 1.0.0 for Fabric, built by Hiveko for the Vanilla Finest modpacks. It is not on Modrinth.

With this add-on, Essential's cosmetics (hats, wings, back items) follow a player model that EMF animates. Without it Essential places them on the vanilla pose.

Two files:

- `emf_compat_essential_fabric_26.3_1.0.0.jar` for Minecraft 26.3
- `essential-emf-compat-26.4-1.0.0+26.4.jar` for Minecraft 26.4 and 26.4.1

Both need Essential, Entity Model Features, EMF Compat: Core 2.3.0 or newer and Fabric API.

The code is the same as pull request 83 of the original repository (https://github.com/victorkozhokin/emf-compat/pull/83), built here for 26.3 and for the 26.4 port.

- The switch "Cosmetics follow EMF" is in the EMF Compat settings, with two methods: Restore pose (at first) and Skip setup. A value set in an earlier test build is taken over.
- The hooks were compared with the class files of Essential 1.5.3 for 26.3 and for 26.4. If a later Essential changes them, the log gets a warning at start and Essential behaves as without the add-on.

Emotes and the single cosmetics have not been tried one by one in the game. If something looks wrong with Skip setup, use Restore pose.
