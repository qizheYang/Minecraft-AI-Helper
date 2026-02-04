package com.aicommandhelper;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AICommandHelperClient implements ClientModInitializer {
    public static final String MOD_ID = "aicommandhelper";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    // Create keybinding category for 1.21.9+
    private static final KeyBinding.Category KEYBIND_CATEGORY =
        KeyBinding.Category.create(Identifier.of(MOD_ID, "keybinds"));

    private static KeyBinding openPromptKey;
    private static KeyBinding openSettingsKey;
    private static ConfigManager configManager;
    private static OpenAIClient openAIClient;
    private static boolean shownFirstTimeSetup = false;

    @Override
    public void onInitializeClient() {
        LOGGER.info("AI Command Helper initializing...");

        // Initialize config
        configManager = new ConfigManager();
        configManager.load();

        // Initialize OpenAI client
        openAIClient = new OpenAIClient(configManager);

        // Register keybinding for AI prompt (default: G key)
        openPromptKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.aicommandhelper.open_prompt",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            KEYBIND_CATEGORY
        ));

        // Register keybinding for settings (default: H key)
        openSettingsKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.aicommandhelper.open_settings",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_H,
            KEYBIND_CATEGORY
        ));

        // Register tick event to handle keybindings and command execution
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Tick the command executor for sequential command execution
            CommandExecutor.getInstance().tick();

            // Show first-time setup if no API key configured
            if (!shownFirstTimeSetup && client.player != null && !configManager.hasApiKey()) {
                shownFirstTimeSetup = true;
                openSetupScreen(client);
                return;
            }

            while (openPromptKey.wasPressed()) {
                openPromptScreen(client);
            }

            while (openSettingsKey.wasPressed()) {
                openSetupScreen(client);
            }
        });

        LOGGER.info("AI Command Helper initialized! Press G to open the AI prompt, H for settings.");
    }

    private void openPromptScreen(MinecraftClient client) {
        if (client.player != null) {
            // If no API key, show setup screen instead
            if (!configManager.hasApiKey()) {
                openSetupScreen(client);
            } else {
                client.setScreen(new AIPromptScreen(openAIClient, configManager));
            }
        }
    }

    private void openSetupScreen(MinecraftClient client) {
        if (client.player != null) {
            client.setScreen(new SetupScreen(configManager, openAIClient, () -> {
                // After setup is complete, show the main prompt screen
                if (configManager.hasApiKey()) {
                    client.setScreen(new AIPromptScreen(openAIClient, configManager));
                }
            }));
        }
    }

    public static ConfigManager getConfigManager() {
        return configManager;
    }

    public static OpenAIClient getOpenAIClient() {
        return openAIClient;
    }
}
