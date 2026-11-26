package io.github.cpearl0.afkpause.client;

import com.mojang.logging.LogUtils;
import io.github.cpearl0.afkpause.mixin.DisconnectedScreenAccessor;
import io.github.cpearl0.afkpause.mixin.ReconnectScreenAccessor;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.Connection;
import org.slf4j.Logger;

final class AfkReconnect {
    enum Result { WAITING, REJOINED, STOP }

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int[] QUICK_DELAYS_SECONDS = {5, 15, 30};
    private static final long LATER_DELAY_NANOS = TimeUnit.MINUTES.toNanos(15);

    private final ServerData server;
    private final ServerAddress address;
    private Screen parent;
    private Screen waitingScreen;
    private ConnectScreen connectingScreen;
    private int quickAttempts;
    private long retryAt = System.nanoTime() + TimeUnit.SECONDS.toNanos(QUICK_DELAYS_SECONDS[0]);

    AfkReconnect(ServerData server) {
        this.server = server;
        this.address = ServerAddress.parseString(server.ip);
    }

    static boolean canRetry(Connection connection) {
        return connection instanceof ReconnectableDisconnect status && status.afkpause$canRetry();
    }

    Result tick(Minecraft minecraft) {
        Screen screen = minecraft.screen;
        boolean disconnected = screen != null && screen.getClass() == DisconnectedScreen.class;
        long now = System.nanoTime();

        if (connectingScreen != null) {
            if (screen == connectingScreen) return Result.WAITING;

            Connection attempt = ((ReconnectScreenAccessor) (Object) connectingScreen).afkpause$getConnection();
            var listener = minecraft.getConnection();
            if (attempt != null && listener != null && listener.getConnection() == attempt
                    && listener.getServerData() == server && attempt.isConnected()) {
                return finishJoining(minecraft, screen);
            }

            if (!disconnected || ((DisconnectedScreenAccessor) screen).afkpause$getParent() != parent
                    || (attempt != null && !canRetry(attempt))) {
                return Result.STOP;
            }
            connectingScreen = null;
            waitingScreen = screen;
            retryAt = now + (quickAttempts < QUICK_DELAYS_SECONDS.length
                    ? TimeUnit.SECONDS.toNanos(QUICK_DELAYS_SECONDS[quickAttempts])
                    : LATER_DELAY_NANOS);
        } else if (waitingScreen == null) {
            if (!disconnected) return Result.STOP;
            waitingScreen = screen;
            parent = ((DisconnectedScreenAccessor) screen).afkpause$getParent();
        } else if (screen != waitingScreen) {
            return Result.STOP;
        }

        if (now - retryAt >= 0) {
            if (quickAttempts < QUICK_DELAYS_SECONDS.length) {
                LOGGER.info("AFK Pause reconnect attempt {}/{}", ++quickAttempts, QUICK_DELAYS_SECONDS.length);
            } else {
                LOGGER.info("AFK Pause reconnect attempt after 15-minute wait");
            }
            ConnectScreen.startConnecting(parent, minecraft, address, server, false);
            if (!(minecraft.screen instanceof ConnectScreen connecting)) return Result.STOP;
            connectingScreen = connecting;
        }
        return Result.WAITING;
    }

    private static Result finishJoining(Minecraft minecraft, Screen screen) {
        if (screen instanceof ReceivingLevelScreen) return Result.WAITING;
        if (minecraft.level == null || minecraft.player == null || !minecraft.player.isAlive()) return Result.STOP;
        if (screen == null) minecraft.pauseGame(false);
        return minecraft.screen instanceof PauseScreen ? Result.REJOINED : Result.STOP;
    }
}
