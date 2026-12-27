package ie.eim.puppyclicker.client;

import ie.eim.puppyclicker.config.PuppyClickerConfig;
import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Registers the manual click and settings key mappings. */
public final class ClientEvents {
    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(
            Identifier.fromNamespaceAndPath("puppyclicker", "main"));
    private static final KeyMapping SEND_SELF_CLICK = new KeyMapping(
            "key.puppyclicker.send_self_click",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_P,
            CATEGORY);
    private static final KeyMapping OPEN_SETTINGS = new KeyMapping(
            "key.puppyclicker.open_settings",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_O,
            CATEGORY);
    private static boolean setupHintShown;

    private ClientEvents() {
    }

    public static void register() {
        KeyMappingHelper.registerKeyMapping(SEND_SELF_CLICK);
        KeyMappingHelper.registerKeyMapping(OPEN_SETTINGS);
        ClientTickEvents.END_CLIENT_TICK.register(ClientEvents::onClientTick);
    }

    private static void onClientTick(Minecraft client) {
        if (!setupHintShown && client.player != null && client.screen == null
                && !OPEN_SETTINGS.isUnbound() && PuppyClickerConfig.apiKey().isBlank()) {
            setupHintShown = true;
            client.player.sendSystemMessage(Component.translatable(
                    "message.puppyclicker.setup_hint",
                    OPEN_SETTINGS.getTranslatedKeyMessage()));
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
