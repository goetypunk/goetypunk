package dev.sinistergears;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public class LatheBlock extends KineticBlock implements IBE<LatheEntity> {
    private static final VoxelShape SHAPE = Shapes.or(box(0,0,0,16,12,16), box(2,12,2,14,16,14));
    public LatheBlock(Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.LIT);
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }
    @Override public Direction.Axis getRotationAxis(BlockState state) { return Direction.Axis.Y; }
    @Override public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face == Direction.DOWN;
    }
    @Override public Class<LatheEntity> getBlockEntityClass() { return LatheEntity.class; }
    @Override public BlockEntityType<LatheEntity> getBlockEntityType() { return SinisterGears.LATHE_BE.get(); }
    @Override public InteractionResult use(BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isSpectator() || player.getItemInHand(hand).getItem() instanceof com.Polarice3.Goety.api.items.magic.IWand) return InteractionResult.PASS;
        if (world.isClientSide) return InteractionResult.SUCCESS;
        return onBlockEntityUse(world, pos, be -> be.interact(player, player.getItemInHand(hand)));
    }
    @Override public boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override public int getAnalogOutputSignal(BlockState state, Level world, BlockPos pos) {
        LatheEntity be = getBlockEntity(world, pos);
        return be == null ? 0 : be.signal();
    }
}

