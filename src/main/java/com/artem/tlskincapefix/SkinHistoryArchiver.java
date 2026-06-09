package com.artem.tlskincapefix;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

public final class SkinHistoryArchiver {
    private static final int MAX_HISTORY_FILES = 10;

    private static final byte[] PNG_HEADER = new byte[] {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private SkinHistoryArchiver() {
    }

    public static void backupCurrentFiles(GameProfile profile) {
        String name = getProfileName(profile);

        if (name == null || name.isBlank()) {
            return;
        }

        String safeName = name.toLowerCase(Locale.ROOT);
        Path fileserviceDir = getGameDir()
                .resolve("cache")
                .resolve("https_auth.tlauncher.org")
                .resolve("skin")
                .resolve("fileservice");

        Path skinsDir = fileserviceDir.resolve("skins");
        Path skinsOldDir = fileserviceDir.resolve("skins_old");

        Path cloaksDir = fileserviceDir.resolve("cloaks");
        Path cloaksOldDir = fileserviceDir.resolve("cloaks_old");

        backupOneFile(
                skinsDir.resolve("skin_" + safeName + ".png"),
                skinsOldDir
        );

        backupOneFile(
                cloaksDir.resolve("cloak_" + safeName + ".png"),
                cloaksOldDir
        );
    }

    private static void backupOneFile(Path currentFile, Path backupDir) {
        try {
            if (!Files.isRegularFile(currentFile)) {
                return;
            }

            if (!isValidPng(currentFile)) {
                return;
            }

            Files.createDirectories(backupDir);

            String fileName = currentFile.getFileName().toString();

            if (!fileName.endsWith(".png")) {
                return;
            }

            String baseName = fileName.substring(0, fileName.length() - ".png".length());

            Path newestBackup = backupDir.resolve(baseName + ".1.png");

            if (Files.isRegularFile(newestBackup) && sameFileContent(currentFile, newestBackup)) {
                return;
            }

            for (int i = MAX_HISTORY_FILES - 1; i >= 1; i--) {
                Path from = backupDir.resolve(baseName + "." + i + ".png");
                Path to = backupDir.resolve(baseName + "." + (i + 1) + ".png");

                if (Files.isRegularFile(from)) {
                    Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
                }
            }

            Files.copy(currentFile, newestBackup, StandardCopyOption.REPLACE_EXISTING);

            TLSkinCapeFixClient.LOGGER.info(
                    "Archived TL Skin Cape texture: {} -> {}",
                    currentFile.getFileName(),
                    newestBackup
            );
        } catch (Throwable throwable) {
            TLSkinCapeFixClient.LOGGER.debug(
                    "Could not archive TL Skin Cape texture {}",
                    currentFile,
                    throwable
            );
        }
    }

    private static boolean isValidPng(Path file) throws IOException {
        if (Files.size(file) < PNG_HEADER.length) {
            return false;
        }

        byte[] header = new byte[PNG_HEADER.length];

        try (var input = Files.newInputStream(file)) {
            int read = input.read(header);

            if (read != PNG_HEADER.length) {
                return false;
            }
        }

        for (int i = 0; i < PNG_HEADER.length; i++) {
            if (header[i] != PNG_HEADER[i]) {
                return false;
            }
        }

        return true;
    }

    private static boolean sameFileContent(Path first, Path second) {
        try {
            if (!Files.isRegularFile(first) || !Files.isRegularFile(second)) {
                return false;
            }

            if (Files.size(first) != Files.size(second)) {
                return false;
            }

            return sha1(first).equals(sha1(second));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String sha1(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");

        try (var input = Files.newInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;

            while ((read = input.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
        }

        return HexFormat.of().formatHex(digest.digest());
    }

    private static Path getGameDir() {
        try {
            Minecraft client = Minecraft.getInstance();

            if (client != null) {
                Field field = Minecraft.class.getDeclaredField("gameDirectory");
                field.setAccessible(true);

                Object value = field.get(client);

                if (value instanceof File file) {
                    return file.toPath();
                }

                if (value instanceof Path path) {
                    return path;
                }
            }
        } catch (Throwable ignored) {
        }

        return Path.of(System.getProperty("user.dir"));
    }

    private static String getProfileName(GameProfile profile) {
        if (profile == null) {
            return null;
        }

        try {
            return profile.name();
        } catch (Throwable ignored) {
            return null;
        }
    }
}