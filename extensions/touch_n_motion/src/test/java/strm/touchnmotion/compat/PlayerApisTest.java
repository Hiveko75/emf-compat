package strm.touchnmotion.compat;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PlayerApisTest {
    public static final String SIT_LAYER = "sit";
    private static Handler handler = new Handler();

    public static Handler config() { return handler; }

    static class Handler {
        Object settings;
        public Object getConfig() { return settings; }
    }

    static class Settings {
        public Object modelsNamesDisabled;
    }

    record Animation(boolean isActive) {
    }

    public static Animation getPlayerAnimationLayer(String player, String layer) {
        assertEquals(SIT_LAYER, layer);
        return player == null ? null : new Animation(player.equals("seated"));
    }

    @Test
    void queriesTheActualPlayerAndLayer() throws Exception {
        var seat = new PlayerApis.Seat(getClass(), getClass(), String.class, String.class);
        assertTrue(seat.seated("seated"));
        assertFalse(seat.seated("standing"));
        assertFalse(seat.seated(null));
        assertThrows(NoSuchFieldException.class, () ->
                new PlayerApis.Seat(Object.class, getClass(), String.class, String.class));
    }

    @Test
    void readsFreshSettingsAndRecognizesBothModelNames() throws Exception {
        var models = new PlayerApis.Models(getClass());
        handler = null;
        assertNull(models.switchedOff());
        handler = new Handler();
        assertNull(models.switchedOff());
        Settings settings = new Settings();
        handler.settings = settings;
        assertNull(models.switchedOff());
        settings.modelsNamesDisabled = List.of("zombie");
        assertNull(models.switchedOff());
        settings.modelsNamesDisabled = List.of("player_slim");
        assertEquals("player_slim", models.switchedOff());
        settings.modelsNamesDisabled = List.of("player_slim", "player");
        assertEquals("player", models.switchedOff());
        handler.settings = new Object();
        assertThrows(IllegalStateException.class, models::switchedOff);
        handler.settings = new Settings();
        assertNull(models.switchedOff());
    }
}
