package io.github.cpearl0.afkpause.forge;

import net.minecraftforge.common.ForgeConfigSpec;

final class ClientConfig {
    static final ForgeConfigSpec SPEC;
    static final ForgeConfigSpec.ConfigValue<Integer> AFK_HEAP_TARGET_MIB;
    static final ForgeConfigSpec.BooleanValue AFK_AUTO_RECONNECT;

    static {
        var builder = new ForgeConfigSpec.Builder();
        AFK_HEAP_TARGET_MIB = builder
                .comment("Used Java heap threshold in MiB for more frequent concurrent G1 collection while AFK. 0 disables it.",
                        "挂机时提高 G1 并发回收频率的堆用量阈值，单位为 MiB。设为 0 可关闭。")
                .define("afkHeapTargetMiB", 0, value -> value instanceof Integer targetMiB && targetMiB >= 0);
        AFK_AUTO_RECONNECT = builder
                .comment("Retry the same multiplayer server after a network interruption or a server shutdown during AFK.",
                        "挂机期间网络中断或服务器关闭后，自动重试连接原多人服务器。")
                .define("afkAutoReconnect", true);
        SPEC = builder.build();
    }

    private ClientConfig() {}
}
