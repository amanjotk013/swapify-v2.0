package com.swapify.controller;

import com.swapify.service.ChatService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// REST Controller exposing chat endpoints: conversation listings, messages history, polling, and sending messages.
// Matches routes/chatRoutes.js in Node.js.
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    // Constructor injection
    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    // GET /api/chat/conversations - List all active conversations for the logged-in user
    @GetMapping("/conversations")
    public ResponseEntity<Map<String, Object>> getConversations(
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = chatService.getConversations(request, response);
        return ResponseEntity.ok(result);
    }

    // GET /api/chat/{requestId} - Get chat metadata and partner information
    @GetMapping("/{requestId}")
    public ResponseEntity<Map<String, Object>> getChatDetails(
            @PathVariable("requestId") int requestId,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = chatService.getChatDetails(requestId, request, response);
        return ResponseEntity.ok(result);
    }

    // GET /api/chat/{requestId}/messages - Get message history (supports polling via ?after_id=)
    @GetMapping("/{requestId}/messages")
    public ResponseEntity<Map<String, Object>> getMessages(
            @PathVariable("requestId") int requestId,
            @RequestParam(value = "after_id", required = false) Integer afterId,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = chatService.getMessages(requestId, afterId, request, response);
        return ResponseEntity.ok(result);
    }

    // POST /api/chat/{requestId}/messages - Send a new message (rate limited to 20 msg/min)
    @PostMapping("/{requestId}/messages")
    public ResponseEntity<Map<String, Object>> sendMessage(
            @PathVariable("requestId") int requestId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = chatService.sendMessage(requestId, body, request, response);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    // POST /api/chat/{requestId}/read - Mark messages as read
    @PostMapping("/{requestId}/read")
    public ResponseEntity<Map<String, Object>> markAsRead(
            @PathVariable("requestId") int requestId,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = chatService.markAsRead(requestId, request, response);
        return ResponseEntity.ok(result);
    }
}
