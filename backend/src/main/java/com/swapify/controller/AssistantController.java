package com.swapify.controller;

import com.swapify.service.AssistantService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// REST controller exposing AI Assistant endpoints for settings, history, and message generation.
@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    // GET /api/assistant/status - Reports current LLM provider and operational status
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus() {
        return ResponseEntity.ok(assistantService.getStatus());
    }

    // GET /api/assistant/settings - Retrieves current bot settings or defaults
    @GetMapping("/settings")
    public ResponseEntity<Map<String, Object>> getSettings(HttpServletRequest request, HttpServletResponse response) {
        return ResponseEntity.ok(assistantService.getSettings(request, response));
    }

    // PUT /api/assistant/settings - Updates assistant name and preferences
    @PutMapping("/settings")
    public ResponseEntity<Map<String, Object>> updateSettings(HttpServletRequest request,
                                                              HttpServletResponse response,
                                                              @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(assistantService.updateSettings(request, response, body));
    }

    // GET /api/assistant/messages - Retrieves up to 50 recent messages
    @GetMapping("/messages")
    public ResponseEntity<Map<String, Object>> getMessages(HttpServletRequest request, HttpServletResponse response) {
        return ResponseEntity.ok(assistantService.getMessages(request, response));
    }

    // POST /api/assistant/message - Sends student prompt and receives AI assistant reply
    @PostMapping("/message")
    public ResponseEntity<Map<String, Object>> processMessage(HttpServletRequest request,
                                                              HttpServletResponse response,
                                                              @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(assistantService.processMessage(request, response, body));
    }

    // DELETE /api/assistant/messages - Clears conversation history
    @DeleteMapping("/messages")
    public ResponseEntity<Map<String, Object>> clearMessages(HttpServletRequest request, HttpServletResponse response) {
        return ResponseEntity.ok(assistantService.clearMessages(request, response));
    }
}
