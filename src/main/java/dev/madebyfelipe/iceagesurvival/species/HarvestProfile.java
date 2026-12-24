package dev.madebyfelipe.iceagesurvival.species;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * O que o corpo rende na seringa. Bloco {@code harvest} do JSON; os materiais e a carne vêm da loot table da espécie.
 *
 * @param samples amostras biológicas de um adulto: quanto mais perigoso o bicho, mais
 */
public record HarvestProfile(int samples) {
    public static final HarvestProfile DEFAULT = new HarvestProfile(1);

    public static final Codec<HarvestProfile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(1, 1000).optionalFieldOf("samples", DEFAULT.samples()).forGetter(HarvestProfile::samples)
    ).apply(instance, HarvestProfile::new));
}
