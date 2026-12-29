package strm.emfcompat.hackersandslashers.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StanceAccessTest {
    static class Poses {
        public final String onIdle;
        Poses(String idle) { onIdle = idle; }
    }

    static class Preset {
        public final Poses stances;
        Preset(Poses poses) { stances = poses; }
    }

    static class Controller {
        public final String currentPoseAnim;
        Controller(String animation) { currentPoseAnim = animation; }
    }

    static class Player {
        private String item;
        private Object layer;
        void hold(String name) { item = name; }
        void play(String animation) { layer = new Controller(animation); }
        void replaceLayer(Object other) { layer = other; }
    }

    public static Preset resolvePresetStats(String item) {
        return switch (item) {
            case "weapon" -> new Preset(new Poses("guard"));
            case "noIdle" -> new Preset(new Poses(null));
            case "empty" -> new Preset(null);
            case "broken" -> throw new IllegalStateException();
            default -> null;
        };
    }

    private static Class<?> find(String name) throws ClassNotFoundException {
        return switch (name) {
            case "net.dndats.hackersandslashers.utils.helper.ItemHelper" -> StanceAccessTest.class;
            case "net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride" -> Preset.class;
            case "net.dndats.api.animations.HnSPlayerPoseController" -> Controller.class;
            default -> throw new ClassNotFoundException(name);
        };
    }

    private static StanceAccess<Player> access(StanceAccess.Classes classes) {
        return new StanceAccess<>(classes, String.class, p -> p.item, p -> p.layer, "idle");
    }

    @Test
    void presetWinsEvenWhenCurrentAnimationSuggestsTheOpposite() {
        var access = access(StanceAccessTest::find);
        Player player = new Player();
        player.hold("weapon");
        player.play("idle");
        assertTrue(access.active(player));
        player.play("guard");
        for (String item : new String[]{"torch", "empty", "noIdle"}) {
            player.hold(item);
            assertFalse(access.active(player), item);
        }
    }

    @Test
    void brokenPresetFallsBackAndAWorkingItemCanBeReadAgain() {
        var access = access(StanceAccessTest::find);
        Player player = new Player();
        player.hold("broken");
        player.play("idle");
        assertFalse(access.active(player));
        player.play("guard");
        assertTrue(access.active(player));
        player.hold("torch");
        assertFalse(access.active(player));
    }

    @Test
    void incompletePresetApiKeepsIndependentControllerLookup() {
        var access = access(name -> name.endsWith("WeaponStatOverride") ? Object.class : find(name));
        Player player = new Player();
        player.hold("weapon");
        player.play("idle");
        assertFalse(access.active(player));
        player.play("guard");
        assertTrue(access.active(player));
        player.play(null);
        assertTrue(access.active(player));
        player.replaceLayer(new Object());
        assertTrue(access.active(player));
        player.replaceLayer(null);
        assertTrue(access.active(player));
    }

    @Test
    void missingControllerDoesNotBreakPresetsOrDiscardUnknownActiveLayers() {
        var presets = access(name -> {
            if (name.endsWith("HnSPlayerPoseController")) throw new NoClassDefFoundError(name);
            return find(name);
        });
        Player player = new Player();
        player.hold("food");
        assertFalse(presets.active(player));
        player.hold("broken");
        assertTrue(presets.active(player));
        assertTrue(access(name -> { throw new ClassNotFoundException(name); }).active(player));
        StanceAccess<Player> unavailable = new StanceAccess<>(StanceAccessTest::find, String.class,
                p -> { throw new IllegalStateException(); }, p -> { throw new LinkageError(); }, "idle");
        assertTrue(unavailable.active(player));
    }
}
