package dev.sinistergears;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;

/** A straight, dodgeable quarrel fired along the direction locked at wind-up. */
public final class CrownBolt extends Projectile {
    public static final RegistryObject<EntityType<CrownBolt>> TYPE = SinisterGears.ENTITIES.register("crown_bolt",
            () -> EntityType.Builder.<CrownBolt>of(CrownBolt::new, MobCategory.MISC)
                    .sized(.19f, .19f).fireImmune().noSave().noSummon()
                    .clientTrackingRange(10).updateInterval(1)
                    .build(SinisterGears.id("crown_bolt").toString()));
    private static final EntityDataAccessor<Boolean> LATE =
            SynchedEntityData.defineId(CrownBolt.class, EntityDataSerializers.BOOLEAN);
    private float damage;
    private long expires;

    public static void init() {}

    public CrownBolt(EntityType<? extends CrownBolt> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData() { entityData.define(LATE, false); }
    boolean late() { return entityData.get(LATE); }
    @Override public boolean canChangeDimensions() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(3); }

    public static void fire(Horologist caster, ServerLevel world, Verdict v, int beat, float amount) {
        if (!caster.isAlive() || caster.playing() || caster.sleeping() || amount <= 0) return;
        Vec3 muzzle = v.source.add(0, caster.getBbHeight() * .69, 0);
        Vec3 axis = v.aim.add(0, .9, 0).subtract(muzzle).normalize();
        if (axis.lengthSqr() < .5) return;
        // A local fan keeps its spacing when aiming up a staircase or down at a ledge.
        Vec3 across = axis.horizontalDistanceSqr() < 1E-6 ? new Vec3(1, 0, 0)
                : new Vec3(-axis.z, 0, axis.x).normalize();
        int half = v.late ? 1 : 2;
        double step = Math.toRadians(v.late ? 13 - 3 * beat : 9);
        double speed = v.late ? 1.48 : 1.22;
        for (int i = -half; i <= half; ++i) {
            double angle = step * i;
            Vec3 heading = axis.scale(Math.cos(angle)).add(across.scale(Math.sin(angle)));
            var bolt = new CrownBolt(TYPE.get(), world);
            bolt.setOwner(caster);
            bolt.entityData.set(LATE, v.late);
            bolt.damage = amount;
            bolt.expires = world.getGameTime() + 72;
            bolt.setPos(muzzle);
            bolt.setDeltaMovement(heading.scale(speed));
            world.addFreshEntity(bolt);
        }
    }

    @Override public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        setDeltaMovement(packet.getXa(), packet.getYa(), packet.getZa());
    }

    @Override protected boolean canHitEntity(Entity other) {
        return other instanceof LivingEntity living && living.isAlive() && living.isAttackable()
                && !living.isSpectator() && !(living instanceof Player p && p.isCreative())
                && getOwner() instanceof Horologist boss && living != boss
                && !boss.isAlliedTo(living) && !living.isAlliedTo(boss) && super.canHitEntity(other);
    }

    @Override public void tick() {
        super.tick();
        if (isRemoved()) return;
        Horologist owner = getOwner() instanceof Horologist h ? h : null;
        if (owner != null && (!owner.isAlive() || owner.sleeping() || owner.playing()
                || owner.round() != (late() ? 2 : 1))) {
            discard();
            return;
        }
        if (!level().isClientSide && (owner == null || !owner.contesting() || level().getGameTime() >= expires)) {
            discard();
            return;
        }

        Vec3 from = position(), velocity = getDeltaMovement(), end = from.add(velocity);
        var wall = level().clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean solid = wall.getType() != HitResult.Type.MISS;
        if (solid) end = wall.getLocation();
        if (level() instanceof ServerLevel world) {
            // Clip against cover first. Use the actual intersection, not the victim's
            // centre, so a shield sees the projectile approaching from the right side.
            Entity victim = null;
            for (Entity e : world.getEntities(this, getBoundingBox().expandTowards(velocity).inflate(.12), this::canHitEntity)) {
                AABB body = e.getBoundingBox();
                Vec3 contact = body.contains(from) ? from : body.clip(from, end).orElse(null);
                if (contact != null) {
                    end = contact;
                    victim = e;
                }
            }
            if (victim != null || solid) {
                setPos(end);
                if (victim != null) victim.hurt(damageSources().mobProjectile(this, owner), damage);
                world.sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 6, .08, .08, .08, .065);
                world.sendParticles(late() ? ParticleTypes.FLAME : ParticleTypes.SOUL_FIRE_FLAME,
                        end.x, end.y, end.z, 3, .06, .06, .06, .015);
                discard();
                return;
            }
        } else if (solid) {
            discard();
            return;
        }
        setPos(end);
    }
}
