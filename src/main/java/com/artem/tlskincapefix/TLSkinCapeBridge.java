package com.artem.tlskincapefix;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture.Type;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

public final class TLSkinCapeBridge {
    private static boolean initialized;

    private static Class<?> playerNameClass;
    private static Constructor<?> playerNameGameProfileConstructor;
    private static Constructor<?> playerNameStringConstructor;

    private static Object tlSkinCapeInstance;
    private static Object textureManager;
    private static Object preparedProfileManager;
    private static Object playerSkinManager;

    private static Field texturesField;
    private static Field nextCleanTimeMillsField;
    private static Field playerSkinsField;

    private static Method preparedRemoveByNameMethod;
    private static Method cleanOldTexturesMethod;
    private static Method textureManagerIsInitMethod;
    private static Method textureManagerGetMethod;
    private static Method tlSkinCapeCreateTextureMethod;

    private static Method profileTextureGetSkinMethod;
    private static Method profileTextureGetCapeMethod;
    private static Method profileTextureGetSkinTypeMethod;
    private static Method profileTextureIsHasElytraMethod;

    private static Method framedTextureGetFrameMethod;
    private static Method playerSkinFactoryCreateMethod;

    private TLSkinCapeBridge() {
    }

    public static synchronized boolean init() {
        if (initialized) {
            return true;
        }

        try {
            Class<?> tlSkinCapeClass = Class.forName("org.tlauncher.TLSkinCape");

            Field instanceField = tlSkinCapeClass.getDeclaredField("INSTANCE");
            instanceField.setAccessible(true);
            tlSkinCapeInstance = instanceField.get(null);

            Field textureManagerField = tlSkinCapeClass.getDeclaredField("textureManager");
            textureManagerField.setAccessible(true);
            textureManager = textureManagerField.get(tlSkinCapeInstance);

            Field preparedProfileManagerField = tlSkinCapeClass.getDeclaredField("preparedProfileManager");
            preparedProfileManagerField.setAccessible(true);
            preparedProfileManager = preparedProfileManagerField.get(tlSkinCapeInstance);

            Field playerSkinManagerField = tlSkinCapeClass.getDeclaredField("playerSkinManager");
            playerSkinManagerField.setAccessible(true);
            playerSkinManager = playerSkinManagerField.get(tlSkinCapeInstance);

            playerNameClass = Class.forName("org.tlauncher.model.PlayerName");
            playerNameGameProfileConstructor = playerNameClass.getConstructor(GameProfile.class);
            playerNameStringConstructor = playerNameClass.getConstructor(String.class);

            preparedRemoveByNameMethod = preparedProfileManager.getClass()
                    .getDeclaredMethod("removeByName", playerNameClass);
            preparedRemoveByNameMethod.setAccessible(true);

            texturesField = textureManager.getClass().getDeclaredField("textures");
            texturesField.setAccessible(true);

            nextCleanTimeMillsField = textureManager.getClass().getDeclaredField("nextCleanTimeMills");
            nextCleanTimeMillsField.setAccessible(true);

            cleanOldTexturesMethod = textureManager.getClass().getDeclaredMethod("cleanOldTextures");
            cleanOldTexturesMethod.setAccessible(true);

            playerSkinsField = playerSkinManager.getClass().getDeclaredField("playerSkins");
            playerSkinsField.setAccessible(true);

            textureManagerIsInitMethod = textureManager.getClass()
                    .getDeclaredMethod("isInit", playerNameClass, Type.class);
            textureManagerIsInitMethod.setAccessible(true);

            textureManagerGetMethod = textureManager.getClass()
                    .getDeclaredMethod("get", playerNameClass);
            textureManagerGetMethod.setAccessible(true);

            tlSkinCapeCreateTextureMethod = tlSkinCapeClass
                    .getDeclaredMethod("createTexture", GameProfile.class, playerNameClass);
            tlSkinCapeCreateTextureMethod.setAccessible(true);

            Class<?> profileTextureClass = Class.forName("org.tlauncher.model.ProfileTexture");
            profileTextureGetSkinMethod = profileTextureClass.getDeclaredMethod("getSkin");
            profileTextureGetSkinMethod.setAccessible(true);

            profileTextureGetCapeMethod = profileTextureClass.getDeclaredMethod("getCape");
            profileTextureGetCapeMethod.setAccessible(true);

            profileTextureGetSkinTypeMethod = profileTextureClass.getDeclaredMethod("getSkinType");
            profileTextureGetSkinTypeMethod.setAccessible(true);

            profileTextureIsHasElytraMethod = profileTextureClass.getDeclaredMethod("isHasElytra");
            profileTextureIsHasElytraMethod.setAccessible(true);

            Class<?> framedTextureClass = Class.forName("org.tlauncher.renderer.texture.FramedTexture");
            framedTextureGetFrameMethod = framedTextureClass.getDeclaredMethod("getFrame");
            framedTextureGetFrameMethod.setAccessible(true);

            initialized = true;
            TLSkinCapeFixClient.LOGGER.info("TL Skin Cape reflection hooks initialized");
            return true;
        } catch (Throwable throwable) {
            TLSkinCapeFixClient.LOGGER.warn("Could not initialize TL Skin Cape reflection hooks", throwable);
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    public static boolean invalidatePlayer(GameProfile profile) {
        if (profile == null) {
            return false;
        }

        if (!init()) {
            return false;
        }

        String name = getProfileName(profile);

        try {
            SkinHistoryArchiver.backupCurrentFiles(profile);

            Object playerName = playerNameGameProfileConstructor.newInstance(profile);

            preparedRemoveByNameMethod.invoke(preparedProfileManager, playerName);

            Map<Object, Object> playerSkins = (Map<Object, Object>) playerSkinsField.get(playerSkinManager);
            playerSkins.remove(playerName);

            Map<Object, Object> textures = (Map<Object, Object>) texturesField.get(textureManager);
            Object profileTexture = textures.get(playerName);

            if (profileTexture != null) {
                try {
                    Method setTimeMethod = profileTexture.getClass().getDeclaredMethod("setTime", long.class);
                    setTimeMethod.setAccessible(true);
                    setTimeMethod.invoke(profileTexture, 0L);

                    nextCleanTimeMillsField.setLong(textureManager, 0L);
                    cleanOldTexturesMethod.invoke(textureManager);
                } catch (Throwable cleanupError) {
                    TLSkinCapeFixClient.LOGGER.debug("Soft texture cleanup failed for {}", name, cleanupError);
                }

                textures.remove(playerName);
            }

            return true;
        } catch (Throwable throwable) {
            TLSkinCapeFixClient.LOGGER.warn("Could not invalidate TL Skin Cape cache for {}", name, throwable);
            return false;
        }
    }

    public static Object buildOverriddenPlayerSkin(GameProfile targetProfile, Object targetPlayerName, SkinOverrideRule rule) {
        if (rule == null || rule.isEmpty()) {
            return null;
        }

        if (!init()) {
            return null;
        }

        try {
            if (targetPlayerName == null && targetProfile != null) {
                targetPlayerName = playerNameGameProfileConstructor.newInstance(targetProfile);
            }

            Object targetTexture = null;

            Object skinTexture;
            String skinType;

            if (rule.hasSkinOverride()) {
                String skinSourceName = rule.skinSourceName();
                GameProfile skinSourceProfile = createSyntheticProfile(skinSourceName);
                Object skinSourcePlayerName = playerNameStringConstructor.newInstance(skinSourceName);

                if (!ensureTextureReady(skinSourceProfile, skinSourcePlayerName, Type.SKIN)) {
                    return null;
                }

                Object sourceTexture = getProfileTexture(skinSourcePlayerName);

                if (sourceTexture == null || getSkin(sourceTexture) == null) {
                    return null;
                }

                skinTexture = getSkin(sourceTexture);
                skinType = getSkinType(sourceTexture);
            } else {
                if (!ensureTextureReady(targetProfile, targetPlayerName, Type.SKIN)) {
                    return null;
                }

                targetTexture = getProfileTexture(targetPlayerName);

                if (targetTexture == null || getSkin(targetTexture) == null) {
                    return null;
                }

                skinTexture = getSkin(targetTexture);
                skinType = getSkinType(targetTexture);
            }

            Object capeSourceTexture = null;

            if (rule.hasCapeOverride()) {
                String capeSourceName = rule.capeSourceName();
                GameProfile capeSourceProfile = createSyntheticProfile(capeSourceName);
                Object capeSourcePlayerName = playerNameStringConstructor.newInstance(capeSourceName);

                if (!ensureTextureReady(capeSourceProfile, capeSourcePlayerName, Type.CAPE)) {
                    return null;
                }

                capeSourceTexture = getProfileTexture(capeSourcePlayerName);
            } else {
                if (targetTexture == null) {
                    targetTexture = getProfileTexture(targetPlayerName);
                }

                capeSourceTexture = targetTexture;
            }

            Object capeTexture = getCapeFrame(capeSourceTexture);
            Object elytraTexture = isHasElytra(capeSourceTexture) ? capeTexture : null;

            return createPlayerSkin(skinTexture, capeTexture, elytraTexture, skinType);
        } catch (Throwable throwable) {
            TLSkinCapeFixClient.LOGGER.debug("Could not build overridden TL Skin Cape skin", throwable);
            return null;
        }
    }

    public static String tryResolveSkinOwnerName(String targetName) {
        if (targetName == null || targetName.isBlank()) {
            return null;
        }

        try {
            Minecraft client = Minecraft.getInstance();

            if (client == null || client.getConnection() == null) {
                return null;
            }

            String normalizedTarget = targetName.trim();

            for (PlayerInfo info : client.getConnection().getOnlinePlayers()) {
                if (info == null || info.getProfile() == null) {
                    continue;
                }

                GameProfile profile = info.getProfile();
                String profileName = getProfileName(profile);

                if (!normalizedTarget.equalsIgnoreCase(profileName)) {
                    continue;
                }

                String sourceFromTextureProperty = readProfileNameFromTextureProperty(profile);

                if (sourceFromTextureProperty != null && !sourceFromTextureProperty.isBlank()) {
                    return sourceFromTextureProperty;
                }

                return profileName;
            }
        } catch (Throwable throwable) {
            TLSkinCapeFixClient.LOGGER.debug("Could not resolve skin owner for {}", targetName, throwable);
        }

        return null;
    }

    private static boolean ensureTextureReady(GameProfile profile, Object playerName, Type type) throws Exception {
        if (profile == null || playerName == null) {
            return false;
        }

        boolean ready = (boolean) textureManagerIsInitMethod.invoke(textureManager, playerName, type);

        if (!ready) {
            tlSkinCapeCreateTextureMethod.invoke(tlSkinCapeInstance, profile, playerName);
            return false;
        }

        return true;
    }

    private static Object getProfileTexture(Object playerName) throws Exception {
        if (playerName == null) {
            return null;
        }

        return textureManagerGetMethod.invoke(textureManager, playerName);
    }

    private static Object getSkin(Object profileTexture) throws Exception {
        if (profileTexture == null) {
            return null;
        }

        return profileTextureGetSkinMethod.invoke(profileTexture);
    }

    private static Object getCapeFrame(Object profileTexture) throws Exception {
        if (profileTexture == null) {
            return null;
        }

        Object cape = profileTextureGetCapeMethod.invoke(profileTexture);

        if (cape == null) {
            return null;
        }

        return framedTextureGetFrameMethod.invoke(cape);
    }

    private static boolean isHasElytra(Object profileTexture) throws Exception {
        if (profileTexture == null) {
            return false;
        }

        Object value = profileTextureIsHasElytraMethod.invoke(profileTexture);
        return value instanceof Boolean bool && bool;
    }

    private static String getSkinType(Object profileTexture) throws Exception {
        if (profileTexture == null) {
            return "default";
        }

        Object value = profileTextureGetSkinTypeMethod.invoke(profileTexture);
        return value instanceof String string && !string.isBlank() ? string : "default";
    }

    private static Object createPlayerSkin(Object skinTexture, Object capeTexture, Object elytraTexture, String skinType) throws Exception {
        if (skinTexture == null) {
            return null;
        }

        if (playerSkinFactoryCreateMethod == null) {
            Class<?> resourceLocationClass = skinTexture.getClass();
            Class<?> playerSkinFactoryClass = Class.forName("org.tlauncher.util.reflection.PlayerSkinFactory");

            playerSkinFactoryCreateMethod = playerSkinFactoryClass.getDeclaredMethod(
                    "create",
                    resourceLocationClass,
                    resourceLocationClass,
                    resourceLocationClass,
                    String.class
            );

            playerSkinFactoryCreateMethod.setAccessible(true);
        }

        return playerSkinFactoryCreateMethod.invoke(null, skinTexture, capeTexture, elytraTexture, skinType);
    }

    private static GameProfile createSyntheticProfile(String name) {
        String normalized = name == null ? "unknown" : name.trim();

        UUID uuid = UUID.nameUUIDFromBytes(
                ("OfflinePlayer:" + normalized).getBytes(StandardCharsets.UTF_8)
        );

        return new GameProfile(uuid, normalized);
    }

    private static String getProfileName(GameProfile profile) {
        if (profile == null) {
            return "unknown";
        }

        try {
            String name = profile.name();
            return name == null || name.isBlank() ? "unknown" : name;
        } catch (Throwable ignored) {
            return "unknown";
        }
    }

    private static String readProfileNameFromTextureProperty(GameProfile profile) {
        try {
            Object properties = callNoArg(profile, "properties");

            if (properties == null) {
                properties = callNoArg(profile, "getProperties");
            }

            if (properties == null) {
                return null;
            }

            Object textureProperties = callOneArg(properties, "get", "textures");

            if (!(textureProperties instanceof Iterable<?> iterable)) {
                return null;
            }

            for (Object property : iterable) {
                String value = readPropertyValue(property);

                if (value == null || value.isBlank()) {
                    continue;
                }

                String decoded = new String(
                        java.util.Base64.getDecoder().decode(value),
                        java.nio.charset.StandardCharsets.UTF_8
                );

                String profileName = extractJsonString(decoded, "profileName");

                if (profileName != null && !profileName.isBlank()) {
                    return profileName;
                }
            }
        } catch (Throwable ignored) {
        }

        return null;
    }

    private static String readPropertyValue(Object property) {
        if (property == null) {
            return null;
        }

        Object value = callNoArg(property, "value");

        if (value == null) {
            value = callNoArg(property, "getValue");
        }

        return value instanceof String string ? string : null;
    }

    private static Object callNoArg(Object target, String methodName) {
        try {
            Method method = target.getClass().getMethod(methodName);
            method.setAccessible(true);
            return method.invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object callOneArg(Object target, String methodName, Object arg) {
        try {
            Method method = target.getClass().getMethod(methodName, Object.class);
            method.setAccessible(true);
            return method.invoke(target, arg);
        } catch (Throwable ignored) {
            try {
                Method method = target.getClass().getMethod(methodName, String.class);
                method.setAccessible(true);
                return method.invoke(target, arg);
            } catch (Throwable ignoredAgain) {
                return null;
            }
        }
    }

    private static String extractJsonString(String json, String key) {
        if (json == null || key == null) {
            return null;
        }

        String pattern = "\"" + key + "\"";
        int keyIndex = json.indexOf(pattern);

        if (keyIndex < 0) {
            return null;
        }

        int colonIndex = json.indexOf(':', keyIndex);

        if (colonIndex < 0) {
            return null;
        }

        int firstQuote = json.indexOf('"', colonIndex + 1);

        if (firstQuote < 0) {
            return null;
        }

        int secondQuote = json.indexOf('"', firstQuote + 1);

        if (secondQuote < 0) {
            return null;
        }

        return json.substring(firstQuote + 1, secondQuote);
    }
}