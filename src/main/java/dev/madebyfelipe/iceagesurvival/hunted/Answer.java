package dev.madebyfelipe.iceagesurvival.hunted;

import dev.madebyfelipe.iceagesurvival.core.hunted.Commotion;
import dev.madebyfelipe.iceagesurvival.core.hunted.Wind;
import dev.madebyfelipe.iceagesurvival.core.spawn.WildSpawnRules;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import dev.madebyfelipe.iceagesurvival.species.SpawnProfile;
import dev.madebyfelipe.iceagesurvival.species.Species;
import dev.madebyfelipe.iceagesurvival.world.WildSpawner;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Quem responde ao alvoroço ({@link Commotion}): o predador solto mais perto do porte pedido, ou um que chega de longe,
 * de preferência por onde o vento leva o cheiro. Ruge de lá antes de vir: dá tempo de sumir, subir ou se preparar.
 */
final class Answer {
    /** Até onde um predador que já existe ouve a confusão. */
    private static final double HEARD = 112.0;
    private static final int NEAREST = 56;
    private static final int FARTHEST = 92;
    private static final int PLACES = 20;

    private Answer() {
    }

    /** Alguma coisa ouviu; nulo se não há quem venha neste lugar. {@code level}: o nível do maior companheiro, ou 0. */
    @Nullable
    static PrehistoricCreature come(ServerLevel level, Player player, double mass, int companionLevel) {
        PrehistoricCreature creature = resident(level, player, mass);
        if (creature == null) {
            creature = newcomer(level, player, mass, companionLevel);
        }
        if (creature != null) {
            creature.starve();
            creature.callAcross();
            follow(creature, player);
        }
        return creature;
    }

    /** Vem para onde ouviu; quem se cala e sai dali ainda escapa. */
    static void follow(PrehistoricCreature creature, Player player) {
        if (creature.getTarget() == null) {
            creature.awareness().hear(player.position(), player);
        }
    }

    @Nullable
    private static PrehistoricCreature resident(ServerLevel level, Player player, double mass) {
        return level.getEntitiesOfClass(PrehistoricCreature.class, player.getBoundingBox().inflate(HEARD, 48.0, HEARD),
                        creature -> !creature.isTame() && creature.isAlive() && !creature.isBaby() && !creature.isUnconscious()
                                && !creature.isCorpse() && !creature.isCarcass() && creature.getTarget() == null
                                && creature.nets() == 0 && WildSpawner.isCarnivore(level, creature.getType())
                                && !WildSpawner.isFlyer(level, creature.getType()) && creature.massTonnes() >= mass)
                .stream().min(Comparator.comparingDouble(creature -> creature.distanceToSqr(player))).orElse(null);
    }

    private record Place(BlockPos pos, EntityType<?> type, double score) {
    }

    @Nullable
    private static PrehistoricCreature newcomer(ServerLevel level, Player player, double mass, int companionLevel) {
        double heading = Wind.heading(level.getGameTime());
        Vec3 look = player.getLookAngle();
        List<Place> places = new ArrayList<>();
        for (int i = 0; i < PLACES; i++) {
            WildSpawnRules.Offset offset = WildSpawnRules.ringOffset(NEAREST, FARTHEST, level.random::nextLong);
            int x = player.getBlockX() + offset.x();
            int z = player.getBlockZ() + offset.z();
            EntityType<?> type = level.hasChunkAt(x, z) ? biggest(level, new BlockPos(x, player.getBlockY(), z), mass) : null;
            BlockPos pos = type == null ? null : WildSpawner.surfacePos(level, x, z, type);
            if (pos == null || !level.getWorldBorder().isWithinBounds(pos)
                    || !WildSpawner.canSpawnAt(level, type, pos, Species.of(level.registryAccess(), type).flatMap(Species::spawn).orElseThrow())) {
                continue;
            }
            double seen = (offset.x() * look.x + offset.z() * look.z) / Math.sqrt(offset.x() * offset.x() + offset.z() * offset.z());
            places.add(new Place(pos, type, Wind.downwind(heading, offset.x(), offset.z()) - 1.5 * Math.max(0.0, seen)));
        }
        places.sort(Comparator.comparingDouble(Place::score).reversed());
        for (Place place : places) {
            PrehistoricCreature creature = WildSpawner.spawn(level, place.type(), place.pos());
            if (creature != null) {
                // Responde quem se garante contra o companheiro que fez o barulho.
                if (creature.creatureLevel() < companionLevel) {
                    creature.setCreatureLevel(companionLevel);
                }
                return creature;
            }
        }
        return null;
    }

    /** Um predador deste bioma com esse porte; sem nenhum, o maior que houver acima do mínimo. */
    @Nullable
    private static EntityType<?> biggest(ServerLevel level, BlockPos pos, double mass) {
        var biome = level.getBiome(pos);
        List<EntityType<?>> fit = new ArrayList<>();
        EntityType<?> heaviest = null;
        double most = Commotion.LEAST_MASS;
        for (var holder : ModEntities.LAND_CREATURES) {
            EntityType<?> type = holder.get();
            Optional<Species> species = Species.of(level.registryAccess(), type);
            Optional<SpawnProfile> spawn = species.flatMap(Species::spawn);
            double weighs = species.flatMap(Species::mass).orElse(0.0);
            if (spawn.isEmpty() || !biome.is(spawn.get().biomes()) || weighs < Commotion.LEAST_MASS
                    || !WildSpawner.isCarnivore(level, type) || WildSpawner.isFlyer(level, type)) {
                continue;
            }
            if (weighs >= mass) {
                fit.add(type);
            }
            if (weighs >= most) {
                most = weighs;
                heaviest = type;
            }
        }
        return fit.isEmpty() ? heaviest : fit.get(level.random.nextInt(fit.size()));
    }
}
