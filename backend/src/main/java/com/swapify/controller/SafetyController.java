package com.swapify.controller;

import com.swapify.model.User;
import com.swapify.service.SafetyService;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// REST Controller exposing safety reports, blocking, unblocking, and restricted users list.
// Matches routes/safetyRoutes.js in Node.js.
@RestController
@RequestMapping("/api/safety")
public class SafetyController {

    private final SafetyService safetyService;
    private final AuthHelper authHelper;

    // Constructor injection
    public SafetyController(SafetyService safetyService, AuthHelper authHelper) {
        this.safetyService = safetyService;
        this.authHelper = authHelper;
    }

    // POST /api/safety/report - Submits a safety report against a student
    @PostMapping("/report")
    public ResponseEntity<Map<String, Object>> reportUser(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        Integer reportedUserId = null;
        String reason = null;
        String details = null;

        if (body != null) {
            Object idObj = body.get("reported_user_id");
            if (idObj instanceof Number) {
                reportedUserId = ((Number) idObj).intValue();
            } else if (idObj instanceof String) {
                try {
                    reportedUserId = Integer.parseInt((String) idObj);
                } catch (NumberFormatException ignored) {}
            }
            reason = (String) body.get("reason");
            details = (String) body.get("details");
        }

        Map<String, Object> result = safetyService.reportUser(user, reportedUserId, reason, details);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    // POST /api/safety/report/{id} - Alternate path used by public profile view
    @PostMapping("/report/{id}")
    public ResponseEntity<Map<String, Object>> reportUserWithPath(
            @PathVariable("id") Integer id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        String reason = null;
        String details = null;

        if (body != null) {
            reason = (String) body.get("reason");
            details = (String) body.get("details");
        }

        Map<String, Object> result = safetyService.reportUser(user, id, reason, details);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    // POST /api/safety/block - Blocks a student using request body
    @PostMapping("/block")
    public ResponseEntity<Map<String, Object>> blockUser(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        Integer blockedId = null;
        if (body != null) {
            Object idObj = body.get("blocked_id");
            if (idObj instanceof Number) {
                blockedId = ((Number) idObj).intValue();
            } else if (idObj instanceof String) {
                try {
                    blockedId = Integer.parseInt((String) idObj);
                } catch (NumberFormatException ignored) {}
            }
        }

        Map<String, Object> result = safetyService.blockUser(user, blockedId);
        return ResponseEntity.ok(result);
    }

    // POST /api/safety/block/{id} - Blocks a student using path variable
    @PostMapping("/block/{id}")
    public ResponseEntity<Map<String, Object>> blockUserWithPath(
            @PathVariable("id") Integer id,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        Map<String, Object> result = safetyService.blockUser(user, id);
        return ResponseEntity.ok(result);
    }

    // DELETE /api/safety/block/{id} - Unblocks a student
    @DeleteMapping("/block/{id}")
    public ResponseEntity<Map<String, Object>> unblockUser(
            @PathVariable("id") Integer id,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        Map<String, Object> result = safetyService.unblockUser(user, id);
        return ResponseEntity.ok(result);
    }

    // GET /api/safety/blocked - Retrieves all students blocked by the logged-in student
    @GetMapping("/blocked")
    public ResponseEntity<Map<String, Object>> getBlockedUsers(
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        Map<String, Object> result = safetyService.getBlockedUsers(user);
        return ResponseEntity.ok(result);
    }
}
