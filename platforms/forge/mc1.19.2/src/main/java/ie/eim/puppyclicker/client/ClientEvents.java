package ie.eim.puppyclicker.client;

import ie.eim.puppyclicker.config.PuppyClickerConfig;
import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.TickEvent.ClientTickEvent;

/** Registers and consumes the self-click and settings key mappings. */
public final class ClientEvents {
    private static final KeyMapping SEND_SELF_CLICK = new KeyMapping(
            "key.puppyclicker.send_self_click",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_P,
            "key.categories.puppyclicker");
    private static final KeyMapping OPEN_SETTINGS = new KeyMapping(
            "key.puppyclicker.open_settings",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_O,
            "key.categories.puppyclicker");
    private static boolean setupHintShown;

    private ClientEvents() {
    }

    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(SEND_SELF_CLICK);
        event.register(OPEN_SETTINGS);
    }

    public static void onClientTick(ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (!setupHintShown && client.player != null && client.screen == null
                && !OPEN_SETTINGS.isUnbound() && PuppyClickerConfig.apiKey().isBlank()) {
            setupHintShown = true;
            client.player.displayClientMessage(Component.translatable(
                    "message.puppyclicker.setup_hint",
                    OPEN_SETTINGS.getTranslatedKeyMessage()), false);
        }
        while (SEND_SELF_CLICK.consumeClick()) {
            ClientClickService.sendSelfClick();
        }
        while (OPEN_SETTINGS.consumeClick()) {
            if (client.player != null && client.screen == null) {
                client.setScreen(new PuppyClickerConfigScreen(null));
            }
        }
    }
}
