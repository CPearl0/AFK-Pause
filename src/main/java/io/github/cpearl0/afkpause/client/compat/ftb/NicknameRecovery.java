package io.github.cpearl0.afkpause.client.compat.ftb;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.SharedConstants;

record NicknameRecovery(String original, String marker) {
    private static final Gson JSON = new Gson();
    private static final String PREFIX = "[AFK]";
    private static final int MAX_NICKNAME_LENGTH = 30;

    static boolean isMarked(String nickname) {
        return nickname.equals(PREFIX) || nickname.startsWith(PREFIX + " ");
    }

    static boolean canRestore(String nickname) {
        return nickname != null && nickname.length() <= MAX_NICKNAME_LENGTH && nickname.equals(nickname.trim())
                && nickname.chars().allMatch(character -> SharedConstants.isAllowedChatCharacter((char) character));
    }

    static NicknameRecovery create(String original, String account) {
        String marker = PREFIX + " " + (original.isEmpty() ? account : original);
        if (!canRestore(marker)) marker = PREFIX + " " + account;
        if (!canRestore(marker)) marker = PREFIX;
        return new NicknameRecovery(original, marker);
    }

    static Path path(Path gameDirectory, String server, UUID player) {
        try {
            byte[] address = server.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8);
            String key = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(address));
            return gameDirectory.resolve("local/afkpause").resolve(key + "-" + player + ".json");
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    static NicknameRecovery read(Path path) throws IOException {
        String contents;
        try {
            contents = Files.readString(path);
        } catch (NoSuchFileException absent) {
            return null;
        }
        NicknameRecovery recovery = JSON.fromJson(contents, NicknameRecovery.class);
        if (recovery == null || !canRestore(recovery.original) || !canRestore(recovery.marker)
                || !isMarked(recovery.marker) || recovery.marker.equals(recovery.original)) {
            throw new IOException("Invalid nickname recovery record");
        }
        return recovery;
    }

    void save(Path path) throws IOException {
        Files.createDirectories(path.getParent());
        Path temporary = Files.createTempFile(path.getParent(), "nickname-", ".tmp");
        try {
            Files.writeString(temporary, JSON.toJson(this), StandardOpenOption.WRITE, StandardOpenOption.SYNC);
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
