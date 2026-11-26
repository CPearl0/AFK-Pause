package io.github.cpearl0.afkpause.mixin;

import io.github.cpearl0.afkpause.client.AfkMode;
import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MusicManager.class)
abstract class MusicManagerMixin {
    @Inject(method = {"tick", "startPlaying"}, at = @At("HEAD"), cancellable = true)
    private void afkpause$skipMusicWork(CallbackInfo callback) {
        if (AfkMode.isActive()) callback.cancel();
    }
}
