package com.tonywww.jeioptimize.integration;

import com.tonywww.jeioptimize.JeiOptimize;
import com.tonywww.jeioptimize.config.JeiOptFeatureFlags;
import mekanism.api.recipes.ingredients.ItemStackIngredient;
import mekanism.common.recipe.impl.NutritionalLiquifierIRecipe;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import java.util.ArrayList;
import java.util.List;

/** JEI display recipes only. Keep the original predicates, counts and returned containers. */
public final class MekanismNutritionalRecipeCompactor {
    private MekanismNutritionalRecipeCompactor() {}

    private record Group(int count, FluidStack fluid, ItemStack returned,
                         List<Ingredient> ingredients, List<ItemStack> inputs) {
        boolean accepts(int size, FluidStack output, ItemStack container) {
            return count == size && FluidStack.matches(fluid, output) && ItemStack.matches(returned, container);
        }
    }

    public static List<?> compact(List<?> recipes, IIngredientManager manager) {
        if (recipes == null || recipes.size() < 2 || !JeiOptFeatureFlags.compactMekanismNutritionalLiquifier()
                || !(recipes.getFirst() instanceof NutritionalLiquifierIRecipe)) return recipes;
        try {
            List<Group> groups = new ArrayList<>();
            int representations = 0;
            for (var r : recipes) {
                if (!(r instanceof NutritionalLiquifierIRecipe recipe)) return recipes;
                var outputs = recipe.getOutputDefinition();
                if (outputs.size() != 1) return recipes;
                var out = outputs.getFirst();
                var sized = recipe.getInput().ingredient();
                var inputs = recipe.getInput().getRepresentations();
                if (inputs.isEmpty() || out.fluid().isEmpty()) return recipes;
                var group = groups.stream().filter(g -> g.accepts(sized.count(), out.fluid(), out.optionalItem()))
                    .findFirst().orElseGet(() -> {
                        var g = new Group(sized.count(), out.fluid().copy(), out.optionalItem().copy(),
                            new ArrayList<>(), new ArrayList<>());
                        groups.add(g);
                        return g;
                    });
                group.ingredients().add(sized.ingredient());
                group.inputs().addAll(inputs);
                representations += inputs.size();
            }
            var compacted = new ArrayList<NutritionalLiquifierIRecipe>();
            int containerGroups = 0;
            for (var g : groups) {
                var combined = CompoundIngredient.of(g.ingredients().toArray(Ingredient[]::new));
                var input = ItemStackIngredient.of(new SizedIngredient(combined, g.count()));
                var shown = input.getRepresentations();
                for (var original : g.inputs()) {
                    if (shown.stream().noneMatch(candidate -> ItemStack.matches(candidate, original)))
                        throw new IllegalStateException("Lost food representation");
                }
                var recipe = new NutritionalLiquifierIRecipe(input, g.fluid().copy(), g.returned().copy());
                var out = recipe.getOutputDefinition().getFirst();
                if (!g.accepts(recipe.getInput().ingredient().count(), out.fluid(), out.optionalItem()))
                    throw new IllegalStateException("Output or container changed");
                if (!g.returned().isEmpty()) containerGroups++;
                compacted.add(recipe);
            }
            JeiOptimize.LOGGER.info("JEI Mekanism nutrition: {} -> {} rows, {} inputs verified, {} groups with returns",
                recipes.size(), compacted.size(), representations, containerGroups);
            return compacted;
        } catch (RuntimeException | LinkageError failure) {
            JeiOptimize.LOGGER.warn("Keeping original Mekanism recipes after compaction validation failed", failure);
            return recipes;
        }
    }
}
