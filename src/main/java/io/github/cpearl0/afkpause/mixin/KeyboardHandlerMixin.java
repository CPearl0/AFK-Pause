package io.github.cpearl0.afkpause.mixin;

import io.github.cpearl0.afkpause.client.AfkMode;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class KeyboardHandlerMixin {
    @Inject(method = {"keyPress(JIIII)V", "charTyped(JII)V"}, at = @At("HEAD"), cancellable = true)
    private void afkpause$blockKeyboard(CallbackInfo callback) {
        if (AfkMode.isActive()) callback.cancel();
    }
}
