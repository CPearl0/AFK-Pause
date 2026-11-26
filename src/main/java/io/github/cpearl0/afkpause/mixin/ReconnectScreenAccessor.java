package io.github.cpearl0.afkpause.mixin;

import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ConnectScreen.class)
public interface ReconnectScreenAccessor {
    @Accessor("connection")
    Connection afkpause$getConnection();
}
