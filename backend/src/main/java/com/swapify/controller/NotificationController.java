package com.swapify.controller;

import com.swapify.model.User;
import com.swapify.service.NotificationService;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// REST Controller exposing student notification endpoints, unread counts, and read receipts.
// Matches routes/notificationRoutes.js in Node.js.
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final AuthHelper authHelper;

    // Constructor injection
    public NotificationController(NotificationService notificationService, AuthHelper authHelper) {
        this.notificationService = notificationService;
        this.authHelper = authHelper;
    }

    // GET /api/notifications - Retrieves notification feed and unread count
    @GetMapping
    public ResponseEntity<Map<String, Object>> getNotifications(
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        Map<String, Object> result = notificationService.getNotifications(user);
        return ResponseEntity.ok(result);
    }

    // GET /api/notifications/unread-count - Retrieves unread count for navbar polling
    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Object>> getUnreadCount(
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        Map<String, Object> result = notificationService.getUnreadCount(user);
        return ResponseEntity.ok(result);
    }

    // POST /api/notifications/{id}/read - Marks a single notification as read
    @PostMapping("/{id}/read")
    public ResponseEntity<Map<String, Object>> markOneRead(
            @PathVariable("id") Integer id,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        Map<String, Object> result = notificationService.markOneRead(user, id);
        return ResponseEntity.ok(result);
    }

    // POST /api/notifications/read-all - Marks all notifications as read for current user
    @PostMapping("/read-all")
    public ResponseEntity<Map<String, Object>> markAllRead(
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        Map<String, Object> result = notificationService.markAllRead(user);
        return ResponseEntity.ok(result);
    }
}
