package dev.sinistergears;

import com.Polarice3.Goety.api.entities.ally.IServant;
import com.Polarice3.Goety.common.entities.ally.Summoned;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.Comparator;
import java.util.EnumSet;

/** Goety owns the command, allegiance, attack-target and guard-position state. */
public final class CorvidEntity extends Summoned implements FlyingAnimal {
    @Override public MobType getMobType() { return GearTypes.MOB; }

    private static final EntityDataAccessor<ItemStack> CARGO =
            SynchedEntityData.defineId(CorvidEntity.class, EntityDataSerializers.ITEM_STACK);
    private boolean overdriven;
    public int gatherRadius() { return overdriven ? 12 : 8; }
    private static final boolean HAS_PATROL = supportsPatrol();

    // Patrol routes were added between Goety 2.5.54 and 2.5.61.
    private static boolean supportsPatrol() {
        try {
            IServant.class.getMethod("isPatrolling");
            IServant.class.getMethod("clearPatrol");
            return true;
        } catch (NoSuchMethodException absent) {
            return false;
        }
    }

    public CorvidEntity(EntityType<? extends CorvidEntity> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl(this, 30, true);
        setNoGravity(true);
        setPathfindingMalus(BlockPathTypes.WATER, -1);
        setPathfindingMalus(BlockPathTypes.DANGER_FIRE, -1);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20)
                .add(Attributes.ARMOR, 4)
                .add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.ATTACK_KNOCKBACK, 0.3)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FLYING_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 16);
    }

    /** Reissue orders to the closest of the caster's birds, or wind a new one. */
    public static boolean summon(ServerLevel level, LivingEntity caster) {
        return summon(level, caster, false);
    }

    public static boolean summon(ServerLevel level, LivingEntity caster, boolean boosted) {
        HitResult hit = caster.pick(boosted ? 12 : 8, 1.0f, false);
        BlockPos station = hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
                && input(level, block.getBlockPos()) != null ? block.getBlockPos() : null;
        CorvidEntity bird = level.getEntitiesOfClass(CorvidEntity.class, caster.getBoundingBox().inflate(32),
                        c -> c.isAlive() && caster.getUUID().equals(c.getOwnerId()) && c.distanceToSqr(caster) <= 32 * 32)
                .stream().min(Comparator.comparingDouble(caster::distanceToSqr)).orElse(null);
        if (bird == null) {
            bird = SinisterGears.CORVID.get().create(level);
            if (bird == null) return false;
            // Try the four shoulders in turn, with room for both narrow mines and open workshops.
            boolean clear = false;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                bird.moveTo(caster.getX() + side.getStepX(), caster.getY(0.55),
                        caster.getZ() + side.getStepZ(), caster.getYRot(), 0);
                if (level.noCollision(bird)) {
                    clear = true;
                    break;
                }
            }
            if (!clear) return false;
            bird.setTrueOwner(caster);
            bird.finalizeSpawn(level, level.getCurrentDifficultyAt(bird.blockPosition()), MobSpawnType.MOB_SUMMONED, null, null);
            bird.setPersistenceRequired();
            if (!level.addFreshEntity(bird)) return false;
        }
        bird.overdriven = boosted;
        if (HAS_PATROL) bird.clearPatrol();
        bird.setCommandPos(null, true);
        bird.setPriorityTarget(null);
        bird.setPriorityTime(0);
        bird.setPriorityPos(null);
        bird.setFollowing();
        bird.getNavigation().stop();
        if (station != null) {
            bird.setBoundPos(station);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, station.getX() + 0.5, station.getY() + 1.15,
                    station.getZ() + 0.5, 9, 0.19, 0.12, 0.19, 0.01);
        }
        if (caster instanceof Player player) {
            player.displayClientMessage(station == null
                    ? Component.translatable("message.sinistergears.corvid.follow")
                    : Component.translatable("message.sinistergears.corvid.collect", station.getX(), station.getY(), station.getZ()), true);
        }
        bird.playSound(SoundEvents.SPYGLASS_USE, 0.9f, 1.6f);
        return true;
    }

    private static IItemHandler input(Level level, BlockPos position) {
        if (position == null || !level.hasChunkAt(position)) return null;
        BlockEntity be = level.getBlockEntity(position);
        return be == null ? null : be.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElse(null);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.05, true) {
            @Override public boolean canUse() { return !isStaying() && super.canUse(); }
            @Override public boolean canContinueToUse() { return !isStaying() && super.canContinueToUse(); }
        });
        goalSelector.addGoal(3, new GatherGoal());
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public void followGoal() {
        goalSelector.addGoal(5, new FollowOwnerGoal<>(this, 1.1, 4, 2));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanPassDoors(true);
        nav.setCanFloat(true);
        return nav;
    }

    @Override
    public void travel(Vec3 motion) {
        if (isControlledByLocalInstance()) {
            moveRelative(isInFluidType() ? 0.10f : getSpeed(), motion);
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(0.74));
        }
        calculateEntityAnimation(true);
    }

    @Override public boolean isFlying() { return !onGround(); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.COPPER_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SOUL_ESCAPE; }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(CARGO, ItemStack.EMPTY);
    }

    public ItemStack cargo() { return entityData.get(CARGO); }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        overdriven = tag.getBoolean("GearDrive");
        entityData.set(CARGO, ItemStack.of(tag.getCompound("CorvidCargo")));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (overdriven) tag.putBoolean("GearDrive", true);
        if (!cargo().isEmpty()) tag.put("CorvidCargo", cargo().save(new CompoundTag()));
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && !level().isClientSide && !cargo().isEmpty()) {
            spawnAtLocation(cargo());
            entityData.set(CARGO, ItemStack.EMPTY);
        }
        super.remove(reason);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player.getUUID().equals(getOwnerId()) && player.getItemInHand(hand).isEmpty() && !cargo().isEmpty()) {
            if (!level().isClientSide) {
                ItemHandlerHelper.giveItemToPlayer(player, cargo());
                entityData.set(CARGO, ItemStack.EMPTY);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    /** A real round trip. Never remove a drop on the strength of a remote inventory write. */
    private final class GatherGoal extends Goal {
        private ItemEntity pickup;
        private int chaseTicks;
        private int avoidId = -1;
        private int avoidUntil;

        GatherGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override public boolean canUse() {
            return getOwnerId() != null && isGuardingArea() && !isCommanded()
                    && !(HAS_PATROL && isPatrolling()) && getTarget() == null;
        }

        @Override public void stop() {
            pickup = null;
            navigation.stop();
        }

        @Override public void tick() {
            BlockPos base = getBoundPos();
            if (base == null) return;
            Vec3 center = Vec3.atCenterOf(base);
            if (pickup != null && (!eligible(pickup, center) || ++chaseTicks > 100)) {
                avoidId = pickup.getId();
                avoidUntil = tickCount + 100;
                pickup = null;
            }
            if (pickup == null && cargo().isEmpty() && tickCount % 12 == 0) {
                IItemHandler handler = input(level(), base);
                if (handler != null) {
                    pickup = level().getEntitiesOfClass(ItemEntity.class, new AABB(base).inflate(gatherRadius()),
                                    e -> eligible(e, center) && (e.getId() != avoidId || tickCount >= avoidUntil))
                            .stream().sorted(Comparator.comparingDouble(CorvidEntity.this::distanceToSqr))
                            .filter(e -> allowed(e) && spaceFor(handler, e.getItem()) > 0)
                            .findFirst().orElse(null);
                    chaseTicks = 0;
                }
            }
            if (pickup != null) {
                if (distanceToSqr(pickup) <= 1.7 && hasLineOfSight(pickup)) {
                    IItemHandler handler = input(level(), base);
                    int amount = handler != null && allowed(pickup) ? spaceFor(handler, pickup.getItem()) : 0;
                    if (amount > 0) {
                        ItemStack remaining = pickup.getItem().copy();
                        entityData.set(CARGO, remaining.split(amount));
                        if (remaining.isEmpty()) pickup.discard();
                        else pickup.setItem(remaining);
                        playSound(SoundEvents.TRIPWIRE_CLICK_ON, 0.55f, 1.2f);
                    }
                    pickup = null;
                    navigation.stop();
                } else if (chaseTicks % 8 == 0) {
                    navigation.moveTo(pickup.getX(), pickup.getY() + 0.3, pickup.getZ(), 0.95);
                }
                return;
            }
            if (distanceToSqr(center) > 3.24) {
                if (tickCount % 10 == 0) navigation.moveTo(center.x, center.y + 0.9, center.z, 1.0);
            } else if (!cargo().isEmpty() && tickCount % 10 == 0) {
                IItemHandler handler = input(level(), base);
                if (handler == null) return;
                ItemStack remaining = ItemHandlerHelper.insertItemStacked(handler, cargo().copy(), false);
                if (remaining.getCount() < cargo().getCount()) {
                    entityData.set(CARGO, remaining);
                    playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.65f, 1.4f);
                }
            }
        }

        private boolean eligible(ItemEntity e, Vec3 center) {
            return e.isAlive() && !e.hasPickUpDelay() && !e.getItem().isEmpty() && e.distanceToSqr(center) <= gatherRadius() * gatherRadius();
        }

        // ItemEntity.getOwner() exposes the thrower only, not the player reserved for pickup.
        private boolean allowed(ItemEntity drop) {
            CompoundTag data = new CompoundTag();
            drop.addAdditionalSaveData(data);
            return (!data.hasUUID("Owner") || data.getUUID("Owner").equals(getOwnerId()))
                    && (!data.hasUUID("Thrower") || data.getUUID("Thrower").equals(getOwnerId()));
        }

        private int spaceFor(IItemHandler handler, ItemStack stack) {
            return stack.getCount() - ItemHandlerHelper.insertItemStacked(handler, stack.copy(), true).getCount();
        }
    }
}
