package dev.sinistergears;

import com.Polarice3.Goety.common.crafting.*;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import java.util.List;

public class LatheEntity extends KineticBlockEntity {
    private final MachineInventory inventory = new MachineInventory(2, s -> recipe(s) != null, this::notifyUpdate);
    private LazyOptional<IItemHandler> port = LazyOptional.of(() -> inventory);
    private int progress, duration, cost;
    private String recipeId = "";
    private boolean upgraded;
    private String status = "idle";

    public LatheEntity(BlockPos pos, BlockState state) { super(SinisterGears.LATHE_BE.get(), pos, state); }

    @Override public float calculateStressApplied() { return lastStressApplied = 4; }

    private CursedInfuserRecipes recipe(ItemStack stack) {
        // NBT-changing equipment recipes are intentionally excluded.
        if (level == null || stack.isEmpty() || stack.hasTag() || stack.getMaxStackSize() == 1) return null;
        return level.getRecipeManager().getRecipeFor(ModRecipeSerializer.CURSED_INFUSER.get(),
                new SimpleContainer(stack), level).filter(r -> !r.isGrim() || upgraded).orElse(null);
    }

    private ReliquaryEntity sourceFor(int amount) {
        for (var dir : Direction.Plane.HORIZONTAL) {
            BlockPos pos = worldPosition.relative(dir);
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof ReliquaryEntity source && source.souls() >= amount)
                return source;
        }
        return null;
    }

    @Override public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel world) || world.getGameTime() % 4 != 0) return;
        String next = work(world);
        boolean active = next.equals("working");
        if (getBlockState().getValue(BlockStateProperties.LIT) != active) {
            world.setBlock(worldPosition, getBlockState().setValue(BlockStateProperties.LIT, active), 3);
        }
        if (!status.equals(next) || (active && world.getGameTime() % 12 == 0)) {
            status = next;
            notifyUpdate();
        }
    }

    private String work(ServerLevel world) {
        var input = inventory.input();
        if (input.isEmpty()) {
            progress = duration = cost = 0;
            recipeId = "";
            return "idle";
        }
        var recipe = recipe(input);
        if (recipe == null) return "invalid";
        if (!recipeId.equals(recipe.getId().toString())) {
            recipeId = recipe.getId().toString();
            progress = 0;
        }
        duration = Math.max(20, recipe.getCookingTime());
        cost = Math.max(1, (duration + 9) / 10);
        if (upgraded) cost -= cost / 3;
        float rpm = Math.abs(getSpeed());
        if (rpm < 16) return "speed";
        if (level.hasNeighborSignal(worldPosition)) return "paused";
        var result = recipe.assemble(new SimpleContainer(input), world.registryAccess());
        if (result.isEmpty()) return "invalid";
        if (!inventory.fits(result)) return "full";
        var source = sourceFor(cost);
        if (source == null) return "starved";
        progress += Math.round(Math.min(256, rpm) / 8f);
        setChanged();
        if (progress >= duration) {
            // Commit all three mutations on the server only after checking both inventories.
            progress = 0;
            source.change(-cost);
            inventory.finish(result);
            var p = worldPosition;
            world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.getX()+.5, p.getY()+1.04, p.getZ()+.5, 8, .23, .09, .23, .025);
            world.playSound(null, p, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, .65f, upgraded ? 1.7f : .9f);
        }
        return "working";
    }

    int signal() {
        var stack = inventory.output();
        return stack.isEmpty() ? 0 : 1 + 14 * stack.getCount() / stack.getMaxStackSize();
    }
    private Component reading() {
        return Component.translatable("hint.sinistergears." + status, duration == 0 ? 0 : progress * 100 / duration, cost)
                .withStyle(status.equals("working") ? ChatFormatting.AQUA : ChatFormatting.GOLD);
    }
    InteractionResult interact(Player player, ItemStack held) {
        if (held.is(SinisterGears.ESCAPEMENT.get()) && !upgraded) {
            upgraded = true;
            if (!player.getAbilities().instabuild) held.shrink(1);
            level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .5f, 1.5f);
            notifyUpdate();
            player.displayClientMessage(Component.translatable("hint.sinistergears.upgraded"), true);
            return InteractionResult.CONSUME;
        }
        if (!inventory.use(player, held) && !held.isEmpty()) {
            if (held.getItem() instanceof net.minecraft.world.item.BlockItem) return InteractionResult.PASS;
            player.displayClientMessage(Component.translatable("hint.sinistergears.invalid"), true);
        } else player.displayClientMessage(reading(), true);
        return InteractionResult.CONSUME;
    }

    @Override public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneak) {
        super.addToGoggleTooltip(tooltip, sneak);
        tooltip.add(reading());
        if (upgraded) tooltip.add(Component.translatable("hint.sinistergears.upgraded").withStyle(ChatFormatting.LIGHT_PURPLE));
        var in = inventory.input();
        var out = inventory.output();
        if (!in.isEmpty()) tooltip.add(Component.translatable("hint.sinistergears.feed", in.getHoverName(), in.getCount()));
        if (!out.isEmpty()) tooltip.add(Component.translatable("hint.sinistergears.output", out.getHoverName(), out.getCount()));
        return true;
    }

    @Override public void destroy() {
        super.destroy();
        if (level == null || level.isClientSide) return;
        Block.popResource(level, worldPosition, inventory.input());
        Block.popResource(level, worldPosition, inventory.output());
        if (upgraded) Block.popResource(level, worldPosition, new ItemStack(SinisterGears.ESCAPEMENT.get()));
    }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction face) {
        return cap == ForgeCapabilities.ITEM_HANDLER ? port.cast() : super.getCapability(cap, face);
    }
    @Override public void invalidateCaps() { super.invalidateCaps(); port.invalidate(); }
    @Override public void reviveCaps() { super.reviveCaps(); port = LazyOptional.of(() -> inventory); }

    @Override protected void write(CompoundTag tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.putBoolean("Escapement", upgraded);
        tag.putInt("Progress", progress);
        tag.putInt("Duration", duration);
        tag.putInt("Cost", cost);
        tag.putString("Job", recipeId);
        tag.putString("Status", status);
        tag.put("Inventory", inventory.serializeNBT());
    }
    @Override protected void read(CompoundTag tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        upgraded = tag.getBoolean("Escapement");
        progress = tag.getInt("Progress");
        duration = tag.getInt("Duration");
        cost = tag.getInt("Cost");
        recipeId = tag.getString("Job");
        status = tag.getString("Status");
        if (tag.contains("Inventory")) inventory.deserializeNBT(tag.getCompound("Inventory"));
    }
}
