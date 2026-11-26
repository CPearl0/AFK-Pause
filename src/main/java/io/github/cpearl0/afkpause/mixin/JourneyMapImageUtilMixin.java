package io.github.cpearl0.afkpause.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "journeymap.client.texture.ImageUtil", remap = false)
abstract class JourneyMapImageUtilMixin {
    @ModifyArg(method = "getSubImage(IIIILcom/mojang/blaze3d/platform/NativeImage;"
            + "Lcom/mojang/blaze3d/platform/NativeImage;Z)Lcom/mojang/blaze3d/platform/NativeImage;",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/stb/STBImageResize;nstbir_resize_uint8_generic(JIIIJIIIIIIIIIJ)I"),
            index = 4)
    private static long afkpause$checkCropOutput(long address) {
        if (address == 0) throw new IllegalStateException("Could not allocate a crop buffer for a JourneyMap tile");
        return address;
    }
}
