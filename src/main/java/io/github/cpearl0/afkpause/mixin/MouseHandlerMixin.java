package io.github.cpearl0.afkpause.mixin;

import io.github.cpearl0.afkpause.client.AfkMode;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Inject(method = {"onPress(JIII)V", "onMove(JDD)V", "onScroll(JDD)V"}, at = @At("HEAD"), cancellable = true)
    private void afkpause$blockMouse(CallbackInfo callback) {
        if (AfkMode.isActive()) callback.cancel();
    }
}
