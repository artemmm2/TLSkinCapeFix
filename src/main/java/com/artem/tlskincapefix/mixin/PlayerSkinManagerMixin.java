package com.artem.tlskincapefix.mixin;

import com.artem.tlskincapefix.SkinOverrideManager;
import com.artem.tlskincapefix.SkinOverrideRule;
import com.artem.tlskincapefix.TLSkinCapeBridge;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(targets = "org.tlauncher.renderer.PlayerSkinManager", remap = false)
public abstract class PlayerSkinManagerMixin {

    @Inject(
            method = "getPlayerSkin",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void tlskincapefix$applySkinOverride(
            GameProfile gameProfile,
            @Coerce Object playerName,
            CallbackInfoReturnable<Object> cir
    ) {
        String targetName = getProfileName(gameProfile);

        if (targetName == null || targetName.isBlank()) {
            return;
        }

        boolean self = isSelf(targetName);
        SkinOverrideRule rule = SkinOverrideManager.resolveRule(targetName, self);

        if (rule == null) {
            return;
        }

        Object overriddenSkin = TLSkinCapeBridge.buildOverriddenPlayerSkin(gameProfile, playerName, rule);

        if (overriddenSkin != null) {
            cir.setReturnValue(overriddenSkin);
        }
    }

    /*
     * TL Skin Cape иногда вызывает List#get(0) на пустом списке dynamicSkins.
     * Это защита от IndexOutOfBoundsException.
     */
    @Redirect(
            method = "getPlayerSkin",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/List;get(I)Ljava/lang/Object;"
            ),
            require = 0
    )
    private Object tlskincapefix$safeListGet(List<?> list, int index) {
        if (list == null || list.isEmpty()) {
            return null;
        }

        if (index < 0 || index >= list.size()) {
            return null;
        }

        return list.get(index);
    }

    private static boolean isSelf(String targetName) {
        Minecraft client = Minecraft.getInstance();

        if (client == null || client.player == null) {
            return false;
        }

        GameProfile selfProfile = client.player.getGameProfile();
        String selfName = getProfileName(selfProfile);

        return selfName != null && selfName.equalsIgnoreCase(targetName);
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