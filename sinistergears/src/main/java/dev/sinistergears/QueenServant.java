package dev.sinistergears;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** A sword stroke commits to its arc. A closing breastplate instead commits both actors for five seconds. */
public final class QueenServant extends CourtServant {
    public static final int CAPTURE_TICKS = 100, PULSE = 20, PULSE_DAMAGE = 10, REST = 200;
    public static final int CONTACT = 13, CUT_LENGTH = 28;
    public static final int GUARD_TICKS=8;
    public static final double SWEEP_RADIUS = 3.0, HALF_ANGLE = 75;
    private static final double CLOSE_RANGE=SWEEP_RADIUS*2, BOLT_RANGE=24;
    private static final TagKey<EntityType<?>> IMMUNE = TagKey.create(Registries.ENTITY_TYPE,
            SinisterGears.id("uncapturable"));
    private static final String STOPPED = "SinisterGearsChestLock";
    private static final ClassValue<Boolean> BOSS_BAR = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> type) {
            for (Class<?> c=type;c!=null && c!=LivingEntity.class;c=c.getSuperclass()) {
                try {
                    for (var field : c.getDeclaredFields())
                        if (BossEvent.class.isAssignableFrom(field.getType())) return true;
                } catch (LinkageError missingOptionalType) {
                    // An optional mod's field type is unavailable. Leave this mob free.
                    return true;
                }
            }
            return false;
        }
    };
    private LivingEntity captive;
    private Vec3 anchor, entry;
    private float fixedAngle;
    private int remaining, lockDelay;
    private boolean swinging;
    private UUID resume, sweepTarget, lastStruck;
    private UUID pursuing,missed;
    private double bestDistance;
    private int lastProgress,retryUntil;
    private Vec3 bladeFacing = Vec3.ZERO;
    // Client pose state belongs to this queen, never the shared renderer.
    private float oldGuard,guard,guardAtCue;
    private int guardHold;
    private long seenCue=Long.MIN_VALUE;

    int swordDuration() {
        return switch (action()) {
            case CUT -> CUT_LENGTH;
            case CAST -> 22;
            case IMPRISON -> 105;
            case RELEASE -> 18;
            default -> 0;
        };
    }

    private long swordCue() {
        return ((level().getGameTime()-(int)actionAge(0))<<4) | action();
    }

    // If ambushed at rest, spend at most five ticks getting a real grip.
    // Join the authored stroke at full speed before the contact frame.
    float drawTicks() {
        if (action()==RELEASE) return 0;
        float start=seenCue==swordCue()?guardAtCue:guard;
        return (GUARD_TICKS-start)*(5f/GUARD_TICKS);
    }

    public float swordGuard(float partial) {
        float t=actionAge(partial);
        if (t>=0 && t<swordDuration())
            return GUARD_TICKS-Math.max(0,drawTicks()-t)*(GUARD_TICKS/5f);
        return Mth.lerp(Mth.clamp(partial,0,1),oldGuard,guard);
    }

    private void updateGuard() {
        oldGuard=guard;
        float t=actionAge(0);
        if (t>=0 && t<swordDuration()) {
            if (seenCue!=swordCue()) {
                seenCue=swordCue();
                // A late tracking packet must not rewind a stroke in progress.
                guardAtCue=t>=5?GUARD_TICKS:guard;
            }
            guard=swordGuard(0);
            guardHold=12;
            return;
        }
        // Brief footfalls and pauses in pathfinding must not pump the sword.
        if (isAggressive() || walkAnimation.speed()>.055f) guardHold=12;
        if (guardHold>0) {
            guardHold--;
            guard=Math.min(GUARD_TICKS,guard+1);
        } else guard=Math.max(0,guard-1);
    }

    public QueenServant(EntityType<? extends CourtServant> type,Level world) {
        super(type,world,CourtPiece.QUEEN);
    }
    public static boolean immune(LivingEntity victim) {
        return victim.getType().is(IMMUNE) || victim.isMultipartEntity() || BOSS_BAR.get(victim.getClass());
    }
    public static boolean sealed(Entity entity) {
        return entity.getVehicle() instanceof QueenServant queen && queen.isAlive()
                && queen.action()==IMPRISON && entity.isAlive() && (queen.level().isClientSide || entity==queen.captive);
    }
    public boolean holding() { return captive!=null || resume!=null; }
    public int captiveTicks() { return remaining; }
    @Override protected boolean committed() { return holding() || swinging; }
    @Override public boolean isEffectiveAi() { return !holding() && super.isEffectiveAi(); }
    @Override public boolean isPushable() { return !holding() && super.isPushable(); }
    @Override public void travel(Vec3 movement) {
        if (!holding()) super.travel(movement);
        else setDeltaMovement(Vec3.ZERO);
    }
    @Override public LivingEntity getControllingPassenger() { return null; }
    @Override public boolean canBeRidden(LivingEntity passenger) { return passenger==captive; }
    @Override protected boolean canAddPassenger(Entity entity) { return entity==captive && !isVehicle(); }

    /** Return false to keep moving. A point above a parapet may be visible to
     * the bolt even though a blade cannot reach the target's feet. */
    boolean engage(LivingEntity victim,boolean sight,double distanceSqr) {
        UUID id=victim.getUUID();
        if (distanceSqr>BOLT_RANGE*BOLT_RANGE) {
            pursuing=null;
            return false;
        }
        double gap=Math.sqrt(distanceSqr);
        boolean close=gap<=SWEEP_RADIUS;
        boolean retry=id.equals(missed) && tickCount<=retryUntil;
        if (!id.equals(pursuing) || gap<bestDistance-.25 || gap>CLOSE_RANGE || close) {
            pursuing=id;
            bestDistance=gap;
            lastProgress=tickCount;
        }
        // A reachable foe between three and six blocks still gets a melee
        // approach. A stalled path (fence, gap, low ceiling) gets one second.
        boolean melee=close && sight && sweepClear(position(),victim);
        if (!retry && melee) {
            if (cooldown==0) strike(victim);
            return true;
        }
        if (!retry && !close && gap<=CLOSE_RANGE && Math.abs(victim.getY()-getY())<=SWEEP_HEIGHT
                && tickCount-lastProgress<20) return false;

        Vec3 aim=shotAt(victim);
        if (aim!=null) {
            if (cooldown==0) {
                fire(aim);
                missed=null;
            }
            // Advance during the cast as well as between shots. Stop at sword
            // distance below a ledge so that we can keep a clear firing angle.
            return victim.position().subtract(position()).horizontalDistanceSqr()<=SWEEP_RADIUS*SWEEP_RADIUS;
        }
        if (melee && cooldown==0) strike(victim);
        return melee;
    }

    private Vec3 shotAt(LivingEntity victim) {
        Vec3 from=CourtBolt.origin(this);
        Vec3 lead=leadShot(victim);
        // Check the actual firing point, not just eye-to-eye sight. Require
        // a clear ray to the body before leading a moving target.
        Vec3 center=new Vec3(victim.getX(),victim.getY(.56),victim.getZ());
        if (clearRay(from,center))
            return clearRay(from,from.add(lead)) ? lead : center.subtract(from);
        Vec3 high=new Vec3(victim.getX(),victim.getY(.9),victim.getZ());
        if (clearRay(from,high)) return high.subtract(from);
        Vec3 low=new Vec3(victim.getX(),victim.getY(.2),victim.getZ());
        return clearRay(from,low) ? low.subtract(from) : null;
    }

    private void strike(LivingEntity victim) {
        if (committed() || cooldown>0 || !inReach(victim)) return;
        missed=pursuing=null;
        Vec3 line=victim.position().subtract(position()).multiply(1,0,1);
        bladeFacing=line.lengthSqr()>.001 ? line.normalize() : Vec3.directionFromRotation(0,getYRot());
        fixedAngle=(float)(Mth.atan2(-bladeFacing.x,bladeFacing.z)*Mth.RAD_TO_DEG);
        faceStrike();
        getNavigation().stop();
        // Catch an isolated foe at point-blank range or after it survives a sword stroke.
        // Against a group the broad sweep always gets its first turn.
        boolean repeat=victim.getUUID().equals(lastStruck);
        if (lockDelay==0 && (repeat || line.lengthSqr()<=1.75*1.75 && targets(victim.getUUID()).size()==1)
                && capture(victim)) return;
        cue(CUT);
        sweepTarget=victim.getUUID();
        cooldown=30;
        swinging=true;
        playSound(SoundEvents.IRON_GOLEM_REPAIR,.54f,.66f);
    }

    private java.util.List<LivingEntity> targets(UUID focus) {
        return sweepTargets(position(),SWEEP_RADIUS,bladeFacing,Math.cos(Math.toRadians(HALF_ANGLE)),focus);
    }
    private void faceStrike() {
        setYRot(fixedAngle);
        yHeadRot=yBodyRot=fixedAngle;
        setXRot(0);
    }
    private void sweep(ServerLevel world) {
        UUID focus=sweepTarget;
        sweepTarget=null;
        lastStruck=null;
        if (isNoAi() || isStaying() || isCommanded() || pacified()) return;
        for (var victim : targets(focus)) {
            if (!doHurtTarget(victim)) continue;
            if (victim.getUUID().equals(focus)) lastStruck=focus;
            world.sendParticles(ParticleTypes.CRIT,victim.getX(),victim.getY(.63),victim.getZ(),
                    7,.12,.17,.12,.12);
        }
        if (lastStruck==null) {
            // A dodge during the wind-up earns one ranged attempt against
            // that opponent after normal recovery, never a free second hit.
            missed=focus;
            retryUntil=tickCount+45;
        }
        world.sendParticles(ParticleTypes.SWEEP_ATTACK,getX()+bladeFacing.x*1.96,getY()+1.53,getZ()+bladeFacing.z*1.96,
                1,.03,.02,.03,.005);
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP,1.1f,.62f);
    }
    private boolean capture(LivingEntity victim) {
        if (immune(victim) || isVehicle() || isPassenger() || victim.isVehicle() || victim.isPassenger()
                || !victim.canUpdate() || victim.isSleeping() || victim instanceof Player p && (p.isCreative() || p.isSpectator())
                || victim instanceof QueenServant other && other.committed()
                || victim instanceof KnightServant && victim.getDeltaMovement().y>.4) return false;
        anchor=position();
        entry=victim.position();
        captive=victim;
        if (!victim.startRiding(this,true)) {
            captive=null;
            return false;
        }
        lastStruck=null;
        remaining=CAPTURE_TICKS;
        lockDelay=REST+CAPTURE_TICKS;
        cooldown=20;
        cue(IMPRISON);
        freeze(victim);
        pin();
        playSound(SoundEvents.IRON_DOOR_OPEN,1,.52f);
        return true;
    }
    private static void freeze(LivingEntity victim) {
        victim.stopUsingItem();
        victim.setSprinting(false);
        victim.setJumping(false);
        victim.setDeltaMovement(Vec3.ZERO);
        if (victim instanceof Mob mob) mob.getNavigation().stop();
        if (!(victim instanceof Player)) {
            // Passenger ticking is guarded by Forge's canUpdate. Unlike NoAI this also
            // stops fuses, spell wind-ups and custom monster ticks outside GoalSelector.
            victim.getPersistentData().putBoolean(STOPPED,true);
            victim.canUpdate(false);
        }
    }
    static void thaw(Entity entity) {
        if (entity instanceof LivingEntity living && !living.canUpdate() && living.getPersistentData().getBoolean(STOPPED)) {
            living.getPersistentData().remove(STOPPED);
            living.canUpdate(true);
        }
    }
    private void pin() {
        getNavigation().stop();
        setPos(anchor);
        setDeltaMovement(Vec3.ZERO);
        setJumping(false);
        faceStrike();
        fallDistance=0;
        captive.setDeltaMovement(Vec3.ZERO);
        captive.fallDistance=0;
        positionRider(captive);
    }
    @Override protected void positionRider(Entity entity,Entity.MoveFunction move) {
        if (!hasPassenger(entity)) return;
        float age=action()==IMPRISON ? Mth.clamp(actionAge(0),0,11) : 11;
        double f=Mth.clamp((age-3)/8.,0,1);
        f=f*f*(3-2*f);
        Vec3 inside=position().add(0,Math.max(.18,1.46-entity.getBbHeight()*.49),0)
                .add(Vec3.directionFromRotation(0,yBodyRot).scale(.18));
        if (level().isClientSide && action()==IMPRISON && age<11 && entry==null)
            entry=entity.position();
        Vec3 to=entry==null ? inside : entry.lerp(inside,f);
        if (level().isClientSide && f>=1) entry=null;
        move.accept(entity,to.x,to.y,to.z);
        entity.setDeltaMovement(Vec3.ZERO);
    }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity entity) {
        if (entry!=null && level().hasChunkAt(BlockPos.containing(entry))
                && !entity.getDimensions(entity.getPose()).makeBoundingBox(entry).intersects(getBoundingBox())
                && level().noCollision(entity,entity.getDimensions(entity.getPose()).makeBoundingBox(entry))) return entry;
        for(int offset:new int[]{0,-45,45,-90,90,180}) {
            Vec3 delta=Vec3.directionFromRotation(0,fixedAngle+offset).scale(.96+entity.getBbWidth()*.5);
            for (int dy:new int[]{0,1,-1}) {
                BlockPos pos=BlockPos.containing(position().add(delta).add(0,dy,0));
                if (!level().hasChunkAt(pos)) continue;
                Vec3 dest=DismountHelper.findSafeDismountLocation(entity.getType(),level(),pos,true);
                if (dest!=null && !entity.getDimensions(entity.getPose()).makeBoundingBox(dest).intersects(getBoundingBox())) return dest;
            }
        }
        return super.getDismountLocationForPassenger(entity);
    }
    private void release() {
        LivingEntity victim=captive;
        captive=null;
        resume=null;
        remaining=0;
        cooldown=26;
        lockDelay=REST;
        if (victim!=null) {
            thaw(victim);
            if (victim.getVehicle()==this) victim.stopRiding();
            victim.setDeltaMovement(Vec3.ZERO);
            victim.fallDistance=0;
        }
        if (isAlive() && !isRemoved()) {
            cue(RELEASE);
            playSound(SoundEvents.IRON_TRAPDOOR_OPEN,.93f,.58f);
        }
        entry=anchor=null;
    }
    @Override protected void haltForChess(){
        if(holding()) release();
        swinging=false; sweepTarget=null;
    }
    @Override public void tick() {
        if (!level().isClientSide && resume!=null) {
            if (getFirstPassenger() instanceof LivingEntity found && found.getUUID().equals(resume) && !immune(found)) {
                captive=found;
                resume=null;
                anchor=position();
                fixedAngle=getYRot();
                bladeFacing=Vec3.directionFromRotation(0,fixedAngle);
                freeze(found);
                resumeAction(IMPRISON,CAPTURE_TICKS-remaining);
            } else {
                if (getFirstPassenger()!=null) thaw(getFirstPassenger());
                ejectPassengers();
                release();
            }
        }
        boolean locked=captive!=null;
        super.tick();
        if(waitingForChess()) return;
        if (level().isClientSide) updateGuard();
        if (!(level() instanceof ServerLevel world)) return;
        if (lockDelay>0) lockDelay--;
        if (captive!=null) {
            if (!isAlive() || !captive.isAlive() || captive.getVehicle()!=this || captive.level()!=level()
                    || captive.getUUID().equals(getOwnerId()) || pacified() || isNoAi()) {
                release();
                return;
            }
            pin();
            if (!locked) return;
            if (!(captive instanceof Player)) {
                if (captive.invulnerableTime>0) captive.invulnerableTime--;
                if (captive.hurtTime>0) captive.hurtTime--;
            }
            int elapsed=CAPTURE_TICKS- --remaining;
            if (elapsed==14) playSound(SoundEvents.IRON_DOOR_CLOSE,1.1f,.56f);
            if (elapsed%PULSE==0) {
                captive.hurt(damageSources().mobAttack(this),PULSE_DAMAGE);
                playSound(SoundEvents.PISTON_CONTRACT,.92f,.64f);
                world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,getX()+bladeFacing.x*.46,getY()+1.49,
                        getZ()+bladeFacing.z*.46,9,.21,.51,.18,.036);
            }
            if (captive!=null && (remaining<=0 || !captive.isAlive())) release();
        } else if (isAlive() && swinging) {
            // AI can start this stroke inside super.tick(). Use the same
            // absolute action clock that the renderer samples, including tick 0.
            int age=(int)actionAge(0);
            faceStrike();
            getNavigation().stop();
            if (age==CONTACT-3) playSound(SoundEvents.IRON_GOLEM_ATTACK,.65f,.68f);
            if (age>=CONTACT && sweepTarget!=null) sweep(world);
            if (age>=CUT_LENGTH) swinging=false;
        }
    }
    @Override public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide && holding() && isDeadOrDying()) release();
    }
    @Override public void onRemovedFromWorld() {
        if (captive!=null && !level().isClientSide) release();
        super.onRemovedFromWorld();
    }
    @Override public void addAdditionalSaveData(CompoundTag nbt) {
        super.addAdditionalSaveData(nbt);
        nbt.putInt("GateCooldown",lockDelay);
        if (holding() && remaining>0) {
            nbt.putUUID("Captive",captive!=null ? captive.getUUID() : resume);
            nbt.putInt("SealTime",remaining);
            if (entry!=null) {
                nbt.putDouble("GateX",entry.x);
                nbt.putDouble("GateY",entry.y);
                nbt.putDouble("GateZ",entry.z);
            }
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag nbt) {
        super.readAdditionalSaveData(nbt);
        lockDelay=Mth.clamp(nbt.getInt("GateCooldown"),0,REST+CAPTURE_TICKS);
        remaining=Mth.clamp(nbt.getInt("SealTime"),0,CAPTURE_TICKS);
        if (nbt.hasUUID("Captive") && remaining>0) {
            resume=nbt.getUUID("Captive");
            if (nbt.contains("GateX",99)) {
                var old=new Vec3(nbt.getDouble("GateX"),nbt.getDouble("GateY"),nbt.getDouble("GateZ"));
                if (old.distanceToSqr(position())<=16) entry=old;
            }
        }
    }
}
