package dev.sinistergears;

import com.Polarice3.Goety.common.items.ModTiers;
import com.Polarice3.Goety.common.items.equipment.FangedDaggerItem;
import com.Polarice3.Goety.config.MainConfig;
import com.Polarice3.Goety.utils.ModDamageSource;
import com.Polarice3.Goety.utils.SEHelper;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.behaviour.interaction.MovingInteractionBehaviour;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.kinetics.deployer.*;
import net.createmod.catnip.placement.IPlacementHelper;
import net.createmod.catnip.placement.PlacementHelpers;
import net.createmod.catnip.placement.PlacementOffset;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import java.util.*;
import java.util.function.Predicate;

@Mod.EventBusSubscriber(modid=SinisterGears.ID)
public final class HauntedDeployer extends DeployerBlock {
    private static final String LINK = "sinistergears.bound_hand";
    private static final ThreadLocal<MovementContext> IN_MOTION = new ThreadLocal<>();
    private static final int BANK = PlacementHelpers.register(new IPlacementHelper() {
        @Override public Predicate<ItemStack> getItemPredicate() {
            return s -> s.is(SinisterGears.HAND.get().asItem());
        }
        @Override public Predicate<BlockState> getStatePredicate() {
            return s -> s.is(SinisterGears.HAND.get());
        }
        @Override public PlacementOffset getOffset(Player player,Level level,BlockState state,BlockPos pos,BlockHitResult hit) {
            var face = state.getValue(FACING);
            var available = IPlacementHelper.orderedByDistanceExceptAxis(pos,hit.getLocation(),face.getAxis(),
                    side -> level.getBlockState(pos.relative(side)).canBeReplaced());
            if (available.isEmpty()) return PlacementOffset.fail();
            return PlacementOffset.success(pos.relative(available.get(0)),s -> s.setValue(FACING,face)
                    .setValue(AXIS_ALONG_FIRST_COORDINATE,state.getValue(AXIS_ALONG_FIRST_COORDINATE)));
        }
    });
    public HauntedDeployer(Properties props) { super(props); }

    static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            var hand = SinisterGears.HAND.get();
            MovementBehaviour.REGISTRY.register(hand, new Motion());
            MovingInteractionBehaviour.REGISTRY.register(hand, new DeployerMovingInteraction());
        });
    }
    @Override public BlockEntityType<? extends DeployerBlockEntity> getBlockEntityType() {
        return SinisterGears.HAND_BE.get();
    }
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit) {
        var placing = PlacementHelpers.get(BANK);
        var stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() && player.mayBuild() && placing.matchesItem(stack) && stack.getItem() instanceof BlockItem block) {
            var result = placing.getOffset(player,level,state,pos,hit).placeInWorld(level,block,player,hand,hit);
            if (result.consumesAction()) return result;
        }
        return super.use(state,level,pos,player,hand,hit);
    }
    @Override public void setPlacedBy(Level world,BlockPos pos,BlockState state,LivingEntity placer,ItemStack stack) {
        super.setPlacedBy(world,pos,state,placer,stack);
        if (!world.isClientSide && world.getBlockEntity(pos) instanceof Machine hand) {
            UUID id = placer instanceof Player p ? ownerOf(p) : null;
            hand.bind(id,placer instanceof ServerPlayer player && !(player instanceof FakePlayer)
                    ? player.getGameProfile().getName() : "");
        }
    }

    /** Create also gives ordinary deployers an owner's UUID. Only this machine is a proxy. */
    public static UUID ownerOf(Player player) {
        if (!(player instanceof FakePlayer)) return player.getUUID();
        if (!(player instanceof DeployerFakePlayer)) return null;
        var ctx = IN_MOTION.get();
        if (ctx != null && ctx.temporaryData == player && ctx.blockEntityData != null && ctx.blockEntityData.hasUUID("Owner"))
            player.getPersistentData().putUUID(LINK,ctx.blockEntityData.getUUID("Owner"));
        return player.getPersistentData().hasUUID(LINK) ? player.getPersistentData().getUUID(LINK) : null;
    }

    public static final class Machine extends DeployerBlockEntity {
        private String name = "";
        public Machine(BlockPos pos,BlockState state) { super(SinisterGears.HAND_BE.get(),pos,state); }
        private void bind(UUID id,String placer) {
            owner = id;
            name = placer;
            mark();
            setChanged();
            sendData();
        }
        public UUID boundOwner() { return owner; }
        private void mark() {
            if (player == null) return;
            if (owner == null) player.getPersistentData().remove(LINK);
            else player.getPersistentData().putUUID(LINK,owner);
        }
        @Override public void initialize() { super.initialize(); mark(); }
        @Override protected void activate() { mark(); super.activate(); }
        @Override protected Vec3 getMovementVector() {
            return Vec3.atLowerCornerOf(getBlockState().getValue(FACING).getNormal());
        }
        @Override protected Block getStressConfigKey() { return AllBlocks.DEPLOYER.get(); }
        @Override public void write(CompoundTag tag,boolean packet) {
            super.write(tag,packet);
            if (!name.isEmpty()) tag.putString("PactName",name);
        }
        @Override protected void read(CompoundTag tag,boolean packet) {
            super.read(tag,packet);
            name = tag.getString("PactName");
        }
        @Override public boolean addToGoggleTooltip(List<Component> lines,boolean sneaking) {
            super.addToGoggleTooltip(lines,sneaking);
            if (owner != null) lines.add(Component.translatable("court.sinistergears.bound",
                    name.isBlank() ? owner.toString().substring(0,8) : name).withStyle(ChatFormatting.AQUA));
            else lines.add(Component.translatable("court.sinistergears.unbound").withStyle(ChatFormatting.GRAY));
            return true;
        }
    }

    private static final class Motion extends DeployerMovementBehaviour {
        private void run(MovementContext ctx,Runnable work) {
            if (ctx.world.isClientSide) { work.run(); return; }
            var previous = IN_MOTION.get();
            IN_MOTION.set(ctx);
            try { work.run(); }
            finally {
                if (previous == null) IN_MOTION.remove();
                else IN_MOTION.set(previous);
            }
        }
        @Override public void visitNewPosition(MovementContext ctx,BlockPos pos) { run(ctx,() -> super.visitNewPosition(ctx,pos)); }
        @Override public void tick(MovementContext ctx) { run(ctx,() -> super.tick(ctx)); }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof DeployerFakePlayer hand)
                || !(event.getEntity().level() instanceof ServerLevel world)) return;
        UUID id = ownerOf(hand);
        if (id == null) return;
        // The sword and enchantments belong to the hand. Deposit through the master's Goety account.
        int base = SEHelper.getSoulGiven(event.getEntity());
        if (base <= 0) return;
        double bonus = SEHelper.SoulMultiply(hand,event.getSource());
        Item held = hand.getMainHandItem().getItem();
        if (ModDamageSource.physicalAttacks(event.getSource())
                && (held instanceof FangedDaggerItem || held instanceof TieredItem tiered && tiered.getTier() == ModTiers.DARK))
            bonus *= 1.5;
        int souls = (int)Math.min(Integer.MAX_VALUE, Math.floor(base*bonus)*Math.max(1,MainConfig.SoulTakenMultiplier.get()));
        if (souls <= 0) return;
        var master = world.getServer().getPlayerList().getPlayer(id);
        if (master == null) CourtRoll.get(world).defer(id,souls);
        else SEHelper.increaseSouls(master,souls);
    }
    @SubscribeEvent public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            int amount = CourtRoll.get(player.serverLevel()).collect(player.getUUID());
            if (amount > 0) SEHelper.increaseSouls(player,amount);
        }
    }
    @SubscribeEvent public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof CourtServant vassal && event.getLevel() instanceof ServerLevel world
                && !vassal.hired() && !CourtRoll.get(world).accepts(vassal.getOwnerId(),vassal.piece(),vassal.getUUID())) event.setCanceled(true);
    }
}
