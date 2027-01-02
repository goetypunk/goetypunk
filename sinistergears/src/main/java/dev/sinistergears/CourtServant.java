package dev.sinistergears;

import com.Polarice3.Goety.common.entities.ally.Summoned;
import com.Polarice3.Goety.utils.MobUtil;
import com.Polarice3.Goety.utils.ModDamageSource;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

import static dev.sinistergears.CourtPiece.*;

public class CourtServant extends Summoned {
    @Override public MobType getMobType() { return GearTypes.MOB; }

    public static final int CUT = 1, CAST = 2, BRACE = 3, CHARGE = 4, DECREE = 5, IMPACT = 6, LEAP = 7,
            IMPRISON = 8, RELEASE = 9;
    public static final int SHIELD_MAX = 3;
    static final int CHARGE_TICKS = 30;
    protected static final double SWEEP_HEIGHT=1.65;
    private static final EntityDataAccessor<Long> ACTION = SynchedEntityData.defineId(CourtServant.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> SHIELD = SynchedEntityData.defineId(CourtServant.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> BLOCK_AT = SynchedEntityData.defineId(CourtServant.class,EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> UNMASKED = SynchedEntityData.defineId(CourtServant.class,EntityDataSerializers.BOOLEAN);
    private static final MobEffect[] DECREES = {MobEffects.DAMAGE_BOOST, MobEffects.DAMAGE_RESISTANCE, MobEffects.REGENERATION};
    private final CourtPiece kind;
    private int decreeClock;
    protected int cooldown;
    private LivingEntity cutVictim;
    private long contactTime;
    private boolean impact;
    private final KingEscapeGoal retreat;

    // Goety 2.5.54 has no pacification timer. Resolve availability once so
    // normal combat on .61 still observes the native pacified state.
    private static final boolean HAS_PACIFY_TIMER = hasPacifyTimer();
    private static boolean hasPacifyTimer() {
        try {
            return Summoned.class.getMethod("getPacifyTick").getReturnType() == int.class;
        } catch (NoSuchMethodException absent) {
            return false;
        }
    }
    protected final boolean pacified() { return HAS_PACIFY_TIMER && getPacifyTick() > 0; }

    public CourtServant(EntityType<? extends CourtServant> type, Level level, CourtPiece kind) {
        super(type, level);
        this.kind = kind;
        retreat=kind==KING && !level.isClientSide ? new KingEscapeGoal(this) : null;
        if (retreat!=null) {
            goalSelector.addGoal(0,retreat);
            goalSelector.addGoal(1,new KingRetreatGoal(this));
        }
        setMaxUpStep(kind == KNIGHT || kind == CHARIOT ? 1.1f : .65f);
    }

    // Real combatants created by a wager are outside the persistent ownership ledger.
    // The sign remains synchronised even when the owner is outside tracking range.
    private static final EntityDataAccessor<Integer> LIVERY=SynchedEntityData.defineId(CourtServant.class,EntityDataSerializers.INT);
    private UUID arena;
    private UUID allegiance;
    private boolean frozen;
    public int livery(){return entityData.get(LIVERY);}
    public boolean inBattle(UUID id){return arena!=null && arena.equals(id);}
    public boolean hired(){return arena!=null || livery()!=0;}
    // A legal capture never awards a king. Only checkmate recruits one.
    public boolean crowned(){return kind==KING && hired();}
    @Override public boolean isAttackable(){return !crowned() && super.isAttackable();}
    @Override public boolean isPickable(){return !crowned() && super.isPickable();}
    @Override public boolean canBeSeenAsEnemy(){return !crowned() && super.canBeSeenAsEnemy();}
    @Override public boolean isPushable(){return !crowned() && !driving() && super.isPushable();}
    void muster(Horologist host,LivingEntity captain){
        arena=host.getUUID();
        allegiance=captain.getUUID();
        entityData.set(LIVERY,arena.equals(allegiance)?-1:1);
        if(crowned())setInvulnerable(true);
        setTrueOwner(captain);
        setPersistenceRequired();
    }
    void retire(){
        if(!isAlive()) return;
        stopRiding();
        ejectPassengers();
        setTarget(null);
        if(crowned()){
            if(level() instanceof ServerLevel w)w.sendParticles(ParticleTypes.END_ROD,getX(),getY(.55),getZ(),30,.44,.74,.44,.035);
            discard();
            return;
        }
        setHealth(0);
        die(damageSources().genericKill());
    }
    @Override protected void dropAllDeathLoot(DamageSource cause){
        if(!hired()) super.dropAllDeathLoot(cause);
    }
    @Override public boolean canChangeDimensions(){return !hired() && super.canChangeDimensions();}
    protected void haltForChess(){}
    protected final boolean waitingForChess(){return frozen;}
    private boolean pauseContract(ServerLevel world){
        if(!ArenaBook.get(world).live(arena)){
            retire();
            return false;
        }
        Horologist h=world.getEntity(arena) instanceof Horologist found?found:null;
        if(h==null || h.playing() || !h.contesting()){
            if(!frozen){
                frozen=true;
                setTarget(null);
                getNavigation().stop();
                cutVictim=null;
                for(var goal:goalSelector.getAvailableGoals()) if(goal.isRunning()) goal.stop();
                haltForChess();
                cue(0);
                setDeltaMovement(Vec3.ZERO);
            }
            return true;
        }
        frozen=false;
        if(!committed() && (getTarget()==null || !getTarget().isAlive() || tickCount%12==0))
            setTarget(h.foeFor(this));
        return false;
    }

    public CourtPiece piece() { return kind; }
    private boolean hasMask() { return kind==KING || kind==QUEEN; }
    public boolean isUnmasked() { return hasMask() && entityData.get(UNMASKED); }
    public int shieldPoints() { return kind == SOLDIER ? entityData.get(SHIELD) : 0; }
    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return !crowned() && effect.getEffect()!=MobEffects.POISON && super.canBeAffected(effect);
    }
    @Override protected float getDamageAfterMagicAbsorb(DamageSource source,float amount) {
        // Halve what would actually reach the machine after armour and decrees.
        // It can still catch fire, and the king still receives his escape alarm.
        float taken=super.getDamageAfterMagicAbsorb(source,amount);
        return source.is(DamageTypeTags.IS_FIRE) ? taken*.5f : taken;
    }
    @Override public boolean hurt(DamageSource source,float amount) {
        if(crowned()) return false;
        if (arena!=null && level() instanceof ServerLevel w && (!ArenaBook.get(w).live(arena)
                || !(w.getEntity(arena) instanceof Horologist h) || h.playing())) return false;
        // Chess recruits alone take triple attack damage from their own opposing king.
        if (livery()>0 && source.getEntity() instanceof Horologist king
                && king.guise()==4 && inBattle(king.getUUID())) amount*=3f;
        if (retreat==null) return super.hurt(source,amount);
        float hp=getHealth()+getAbsorptionAmount();
        boolean accepted=super.hurt(source,amount);
        if (accepted && isAlive() && getHealth()+getAbsorptionAmount()<hp) retreat.alarm(source);
        return accepted;
    }
    public float blockAge(float partial) { return level().getGameTime() - entityData.get(BLOCK_AT) + partial; }
    @Override public boolean isDamageSourceBlocked(DamageSource source) {
        if (kind != SOLDIER) return super.isDamageSourceBlocked(source);
        // Use the native block path, after Goety friendly-fire and Forge attack cancellation.
        // Don't intercept dismissal, the void or administrative kills.
        return shieldPoints() > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && !source.is(ModDamageSource.DISMISSED);
    }
    @Override protected void hurtCurrentlyUsedShield(float amount) {
        if (kind != SOLDIER) {
            super.hurtCurrentlyUsedShield(amount);
            return;
        }
        if (amount <= 0 || shieldPoints() == 0 || !(level() instanceof ServerLevel world)) return;
        int remaining = shieldPoints()-1;
        entityData.set(SHIELD,remaining);
        entityData.set(BLOCK_AT,world.getGameTime());
        Vec3 front = Vec3.directionFromRotation(0,yBodyRot);
        Vec3 center = position().add(front.scale(.47)).add(front.z*.39,.95,-front.x*.39);
        int chips=remaining==2 ? 3 : remaining==1 ? 8 : 20;
        world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,Blocks.NETHERITE_BLOCK.defaultBlockState()),
                center.x,center.y,center.z,chips,.17,.19,.17,.09);
        world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,Blocks.IRON_BLOCK.defaultBlockState()),
                center.x,center.y,center.z,chips/2,.13,.16,.13,.08);
        world.sendParticles(ParticleTypes.ELECTRIC_SPARK,center.x,center.y,center.z,8-remaining*2,.12,.1,.12,.06);
        playSound(remaining == 0 ? SoundEvents.SHIELD_BREAK : SoundEvents.SHIELD_BLOCK, .92f, .8f+remaining*.11f);
    }
    public int damageStage() {
        float max = getMaxHealth();
        return getHealth() <= max/3f ? 2 : getHealth() <= max*2f/3f ? 1 : 0;
    }
    // The data tag also covers calls by third-party robes using ServantUtil directly.
    @Override public void healServant() {}
    private static final StackWalker HEAL_ORIGIN = StackWalker.getInstance();
    @Override public void heal(float amount) {
        // Goety's active Soul Heal spell calls LivingEntity.heal directly, outside the
        // no_heal_servants tag. Forge's heal callback lacks a source. Limit this extra
        // check to that specific spell, preserving Regeneration and unrelated healing.
        if (amount <= 0 || getHealth() >= getMaxHealth()) return;
        if (HEAL_ORIGIN.walk(s -> s.limit(6).anyMatch(f -> f.getClassName().equals(
                "com.Polarice3.Goety.common.magic.spells.SoulHealSpell")))) return;
        super.heal(amount);
    }
    @Override protected InteractionResult mobInteract(Player player,InteractionHand hand) {
        if(hired()) return InteractionResult.PASS;
        ItemStack offered = player.getItemInHand(hand);
        // Keep Goety's crouch commands and off-hand items independent. A mask is a
        // visual state, never an item or a way to repair a cracked faceplate.
        if (hasMask() && isAlive() && !player.isSpectator() && hand==InteractionHand.MAIN_HAND
                && offered.isEmpty() && !player.isShiftKeyDown()
                && (getOwnerId()==null || getOwnerId().equals(HauntedDeployer.ownerOf(player)))) {
            if (!level().isClientSide) {
                boolean remove=!isUnmasked();
                entityData.set(UNMASKED,remove);
                playSound(remove ? SoundEvents.CHAIN_HIT : SoundEvents.ARMOR_EQUIP_IRON,.7f,remove ? 1.25f : .8f);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        var id = ForgeRegistries.ITEMS.getKey(offered.getItem());
        if (!isAlive() || player.isSpectator() || getOwnerId() == null
                || !getOwnerId().equals(HauntedDeployer.ownerOf(player))) return super.mobInteract(player,hand);
        if (kind.repairMaterial().equals(id)) {
            boolean mendShield = kind == SOLDIER && shieldPoints() < SHIELD_MAX;
            if (!mendShield && getHealth() >= getMaxHealth()) return InteractionResult.PASS;
            if (level() instanceof ServerLevel world) {
                float before = getHealth();
                if (before < getMaxHealth()) super.heal(getMaxHealth()*.25f);
                if (mendShield) entityData.set(SHIELD,shieldPoints()+1);
                if (!mendShield && getHealth() <= before) return InteractionResult.PASS;
                if (player instanceof FakePlayer || !player.getAbilities().instabuild) offered.shrink(1);
                playSound(SoundEvents.IRON_GOLEM_REPAIR,.86f,1.05f+random.nextFloat()*.14f);
                world.sendParticles(ParticleTypes.WAX_OFF,getX(),getY(.64),getZ(),15,.4,.5,.4,.09);
                if (!(player instanceof FakePlayer)) report(player,true);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (offered.is(SinisterGears.BOOK.get())) {
            if (!level().isClientSide && !(player instanceof FakePlayer)) report(player,false);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(player,hand);
    }
    private void report(Player player,boolean repaired) {
        var line = Component.translatable(repaired ? "court.sinistergears.repaired" : "court.sinistergears.inspect",
                getDisplayName(),Mth.ceil(getHealth()),Mth.ceil(getMaxHealth()),
                ForgeRegistries.ITEMS.getValue(kind.repairMaterial()).getDescription());
        if (kind == SOLDIER) line.append(Component.translatable("court.sinistergears.shield",shieldPoints(),SHIELD_MAX));
        player.displayClientMessage(line,true);
    }
    @Override public boolean canSpawnArmor() { return false; }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(LIVERY,0);
        entityData.define(ACTION, 0L);
        entityData.define(SHIELD, SHIELD_MAX);
        entityData.define(BLOCK_AT,-100L);
        entityData.define(UNMASKED,false);
    }

    protected final void cue(int key) { entityData.set(ACTION,(level().getGameTime()<<4) | key); }
    protected final void resumeLeap(int elapsed) {
        resumeAction(LEAP,elapsed);
    }
    protected final void resumeAction(int key,int elapsed) {
        entityData.set(ACTION,(Math.max(0,level().getGameTime()-elapsed)<<4) | key);
    }
    public int action() { return (int)(entityData.get(ACTION) & 15); }
    public float actionAge(float partial) {
        return (level().getGameTime() - (entityData.get(ACTION) >>> 4)) + partial;
    }
    @Override protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new BattleGoal());
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }
    @Override public void setTarget(LivingEntity target) {
        if(target!=null && arena!=null && level() instanceof ServerLevel w
                && (!(w.getEntity(arena) instanceof Horologist host) || !host.opposed(this,target))) target=null;
        super.setTarget(kind==KING?null:target);
    }
    @Override public boolean canAttack(LivingEntity target) { return kind != KING && super.canAttack(target); }
    // Let the swept ram handle contacts. Vanilla body pushing would otherwise nudge
    // allies and add a second, unscaled impulse before the next AI tick.
    private boolean driving() { return kind==CHARIOT && action()==CHARGE && actionAge(0)<CHARGE_TICKS; }

    @Override protected void pushEntities() { if (!driving()) super.pushEntities(); }
    @Override public boolean doHurtTarget(Entity enemy) {
        if (kind == KING || kind == BISHOP || (kind == CHARIOT && !impact)) return false;
        return super.doHurtTarget(enemy);
    }
    @Override protected void tickDeath() {
        super.tickDeath();
        if (!(level() instanceof ServerLevel world)) return;
        if (deathTime==2 || deathTime==9 || deathTime==15) {
            double y=getY()+getBbHeight()*(deathTime==2?.61:deathTime==9?.39:.13);
            world.sendParticles(deathTime==15?ParticleTypes.SMOKE:ParticleTypes.ELECTRIC_SPARK,
                    getX(),y,getZ(),deathTime==2?13:7,.32,.16,.29,.05);
            if (deathTime==9) world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,getX(),y,getZ(),6,.27,.25,.23,.041);
            playSound(deathTime==2?SoundEvents.CHAIN_BREAK:SoundEvents.IRON_GOLEM_DAMAGE,.64f,deathTime==2?1.09f:.73f);
        }
    }

    @Override public void tick() {
        if(arena!=null && isAlive() && level() instanceof ServerLevel w && pauseContract(w)) return;
        super.tick();
        if (kind==BISHOP && isAggressive() && action()==CAST && actionAge(0)<32 && isAlive()) {
            // Keep the open missal and crozier pointed at the target, even on a
            // backward step. Leave movement yaw under the navigator's control.
            if (!level().isClientSide && getTarget()!=null) {
                var target=getTarget();
                yHeadRot=(float)(Mth.atan2(getX()-target.getX(),target.getZ()-getZ())*Mth.RAD_TO_DEG);
            }
            yBodyRot=yHeadRot;
        }
        if (level() instanceof ServerLevel world && isAlive()) {
            if (cooldown > 0) cooldown--;
            if (cutVictim != null && world.getGameTime() >= contactTime) {
                var enemy = cutVictim;
                cutVictim = null;
                if (!isNoAi() && (!isStaying() && !isCommanded() || getControllingPassenger() instanceof Player)
                        && !pacified() && inReach(enemy)) {
                    playSound(SoundEvents.PLAYER_ATTACK_SWEEP,.85f,kind == KNIGHT ? .81f : 1.05f);
                    doHurtTarget(enemy);
                }
            }
            if (kind == KING && getOwnerId() != null && ++decreeClock >= 200) {
                decreeClock = 0;
                decree(world);
            }
        }
    }

    private void decree(ServerLevel world) {
        int roll = random.nextInt(DECREES.length);
        var effect = DECREES[roll];
        cue(DECREE);
        for (var unit : world.getEntitiesOfClass(CourtServant.class,getBoundingBox().inflate(200),
                e -> e != this && e.isAlive() && getOwnerId().equals(e.getOwnerId()) && distanceToSqr(e) <= 40000.0)) {
            unit.addEffect(new MobEffectInstance(effect,300,effect==MobEffects.DAMAGE_RESISTANCE?1:2,false,true,true),this);
            world.sendParticles(roll == 0 ? ParticleTypes.CRIT : roll == 1 ? ParticleTypes.WAX_ON : ParticleTypes.HEART,
                    unit.getX(),unit.getY(.88),unit.getZ(),8,.46,.25,.46,.04);
        }
        world.sendParticles(ParticleTypes.END_ROD,getX(),getY(.9),getZ(),24,.48,.26,.48,.08);
        playSound(SoundEvents.BELL_RESONATE,1.3f,.7f+.15f*roll);
    }

    @Override public void setOwnerId(UUID owner) {
        if (allegiance!=null && !allegiance.equals(owner)) return;
        if (arena==null && kind != null && isAddedToWorld() && level() instanceof ServerLevel world && !isRemoved()) {
            var roll = CourtRoll.get(world);
            if (!roll.accepts(owner,kind,getUUID())) return;
            roll.bind(getUUID(),owner,kind);
        }
        super.setOwnerId(owner);
    }
    @Override public void setTrueOwner(LivingEntity owner) {
        if (owner == null) return;
        setOwnerId(owner.getUUID());
        // Goety also synchronises a numeric id. A rejected transfer must leave both ids intact.
        if (owner.getUUID().equals(getOwnerId())) setOwnerClientId(owner.getId());
    }
    @Override public void onAddedToWorld() {
        super.onAddedToWorld();
        if (arena==null && level() instanceof ServerLevel world) CourtRoll.get(world).bind(getUUID(),getOwnerId(),kind);
    }
    @Override public void onRemovedFromWorld() {
        if (level() instanceof ServerLevel world && getRemovalReason() != null && getRemovalReason().shouldDestroy())
            CourtRoll.get(world).release(getUUID());
        super.onRemovedFromWorld();
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if(arena!=null){
            tag.putUUID("Battle",arena);
            tag.putUUID("Captain",allegiance);
        }
        if(kind==BISHOP)tag.putBoolean("BishopPace",true);
        tag.putInt("DecreeClock",decreeClock);
        tag.putInt("CourtCooldown",cooldown);
        if (hasMask()) tag.putBoolean("MaskRemoved",isUnmasked());
        if (kind == SOLDIER) tag.putInt("ShieldPoints",shieldPoints());
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        if(tag.hasUUID("Battle") && tag.hasUUID("Captain")){
            arena=tag.getUUID("Battle");
            allegiance=tag.getUUID("Captain");
            entityData.set(LIVERY,arena.equals(allegiance)?-1:1);
        }
        super.readAdditionalSaveData(tag);
        if(kind==BISHOP && !tag.getBoolean("BishopPace")){
            var speed=getAttribute(Attributes.MOVEMENT_SPEED);
            if(speed!=null && speed.getBaseValue()==BishopFootwork.OLD_SPEED)
                speed.setBaseValue(BISHOP.speed);
        }
        if(allegiance!=null) setOwnerId(allegiance);
        if(crowned())setInvulnerable(true);
        // LivingEntity loads saved effects directly, bypassing canBeAffected.
        if (!level().isClientSide) removeEffect(MobEffects.POISON);
        decreeClock = Mth.clamp(tag.getInt("DecreeClock"),0,199);
        cooldown = Mth.clamp(tag.getInt("CourtCooldown"),0,80);
        if (hasMask()) entityData.set(UNMASKED,tag.getBoolean("MaskRemoved"));
        if (kind == SOLDIER) entityData.set(SHIELD,tag.contains("ShieldPoints",99)
                ? Mth.clamp(tag.getInt("ShieldPoints"),0,SHIELD_MAX) : SHIELD_MAX);
    }
    @Override protected SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.IRON_GOLEM_DEATH; }

    protected final boolean valid(LivingEntity other) {
        return other != null && other != this && other.isAlive() && other.level() == level()
                && !isPassengerOfSameVehicle(other) && MobUtil.canAttack(this,other);
    }
    protected final boolean inReach(LivingEntity enemy) {
        return valid(enemy) && distanceToSqr(enemy) <= kind.reach*kind.reach && hasLineOfSight(enemy);
    }
    /** A single snapshot of the exposed targets in the blade's footprint, including the
     * assigned target but never bystanders, teammates or the owner's other servants. */
    protected final List<LivingEntity> sweepTargets(Vec3 center,double radius,Vec3 facing,
                                                   double cosine,UUID intended) {
        var result = new ArrayList<LivingEntity>();
        AABB volume = new AABB(center,center).inflate(radius,1.9,radius);
        for (var unit : level().getEntitiesOfClass(LivingEntity.class,volume)) {
            if (!canSweep(unit,intended)) continue;
            Vec3 delta = unit.position().subtract(center).multiply(1,0,1);
            if (delta.horizontalDistanceSqr() > radius*radius) continue;
            if (facing!=null && delta.lengthSqr()>.01 && facing.dot(delta.normalize())<cosine) continue;
            if (sweepClear(center,unit)) result.add(unit);
        }
        return result;
    }
    protected final boolean clearRay(Vec3 from,Vec3 to) {
        return level().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,this)).getType()==HitResult.Type.MISS;
    }
    /** Use the identical vertical tolerance and low blade ray for planning and contact. */
    protected final boolean sweepClear(Vec3 center,LivingEntity unit) {
        return Math.abs(unit.getY()-center.y)<=SWEEP_HEIGHT && hasLineOfSight(unit)
                && clearRay(center.add(0,.84,0),new Vec3(unit.getX(),unit.getY(.55),unit.getZ()));
    }
    private boolean canSweep(LivingEntity unit,UUID intended) {
        if (!valid(unit) || unit.isSpectator() || isAlliedTo(unit) || MobUtil.areAllies(this,unit)
                || unit.getUUID().equals(getOwnerId()) || unit instanceof OwnableEntity pet
                     && getOwnerId()!=null && getOwnerId().equals(pet.getOwnerUUID())) return false;
        return unit.getUUID().equals(intended) || MobUtil.isOwnedTargetable(this,unit);
    }
    final boolean busyForCastling() {
        return committed() || driving() || cutVictim!=null || (action()==LEAP && actionAge(0)<24);
    }
    protected boolean committed() { return false; }
    protected final void startCut(LivingEntity enemy) {
        if (cooldown > 0 || cutVictim != null) return;
        if (getControllingPassenger() == null) lookAt(enemy,90,90);
        cue(CUT);
        cutVictim = enemy;
        // The sword must reach a victim on the cutting stroke, not on the backswing.
        contactTime = level().getGameTime() + (kind == KNIGHT ? isVehicle() ? 3 : 7 : 6);
        cooldown = kind == KNIGHT ? 18 : 22;
    }
    protected boolean openingStrike(LivingEntity enemy,boolean sight,double distance) { return false; }
    protected final Vec3 leadShot(LivingEntity enemy) {
        Vec3 aim = new Vec3(enemy.getX(), enemy.getY(.56), enemy.getZ()).subtract(CourtBolt.origin(this));
        Vec3 lead = enemy.getDeltaMovement().multiply(1,0,1).scale(Math.min(aim.length()/1.4,8));
        return aim.add(lead);
    }
    protected final void fire(Vec3 v) {
        cue(CAST);
        CourtBolt shot = new CourtBolt(this);
        shot.shoot(v.x,v.y,v.z,1.4f,0);
        level().addFreshEntity(shot);
        playSound(SoundEvents.EVOKER_CAST_SPELL,.75f,kind == QUEEN ? .77f : 1.45f);
        cooldown = kind == QUEEN ? 36 : 32;
    }

    private final class BattleGoal extends Goal {
        private int pathDelay, windup, running;
        private BishopFootwork footwork;
        private Vec3 heading = Vec3.ZERO, start = Vec3.ZERO;
        private final Set<UUID> struck = new HashSet<>();

        BattleGoal() { setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK)); }
        @Override public boolean canUse() {
            return kind != KING && !committed() && !(kind == KNIGHT && isVehicle()) && !isStaying() && !isCommanded()
                    && !pacified() && valid(getTarget());
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { pathDelay = 0; setAggressive(true); }
        @Override public void stop() {
            getNavigation().stop();
            footwork=null;
            if (running > 0 || windup > 0) cooldown = Math.max(cooldown,18);
            if (running>0) {
                setDeltaMovement(0,getDeltaMovement().y,0);
                cue(IMPACT);
            }
            windup = running = 0;
            struck.clear();
            setAggressive(false);
        }
        private void approach(LivingEntity enemy) {
            if (--pathDelay <= 0 || getNavigation().isDone()) {
                getNavigation().moveTo(enemy,1.0);
                pathDelay = 6;
            }
        }
        @Override public void tick() {
            if (running>0) { drive(); return; }
            LivingEntity enemy = getTarget();
            if (!valid(enemy) || committed() || kind == KNIGHT && isVehicle()) return;
            getLookControl().setLookAt(enemy,40,40);
            boolean sight = getSensing().hasLineOfSight(enemy);
            double distance = distanceToSqr(enemy);
            if (kind == CHARIOT) {
                ram(enemy,sight,distance);
                return;
            }
            if (kind == KNIGHT && openingStrike(enemy,sight,distance)) return;
            if (kind==BISHOP) BishopFootwork.reached(CourtServant.this,getNavigation().getPath());
            if (CourtServant.this instanceof QueenServant queen) {
                if (!queen.engage(enemy,sight,distance)) approach(enemy);
                else getNavigation().stop();
                return;
            }
            double range = kind == BISHOP ? 24 : kind.reach;
            if (!sight || distance > range*range) {
                if (footwork!=null) {
                    footwork=null;
                    pathDelay=0;
                }
                approach(enemy);
                return;
            }
            if (kind == BISHOP) {
                if (footwork==null) footwork=new BishopFootwork(CourtServant.this);
                footwork.tick(enemy);
                if (cooldown==0) fire(leadShot(enemy));
            } else {
                getNavigation().stop();
                if (cooldown==0) startCut(enemy);
            }
        }
        // A centred blow on level ground peaks just below three blocks to avoid
        // an extra point of ordinary falling damage on top of the ram's 28.
        private static final double RAM_SPEED=.82, OVERRUN=4, LAUNCH_SPEED=1.07;
        private Vec3 previous=Vec3.ZERO;
        private double finish;
        @Override public boolean canContinueToUse() {
            if (running>0) return isAlive() && !isStaying() && !isCommanded() && !pacified() && !isPassenger();
            return canUse();
        }
        private void braceFacing() {
            setYRot((float)(Mth.atan2(-heading.x,heading.z)*Mth.RAD_TO_DEG));
            yHeadRot=yBodyRot=getYRot();
            setXRot(0);
        }
        private void brake() {
            running=0;
            cooldown=34;
            cue(IMPACT);
            setDeltaMovement(0,getDeltaMovement().y,0);
            playSound(SoundEvents.PISTON_CONTRACT,.73f,.65f);
            struck.clear();
        }
        private void launch(LivingEntity victim,Vec3 before,Vec3 contact,double radius) {
            double gain=1-Mth.clamp(victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),0,1);
            // Replace the ordinary melee impulse produced by doHurtTarget. Don't double
            // the knockback, undo outright knockback cancellation, or eject passengers.
            if (gain<=0 || victim.isPassenger() || victim.getDeltaMovement().equals(before)) return;
            Vec3 step=position().subtract(previous);
            double run=step.horizontalDistance();
            Vec3 forward=run>1e-5 ? step.multiply(1,0,1).scale(1/run) : heading;
            Vec3 side=new Vec3(forward.z,0,-forward.x);
            // A glancing impact slides along the curved fender. The signed distance from
            // the swept centre line rotates the normal outward, regardless of world axes.
            double offset=Mth.clamp(contact.dot(side)/radius,-1,1);
            double lateral=offset*Math.sin(Math.toRadians(75));
            Vec3 out=forward.scale(Math.sqrt(1-lateral*lateral)).add(side.scale(lateral));
            double slope=run>1e-5 ? Math.atan2(step.y,run) : 0;
            double pitch=Mth.clamp(Math.toRadians(39-23*Math.abs(offset))
                    +slope*.4+Mth.clamp(contact.y,-1,1)*.08,Math.toRadians(10),Math.toRadians(55));
            Vec3 impulse=out.scale(Math.cos(pitch)).add(0,Math.sin(pitch),0).scale(LAUNCH_SPEED*gain);
            if (victim.onGround() && before.y<0) before=before.multiply(1,0,1);
            victim.setDeltaMovement(before.add(impulse));
            victim.hasImpulse=true;
            victim.hurtMarked=true;
        }
        private void drive() {
            // Trace the distance actually travelled. A dead, displaced or
            // replaced initial target cannot stop or turn a committed charge.
            getNavigation().stop();
            braceFacing();
            double covered=position().subtract(start).dot(heading);
            if (covered>.02) {
                Vec3 back=previous.subtract(position());
                var path=getBoundingBox().expandTowards(back).inflate(.015,.02,.015);
                for (var hit:level().getEntitiesOfClass(LivingEntity.class,path)) {
                    if (struck.contains(hit.getUUID()) || !ChariotFactions.canHit(CourtServant.this,hit)) continue;
                    Vec3 relative=hit.position().subtract(start);
                    double along=relative.dot(heading);
                    double across=Math.abs(relative.x*heading.z-relative.z*heading.x);
                    double radius=(getBbWidth()+hit.getBbWidth())*.5;
                    if (along<-.01 || along>covered+radius || across>radius || !hasLineOfSight(hit)) continue;
                    struck.add(hit.getUUID());
                    impact=true;
                    try {
                        Vec3 before=hit.getDeltaMovement();
                        Vec3 contact=hit.position().subtract(position());
                        float hp=hit.getHealth()+hit.getAbsorptionAmount();
                        if (doHurtTarget(hit)) {
                            if (hit.getHealth()+hit.getAbsorptionAmount()<hp) launch(hit,before,contact,radius);
                            playSound(SoundEvents.ANVIL_LAND,.56f,1.05f);
                            ((ServerLevel)level()).sendParticles(ParticleTypes.CRIT,hit.getX(),hit.getY(.55),hit.getZ(),9,.35,.28,.35,.055);
                        }
                    } finally { impact=false; }
                }
            }
            double left=finish-covered;
            if (left<=.04 || --running<=0 || horizontalCollision && covered>.01
                    && position().subtract(previous).dot(heading)<.01) {
                brake();
                return;
            }
            Vec3 step=heading.scale(Math.min(RAM_SPEED,left));
            if (!RamCourse.clear(CourtServant.this,heading,step)) {
                brake();
                return;
            }
            previous=position();
            setDeltaMovement(step.add(0,Math.min(0,getDeltaMovement().y),0));
            ((ServerLevel)level()).sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,getX(),getY(.42),getZ(),2,.45,.12,.45,.015);
        }
        private void ram(LivingEntity enemy,boolean sight,double distance) {
            if (!sight || distance>13*13 || Math.abs(enemy.getY()-getY())>1.5) {
                windup=0;
                approach(enemy);
                return;
            }
            getNavigation().stop();
            if (windup>0) {
                if (--windup==0) {
                    start=previous=position();
                    Vec3 aim=enemy.position().subtract(start).multiply(1,0,1);
                    heading=aim.lengthSqr()<.01 ? Vec3.directionFromRotation(0,getYRot()) : aim.normalize();
                    finish=aim.length()+OVERRUN;
                    struck.clear();
                    running=(int)Math.ceil(finish/RAM_SPEED)+7;
                    cue(CHARGE);
                    playSound(SoundEvents.PISTON_EXTEND,1f,.5f);
                    drive();
                }
            } else if (cooldown==0 && onGround()) {
                cue(BRACE);
                windup=10;
                playSound(SoundEvents.IRON_GOLEM_ATTACK,.7f,.63f);
            }
        }
    }
}
