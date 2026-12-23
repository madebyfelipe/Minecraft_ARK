package dev.madebyfelipe.iceagesurvival.core.ecology;

import java.util.Map;

/**
 * Massa real, em toneladas, dos animais do Minecraft que entram na cadeia alimentar. A caixa de colisão mente nos
 * pequenos: a da galinha daria 14 kg. Quem não está aqui (bicho de outro mod) vale pela caixa.
 */
public final class VanillaMass {
    private static final Map<String, Double> TONNES = Map.ofEntries(
            Map.entry("minecraft:chicken", 0.002), Map.entry("minecraft:rabbit", 0.002),
            Map.entry("minecraft:frog", 0.0005), Map.entry("minecraft:bat", 0.0001),
            Map.entry("minecraft:parrot", 0.001), Map.entry("minecraft:cat", 0.004),
            Map.entry("minecraft:ocelot", 0.012), Map.entry("minecraft:fox", 0.006),
            Map.entry("minecraft:cod", 0.004), Map.entry("minecraft:salmon", 0.004),
            Map.entry("minecraft:tropical_fish", 0.0002), Map.entry("minecraft:pufferfish", 0.001),
            Map.entry("minecraft:squid", 0.02), Map.entry("minecraft:dolphin", 0.15),
            Map.entry("minecraft:turtle", 0.1), Map.entry("minecraft:wolf", 0.04),
            Map.entry("minecraft:sheep", 0.07), Map.entry("minecraft:goat", 0.06),
            Map.entry("minecraft:pig", 0.1), Map.entry("minecraft:cow", 0.6),
            Map.entry("minecraft:mooshroom", 0.6), Map.entry("minecraft:donkey", 0.2),
            Map.entry("minecraft:mule", 0.35), Map.entry("minecraft:llama", 0.13),
            Map.entry("minecraft:horse", 0.5), Map.entry("minecraft:camel", 0.6),
            Map.entry("minecraft:panda", 0.1), Map.entry("minecraft:polar_bear", 0.4),
            Map.entry("minecraft:player", 0.08), Map.entry("minecraft:villager", 0.08));

    private VanillaMass() {
    }

    /** Massa adulta de {@code entityId}, ou a da caixa de colisão se ele não está na lista. */
    public static double of(String entityId, double width, double height) {
        Double mass = TONNES.get(entityId);
        return mass != null ? mass : ThreatResponse.massOfBox(width, height);
    }
}
