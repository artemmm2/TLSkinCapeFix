package com.artem.tlskincapefix;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class RefreshQueueManager {
    /*
     * Основной интервал обновления. Оставляем 120 секунд, как ты и хотел.
     */
    private static final long SCAN_INTERVAL_SECONDS = 120L;

    /*
     * Первый сбор игроков после входа. Не сразу, чтобы не долбить клиент во время загрузки мира.
     */
    private static final long INITIAL_SCAN_DELAY_SECONDS = 20L;

    /*
     * Как часто обрабатывать очередь. 1 игрок каждые 2 секунды.
     */
    private static final long PROCESS_INTERVAL_SECONDS = 2L;

    /*
     * Нельзя обновлять одного и того же игрока чаще чем раз в 120 секунд.
     */
    private static final long PLAYER_COOLDOWN_MILLIS = 120_000L;

    /*
     * Сколько игроков максимум добавлять в очередь за один сбор.
     */
    private static final int MAX_PLAYERS_PER_SCAN = 50;

    /*
     * Общий лимит очереди, чтобы при большом онлайне она не разрасталась бесконечно.
     */
    private static final int MAX_QUEUE_SIZE = 80;

    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "TL Skin Cape Fix Queue");
        thread.setDaemon(true);
        return thread;
    });

    private final Queue<QueuedProfile> queue = new ConcurrentLinkedQueue<>();
    private final Set<String> queuedNames = ConcurrentHashMap.newKeySet();
    private final Map<String, Long> lastRefreshByName = new ConcurrentHashMap<>();

    public void start() {
        executor.scheduleWithFixedDelay(
                this::scheduleScanOnClientThread,
                INITIAL_SCAN_DELAY_SECONDS,
                SCAN_INTERVAL_SECONDS,
                TimeUnit.SECONDS
        );

        executor.scheduleWithFixedDelay(
                this::scheduleProcessOneOnClientThread,
                PROCESS_INTERVAL_SECONDS,
                PROCESS_INTERVAL_SECONDS,
                TimeUnit.SECONDS
        );

        TLSkinCapeFixClient.LOGGER.info(
                "TL Skin Cape safe refresh enabled: scan={}s, process={}s, cooldown={}s",
                SCAN_INTERVAL_SECONDS,
                PROCESS_INTERVAL_SECONDS,
                PLAYER_COOLDOWN_MILLIS / 1000L
        );
    }

    private void scheduleScanOnClientThread() {
        Minecraft client = Minecraft.getInstance();

        if (client == null) {
            return;
        }

        client.execute(() -> scanCurrentWorldPlayers(client));
    }

    private void scheduleProcessOneOnClientThread() {
        Minecraft client = Minecraft.getInstance();

        if (client == null) {
            return;
        }

        client.execute(this::processOne);
    }

    private void scanCurrentWorldPlayers(Minecraft client) {
        if (client.level == null) {
            clearQueue();
            return;
        }

        List<AbstractClientPlayer> players = new ArrayList<>(client.level.players());

        if (client.player != null) {
            players.sort(Comparator.comparingDouble(player -> player.distanceToSqr(client.player)));
        }

        int added = 0;
        long now = System.currentTimeMillis();

        for (AbstractClientPlayer player : players) {
            if (player == null) {
                continue;
            }

            if (added >= MAX_PLAYERS_PER_SCAN) {
                break;
            }

            if (queue.size() >= MAX_QUEUE_SIZE) {
                break;
            }

            GameProfile profile = player.getGameProfile();

            if (profile == null) {
                continue;
            }

            String name = getProfileName(profile);

            if (name == null || name.isBlank()) {
                continue;
            }

            String key = name.toLowerCase();

            if (queuedNames.contains(key)) {
                continue;
            }

            long lastRefresh = lastRefreshByName.getOrDefault(key, 0L);

            if (now - lastRefresh < PLAYER_COOLDOWN_MILLIS) {
                continue;
            }

            queue.add(new QueuedProfile(profile, key));
            queuedNames.add(key);
            added++;
        }

        if (added > 0) {
            TLSkinCapeFixClient.LOGGER.info(
                    "Queued {} TL Skin Cape refresh task(s). Queue size: {}",
                    added,
                    queue.size()
            );
        }
    }

    private void processOne() {
        QueuedProfile queuedProfile = queue.poll();

        if (queuedProfile == null) {
            return;
        }

        queuedNames.remove(queuedProfile.key());

        long now = System.currentTimeMillis();
        long lastRefresh = lastRefreshByName.getOrDefault(queuedProfile.key(), 0L);

        if (now - lastRefresh < PLAYER_COOLDOWN_MILLIS) {
            return;
        }

        boolean success = TLSkinCapeBridge.invalidatePlayer(queuedProfile.profile());

        if (success) {
            lastRefreshByName.put(queuedProfile.key(), now);

            TLSkinCapeFixClient.LOGGER.debug(
                    "Processed TL Skin Cape refresh for {}. Queue size: {}",
                    getProfileName(queuedProfile.profile()),
                    queue.size()
            );
        }
    }

    private void clearQueue() {
        queue.clear();
        queuedNames.clear();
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

    private record QueuedProfile(GameProfile profile, String key) {
    }
}