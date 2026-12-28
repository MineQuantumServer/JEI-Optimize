package com.tonywww.jeioptimize.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tonywww.jeioptimize.index.DeferredNativeSearchStorage;
import mezz.jei.api.search.ISearchStorage;
import mezz.jei.api.search.ISearchStorageBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "mezz.jei.gui.search.ElementSearch", remap = false)
public abstract class JeiBulkSearchMixin {
    @WrapOperation(method = "createSearchable(Lmezz/jei/common/search/PrefixInfo;Ljava/util/Collection;)Lmezz/jei/common/search/PrefixedSearchable;",
        remap = false, require = 1, at = @At(value = "INVOKE",
            target = "Lmezz/jei/api/search/ISearchStorageBuilder;build()Lmezz/jei/api/search/ISearchStorage;"))
    private static ISearchStorage<?> jeiopt$bulk(ISearchStorageBuilder<?> builder, Operation<ISearchStorage<?>> original) {
        Object pending = DeferredNativeSearchStorage.deferScopedBuilder(builder);
        return pending == null ? original.call(builder) : (ISearchStorage<?>) pending;
    }
}
