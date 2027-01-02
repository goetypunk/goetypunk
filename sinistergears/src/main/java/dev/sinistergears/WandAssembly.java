package dev.sinistergears;

import com.Polarice3.Goety.common.items.ModItems;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.DeployerRecipeSearchEvent;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Optional;

/** Let Create advance the recipe. Carry the original wand on the workpiece
 * because Create normally makes a fresh stack (including an empty focus slot). */
@Mod.EventBusSubscriber(modid = SinisterGears.ID)
public final class WandAssembly {
    private static final String ORIGINAL = "SinisterGearsWand";
    private WandAssembly() {}

    @SubscribeEvent
    public static void onDeployerRecipe(DeployerRecipeSearchEvent event) {
        if (!(event.getRecipe() instanceof DeployerApplicationRecipe step)) return;
        var id = step.getId();
        if (!SinisterGears.ID.equals(id.getNamespace()) || !id.getPath().startsWith("escapement_wand_step_")) return;
        ItemStack input = event.getInventory().getItem(0);
        CompoundTag source = input.is(ModItems.DARK_WAND.get()) ? input.serializeNBT()
                : input.is(SinisterGears.WAND_BLANK.get()) ? input.getTagElement(ORIGINAL) : null;
        if (source == null || !"goety:dark_wand".equals(source.getString("id"))) return;

        // Create selects the sequence at priority 100. Resolve its next stack once,
        // then give this machine a private result instead of editing the shared recipe.
        event.addRecipe(() -> {
            ItemStack next = step.rollResults().get(0);
            if (next.is(SinisterGears.WAND_BLANK.get())) {
                next.getOrCreateTag().put(ORIGINAL, source.copy());
            } else if (next.is(FocusItems.ESCAPEMENT_WAND.get())) {
                next = finish(next, source);
            }
            var builder = new ProcessingRecipeBuilder<>(DeployerApplicationRecipe::new, id)
                    .require(step.getIngredients().get(0)).require(step.getRequiredHeldItem()).output(next);
            if (step.shouldKeepHeldItem()) builder.toolNotConsumed();
            return Optional.of(builder.build());
        }, 101);
    }

    private static ItemStack finish(ItemStack output, CompoundTag source) {
        CompoundTag saved = output.serializeNBT();
        CompoundTag data = source.getCompound("tag").copy();
        data.remove("SequencedAssembly");
        if (!data.isEmpty()) saved.put("tag", data);
        // Goety persists its actual socket via an item capability, separate from tag.
        if (source.contains("ForgeCaps")) saved.put("ForgeCaps", source.getCompound("ForgeCaps").copy());
        return ItemStack.of(saved);
    }
}
