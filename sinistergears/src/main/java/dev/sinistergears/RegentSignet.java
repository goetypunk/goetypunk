package dev.sinistergears;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Cast at the wielder's feet. Looking at a creature never moves the centre. */
@Mod.EventBusSubscriber(modid=SinisterGears.ID)
public final class RegentSignet extends Item {
    RegentSignet(){super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());}

    @SubscribeEvent public static void interact(PlayerInteractEvent event){
        if(!(event instanceof PlayerInteractEvent.EntityInteractSpecific)
                && !(event instanceof PlayerInteractEvent.EntityInteract))return;
        if(event.getItemStack().getItem() instanceof RegentSignet seal){
            event.setCanceled(true);
            event.setCancellationResult(seal.activate(event.getEntity()));
        }
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        return new InteractionResultHolder<>(activate(player),player.getItemInHand(hand));
    }
    @Override public InteractionResult useOn(UseOnContext context){
        return context.getPlayer()==null?InteractionResult.PASS:activate(context.getPlayer());
    }
    private InteractionResult activate(Player actor){
        if(actor.level().isClientSide)return InteractionResult.SUCCESS;
        if(!(actor instanceof ServerPlayer player) || player instanceof FakePlayer || !player.isAlive()
                || player.isSpectator() || player.isSleeping() || QueenServant.sealed(player)
                || player.getCooldowns().isOnCooldown(this)
                || ArenaBook.get(player.serverLevel()).protectedAtBoard(player)
                || !RoyalOrder.cast(player))return InteractionResult.FAIL;
        player.getCooldowns().addCooldown(this,25*20);
        return InteractionResult.CONSUME;
    }
}
