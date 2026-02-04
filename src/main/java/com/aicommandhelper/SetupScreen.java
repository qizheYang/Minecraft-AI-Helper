package com.aicommandhelper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SetupScreen extends Screen {
    private final ConfigManager configManager;
    private final OpenAIClient openAIClient;
    private final Runnable onComplete;

    private TextFieldWidget apiKeyField;
    private ButtonWidget saveButton;
    private ButtonWidget fetchModelsButton;

    private String statusMessage = "";
    private boolean isLoading = false;

    // Provider selection
    private int selectedProviderIndex = 0;
    private final ConfigManager.Provider[] providers = ConfigManager.Provider.values();

    // Model selection
    private List<String> availableModels = new ArrayList<>();
    private int selectedModelIndex = 0;
    private int modelScrollOffset = 0;
    private static final int MAX_VISIBLE_MODELS = 4;
    private static final int MODEL_ITEM_HEIGHT = 14;

    // Default models per provider
    private static final Map<ConfigManager.Provider, List<String>> DEFAULT_MODELS = Map.of(
        ConfigManager.Provider.OPENAI, List.of("gpt-4o", "gpt-4o-mini", "gpt-4-turbo", "gpt-3.5-turbo"),
        ConfigManager.Provider.ANTHROPIC, List.of("claude-3-5-sonnet-20241022", "claude-3-5-haiku-20241022", "claude-3-opus-20240229"),
        ConfigManager.Provider.GOOGLE, List.of("gemini-1.5-pro", "gemini-1.5-flash", "gemini-1.5-flash-8b"),
        ConfigManager.Provider.OPENROUTER, List.of("openai/gpt-4o", "anthropic/claude-3.5-sonnet", "google/gemini-pro-1.5")
    );

    public SetupScreen(ConfigManager configManager, OpenAIClient openAIClient, Runnable onComplete) {
        super(Text.literal("AI Command Helper Setup"));
        this.configManager = configManager;
        this.openAIClient = openAIClient;
        this.onComplete = onComplete;

        // Set current provider
        ConfigManager.Provider currentProvider = configManager.getProvider();
        for (int i = 0; i < providers.length; i++) {
            if (providers[i] == currentProvider) {
                selectedProviderIndex = i;
                break;
            }
        }

        // Load default models for current provider
        this.availableModels = new ArrayList<>(DEFAULT_MODELS.get(currentProvider));
        String currentModel = configManager.getModel();
        selectedModelIndex = availableModels.indexOf(currentModel);
        if (selectedModelIndex < 0) {
            availableModels.add(0, currentModel);
            selectedModelIndex = 0;
        }
    }

    @Override
    protected void init() {
        super.init();

        int centerX = this.width / 2;
        int startY = 40;

        // API Key field
        apiKeyField = new TextFieldWidget(
            this.textRenderer,
            centerX - 150,
            startY + 45,
            300,
            20,
            Text.literal("API Key")
        );
        apiKeyField.setMaxLength(200);
        updateApiKeyPlaceholder();

        // Pre-fill if already configured for current provider
        if (configManager.hasApiKey()) {
            String key = configManager.getApiKey();
            apiKeyField.setText(maskApiKey(key));
        }

        this.addSelectableChild(apiKeyField);
        this.setInitialFocus(apiKeyField);

        // Fetch models button
        fetchModelsButton = ButtonWidget.builder(
            Text.literal("Fetch Models"),
            button -> fetchModels()
        ).dimensions(centerX + 55, startY + 70, 95, 20).build();
        this.addDrawableChild(fetchModelsButton);

        // Save button
        saveButton = ButtonWidget.builder(
            Text.literal("Save & Continue"),
            button -> saveAndContinue()
        ).dimensions(centerX - 75, this.height - 35, 150, 20).build();
        this.addDrawableChild(saveButton);
    }

    private void updateApiKeyPlaceholder() {
        ConfigManager.Provider provider = providers[selectedProviderIndex];
        String placeholder = switch (provider) {
            case OPENAI -> "sk-...";
            case ANTHROPIC -> "sk-ant-...";
            case GOOGLE -> "AI...";
            case OPENROUTER -> "sk-or-...";
        };
        apiKeyField.setPlaceholder(Text.literal(placeholder).formatted(Formatting.GRAY));
    }

    private String maskApiKey(String key) {
        if (key == null || key.length() < 10) return key;
        return key.substring(0, Math.min(7, key.length())) + "..." +
               key.substring(key.length() - 4);
    }

    private void onProviderChanged() {
        ConfigManager.Provider provider = providers[selectedProviderIndex];
        configManager.setProvider(provider);

        // Load API key for this provider
        String key = configManager.getApiKeyForProvider(provider);
        if (key != null && !key.isEmpty()) {
            apiKeyField.setText(maskApiKey(key));
        } else {
            apiKeyField.setText("");
        }

        // Load default models for this provider
        availableModels = new ArrayList<>(DEFAULT_MODELS.get(provider));
        selectedModelIndex = 0;
        modelScrollOffset = 0;

        // Try to keep current model if it exists
        String currentModel = configManager.getModel();
        int idx = availableModels.indexOf(currentModel);
        if (idx >= 0) {
            selectedModelIndex = idx;
        }

        updateApiKeyPlaceholder();
        statusMessage = "Provider changed to " + provider.displayName;
    }

    private void fetchModels() {
        String apiKey = apiKeyField.getText().trim();

        // If it's a masked key, use the stored one
        if (apiKey.contains("...") && configManager.hasApiKey()) {
            apiKey = configManager.getApiKey();
        }

        ConfigManager.Provider provider = providers[selectedProviderIndex];
        String keyPrefix = switch (provider) {
            case OPENAI -> "sk-";
            case ANTHROPIC -> "sk-ant-";
            case GOOGLE -> "";  // Google keys vary
            case OPENROUTER -> "sk-or-";
        };

        if (apiKey.isEmpty()) {
            statusMessage = "Please enter an API key first";
            return;
        }

        if (!keyPrefix.isEmpty() && !apiKey.startsWith(keyPrefix)) {
            statusMessage = "API key should start with " + keyPrefix;
            return;
        }

        isLoading = true;
        statusMessage = "Fetching models...";
        fetchModelsButton.active = false;

        // Temporarily set the API key for fetching
        configManager.setApiKeyForProvider(provider, apiKey);

        openAIClient.fetchAvailableModels(apiKey).thenAccept(models -> {
            MinecraftClient.getInstance().execute(() -> {
                isLoading = false;
                if (models.isEmpty()) {
                    statusMessage = "No models found, using defaults";
                    availableModels = new ArrayList<>(DEFAULT_MODELS.get(provider));
                } else {
                    statusMessage = "Found " + models.size() + " models!";
                    availableModels = models;
                }

                // Try to keep current selection
                String currentModel = configManager.getModel();
                selectedModelIndex = availableModels.indexOf(currentModel);
                if (selectedModelIndex < 0) selectedModelIndex = 0;
                modelScrollOffset = 0;

                fetchModelsButton.active = true;
            });
        }).exceptionally(throwable -> {
            MinecraftClient.getInstance().execute(() -> {
                isLoading = false;
                String error = throwable.getMessage();
                if (error.contains("401")) {
                    statusMessage = "Invalid API key";
                } else if (error.contains("403")) {
                    statusMessage = "API key doesn't have permission";
                } else {
                    statusMessage = "Error: " + error;
                }
                fetchModelsButton.active = true;
            });
            return null;
        });
    }

    private void saveAndContinue() {
        String apiKey = apiKeyField.getText().trim();
        ConfigManager.Provider provider = providers[selectedProviderIndex];

        // If it's a masked key and we already have one, keep the old one
        if (apiKey.contains("...") && configManager.hasApiKeyForProvider(provider)) {
            // Keep existing key
        } else if (apiKey.isEmpty()) {
            statusMessage = "Please enter an API key";
            return;
        } else {
            configManager.setApiKeyForProvider(provider, apiKey);
        }

        // Save provider and model
        configManager.setProvider(provider);
        if (selectedModelIndex >= 0 && selectedModelIndex < availableModels.size()) {
            configManager.setModel(availableModels.get(selectedModelIndex));
        }

        configManager.save();
        statusMessage = "Saved!";

        if (onComplete != null) {
            onComplete.run();
        }

        this.close();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);

        int centerX = this.width / 2;
        int startY = 40;

        // Title
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, centerX, 10, 0xFFFFFF);

        // Provider section
        context.drawTextWithShadow(this.textRenderer, "AI Provider:", centerX - 150, startY, 0xFFFFFF);

        // Provider buttons (horizontal)
        int providerY = startY + 12;
        int buttonWidth = 73;
        int buttonSpacing = 2;
        int totalWidth = providers.length * buttonWidth + (providers.length - 1) * buttonSpacing;
        int providerStartX = centerX - totalWidth / 2;

        for (int i = 0; i < providers.length; i++) {
            int x = providerStartX + i * (buttonWidth + buttonSpacing);
            boolean selected = i == selectedProviderIndex;
            boolean hovered = mouseX >= x && mouseX < x + buttonWidth && mouseY >= providerY && mouseY < providerY + 16;

            int borderColor = selected ? 0xFF00FF00 : 0xFF555555;
            int bgColor = selected ? 0xFF006600 : (hovered ? 0xFF333366 : 0xFF222222);
            // Draw border (outline)
            context.fill(x, providerY, x + buttonWidth, providerY + 1, borderColor); // top
            context.fill(x, providerY + 15, x + buttonWidth, providerY + 16, borderColor); // bottom
            context.fill(x, providerY, x + 1, providerY + 16, borderColor); // left
            context.fill(x + buttonWidth - 1, providerY, x + buttonWidth, providerY + 16, borderColor); // right
            // Draw background
            context.fill(x + 1, providerY + 1, x + buttonWidth - 1, providerY + 15, bgColor);

            String name = switch (providers[i]) {
                case OPENAI -> "OpenAI";
                case ANTHROPIC -> "Claude";
                case GOOGLE -> "Gemini";
                case OPENROUTER -> "OpenRouter";
            };

            int textColor = selected ? 0x55FF55 : 0xCCCCCC;
            int textX = x + (buttonWidth - this.textRenderer.getWidth(name)) / 2;
            context.drawTextWithShadow(this.textRenderer, name, textX, providerY + 4, textColor);
        }

        // API Key section
        context.drawTextWithShadow(this.textRenderer, "API Key:", centerX - 150, startY + 33, 0xFFFFFF);
        apiKeyField.render(context, mouseX, mouseY, delta);

        // Model list section
        int modelListY = startY + 95;
        context.drawTextWithShadow(this.textRenderer, "Model: (click to select)", centerX - 150, modelListY - 12, 0xFFFFFF);

        // Model list background
        int listX = centerX - 150;
        int listWidth = 300;
        int listHeight = MAX_VISIBLE_MODELS * MODEL_ITEM_HEIGHT + 4;
        context.fill(listX - 1, modelListY - 1, listX + listWidth + 1, modelListY + listHeight + 1, 0xFF333333);
        context.fill(listX, modelListY, listX + listWidth, modelListY + listHeight, 0xFF000000);

        // Model items
        int visibleCount = Math.min(availableModels.size(), MAX_VISIBLE_MODELS);
        for (int i = 0; i < visibleCount; i++) {
            int actualIndex = i + modelScrollOffset;
            if (actualIndex >= availableModels.size()) break;

            String model = availableModels.get(actualIndex);
            int itemY = modelListY + 2 + i * MODEL_ITEM_HEIGHT;

            boolean selected = actualIndex == selectedModelIndex;
            boolean hovered = mouseX >= listX && mouseX < listX + listWidth &&
                             mouseY >= itemY - 1 && mouseY < itemY + MODEL_ITEM_HEIGHT - 1;

            if (selected) {
                context.fill(listX + 1, itemY - 1, listX + listWidth - 1, itemY + MODEL_ITEM_HEIGHT - 2, 0xFF004400);
            } else if (hovered) {
                context.fill(listX + 1, itemY - 1, listX + listWidth - 1, itemY + MODEL_ITEM_HEIGHT - 2, 0xFF222244);
            }

            int textColor = selected ? 0x55FF55 : 0xCCCCCC;
            String displayName = model;
            if (this.textRenderer.getWidth(displayName) > listWidth - 10) {
                displayName = this.textRenderer.trimToWidth(displayName, listWidth - 15) + "...";
            }
            context.drawTextWithShadow(this.textRenderer, displayName, listX + 4, itemY + 1, textColor);
        }

        // Scroll indicator
        if (availableModels.size() > MAX_VISIBLE_MODELS) {
            String scrollInfo = String.format("(%d-%d of %d)",
                modelScrollOffset + 1,
                Math.min(modelScrollOffset + MAX_VISIBLE_MODELS, availableModels.size()),
                availableModels.size());
            context.drawTextWithShadow(this.textRenderer, scrollInfo, listX, modelListY + listHeight + 3, 0x888888);
        }

        // Selected model display
        if (selectedModelIndex >= 0 && selectedModelIndex < availableModels.size()) {
            String selected = "Selected: " + availableModels.get(selectedModelIndex);
            if (this.textRenderer.getWidth(selected) > 300) {
                selected = this.textRenderer.trimToWidth(selected, 290) + "...";
            }
            context.drawCenteredTextWithShadow(this.textRenderer, selected, centerX, modelListY + listHeight + 18, 0x55FF55);
        }

        // Status message
        if (!statusMessage.isEmpty()) {
            int color = statusMessage.startsWith("Error") || statusMessage.contains("Invalid") ? 0xFF5555 :
                       statusMessage.equals("Saved!") ? 0x55FF55 : 0xFFFF55;
            context.drawCenteredTextWithShadow(this.textRenderer, statusMessage, centerX, this.height - 55, color);
        }

        // Help text
        ConfigManager.Provider provider = providers[selectedProviderIndex];
        String helpUrl = switch (provider) {
            case OPENAI -> "platform.openai.com/api-keys";
            case ANTHROPIC -> "console.anthropic.com";
            case GOOGLE -> "makersuite.google.com/app/apikey";
            case OPENROUTER -> "openrouter.ai/keys";
        };
        context.drawCenteredTextWithShadow(this.textRenderer, "Get API key: " + helpUrl, centerX, this.height - 18, 0x888888);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = click.x();
        double mouseY = click.y();

        int centerX = this.width / 2;
        int startY = 40;

        // Check provider buttons
        int providerY = startY + 12;
        int buttonWidth = 73;
        int buttonSpacing = 2;
        int totalWidth = providers.length * buttonWidth + (providers.length - 1) * buttonSpacing;
        int providerStartX = centerX - totalWidth / 2;

        for (int i = 0; i < providers.length; i++) {
            int x = providerStartX + i * (buttonWidth + buttonSpacing);
            if (mouseX >= x && mouseX < x + buttonWidth && mouseY >= providerY && mouseY < providerY + 16) {
                if (i != selectedProviderIndex) {
                    selectedProviderIndex = i;
                    onProviderChanged();
                }
                return true;
            }
        }

        // Check model list
        int modelListY = startY + 95;
        int listX = centerX - 150;
        int listWidth = 300;

        int visibleCount = Math.min(availableModels.size(), MAX_VISIBLE_MODELS);
        for (int i = 0; i < visibleCount; i++) {
            int actualIndex = i + modelScrollOffset;
            if (actualIndex >= availableModels.size()) break;

            int itemY = modelListY + 2 + i * MODEL_ITEM_HEIGHT;
            if (mouseX >= listX && mouseX < listX + listWidth &&
                mouseY >= itemY - 1 && mouseY < itemY + MODEL_ITEM_HEIGHT - 1) {
                selectedModelIndex = actualIndex;
                return true;
            }
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int centerX = this.width / 2;
        int startY = 40;
        int modelListY = startY + 95;
        int listX = centerX - 150;
        int listWidth = 300;
        int listHeight = MAX_VISIBLE_MODELS * MODEL_ITEM_HEIGHT + 4;

        if (mouseX >= listX && mouseX < listX + listWidth &&
            mouseY >= modelListY && mouseY < modelListY + listHeight) {
            if (availableModels.size() > MAX_VISIBLE_MODELS) {
                modelScrollOffset -= (int) verticalAmount;
                modelScrollOffset = Math.max(0, Math.min(modelScrollOffset, availableModels.size() - MAX_VISIBLE_MODELS));
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return configManager.hasApiKey();
    }
}
