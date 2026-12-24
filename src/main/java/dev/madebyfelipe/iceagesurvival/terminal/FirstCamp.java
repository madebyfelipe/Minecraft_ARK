package dev.madebyfelipe.iceagesurvival.terminal;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * O posto do começo: um terminal aceso ao lado de onde o mundo começa, uma vez por mundo, num pedaço de chão que ainda é
 * da mata. É onde se nasce e onde se volta enquanto não se liga outro.
 */
public final class FirstCamp {
    public static final ResourceLocation TEMPLATE = IceAgeSurvival.id("field_post");
    private static final int SEARCH = 48;
    private static final int MAX_SLOPE = 2;
    /** Nasce-se de frente para a tela, e não a dez blocos dela, em cima de uma árvore. */
    private static final int SPAWN_RADIUS = 0;

    private FirstCamp() {
    }

    static void register(IEventBus events) {
        events.addListener(FirstCamp::onServerStarted);
    }

    private static void onServerStarted(ServerStartedEvent event) {
        if (event.getServer() instanceof GameTestServer) {
            return;
        }
        TerminalRecords records = TerminalRecords.get(event.getServer());
        if (records.camp() == null) {
            BlockPos base = raise(event.getServer().overworld(), event.getServer().overworld().getSharedSpawnPos());
            if (base != null) {
                records.camp(base);
            }
        }
    }

    /** Ergue o posto perto dali e muda o começo do mundo para a frente dele; devolve a base do terminal, ou nulo. */
    @Nullable
    public static BlockPos raise(ServerLevel level, BlockPos around) {
        Optional<StructureTemplate> template = level.getStructureManager().get(TEMPLATE);
        if (template.isEmpty()) {
            return null;
        }
        Vec3i size = template.get().getSize();
        List<BlockPos> corners = BlockPos.betweenClosedStream(-SEARCH, 0, -SEARCH, SEARCH, 0, SEARCH)
                .filter(pos -> pos.getX() % 3 == 0 && pos.getZ() % 3 == 0)
                .map(pos -> around.offset(pos.getX() - size.getX() / 2, 0, pos.getZ() - size.getZ() / 2))
                .sorted(Comparator.comparingDouble(pos -> pos.distSqr(around))).toList();
        for (BlockPos corner : corners) {
            Integer ground = ground(level, corner, size);
            if (ground != null) {
                return place(level, template.get(), corner.atY(ground));
            }
        }
        return null;
    }

    /** A altura do chão deste canto, se ali é mata sem água, quase plana e sem nada feito por gente. */
    @Nullable
    private static Integer ground(ServerLevel level, BlockPos corner, Vec3i size) {
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int x = 0; x < size.getX(); x += 2) {
            for (int z = 0; z < size.getZ(); z += 2) {
                int cx = corner.getX() + x;
                int cz = corner.getZ() + z;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz) - 1;
                BlockState top = level.getBlockState(new BlockPos(cx, y, cz));
                if (!top.is(BlockTags.DIRT) && !top.is(BlockTags.SAND) && !top.is(BlockTags.BASE_STONE_OVERWORLD)) {
                    return null;
                }
                lowest = Math.min(lowest, y);
                highest = Math.max(highest, y);
            }
        }
        return highest - lowest > MAX_SLOPE ? null : Integer.valueOf(lowest);
    }

    @Nullable
    private static BlockPos place(ServerLevel level, StructureTemplate template, BlockPos corner) {
        Vec3i size = template.getSize();
        // Abre a clareira: o que a mata pôs em cima do posto sai, do chão dele até um pouco acima do telhado.
        BlockPos.betweenClosed(corner.above(), corner.offset(size.getX() - 1, size.getY() + 1, size.getZ() - 1))
                .forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_CLIENTS));
        StructurePlaceSettings settings = new StructurePlaceSettings();
        template.placeInWorld(level, corner, corner, settings, level.random, Block.UPDATE_ALL);
        // O que caiu das plantas arrancadas não fica espalhado no chão do posto.
        level.getEntitiesOfClass(ItemEntity.class, new AABB(corner, corner.offset(size)).inflate(3.0)).forEach(ItemEntity::discard);
        for (StructureTemplate.StructureBlockInfo info
                : template.filterBlocks(corner, settings, FieldTerminals.BLOCK.get())) {
            if (info.state().getValue(FieldTerminalBlock.HALF) == DoubleBlockHalf.LOWER) {
                Direction facing = info.state().getValue(FieldTerminalBlock.FACING);
                level.setDefaultSpawnPos(info.pos().relative(facing, 3), facing.getOpposite().toYRot());
                level.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(SPAWN_RADIUS, level.getServer());
                return info.pos();
            }
        }
        return null;
    }
}
