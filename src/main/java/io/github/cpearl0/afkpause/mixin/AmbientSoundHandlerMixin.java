package io.github.cpearl0.afkpause.mixin;

import io.github.cpearl0.afkpause.client.AfkMode;
import net.minecraft.client.resources.sounds.BiomeAmbientSoundsHandler;
import net.minecraft.client.resources.sounds.BubbleColumnAmbientSoundHandler;
import net.minecraft.client.resources.sounds.UnderwaterAmbientSoundHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({BiomeAmbientSoundsHandler.class, BubbleColumnAmbientSoundHandler.class, UnderwaterAmbientSoundHandler.class})
abstract class AmbientSoundHandlerMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void afkpause$skipAmbientSoundWork(CallbackInfo callback) {
        if (AfkMode.isActive()) callback.cancel();
    }
}
