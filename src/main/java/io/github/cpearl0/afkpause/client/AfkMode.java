package io.github.cpearl0.afkpause.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import io.github.cpearl0.afkpause.client.platform.WindowsTray;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

public final class AfkMode {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long IDLE_FRAME_NANOS = TimeUnit.MILLISECONDS.toNanos(50);
    private static final long MINIMIZE_TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(2);
    private static volatile AfkMode current;

    private final long window;
    private final long enteredAt = System.nanoTime();
    private volatile boolean restoreRequested;
    private boolean wasIconified;
    private long skippedFrames;
    private WindowsTray tray;
    private final AfkHeapPolicy heapPolicy;
    private Connection connection;
    private AfkReconnect reconnect;

    private AfkMode(long window, Connection connection, int heapTargetMiB) {
        this.window = window;
        this.connection = connection;
        this.heapPolicy = AfkHeapPolicy.create(heapTargetMiB);
    }

    public static boolean isActive() {
        return current != null;
    }

    public static boolean canEnter(Minecraft minecraft) {
        var listener = minecraft.getConnection();
        return isPauseContext(minecraft) && listener != null && listener.getConnection().isConnected()
                && !listener.getConnection().isMemoryConnection();
    }

    private static boolean isPauseContext(Minecraft minecraft) {
        return minecraft.screen instanceof PauseScreen && minecraft.getOverlay() == null
                && minecraft.level != null && minecraft.player != null && minecraft.player.isAlive();
    }

    public static void enter(Minecraft minecraft, int heapTargetMiB) {
        if (isActive() || !canEnter(minecraft)) return;

        var session = new AfkMode(minecraft.getWindow().getWindow(), minecraft.getConnection().getConnection(), heapTargetMiB);
        current = session;
        KeyMapping.releaseAll();
        minecraft.getSoundManager().pause();
        minecraft.getNarrator().clear();
        GLFW.glfwIconifyWindow(session.window);
        session.wasIconified = session.isIconified();
        session.tray = WindowsTray.open(() -> session.restoreRequested = true,
                Component.translatable("afkpause.tray").getString());
        LOGGER.info("AFK Pause entered AFK mode");
    }

    public static void onLogout(Minecraft minecraft, Connection disconnected, boolean reconnectEnabled) {
        AfkMode session = current;
        if (session == null) return;
        if (!minecraft.isSameThread()) {
            leave(minecraft);
            return;
        }
        // Starting a vanilla connection also clears the level and fires a logout event.
        if (session.reconnect != null) return;

        var server = minecraft.getCurrentServer();
        if (reconnectEnabled && disconnected == session.connection
                && AfkReconnect.canRetry(disconnected) && !minecraft.isConnectedToRealms()
                && server != null && ServerAddress.isValidAddress(server.ip)) {
            session.connection = null;
            session.reconnect = new AfkReconnect(server);
        } else {
            leave(minecraft);
        }
    }

    public static void tickReconnect(Minecraft minecraft) {
        AfkMode session = current;
        if (session == null || session.reconnect == null) return;
        if (session.shouldRestore(minecraft)) {
            leave(minecraft);
            return;
        }
        // Disconnecting can unload the server resource pack and start a client resource reload.
        if (minecraft.getOverlay() != null) return;
        switch (session.reconnect.tick(minecraft)) {
            case WAITING -> {}
            case STOP -> leave(minecraft);
            case REJOINED -> {
                session.connection = minecraft.getConnection().getConnection();
                session.reconnect = null;
                LOGGER.info("AFK Pause reconnected and resumed AFK mode");
            }
        }
    }

    public static void leave(Minecraft minecraft) {
        if (!minecraft.isSameThread()) {
            AfkMode session = current;
            if (session != null) session.restoreRequested = true;
            return;
        }

        AfkMode session = current;
        if (session == null) return;
        current = null;
        if (session.heapPolicy != null) session.heapPolicy.close();
        if (session.tray != null) session.tray.close();
        if (session.isIconified()) GLFW.glfwRestoreWindow(session.window);
        KeyMapping.releaseAll();
        minecraft.getSoundManager().resume();
        LOGGER.info("AFK Pause left AFK mode after {} ms ({} frames skipped)",
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - session.enteredAt), session.skippedFrames);
    }

    public static boolean skipFrame(Minecraft minecraft) {
        AfkMode session = current;
        if (session == null) return false;
        if (session.shouldRestore(minecraft)) {
            leave(minecraft);
            return false;
        }

        if (session.heapPolicy != null) session.heapPolicy.sample();
        // Loading overlays advance while rendering, and the terrain screen needs the spawn chunk compiled.
        if (session.reconnect != null
                && (minecraft.getOverlay() != null || minecraft.screen instanceof ReceivingLevelScreen)) return false;
        // Window.updateDisplay normally drains this queue and polls GLFW.
        RenderSystem.replayQueue();
        long nextFrame = System.nanoTime() + IDLE_FRAME_NANOS;
        for (long remaining = IDLE_FRAME_NANOS; remaining > 0; remaining = nextFrame - System.nanoTime()) {
            GLFW.glfwWaitEventsTimeout(remaining / 1_000_000_000.0);
            if (session.shouldRestore(minecraft)) {
                leave(minecraft);
                return false;
            }
            if (GLFW.glfwWindowShouldClose(session.window)) break;
        }
        session.skippedFrames++;
        return true;
    }

    private boolean shouldRestore(Minecraft minecraft) {
        boolean iconified = isIconified();
        wasIconified |= iconified;
        if (restoreRequested || (!iconified && (wasIconified || System.nanoTime() - enteredAt >= MINIMIZE_TIMEOUT_NANOS))) {
            return true;
        }
        if (reconnect != null) return false;

        // Let the logout event classify a closed socket before treating it as an AFK exit.
        var listener = minecraft.getConnection();
        return !isPauseContext(minecraft) || listener == null || listener.getConnection() != connection;
    }

    private boolean isIconified() {
        return GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE;
    }
}
