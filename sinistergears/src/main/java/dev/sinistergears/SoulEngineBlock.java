package dev.sinistergears;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A stationary soul burner, with its one mechanical output pointing up. */
public final class SoulEngineBlock extends KineticBlock implements IBE<SoulEngineEntity> {
    private static final VoxelShape SHAPE = Shapes.or(box(0,0,0,16,11,16),
            box(1,11,1,15,14,15),box(5,14,5,11,16,11));

    public SoulEngineBlock(Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(BlockStateProperties.LIT);
    }
    @Override public VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx) {
        return SHAPE;
    }
    @Override public Direction.Axis getRotationAxis(BlockState state) { return Direction.Axis.Y; }
    @Override public boolean hasShaftTowards(LevelReader world,BlockPos pos,BlockState state,Direction face) {
        return face==Direction.UP;
    }
    @Override public Class<SoulEngineEntity> getBlockEntityClass() { return SoulEngineEntity.class; }
    @Override public BlockEntityType<SoulEngineEntity> getBlockEntityType() { return SinisterGears.ENGINE_BE.get(); }

    @Override public InteractionResult use(BlockState state,Level world,BlockPos pos,Player player,
                                           InteractionHand hand,BlockHitResult hit) {
        if (player.isSpectator() || player.isShiftKeyDown() || hand!=InteractionHand.MAIN_HAND
                || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (world.isClientSide) return InteractionResult.SUCCESS;
        return onBlockEntityUse(world,pos,engine -> engine.shift(player));
    }

    @Override public void animateTick(BlockState state,Level level,BlockPos pos,RandomSource random) {
        if (!state.getValue(BlockStateProperties.LIT) || random.nextInt(5)!=0) return;
        Direction side=Direction.Plane.HORIZONTAL.getRandomDirection(random);
        level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,pos.getX()+.5+side.getStepX()*.44,
                pos.getY()+.57,pos.getZ()+.5+side.getStepZ()*.44,side.getStepX()*.014,.024,side.getStepZ()*.014);
    }
}
