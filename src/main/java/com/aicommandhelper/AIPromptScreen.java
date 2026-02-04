package com.aicommandhelper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class AIPromptScreen extends Screen {
    private final OpenAIClient openAIClient;
    private final ConfigManager configManager;

    private TextFieldWidget promptField;
    private ButtonWidget sendButton;
    private ButtonWidget cancelButton;
    private ButtonWidget executeButton;
    private ButtonWidget executeAllButton;
    private ButtonWidget settingsButton;

    private boolean isLoading = false;
    private String statusMessage = "";
    private List<OutputLine> outputLines = new ArrayList<>();
    private int selectedCommandIndex = -1;
    private int scrollOffset = 0;

    // Represents a line in the output - either a command or an instruction
    private static class OutputLine {
        final String text;
        final boolean isCommand;
        final boolean hasPlaceholder;

        OutputLine(String text, boolean isCommand) {
            this.text = text;
            this.isCommand = isCommand;
            this.hasPlaceholder = text.contains("<") && text.contains(">");
        }
    }

    public AIPromptScreen(OpenAIClient openAIClient, ConfigManager configManager) {
        super(Text.translatable("aicommandhelper.screen.title"));
        this.openAIClient = openAIClient;
        this.configManager = configManager;
    }

    @Override
    protected void init() {
        super.init();

        int centerX = this.width / 2;
        int promptY = 50;

        // Prompt text field
        promptField = new TextFieldWidget(
            this.textRenderer,
            centerX - 150,
            promptY,
            300,
            20,
            Text.literal("Prompt")
        );
        promptField.setMaxLength(500);
        promptField.setPlaceholder(Text.literal("e.g., tp me to nearest stronghold").formatted(Formatting.GRAY));
        this.addSelectableChild(promptField);
        this.setInitialFocus(promptField);

        // Send button
        sendButton = ButtonWidget.builder(
            Text.translatable("aicommandhelper.screen.send"),
            button -> sendPrompt()
        ).dimensions(centerX - 150, promptY + 30, 95, 20).build();
        this.addDrawableChild(sendButton);

        // Cancel button
        cancelButton = ButtonWidget.builder(
            Text.translatable("aicommandhelper.screen.cancel"),
            button -> this.close()
        ).dimensions(centerX - 50, promptY + 30, 95, 20).build();
        this.addDrawableChild(cancelButton);

        // Settings button
        settingsButton = ButtonWidget.builder(
            Text.literal("Settings"),
            button -> openSettings()
        ).dimensions(centerX + 50, promptY + 30, 95, 20).build();
        this.addDrawableChild(settingsButton);

        // Execute selected command button (hidden initially)
        executeButton = ButtonWidget.builder(
            Text.literal("Execute Selected"),
            button -> executeSelectedCommand()
        ).dimensions(centerX - 150, this.height - 50, 95, 20).build();
        executeButton.visible = false;
        this.addDrawableChild(executeButton);

        // Execute all commands button (hidden initially)
        executeAllButton = ButtonWidget.builder(
            Text.literal("Execute All Commands"),
            button -> executeAllCommands()
        ).dimensions(centerX - 50, this.height - 50, 145, 20).build();
        executeAllButton.visible = false;
        this.addDrawableChild(executeAllButton);
    }

    private void openSettings() {
        MinecraftClient client = MinecraftClient.getInstance();
        client.setScreen(new SetupScreen(configManager, openAIClient, () -> {
            client.setScreen(this);
        }));
    }

    private void sendPrompt() {
        String prompt = promptField.getText().trim();
        if (prompt.isEmpty()) {
            statusMessage = "Please enter a prompt";
            return;
        }

        if (!configManager.hasApiKey()) {
            statusMessage = "No API key! Press Settings to configure.";
            return;
        }

        isLoading = true;
        statusMessage = "Thinking...";
        outputLines.clear();
        selectedCommandIndex = -1;
        sendButton.active = false;

        // Get player context
        String playerContext = getPlayerContext();

        // Send to OpenAI
        CompletableFuture<List<String>> future = openAIClient.generateCommands(prompt, playerContext);

        future.thenAccept(lines -> {
            MinecraftClient.getInstance().execute(() -> {
                isLoading = false;
                processResponse(lines);
                sendButton.active = true;
            });
        }).exceptionally(throwable -> {
            MinecraftClient.getInstance().execute(() -> {
                isLoading = false;
                statusMessage = "Error: " + throwable.getMessage();
                sendButton.active = true;
            });
            return null;
        });
    }

    private void processResponse(List<String> lines) {
        outputLines.clear();
        int commandCount = 0;
        int firstCommandIndex = -1;

        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;

            boolean isCommand = line.startsWith("/");
            boolean isComment = line.startsWith("#");

            if (isCommand) {
                outputLines.add(new OutputLine(line, true));
                if (firstCommandIndex < 0) {
                    firstCommandIndex = outputLines.size() - 1;
                }
                commandCount++;
            } else if (isComment) {
                // Convert # comments to instructions
                String instruction = line.substring(1).trim();
                outputLines.add(new OutputLine(instruction, false));
            }
        }

        if (commandCount == 0) {
            statusMessage = "No commands generated";
            executeButton.visible = false;
            executeAllButton.visible = false;
        } else {
            int placeholderCount = 0;
            for (OutputLine ol : outputLines) {
                if (ol.isCommand && ol.hasPlaceholder) {
                    placeholderCount++;
                }
            }

            if (placeholderCount > 0) {
                statusMessage = commandCount + " command(s) generated. " + placeholderCount + " need coordinates - see instructions!";
            } else {
                statusMessage = commandCount + " command(s) generated. Click to select, then execute.";
            }

            selectedCommandIndex = firstCommandIndex;
            executeButton.visible = true;
            executeAllButton.visible = true;

            // Auto-execute if configured (but not if there are placeholders)
            if (configManager.isAutoExecute() && placeholderCount == 0) {
                executeAllCommands();
            }
        }
    }

    private String getPlayerContext() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return "";

        StringBuilder context = new StringBuilder();
        context.append("Position: ")
            .append(String.format("%.1f, %.1f, %.1f",
                client.player.getX(),
                client.player.getY(),
                client.player.getZ()));

        context.append(" | Facing: ")
            .append(client.player.getHorizontalFacing().asString());

        if (client.world != null) {
            context.append(" | Dimension: ")
                .append(client.world.getRegistryKey().getValue().toString());
        }

        return context.toString();
    }

    private void executeSelectedCommand() {
        if (selectedCommandIndex >= 0 && selectedCommandIndex < outputLines.size()) {
            OutputLine line = outputLines.get(selectedCommandIndex);
            if (line.isCommand) {
                if (line.hasPlaceholder) {
                    statusMessage = "This command has placeholders (<X> <Y> <Z>). Run /locate first, then edit manually.";
                    return;
                }
                executeCommand(line.text);
                outputLines.remove(selectedCommandIndex);

                // Find next command
                selectedCommandIndex = -1;
                for (int i = 0; i < outputLines.size(); i++) {
                    if (outputLines.get(i).isCommand) {
                        selectedCommandIndex = i;
                        break;
                    }
                }

                if (selectedCommandIndex < 0) {
                    executeButton.visible = false;
                    executeAllButton.visible = false;
                    statusMessage = "All commands executed!";
                }
            }
        }
    }

    private void executeAllCommands() {
        // Collect all commands for sequential execution
        List<String> commands = new ArrayList<>();
        for (OutputLine line : outputLines) {
            if (line.isCommand) {
                commands.add(line.text);
            }
        }

        if (commands.isEmpty()) {
            statusMessage = "No commands to execute";
            return;
        }

        // Use CommandExecutor for sequential execution with output capture
        CommandExecutor.getInstance().executeCommands(commands, new CommandExecutor.StatusCallback() {
            @Override
            public void onStatus(String message) {
                MinecraftClient.getInstance().execute(() -> {
                    statusMessage = message;
                });
            }

            @Override
            public void onComplete() {
                MinecraftClient.getInstance().execute(() -> {
                    statusMessage = "All commands executed!";
                    outputLines.clear();
                    executeButton.visible = false;
                    executeAllButton.visible = false;
                });
            }

            @Override
            public void onError(String error) {
                MinecraftClient.getInstance().execute(() -> {
                    statusMessage = "Error: " + error;
                });
            }
        });

        // Close the screen so player can see chat output
        this.close();
    }

    private void executeCommand(String command) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && client.getNetworkHandler() != null) {
            // Remove leading slash for sendChatCommand
            String cmd = command.startsWith("/") ? command.substring(1) : command;
            AICommandHelperClient.LOGGER.info("Executing command: /{}", cmd);
            client.getNetworkHandler().sendChatCommand(cmd);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // Don't call renderBackground - parent class handles it in 1.21.11
        super.render(context, mouseX, mouseY, delta);

        // Draw title
        context.drawCenteredTextWithShadow(
            this.textRenderer,
            this.title,
            this.width / 2,
            20,
            0xFFFFFF
        );

        // Draw prompt label
        context.drawTextWithShadow(
            this.textRenderer,
            Text.translatable("aicommandhelper.screen.prompt"),
            this.width / 2 - 150,
            38,
            0xAAAAAA
        );

        // Draw prompt field
        promptField.render(context, mouseX, mouseY, delta);

        // Draw status message
        if (!statusMessage.isEmpty()) {
            int statusColor = isLoading ? 0xFFFF00 : (statusMessage.startsWith("Error") ? 0xFF5555 : 0x55FF55);
            context.drawCenteredTextWithShadow(
                this.textRenderer,
                statusMessage,
                this.width / 2,
                90,
                statusColor
            );
        }

        // Draw output lines (commands and instructions)
        if (!outputLines.isEmpty()) {
            int startY = 110;
            int maxVisible = (this.height - 170) / 14;

            context.drawTextWithShadow(
                this.textRenderer,
                "AI Response (green = command, yellow = instruction):",
                this.width / 2 - 150,
                startY - 15,
                0xFFFFFF
            );

            for (int i = 0; i < Math.min(outputLines.size(), maxVisible); i++) {
                int actualIndex = i + scrollOffset;
                if (actualIndex >= outputLines.size()) break;

                OutputLine line = outputLines.get(actualIndex);
                int y = startY + i * 14;

                // Highlight selected command
                if (line.isCommand && actualIndex == selectedCommandIndex) {
                    context.fill(
                        this.width / 2 - 152,
                        y - 1,
                        this.width / 2 + 152,
                        y + 11,
                        0x4400FF00
                    );
                }

                // Truncate long lines
                String displayText = line.text;
                if (this.textRenderer.getWidth(displayText) > 300) {
                    displayText = this.textRenderer.trimToWidth(displayText, 290) + "...";
                }

                // Color based on type
                int color;
                if (line.isCommand) {
                    if (line.hasPlaceholder) {
                        color = 0xFFA500; // Orange for commands with placeholders
                    } else if (actualIndex == selectedCommandIndex) {
                        color = 0x00FF00; // Bright green for selected
                    } else {
                        color = 0x55FF55; // Green for commands
                    }
                } else {
                    color = 0xFFFF55; // Yellow for instructions
                }

                // Add prefix for clarity
                String prefix = line.isCommand ? "" : "> ";

                context.drawTextWithShadow(
                    this.textRenderer,
                    prefix + displayText,
                    this.width / 2 - 150,
                    y,
                    color
                );
            }

            // Scroll indicator
            if (outputLines.size() > maxVisible) {
                context.drawTextWithShadow(
                    this.textRenderer,
                    String.format("Showing %d-%d of %d (scroll to see more)",
                        scrollOffset + 1,
                        Math.min(scrollOffset + maxVisible, outputLines.size()),
                        outputLines.size()),
                    this.width / 2 - 150,
                    this.height - 75,
                    0x888888
                );
            }
        }

        // Help text at bottom
        context.drawCenteredTextWithShadow(
            this.textRenderer,
            "Press H anytime for settings | G to open this screen",
            this.width / 2,
            this.height - 25,
            0x666666
        );
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = click.x();
        double mouseY = click.y();

        // Check if clicking on a command
        if (!outputLines.isEmpty()) {
            int startY = 110;
            int maxVisible = (this.height - 170) / 14;

            for (int i = 0; i < Math.min(outputLines.size(), maxVisible); i++) {
                int actualIndex = i + scrollOffset;
                if (actualIndex >= outputLines.size()) break;

                OutputLine line = outputLines.get(actualIndex);
                if (!line.isCommand) continue; // Only commands are selectable

                int y = startY + i * 14;
                if (mouseX >= this.width / 2 - 152 && mouseX <= this.width / 2 + 152 &&
                    mouseY >= y - 1 && mouseY <= y + 11) {
                    selectedCommandIndex = actualIndex;
                    return true;
                }
            }
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (!outputLines.isEmpty()) {
            int maxVisible = (this.height - 170) / 14;
            if (outputLines.size() > maxVisible) {
                scrollOffset -= (int) verticalAmount;
                scrollOffset = Math.max(0, Math.min(scrollOffset, outputLines.size() - maxVisible));
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int keyCode = input.key();

        // Enter key sends prompt or executes selected command
        if (keyCode == 257) { // ENTER
            if (!outputLines.isEmpty() && selectedCommandIndex >= 0) {
                executeSelectedCommand();
                return true;
            } else if (!isLoading) {
                sendPrompt();
                return true;
            }
        }

        // Arrow keys for command selection
        if (!outputLines.isEmpty()) {
            if (keyCode == 265) { // UP
                // Find previous command
                for (int i = selectedCommandIndex - 1; i >= 0; i--) {
                    if (outputLines.get(i).isCommand) {
                        selectedCommandIndex = i;
                        break;
                    }
                }
                return true;
            }
            if (keyCode == 264) { // DOWN
                // Find next command
                for (int i = selectedCommandIndex + 1; i < outputLines.size(); i++) {
                    if (outputLines.get(i).isCommand) {
                        selectedCommandIndex = i;
                        break;
                    }
                }
                return true;
            }
        }

        return super.keyPressed(input);
    }

    @Override
    public boolean shouldPause() {
        return false; // Don't pause the game
    }
}
