package dev.sinistergears;

import com.Polarice3.Goety.api.magic.SpellType;
import com.Polarice3.Goety.common.magic.Spell;
import com.Polarice3.Goety.common.magic.SpellStat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

/** Each focus has a distinct spell identity and a separate Goety cooldown.
 * All target checks here are side-effect free: the wand runs them before
 * spending souls. No caster-specific state is kept on the item singleton. */
abstract class RegentSpell extends Spell {
    private static final int EXCHANGE_RANGE=24;
    @Override public final SpellType getSpellType(){return GearTypes.SPELL;}

    private static boolean ready(ServerLevel world,LivingEntity caster){
        return caster instanceof ServerPlayer player && !(player instanceof FakePlayer)
                && player.level()==world && player.isAlive() && !player.isSpectator()
                && !player.isSleeping() && !QueenServant.sealed(player)
                && !ArenaBook.get(world).protectedAtBoard(player);
    }
    @Override public boolean conditionsMet(ServerLevel world,LivingEntity caster,SpellStat stats){
        return ready(world,caster);
    }
    static final class Edict extends RegentSpell {
        private static final int RANGE=45;
        @Override public SpellStat defaultStats(){return super.defaultStats().setRange(RANGE);}
        @Override public int defaultSoulCost(){return 40;}
        @Override public int defaultCastDuration(){return 20;}
        @Override public int defaultSpellCooldown(){return 500;}
        @Override public SoundEvent CastingSound(){return SoundEvents.BELL_RESONATE;}
        // The block outline caps the entity ray. Nothing behind the selected
        // block can pull the seal through a wall, even during the last tick.
        private Vec3 anchor(ServerLevel world,ServerPlayer player){
            if(isShifting(player))return player.position();
            Vec3 eye=player.getEyePosition();
            HitResult surface=player.pick(RANGE,1,false);
            Vec3 end=surface.getLocation();
            var hit=ProjectileUtil.getEntityHitResult(player,eye,end,new AABB(eye,end).inflate(1),
                    e->e instanceof LivingEntity living && living.isAlive() && !(e instanceof ArmorStand)
                            && e.isPickable() && !e.isSpectator() && !e.isInvisibleTo(player),
                    eye.distanceToSqr(end));
            if(hit!=null){
                Entity target=hit.getEntity();
                if(player.distanceToSqr(target)>RANGE*RANGE
                        || !world.getWorldBorder().isWithinBounds(target.blockPosition()))return null;
                return target.position();
            }
            if(!(surface instanceof BlockHitResult block) || surface.getType()!=HitResult.Type.BLOCK)return null;
            BlockPos at=block.getBlockPos();
            if(!world.hasChunkAt(at) || !world.getWorldBorder().isWithinBounds(at))return null;
            var state=world.getBlockState(at);
            var shape=state.getCollisionShape(world,at);
            if(shape.isEmpty())shape=state.getShape(world,at);
            if(shape.isEmpty())return null;
            // Keep the glyph visible on slabs and other non-full surfaces.
            Vec3 top=Vec3.atBottomCenterOf(at).add(0,shape.max(Direction.Axis.Y),0);
            return top.distanceToSqr(player.position())<=RANGE*RANGE
                    && !world.isOutsideBuildHeight(BlockPos.containing(top))?top:null;
        }
        @Override public boolean conditionsMet(ServerLevel world,LivingEntity caster,SpellStat stats){
            return ready(world,caster) && anchor(world,(ServerPlayer)caster)!=null;
        }
        @Override public void SpellResult(ServerLevel world,LivingEntity caster,ItemStack wand,SpellStat stats){
            if(!ready(world,caster))return;
            ServerPlayer player=(ServerPlayer)caster;
            Vec3 square=anchor(world,player);
            if(square!=null)RoyalOrder.cast(player,square,rightStaff(wand));
        }
    }

    static final class Guard extends RegentSpell {
        @Override public int defaultSoulCost(){return 30;}
        @Override public int defaultCastDuration(){return 15;}
        @Override public int defaultSpellCooldown(){return 600;}
        @Override public SoundEvent CastingSound(){return SoundEvents.AMETHYST_BLOCK_CHIME;}
        @Override public void SpellResult(ServerLevel world,LivingEntity caster,ItemStack wand,SpellStat stats){
            if(ready(world,caster))RoyalGuard.cast((ServerPlayer)caster,rightStaff(wand));
        }
    }

    static final class Exchange extends RegentSpell {
        @Override public int defaultSoulCost(){return 16;}
        @Override public int defaultCastDuration(){return 10;}
        @Override public int defaultSpellCooldown(){return 160;}
        @Override public SoundEvent CastingSound(){return SoundEvents.CHAIN_PLACE;}
        @Override public boolean conditionsMet(ServerLevel world,LivingEntity caster,SpellStat stats){
            return ready(world,caster) && ally(world,(ServerPlayer)caster)!=null;
        }
        @Override public void SpellResult(ServerLevel world,LivingEntity caster,ItemStack wand,SpellStat stats){
            if(!ready(world,caster))return;
            ServerPlayer player=(ServerPlayer)caster;
            var unit=ally(world,player);
            if(unit!=null)castle(world,player,unit,rightStaff(wand));
        }
    }

    private static CourtServant ally(ServerLevel world,ServerPlayer player){
        var eye=player.getEyePosition();
        var end=player.pick(EXCHANGE_RANGE,1,false).getLocation();
        var hit=ProjectileUtil.getEntityHitResult(player,eye,end,new AABB(eye,end).inflate(1),
                e->e instanceof LivingEntity && e.isPickable() && !e.isSpectator(),eye.distanceToSqr(end));
        if(hit==null || !(hit.getEntity() instanceof CourtServant unit) || unit.hired()
                || !player.getUUID().equals(unit.getOwnerId()) || player.distanceToSqr(unit)>EXCHANGE_RANGE*EXCHANGE_RANGE
                || !player.hasLineOfSight(unit) || unit.busyForCastling() || !free(unit) || !free(player)
                || !fits(world,unit,player) || !fits(world,player,unit))return null;
        return unit;
    }

    private static boolean free(LivingEntity e){
        return e.isAlive() && e.onGround() && !e.isPassenger() && !e.isVehicle() && !e.isSleeping()
                && !e.isFallFlying() && !QueenServant.sealed(e);
    }

    private static boolean fits(ServerLevel world,LivingEntity mover,LivingEntity other){
        Vec3 dest=other.position();
        AABB box=mover.getDimensions(Pose.STANDING).makeBoundingBox(dest);
        BlockPos floor=BlockPos.containing(dest.add(0,-.05,0));
        if(!world.getWorldBorder().isWithinBounds(box) || !world.hasChunkAt(floor)
                || !world.getBlockState(floor).isFaceSturdy(world,floor,Direction.UP)
                || !world.noCollision(mover,box) || world.containsAnyLiquid(box)
                || !world.getEntitiesOfClass(LivingEntity.class,box,e->e!=other && e!=mover && e.isAlive() && !e.isSpectator()).isEmpty())
            return false;
        // A body may be wider than its destination's current occupant.
        for(var pos:BlockPos.betweenClosed(BlockPos.containing(box.minX,box.minY-.05,box.minZ),
                BlockPos.containing(box.maxX,box.maxY,box.maxZ))){
            var state=world.getBlockState(pos);
            if(state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)
                    || state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.POWDER_SNOW)
                    || state.is(Blocks.END_PORTAL) || state.is(Blocks.NETHER_PORTAL)
                    || state.is(Blocks.CACTUS) || state.is(Blocks.SWEET_BERRY_BUSH))return false;
        }
        return true;
    }

    private static void castle(ServerLevel world,ServerPlayer player,CourtServant unit,boolean geared){
        Vec3 from=player.position(),to=unit.position();
        unit.getNavigation().stop();
        unit.teleportTo(from.x,from.y,from.z);
        player.connection.teleport(to.x,to.y,to.z,player.getYRot(),player.getXRot());
        FocusEffects.arc(world,from.add(0,1,0),to.add(0,1,0),true);
        for(var e:new LivingEntity[]{unit,player}){
            e.setDeltaMovement(Vec3.ZERO);
            e.fallDistance=0;
            e.hurtMarked=true;
            e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,geared?100:60,2),player);
            if(geared)e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,100,1),player);
            world.sendParticles(ParticleTypes.END_ROD,e.getX(),e.getY(.55),e.getZ(),28,.43,.69,.43,.05);
            world.playSound(null,e.blockPosition(),SoundEvents.BELL_RESONATE,SoundSource.PLAYERS,1.3f,.72f);
        }
    }
}
