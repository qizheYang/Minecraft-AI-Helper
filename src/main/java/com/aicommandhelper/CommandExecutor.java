package com.aicommandhelper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Handles sequential command execution with output capture.
 * Waits for command results (like /locate coordinates) before executing next command.
 */
public class CommandExecutor {
    private static CommandExecutor instance;

    private final List<String> commandQueue = new ArrayList<>();
    private final List<String> capturedMessages = new CopyOnWriteArrayList<>();
    private boolean isExecuting = false;
    private int currentCommandIndex = 0;
    private long lastCommandTime = 0;
    private static final long COMMAND_DELAY_MS = 500; // Delay between commands
    private static final long TIMEOUT_MS = 5000; // Wait max 5 seconds for output

    // Pattern to extract coordinates from /locate output
    // Example: "The nearest minecraft:stronghold is at [1234, 56, -789] (about 1000 blocks away)"
    private static final Pattern LOCATE_PATTERN = Pattern.compile(
        "\\[(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+)\\]"
    );

    // Store last located coordinates
    private int lastLocateX = 0;
    private int lastLocateY = 64;
    private int lastLocateZ = 0;
    private boolean hasLocateResult = false;

    // Callback for status updates
    private StatusCallback statusCallback;

    public interface StatusCallback {
        void onStatus(String message);
        void onComplete();
        void onError(String error);
    }

    public static CommandExecutor getInstance() {
        if (instance == null) {
            instance = new CommandExecutor();
        }
        return instance;
    }

    /**
     * Called by Mixin when a chat message is received
     */
    public void onChatMessage(String message) {
        if (!isExecuting) return;

        capturedMessages.add(message);
        AICommandHelperClient.LOGGER.info("Captured message: {}", message);

        // Check for locate command results
        Matcher matcher = LOCATE_PATTERN.matcher(message);
        if (matcher.find()) {
            try {
                lastLocateX = Integer.parseInt(matcher.group(1));
                lastLocateY = Integer.parseInt(matcher.group(2));
                lastLocateZ = Integer.parseInt(matcher.group(3));
                hasLocateResult = true;
                AICommandHelperClient.LOGGER.info("Parsed coordinates: {}, {}, {}", lastLocateX, lastLocateY, lastLocateZ);

                if (statusCallback != null) {
                    statusCallback.onStatus("Found location: " + lastLocateX + ", " + lastLocateY + ", " + lastLocateZ);
                }
            } catch (NumberFormatException e) {
                AICommandHelperClient.LOGGER.error("Failed to parse coordinates", e);
            }
        }
    }

    /**
     * Execute a list of commands sequentially
     */
    public void executeCommands(List<String> commands, StatusCallback callback) {
        if (isExecuting) {
            if (callback != null) {
                callback.onError("Already executing commands");
            }
            return;
        }

        commandQueue.clear();
        commandQueue.addAll(commands);
        capturedMessages.clear();
        currentCommandIndex = 0;
        isExecuting = true;
        hasLocateResult = false;
        statusCallback = callback;

        AICommandHelperClient.LOGGER.info("Starting execution of {} commands", commands.size());

        // Start execution
        executeNextCommand();
    }

    /**
     * Called each tick to check if we should proceed
     */
    public void tick() {
        if (!isExecuting) return;

        long now = System.currentTimeMillis();

        // Check if enough time has passed since last command
        if (now - lastCommandTime >= COMMAND_DELAY_MS) {
            // If we're waiting for locate result and have it, continue
            if (hasLocateResult || now - lastCommandTime >= TIMEOUT_MS) {
                executeNextCommand();
            }
        }
    }

    private void executeNextCommand() {
        if (currentCommandIndex >= commandQueue.size()) {
            // All commands executed
            isExecuting = false;
            if (statusCallback != null) {
                statusCallback.onComplete();
            }
            return;
        }

        String command = commandQueue.get(currentCommandIndex);
        currentCommandIndex++;

        // Replace placeholders with actual coordinates if we have them
        if (hasLocateResult) {
            command = command.replace("<X>", String.valueOf(lastLocateX))
                           .replace("<Y>", String.valueOf(lastLocateY))
                           .replace("<Z>", String.valueOf(lastLocateZ))
                           .replace("<x>", String.valueOf(lastLocateX))
                           .replace("<y>", String.valueOf(lastLocateY))
                           .replace("<z>", String.valueOf(lastLocateZ));
        }

        // Check if command still has placeholders
        if (command.contains("<") && command.contains(">")) {
            AICommandHelperClient.LOGGER.warn("Command still has placeholders: {}", command);
            if (statusCallback != null) {
                statusCallback.onStatus("Skipping command with unresolved placeholders: " + command);
            }
            // Continue to next command
            lastCommandTime = System.currentTimeMillis();
            return;
        }

        // Execute the command
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && client.getNetworkHandler() != null) {
            String cmd = command.startsWith("/") ? command.substring(1) : command;
            AICommandHelperClient.LOGGER.info("Executing: /{}", cmd);

            if (statusCallback != null) {
                statusCallback.onStatus("Executing: /" + cmd);
            }

            // Check if this is a locate command - we need to wait for result
            boolean isLocateCommand = cmd.toLowerCase().startsWith("locate");
            if (isLocateCommand) {
                hasLocateResult = false; // Reset, wait for new result
            }

            client.getNetworkHandler().sendChatCommand(cmd);
            lastCommandTime = System.currentTimeMillis();

            // If not a locate command, proceed faster
            if (!isLocateCommand && currentCommandIndex < commandQueue.size()) {
                // Schedule next command after delay
            }
        } else {
            if (statusCallback != null) {
                statusCallback.onError("Cannot execute - player not in game");
            }
            isExecuting = false;
        }
    }

    /**
     * Stop execution
     */
    public void stop() {
        isExecuting = false;
        commandQueue.clear();
        if (statusCallback != null) {
            statusCallback.onStatus("Execution stopped");
        }
    }

    public boolean isExecuting() {
        return isExecuting;
    }

    public int getRemainingCommands() {
        return commandQueue.size() - currentCommandIndex;
    }
}
