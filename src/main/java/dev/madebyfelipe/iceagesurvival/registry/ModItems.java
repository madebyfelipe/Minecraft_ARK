package dev.madebyfelipe.iceagesurvival.registry;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.item.CreatureEggItem;
import dev.madebyfelipe.iceagesurvival.item.TranqArrowItem;
import dev.madebyfelipe.iceagesurvival.item.TranqGunItem;
import dev.madebyfelipe.iceagesurvival.item.TranqRifleItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, IceAgeSurvival.MODID);

    public static final RegistryObject<ForgeSpawnEggItem> TEST_CREATURE_SPAWN_EGG = ITEMS.register(
            "test_creature_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.TEST_CREATURE, 0xB8D8E8, 0x4A6572, new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> INOSTRANCEVIA_SPAWN_EGG = ITEMS.register(
            "inostrancevia_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.INOSTRANCEVIA, 0xC49654, 0xF0EAD6, new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> TYRANNOSAURUS_SPAWN_EGG = ITEMS.register(
            "tyrannosaurus_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.TYRANNOSAURUS, 0x58683F, 0xB2AA80, new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> VELOCIRAPTOR_SPAWN_EGG = ITEMS.register(
            "velociraptor_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.VELOCIRAPTOR, 0x9A7B4F, 0x3E3226, new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> UTAHRAPTOR_SPAWN_EGG = ITEMS.register(
            "utahraptor_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.UTAHRAPTOR, 0x7A5A3A, 0xC9B38A, new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> SPINOSAURUS_SPAWN_EGG = ITEMS.register(
            "spinosaurus_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.SPINOSAURUS, 0x5B6B4E, 0xB04A2E, new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> ALLOSAURUS_SPAWN_EGG = ITEMS.register(
            "allosaurus_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.ALLOSAURUS, 0x8C3B2A, 0x2F2A26, new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> BRONTOSAURUS_SPAWN_EGG = ITEMS.register(
            "brontosaurus_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.BRONTOSAURUS, 0x6F7A6A, 0xA8A38D, new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> STEGOSAURUS_SPAWN_EGG = ITEMS.register(
            "stegosaurus_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.STEGOSAURUS, 0x8A6A3F, 0xC9A55A, new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> PTERANODON_SPAWN_EGG = ITEMS.register(
            "pteranodon_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.PTERANODON, 0x7E6958, 0xD5C8B0, new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> GALLIMIMUS_SPAWN_EGG = ITEMS.register(
            "gallimimus_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.GALLIMIMUS, 0x9C7B4E, 0xE0C89A, new Item.Properties()));
    public static final RegistryObject<ForgeSpawnEggItem> TRICERATOPS_SPAWN_EGG = ITEMS.register(
            "triceratops_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.TRICERATOPS, 0x6E5A3A, 0xB8432F, new Item.Properties()));
    public static final RegistryObject<ForgeSpawnEggItem> COMPSOGNATHUS_SPAWN_EGG = ITEMS.register(
            "compsognathus_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.COMPSOGNATHUS, 0x8E8A7C, 0xD9C27A, new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> ORNITHOLESTES_SPAWN_EGG = ITEMS.register(
            "ornitholestes_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.ORNITHOLESTES, 0x5B6B3A, 0xC9B98A, new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> BARYONYX_SPAWN_EGG = ITEMS.register(
            "baryonyx_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.BARYONYX, 0x55663F, 0xD8C9A0, new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> QUETZALCOATLUS_SPAWN_EGG = ITEMS.register(
            "quetzalcoatlus_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.QUETZALCOATLUS, 0x8A6E58, 0xC23B2E, new Item.Properties()));

    public static final RegistryObject<ForgeSpawnEggItem> OVIRAPTOR_SPAWN_EGG = ITEMS.register(
            "oviraptor_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.OVIRAPTOR, 0x5A4A32, 0xB59A5E, new Item.Properties()));
    public static final RegistryObject<ForgeSpawnEggItem> ANKYLOSAURUS_SPAWN_EGG = ITEMS.register(
            "ankylosaurus_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.ANKYLOSAURUS, 0x6B5B45, 0x3E3226, new Item.Properties()));
    /** Carvão e ocre dourado: a pele do Titanovenator. */
    public static final RegistryObject<ForgeSpawnEggItem> TITANOVENATOR_SPAWN_EGG = ITEMS.register(
            "titanovenator_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.TITANOVENATOR, 0x2E2E32, 0xC48A32, new Item.Properties()));
    public static final RegistryObject<ForgeSpawnEggItem> GIGANOTOSAURUS_SPAWN_EGG = ITEMS.register(
            "giganotosaurus_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.GIGANOTOSAURUS, 0x6B5A48, 0x9E3B2C, new Item.Properties()));

    /** Analisador de campo: escaneia as criaturas para a DINO FILE e abre o terminal com o manual. Todo jogador começa com um. */
    public static final RegistryObject<dev.madebyfelipe.iceagesurvival.item.AnalyzerItem> ANALYZER =
            ITEMS.register("analyzer", () -> new dev.madebyfelipe.iceagesurvival.item.AnalyzerItem(
                    new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    /** Receptor de Sinal: rádio de campo dos postos que aponta para a base militar. Achado nos baús dos postos. */
    public static final RegistryObject<dev.madebyfelipe.iceagesurvival.item.SignalReceiverItem> SIGNAL_RECEIVER =
            ITEMS.register("signal_receiver", () -> new dev.madebyfelipe.iceagesurvival.item.SignalReceiverItem(
                    new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    /** Dente serrilhado do Giganotosaurus: o que a carcaça dele deixa (a espada saiu do jogo; o dente ficou). */
    public static final RegistryObject<Item> SERRATED_TOOTH = ITEMS.register("serrated_tooth",
            () -> new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC)));

    /** Soro do Titanovenator: dado a uma criatura sua, mais ataque, mais vida e a mordida que sangra. */
    public static final RegistryObject<dev.madebyfelipe.iceagesurvival.item.TitanSerumItem> TITAN_SERUM =
            ITEMS.register("titan_serum", () -> new dev.madebyfelipe.iceagesurvival.item.TitanSerumItem(
                    new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.EPIC)));
    /** Projetor de êxtase: congela por alguns segundos a criatura sob a mira. */
    public static final RegistryObject<dev.madebyfelipe.iceagesurvival.item.StasisProjectorItem> STASIS_PROJECTOR =
            ITEMS.register("stasis_projector", () -> new dev.madebyfelipe.iceagesurvival.item.StasisProjectorItem(
                    new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));

    /** Antídoto contra a peçonha da Oviraptor (mesa química). */

    /** Esterco do Anquilossauro ({@code species.dung}): aduba como farinha de osso. */
    public static final RegistryObject<Item> DUNG = ITEMS.register("dung",
            () -> new net.minecraft.world.item.BoneMealItem(new Item.Properties()));

    public static final RegistryObject<TranqArrowItem> TRANQ_ARROW =
            ITEMS.register("tranq_arrow", () -> new TranqArrowItem(new Item.Properties()));

    /** Dardo sedativo: pepita de ferro com narcótico. Munição do rifle e da besta de dardos. */
    public static final RegistryObject<Item> TRANQ_DART = simpleItem("tranq_dart");

    /** Rifle tranquilizante (tiro instantâneo, só o traçante): 8× o torpor da flecha (200) a cada 2,5 s — 80/s, o maior de todos, acima do arco Força V (62,5/s). */
    public static final RegistryObject<TranqRifleItem> TRANQ_RIFLE = ITEMS.register("tranq_rifle",
            () -> new TranqRifleItem(new Item.Properties().durability(400), 8.0, 50,
                    stack -> stack.is(TRANQ_DART.get()), net.minecraft.sounds.SoundEvents.FIREWORK_ROCKET_BLAST_FAR));

    /** Besta de dardos: 2× o torpor da flecha (50) a cada 2 s — 25/s, nunca acima do arco Força V; sem puxar e mais precisa. */
    public static final RegistryObject<TranqGunItem> TRANQ_CROSSBOW = ITEMS.register("tranq_crossbow",
            () -> new TranqGunItem(new Item.Properties().durability(326), 2.0, 4.0F, 0.6F, 40,
                    stack -> stack.is(TRANQ_DART.get()) || stack.is(TRANQ_ARROW.get()),
                    net.minecraft.sounds.SoundEvents.CROSSBOW_SHOOT));

    /** Rede de fibra: prende os animais até o porte de um homem. */
    public static final RegistryObject<dev.madebyfelipe.iceagesurvival.item.CaptureNetItem> CAPTURE_NET =
            ITEMS.register("capture_net", () -> new dev.madebyfelipe.iceagesurvival.item.CaptureNetItem(
                    new Item.Properties().stacksTo(16), dev.madebyfelipe.iceagesurvival.species.CaptureProfile.Net.LIGHT));
    /** Rede de contenção, de cabo de aço: a única que segura os grandes. */
    public static final RegistryObject<dev.madebyfelipe.iceagesurvival.item.CaptureNetItem> CONTAINMENT_NET =
            ITEMS.register("containment_net", () -> new dev.madebyfelipe.iceagesurvival.item.CaptureNetItem(
                    new Item.Properties().stacksTo(16), dev.madebyfelipe.iceagesurvival.species.CaptureProfile.Net.HEAVY));

    /** Fruta da árvore de fruta-negra; ingrediente do narcótico. */
    public static final RegistryObject<Item> BLACK_FRUIT = simpleItem("black_fruit");

    /** Dado a uma criatura inconsciente, aumenta o torpor sem causar dano. */
    public static final RegistryObject<Item> NARCOTIC = simpleItem("narcotic");

    public static final RegistryObject<BlockItem> BLACK_FRUIT_LEAVES =
            blockItem("black_fruit_leaves", ModBlocks.BLACK_FRUIT_LEAVES);

    public static final RegistryObject<BlockItem> INCUBATOR = blockItem("incubator", ModBlocks.INCUBATOR);
    public static final RegistryObject<BlockItem> CHEMISTRY_BENCH = blockItem("chemistry_bench", ModBlocks.CHEMISTRY_BENCH);
    public static final RegistryObject<BlockItem> TYRANNOSAURUS_HEAD = ITEMS.register("tyrannosaurus_head",
            () -> new BlockItem(ModBlocks.TYRANNOSAURUS_HEAD.get(), new Item.Properties().stacksTo(16)
                    .rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final RegistryObject<BlockItem> SPINOSAURUS_HEAD = ITEMS.register("spinosaurus_head",
            () -> new BlockItem(ModBlocks.SPINOSAURUS_HEAD.get(), new Item.Properties().stacksTo(16)
                    .rarity(net.minecraft.world.item.Rarity.RARE)));
    /** Fica no corpo da criatura domesticada que morreu; revive-a na mesa de reviver com um diamante. */
    public static final RegistryObject<dev.madebyfelipe.iceagesurvival.item.ImplantItem> IMPLANT = ITEMS.register(
            "implant", () -> new dev.madebyfelipe.iceagesurvival.item.ImplantItem(new Item.Properties()));

    /**
     * Legado do MC-19: a criogenia agora é só pelo menu da tecla O. Continua registrada para as cápsulas antigas dos
     * mundos não perderem a criatura; sem receita e fora da aba criativa, vira entrada da criogenia no inventário.
     */
    public static final RegistryObject<dev.madebyfelipe.iceagesurvival.item.CryoCapsuleItem> CRYO_CAPSULE =
            ITEMS.register("cryo_capsule",
                    () -> new dev.madebyfelipe.iceagesurvival.item.CryoCapsuleItem(new Item.Properties()));

    /** Ovo fecundado: espécie, genoma e dono do filhote. */
    public static final RegistryObject<CreatureEggItem> CREATURE_EGG =
            ITEMS.register("creature_egg", () -> new CreatureEggItem(new Item.Properties()));

    /** Dado a uma criatura, tira torpor: acorda uma criatura sua derrubada. Feito na mesa química. */
    public static final RegistryObject<Item> STIMULANT = simpleItem("stimulant");

    /** Muda: plante perto da base para ter fruta-negra sem sair procurando a árvore. */
    public static final RegistryObject<BlockItem> BLACK_FRUIT_SAPLING =
            blockItem("black_fruit_sapling", ModBlocks.BLACK_FRUIT_SAPLING);

    private ModItems() {
    }

    private static RegistryObject<Item> simpleItem(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties()));
    }

    private static RegistryObject<BlockItem> blockItem(String name, RegistryObject<? extends net.minecraft.world.level.block.Block> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    public static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(TEST_CREATURE_SPAWN_EGG);
            event.accept(INOSTRANCEVIA_SPAWN_EGG);
            event.accept(TYRANNOSAURUS_SPAWN_EGG);
            event.accept(VELOCIRAPTOR_SPAWN_EGG);
            event.accept(UTAHRAPTOR_SPAWN_EGG);
            event.accept(SPINOSAURUS_SPAWN_EGG);
            event.accept(ALLOSAURUS_SPAWN_EGG);
            event.accept(BRONTOSAURUS_SPAWN_EGG);
            event.accept(STEGOSAURUS_SPAWN_EGG);
            event.accept(PTERANODON_SPAWN_EGG);
            event.accept(COMPSOGNATHUS_SPAWN_EGG);
            event.accept(GALLIMIMUS_SPAWN_EGG);
            event.accept(TRICERATOPS_SPAWN_EGG);
            event.accept(ORNITHOLESTES_SPAWN_EGG);
            event.accept(BARYONYX_SPAWN_EGG);
            event.accept(QUETZALCOATLUS_SPAWN_EGG);
            event.accept(OVIRAPTOR_SPAWN_EGG);
            event.accept(ANKYLOSAURUS_SPAWN_EGG);
            event.accept(GIGANOTOSAURUS_SPAWN_EGG);
            event.accept(TITANOVENATOR_SPAWN_EGG);
        } else if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(TRANQ_ARROW);
            event.accept(TRANQ_DART);
            event.accept(TRANQ_CROSSBOW);
            event.accept(CAPTURE_NET);
            event.accept(CONTAINMENT_NET);
            event.accept(TRANQ_RIFLE);
        } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(BLACK_FRUIT);
            event.accept(DUNG);
            event.accept(STIMULANT);
            event.accept(NARCOTIC);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
        } else if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(INCUBATOR);
            event.accept(CHEMISTRY_BENCH);
            event.accept(TYRANNOSAURUS_HEAD);
            event.accept(SPINOSAURUS_HEAD);
            event.accept(SIGNAL_RECEIVER);
            event.accept(SERRATED_TOOTH);
            event.accept(TITAN_SERUM);
            event.accept(STASIS_PROJECTOR);
        } else if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(BLACK_FRUIT_LEAVES);
            event.accept(BLACK_FRUIT_SAPLING);
        }
    }
}
