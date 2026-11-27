package io.github.cpearl0.afkpause.forge;

import net.minecraftforge.common.ForgeConfigSpec;

final class ClientConfig {
    static final ForgeConfigSpec SPEC;
    static final ForgeConfigSpec.BooleanValue AFK_AUTO_RECONNECT;

    static {
        var builder = new ForgeConfigSpec.Builder();
        AFK_AUTO_RECONNECT = builder
                .comment("Retry the same multiplayer server after a network interruption or a server shutdown during AFK.",
                        "挂机期间网络中断或服务器关闭后，自动重试连接原多人服务器。")
                .define("afkAutoReconnect", true);
        SPEC = builder.build();
    }

    private ClientConfig() {}
}
