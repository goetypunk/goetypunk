package dev.sinistergears;

import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public class ReliquaryBlock extends Block implements IBE<ReliquaryEntity> {
    private static final VoxelShape SHAPE = box(1,0,1,15,16,15);
    public ReliquaryBlock(Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.LIT);
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }
    @Override public Class<ReliquaryEntity> getBlockEntityClass() { return ReliquaryEntity.class; }
    @Override public BlockEntityType<ReliquaryEntity> getBlockEntityType() { return SinisterGears.RELIQUARY_BE.get(); }
    @Override public InteractionResult use(BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isSpectator() || player.getItemInHand(hand).getItem() instanceof com.Polarice3.Goety.api.items.magic.IWand) return InteractionResult.PASS;
        if (world.isClientSide) return InteractionResult.SUCCESS;
        return onBlockEntityUse(world, pos, be -> be.interact(player, player.getItemInHand(hand)));
    }
    @Override public boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override public int getAnalogOutputSignal(BlockState state, Level world, BlockPos pos) {
        ReliquaryEntity be = getBlockEntity(world, pos);
        return be == null ? 0 : be.signal();
    }
    @Override public void onRemove(BlockState state, Level world, BlockPos pos, BlockState next, boolean moving) {
        IBE.onRemove(state, world, pos, next);
    }
}

