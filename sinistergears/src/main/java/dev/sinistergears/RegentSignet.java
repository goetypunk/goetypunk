package dev.sinistergears;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.FakePlayer;
import java.util.List;

/** A castle with a permanent vassal. Both landing volumes must be clear. */
public final class RegentSignet extends Item {
    RegentSignet(){super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());}
    @Override public void appendHoverText(ItemStack s,Level level,List<Component> lines,TooltipFlag flags){
        lines.add(Gambit.line("signet_tip").withStyle(net.minecraft.ChatFormatting.GOLD));
    }
    private static boolean clear(ServerLevel world,LivingEntity mover,LivingEntity other){
        Vec3 dest=other.position();
        var box=mover.getBoundingBox().move(dest.subtract(mover.position()));
        var floor=BlockPos.containing(dest.add(0,-.05,0));
        return world.getWorldBorder().isWithinBounds(box) && world.hasChunkAt(floor)
                && world.getBlockState(floor).isFaceSturdy(world,floor,Direction.UP)
                && world.noCollision(mover,box) && !world.containsAnyLiquid(box)
                && world.getEntitiesOfClass(LivingEntity.class,box,e->e!=other && e!=mover && e.isAlive() && !e.isSpectator()).isEmpty();
    }
    private static boolean free(LivingEntity unit){
        return unit.onGround() && unit.isAlive() && !unit.isSleeping() && !unit.isPassenger() && !unit.isVehicle()
                && !QueenServant.sealed(unit) && !(unit instanceof QueenServant queen && queen.holding());
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player actor,InteractionHand hand){
        ItemStack seal=actor.getItemInHand(hand);
        if(level.isClientSide)return InteractionResultHolder.success(seal);
        if(!(actor instanceof ServerPlayer player) || actor instanceof FakePlayer || player.isSpectator()
                || player.getCooldowns().isOnCooldown(this) || !free(actor))return InteractionResultHolder.fail(seal);
        ServerLevel world=player.serverLevel();
        if(ArenaBook.get(world).protectedAtBoard(player))return InteractionResultHolder.fail(seal);
        Vec3 eye=actor.getEyePosition();
        Vec3 end=actor.pick(16,1,false).getLocation();
        var hit=ProjectileUtil.getEntityHitResult(world,actor,eye,end,new AABB(eye,end).inflate(2),
                e->e instanceof CourtServant c && !c.hired() && player.getUUID().equals(c.getOwnerId()));
        if(hit==null || !(hit.getEntity() instanceof CourtServant unit) || actor.distanceToSqr(unit)>256
                || !free(unit) || (unit.action()==CourtServant.CHARGE && unit.actionAge(0)<CourtServant.CHARGE_TICKS) || !clear(world,unit,actor) || !clear(world,actor,unit)){
            player.displayClientMessage(Gambit.line("signet_lost"),true);
            return InteractionResultHolder.fail(seal);
        }
        Vec3 from=player.position(),to=unit.position();
        unit.getNavigation().stop();
        unit.teleportTo(from.x,from.y,from.z);
        player.connection.teleport(to.x,to.y,to.z,player.getYRot(),player.getXRot());
        for(var e:new LivingEntity[]{unit,actor}){
            e.setDeltaMovement(Vec3.ZERO);
            e.fallDistance=0;
            e.hurtMarked=true;
            world.sendParticles(ParticleTypes.END_ROD,e.getX(),e.getY(.55),e.getZ(),28,.43,.69,.43,.05);
            world.playSound(null,e.blockPosition(),SoundEvents.BELL_RESONATE,SoundSource.PLAYERS,1.3f,.72f);
        }
        player.getCooldowns().addCooldown(this,600);
        return InteractionResultHolder.consume(seal);
    }
}
