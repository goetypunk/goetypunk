package dev.sinistergears;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.common.util.FakePlayer;

/** A single-use socket at the point of death. The socket and the chessboard
 * may be several chunks apart. Never reconstruct the board from the socket. */
public final class EmptyCrown extends BaseEntityBlock {
    private static final VoxelShape OUTLINE=Block.box(1,0,1,15,12,15);
    public EmptyCrown(Properties props){super(props.pushReaction(PushReaction.BLOCK).noCollission());}
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext ctx){return OUTLINE;}
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.MODEL;}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Memory(pos,state);}

    static void leave(ServerLevel world,Horologist boss){
        var feet=boss.blockPosition();
        // Prefer the death tile. If the feet are inside a partial block or water,
        // try nearby air without destroying the floor, machinery or block entities.
        for(int pass=0;pass<2;pass++)for(BlockPos pos:BlockPos.withinManhattan(feet,3,3,3)){
            if(!world.hasChunkAt(pos) || !world.getWorldBorder().isWithinBounds(pos)
                    || world.isOutsideBuildHeight(pos) || !world.isEmptyBlock(pos)) continue;
            if(pass==0 && !world.getBlockState(pos.below()).isFaceSturdy(world,pos.below(),Direction.UP))continue;
            BlockPos tile=pos.immutable();
            if(world.setBlockAndUpdate(tile,SinisterGears.CROWN.get().defaultBlockState())
                    && world.getBlockEntity(tile) instanceof Memory memory){
                memory.anchor=boss.center();
                memory.revivals=boss.revivals();
                memory.side=boss.grand()?boss.south():null;
                memory.setChanged();
                world.playSound(null,tile,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,1.8f,.55f);
                return;
            }
        }
    }

    private static InteractionResult reject(Player player,String reason){
        player.displayClientMessage(Gambit.line(reason),true);
        return InteractionResult.CONSUME;
    }
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,
                                           InteractionHand hand,BlockHitResult hit){
        var heart=player.getItemInHand(hand);
        if(!heart.is(SinisterGears.HEART.get().asItem()))return InteractionResult.PASS;
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer actor) || actor instanceof FakePlayer || actor.isSpectator()
                || !(level.getBlockEntity(pos) instanceof Memory memory) || memory.anchor==null)
            return InteractionResult.FAIL;
        ServerLevel world=actor.serverLevel();
        var home=memory.anchor;
        if(world.getDifficulty()==Difficulty.PEACEFUL)return reject(actor,"peace");
        if(actor.distanceToSqr(home)>Horologist.RADIUS_SQ || !world.hasChunkAt(BlockPos.containing(home))
                || !world.getWorldBorder().isWithinBounds(BlockPos.containing(home)))return reject(actor,"crown_far");
        if(ArenaBook.get(world).busy(actor.getUUID())
                || !world.getEntitiesOfClass(Horologist.class,new AABB(home,home).inflate(88)).isEmpty())
            return reject(actor,"busy");
        Horologist next=Gambit.BOSS.get().create(world);
        if(next==null)return InteractionResult.FAIL;
        next.guise(4);
        next.hall(memory.side);
        if(!next.seat(home,actor))return reject(actor,"space");
        next.finalizeSpawn(world,world.getCurrentDifficultyAt(pos),MobSpawnType.MOB_SUMMONED,null,null);
        if(!world.addFreshEntity(next))return InteractionResult.FAIL;
        if(world.getBlockEntity(pos)!=memory || !world.removeBlock(pos,false)){
            next.discard();
            return InteractionResult.FAIL;
        }
        next.rekindle(actor,home,memory.revivals);
        if(!actor.getAbilities().instabuild)heart.shrink(1);
        return InteractionResult.CONSUME;
    }

    public static final class Memory extends BlockEntity {
        private Vec3 anchor;
        private int revivals;
        private Direction side;
        Memory(BlockPos pos,BlockState state){super(SinisterGears.CROWN_BE.get(),pos,state);}
        @Override protected void saveAdditional(CompoundTag tag){
            super.saveAdditional(tag);
            if(anchor==null)return;
            tag.putInt("CrownRevivals",revivals);
            tag.putDouble("BoardX",anchor.x);
            tag.putDouble("BoardY",anchor.y);
            tag.putDouble("BoardZ",anchor.z);
            if(side!=null)tag.putInt("South",side.get2DDataValue());
        }
        @Override public void load(CompoundTag tag){
            super.load(tag);
            revivals=Math.max(0,tag.getInt("CrownRevivals"));
            if(tag.contains("BoardY"))anchor=new Vec3(tag.getDouble("BoardX"),tag.getDouble("BoardY"),tag.getDouble("BoardZ"));
            side=tag.contains("South")?Direction.from2DDataValue(tag.getInt("South")):null;
        }
    }
}
