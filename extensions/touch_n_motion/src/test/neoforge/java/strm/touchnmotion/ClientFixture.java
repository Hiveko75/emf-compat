package strm.touchnmotion;

import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.MockedStatic;
import strm.emfcompat.core.EMFCompatConfig;
import strm.touchnmotion.platform.Platform;

import java.util.UUID;

import static org.mockito.Mockito.*;

public abstract class ClientFixture {
    protected Minecraft client;
    protected LocalPlayer player;
    protected ClientLevel world;
    protected MockedStatic<Platform> platform;
    protected MockedStatic<EMFCompatConfig> settings;
    private MockedStatic<Minecraft> game;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void connect() {
        client = mock(Minecraft.class);
        player = mock(LocalPlayer.class);
        world = mock(ClientLevel.class);
        client.player = player;
        client.level = world;
        when(player.level()).thenReturn(world);
        when(player.getUUID()).thenReturn(UUID.randomUUID());
        when(player.getEyePosition()).thenReturn(Vec3.ZERO);
        when(player.getBoundingBox()).thenReturn(new AABB(-.3, 0, -.3, .3, 1.8, .3));
        game = mockStatic(Minecraft.class);
        game.when(Minecraft::getInstance).thenReturn(client);
        settings = mockStatic(EMFCompatConfig.class);
        settings.when(() -> EMFCompatConfig.getBoolean(anyString(), anyBoolean())).thenAnswer(call -> call.getArgument(1));
        platform = mockStatic(Platform.class);
    }

    @AfterEach
    void disconnect() {
        if (platform != null) platform.close();
        if (settings != null) settings.close();
        if (game != null) game.close();
    }
}
