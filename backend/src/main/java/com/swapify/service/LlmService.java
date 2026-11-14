package com.swapify.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.swapify.exception.CustomApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// LLM service wrapper providing integration with AI providers (OpenAI, Gemini, Groq, Ollama, OpenRouter).
// Uses OpenAI-compatible chat completions specification with configurable timeout and token limits.
@Service
public class LlmService {

    @Value("${swapify.llm.provider:openai}")
    private String provider;

    @Value("${swapify.llm.model:gpt-4o-mini}")
    private String model;

    @Value("${swapify.llm.api-key:}")
    private String apiKey;

    @Value("${swapify.llm.api-url:https://api.openai.com/v1/chat/completions}")
    private String apiUrl;

    @Value("${swapify.llm.timeout-seconds:20}")
    private int timeoutSeconds;

    @Value("${swapify.llm.max-tokens:500}")
    private int maxTokens;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    // Sends the system prompt and conversation messages to the LLM provider and returns the assistant's reply.
    public String generateReply(String systemPrompt, List<Map<String, String>> messages) {
        // 1. Verify API Key presence
        if (apiKey == null || apiKey.trim().isEmpty() || apiKey.contains("your_llm_api_key_here")) {
            throw new CustomApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The AI assistant is temporarily unavailable. Please configure the LLM API key in application.properties or .env.");
        }

        // 2. Built-in Offline Demo Engine (activated by setting LLM_API_KEY=demo or LLM_API_KEY=offline)
        String trimmedKey = apiKey.trim().toLowerCase();
        if ("demo".equals(trimmedKey) || "offline".equals(trimmedKey) || "mock".equals(trimmedKey)) {
            return generateOfflineReply(systemPrompt, messages);
        }

        // Smart Provider / Model / Endpoint Resolution
        String targetUrl = apiUrl;
        String targetModel = model;

        // Auto-detect Google Gemini keys (starts with AIzaSy) or provider name
        if (apiKey.trim().startsWith("AIzaSy") || "gemini".equalsIgnoreCase(provider) || "google".equalsIgnoreCase(provider)) {
            if (targetUrl == null || targetUrl.contains("api.openai.com")) {
                targetUrl = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions";
            }
            if (targetModel == null || "gpt-4o-mini".equals(targetModel)) {
                targetModel = "gemini-1.5-flash";
            }
        }
        // Auto-detect Groq keys (starts with gsk_) or provider name
        else if (apiKey.trim().startsWith("gsk_") || "groq".equalsIgnoreCase(provider)) {
            if (targetUrl == null || targetUrl.contains("api.openai.com")) {
                targetUrl = "https://api.groq.com/openai/v1/chat/completions";
            }
            if (targetModel == null || "gpt-4o-mini".equals(targetModel)) {
                targetModel = "llama-3.1-8b-instant";
            }
        }
        // Auto-detect OpenRouter keys (starts with sk-or-) or provider name
        else if (apiKey.trim().startsWith("sk-or-") || "openrouter".equalsIgnoreCase(provider)) {
            if (targetUrl == null || targetUrl.contains("api.openai.com")) {
                targetUrl = "https://openrouter.ai/api/v1/chat/completions";
            }
            if (targetModel == null || "gpt-4o-mini".equals(targetModel)) {
                targetModel = "meta-llama/llama-3.1-8b-instruct:free";
            }
        }
        // Local Ollama
        else if ("ollama".equalsIgnoreCase(provider)) {
            if (targetUrl == null || targetUrl.contains("api.openai.com")) {
                targetUrl = "http://localhost:11434/v1/chat/completions";
            }
            if (targetModel == null || "gpt-4o-mini".equals(targetModel)) {
                targetModel = "llama3";
            }
        }

        try {
            // 3. Build JSON payload for chat completions
            ObjectNode rootNode = objectMapper.createObjectNode();
            rootNode.put("model", targetModel);
            rootNode.put("max_tokens", maxTokens);
            rootNode.put("temperature", 0.7);

            ArrayNode messagesArray = rootNode.putArray("messages");

            // System prompt
            ObjectNode systemNode = messagesArray.addObject();
            systemNode.put("role", "system");
            systemNode.put("content", systemPrompt);

            // Conversation history & user prompt
            for (Map<String, String> msg : messages) {
                ObjectNode msgNode = messagesArray.addObject();
                msgNode.put("role", msg.get("role"));
                msgNode.put("content", msg.get("content"));
            }

            String requestBody = objectMapper.writeValueAsString(rootNode);

            // 4. Build HTTP Request
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(targetUrl))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey.trim())
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            // 5. Send request (Message bodies are intentionally NEVER logged)
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 401) {
                throw new CustomApiException(HttpStatus.SERVICE_UNAVAILABLE,
                        "AI assistant authentication failed. Please verify your LLM API key.");
            } else if (response.statusCode() == 429) {
                throw new CustomApiException(HttpStatus.TOO_MANY_REQUESTS,
                        "The upstream AI provider rate limit was reached. Please try again shortly.");
            } else if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new CustomApiException(HttpStatus.SERVICE_UNAVAILABLE,
                        "The AI assistant is temporarily unavailable. Upstream provider returned HTTP " + response.statusCode());
            }

            // 6. Parse response JSON
            JsonNode responseJson = objectMapper.readTree(response.body());
            JsonNode choices = responseJson.path("choices");
            if (choices.isArray() && choices.size() > 0) {
                JsonNode messageNode = choices.get(0).path("message");
                String content = messageNode.path("content").asText("");
                if (!content.trim().isEmpty()) {
                    return content.trim();
                }
            }

            throw new CustomApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The AI assistant did not produce a response. Please try again.");

        } catch (HttpTimeoutException e) {
            throw new CustomApiException(HttpStatus.GATEWAY_TIMEOUT,
                    "The AI assistant timed out while generating a response. Please try again in a moment.");
        } catch (CustomApiException e) {
            throw e;
        } catch (Exception e) {
            throw new CustomApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The AI assistant is temporarily unavailable. Please try again later.");
        }
    }

    // Returns current operational status and active provider configuration
    public Map<String, Object> getStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        String effectiveProvider = provider;
        if (apiKey != null && apiKey.trim().startsWith("AIzaSy")) effectiveProvider = "gemini";
        else if (apiKey != null && apiKey.trim().startsWith("gsk_")) effectiveProvider = "groq";
        else if (apiKey != null && apiKey.trim().startsWith("sk-or-")) effectiveProvider = "openrouter";

        boolean isDemo = apiKey == null || apiKey.trim().isEmpty() || "demo".equalsIgnoreCase(apiKey.trim()) || "offline".equalsIgnoreCase(apiKey.trim()) || "mock".equalsIgnoreCase(apiKey.trim());

        status.put("provider", effectiveProvider);
        status.put("model", model);
        status.put("isLive", !isDemo);
        status.put("mode", isDemo ? "demo_offline" : "live_api");
        return status;
    }

    // Built-in intelligent offline campus responder for demo/local evaluation without external API keys
    private String generateOfflineReply(String systemPrompt, List<Map<String, String>> messages) {
        String lastUserMsg = "";
        for (int i = messages.size() - 1; i >= 0; i--) {
            if ("user".equalsIgnoreCase(messages.get(i).get("role"))) {
                lastUserMsg = messages.get(i).get("content").toLowerCase().trim();
                break;
            }
        }

        if (lastUserMsg.contains("bio") || lastUserMsg.contains("profile")) {
            return "Here are a couple of ideas to improve your profile bio:\n" +
                   "• 'Computer science student who enjoys building clean web tools. Excited to share programming tips in exchange for learning guitar or creative design!'\n" +
                   "• 'Passionate campus learner looking to swap skills with zero money involved. Open for both online and in-person campus meetups!'\n" +
                   "Be sure to specify what days you are free to boost your match suggestions.";
        }

        if (lastUserMsg.contains("skill") || lastUserMsg.contains("add")) {
            return "Based on popular swaps on Swapify, here are great skills to add:\n" +
                   "• High-demand to teach: Python, Web Development, Graphic Design (Figma), Spoken English, Video Editing.\n" +
                   "• Fun skills to learn: Acoustic Guitar, Public Speaking, Data Analysis, Photography.\n" +
                   "Having at least 2 skills you can teach and 2 skills you want to learn unlocks the best swap matches.";
        }

        if (lastUserMsg.contains("request") || lastUserMsg.contains("draft") || lastUserMsg.contains("write")) {
            return "Here is a courteous swap request message you can copy and send:\n" +
                   "\"Hey! I saw your profile and love that you're teaching skills I'm excited to learn. I'd love to propose a skill swap where I can help you with what I know, and we can learn together. Check out my profile and let me know if you'd like to schedule a session!\"";
        }

        if (lastUserMsg.contains("safe") || lastUserMsg.contains("meet") || lastUserMsg.contains("stranger") || lastUserMsg.contains("report")) {
            return "Here are 4 essential Swapify safety rules:\n" +
                   "1. Meet in daylight in public campus spaces (library, canteen, campus cafe).\n" +
                   "2. For online sessions, use Swapify's built-in Jitsi video room—never share personal phone numbers or home addresses.\n" +
                   "3. Never exchange cash or gift cards—Swapify is strictly zero-money barter.\n" +
                   "4. If anyone behaves inappropriately, click their profile or chat menu and select 'Report & Block' to alert moderators.";
        }

        if (lastUserMsg.contains("homework") || lastUserMsg.contains("assignment") || lastUserMsg.contains("code") || lastUserMsg.contains("solve") || lastUserMsg.contains("exam") || lastUserMsg.contains("math") || lastUserMsg.contains("calculus")) {
            return "I apologize, but I am specialized strictly for Swapify skill exchange, profile tips, and campus safety. I cannot solve homework assignments or write external code for classes. Would you like tips on finding a programming peer tutor on Swapify instead?";
        }

        if (lastUserMsg.contains("swap") || lastUserMsg.contains("session") || lastUserMsg.contains("how") || lastUserMsg.contains("how does it work") || lastUserMsg.contains("mechanism")) {
            return "Swapify makes peer learning simple in 4 steps:\n" +
                   "1. Find a Partner: Browse skills or check your Matches.\n" +
                   "2. Swap Request: Propose a skill barter detailing what you will teach and learn.\n" +
                   "3. Session & Video: Meet in person or enter the 5-gate Jitsi video room at the scheduled time.\n" +
                   "4. Confirmation & Reviews: Both students double-confirm completion and leave reviews to build campus trust.";
        }

        return "Hi there! I'm your Swapify AI assistant. I'm here to help you navigate skill sharing on campus. You can ask me to:\n" +
               "• Improve your profile bio\n" +
               "• Suggest complementary skills to add\n" +
               "• Draft a swap request message\n" +
               "• Share safety tips for campus or online sessions\n" +
               "• Explain how Swapify swaps, sessions, and reviews work!";
    }
}
