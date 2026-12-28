package dev.sinistergears;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Never turn a player's network tick off. Reject actions on the authoritative side instead. */
@Mod.EventBusSubscriber(modid=SinisterGears.ID)
public final class ChestLockEvents {
    private static boolean locked(Entity entity) {
        return QueenServant.sealed(entity) || entity instanceof QueenServant queen && queen.holding();
    }
    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        // Clear only our own stop bit. The loaded queen reacquires it on its first tick.
        if (!event.getLevel().isClientSide) QueenServant.thaw(event.getEntity());
    }
    @SubscribeEvent public static void shift(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityMounting() instanceof Player p
                && p.isShiftKeyDown() && QueenServant.sealed(p)) event.setCanceled(true);
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent event) {
        if (event.isCancelable() && QueenServant.sealed(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void attack(AttackEntityEvent event) {
        if (QueenServant.sealed(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void mine(PlayerEvent.BreakSpeed event) {
        if (QueenServant.sealed(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void use(LivingEntityUseItemEvent.Start event) {
        if (locked(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void teleport(EntityTeleportEvent event) {
        if (event.isCancelable() && locked(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGH) public static void strike(LivingAttackEvent event) {
        Entity source=event.getSource().getDirectEntity();
        if (source instanceof LivingEntity living && QueenServant.sealed(living)) event.setCanceled(true);
    }
}
