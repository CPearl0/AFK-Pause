package io.github.cpearl0.afkpause.mixin;

import io.github.cpearl0.afkpause.client.ReconnectableDisconnect;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.timeout.TimeoutException;
import java.io.IOException;
import net.minecraft.network.Connection;
import net.minecraft.network.SkipPacketException;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundDisconnectPacket;
import net.minecraft.network.protocol.login.ClientboundLoginDisconnectPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
abstract class ConnectionMixin implements ReconnectableDisconnect {
    @Shadow private boolean handlingFault;

    @Unique private static final String AFKPAUSE_SERVER_SHUTDOWN = "multiplayer.disconnect.server_shutdown";
    @Unique private volatile boolean afkpause$networkError;
    @Unique private volatile boolean afkpause$retryBlocked;

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V",
            at = @At("HEAD"))
    private void afkpause$recordServerDisconnect(ChannelHandlerContext context, Packet<?> packet, CallbackInfo callback) {
        Component reason;
        if (packet instanceof ClientboundDisconnectPacket disconnect) {
            reason = disconnect.getReason();
        } else if (packet instanceof ClientboundLoginDisconnectPacket disconnect) {
            reason = disconnect.getReason();
        } else {
            return;
        }
        if (!afkpause$reasonKey(reason).equals(AFKPAUSE_SERVER_SHUTDOWN)) afkpause$retryBlocked = true;
    }

    @Inject(method = "exceptionCaught", at = @At("HEAD"))
    private void afkpause$recordNetworkError(ChannelHandlerContext context, Throwable error, CallbackInfo callback) {
        // Minecraft may raise a second exception while handling the original fault.
        if (handlingFault || error instanceof SkipPacketException) return;
        if (error instanceof IOException || error instanceof TimeoutException) {
            afkpause$networkError = true;
        } else {
            afkpause$retryBlocked = true;
        }
    }

    @Inject(method = "disconnect", at = @At("HEAD"))
    private void afkpause$recordLocalDisconnect(Component reason, CallbackInfo callback) {
        String key = afkpause$reasonKey(reason);
        if (!key.equals(AFKPAUSE_SERVER_SHUTDOWN) && !key.equals("disconnect.endOfStream") && !(afkpause$networkError
                && (key.equals("disconnect.timeout") || key.equals("disconnect.genericReason")))) {
            afkpause$retryBlocked = true;
        }
    }

    @Unique
    private static String afkpause$reasonKey(Component reason) {
        return reason.getContents() instanceof TranslatableContents contents ? contents.getKey() : "";
    }

    @Override
    public boolean afkpause$canRetry() {
        return !afkpause$retryBlocked && !((Connection) (Object) this).isConnected();
    }
}
