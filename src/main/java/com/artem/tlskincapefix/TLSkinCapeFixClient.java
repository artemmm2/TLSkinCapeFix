package com.artem.tlskincapefix;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TLSkinCapeFixClient implements ClientModInitializer {
    public static final String MOD_ID = "tlskincapefix";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static RefreshQueueManager refreshQueueManager;

    @Override
    public void onInitializeClient() {
        LOGGER.info("TL Skin Cape Fix 2.0.0 loaded");

        TLSkinCapeBridge.init();

        refreshQueueManager = new RefreshQueueManager();
        refreshQueueManager.start();

        TLSkinCapeCommandRegistry.register();

        LOGGER.info("TL Skin Cape Fix refresh queue and commands started");
    }
}