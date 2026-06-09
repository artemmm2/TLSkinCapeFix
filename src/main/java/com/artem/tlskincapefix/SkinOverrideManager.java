package com.artem.tlskincapefix;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class SkinOverrideManager {
    private static final Map<String, SkinOverrideRule> PERSONAL_RULES = new ConcurrentHashMap<>();

    private static volatile SkinOverrideRule selfRule;
    private static volatile SkinOverrideRule globalRule;

    private SkinOverrideManager() {
    }

    public static void setSelf(String sourceName, SkinOverrideMode mode) {
        selfRule = merge(selfRule, sourceName, mode);
    }

    public static void clearSelf() {
        selfRule = null;
    }

    public static SkinOverrideRule getSelfRule() {
        return selfRule;
    }

    public static void setFor(String targetName, String sourceName, SkinOverrideMode mode) {
        String target = normalizeName(targetName);
        SkinOverrideRule current = PERSONAL_RULES.get(target);
        PERSONAL_RULES.put(target, merge(current, sourceName, mode));
    }

    public static void clearFor(String targetName) {
        PERSONAL_RULES.remove(normalizeName(targetName));
    }

    public static SkinOverrideRule getFor(String targetName) {
        return PERSONAL_RULES.get(normalizeName(targetName));
    }

    public static void setGlobal(String sourceName, SkinOverrideMode mode) {
        globalRule = merge(globalRule, sourceName, mode);
    }

    public static void clearGlobal() {
        globalRule = null;
    }

    public static SkinOverrideRule getGlobalRule() {
        return globalRule;
    }

    public static void clearAll() {
        selfRule = null;
        globalRule = null;
        PERSONAL_RULES.clear();
    }

    public static SkinOverrideRule resolveRule(String targetName, boolean isSelf) {
        SkinOverrideRule result = null;

        if (globalRule != null) {
            result = globalRule;
        }

        SkinOverrideRule personalRule = getFor(targetName);
        if (personalRule != null) {
            result = overlay(result, personalRule);
        }

        if (isSelf && selfRule != null) {
            result = overlay(result, selfRule);
        }

        return result == null || result.isEmpty() ? null : result;
    }

    private static SkinOverrideRule merge(SkinOverrideRule current, String sourceName, SkinOverrideMode mode) {
        String source = normalizeName(sourceName);

        String skin = current == null ? null : current.skinSourceName();
        String cape = current == null ? null : current.capeSourceName();

        if (mode == SkinOverrideMode.SKIN) {
            skin = source;
        } else if (mode == SkinOverrideMode.CAPE) {
            cape = source;
        } else if (mode == SkinOverrideMode.BOTH) {
            skin = source;
            cape = source;
        }

        return new SkinOverrideRule(skin, cape);
    }

    private static SkinOverrideRule overlay(SkinOverrideRule base, SkinOverrideRule top) {
        if (base == null) {
            return top;
        }

        if (top == null) {
            return base;
        }

        String skin = top.hasSkinOverride() ? top.skinSourceName() : base.skinSourceName();
        String cape = top.hasCapeOverride() ? top.capeSourceName() : base.capeSourceName();

        return new SkinOverrideRule(skin, cape);
    }

    public static String normalizeName(String name) {
        if (name == null) {
            return "";
        }

        return name.trim().toLowerCase();
    }
}