package dev.sinistergears;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

/** Drop from the clock. Save a safe square, then optionally castle back for five seconds.
 * Returning never rewinds inventory, effects or health. */
public final class BorrowedSecond extends Item {
    public BorrowedSecond(){super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());}
    @Override public boolean isFoil(ItemStack item){return item.getTagElement("Square")!=null || super.isFoil(item);}
    private static boolean current(ItemStack item,Level world){
        var t=item.getTagElement("Square");
        return t!=null && world.getGameTime()>=t.getLong("When") && world.getGameTime()-t.getLong("When")<=100;
    }
    @Override public void inventoryTick(ItemStack item,Level world,net.minecraft.world.entity.Entity owner,int slot,boolean active){
        if(!world.isClientSide && item.getTagElement("Square")!=null && !current(item,world)) item.removeTagKey("Square");
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player actor,InteractionHand hand){
        ItemStack item=actor.getItemInHand(hand);
        if(level.isClientSide) return InteractionResultHolder.success(item);
        if(!(actor instanceof ServerPlayer player) || actor instanceof FakePlayer || player.isPassenger()
                || player.isSpectator() || player.isSleeping() || QueenServant.sealed(player))
            return InteractionResultHolder.fail(item);
        ServerLevel world=player.serverLevel();
        if(ArenaBook.get(world).protectedAtBoard(player)) return InteractionResultHolder.fail(item);
        var t=item.getTagElement("Square");
        if(t!=null && t.hasUUID("Who") && current(item,world) && player.getUUID().equals(t.getUUID("Who"))
                && world.dimension().location().toString().equals(t.getString("Dim"))){
            var dest=new Vec3(t.getDouble("X"),t.getDouble("Y"),t.getDouble("Z"));
            var box=player.getBoundingBox().move(dest.subtract(player.position()));
            if(player.distanceToSqr(dest)>24*24 || !world.hasChunkAt(BlockPos.containing(dest))
                    || !world.getWorldBorder().isWithinBounds(box) || !world.noCollision(player,box)
                    || world.containsAnyLiquid(box) || !world.getBlockState(BlockPos.containing(dest.add(0,-.08,0))).blocksMotion()){
                player.displayClientMessage(Gambit.line("lost"),true);
                return InteractionResultHolder.fail(item);
            }
            world.sendParticles(ParticleTypes.REVERSE_PORTAL,player.getX(),player.getY(.5),player.getZ(),36,.45,.75,.45,.08);
            player.connection.teleport(dest.x,dest.y,dest.z,player.getYRot(),player.getXRot());
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance=0;
            player.hurtMarked=true;
            world.sendParticles(ParticleTypes.END_ROD,dest.x,dest.y+.65,dest.z,30,.4,.7,.4,.1);
            player.playSound(SoundEvents.BELL_RESONATE,1,.92f);
            player.getCooldowns().addCooldown(this,500);
            item.removeTagKey("Square");
        }else{
            if(!player.onGround() || player.isInWaterOrBubble() || player.isInLava()){
                player.displayClientMessage(Gambit.line("floor"),true);
                return InteractionResultHolder.fail(item);
            }
            var square=new CompoundTag();
            square.putLong("When",level.getGameTime());
            square.putUUID("Who",player.getUUID());
            square.putString("Dim",level.dimension().location().toString());
            square.putDouble("X",player.getX());square.putDouble("Y",player.getY());square.putDouble("Z",player.getZ());
            item.addTagElement("Square",square);
            player.playSound(SoundEvents.CHAIN_PLACE,1,1.25f);
            player.getCooldowns().addCooldown(this,6);
            player.displayClientMessage(Gambit.line("held"),true);
        }
        return InteractionResultHolder.consume(item);
    }
}
