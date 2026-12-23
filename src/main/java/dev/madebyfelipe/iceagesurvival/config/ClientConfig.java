package dev.madebyfelipe.iceagesurvival.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Preferências de tela de cada jogador ({@code config/iceagesurvival-client.toml}). */
public final class ClientConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue FIELD_MONITOR = BUILDER
            .comment("Linha de vida no canto da tela, no lugar dos corações, da fome, da armadura e do ar do Minecraft.")
            .define("fieldMonitor", true);

    public static final ForgeConfigSpec.BooleanValue FIELD_SCREENS = BUILDER
            .comment("Inventário, bancadas, baús e menus do Minecraft com o visual do equipamento de campo. Vale ao reabrir o jogo.")
            .define("fieldScreens", true);

    public static final ForgeConfigSpec.BooleanValue DOUBLE_TAP_DODGE = BUILDER
            .comment("Com uma arma na mão, dois toques rápidos para o lado esquivam. A tecla de esquiva vale sempre.")
            .define("doubleTapDodge", true);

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
