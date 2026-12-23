package dev.madebyfelipe.iceagesurvival.species;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Reprodução de uma espécie: a fêmea põe um ovo, chocado na incubadora. Sem o bloco {@code breeding} no JSON a espécie não se reproduz.
 *
 * @param incubationSeconds  tempo para o ovo chocar na incubadora
 * @param maturationSeconds  tempo de filhote até adulto
 * @param cooldownSeconds    espera da fêmea entre dois ovos
 */
public record BreedingProfile(int incubationSeconds, int maturationSeconds, int cooldownSeconds) {
    public static final Codec<BreedingProfile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(1, 86_400).optionalFieldOf("incubation_seconds", 600).forGetter(BreedingProfile::incubationSeconds),
            Codec.intRange(1, 864_000).optionalFieldOf("maturation_seconds", 3600).forGetter(BreedingProfile::maturationSeconds),
            Codec.intRange(0, 86_400).optionalFieldOf("cooldown_seconds", 1200).forGetter(BreedingProfile::cooldownSeconds)
    ).apply(instance, BreedingProfile::new));
}
