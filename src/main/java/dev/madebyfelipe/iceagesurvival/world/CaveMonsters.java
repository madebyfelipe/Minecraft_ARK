package dev.madebyfelipe.iceagesurvival.world;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;

/**
 * No Cretáceo a superfície é dos dinossauros, de dia e de noite; os monstros do Minecraft vivem embaixo da terra (D71).
 * Vale para quem nasce sozinho: gerador, ovo e comando continuam como sempre. O fantasma e a patrulha de saqueadores,
 * que só existem na superfície, não vêm.
 */
public final class CaveMonsters {
    public static final TagKey<Biome> CRETACEOUS = TagKey.create(Registries.BIOME, IceAgeSurvival.id("cretaceous"));
    /** Terra que precisa haver por cima: menos que isto ainda é barranco ou boca de caverna. */
    public static final int ROOF = 6;

    private CaveMonsters() {
    }

    /** Se um monstro pode nascer sozinho aqui. */
    public static boolean allowed(ServerLevelAccessor level, BlockPos pos) {
        // As folhas não contam: debaixo da copa ainda é superfície.
        return !level.getBiome(pos).is(CRETACEOUS)
                || pos.getY() <= level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) - ROOF;
    }

    private static boolean onItsOwn(MobSpawnType type) {
        return type == MobSpawnType.NATURAL || type == MobSpawnType.CHUNK_GENERATION || type == MobSpawnType.PATROL;
    }

    public static void onPosition(MobSpawnEvent.PositionCheck event) {
        if (event.getEntity().getType().getCategory() == MobCategory.MONSTER && onItsOwn(event.getSpawnType())
                && !allowed(event.getLevel(), event.getEntity().blockPosition())) {
            event.setResult(Event.Result.DENY);
        }
    }

    /** Fantasma e patrulha não passam pela checagem de posição. */
    public static void onFinalize(MobSpawnEvent.FinalizeSpawn event) {
        if (event.getEntity().getType().getCategory() == MobCategory.MONSTER && onItsOwn(event.getSpawnType())
                && !allowed(event.getLevel(), event.getEntity().blockPosition())) {
            event.setSpawnCancelled(true);
        }
    }
}
