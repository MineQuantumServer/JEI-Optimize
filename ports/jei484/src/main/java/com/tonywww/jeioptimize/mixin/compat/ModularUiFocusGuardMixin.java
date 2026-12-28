package com.tonywww.jeioptimize.mixin.compat;

import brachy.modularui.integration.jei.ModularUIJeiPlugin;
import com.tonywww.jeioptimize.JeiOptimize;
import com.tonywww.jeioptimize.runtime.JeiOptStartupProgressState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The machine screen can be opened before JEI calls ModularUI.onRuntimeAvailable.
 * Report the missing search box as unfocused without consuming any machine keys. */
@Pseudo
@Mixin(targets = "brachy.modularui.integration.jei.handler.JeiScreenHandler", remap = false)
public abstract class ModularUiFocusGuardMixin {
    @Unique private boolean jeiopt$reportedFocus;
    @Unique private boolean jeiopt$awaitingOverlay() {
        if (!JeiOptStartupProgressState.blocksJeiRendering(ModularUIJeiPlugin.hasRuntime())) return false;
        if (!jeiopt$reportedFocus) {
            jeiopt$reportedFocus = true;
            JeiOptimize.LOGGER.info("JEI 19.76 deferred ModularUI focus access until overlay publication");
        }
        return true;
    }

    @Inject(method = "isSearchFocused()Z", at = @At("HEAD"), cancellable = true, require = 1)
    private void jeiopt$safeFocusRead(CallbackInfoReturnable<Boolean> callback) {
        if (jeiopt$awaitingOverlay()) callback.setReturnValue(false);
    }

    @Inject(method = "setSearchFocused(Z)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void jeiopt$safeFocusWrite(boolean value, CallbackInfo callback) {
        if (jeiopt$awaitingOverlay()) callback.cancel();
    }
}
