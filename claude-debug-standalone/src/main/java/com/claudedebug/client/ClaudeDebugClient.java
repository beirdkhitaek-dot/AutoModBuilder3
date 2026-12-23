package com.claudedebug.client;

import com.claudedebug.gui.ClaudeClickGui;
import com.claudedebug.modules.DetectionModule;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ClaudeDebugClient implements ClientModInitializer {

    public static final Logger LOGGER = LoggerFactory.getLogger("ClaudeDebug");
    public static KeyBinding openGuiKey;
    public static DetectionModule detection = new DetectionModule();
    private static boolean renderFailureLogged;

    @Override
    public void onInitializeClient() {
        LOGGER.info("Claude Debug standalone initializing...");

        // Keybind that appears in Minecraft Controls menu
        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.claude-debug-standalone.open_gui", // translation key
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_RIGHT_SHIFT,
            KeyBinding.Category.create(Identifier.of("claude-debug", "standalone"))
        ));

        // Tick handler – open GUI + run detection
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openGuiKey.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new ClaudeClickGui());
                } else if (client.currentScreen instanceof ClaudeClickGui) {
                    client.setScreen(null);
                }
            }

            if (client.player != null && client.world != null) {
                detection.onTick(client);
            }
        });

        // World render for ESP / boxes
        WorldRenderEvents.END_MAIN.register(context -> {
            try {
                detection.onRender(context);
            } catch (IllegalStateException exception) {
                if (!renderFailureLogged) {
                    renderFailureLogged = true;
                    LOGGER.error("Claude Debug rendering was disabled after a renderer compatibility error", exception);
                }
                detection.disableRendering();
            }
        });

        LOGGER.info("Claude Debug ready. Press Right Shift (or your bound key) to open GUI.");
    }
}