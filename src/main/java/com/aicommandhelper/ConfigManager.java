package com.aicommandhelper;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class ConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path configPath;
    private Config config;

    // Supported AI providers
    public enum Provider {
        OPENAI("OpenAI", "https://api.openai.com/v1"),
        ANTHROPIC("Anthropic (Claude)", "https://api.anthropic.com/v1"),
        GOOGLE("Google (Gemini)", "https://generativelanguage.googleapis.com/v1beta"),
        OPENROUTER("OpenRouter (Many Models)", "https://openrouter.ai/api/v1");

        public final String displayName;
        public final String baseUrl;

        Provider(String displayName, String baseUrl) {
            this.displayName = displayName;
            this.baseUrl = baseUrl;
        }
    }

    public static class Config {
        // Provider selection
        public String provider = "OPENAI";

        // API keys for each provider
        public String openaiApiKey = "";
        public String anthropicApiKey = "";
        public String googleApiKey = "";
        public String openrouterApiKey = "";

        // Model settings
        public String model = "gpt-4o-mini";
        public boolean autoExecute = false;
        public int maxCommandsPerRequest = 10;

        public String systemPrompt = """
            You are a Minecraft command helper. The player will describe what they want to do, and you will generate the appropriate Minecraft commands.

            Important rules:
            1. Only output valid Minecraft Java Edition commands
            2. Each command should be on its own line
            3. Commands should start with / (e.g., /give, /tp, /fill, /setblock, /summon)
            4. Use relative coordinates (~) when appropriate
            5. For building structures, use /fill and /setblock commands
            6. Be efficient - use fill commands for large areas instead of many setblock commands
            7. The player's current position is the reference point for relative coordinates

            SMART MULTI-STEP COMMANDS:
            When the player asks to do something that requires information gathering first (like "tp me to nearest stronghold"), you MUST:
            1. First output the command to get the information (e.g., /locate structure stronghold)
            2. Add a comment line starting with # explaining what to do next
            3. Then provide a TEMPLATE command with placeholders like <X> <Y> <Z>

            Example for "tp me to nearest stronghold":
            /locate structure minecraft:stronghold
            # After running locate, note the coordinates shown in chat, then run:
            /tp @s <X> <Y> <Z>

            Example for "tp me to nearest village":
            /locate structure minecraft:village
            # Copy coordinates from chat result, then teleport:
            /tp @s <X> <Y> <Z>

            Common command examples:
            - /give @s diamond 64 (give items)
            - /tp @s ~ ~10 ~ (teleport up 10 blocks)
            - /fill ~-5 ~ ~-5 ~5 ~3 ~5 stone (create a stone platform)
            - /setblock ~ ~ ~ minecraft:torch (place a torch)
            - /summon minecraft:pig ~ ~ ~ (spawn a pig)
            - /time set day (change time)
            - /weather clear (change weather)
            - /effect give @s minecraft:speed 60 2 (give speed effect)
            - /locate structure minecraft:stronghold (find structures)

            For buildings, think in terms of:
            - Floor: /fill ~x1 ~y ~z1 ~x2 ~y ~z2 <block>
            - Walls: /fill commands for each wall
            - Hollow structures: use 'hollow' or 'outline' option

            For complex multi-step tasks, output all required commands in order with # comments explaining the sequence.
            """;
    }

    public ConfigManager() {
        this.configPath = FabricLoader.getInstance().getConfigDir().resolve("aicommandhelper.json");
        this.config = new Config();
    }

    public void load() {
        if (Files.exists(configPath)) {
            try {
                String json = Files.readString(configPath);
                config = GSON.fromJson(json, Config.class);
                AICommandHelperClient.LOGGER.info("Config loaded from {}", configPath);
            } catch (IOException e) {
                AICommandHelperClient.LOGGER.error("Failed to load config", e);
            }
        } else {
            save(); // Create default config
            AICommandHelperClient.LOGGER.info("Created default config at {}", configPath);
        }
    }

    public void save() {
        try {
            Files.createDirectories(configPath.getParent());
            Files.writeString(configPath, GSON.toJson(config));
        } catch (IOException e) {
            AICommandHelperClient.LOGGER.error("Failed to save config", e);
        }
    }

    // Provider management
    public Provider getProvider() {
        try {
            return Provider.valueOf(config.provider);
        } catch (IllegalArgumentException e) {
            return Provider.OPENAI;
        }
    }

    public void setProvider(Provider provider) {
        config.provider = provider.name();
    }

    // Get API key for current provider
    public String getApiKey() {
        return switch (getProvider()) {
            case OPENAI -> config.openaiApiKey;
            case ANTHROPIC -> config.anthropicApiKey;
            case GOOGLE -> config.googleApiKey;
            case OPENROUTER -> config.openrouterApiKey;
        };
    }

    // Set API key for current provider
    public void setApiKey(String apiKey) {
        switch (getProvider()) {
            case OPENAI -> config.openaiApiKey = apiKey;
            case ANTHROPIC -> config.anthropicApiKey = apiKey;
            case GOOGLE -> config.googleApiKey = apiKey;
            case OPENROUTER -> config.openrouterApiKey = apiKey;
        }
        save();
    }

    // Get API key for a specific provider
    public String getApiKeyForProvider(Provider provider) {
        return switch (provider) {
            case OPENAI -> config.openaiApiKey;
            case ANTHROPIC -> config.anthropicApiKey;
            case GOOGLE -> config.googleApiKey;
            case OPENROUTER -> config.openrouterApiKey;
        };
    }

    // Set API key for a specific provider
    public void setApiKeyForProvider(Provider provider, String apiKey) {
        switch (provider) {
            case OPENAI -> config.openaiApiKey = apiKey;
            case ANTHROPIC -> config.anthropicApiKey = apiKey;
            case GOOGLE -> config.googleApiKey = apiKey;
            case OPENROUTER -> config.openrouterApiKey = apiKey;
        }
    }

    public String getModel() {
        return config.model;
    }

    public void setModel(String model) {
        config.model = model;
    }

    public boolean isAutoExecute() {
        return config.autoExecute;
    }

    public int getMaxCommandsPerRequest() {
        return config.maxCommandsPerRequest;
    }

    public String getSystemPrompt() {
        return config.systemPrompt;
    }

    public boolean hasApiKey() {
        String key = getApiKey();
        return key != null && !key.isBlank();
    }

    public boolean hasApiKeyForProvider(Provider provider) {
        String key = getApiKeyForProvider(provider);
        return key != null && !key.isBlank();
    }
}
