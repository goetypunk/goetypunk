package dev.sinistergears;

import com.Polarice3.Goety.utils.MobUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.network.NetworkHooks;

public final class CourtBolt extends ThrowableProjectile {
    private int power;

    public CourtBolt(EntityType<? extends CourtBolt> type,Level level) { super(type,level); }
    public CourtBolt(CourtServant caster) {
        this(SinisterGears.BOLT.get(),caster.level());
        setOwner(caster);
        setPos(origin(caster));
        power = caster.piece().shot;
    }
    static Vec3 origin(CourtServant caster) {
        return new Vec3(caster.getX(),caster.getY(.73),caster.getZ());
    }
    @Override protected void defineSynchedData() {}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override protected float getGravity() { return 0; }
    @Override protected boolean canHitEntity(Entity victim) {
        return victim instanceof LivingEntity living && getOwner() instanceof CourtServant caster
                && super.canHitEntity(victim) && victim != caster && MobUtil.canAttack(caster,living);
    }
    @Override protected void onHit(HitResult result) {
        if (!(level() instanceof ServerLevel world)) return;
        Vec3 at = result.getLocation();
        if (result instanceof EntityHitResult hit && getOwner() instanceof CourtServant caster && canHitEntity(hit.getEntity())) {
            hit.getEntity().hurt(damageSources().indirectMagic(this,caster),power);
        }
        world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,at.x,at.y,at.z,10,.21,.21,.21,.045);
        discard();
    }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            Vec3 v = getDeltaMovement();
            for (int i=0;i<4;i++) {
                Vec3 p = position().subtract(v.scale(.25*i));
                level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,p.x,p.y,p.z,0,0,0);
            }
        } else if (tickCount >= 55 || getOwner() == null) discard();
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("Power",power); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); power = tag.getInt("Power"); }
}
