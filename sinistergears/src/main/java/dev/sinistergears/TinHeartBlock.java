package dev.sinistergears;

import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

public final class TinHeartBlock extends BaseEntityBlock {
    public static final DirectionProperty FACE = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty GUIDE = IntegerProperty.create("guide",0,6);
    public static final ResourceLocation CORE = new ResourceLocation("goety","animation_core");
    private static final VoxelShape FRAME = box(1,0,1,15,16,15);
    public TinHeartBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(FACE, Direction.SOUTH).setValue(GUIDE,0));
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Heart(pos,state); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(FACE,GUIDE); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACE,c.getHorizontalDirection().getOpposite());
    }
    @Override public BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACE,r.rotate(s.getValue(FACE))); }
    @Override public BlockState mirror(BlockState s, Mirror m) { return rotate(s,m.getRotation(s.getValue(FACE))); }
    @Override public VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx) { return FRAME; }
    public static CourtPiece guide(BlockState state) {
        int index = state.getValue(GUIDE);
        return index == 0 ? null : CourtPiece.values()[index-1];
    }
    public static final class Heart extends BlockEntity {
        public Heart(BlockPos pos,BlockState state) { super(SinisterGears.HEART_BE.get(),pos,state); }
        @Override public AABB getRenderBoundingBox() { return new AABB(getBlockPos()).inflate(5); }
    }
    private static void tell(Player p,String key,Object... params) {
        if (!(p instanceof FakePlayer)) p.displayClientMessage(Component.translatable("court.sinistergears."+key,params)
                .withStyle(ChatFormatting.GOLD),true);
    }
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player actor,InteractionHand hand,BlockHitResult hit) {
        if (actor.isSpectator() || !actor.mayBuild()) return InteractionResult.PASS;
        ItemStack held = actor.getItemInHand(hand);
        boolean core = CORE.equals(ForgeRegistries.ITEMS.getKey(held.getItem()));
        boolean ledger = held.is(SinisterGears.BOOK.get());
        if (!core && !held.isEmpty() && !ledger) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel world)) return InteractionResult.SUCCESS;
        UUID owner = HauntedDeployer.ownerOf(actor);
        if (owner == null || (actor instanceof FakePlayer && !core)) return InteractionResult.PASS;
        if (!core && !ledger) {
            if (actor.isShiftKeyDown() || guide(state)==null || !CourtBlueprint.permitted(actor,guide(state))){
                do { state=state.cycle(GUIDE); }
                while(guide(state)!=null && !CourtBlueprint.permitted(actor,guide(state)));
                if(guide(state)==null && world.getBlockState(pos).getValue(GUIDE)==0){
                    tell(actor,"no_plans");
                    return InteractionResult.CONSUME;
                }
            }else state = state.setValue(FACE,state.getValue(FACE).getClockWise());
            world.setBlock(pos,state,Block.UPDATE_ALL);
            world.playSound(null,pos,SoundEvents.SPYGLASS_USE,SoundSource.BLOCKS,.5f,1.3f);
            if (guide(state) == null) {
                tell(actor,"off");
                return InteractionResult.CONSUME;
            }
            var plan = CourtFormation.of(guide(state));
            var fit = plan.test(world,pos,state.getValue(FACE));
            tell(actor,"guide",plan.piece.title(),fit.matched(),plan.cells.size());
            return InteractionResult.CONSUME;
        }
        var fit = CourtFormation.find(world,pos,state.getValue(FACE),guide(state));
        var plan = fit.plan();
        if(!CourtBlueprint.permitted(actor,plan.piece)){
            tell(actor,"unread",CourtBlueprint.of(plan.piece).getDescription());
            return InteractionResult.CONSUME;
        }
        if (!fit.complete()) {
            var cell = fit.missing();
            var delta = cell.at(pos,fit.front()).subtract(pos);
            tell(actor,"missing",plan.piece.title(),fit.matched(),plan.cells.size(),cell.material().getName(),delta.getX(),delta.getY(),delta.getZ());
            return InteractionResult.CONSUME;
        }
        CourtRoll roll = CourtRoll.get(world);
        CourtPiece kind = plan.piece;
        if (!roll.accepts(owner,kind,null)) {
            tell(actor,"limit",kind.title(),kind.limit);
            return InteractionResult.CONSUME;
        }
        if (ledger) {
            tell(actor,"ready",kind.title());
            return InteractionResult.CONSUME;
        }
        var parts = new LinkedHashMap<BlockPos,BlockState>();
        for (var c : plan.cells) {
            var at = c.at(pos,fit.front());
            BlockState old = world.getBlockState(at);
            if (!c.matches(old) || !world.mayInteract(actor,at) || !world.getWorldBorder().isWithinBounds(at)
                    // Plain Create cogs carry a kinetic block entity. Only accept that exact
                    // component on a W cell, never cased cogs, gearboxes, machines or storage.
                    || (old.hasBlockEntity() && !at.equals(pos) &&
                        c.material()!=com.simibubi.create.AllBlocks.COGWHEEL.get())) {
                tell(actor,"protected");
                return InteractionResult.CONSUME;
            }
            parts.put(at,old);
        }

        BlockPos feet = pos.above(plan.baseY).relative(fit.front().getOpposite(),plan.back);
        var servant = kind.type.get().create(world);
        if (servant == null) return InteractionResult.CONSUME;
        servant.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,fit.front().toYRot(),0);
        servant.setYHeadRot(fit.front().toYRot());
        if (!room(world,servant,parts.keySet())) {
            tell(actor,"space");
            return InteractionResult.CONSUME;
        }
        // Check every consumed position before touching a single block or the catalyst.
        for (var part : parts.entrySet()) {
            if (MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(world,part.getKey(),part.getValue(),actor))) {
                tell(actor,"protected");
                return InteractionResult.CONSUME;
            }
        }
        if (parts.entrySet().stream().anyMatch(e -> world.getBlockState(e.getKey()) != e.getValue())) return InteractionResult.CONSUME;
        servant.setOwnerId(owner);
        if (world.getPlayerByUUID(owner) instanceof ServerPlayer player) servant.setTrueOwner(player);
        servant.finalizeSpawn(world,world.getCurrentDifficultyAt(feet),MobSpawnType.MOB_SUMMONED,null,null);
        servant.setFollowing();
        servant.setPersistenceRequired();
        if (!roll.accepts(owner,kind,null) || !world.addFreshEntity(servant)) {
            tell(actor,"blocked");
            return InteractionResult.CONSUME;
        }
        List<BlockPos> changed = new ArrayList<>();
        for (BlockPos at : parts.keySet()) {
            if (!world.setBlock(at,Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_KNOWN_SHAPE)) {
                servant.discard();
                for (var previous : changed) world.setBlock(previous,parts.get(previous),Block.UPDATE_ALL);
                tell(actor,"blocked");
                return InteractionResult.CONSUME;
            }
            changed.add(at);
        }
        if (actor instanceof FakePlayer || !actor.getAbilities().instabuild) held.shrink(1);
        for (var at : changed) {
            world.updateNeighborsAt(at,parts.get(at).getBlock());
            // Deferred shape updates detach neighbouring panes/rails after the whole frame is gone.
            world.getBlockState(at).updateNeighbourShapes(world,at,Block.UPDATE_ALL);
            world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,at.getX()+.5,at.getY()+.5,at.getZ()+.5,3,.24,.25,.24,.024);
        }
        world.playSound(null,pos,SoundEvents.IRON_GOLEM_REPAIR,SoundSource.BLOCKS,.9f,.65f);
        world.playSound(null,pos,SoundEvents.BELL_RESONATE,SoundSource.BLOCKS,.8f,1.15f);
        tell(actor,"awakened",kind.title());
        return InteractionResult.CONSUME;
    }

    private static boolean room(ServerLevel level, CourtServant servant, Set<BlockPos> consumed) {
        AABB box = servant.getBoundingBox().deflate(.001);
        if (!level.getWorldBorder().isWithinBounds(box)) return false;
        if (!level.getEntitiesOfClass(LivingEntity.class,box,e -> e.isAlive() && !e.isSpectator()).isEmpty()) return false;
        for (var p : BlockPos.betweenClosed(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ))) {
            if (consumed.contains(p)) continue;
            if (!level.hasChunkAt(p)) return false;
            VoxelShape shape = level.getBlockState(p).getCollisionShape(level,p);
            if (!shape.isEmpty() && Shapes.joinIsNotEmpty(shape.move(p.getX(),p.getY(),p.getZ()),Shapes.create(box),BooleanOp.AND))
                return false;
        }
        return true;
    }
}
