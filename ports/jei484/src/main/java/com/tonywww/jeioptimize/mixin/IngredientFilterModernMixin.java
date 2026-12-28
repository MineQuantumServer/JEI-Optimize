package com.tonywww.jeioptimize.mixin;

import com.tonywww.jeioptimize.JeiOptimize;
import com.tonywww.jeioptimize.index.DeferredNativeSearchStorage;
import com.tonywww.jeioptimize.runtime.JeiOptFilterBootstrap;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IIngredientVisibility;
import mezz.jei.gui.ingredients.IListElementInfo;
import mezz.jei.gui.search.ElementPrefixParser;
import mezz.jei.gui.search.ElementSearch;
import mezz.jei.gui.search.IElementSearch;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.Collection;
import java.util.List;

/** JEI 19.76 creates ElementSearch directly. Defer initial registration only.
 * Normal refresh, ingredient edits, resource reloads and search mode changes remain owned by JEI. */
@Pseudo
@Mixin(targets = "mezz.jei.gui.ingredients.IngredientFilter", remap = false)
public abstract class IngredientFilterModernMixin {
    @Shadow private IElementSearch elementSearch;
    @Shadow @Final private IIngredientVisibility ingredientVisibility;
    @Shadow @Final private ElementPrefixParser elementPrefixParser;
    @Shadow public abstract void invalidateCache();
    @Shadow public abstract void rebuildItemFilter();
    @Invoker("notifyListenersOfChange") protected abstract void jeiopt$notifyTooltipReady();
    @Invoker("invalidateCandidateCache") protected abstract void jeiopt$invalidateCompletions();
    @Unique private JeiOptFilterBootstrap.Pending jeiopt$pending;

    @Redirect(method = "<init>*", remap = false, require = 1,
        at = @At(value = "NEW", target = "(Lmezz/jei/gui/search/ElementPrefixParser;Ljava/util/Collection;Lmezz/jei/api/runtime/IIngredientManager;)Lmezz/jei/gui/search/ElementSearch;"))
    private ElementSearch jeiopt$stageNativeSearch(ElementPrefixParser parser,
            Collection<IListElementInfo<?>> infos, IIngredientManager manager) {
        if (!JeiOptFilterBootstrap.canDeferFilter() || infos.isEmpty()) {
            return new ElementSearch(parser, infos, manager);
        }
        // The optional shadow backend must never replace a custom provider such as JECharacters.
        if (JeiOptFilterBootstrap.canDeferTooltip()) {
            var empty = new ElementSearch(parser, List.of(), manager);
            if (com.tonywww.jeioptimize.index.TooltipSearchAdapter.supportsWorker(parser, empty)) {
                jeiopt$pending = new JeiOptFilterBootstrap.Pending(List.copyOf(infos), manager, empty, List.of());
                return empty;
            }
        }
        var captured = DeferredNativeSearchStorage.capture(() -> new ElementSearch(parser, List.of(), manager));
        if (captured.storages().isEmpty()) {
            JeiOptimize.LOGGER.warn("JEI 19.76 had no capturable builders. Using synchronous native search.");
            return new ElementSearch(parser, infos, manager);
        }
        jeiopt$pending = new JeiOptFilterBootstrap.Pending(List.copyOf(infos), manager, captured.value(), captured.storages());
        return captured.value();
    }

    @Inject(method = "<init>*", remap = false, at = @At("RETURN"), require = 1)
    private void jeiopt$startSearch(CallbackInfo ci) {
        var pending = jeiopt$pending;
        jeiopt$pending = null;
        if (pending == null) return;
        if (pending.storages().isEmpty()) {
            JeiOptFilterBootstrap.scheduleTooltip(pending.ingredients(), pending.ingredientManager(), ingredientVisibility,
                elementPrefixParser, pending.emptySearch(),
                () -> new ElementSearch(elementPrefixParser, List.of(), pending.ingredientManager()),
                () -> new ElementSearch(elementPrefixParser, pending.ingredients(), pending.ingredientManager()),
                search -> this.elementSearch = search, this::rebuildItemFilter,
                () -> { invalidateCache(); jeiopt$invalidateCompletions(); jeiopt$notifyTooltipReady(); });
            return;
        }
        JeiOptimize.LOGGER.info("JEI 19.76 queued native search including tooltips: {} entries, {} bulk builders",
            pending.ingredients().size(), pending.storages().size());
        JeiOptFilterBootstrap.scheduleNative(pending.ingredients(), pending.ingredientManager(), ingredientVisibility,
            elementPrefixParser, pending.emptySearch(), search -> this.elementSearch = search,
            this::rebuildItemFilter, () -> {
                invalidateCache();
                jeiopt$invalidateCompletions();
                jeiopt$notifyTooltipReady();
            }, pending.storages());
    }
}
