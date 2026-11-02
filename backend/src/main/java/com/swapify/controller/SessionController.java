package com.swapify.controller;

import com.swapify.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// REST Controller exposing session scheduling, confirmation, Jitsi video call gates, and completion endpoints.
// Matches routes/sessionRoutes.js in Node.js.
@RestController
@RequestMapping("/api/sessions")
public class SessionController {

    private final SessionService sessionService;

    // Constructor injection
    public SessionController(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    // GET /api/sessions - List all user sessions categorized by status (upcoming, waiting, completed)
    @GetMapping
    public ResponseEntity<Map<String, Object>> getUserSessions(
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = sessionService.getUserSessions(request, response);
        return ResponseEntity.ok(result);
    }

    // GET /api/sessions/dashboard - Get upcoming confirmed sessions for dashboard widget
    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> getDashboardSessions(
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = sessionService.getDashboardSessions(request, response);
        return ResponseEntity.ok(result);
    }

    // POST /api/sessions - Schedule a new learning session
    @PostMapping
    public ResponseEntity<Map<String, Object>> scheduleSession(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = sessionService.scheduleSession(body, request, response);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    // POST /api/sessions/{id}/confirm - Confirm a scheduled session (other participant only)
    @PostMapping("/{id}/confirm")
    public ResponseEntity<Map<String, Object>> confirmSession(
            @PathVariable("id") int id,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = sessionService.confirmSession(id, request, response);
        return ResponseEntity.ok(result);
    }

    // GET /api/sessions/{id}/call - Securely retrieve the Jitsi video call link (verified against 5 gates)
    @GetMapping("/{id}/call")
    public ResponseEntity<Map<String, Object>> getVideoCall(
            @PathVariable("id") int id,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = sessionService.getVideoCall(id, request, response);
        return ResponseEntity.ok(result);
    }

    // PUT /api/sessions/{id} - Reschedule or update an existing session
    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateSession(
            @PathVariable("id") int id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = sessionService.updateSession(id, body, request, response);
        return ResponseEntity.ok(result);
    }

    // POST /api/sessions/{id}/cancel - Cancel a scheduled session (deactivates video room link)
    @PostMapping("/{id}/cancel")
    public ResponseEntity<Map<String, Object>> cancelSession(
            @PathVariable("id") int id,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = sessionService.cancelSession(id, request, response);
        return ResponseEntity.ok(result);
    }

    // POST /api/sessions/{id}/complete - Mark session as completed (dual-confirmation workflow)
    @PostMapping("/{id}/complete")
    public ResponseEntity<Map<String, Object>> completeSession(
            @PathVariable("id") int id,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = sessionService.completeSession(id, request, response);
        return ResponseEntity.ok(result);
    }
}
