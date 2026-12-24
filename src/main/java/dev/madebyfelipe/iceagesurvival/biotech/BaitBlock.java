package dev.madebyfelipe.iceagesurvival.biotech;

import dev.madebyfelipe.iceagesurvival.config.ServerConfig;
import dev.madebyfelipe.iceagesurvival.core.biotech.Lure;
import dev.madebyfelipe.iceagesurvival.core.hunted.Wind;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Isca de cheiro: carne podre e glândula sobre folhas. O predador com fome que a sente ({@link Lure}) larga o que faz e
 * vem comer ({@code BaitGoal}). Com narcótico por cima (clique com ele na mão), cada bocada também seda.
 */
public class BaitBlock extends Block {
    /** Bocadas que já levou. */
    public static final IntegerProperty BITTEN = IntegerProperty.create("bitten", 0, Lure.BITES - 1);
    public static final BooleanProperty DRUGGED = BooleanProperty.create("drugged");
    /** Quantos dardos vale cada bocada com narcótico. */
    private static final double DOSE_IN_DARTS = 1.5;
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 5, 14);

    public BaitBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(BITTEN, 0).setValue(DRUGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BITTEN, DRUGGED);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return net.minecraft.world.phys.shapes.Shapes.empty();
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos,
                                  BlockPos otherPos) {
        return side == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (state.getValue(DRUGGED) || !held.is(ModItems.NARCOTIC.get())) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, state.setValue(DRUGGED, true));
            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8F, 0.9F);
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Um bicho abocanhou. Devolve se ainda sobrou isca. */
    public static boolean bite(Level level, BlockPos pos, PrehistoricCreature eater) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BaitBlock)) {
            return false;
        }
        if (state.getValue(DRUGGED)) {
            eater.addTorpor(ServerConfig.TRANQ_ARROW_TORPOR.get() * DOSE_IN_DARTS);
        }
        int bitten = state.getValue(BITTEN) + 1;
        if (bitten >= Lure.BITES) {
            level.destroyBlock(pos, false, eater);
            return false;
        }
        level.setBlockAndUpdate(pos, state.setValue(BITTEN, bitten));
        return true;
    }

    /** O fedor sai no rumo do vento: dá para ver para que lado ele leva. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) != 0) {
            return;
        }
        double heading = Math.toRadians(Wind.heading(level.getGameTime()));
        double speed = 0.05 * Wind.strength(level.getGameTime(), level.isRaining());
        level.addParticle(state.getValue(DRUGGED) ? ParticleTypes.MYCELIUM : ParticleTypes.SMOKE,
                pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.35, pos.getZ() + 0.3 + random.nextDouble() * 0.4,
                -Math.sin(heading) * speed, 0.015, Math.cos(heading) * speed);
    }
}
