package io.github.cpearl0.afkpause.mixin;

import io.github.cpearl0.afkpause.client.compat.ftb.FtbEssentialsNickname;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbessentials.net.UpdateTabNameMessage", remap = false)
abstract class FtbEssentialsTabNameMixin {
    @Inject(method = "handle(Ldev/architectury/networking/NetworkManager$PacketContext;)V",
            at = @At("HEAD"), require = 0)
    private void afkpause$observeNickname(CallbackInfo callback) {
        FtbEssentialsNickname.observe(this);
    }
}
