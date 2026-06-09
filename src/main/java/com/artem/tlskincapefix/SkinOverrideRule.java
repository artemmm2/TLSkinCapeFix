package com.artem.tlskincapefix;

public record SkinOverrideRule(String skinSourceName, String capeSourceName) {
    public boolean hasSkinOverride() {
        return skinSourceName != null && !skinSourceName.isBlank();
    }

    public boolean hasCapeOverride() {
        return capeSourceName != null && !capeSourceName.isBlank();
    }

    public boolean isEmpty() {
        return !hasSkinOverride() && !hasCapeOverride();
    }
}