package com.aicommandhelper;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Multi-provider AI client supporting OpenAI, Anthropic, Google, and OpenRouter
 */
public class OpenAIClient {
    private static final Gson GSON = new Gson();
    private final ConfigManager configManager;
    private final HttpClient httpClient;

    public OpenAIClient(ConfigManager configManager) {
        this.configManager = configManager;
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();
    }

    /**
     * Fetch available models for the current provider
     */
    public CompletableFuture<List<String>> fetchAvailableModels(String apiKey) {
        ConfigManager.Provider provider = configManager.getProvider();
        return CompletableFuture.supplyAsync(() -> {
            try {
                return switch (provider) {
                    case OPENAI -> fetchOpenAIModels(apiKey);
                    case ANTHROPIC -> getAnthropicModels();
                    case GOOGLE -> getGoogleModels();
                    case OPENROUTER -> fetchOpenRouterModels(apiKey);
                };
            } catch (Exception e) {
                AICommandHelperClient.LOGGER.error("Failed to fetch models", e);
                throw new RuntimeException("Failed to fetch models: " + e.getMessage(), e);
            }
        });
    }

    private List<String> fetchOpenAIModels(String apiKey) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("https://api.openai.com/v1/models"))
            .header("Authorization", "Bearer " + apiKey)
            .timeout(Duration.ofSeconds(30))
            .GET()
            .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new RuntimeException("API error: " + response.statusCode());
        }

        JsonObject responseJson = GSON.fromJson(response.body(), JsonObject.class);
        JsonArray data = responseJson.getAsJsonArray("data");

        List<String> chatModels = new ArrayList<>();
        for (int i = 0; i < data.size(); i++) {
            String modelId = data.get(i).getAsJsonObject().get("id").getAsString();
            if (isOpenAIChatModel(modelId)) {
                chatModels.add(modelId);
            }
        }

        // Sort to put newer models first
        chatModels.sort((a, b) -> {
            if (a.startsWith("gpt-4o") && !b.startsWith("gpt-4o")) return -1;
            if (!a.startsWith("gpt-4o") && b.startsWith("gpt-4o")) return 1;
            if (a.startsWith("o1") && !b.startsWith("o1")) return -1;
            if (!a.startsWith("o1") && b.startsWith("o1")) return 1;
            if (a.startsWith("gpt-4") && !b.startsWith("gpt-4")) return -1;
            if (!a.startsWith("gpt-4") && b.startsWith("gpt-4")) return 1;
            return a.compareTo(b);
        });

        return chatModels;
    }

    private List<String> getAnthropicModels() {
        // Anthropic doesn't have a models endpoint, return known models
        return List.of(
            "claude-3-5-sonnet-20241022",
            "claude-3-5-haiku-20241022",
            "claude-3-opus-20240229",
            "claude-3-sonnet-20240229",
            "claude-3-haiku-20240307"
        );
    }

    private List<String> getGoogleModels() {
        // Google Gemini models
        return List.of(
            "gemini-1.5-pro",
            "gemini-1.5-flash",
            "gemini-1.5-flash-8b",
            "gemini-1.0-pro"
        );
    }

    private List<String> fetchOpenRouterModels(String apiKey) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("https://openrouter.ai/api/v1/models"))
            .header("Authorization", "Bearer " + apiKey)
            .timeout(Duration.ofSeconds(30))
            .GET()
            .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new RuntimeException("API error: " + response.statusCode());
        }

        JsonObject responseJson = GSON.fromJson(response.body(), JsonObject.class);
        JsonArray data = responseJson.getAsJsonArray("data");

        List<String> chatModels = new ArrayList<>();
        for (int i = 0; i < data.size(); i++) {
            JsonObject model = data.get(i).getAsJsonObject();
            String modelId = model.get("id").getAsString();
            // Filter for text models (exclude image/audio)
            if (isOpenRouterTextModel(modelId)) {
                chatModels.add(modelId);
            }
        }

        // Sort by popularity/quality
        chatModels.sort((a, b) -> {
            // Prioritize certain providers
            int scoreA = getOpenRouterScore(a);
            int scoreB = getOpenRouterScore(b);
            if (scoreA != scoreB) return scoreB - scoreA;
            return a.compareTo(b);
        });

        // Limit to top 50 models to avoid overwhelming the list
        if (chatModels.size() > 50) {
            chatModels = chatModels.subList(0, 50);
        }

        return chatModels;
    }

    private int getOpenRouterScore(String modelId) {
        if (modelId.contains("gpt-4o")) return 100;
        if (modelId.contains("claude-3-5")) return 95;
        if (modelId.contains("claude-3-opus")) return 90;
        if (modelId.contains("gpt-4")) return 85;
        if (modelId.contains("claude-3")) return 80;
        if (modelId.contains("gemini-1.5-pro")) return 75;
        if (modelId.contains("gemini")) return 70;
        if (modelId.contains("llama-3")) return 65;
        if (modelId.contains("mistral")) return 60;
        return 0;
    }

    private boolean isOpenRouterTextModel(String modelId) {
        String lower = modelId.toLowerCase();
        if (lower.contains("vision")) return false;
        if (lower.contains("image")) return false;
        if (lower.contains("audio")) return false;
        if (lower.contains("whisper")) return false;
        if (lower.contains("dall-e")) return false;
        if (lower.contains("stable-diffusion")) return false;
        return true;
    }

    private boolean isOpenAIChatModel(String modelId) {
        String lower = modelId.toLowerCase();

        // Exclude non-chat models
        if (lower.contains("whisper")) return false;
        if (lower.contains("tts")) return false;
        if (lower.contains("dall-e")) return false;
        if (lower.contains("embedding")) return false;
        if (lower.contains("moderation")) return false;
        if (lower.contains("instruct")) return false;
        if (lower.contains("realtime")) return false;
        if (lower.contains("audio")) return false;
        if (lower.contains("search")) return false;
        if (lower.contains("similarity")) return false;
        if (lower.contains("code-")) return false;
        if (lower.contains("text-")) return false;
        if (lower.contains("davinci")) return false;
        if (lower.contains("curie")) return false;
        if (lower.contains("babbage")) return false;
        if (lower.contains("ada")) return false;

        // Include chat models
        if (lower.startsWith("gpt-")) return true;
        if (lower.startsWith("o1")) return true;
        if (lower.startsWith("o3")) return true;
        if (lower.startsWith("chatgpt")) return true;

        return false;
    }

    public CompletableFuture<List<String>> generateCommands(String userPrompt, String playerContext) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return doGenerateCommands(userPrompt, playerContext);
            } catch (Exception e) {
                AICommandHelperClient.LOGGER.error("Failed to generate commands", e);
                throw new RuntimeException("Failed to generate commands: " + e.getMessage(), e);
            }
        });
    }

    private List<String> doGenerateCommands(String userPrompt, String playerContext) throws Exception {
        if (!configManager.hasApiKey()) {
            throw new RuntimeException("No API key configured");
        }

        ConfigManager.Provider provider = configManager.getProvider();
        String content = switch (provider) {
            case OPENAI -> callOpenAI(userPrompt, playerContext);
            case ANTHROPIC -> callAnthropic(userPrompt, playerContext);
            case GOOGLE -> callGoogle(userPrompt, playerContext);
            case OPENROUTER -> callOpenRouter(userPrompt, playerContext);
        };

        return parseCommands(content);
    }

    private String callOpenAI(String userPrompt, String playerContext) throws Exception {
        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", configManager.getModel());
        requestBody.addProperty("max_tokens", 2000);
        requestBody.addProperty("temperature", 0.3);

        JsonArray messages = new JsonArray();

        JsonObject systemMessage = new JsonObject();
        systemMessage.addProperty("role", "system");
        systemMessage.addProperty("content", configManager.getSystemPrompt());
        messages.add(systemMessage);

        String fullPrompt = buildPrompt(userPrompt, playerContext);
        JsonObject userMessage = new JsonObject();
        userMessage.addProperty("role", "user");
        userMessage.addProperty("content", fullPrompt);
        messages.add(userMessage);

        requestBody.add("messages", messages);

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("https://api.openai.com/v1/chat/completions"))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + configManager.getApiKey())
            .timeout(Duration.ofSeconds(60))
            .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(requestBody)))
            .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            AICommandHelperClient.LOGGER.error("OpenAI API error: {} - {}", response.statusCode(), response.body());
            throw new RuntimeException("API error: " + response.statusCode());
        }

        JsonObject responseJson = GSON.fromJson(response.body(), JsonObject.class);
        JsonArray choices = responseJson.getAsJsonArray("choices");

        if (choices == null || choices.isEmpty()) {
            throw new RuntimeException("No response from AI");
        }

        return choices.get(0).getAsJsonObject()
            .getAsJsonObject("message")
            .get("content").getAsString();
    }

    private String callAnthropic(String userPrompt, String playerContext) throws Exception {
        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", configManager.getModel());
        requestBody.addProperty("max_tokens", 2000);
        requestBody.addProperty("system", configManager.getSystemPrompt());

        JsonArray messages = new JsonArray();
        String fullPrompt = buildPrompt(userPrompt, playerContext);
        JsonObject userMessage = new JsonObject();
        userMessage.addProperty("role", "user");
        userMessage.addProperty("content", fullPrompt);
        messages.add(userMessage);

        requestBody.add("messages", messages);

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("https://api.anthropic.com/v1/messages"))
            .header("Content-Type", "application/json")
            .header("x-api-key", configManager.getApiKey())
            .header("anthropic-version", "2023-06-01")
            .timeout(Duration.ofSeconds(60))
            .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(requestBody)))
            .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            AICommandHelperClient.LOGGER.error("Anthropic API error: {} - {}", response.statusCode(), response.body());
            throw new RuntimeException("API error: " + response.statusCode());
        }

        JsonObject responseJson = GSON.fromJson(response.body(), JsonObject.class);
        JsonArray content = responseJson.getAsJsonArray("content");

        if (content == null || content.isEmpty()) {
            throw new RuntimeException("No response from AI");
        }

        return content.get(0).getAsJsonObject().get("text").getAsString();
    }

    private String callGoogle(String userPrompt, String playerContext) throws Exception {
        String model = configManager.getModel();
        String apiKey = configManager.getApiKey();
        String url = String.format(
            "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent?key=%s",
            model, apiKey
        );

        JsonObject requestBody = new JsonObject();

        // System instruction
        JsonObject systemInstruction = new JsonObject();
        JsonArray systemParts = new JsonArray();
        JsonObject systemPart = new JsonObject();
        systemPart.addProperty("text", configManager.getSystemPrompt());
        systemParts.add(systemPart);
        systemInstruction.add("parts", systemParts);
        requestBody.add("system_instruction", systemInstruction);

        // User content
        JsonArray contents = new JsonArray();
        JsonObject userContent = new JsonObject();
        userContent.addProperty("role", "user");
        JsonArray parts = new JsonArray();
        JsonObject part = new JsonObject();
        part.addProperty("text", buildPrompt(userPrompt, playerContext));
        parts.add(part);
        userContent.add("parts", parts);
        contents.add(userContent);
        requestBody.add("contents", contents);

        // Generation config
        JsonObject generationConfig = new JsonObject();
        generationConfig.addProperty("temperature", 0.3);
        generationConfig.addProperty("maxOutputTokens", 2000);
        requestBody.add("generationConfig", generationConfig);

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .header("Content-Type", "application/json")
            .timeout(Duration.ofSeconds(60))
            .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(requestBody)))
            .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            AICommandHelperClient.LOGGER.error("Google API error: {} - {}", response.statusCode(), response.body());
            throw new RuntimeException("API error: " + response.statusCode());
        }

        JsonObject responseJson = GSON.fromJson(response.body(), JsonObject.class);
        JsonArray candidates = responseJson.getAsJsonArray("candidates");

        if (candidates == null || candidates.isEmpty()) {
            throw new RuntimeException("No response from AI");
        }

        JsonObject candidate = candidates.get(0).getAsJsonObject();
        JsonObject content = candidate.getAsJsonObject("content");
        JsonArray responseParts = content.getAsJsonArray("parts");

        if (responseParts == null || responseParts.isEmpty()) {
            throw new RuntimeException("No content in response");
        }

        return responseParts.get(0).getAsJsonObject().get("text").getAsString();
    }

    private String callOpenRouter(String userPrompt, String playerContext) throws Exception {
        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", configManager.getModel());
        requestBody.addProperty("max_tokens", 2000);
        requestBody.addProperty("temperature", 0.3);

        JsonArray messages = new JsonArray();

        JsonObject systemMessage = new JsonObject();
        systemMessage.addProperty("role", "system");
        systemMessage.addProperty("content", configManager.getSystemPrompt());
        messages.add(systemMessage);

        String fullPrompt = buildPrompt(userPrompt, playerContext);
        JsonObject userMessage = new JsonObject();
        userMessage.addProperty("role", "user");
        userMessage.addProperty("content", fullPrompt);
        messages.add(userMessage);

        requestBody.add("messages", messages);

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("https://openrouter.ai/api/v1/chat/completions"))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + configManager.getApiKey())
            .header("HTTP-Referer", "https://github.com/minecraft-ai-helper")
            .header("X-Title", "Minecraft AI Command Helper")
            .timeout(Duration.ofSeconds(60))
            .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(requestBody)))
            .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            AICommandHelperClient.LOGGER.error("OpenRouter API error: {} - {}", response.statusCode(), response.body());
            throw new RuntimeException("API error: " + response.statusCode());
        }

        JsonObject responseJson = GSON.fromJson(response.body(), JsonObject.class);
        JsonArray choices = responseJson.getAsJsonArray("choices");

        if (choices == null || choices.isEmpty()) {
            throw new RuntimeException("No response from AI");
        }

        return choices.get(0).getAsJsonObject()
            .getAsJsonObject("message")
            .get("content").getAsString();
    }

    private String buildPrompt(String userPrompt, String playerContext) {
        if (playerContext != null && !playerContext.isEmpty()) {
            return "Player context: " + playerContext + "\n\nRequest: " + userPrompt;
        }
        return userPrompt;
    }

    private List<String> parseCommands(String content) {
        List<String> result = new ArrayList<>();
        String[] lines = content.split("\n");
        int commandCount = 0;

        for (String line : lines) {
            line = line.trim();

            if (line.isEmpty()) continue;

            // Remove markdown code block markers
            if (line.equals("```") || line.startsWith("```")) continue;

            // Keep comment/instruction lines
            if (line.startsWith("#")) {
                result.add(line);
                continue;
            }

            // Handle command lines
            if (line.startsWith("/")) {
                if (line.length() > 1 && !line.startsWith("//")) {
                    result.add(line);
                    commandCount++;
                    if (commandCount >= configManager.getMaxCommandsPerRequest()) break;
                }
            } else {
                // Try to find a command in the line
                int slashIndex = line.indexOf('/');
                if (slashIndex >= 0) {
                    String cmd = line.substring(slashIndex);
                    if (cmd.length() > 1 && !cmd.startsWith("//")) {
                        result.add(cmd);
                        commandCount++;
                        if (commandCount >= configManager.getMaxCommandsPerRequest()) break;
                    }
                }
            }
        }

        return result;
    }
}
