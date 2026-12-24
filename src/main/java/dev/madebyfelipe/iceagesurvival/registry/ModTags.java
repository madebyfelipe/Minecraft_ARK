package dev.madebyfelipe.iceagesurvival.registry;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/** Tags do mod referenciadas em código. As tags de espécie vêm dos JSONs e não passam por aqui. */
public final class ModTags {
    /** Vegetação e neve que os grandes animais atravessam quebrando ({@code body.plow_hardness}). */
    public static final TagKey<Block> PLOWABLE =
            TagKey.create(Registries.BLOCK, IceAgeSurvival.id("plowable"));

    /** Blocos quentes: aquecem a incubadora sem gastar combustível. */
    public static final TagKey<Block> HEAT_SOURCES =
            TagKey.create(Registries.BLOCK, IceAgeSurvival.id("heat_sources"));

    /** Apex: só se doma vencendo o desafio, depois de trazer a cabeça de outro da espécie. */
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> APEX =
            TagKey.create(Registries.ENTITY_TYPE, IceAgeSurvival.id("apex"));

    /** Esconderijo da camuflagem: folhas, mato, arbustos, neve fofa ({@code behavior.habits.camouflage}). */
    public static final TagKey<Block> UNDERGROWTH =
            TagKey.create(Registries.BLOCK, IceAgeSurvival.id("undergrowth"));

    /** Carne crua que o necrófago come do chão ({@code behavior.habits.scavenges}). */
    public static final TagKey<net.minecraft.world.item.Item> CARRION =
            TagKey.create(Registries.ITEM, IceAgeSurvival.id("carrion"));

    /** Lâminas que carneiam: machados, espadas e a faca de garra. */
    public static final TagKey<net.minecraft.world.item.Item> BLADES =
            TagKey.create(Registries.ITEM, IceAgeSurvival.id("blades"));

    /** Mato que rende fibra quando se arranca. */
    public static final TagKey<Block> FIBROUS =
            TagKey.create(Registries.BLOCK, IceAgeSurvival.id("fibrous"));

    /** Onde a flora do Cretáceo pega: terra, areia, cinza e os solos antigos dos barrancos. */
    public static final TagKey<Block> CRETACEOUS_SOIL =
            TagKey.create(Registries.BLOCK, IceAgeSurvival.id("cretaceous_soil"));

    /** Predadores: o sentinela avisa deles, e o necrófago não chega perto da carne com um deles ali. */
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> PREDATORS =
            TagKey.create(Registries.ENTITY_TYPE, IceAgeSurvival.id("predators"));

    /** Peixes vivos: o pescador os pega no bote ({@code behavior.habits.fishing}) e os caça na água. */
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> FISH =
            TagKey.create(Registries.ENTITY_TYPE, IceAgeSurvival.id("fish"));

    private ModTags() {
    }
}
