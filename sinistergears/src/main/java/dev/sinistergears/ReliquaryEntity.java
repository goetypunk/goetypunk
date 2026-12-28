package dev.sinistergears;

import com.Polarice3.Goety.api.items.magic.ITotem;
import com.Polarice3.Goety.common.crafting.*;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import java.util.List;

public class ReliquaryEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    public static final int CAPACITY = 1000;
    private final MachineInventory inventory = new MachineInventory(1, s -> fuel(s) != null, this::notifyUpdate);
    private LazyOptional<IItemHandler> port = LazyOptional.of(() -> inventory);
    private int souls;
    private int ticks;
    public ReliquaryEntity(BlockPos pos, BlockState state) { super(SinisterGears.RELIQUARY_BE.get(), pos, state); }
    @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    private SoulAbsorberRecipes fuel(ItemStack stack) {
        if (level == null || stack.isEmpty()) return null;
        return level.getRecipeManager().getRecipeFor(ModRecipeSerializer.SOUL_ABSORBER.get(),
                new SimpleContainer(stack), level).filter(r -> r.getSoulIncrease() > 0 && r.getSoulIncrease() <= CAPACITY).orElse(null);
    }

    @Override public void tick() {
        super.tick();
        if (level == null || level.isClientSide) return;
        if (getBlockState().getValue(BlockStateProperties.LIT) != (souls > 0))
            level.setBlock(worldPosition, getBlockState().setValue(BlockStateProperties.LIT, souls > 0), 3);
        if (inventory.input().isEmpty() || ++ticks % 5 != 0 || souls == CAPACITY) return;
        var recipe = fuel(inventory.input());
        if (recipe == null || souls + recipe.getSoulIncrease() > CAPACITY) return;
        if (ticks < recipe.getCookingTime()) return;
        ticks = 0;
        inventory.consume();
        change(recipe.getSoulIncrease());
        level.playSound(null, worldPosition, SoundEvents.SOUL_ESCAPE, SoundSource.BLOCKS, .25f, 1.35f);
    }

    public int souls() { return souls; }
    int signal() { return souls == 0 ? 0 : 1 + souls * 14 / CAPACITY; }
    void change(int delta) {
        souls = Mth.clamp(souls + delta, 0, CAPACITY);
        notifyUpdate();
    }
    private Component status() {
        return Component.translatable("hint.sinistergears.reserve", souls, CAPACITY).withStyle(ChatFormatting.AQUA);
    }
    InteractionResult interact(Player player, ItemStack held) {
        if (held.getItem() instanceof ITotem totem) {
            totem.setTagTick(held);
            int stored = ITotem.currentSouls(held);
            int amount = stored > 0 ? Math.min(stored, CAPACITY - souls) : -Math.min(souls, ITotem.maximumSouls(held));
            if (amount != 0) {
                ITotem.setSoulsamount(held, stored - amount);
                change(amount);
                level.playSound(null, worldPosition, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, .6f, .8f);
            }
        } else if (!inventory.use(player, held) && !held.isEmpty()) return InteractionResult.PASS;
        player.displayClientMessage(status(), true);
        return InteractionResult.CONSUME;
    }

    @Override public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(status());
        var stack = inventory.input();
        if (!stack.isEmpty()) tooltip.add(Component.translatable("hint.sinistergears.feed", stack.getHoverName(), stack.getCount()));
        return true;
    }

    @Override public void destroy() {
        super.destroy();
        if (level != null && !level.isClientSide) Block.popResource(level, worldPosition, inventory.input());
    }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction face) {
        return cap == ForgeCapabilities.ITEM_HANDLER ? port.cast() : super.getCapability(cap, face);
    }
    @Override public void invalidateCaps() { super.invalidateCaps(); port.invalidate(); }
    @Override public void reviveCaps() { super.reviveCaps(); port = LazyOptional.of(() -> inventory); }

    @Override protected void write(CompoundTag tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.putInt("Souls", souls);
        tag.putInt("AbsorbTicks", ticks);
        tag.put("Fuel", inventory.serializeNBT());
    }
    @Override protected void read(CompoundTag tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        souls = Mth.clamp(tag.getInt("Souls"), 0, CAPACITY);
        ticks = tag.getInt("AbsorbTicks");
        if (tag.contains("Fuel")) inventory.deserializeNBT(tag.getCompound("Fuel"));
    }
}

