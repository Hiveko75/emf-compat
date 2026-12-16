Unofficial Minecraft 26.4 port of EMF Compat: Core 2.4.0 and EMF Compat: Not Enough Animations 1.2.1, plus the EMF Compat: Essential add-on 1.0.0 and Touch'n Motion 1.0.5, made by Hiveko for the Vanilla Finest modpack until the author publishes 26.4 versions. Original mod by STRadaT: https://github.com/victorkozhokin/emf-compat (GPL-3.0).

Changes from the 26.3 versions:
- Core: the settings screen uses the 26.4 GUI methods (no mouse position or partial tick parameters, the cycle button callback moved to AbstractCycleButton). On 26.3 builds the settings screen's list rows would crash on 26.4.
- Both: built against Minecraft 26.4, Fabric API 0.169.4+26.4, EMF 3.3.16, ETF 7.2.9 and Not Enough Animations 1.12.8. The Minecraft requirement is ~26.4, so 26.4.x releases are allowed; whether a 26.4.x release needs further changes has to be checked when it comes out.

- Essential add-on: new, the same code as its 26.3 version (Essential cosmetics follow EMF player animations). Its Minecraft and EMF references are unchanged in 26.4. The hook inside Essential could not be checked against Essential for 26.4, because Essential downloads its code when the game starts; if that code changed, the hook is skipped without an error and cosmetics keep the vanilla pose.

- Touch'n Motion 1.0.5: the same code; on 26.4, Mth.clamp is replaced by Java's Math.clamp (26.4 removed Mth.clamp, which the 26.3 jar calls in 13 places).
- hiveko.2: the jars carry their mod icons again.

Nothing else changed: animation pausing, pose capture and the Not Enough Animations hooks are the 26.3 code.
