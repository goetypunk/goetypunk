package dev.sgtest;

import com.Polarice3.Goety.api.items.magic.IWand;
import com.Polarice3.Goety.api.magic.ISpell;
import com.Polarice3.Goety.common.items.ModItems;
import com.Polarice3.Goety.common.items.magic.MagicFocus;
import com.Polarice3.Goety.utils.WandUtil;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.sinistergears.FocusItems;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.UUID;

public class FocusTest {
    private static void require(boolean value, String what) {
        if (!value) throw new IllegalStateException("SG focus check failed - " + what);
    }

    private static ISpell equip(ServerPlayer player, Item focus) {
        ItemStack wand = new ItemStack(ModItems.DARK_WAND.get());
        require(IWand.getItemHandler(wand).insertItem(0, new ItemStack(focus), false).isEmpty(),
                "dark wand rejected " + focus);
        player.setItemInHand(InteractionHand.MAIN_HAND, wand);
        ISpell spell = ((IWand) wand.getItem()).getSpell(wand);
        require(spell != null && spell == ((MagicFocus) focus).getSpell(), "wand resolution " + focus);
        try {
            Class<?> cache = Class.forName("com.Polarice3.Goety.utils.SpellItemCache");
            Object entries = cache.getMethod("itemsFor", ISpell.class).invoke(null, spell);
            require(entries instanceof java.util.List<?> items && items.contains(focus), "Goety cooldown cache " + focus);
        } catch (ClassNotFoundException legacy) {
            // 2.5.54.0 resolves the item directly when applying cooldowns.
            require(IWand.getFocus(wand).is(focus), "legacy wand slot " + focus);
        } catch (ReflectiveOperationException incompatible) {
            throw new IllegalStateException("Unable to read Goety cooldown cache", incompatible);
        }
        return spell;
    }

    private static void cast(ISpell spell, ServerLevel level, ServerPlayer player) {
        spell.SpellResult(level, player, player.getMainHandItem(), WandUtil.getStats(player, spell));
    }

    public static void check(ServerLevel level, ServerPlayer player, BlockPos pos) {
        Vec3 old = player.position();
        float oldHead=player.getYHeadRot(), oldYaw = player.getYRot(), oldPitch = player.getXRot();
        boolean sneak = player.isShiftKeyDown();
        ItemStack hand = player.getMainHandItem();
        Vec3 here = Vec3.atBottomCenterOf(pos.above(5));
        BlockPos shaft = pos.above(6).south(6);
        Zombie zombie = new Zombie(level);
        Zombie remote = new Zombie(level);
        Cow cow = new Cow(EntityType.COW, level);
        ItemEntity drop = new ItemEntity(level, here.x, here.y, here.z + 3, new ItemStack(Items.COPPER_INGOT));
        ItemEntity locked = new ItemEntity(level, here.x + 1, here.y, here.z + 3, new ItemStack(Items.DIAMOND));
        boolean placed = false;
        try {
            player.moveTo(here.x, here.y, here.z, 0, 0);
            player.setYHeadRot(0);player.setShiftKeyDown(false);
            equip(player, FocusItems.CORVID_FOCUS.get());
            ISpell blade = equip(player, FocusItems.FLYWHEEL_FOCUS.get());
            zombie.setPos(here.add(2, 0, 0));
            cow.setPos(here.add(-2, 0, 0));
            remote.setPos(here.add(1.5, 0, 5));
            require(level.addFreshEntity(zombie) && level.addFreshEntity(cow) && level.addFreshEntity(remote),
                    "test mobs failed to spawn");
            cast(blade, level, player);
            float hit = zombie.getMaxHealth() - zombie.getHealth();
            require(hit > 0 && zombie.getDeltaMovement().x > 0, "local flywheel damage and knockback");
            require(cow.getHealth() == cow.getMaxHealth(), "passive animal protection");
            require(remote.getHealth() == remote.getMaxHealth(), "outside local radius");
            require(level.isEmptyBlock(shaft), "test shaft position occupied");
            placed = level.setBlockAndUpdate(shaft, ForgeRegistries.BLOCKS.getValue(
                    new ResourceLocation("create", "shaft")).defaultBlockState());
            require(placed && level.getBlockEntity(shaft) instanceof KineticBlockEntity, "Create shaft");
            ((KineticBlockEntity) level.getBlockEntity(shaft)).setSpeed(-128);
            player.setXRot((float) Math.toDegrees(Math.atan2(player.getEyeY() - shaft.getY() - 0.5, 6)));
            cast(blade, level, player);
            float driven = remote.getMaxHealth() - remote.getHealth();
            require(driven > hit, "remote flywheel did not boost damage, local=" + hit + " remote=" + driven);
            player.setXRot(0);
            ISpell magnet = equip(player, FocusItems.POLARITY_FOCUS.get());
            drop.setDeltaMovement(Vec3.ZERO);
            locked.setDeltaMovement(Vec3.ZERO);
            locked.setTarget(UUID.randomUUID());
            require(level.addFreshEntity(drop) && level.addFreshEntity(locked), "test items failed to spawn");
            cast(magnet, level, player);
            require(drop.getDeltaMovement().z < 0, "polarity did not attract");
            player.setShiftKeyDown(true);
            cast(magnet, level, player);
            require(drop.getDeltaMovement().z > 0, "polarity did not eject");
            require(locked.getDeltaMovement().lengthSqr() == 0, "pickup restriction");
            System.out.println("SG FOCUS PASS - 3 dark wand inserts & spell lookups, flywheel damage "
                    + hit + " / " + driven + " at -128 RPM, passive protection, both polarities & pickup lock");
        } finally {
            if (placed) level.removeBlock(shaft, false);
            zombie.discard();
            cow.discard();
            remote.discard();
            drop.discard();
            locked.discard();
            player.moveTo(old.x, old.y, old.z, oldYaw, oldPitch);
            player.setYHeadRot(oldHead);player.setShiftKeyDown(sneak);
            player.setItemInHand(InteractionHand.MAIN_HAND, hand);
        }
    }
}

