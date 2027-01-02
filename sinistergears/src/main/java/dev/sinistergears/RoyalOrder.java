package dev.sinistergears;

import com.Polarice3.Goety.api.entities.IOwned;
import com.Polarice3.Goety.utils.SEHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.registries.RegistryObject;
import java.util.UUID;

/** Both pieces share the cast site locked when the wand finishes charging.
 * Later movement cannot change the ranks, files or diagonals. */
public final class RoyalOrder extends Entity {
    public static final RegistryObject<EntityType<RoyalOrder>> TYPE=SinisterGears.ENTITIES.register("royal_order",
            ()->EntityType.Builder.<RoyalOrder>of(RoyalOrder::new,MobCategory.MISC)
                    .sized(.1f,.1f).fireImmune().noSave().noSummon().clientTrackingRange(6)
                    .build(SinisterGears.id("royal_order").toString()));
    private static final EntityDataAccessor<Long> START=SynchedEntityData.defineId(RoyalOrder.class,EntityDataSerializers.LONG);
    private UUID owner;
    private Verdict pattern;
    private float damageScale=1f;

    public static void init(){}
    public RoyalOrder(EntityType<? extends RoyalOrder> type,Level level){
        super(type,level);
        noPhysics=true;
        setNoGravity(true);
    }
    @Override protected void defineSynchedData(){entityData.define(START,-1L);}
    @Override protected void readAdditionalSaveData(CompoundTag t){}
    @Override protected void addAdditionalSaveData(CompoundTag t){}
    @Override public boolean canChangeDimensions(){return false;}
    @Override public boolean shouldRenderAtSqrDistance(double d){return d<96*96;}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(8,6,8);}

    static boolean cast(ServerPlayer player,Vec3 square){
        return cast(player,square,false);
    }
    static boolean cast(ServerPlayer player,Vec3 square,boolean geared){
        ServerLevel world=player.serverLevel();
        var seal=new RoyalOrder(TYPE.get(),world);
        seal.owner=player.getUUID();
        // Snapshot both impacts now. A later hand swap cannot change the active order.
        seal.damageScale=geared?1.25f:1f;
        seal.setPos(square);
        seal.setYRot(player.getYRot());
        seal.entityData.set(START,world.getGameTime());
        if(!world.addFreshEntity(seal))return false;
        seal.playSound(SoundEvents.BELL_RESONATE,1.3f,.62f);
        return true;
    }

    Verdict decree(){
        long start=entityData.get(START);
        if(pattern==null || pattern.at!=start)
            pattern=Verdict.playerOrder(start,position());
        return pattern;
    }

    private static boolean canStrike(ServerPlayer player,LivingEntity e){
        if(e==player || !e.isAlive() || e.isSpectator() || !e.isAttackable() || e.isInvulnerable()
                || e.isAlliedTo(player) || player.isAlliedTo(e) || SEHelper.isAlly(player,e)
                || e instanceof OwnableEntity pet && pet.getOwnerUUID()!=null
                || e instanceof AbstractHorse horse && horse.isTamed()
                || e instanceof TamableAnimal pet && pet.isTame()
                || e instanceof NeutralMob neutral && !neutral.isAngryAt(player))return false;
        if(e instanceof Player other){
            // The wielder's Grimoire of Goodwill is directional. An opponent cannot
            // make themselves immune by adding the wielder to their own book.
            return player.serverLevel().getServer().isPvpAllowed() && player.canHarmPlayer(other)
                    && !other.isCreative() && !other.getAbilities().invulnerable
                    && !ChariotFactions.sameParty(player,other);
        }
        if(e instanceof Horologist king)return king.contesting() && !king.playing();
        if(e instanceof IOwned servant)return servant.isHostile() && servant.getOwnerId()==null;
        return e instanceof Enemy || e instanceof Animal || e instanceof WaterAnimal
                || e instanceof AmbientCreature || e instanceof Mob mob && mob.getTarget()==player;
    }

    @Override public void tick(){
        super.tick();
        if(!(level() instanceof ServerLevel world))return;
        Verdict v=decree();
        int age=v.age(world.getGameTime());
        var player=owner==null?null:world.getPlayerByUUID(owner);
        if(!(player instanceof ServerPlayer user) || !user.isAlive() || user.isSpectator()
                || age<0 || age>v.lastHit()+5 || ArenaBook.get(world).protectedAtBoard(user)){
            discard();
            return;
        }
        int beat=v.upcoming(age);
        if(beat<0)return;
        int left=v.contact(beat)-age;
        v.royalEffects(this,world,beat,left);
        if(left!=0)return;
        // Test a creature once per impact even at the crossing. Cover and
        // knockback are relative to the seal, never the player's later position.
        Vec3 eye=position().add(0,1.5,0);
        for(var e:world.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(8,5,8),foe->canStrike(user,foe))){
            if(e.getY()>getY()+2.75 || e.getBoundingBox().maxY<getY()-1.6
                    || v.wave(beat).stream().noneMatch(zone->zone.contains(e.position()))
                    || world.clip(new ClipContext(eye,e.getEyePosition(),ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE,this)).getType()!=HitResult.Type.MISS)continue;
            if(e.hurt(damageSources().playerAttack(user),v.damageAt(beat)*damageScale))
                e.knockback(v.impulse(beat),getX()-e.getX(),getZ()-e.getZ());
        }
    }
}
