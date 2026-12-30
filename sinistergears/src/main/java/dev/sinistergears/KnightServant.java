package dev.sinistergears;

import com.Polarice3.Goety.utils.MobUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.FakePlayer;

import java.util.Comparator;
import java.util.UUID;

import static dev.sinistergears.CourtPiece.KNIGHT;

/** The rider controls locomotion. Only an unmounted knight commits to an opening dive. */
public final class KnightServant extends CourtServant implements PlayerRideableJumping {
    private static final EntityDataAccessor<Float> MOUNTED_AIM =
            SynchedEntityData.defineId(KnightServant.class,EntityDataSerializers.FLOAT);
    public static final int ARC_TICKS = 20, ARC_LENGTH = 10, ARC_HEIGHT = 5, SLAM_DAMAGE = 25;
    // At ground contact the point of the sword is 2.876 blocks past the hooves.
    public static final double BLADE_REACH = 2.875, TRIGGER = 5, BLAST_RADIUS = 2.5;
    private static final int DISENGAGE = 40;
    private static final AttributeModifier OVERHEAD = new AttributeModifier(
            UUID.fromString("94f31180-bb88-44bb-9286-39c932d44c89"),"Ominous Knight overhead",
            SLAM_DAMAGE - KNIGHT.melee,AttributeModifier.Operation.ADDITION);
    private int calmTicks, flight;
    private Vec3 heading = Vec3.ZERO;
    private double advance = ARC_LENGTH;
    private UUID marked;
    private float charge;
    private boolean openingSpent;
    // Per-entity ground phase. A shared renderer must not advance another
    // knight's steps, and no animation state is sent to or saved by the server.
    final KnightGait gait;

    public KnightServant(EntityType<? extends CourtServant> type,Level world) {
        super(type,world,KNIGHT);
        gait=world.isClientSide ? new KnightGait() : null;
    }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(MOUNTED_AIM,0f);
    }

    public float mountedAim() { return entityData.get(MOUNTED_AIM); }

    private boolean owner(Entity passenger) {
        return passenger instanceof Player player && !(player instanceof FakePlayer)
                && player.isAlive() && !player.isSpectator() && player.getUUID().equals(getOwnerId());
    }
    @Override public boolean canBeRidden(LivingEntity passenger) {
        return !hired() && owner(passenger) && isAlive() && !isVehicle() && !isPassenger() && flight == 0;
    }
    @Override protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof Player player && canBeRidden(player) && super.canAddPassenger(passenger);
    }
    @Override protected InteractionResult mobInteract(Player player,InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player.getItemInHand(hand).isEmpty()
                && !player.isSecondaryUseActive() && !player.isPassenger() && canBeRidden(player)) {
            if (level().isClientSide) return InteractionResult.SUCCESS;
            if (!player.startRiding(this)) return InteractionResult.PASS;
            getNavigation().stop();
            playSound(SoundEvents.ARMOR_EQUIP_IRON,.47f,.84f);
            return InteractionResult.CONSUME;
        }
        return super.mobInteract(player,hand);
    }
    @Override public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player rider && owner(rider) ? rider : null;
    }
    // The longer barrel shifts the saddle aft. The higher withers and the
    // rider move together, so steering and take-off still use the same feet.
    @Override public double getPassengersRidingOffset() { return 1.388+2.6/32; }
    @Override protected void positionRider(Entity passenger,Entity.MoveFunction move) {
        if (!hasPassenger(passenger)) return;
        // The centaur's trunk is ahead of the rider. The recessed rear deck is 7 px aft.
        float angle = yBodyRot * Mth.DEG_TO_RAD;
        double back = .54;
        move.accept(passenger,getX()+Mth.sin(angle)*back,getY()+getPassengersRidingOffset()+passenger.getMyRidingOffset(),
                getZ()-Mth.cos(angle)*back);
        if (passenger instanceof LivingEntity living) living.yBodyRot = yBodyRot;
    }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        for (int angle : new int[]{90,-90,180,0}) {
            Vec3 offset = getCollisionHorizontalEscapeVector(getBbWidth(),passenger.getBbWidth(),getYRot()+angle);
            for (int up : new int[]{0,1,-1}) {
                BlockPos at = BlockPos.containing(getX()+offset.x,getY()+up,getZ()+offset.z);
                if (!level().hasChunkAt(at)) continue;
                Vec3 dest = DismountHelper.findSafeDismountLocation(passenger.getType(),level(),at,true);
                if (dest != null && !getBoundingBox().intersects(passenger.getDimensions(Pose.STANDING).makeBoundingBox(dest))) return dest;
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }
    @Override protected Vec3 getRiddenInput(Player rider,Vec3 ignored) {
        return new Vec3(rider.xxa*.5,0,rider.zza > 0 ? rider.zza : rider.zza*.25);
    }
    @Override protected float getRiddenSpeed(Player rider) {
        return (float)getAttributeValue(Attributes.MOVEMENT_SPEED);
    }
    @Override protected void tickRidden(Player rider,Vec3 input) {
        super.tickRidden(rider,input);
        setRot(rider.getYRot(),rider.getXRot()*.4f);
        yRotO = yBodyRot = yHeadRot = getYRot();
        if (isControlledByLocalInstance() && onGround() && charge > 0) {
            // Riding applies the client's 0.98 damping as well as LivingEntity's
            // usual gravity and drag. This impulse gives a five-block apex at 100%.
            double jump = .966968 * charge * getBlockJumpFactor() + getJumpBoostPower();
            Vec3 velocity = getDeltaMovement();
            Vec3 boost = input.z > 0 ? Vec3.directionFromRotation(0,getYRot()).scale(.40215167*charge) : Vec3.ZERO;
            // At full power a straight launch starts with a fixed impulse. The
            // rider retains normal airborne steering, including braking and turns.
            if (charge==1 && input.z>0 && input.x==0) velocity = Vec3.ZERO;
            setDeltaMovement(velocity.x+boost.x,jump,velocity.z+boost.z);
            hasImpulse = true;
            charge = 0;
            ForgeHooks.onLivingJump(this);
        }
    }
    @Override public boolean canJump() { return getControllingPassenger() != null; }
    @Override public void onPlayerJump(int power) {
        if (canJump() && onGround()) charge = power >= 90 ? 1f : .4f + .4f*Mth.clamp(power,0,90)/90;
    }
    @Override public void handleStartJump(int power) {
        if (canJump()) playSound(SoundEvents.HORSE_JUMP,.62f,.72f);
    }
    @Override public void handleStopJump() { charge = 0; }
    @Override public boolean causeFallDamage(float distance,float factor,DamageSource source) {
        // The spring-loaded legs take up the same free fall as a horse, including its passenger.
        return super.causeFallDamage(distance*.5f,factor,source);
    }
    @Override protected void updateControlFlags() {
        super.updateControlFlags();
        if (isVehicle()) {
            goalSelector.disableControlFlag(Goal.Flag.MOVE);
            goalSelector.disableControlFlag(Goal.Flag.JUMP);
            goalSelector.disableControlFlag(Goal.Flag.LOOK);
        }
    }
    @Override protected void haltForChess(){if(flight>0) abortLeap();}
    @Override public void tick() {
        super.tick();
        if(waitingForChess()) return;
        if (gait!=null) {
            double turn=Mth.wrapDegrees(yBodyRot-yBodyRotO)*Mth.DEG_TO_RAD;
            gait.tick(getX()-xo,getZ()-zo,yBodyRot*Mth.DEG_TO_RAD,turn,
                    isAlive() && onGround() && !(action()==LEAP && actionAge(0)<32));
        }
        if (!isVehicle()) charge = 0;
        if (!(level() instanceof ServerLevel) || !isAlive()) return;
        if (isVehicle()) {
            if (!owner(getFirstPassenger())) {
                ejectPassengers();
                return;
            }
            getNavigation().stop();
            if (!isNoAi() && cooldown == 0 && !pacified()) guardRider();
        }
        if (flight > 0 || valid(getTarget())) calmTicks = 0;
        else if (openingSpent && ++calmTicks >= DISENGAGE) {
            openingSpent = false;
            calmTicks = 0;
        }
    }
    private void guardRider() {
        LivingEntity victim = getTarget();
        if (!inReach(victim)) {
            // Use Goety's targeting rules, including pacified mobs, neutral mobs and allied servants.
            victim = level().getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(KNIGHT.reach),
                    e -> inReach(e) && MobUtil.isOwnedTargetable(this,e)).stream()
                    .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        }
        if (victim != null) {
            openingSpent = true;
            Vec3 delta = victim.position().subtract(position());
            float angle = (float)(Mth.atan2(-delta.x,delta.z)*Mth.RAD_TO_DEG);
            // Only twist the upper body, never redirect the passenger's steering.
            entityData.set(MOUNTED_AIM,Mth.clamp(Mth.wrapDegrees(angle-getYRot()),-55,55)*Mth.DEG_TO_RAD);
            startCut(victim);
        }
    }

    private static double elevation(int step) {
        double f = (double)step/ARC_TICKS;
        return 4*ARC_HEIGHT*f*(1-f);
    }
    private Vec3 segment(int step) {
        return heading.scale(advance/ARC_TICKS).add(0,elevation(step)-elevation(step-1),0);
    }
    private boolean routeClear() {
        AABB box = getBoundingBox().deflate(.001);
        for (int i=1;i<=ARC_TICKS;i++) {
            Vec3 motion = segment(i);
            AABB sweep = box.expandTowards(motion);
            if (sweep.maxY > level().getMaxBuildHeight() || !level().getWorldBorder().isWithinBounds(sweep)
                    || !level().hasChunksAt(BlockPos.containing(sweep.minX,sweep.minY,sweep.minZ),
                            BlockPos.containing(sweep.maxX,sweep.maxY,sweep.maxZ))
                    || !level().noCollision(this,sweep) || level().containsAnyLiquid(sweep)) return false;
            box = box.move(motion);
        }
        // Never dive off a cliff. Require terrain directly under the destination.
        return level().getBlockCollisions(this,box.deflate(.38,0,.38).move(0,-.18,0)).iterator().hasNext();
    }
    @Override protected boolean openingStrike(LivingEntity enemy,boolean sight,double distance) {
        if (flight > 0) return true;
        if (openingSpent || !sight || isPassenger() || isVehicle() || cooldown > 0) return false;
        Vec3 line = enemy.position().subtract(position());
        double d = line.horizontalDistance();
        // Choose the arc at takeoff. The blade reaches the enemy while the mount stops short.
        if (d > ARC_LENGTH+BLADE_REACH) return false;
        if (d < TRIGGER) {
            openingSpent = true;
            return false;
        }
        if (!onGround() || Math.abs(line.y) > 1.1 || isInWaterOrBubble() || isInLava()) return false;
        heading = line.multiply(1,0,1).normalize();
        advance = Mth.clamp(d-BLADE_REACH,TRIGGER-BLADE_REACH,ARC_LENGTH);
        if (!routeClear()) return false;
        openingSpent = true;
        marked = enemy.getUUID();
        flight = 1;
        cue(LEAP);
        getNavigation().stop();
        playSound(SoundEvents.PISTON_EXTEND,.84f,.72f);
        playSound(SoundEvents.HORSE_JUMP,.74f,.68f);
        return true;
    }
    @Override public void travel(Vec3 input) {
        if (flight <= 0 || !(level() instanceof ServerLevel world)) {
            super.travel(input);
            return;
        }
        if (!isAlive() || isPassenger() || isVehicle() || isNoAi() || isStaying() || isCommanded() || pacified()) {
            abortLeap();
            super.travel(input);
            return;
        }
        getNavigation().stop();
        setYRot((float)(Mth.atan2(-heading.x,heading.z)*Mth.RAD_TO_DEG));
        yHeadRot = yBodyRot = getYRot();
        Vec3 motion = segment(flight);
        Vec3 before = position();
        fallDistance = 0;
        setDeltaMovement(motion);
        move(MoverType.SELF,motion);
        fallDistance = 0;
        calculateEntityAnimation(false);
        if (position().distanceToSqr(before.add(motion)) > 1e-5) {
            // A block or an entity moved in after launch. Do not repair the arc by teleporting.
            abortLeap();
            return;
        }
        if (flight % 3 == 1) world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,getX(),getY(.19),getZ(),3,.32,.1,.32,.018);
        if (flight++ < ARC_TICKS) return;
        if (!level().getBlockCollisions(this,getBoundingBox().deflate(.38,0,.38).move(0,-.18,0)).iterator().hasNext()) {
            abortLeap();
            return;
        }
        flight = 0;
        setDeltaMovement(Vec3.ZERO);
        cooldown = 18;
        playSound(SoundEvents.IRON_GOLEM_ATTACK,.84f,.65f);
        Vec3 strike = position().add(heading.scale(BLADE_REACH));
        world.sendParticles(ParticleTypes.CRIT,strike.x,strike.y+.32,strike.z,25,.52,.2,.52,.19);
        for(int i=0;i<24;i++) {
            double a=2*Math.PI*i/24;
            world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,strike.x+BLAST_RADIUS*Math.sin(a),
                    strike.y+.13,strike.z+BLAST_RADIUS*Math.cos(a),1,.03,.035,.03,.014);
        }
        if (marked != null && world.clip(new net.minecraft.world.level.ClipContext(
                position().add(0,1.1,0),strike.add(0,.84,0),net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,this)).getType()==net.minecraft.world.phys.HitResult.Type.MISS) {
            var victims = sweepTargets(strike,BLAST_RADIUS,null,-1,marked);
            var power = getAttribute(Attributes.ATTACK_DAMAGE);
            power.addTransientModifier(OVERHEAD);
            try { for (var victim : victims) doHurtTarget(victim); }
            finally { power.removeModifier(OVERHEAD); }
        }
        marked = null;
    }
    private void abortLeap() {
        flight = 0;
        marked = null;
        cooldown = 12;
        cue(0);
        setDeltaMovement(Vec3.ZERO);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("SpentOpening",openingSpent);
        tag.putInt("Disengaged",calmTicks);
        if (flight > 0 && marked != null) {
            tag.putInt("FlightStep",flight);
            tag.putDouble("AdvanceX",heading.x);
            tag.putDouble("AdvanceZ",heading.z);
            tag.putDouble("FlightLength",advance);
            tag.putUUID("StrikeTarget",marked);
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        openingSpent = tag.getBoolean("SpentOpening");
        calmTicks = Mth.clamp(tag.getInt("Disengaged"),0,DISENGAGE);
        flight = 0;
        int next = tag.getInt("FlightStep");
        if (next >= 1 && next <= ARC_TICKS && tag.hasUUID("StrikeTarget")) {
            double saved = tag.contains("FlightLength",99) ? tag.getDouble("FlightLength") : ARC_LENGTH;
            advance = Double.isFinite(saved) ? Mth.clamp(saved,TRIGGER-BLADE_REACH,ARC_LENGTH) : ARC_LENGTH;
            heading = new Vec3(tag.getDouble("AdvanceX"),0,tag.getDouble("AdvanceZ")).normalize();
            if (Math.abs(heading.lengthSqr()-1) < .001) {
                marked = tag.getUUID("StrikeTarget");
                flight = next;
                resumeLeap(next-1);
            }
        }
    }
}
