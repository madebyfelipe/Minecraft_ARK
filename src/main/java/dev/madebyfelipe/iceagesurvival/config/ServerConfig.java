package dev.madebyfelipe.iceagesurvival.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Configuração por mundo, sincronizada do servidor para os clientes.
 * Balanceamento por espécie fica nos JSONs de espécie, não aqui.
 */
public final class ServerConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.IntValue MAX_WILD_LEVEL = BUILDER
            .comment("Nível máximo com que uma criatura selvagem pode nascer.")
            .defineInRange("maxWildLevel", 100, 10, 1000);

    public static final ForgeConfigSpec.IntValue WILD_LEVEL_STEP = BUILDER
            .comment("Intervalo entre níveis selvagens possíveis (10 = 10, 20, 30...).")
            .defineInRange("wildLevelStep", 10, 1, 100);

    public static final ForgeConfigSpec.DoubleValue TRANQ_ARROW_TORPOR = BUILDER
            .comment("Torpor aplicado por uma flecha tranquilizante disparada de um arco totalmente puxado.")
            .defineInRange("tranqArrowTorpor", 25.0, 0.0, 10000.0);

    public static final ForgeConfigSpec.DoubleValue NARCOTIC_TORPOR = BUILDER
            .comment("Torpor aplicado por um narcótico dado a uma criatura inconsciente.")
            .defineInRange("narcoticTorpor", 40.0, 0.0, 10000.0);

    public static final ForgeConfigSpec.DoubleValue TAMING_BONUS_LEVEL_FRACTION = BUILDER
            .comment("Fração do nível que vira pontos extras numa domesticação com eficiência de 100%.")
            .defineInRange("tamingBonusLevelFraction", 0.5, 0.0, 10.0);

    public static final ForgeConfigSpec.DoubleValue MIN_OBEDIENCE = BUILDER
            .comment("Chance de uma criatura com afinidade zero obedecer a um comando. Com afinidade máxima, obedece sempre.")
            .defineInRange("minObedience", 0.6, 0.0, 1.0);

    public static final ForgeConfigSpec.BooleanValue WILD_SPAWN_ENABLED = BUILDER
            .comment("Se o mod repõe fauna selvagem em chunks já gerados. Desligar deixa a fauna só na geração do terreno.")
            .define("wildSpawnEnabled", true);

    public static final ForgeConfigSpec.IntValue WILD_SPAWN_INTERVAL_SECONDS = BUILDER
            .comment("Segundos entre duas tentativas de reposição de fauna por jogador.")
            .defineInRange("wildSpawnIntervalSeconds", 8, 5, 3600);

    public static final ForgeConfigSpec.IntValue WILD_SPAWN_MIN_DISTANCE = BUILDER
            .comment("Distância mínima do jogador para uma criatura nascer, para não aparecer à vista.")
            .defineInRange("wildSpawnMinDistance", 32, 8, 256);

    public static final ForgeConfigSpec.IntValue WILD_SPAWN_MAX_DISTANCE = BUILDER
            .comment("Distância máxima do jogador para uma criatura nascer. Acima da distância de simulação não nasce nada.")
            .defineInRange("wildSpawnMaxDistance", 112, 16, 512);

    public static final ForgeConfigSpec.IntValue WILD_SPAWN_DENSITY_RADIUS = BUILDER
            .comment("Raio em que a densidade de cada espécie é conferida contra o max_nearby do JSON da espécie.")
            .defineInRange("wildSpawnDensityRadius", 144, 16, 512);

    public static final ForgeConfigSpec.IntValue WILD_SPAWN_MAX_TOTAL = BUILDER
            .comment("Teto configurado antes da redução de 30%, somando as espécies no raio de densidade do jogador.")
            .defineInRange("wildSpawnMaxTotal", 72, 0, 200);

    public static final ForgeConfigSpec.IntValue FULL_DANGER_DISTANCE = BUILDER
            .comment("Distância do spawn do mundo em que criaturas selvagens já nascem com o nível máximo. No spawn, até 30% dele.")
            .defineInRange("fullDangerDistance", 300, 0, 1_000_000);

    public static final ForgeConfigSpec.BooleanValue STARTER_APEX_ENABLED = BUILDER
            .comment("Se um T-Rex mora sempre a menos de 300 blocos do spawn do mundo (volta três dias depois de morrer ou ser domesticado).")
            .define("starterApexEnabled", true);

    public static final ForgeConfigSpec.DoubleValue STIMULANT_TORPOR = BUILDER
            .comment("Torpor que um estimulante tira de uma criatura.")
            .defineInRange("stimulantTorpor", 150.0, 0.0, 10000.0);

    public static final ForgeConfigSpec.DoubleValue MUTATION_CHANCE = BUILDER
            .comment("Chance de cada tentativa de mutação numa cria (o ARK usa 2,5%).")
            .defineInRange("mutationChance", 0.025, 0.0, 1.0);

    public static final ForgeConfigSpec.IntValue MUTATION_ATTEMPTS = BUILDER
            .comment("Tentativas de mutação por cria.")
            .defineInRange("mutationAttempts", 3, 0, 10);

    public static final ForgeConfigSpec.DoubleValue HEALTH_GENE_CHANCE = BUILDER
            .comment("Chance de o gene de mutação de vida surgir numa cria de pais sem ele.")
            .defineInRange("healthGeneChance", 0.01, 0.0, 1.0);

    public static final ForgeConfigSpec.DoubleValue WILD_HEALTH_GENE_CHANCE = BUILDER
            .comment("Chance de uma criatura selvagem já carregar o gene de mutação de vida.")
            .defineInRange("wildHealthGeneChance", 0.05, 0.0, 1.0);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private ServerConfig() {
    }
}
