package dev.sinistergears;

import com.Polarice3.Goety.common.items.magic.DarkStaff;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Stable item id for existing wands. Goety handles sockets, spell selection
 * and the same main-hand attributes as its other specialized staves. */
public final class EscapementWand extends DarkStaff {
    public EscapementWand() { super(4.0, GearTypes.SPELL); }

    static final int WIND=2, OPEN=6;

    @Override public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        super.onUseTick(level,user,stack,remaining);
        if(level.isClientSide || !user.isUsingItem() || user.getUseItem()!=stack)return;
        int tick=user.getTicksUsingItem();
        if(tick==WIND || tick==OPEN)
            level.playSound(null,user.getX(),user.getY(),user.getZ(),SoundEvents.TRIPWIRE_CLICK_ON,
                    SoundSource.PLAYERS,.28f,tick==WIND?1.05f:1.55f);
    }

    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, level, lines, flag);
        lines.add(Component.translatable("tooltip.sinistergears.gear_affinity", GearTypes.SPELL.getName())
                .withStyle(ChatFormatting.GRAY));
    }
}
