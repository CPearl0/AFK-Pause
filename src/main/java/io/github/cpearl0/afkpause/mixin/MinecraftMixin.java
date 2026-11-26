package io.github.cpearl0.afkpause.mixin;

import io.github.cpearl0.afkpause.client.AfkMode;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "runTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/MouseHandler;turnPlayer()V"), cancellable = true)
    private void afkpause$skipRendering(boolean tick, CallbackInfo callback) {
        // Scheduled work and client ticks have completed before this point.
        if (AfkMode.skipFrame((Minecraft) (Object) this)) callback.cancel();
    }
}
