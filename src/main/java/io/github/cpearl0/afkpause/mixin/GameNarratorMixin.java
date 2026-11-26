package io.github.cpearl0.afkpause.mixin;

import com.mojang.text2speech.Narrator;
import io.github.cpearl0.afkpause.client.AfkMode;
import net.minecraft.client.GameNarrator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameNarrator.class)
abstract class GameNarratorMixin {
    @Shadow @Final private Narrator narrator;

    @Inject(method = "clear", at = @At("HEAD"), cancellable = true)
    private void afkpause$clearQueuedSpeech(CallbackInfo callback) {
        if (AfkMode.isActive()) {
            if (narrator.active()) narrator.clear();
            callback.cancel();
        }
    }

    @Inject(method = {"sayChat", "say", "sayNow"}, at = @At("HEAD"), cancellable = true)
    private void afkpause$skipNarration(CallbackInfo callback) {
        if (AfkMode.isActive()) callback.cancel();
    }

    @Redirect(method = "updateNarratorStatus", at = @At(value = "INVOKE",
            target = "Lcom/mojang/text2speech/Narrator;say(Ljava/lang/String;Z)V", remap = false))
    private void afkpause$skipStatusAnnouncement(Narrator narrator, String message, boolean interrupt) {
        if (!AfkMode.isActive()) narrator.say(message, interrupt);
    }
}
