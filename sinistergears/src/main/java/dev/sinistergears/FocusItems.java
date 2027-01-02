package dev.sinistergears;

import com.Polarice3.Goety.api.magic.SpellType;
import com.Polarice3.Goety.common.enchantments.ModEnchantments;
import com.Polarice3.Goety.common.items.magic.MagicFocus;
import com.Polarice3.Goety.common.magic.Spell;
import com.Polarice3.Goety.common.magic.SpellStat;
import com.Polarice3.Goety.utils.MobUtil;
import com.Polarice3.Goety.utils.WandUtil;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

public final class FocusItems {
    private FocusItems() {}

    public static final RegistryObject<Item> ESCAPEMENT_WAND = SinisterGears.ITEMS.register(
            "escapement_wand", EscapementWand::new);

    public static final RegistryObject<Item> CORVID_FOCUS = SinisterGears.ITEMS.register(
            "corvid_focus", () -> new MagicFocus(new CorvidSpell()));
    public static final RegistryObject<Item> FLYWHEEL_FOCUS = SinisterGears.ITEMS.register(
            "flywheel_focus", () -> new MagicFocus(new FlywheelSpell()));
    public static final RegistryObject<Item> POLARITY_FOCUS = SinisterGears.ITEMS.register(
            "polarity_focus", () -> new MagicFocus(new PolaritySpell()));

    public static final RegistryObject<Item> REGENT_FOCUS = SinisterGears.ITEMS.register(
            "regent_focus", () -> new MagicFocus(new RegentSpell.Edict()));
    public static final RegistryObject<Item> CASTLE_FOCUS = SinisterGears.ITEMS.register(
            "castle_focus", () -> new MagicFocus(new RegentSpell.Exchange()));
    public static final RegistryObject<Item> GUARD_FOCUS = SinisterGears.ITEMS.register(
            "guard_focus", () -> new MagicFocus(new RegentSpell.Guard()));

    /** Load the deferred entries before Forge fires the item registry event. */
    public static void register() {}

    // Goety indexes cooldowns by spell identity. Each focus retains a single, stateless spell.
    private static final class CorvidSpell extends Spell {
        @Override public int defaultSoulCost() { return 16; }
        @Override public int defaultCastDuration() { return 20; }
        @Override public int defaultSpellCooldown() { return 60; }
        @Override public SpellType getSpellType() { return GearTypes.SPELL; }
        @Override public SoundEvent CastingSound() { return SoundEvents.EVOKER_PREPARE_SUMMON; }

        @Override
        public void SpellResult(ServerLevel level, LivingEntity caster, ItemStack wand, SpellStat stats) {
            if (CorvidEntity.summon(level, caster, rightStaff(wand))) {
                playSound(level, caster, SoundEvents.CHAIN_PLACE, 0.65f, 1.6f);
                level.sendParticles(ParticleTypes.SOUL, caster.getX(), caster.getY(0.75), caster.getZ(),
                        7, 0.3, 0.22, 0.3, 0.02);
            } else {
                playSound(level, caster, SoundEvents.CHAIN_BREAK, 0.5f, 0.65f);
                level.sendParticles(ParticleTypes.SMOKE, caster.getX(), caster.getY(0.75), caster.getZ(),
                        5, 0.3, 0.05, 0.3, 0.01);
            }
        }
    }

    private static final class FlywheelSpell extends Spell {
        @Override public int defaultSoulCost() { return 12; }
        @Override public int defaultCastDuration() { return 10; }
        @Override public int defaultSpellCooldown() { return 40; }
        @Override public SpellType getSpellType() { return GearTypes.SPELL; }
        @Override public SoundEvent CastingSound() { return SoundEvents.GRINDSTONE_USE; }

        @Override
        public SpellStat defaultStats() {
            return super.defaultStats().setPotency(6).setRange(8).setRadius(4.0);
        }

        @Override
        public List<Enchantment> acceptedEnchantments() {
            return List.of(ModEnchantments.POTENCY.get(), ModEnchantments.RADIUS.get());
        }

        @Override
        public void SpellResult(ServerLevel level, LivingEntity caster, ItemStack wand, SpellStat stats) {
            Vec3 center = caster.getBoundingBox().getCenter();
            float speed = 0;
            if (caster.pick(Mth.clamp(stats.getRange(), 1, 16), 1, false) instanceof BlockHitResult hit
                    && hit.getType() == HitResult.Type.BLOCK
                    && level.getBlockEntity(hit.getBlockPos()) instanceof KineticBlockEntity machine
                    && machine.getSpeed() != 0) {
                speed = machine.getSpeed();
                center = outsideFace(hit);
                FocusEffects.arc(level, caster.getEyePosition(), center, false);
            }

            float drive = Math.min(1, Math.abs(speed) / 128f);
            double radius = Mth.clamp(stats.getRadius()
                    + WandUtil.getLevels(ModEnchantments.RADIUS.get(), caster) * 0.5 + drive, 1, 8);
            float damage = (stats.getPotency() + WandUtil.getPotencyLevel(caster)
                    + drive * 6 + (rightStaff(wand) ? 2 : 0)) * WandUtil.damageMultiply();
            AABB area = new AABB(center, center).inflate(radius);
            for (LivingEntity enemy : level.getEntitiesOfClass(LivingEntity.class, area, e -> e instanceof Enemy)) {
                if (enemy == caster || !enemy.isAlive() || !MobUtil.canAttack(caster, enemy)
                        || enemy.getBoundingBox().distanceToSqr(center) > radius * radius
                        || !clearLine(level, caster, center, enemy.getBoundingBox().getCenter())) continue;
                if (enemy.hurt(level.damageSources().indirectMagic(caster, caster), damage)) {
                    enemy.knockback(0.78 + drive * 0.55, center.x - enemy.getX(), center.z - enemy.getZ());
                    level.sendParticles(ParticleTypes.SWEEP_ATTACK, enemy.getX(), enemy.getY(0.55), enemy.getZ(),
                            1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            FocusEffects.rotor(level, center, radius, speed < 0 ? -1 : 1);
            level.playSound(null, center.x, center.y, center.z, SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.PLAYERS, 1, 0.9f + 0.55f * drive);
            level.playSound(null, center.x, center.y, center.z, SoundEvents.IRON_TRAPDOOR_CLOSE,
                    SoundSource.PLAYERS, 0.5f, 1.15f + 0.6f * drive);
        }
    }

    private static final class PolaritySpell extends Spell {
        @Override public int defaultSoulCost() { return 3; }
        @Override public int defaultCastDuration() { return 6; }
        @Override public int defaultSpellCooldown() { return 16; }
        @Override public SpellType getSpellType() { return GearTypes.SPELL; }
        @Override public SoundEvent CastingSound() { return SoundEvents.LODESTONE_COMPASS_LOCK; }
        @Override public SpellStat defaultStats() { return super.defaultStats().setRange(8); }
        @Override public List<Enchantment> acceptedEnchantments() { return List.of(ModEnchantments.RANGE.get()); }

        @Override
        public void SpellResult(ServerLevel level, LivingEntity caster, ItemStack wand, SpellStat stats) {
            int range = Mth.clamp(stats.getRange() + WandUtil.getRangeLevel(caster)
                    + (rightStaff(wand) ? 2 : 0), 2, 16);
            boolean eject = isShifting(caster);
            Vec3 target = caster.position().add(0, 0.4, 0);
            if (eject) {
                HitResult aim = caster.pick(range, 1, false);
                target = aim instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                        ? outsideFace(hit) : aim.getLocation();
                FocusEffects.arc(level, caster.getEyePosition(), target, true);
            }

            int moved = 0;
            for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, caster.getBoundingBox().inflate(range))) {
                if (!drop.isAlive() || drop.hasPickUpDelay() || drop.noPhysics || drop.isNoGravity()
                        || drop.distanceToSqr(caster) > range * range) continue;
                Vec3 offset = target.subtract(drop.position());
                if (offset.lengthSqr() < 0.16 || !caster.hasLineOfSight(drop) || !movableBy(drop, caster)) continue;
                drop.setDeltaMovement(launchVelocity(offset));
                drop.hasImpulse = true;
                drop.hurtMarked = true;
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, drop.getX(), drop.getY(0.5), drop.getZ(),
                        3, 0.09, 0.09, 0.09, 0.05);
                if (++moved == 32) break;
            }
            level.sendParticles(eject ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.SOUL_FIRE_FLAME,
                    target.x, target.y, target.z, 10, 0.23, 0.15, 0.23, 0.03);
            playSound(level, caster, SoundEvents.TRIDENT_RETURN, 0.75f, eject ? 1.4f : 0.8f);
        }

        private static boolean movableBy(ItemEntity drop, LivingEntity caster) {
            // In 1.20.1 getOwner() exposes the thrower, not the restricted pickup UUID.
            CompoundTag data = new CompoundTag();
            drop.addAdditionalSaveData(data);
            return (!data.hasUUID("Owner") || caster.getUUID().equals(data.getUUID("Owner")))
                    && (!data.hasUUID("Thrower") || caster.getUUID().equals(data.getUUID("Thrower")));
        }

        private static Vec3 launchVelocity(Vec3 offset) {
            // ItemEntity subtracts gravity before moving and applies drag afterwards.
            // Solve that discrete trajectory in air. Terrain and fluids still affect the item normally.
            double ticks = Mth.clamp(Math.round(offset.length() * 0.85) + 5, 6, 22);
            double drag = 0.98;
            double travel = (1 - Math.pow(drag, ticks)) / (1 - drag);
            double fall = 0.04 * (ticks - drag * travel) / (1 - drag);
            return offset.add(0, fall, 0).scale(1 / travel);
        }
    }

    private static Vec3 outsideFace(BlockHitResult hit) {
        return hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.18));
    }

    private static boolean clearLine(ServerLevel level, LivingEntity caster, Vec3 origin, Vec3 end) {
        return level.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, caster)).getType() == HitResult.Type.MISS;
    }
}
