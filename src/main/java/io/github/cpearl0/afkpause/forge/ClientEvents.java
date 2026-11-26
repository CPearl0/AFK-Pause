package io.github.cpearl0.afkpause.forge;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.github.cpearl0.afkpause.client.AfkMode;
import io.github.cpearl0.afkpause.client.compat.ftb.FtbEssentialsNickname;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AfkPause.MOD_ID, value = Dist.CLIENT)
public final class ClientEvents {
    private static final int MARGIN = 5;
    private static final int BUTTON_HEIGHT = 20;
    private static final int GAP = 2;

    private ClientEvents() {}

    @SubscribeEvent
    public static void registerCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(AfkPause.MOD_ID)
                .then(Commands.literal("heap")
                        .executes(context -> reportHeapTarget(context.getSource(), false))
                        .then(Commands.argument("mib", IntegerArgumentType.integer(0))
                                .executes(context -> {
                                    // Forge client configs save synchronously on set.
                                    ClientConfig.AFK_HEAP_TARGET_MIB.set(IntegerArgumentType.getInteger(context, "mib"));
                                    return reportHeapTarget(context.getSource(), true);
                                }))));
    }

    private static int reportHeapTarget(CommandSourceStack source, boolean saved) {
        int targetMiB = ClientConfig.AFK_HEAP_TARGET_MIB.get();
        Component status = targetMiB == 0
                ? Component.translatable("afkpause.command.heap.disabled")
                : Component.translatable("afkpause.command.heap.value", targetMiB);
        source.sendSuccess(() -> saved ? Component.translatable("afkpause.command.heap.saved", status) : status, false);
        return Command.SINGLE_SUCCESS;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void addPauseButton(ScreenEvent.Init.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(event.getScreen() instanceof PauseScreen screen) || !AfkMode.canEnter(minecraft)
                || event.getListenersList().isEmpty()) {
            return;
        }

        Component label = Component.translatable("afkpause.enter");
        int width = Math.max(92, minecraft.font.width(label) + 12);
        if (width + 2 * MARGIN > screen.width) return;

        int right = screen.width - MARGIN - width;
        for (int y = MARGIN; y + BUTTON_HEIGHT <= screen.height - MARGIN; y += BUTTON_HEIGHT + GAP) {
            if (addIfClear(event, label, MARGIN, y, width) || addIfClear(event, label, right, y, width)) return;
        }
    }

    private static boolean addIfClear(ScreenEvent.Init.Post event, Component label, int x, int y, int width) {
        for (var listener : event.getListenersList()) {
            if (listener instanceof AbstractWidget widget && widget.visible
                    && x < widget.getX() + widget.getWidth() + GAP && x + width + GAP > widget.getX()
                    && y < widget.getY() + widget.getHeight() + GAP && y + BUTTON_HEIGHT + GAP > widget.getY()) {
                return false;
            }
        }
        Component tip = Component.translatable("afkpause.tooltip");
        event.addListener(Button.builder(label,
                        button -> AfkMode.enter(Minecraft.getInstance(), ClientConfig.AFK_HEAP_TARGET_MIB.get()))
                .bounds(x, y, width, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(tip))
                .build());
        return true;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (AfkMode.isActive()) {
            AfkMode.onLogout(Minecraft.getInstance(), event.getConnection(), ClientConfig.AFK_AUTO_RECONNECT.get());
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        AfkMode.tickReconnect(minecraft);
        FtbEssentialsNickname.tick(minecraft, AfkMode.isActive());
    }
}
