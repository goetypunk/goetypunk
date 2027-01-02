package dev.sinistergears;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

import java.util.IdentityHashMap;
import java.util.Map;

/** One non-interactive marker carries the orbiting projections. Only the server spends them. */
@Mod.EventBusSubscriber(modid=SinisterGears.ID)
public final class RoyalGuard extends Entity {
    public static final RegistryObject<EntityType<RoyalGuard>> TYPE=SinisterGears.ENTITIES.register("royal_guard",
            ()->EntityType.Builder.<RoyalGuard>of(RoyalGuard::new,MobCategory.MISC)
                    .sized(.01f,.01f).fireImmune().noSave().noSummon().clientTrackingRange(6).updateInterval(2)
                    .build(SinisterGears.id("royal_guard").toString()));
    private static final EntityDataAccessor<Integer> OWNER=SynchedEntityData.defineId(RoyalGuard.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COUNT=SynchedEntityData.defineId(RoyalGuard.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SLOTS=SynchedEntityData.defineId(RoyalGuard.class,EntityDataSerializers.INT);
    private static final Map<ServerPlayer,RoyalGuard> ACTIVE=new IdentityHashMap<>();
    private static final int NORMAL_SLOTS=3, GEARED_SLOTS=4;
    private ServerPlayer caster;
    private long expires;

    public static void init(){}
    public RoyalGuard(EntityType<? extends RoyalGuard> type,Level level){
        super(type,level);
        noPhysics=true;
        setNoGravity(true);
    }
    @Override protected void defineSynchedData(){
        entityData.define(OWNER,-1);
        entityData.define(COUNT,0);
        entityData.define(SLOTS,NORMAL_SLOTS);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag){}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
    @Override public boolean canChangeDimensions(){return false;}
    @Override public boolean isAttackable(){return false;}
    @Override public boolean isIgnoringBlockTriggers(){return true;}
    @Override public boolean shouldRenderAtSqrDistance(double distance){return distance<96*96;}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(1.5,2,1.5);}

    public static boolean cast(ServerPlayer player){
        return cast(player,false);
    }
    static boolean cast(ServerPlayer player,boolean geared){
        if(!player.isAlive() || player.isSpectator() || player.isRemoved())return false;
        ServerLevel world=player.serverLevel();
        RoyalGuard guard=ACTIVE.get(player);
        boolean fresh=guard==null || guard.isRemoved() || guard.level()!=world;
        if(fresh){
            guard=new RoyalGuard(TYPE.get(),world);
            guard.caster=player;
            guard.entityData.set(OWNER,player.getId());
        }
        guard.setPos(player.position());
        int slots=geared?GEARED_SLOTS:NORMAL_SLOTS;
        guard.expires=world.getGameTime()+(geared?16:12)*20;
        guard.entityData.set(SLOTS,slots);
        guard.entityData.set(COUNT,slots);
        if(fresh){
            if(!world.addFreshEntity(guard))return false;
            RoyalGuard previous=ACTIVE.put(player,guard);
            if(previous!=null)previous.discard();
        }
        guard.playSound(SoundEvents.AMETHYST_BLOCK_CHIME,1.2f,.78f);
        return true;
    }

    int remaining(){return entityData.get(COUNT);}
    Player owner(){return level().getEntity(entityData.get(OWNER)) instanceof Player p?p:null;}
    private boolean active(){
        return caster!=null && caster.isAlive() && !caster.isRemoved() && !caster.isSpectator()
                && caster.level()==level() && !isRemoved() && level().getGameTime()<expires && remaining()>0;
    }
    @Override public void tick(){
        super.tick();
        if(level().isClientSide)return;
        if(!active() || ACTIVE.get(caster)!=this)discard();
        else setPos(caster.position());
    }

    // Keep each slot on its own orbit after a hit so the surviving guards never jump.
    double angle(int slot,float partial){
        return Math.PI*2*((level().getGameTime()%160+partial)/160.0+slot/(double)entityData.get(SLOTS));
    }
    static Vec3 offset(Player player,double angle){
        return new Vec3(.95*Math.cos(angle),player.getBbHeight()*.41+.035*Math.sin(2*angle),.95*Math.sin(angle));
    }
    private static boolean attack(DamageSource source,ServerPlayer target){
        if(!(source.getEntity() instanceof LivingEntity attacker) || attacker==target
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.IS_EXPLOSION))return false;
        if(source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile)return true;
        return source.getDirectEntity()==attacker && (source.is(DamageTypes.MOB_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO) || source.is(DamageTypes.PLAYER_ATTACK)
                || source.is(DamageTypes.STING));
    }

    // At this point shields, resistance, absorption and earlier cancellations have had their turn.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void intercept(LivingDamageEvent event){
        if(!(event.getEntity() instanceof ServerPlayer player) || event.getAmount()<=0)return;
        RoyalGuard guard=ACTIVE.get(player);
        if(guard==null || !guard.active() || !attack(event.getSource(),player))return;
        event.setCanceled(true);
        int slot=guard.remaining()-1;
        guard.entityData.set(COUNT,slot);
        Vec3 point=player.position().add(offset(player,guard.angle(slot,0)));
        ServerLevel world=player.serverLevel();
        world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,Blocks.GOLD_BLOCK.defaultBlockState()),
                point.x,point.y,point.z,22,.10,.17,.10,.08);
        world.sendParticles(ParticleTypes.END_ROD,point.x,point.y,point.z,8,.09,.13,.09,.045);
        world.playSound(null,point.x,point.y,point.z,SoundEvents.AMETHYST_BLOCK_BREAK,SoundSource.PLAYERS,1.25f,.76f+.17f*slot);
        world.playSound(null,point.x,point.y,point.z,SoundEvents.SHIELD_BLOCK,SoundSource.PLAYERS,.65f,1.22f);
        if(slot==0)guard.discard();
    }

    private static void clear(ServerPlayer player){
        RoyalGuard guard=ACTIVE.remove(player);
        if(guard!=null)guard.discard();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void death(LivingDeathEvent event){
        if(event.getEntity() instanceof ServerPlayer player)clear(player);
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event){
        // Includes logout, dimension transfers and unloads of the marker's chunk.
        if(event.getEntity() instanceof ServerPlayer player)clear(player);
        else if(event.getEntity() instanceof RoyalGuard guard && guard.caster!=null)ACTIVE.remove(guard.caster,guard);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ACTIVE.clear();}
}
