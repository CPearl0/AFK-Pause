package io.github.cpearl0.afkpause.mixin;

import com.mojang.blaze3d.audio.Library;
import io.github.cpearl0.afkpause.client.AfkMode;
import net.minecraft.client.sounds.SoundEngine;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.SOFTPauseDevice;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
    @Shadow @Final private Library library;
    @Shadow private boolean loaded;
    @Shadow public abstract void reload();

    @Unique private long afkpause$pausedDevice;
    @Unique private boolean afkpause$reloadOnResume;

    @Inject(method = {"tick", "play", "playDelayed", "queueTickingSound", "requestPreload", "updateSource"},
            at = @At("HEAD"), cancellable = true)
    private void afkpause$skipSoundWork(CallbackInfo callback) {
        if (AfkMode.isActive()) callback.cancel();
    }

    @Inject(method = "pause", at = @At("HEAD"), cancellable = true)
    private void afkpause$pauseDevice(CallbackInfo callback) {
        if (!AfkMode.isActive() || !loaded) return;

        long device = ((AudioLibraryAccessor) (Object) library).afkpause$getCurrentDevice();
        if (device != 0 && ALC10.alcIsExtensionPresent(device, "ALC_SOFT_pause_device")) {
            // Pause native mixing without discarding music, loops or their playback position.
            SOFTPauseDevice.alcDevicePauseSOFT(device);
            afkpause$pausedDevice = device;
            callback.cancel();
        }
    }

    @Inject(method = "reload", at = @At("HEAD"), cancellable = true)
    private void afkpause$deferDeviceReload(CallbackInfo callback) {
        if (AfkMode.isActive()) {
            afkpause$reloadOnResume = true;
            callback.cancel();
        }
    }

    @Inject(method = "resume", at = @At("HEAD"), cancellable = true)
    private void afkpause$resumeDevice(CallbackInfo callback) {
        if (AfkMode.isActive()) {
            callback.cancel();
        } else if (afkpause$reloadOnResume) {
            afkpause$reloadOnResume = false;
            reload();
            callback.cancel();
        } else if (afkpause$pausedDevice != 0) {
            SOFTPauseDevice.alcDeviceResumeSOFT(afkpause$pausedDevice);
            afkpause$pausedDevice = 0;
            callback.cancel();
        }
    }

    @Inject(method = "destroy", at = @At("HEAD"))
    private void afkpause$forgetClosedDevice(CallbackInfo callback) {
        afkpause$pausedDevice = 0;
    }
}
