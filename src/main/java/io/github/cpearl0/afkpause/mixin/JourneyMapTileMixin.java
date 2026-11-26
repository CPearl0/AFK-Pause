package io.github.cpearl0.afkpause.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.cpearl0.afkpause.client.AfkMode;
import org.lwjgl.stb.STBImageResize;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "journeymap.client.render.map.TileDrawStep", remap = false)
abstract class JourneyMapTileMixin {
    @Inject(method = "updateScaledTexture()Z", at = @At("HEAD"), cancellable = true)
    private void afkpause$skipScaledTextureWhileAfk(CallbackInfoReturnable<Boolean> callback) {
        if (AfkMode.isActive()) callback.setReturnValue(false);
    }

    @Redirect(method = "getScaledRegionArea()Lcom/mojang/blaze3d/platform/NativeImage;",
            at = @At(value = "INVOKE", target = "Ljourneymap/client/texture/ImageUtil;getSizedImage("
                    + "IILcom/mojang/blaze3d/platform/NativeImage;Z)Lcom/mojang/blaze3d/platform/NativeImage;"))
    private NativeImage afkpause$resizeTile(int width, int height, NativeImage source, boolean closeSource) {
        NativeImage destination = null;
        try {
            long input = ((NativeImagePixelsAccessor) (Object) source).afkpause$getPixels();
            destination = new NativeImage(source.format(), width, height, false);
            long output = ((NativeImagePixelsAccessor) (Object) destination).afkpause$getPixels();
            if (input == 0 || output == 0) {
                throw new IllegalStateException("Could not allocate a resize buffer for a JourneyMap tile");
            }
            if (STBImageResize.nstbir_resize_uint8_generic(input, source.getWidth(), source.getHeight(), 0,
                    output, width, height, 0, source.format().components(), STBImageResize.STBIR_ALPHA_CHANNEL_NONE,
                    0, STBImageResize.STBIR_EDGE_CLAMP, STBImageResize.STBIR_FILTER_BOX,
                    STBImageResize.STBIR_COLORSPACE_LINEAR, 0) == 0) {
                throw new IllegalStateException("Could not resize a JourneyMap tile");
            }
        } catch (RuntimeException | Error failure) {
            if (destination != null) destination.close();
            // getScaledRegionArea owns the cropped source and skips its close when resizing fails.
            source.close();
            throw failure;
        }
        if (closeSource) source.close();
        return destination;
    }
}
