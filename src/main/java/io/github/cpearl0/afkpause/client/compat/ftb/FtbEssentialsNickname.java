package io.github.cpearl0.afkpause.client.compat.ftb;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.slf4j.Logger;

public final class FtbEssentialsNickname {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String COMMAND = "nickname";
    private static FtbEssentialsNickname current;
    private static boolean unsupportedPacket;

    private final ClientPacketListener listener;
    private final Path recoveryPath;
    private String nickname;
    private NicknameRecovery recovery;
    private boolean recoveryUnavailable;
    private boolean attemptedThisAfk;
    private boolean markPending;
    private boolean restoreSent;

    private FtbEssentialsNickname(Minecraft minecraft, ClientPacketListener listener, String server) {
        this.listener = listener;
        recoveryPath = NicknameRecovery.path(minecraft.gameDirectory.toPath(), server, minecraft.player.getUUID());
        try {
            recovery = NicknameRecovery.read(recoveryPath);
        } catch (IOException | RuntimeException error) {
            recoveryUnavailable = true;
            LOGGER.warn("Could not read the FTB Essentials nickname recovery record", error);
        }
    }

    public static void observe(Object packet) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientPacketListener listener = minecraft.getConnection();
        if (listener == null || listener.getConnection().isMemoryConnection()) return;
        minecraft.execute(() -> observe(minecraft, listener, packet));
    }

    private static void observe(Minecraft minecraft, ClientPacketListener listener, Object packet) {
        if (unsupportedPacket || listener != minecraft.getConnection() || minecraft.player == null) return;
        var server = listener.getServerData();
        if (server == null) return;
        try {
            // Read the raw value before relying on a nickname that may include other mods' display formatting.
            if (!(packet.getClass().getField("uuid").get(packet) instanceof UUID player)
                    || (!minecraft.player.getUUID().equals(player)
                    && !minecraft.player.getGameProfile().getId().equals(player))) {
                return;
            }
            if (!(packet.getClass().getField("nickname").get(packet) instanceof String nickname)) return;
            if (current == null || current.listener != listener) {
                current = new FtbEssentialsNickname(minecraft, listener, server.ip);
            }
            current.nickname = nickname;
            if (current.recovery != null && nickname.equals(current.recovery.marker())) current.markPending = false;
        } catch (ReflectiveOperationException error) {
            unsupportedPacket = true;
            LOGGER.warn("Could not read FTBEssentials tab-name updates", error);
        }
    }

    public static void tick(Minecraft minecraft, boolean afk) {
        if (current == null || minecraft.screen instanceof ReceivingLevelScreen) return;
        if (current.listener != minecraft.getConnection() || !current.listener.getConnection().isConnected()) {
            current = null;
            return;
        }
        current.update(afk);
    }

    private void update(boolean afk) {
        if (recoveryUnavailable) return;
        if (!afk) attemptedThisAfk = false;
        if (recovery != null) {
            if (nickname.equals(recovery.marker())) {
                if (afk && !restoreSent) attemptedThisAfk = true;
                if (!afk && !restoreSent && canSetNickname()) {
                    restoreSent = true;
                    sendNickname(recovery.original());
                }
                return;
            }
            // A recent command can still be in flight while the latest snapshot shows the old nickname.
            if (markPending) return;
            try {
                Files.deleteIfExists(recoveryPath);
                recovery = null;
                restoreSent = false;
            } catch (IOException error) {
                recoveryUnavailable = true;
                LOGGER.warn("Could not delete the FTB Essentials nickname recovery record", error);
                return;
            }
        }

        if (!afk || attemptedThisAfk || !NicknameRecovery.canRestore(nickname)
                || NicknameRecovery.isMarked(nickname) || !canSetNickname()) return;
        attemptedThisAfk = true;
        NicknameRecovery record = NicknameRecovery.create(nickname, listener.getLocalGameProfile().getName());
        // Persist first so a disconnect or client exit cannot lose the original nickname.
        try {
            record.save(recoveryPath);
        } catch (IOException error) {
            recoveryUnavailable = true;
            LOGGER.warn("Could not save the FTB Essentials nickname recovery record", error);
            return;
        }
        recovery = record;
        markPending = true;
        sendNickname(record.marker());
    }

    private boolean canSetNickname() {
        var root = listener.getCommands().getRoot().getChild(COMMAND);
        return root != null && root.getCommand() != null
                && root.getChild(COMMAND) instanceof ArgumentCommandNode<?, ?> nicknameArgument
                && nicknameArgument.getCommand() != null && nicknameArgument.getType() instanceof StringArgumentType type
                && type.getType() == StringArgumentType.StringType.GREEDY_PHRASE;
    }

    private void sendNickname(String value) {
        listener.sendCommand(value.isEmpty() ? COMMAND : COMMAND + " " + value);
    }
}
