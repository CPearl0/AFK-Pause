package io.github.cpearl0.afkpause.forge;

import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(AfkPause.MOD_ID)
public final class AfkPause {
    public static final String MOD_ID = "afkpause";

    public AfkPause() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }
}
