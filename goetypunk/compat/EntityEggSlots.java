package goetypunk.compat;

import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.builder.IIngredientAcceptor;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Keep entity and egg indices aligned when Tinkers' Construct links JEI slots. */
@Pseudo
@Mixin(targets = {
    "slimeknights.tconstruct.plugin.jei.entity.EntityMeltingRecipeCategory",
    "slimeknights.tconstruct.plugin.jei.entity.SeveringCategory"
}, remap = false)
public abstract class EntityEggSlots {
    @Redirect(method = "setRecipe", at = @At(value = "INVOKE",
        target = "Lmezz/jei/api/gui/builder/IIngredientAcceptor;addItemStacks(Ljava/util/List;)Lmezz/jei/api/gui/builder/IIngredientAcceptor;"),
        require = 0, allow = 1)
    private IIngredientAcceptor<?> goetypunk$preserveEggPositions(
            IIngredientAcceptor<?> eggs, List<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            // Mantle represents entities with no spawn egg (including players) as air.
            // JEI drops air in addItemStacks, but its optional API retains the position.
            if (stack.m_41619_()) { // ItemStack.isEmpty, Forge 1.20.1 runtime mappings
                eggs.addOptionalTypedIngredients(List.of(Optional.empty()));
            } else {
                eggs.addItemStack(stack);
            }
        }
        return eggs;
    }
}
