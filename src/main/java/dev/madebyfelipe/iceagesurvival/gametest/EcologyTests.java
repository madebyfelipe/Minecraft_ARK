package dev.madebyfelipe.iceagesurvival.gametest;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.config.ServerConfig;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import dev.madebyfelipe.iceagesurvival.species.SpawnProfile;
import dev.madebyfelipe.iceagesurvival.species.Species;
import dev.madebyfelipe.iceagesurvival.world.WildSpawner;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class EcologyTests {
    private static final String EMPTY = "empty";

    @GameTest(template = EMPTY)
    public static void everyLandCreatureHasASpecies(GameTestHelper helper) {
        for (var creature : ModEntities.LAND_CREATURES) {
            helper.assertTrue(Species.of(helper.getLevel().registryAccess(), creature.get()).isPresent(),
                    "sem espécie: " + creature.getId());
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void everyLandCreatureSpawnsWithStats(GameTestHelper helper) {
        for (var creature : ModEntities.LAND_CREATURES) {
            LandCreature spawned = helper.spawnWithNoFreeWill(creature.get(), 1, 2, 1);
            helper.assertTrue(spawned.creatureLevel() >= 10, creature.getId() + " sem nível");
            helper.assertTrue(spawned.maxTorpor() > 0, creature.getId() + " sem torpor máximo");
            spawned.discard();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void herdMembersDefendEachOther(GameTestHelper helper) {
        LandCreature first = helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 1, 2, 1);
        LandCreature second = helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 1, 2, 1);
        Pig attacker = helper.spawnWithNoFreeWill(EntityType.PIG, 1, 2, 1);

        first.alertHerd(attacker);

        helper.assertTrue(second.getTarget() == attacker, "o outro tricerátopo não reagiu");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void groupDefenseDoesNotCrossSpeciesOrReachTamedOnes(GameTestHelper helper) {
        LandCreature trike = helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 1, 2, 1);
        LandCreature tamedTrike = helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 1, 2, 1);
        tamedTrike.tame(helper.makeMockSurvivalPlayer());
        LandCreature raptor = helper.spawnWithNoFreeWill(ModEntities.VELOCIRAPTOR.get(), 1, 2, 1);
        Pig attacker = helper.spawnWithNoFreeWill(EntityType.PIG, 1, 2, 1);

        trike.alertHerd(attacker);

        helper.assertTrue(raptor.getTarget() == null, "espécie diferente entrou na defesa");
        helper.assertTrue(tamedTrike.getTarget() == null, "tricerátopo domesticado entrou na defesa da manada selvagem");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void solitarySpeciesDoNotCallForHelp(GameTestHelper helper) {
        LandCreature first = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 1, 2, 1);
        LandCreature second = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 1, 2, 1);
        first.alertHerd(helper.spawnWithNoFreeWill(EntityType.PIG, 1, 2, 1));
        helper.assertTrue(second.getTarget() == null, "Inostrancevia solitário pediu ajuda");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void everyPredatorChoosesFightOrFlightBySize(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        // O Velociraptor fica de fora: pequeno, reage ao jogador como ameaça em vez de caçá-lo.
        for (var predator : List.of(ModEntities.VELOCIRAPTOR.get(), ModEntities.INOSTRANCEVIA.get(), ModEntities.ALLOSAURUS.get(),
                ModEntities.UTAHRAPTOR.get(), ModEntities.ALLOSAURUS.get(),
                ModEntities.SPINOSAURUS.get(), ModEntities.TYRANNOSAURUS.get())) {
            String name = EntityType.getKey(predator).toString();
            var wariness = Species.of(registries, predator).orElseThrow().behavior().orElseThrow().wariness()
                    .orElseThrow(() -> new AssertionError(name + " sem reação a outros carnívoros"));
            helper.assertTrue(!wariness.players(), name + " não deveria substituir sua agressão normal ao jogador");
            helper.assertTrue(wariness.chargeRadius() > 0 && wariness.fleeSpeed() > 0,
                    name + " precisa poder lutar ou fugir");
            helper.assertTrue(ModEntities.TYRANNOSAURUS.get().is(wariness.threats().orElseThrow()),
                    name + " não reconhece predadores como ameaça");
        }
        helper.succeed();
    }

    /**
     * O bloco {@code player} da cautela vale só contra o jogador: o herbívoro se incomoda com ele de bem mais perto,
     * e os números gerais (predadores e o resto) seguem os de sempre. Espécie sem o bloco trata o jogador como
     * qualquer ameaça (o Compsognathus).
     */
    @GameTest(template = EMPTY)
    public static void herbivoresAreGentlerWithThePlayerThanWithPredators(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (var herbivore : List.of(ModEntities.STEGOSAURUS.get(), ModEntities.STEGOSAURUS.get(),
                ModEntities.ANKYLOSAURUS.get(), ModEntities.BRONTOSAURUS.get(), ModEntities.TRICERATOPS.get(),
                ModEntities.TRICERATOPS.get())) {
            String name = EntityType.getKey(herbivore).toString();
            var wariness = Species.of(registries, herbivore).orElseThrow().behavior().orElseThrow().wariness()
                    .orElseThrow(() -> new AssertionError(name + " sem cautela"));
            var general = wariness.tuning(false);
            var player = wariness.tuning(true);
            helper.assertTrue(general.equals(wariness.tuning()), name + ": quem não é jogador usa os números gerais");
            helper.assertTrue(player.alertRadius() <= general.alertRadius() / 2.0,
                    name + " ainda se incomoda com o jogador a " + player.alertRadius());
            helper.assertTrue(player.chargeRadius() <= general.chargeRadius() && player.chargeChance() <= 0.02,
                    name + " investe contra o jogador de mais longe ou com mais frequência que o razoável");
            helper.assertTrue(wariness.reach() >= general.alertRadius(),
                    name + ": a varredura precisa cobrir também o raio contra predadores");
        }
        var compy = Species.of(registries, ModEntities.COMPSOGNATHUS.get()).orElseThrow().behavior().orElseThrow().wariness()
                .orElseThrow();
        helper.assertTrue(compy.tuning(true).equals(compy.tuning()), "sem o bloco player, o jogador é uma ameaça comum");
        helper.succeed();
    }

    /**
     * O jogador que chega colado num Estegossauro que já o notou leva primeiro o blefe de aviso, sem dano; quem
     * fica ali leva a investida de verdade depois (o blefe, o intervalo e então o golpe: nunca antes do tick 90).
     */
    @GameTest(template = "arena", batch = "ecology_warning", timeoutTicks = 260)
    public static void aPlayerGettingTooCloseIsWarnedBeforeTheCharge(GameTestHelper helper) {
        HuntTests.clearStrays(helper);
        LandCreature stego = helper.spawn(ModEntities.STEGOSAURUS.get(), 4, 0, 4);
        // Adulto e sem sorteio ao acaso: filhote por perto investiria sem aviso, e o sorteio raro também.
        stego.setAge(0);
        stego.getRandom().setSeed(7L);
        ServerPlayer player = PredatorTests.survivalPlayer(helper);
        // A uns 7 blocos da borda: dentro do alerta (11), fora do raio de investida (2,5): só o encara.
        player.moveTo(helper.absoluteVec(new Vec3(4.5, 0, 12.5)));
        float start = player.getHealth();
        helper.runAtTickTime(30, () -> player.moveTo(helper.absoluteVec(new Vec3(4.5, 0, 7.5))));
        helper.onEachTick(() -> {
            if (player.getHealth() < start) {
                helper.assertTrue(helper.getTick() >= 90,
                        "investiu de verdade, sem avisar, no tick " + helper.getTick());
                helper.succeed();
            }
        });
    }

    @GameTest(template = EMPTY)
    public static void spawnRuleAcceptsOpenGround(GameTestHelper helper) {
        BlockPos onFloor = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.assertTrue(SpawnPlacements.checkSpawnRules(ModEntities.TRICERATOPS.get(), helper.getLevel(),
                MobSpawnType.NATURAL, onFloor, helper.getLevel().random), "spawn recusado em chão firme a céu aberto");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void spawnRuleRejectsCoveredGround(GameTestHelper helper) {
        // Um bloco sólido logo acima equivale a uma caverna.
        helper.setBlock(1, 3, 1, Blocks.STONE);
        BlockPos onFloor = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.assertTrue(!SpawnPlacements.checkSpawnRules(ModEntities.TRICERATOPS.get(), helper.getLevel(),
                MobSpawnType.NATURAL, onFloor, helper.getLevel().random), "spawn aceito sob teto");
        helper.succeed();
    }

    // ---- Reposição de fauna ----

    @GameTest(template = EMPTY)
    public static void everySpawningSpeciesHasARepopulationBlock(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (var creature : ModEntities.LAND_CREATURES) {
            if (creature.get() == ModEntities.TITANOVENATOR.get()) {
                // O boss do endgame não nasce sozinho: a base militar o chama.
                helper.assertTrue(Species.of(registries, creature.get()).orElseThrow().spawn().isEmpty(),
                        "o boss virou fauna");
                continue;
            }
            SpawnProfile spawn = Species.of(registries, creature.get()).orElseThrow().spawn()
                    .orElseThrow(() -> new AssertionError("sem bloco spawn: " + creature.getId()));
            helper.assertTrue(spawn.weight() > 0, creature.getId() + " com peso zero");
            helper.assertTrue(spawn.maxNearby() > 0, creature.getId() + " sem teto de densidade");
            helper.assertTrue(spawn.groupMax() >= spawn.groupMin(), creature.getId() + " com grupo invertido");
            helper.assertTrue(spawn.maxNearby() >= spawn.groupMax(),
                    creature.getId() + " nasce em grupo maior que o próprio teto");
        }
        // A criatura de teste não nasce sozinha, nem na geração nem na reposição.
        helper.assertTrue(Species.of(registries, ModEntities.TEST_CREATURE.get()).orElseThrow().spawn().isEmpty(),
                "criatura de teste virou fauna");
        helper.succeed();
    }

    /** Num lote próprio: o raio da contagem (128) pegaria as criaturas dos testes vizinhos. */
    @GameTest(template = "arena", batch = "population_cap")
    public static void populationCapCountsEverySpeciesBeyondTheSpawnRing(GameTestHelper helper) {
        ServerPlayer player = PredatorTests.survivalPlayer(helper);
        player.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1, 2.5)));
        helper.assertTrue(WildSpawner.densityRadius() > ServerConfig.WILD_SPAWN_MAX_DISTANCE.get(),
                "o raio da contagem precisa passar de onde a reposição faz nascer");
        int before = WildSpawner.totalWildNearby(helper.getLevel(), player);
        helper.spawnWithNoFreeWill(ModEntities.VELOCIRAPTOR.get(), 4, 1, 4);
        helper.spawnWithNoFreeWill(ModEntities.TRICERATOPS.get(), 12, 1, 12);
        LandCreature tamed = helper.spawnWithNoFreeWill(ModEntities.INOSTRANCEVIA.get(), 8, 1, 8);
        tamed.tame(player);
        helper.assertTrue(WildSpawner.totalWildNearby(helper.getLevel(), player) == before + 2,
                "esperava contar os 2 selvagens (raptor e tricerátopo; a domesticada não conta), antes "
                        + before + ", agora "
                        + WildSpawner.totalWildNearby(helper.getLevel(), player));
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void repopulationRespectsTheBiomeOfTheSpecies(GameTestHelper helper) {
        // Só as espécies cuja tag inclui o bioma do lugar entram no sorteio.
        ServerPlayer player = PredatorTests.survivalPlayer(helper);
        var biome = helper.getLevel().getBiome(player.blockPosition());
        List<WildSpawner.Report> reports = WildSpawner.survey(helper.getLevel(), player);
        helper.assertTrue(!reports.isEmpty(), "nenhuma espécie no bioma do mundo de teste");
        for (WildSpawner.Report report : reports) {
            helper.assertTrue(biome.is(report.profile().biomes()), report.type() + " oferecida fora do bioma");
        }
        // O peso é o do bioma: o Espinossauro vale mais na beira d'água (spawn.favored) que longe dela.
        for (WildSpawner.Report report : reports) {
            helper.assertTrue(report.weight() == report.profile().weightIn(biome),
                    report.type() + " com peso " + report.weight() + " diferente do peso do bioma");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void repopulationSpawnsOnOpenGround(GameTestHelper helper) {
        // Tag de bioma que contém o bioma do gametest, para exercitar o caminho de posição
        // sem depender dos biomas do Cretáceo, que o mundo plano do teste não tem.
        SpawnProfile anywhere = new SpawnProfile(BiomeTags.IS_OVERWORLD, 10, 1, 1, 4, 0, 0, java.util.Optional.empty());
        BlockPos floor = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlockAndUpdate(floor.below(), Blocks.STONE.defaultBlockState());
        var type = ModEntities.COMPSOGNATHUS.get();

        helper.assertTrue(WildSpawner.canSpawnAt(helper.getLevel(), type, floor, anywhere),
                "posição de chão firme a céu aberto recusada pela reposição");
        helper.assertTrue(WildSpawner.spawnAt(helper.getLevel(), type, floor), "a reposição não fez nascer nada");

        LandCreature spawned = helper.getLevel().getEntitiesOfClass(LandCreature.class,
                new net.minecraft.world.phys.AABB(floor).inflate(2.0)).get(0);
        helper.assertTrue(spawned.creatureLevel() >= 10, "nasceu sem nível: " + spawned.creatureLevel());
        helper.assertTrue(!spawned.isTame(), "a reposição nasceu domesticada");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void repopulationRefusesTheWrongBiome(GameTestHelper helper) {
        SpawnProfile jungleOnly = new SpawnProfile(BiomeTags.IS_JUNGLE, 10, 1, 1, 4, 0, 0, java.util.Optional.empty());
        BlockPos floor = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.assertTrue(!WildSpawner.canSpawnAt(helper.getLevel(), ModEntities.INOSTRANCEVIA.get(), floor, jungleOnly),
                "a reposição aceitou um bioma fora da tag da espécie");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void repopulationFindsTheSurfaceOfTheColumn(GameTestHelper helper) {
        BlockPos floor = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos found = WildSpawner.surfacePos(helper.getLevel(), floor.getX(), floor.getZ(),
                ModEntities.INOSTRANCEVIA.get());
        helper.assertTrue(found != null, "não achou a superfície de uma coluna carregada");
        helper.assertTrue(found.getY() == floor.getY(), "superfície em " + found.getY() + ", chão em " + floor.getY());
        helper.succeed();
    }
}
