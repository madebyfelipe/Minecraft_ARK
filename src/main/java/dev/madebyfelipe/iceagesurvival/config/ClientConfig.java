package dev.madebyfelipe.iceagesurvival.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Preferências de tela de cada jogador ({@code config/iceagesurvival-client.toml}). */
public final class ClientConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue FIELD_MONITOR = BUILDER
            .comment("Monitor vital no canto da tela, no lugar dos corações, da fome, da armadura e do ar do vanilla.")
            .define("fieldMonitor", true);

    public static final ForgeConfigSpec.BooleanValue THREAT_MARKERS = BUILDER
            .comment("Setas em volta da mira para os predadores que estão atrás de você, e o clarão antes do golpe.")
            .define("threatMarkers", true);

    public static final ForgeConfigSpec.BooleanValue DANGER_PULSE = BUILDER
            .comment("Bordas da tela pulsando em vermelho com pouca vida.")
            .define("dangerPulse", true);

    public static final ForgeConfigSpec.BooleanValue JUNGLE_FOG = BUILDER
            .comment("Névoa úmida nos biomas do Cretáceo. Desligada, vale a distância de visão do vanilla.")
            .define("jungleFog", true);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {
    }

    /** Lê uma opção sem quebrar antes de a configuração carregar. */
    public static boolean on(ForgeConfigSpec.BooleanValue option) {
        return !SPEC.isLoaded() || option.get();
    }
}
