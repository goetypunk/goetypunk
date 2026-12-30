package dev.sinistergears;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraftforge.registries.RegistryObject;

import java.util.UUID;

import static dev.sinistergears.CourtPiece.SOLDIER;

/** A permanent ruin occupant. Shares the soldier's combat, shield and damage stages. */
public final class RuinSentry extends CourtServant implements Enemy {
    public static final RegistryObject<EntityType<RuinSentry>> TYPE =
            SinisterGears.ENTITIES.register("ruin_sentry", () ->
                    EntityType.Builder.<RuinSentry>of(RuinSentry::new, MobCategory.MONSTER)
                            .sized(SOLDIER.width, SOLDIER.height).clientTrackingRange(10).updateInterval(2)
                            .build(SinisterGears.id("ruin_sentry").toString()));

    public static void install() {}
    public static boolean isGuard(CourtServant servant) { return servant instanceof RuinSentry; }

    public static void place(WorldGenLevel level, BlockPos feet) {
        RuinSentry guard = TYPE.get().create(level.getLevel());
        if (guard == null) return;
        guard.moveTo(feet.getX()+.5, feet.getY(), feet.getZ()+.5, level.getRandom().nextFloat()*360f, 0);
        guard.yHeadRot = guard.yBodyRot = guard.getYRot();
        // Only fresh placements start damaged. Reloading must preserve subsequent wounds.
        // One independent continuous draw per new guard. No quantization to
        // damage bands, and never roll again while restoring a saved entity.
        float third=guard.getMaxHealth()/3f;
        guard.setHealth(third + level.getRandom().nextFloat()*third);
        level.addFreshEntity(guard);
    }

    private RuinSentry(EntityType<? extends RuinSentry> type, Level level) {
        super(type, level, SOLDIER);
        markSentry();
    }

    private void markSentry() {
        setHostile(true);
        setNatural(true);
        setHasLifespan(false);
        setPersistenceRequired();
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        markSentry();
    }

    // Keep CourtServant's BattleGoal. Replace Goety's owner orders and neutral targeting
    // hooks, including the target goal that setHostile would add again on each load.
    @Override public void ownerHurtGoals() {}
    @Override public void patrolGoal() {}
    @Override public void followGoal() {}
    @Override public void addTargetGoal() {}
    @Override public void targetRetaliateGoal() {
        targetSelector.addGoal(1, new HurtByTargetGoal(this, RuinSentry.class));
    }
    @Override public void targetSelectGoal() {
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public void setOwnerId(UUID owner) {}
    @Override public void setOwnerClientId(int id) {}
    @Override public void heal(float amount) {}
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    // Peaceful leaves the ruin occupied. The soldier rechecks canAttack on sword contact.
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean isAlliedTo(Entity other) {
        return other instanceof RuinSentry || super.isAlliedTo(other);
    }
    @Override public boolean canAttack(LivingEntity other) {
        return level().getDifficulty() != Difficulty.PEACEFUL && other != null
                && !(other instanceof RuinSentry) && super.canAttack(other);
    }
}
