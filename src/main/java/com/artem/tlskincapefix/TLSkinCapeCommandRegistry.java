package com.artem.tlskincapefix;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class TLSkinCapeCommandRegistry {
    private static final Pattern NORMAL_PLAYER_NAME = Pattern.compile("^[A-Za-z0-9_]{3,16}$");

    private TLSkinCapeCommandRegistry() {
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(literal("tlskin")
                    .then(argument("source", StringArgumentType.word())
                            .suggests((context, builder) -> suggestOnlinePlayerNames(builder))
                            .executes(context -> {
                                String source = StringArgumentType.getString(context, "source");
                                SkinOverrideManager.setSelf(source, SkinOverrideMode.SKIN);
                                forceRefreshSelf();
                                sendSimple("Теперь твой скин локально взят у: ", source);
                                return 1;
                            })));

            dispatcher.register(literal("tlcape")
                    .then(argument("source", StringArgumentType.word())
                            .suggests((context, builder) -> suggestOnlinePlayerNames(builder))
                            .executes(context -> {
                                String source = StringArgumentType.getString(context, "source");
                                SkinOverrideManager.setSelf(source, SkinOverrideMode.CAPE);
                                forceRefreshSelf();
                                sendSimple("Теперь твой плащ локально взят у: ", source);
                                return 1;
                            })));

            dispatcher.register(literal("tl")
                    .then(argument("source", StringArgumentType.word())
                            .suggests((context, builder) -> suggestOnlinePlayerNames(builder))
                            .executes(context -> {
                                String source = StringArgumentType.getString(context, "source");
                                SkinOverrideManager.setSelf(source, SkinOverrideMode.BOTH);
                                forceRefreshSelf();
                                sendSimple("Теперь твой скин и плащ локально взяты у: ", source);
                                return 1;
                            })));

            dispatcher.register(literal("tlskinfor")
                    .then(argument("source", StringArgumentType.word())
                            .suggests((context, builder) -> suggestOnlinePlayerNames(builder))
                            .then(argument("target", StringArgumentType.word())
                                    .suggests((context, builder) -> suggestOnlinePlayerNames(builder))
                                    .executes(context -> {
                                        String source = StringArgumentType.getString(context, "source");
                                        String target = StringArgumentType.getString(context, "target");

                                        SkinOverrideManager.setFor(target, source, SkinOverrideMode.SKIN);
                                        forceRefreshByName(target);

                                        sendTargetSource("Игрок ", target, " теперь локально носит скин: ", source);
                                        return 1;
                                    }))));

            dispatcher.register(literal("tlcapefor")
                    .then(argument("source", StringArgumentType.word())
                            .suggests((context, builder) -> suggestOnlinePlayerNames(builder))
                            .then(argument("target", StringArgumentType.word())
                                    .suggests((context, builder) -> suggestOnlinePlayerNames(builder))
                                    .executes(context -> {
                                        String source = StringArgumentType.getString(context, "source");
                                        String target = StringArgumentType.getString(context, "target");

                                        SkinOverrideManager.setFor(target, source, SkinOverrideMode.CAPE);
                                        forceRefreshByName(target);

                                        sendTargetSource("Игрок ", target, " теперь локально носит плащ: ", source);
                                        return 1;
                                    }))));

            dispatcher.register(literal("tlfor")
                    .then(argument("source", StringArgumentType.word())
                            .suggests((context, builder) -> suggestOnlinePlayerNames(builder))
                            .then(argument("target", StringArgumentType.word())
                                    .suggests((context, builder) -> suggestOnlinePlayerNames(builder))
                                    .executes(context -> {
                                        String source = StringArgumentType.getString(context, "source");
                                        String target = StringArgumentType.getString(context, "target");

                                        SkinOverrideManager.setFor(target, source, SkinOverrideMode.BOTH);
                                        forceRefreshByName(target);

                                        sendTargetSource("Игрок ", target, " теперь локально носит скин и плащ: ", source);
                                        return 1;
                                    }))));

            dispatcher.register(literal("tlallskin")
                    .then(argument("source", StringArgumentType.word())
                            .suggests((context, builder) -> suggestOnlinePlayerNames(builder))
                            .executes(context -> {
                                String source = StringArgumentType.getString(context, "source");

                                SkinOverrideManager.setGlobal(source, SkinOverrideMode.SKIN);
                                forceRefreshNearestPlayers(10);

                                sendSimple("Все игроки теперь локально носят скин: ", source);
                                return 1;
                            })));

            dispatcher.register(literal("tlallcape")
                    .then(argument("source", StringArgumentType.word())
                            .suggests((context, builder) -> suggestOnlinePlayerNames(builder))
                            .executes(context -> {
                                String source = StringArgumentType.getString(context, "source");

                                SkinOverrideManager.setGlobal(source, SkinOverrideMode.CAPE);
                                forceRefreshNearestPlayers(10);

                                sendSimple("Все игроки теперь локально носят плащ: ", source);
                                return 1;
                            })));

            dispatcher.register(literal("tlall")
                    .then(argument("source", StringArgumentType.word())
                            .suggests((context, builder) -> suggestOnlinePlayerNames(builder))
                            .executes(context -> {
                                String source = StringArgumentType.getString(context, "source");

                                SkinOverrideManager.setGlobal(source, SkinOverrideMode.BOTH);
                                forceRefreshNearestPlayers(10);

                                sendSimple("Все игроки теперь локально носят скин и плащ: ", source);
                                return 1;
                            })));

            dispatcher.register(literal("tlallreset")
                    .executes(context -> {
                        SkinOverrideManager.clearGlobal();
                        forceRefreshNearestPlayers(10);

                        sendPlain("Глобальная подмена сброшена.");
                        return 1;
                    }));

            dispatcher.register(literal("tlreset")
                    .executes(context -> {
                        SkinOverrideManager.clearSelf();
                        forceRefreshSelf();

                        sendPlain("Твоя локальная подмена сброшена. Скин обновлён.");
                        return 1;
                    })
                    .then(argument("target", StringArgumentType.word())
                            .suggests((context, builder) -> suggestOnlinePlayerNamesAndAll(builder))
                            .executes(context -> {
                                String target = StringArgumentType.getString(context, "target");

                                if ("all".equalsIgnoreCase(target)) {
                                    SkinOverrideManager.clearAll();
                                    forceRefreshNearestPlayers(10);

                                    sendPlain("Все локальные подмены сброшены.");
                                } else {
                                    SkinOverrideManager.clearFor(target);
                                    boolean refreshed = forceRefreshByName(target);

                                    if (refreshed) {
                                        sendTargetOnly("Локальная подмена игрока ", target, " сброшена. Скин обновлён.");
                                    } else {
                                        sendTargetOnly("Локальная подмена игрока ", target, " сброшена. Игрок не найден рядом.");
                                    }
                                }

                                return 1;
                            })));

            dispatcher.register(literal("tlcheck")
                    .then(argument("target", StringArgumentType.word())
                            .suggests((context, builder) -> suggestOnlinePlayerNames(builder))
                            .executes(context -> {
                                String target = StringArgumentType.getString(context, "target");
                                String source = TLSkinCapeBridge.tryResolveSkinOwnerName(target);

                                if (source == null || source.isBlank()) {
                                    source = "неизвестно";
                                }

                                sendSkinCheck(target, source);
                                return 1;
                            })));
        });

        TLSkinCapeFixClient.LOGGER.info("TL Skin Cape Fix client commands registered");
    }

    private static CompletableFuture<Suggestions> suggestOnlinePlayerNames(SuggestionsBuilder builder) {
        Minecraft client = Minecraft.getInstance();

        if (client == null || client.getConnection() == null) {
            return Suggestions.empty();
        }

        Collection<PlayerInfo> players = client.getConnection().getOnlinePlayers();

        return SharedSuggestionProvider.suggest(
                players.stream()
                        .map(PlayerInfo::getProfile)
                        .filter(profile -> profile != null && profile.name() != null)
                        .map(GameProfile::name)
                        .filter(TLSkinCapeCommandRegistry::isProbablyRealPlayerName)
                        .sorted(String.CASE_INSENSITIVE_ORDER),
                builder
        );
    }

    private static CompletableFuture<Suggestions> suggestOnlinePlayerNamesAndAll(SuggestionsBuilder builder) {
        Minecraft client = Minecraft.getInstance();

        if (client == null || client.getConnection() == null) {
            return SharedSuggestionProvider.suggest(new String[]{"all"}, builder);
        }

        Collection<PlayerInfo> players = client.getConnection().getOnlinePlayers();

        return SharedSuggestionProvider.suggest(
                Stream.concat(
                        Stream.of("all"),
                        players.stream()
                                .map(PlayerInfo::getProfile)
                                .filter(profile -> profile != null && profile.name() != null)
                                .map(GameProfile::name)
                                .filter(TLSkinCapeCommandRegistry::isProbablyRealPlayerName)
                ).sorted(String.CASE_INSENSITIVE_ORDER),
                builder
        );
    }

    private static boolean isProbablyRealPlayerName(String name) {
        if (name == null || name.isBlank()) {
            return false;
        }

        return NORMAL_PLAYER_NAME.matcher(name).matches();
    }

    private static void forceRefreshSelf() {
        Minecraft client = Minecraft.getInstance();

        if (client == null || client.player == null) {
            return;
        }

        TLSkinCapeBridge.invalidatePlayer(client.player.getGameProfile());
    }

    private static boolean forceRefreshByName(String name) {
        Minecraft client = Minecraft.getInstance();

        if (client == null || client.level == null || name == null) {
            return false;
        }

        String normalized = SkinOverrideManager.normalizeName(name);

        for (AbstractClientPlayer player : client.level.players()) {
            if (player == null) {
                continue;
            }

            GameProfile profile = player.getGameProfile();

            if (profile == null) {
                continue;
            }

            String playerName = getProfileName(profile);

            if (normalized.equals(SkinOverrideManager.normalizeName(playerName))) {
                return TLSkinCapeBridge.invalidatePlayer(profile);
            }
        }

        return false;
    }

    private static void forceRefreshNearestPlayers(int limit) {
        Minecraft client = Minecraft.getInstance();

        if (client == null || client.level == null) {
            return;
        }

        List<AbstractClientPlayer> players = new ArrayList<>(client.level.players());

        if (client.player != null) {
            players.sort(Comparator.comparingDouble(player -> player.distanceToSqr(client.player)));
        }

        int refreshed = 0;

        for (AbstractClientPlayer player : players) {
            if (player == null) {
                continue;
            }

            if (refreshed >= limit) {
                break;
            }

            if (TLSkinCapeBridge.invalidatePlayer(player.getGameProfile())) {
                refreshed++;
            }
        }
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

    private static void sendPlain(String message) {
        send(colored(message, 0xBDBDBD));
    }

    private static void sendSimple(String text, String source) {
        send(
                Component.empty()
                        .append(colored(text, 0xBDBDBD))
                        .append(colored(source, 0xB000FF))
        );
    }

    private static void sendTargetOnly(String before, String target, String after) {
        send(
                Component.empty()
                        .append(colored(before, 0xBDBDBD))
                        .append(colored(target, 0x00E5FF))
                        .append(colored(after, 0xBDBDBD))
        );
    }

    private static void sendTargetSource(String beforeTarget, String target, String beforeSource, String source) {
        send(
                Component.empty()
                        .append(colored(beforeTarget, 0xBDBDBD))
                        .append(colored(target, 0x00E5FF))
                        .append(colored(beforeSource, 0xBDBDBD))
                        .append(colored(source, 0xB000FF))
        );
    }

    private static void sendSkinCheck(String target, String source) {
        send(
                Component.empty()
                        .append(colored("Игрок ", 0xBDBDBD))
                        .append(colored(target, 0x00E5FF))
                        .append(colored(" носит скин: ", 0xBDBDBD))
                        .append(colored(source, 0xB000FF))
        );
    }

    private static Component colored(String text, int color) {
        return Component.literal(text)
                .withStyle(style -> style.withColor(TextColor.fromRgb(color)));
    }

    private static void send(Component component) {
        Minecraft client = Minecraft.getInstance();

        if (client == null || client.player == null) {
            return;
        }

        client.player.displayClientMessage(component, false);
    }
}