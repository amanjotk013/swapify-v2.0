package com.swapify.controller;

import com.swapify.model.LearningPlan;
import com.swapify.model.User;
import com.swapify.service.CertificateService;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

// REST Controller managing peer course learning plans (propose, confirm, progress, complete)
@RestController
@RequestMapping("/api/plans")
public class LearningPlanController {

    private final CertificateService certificateService;
    private final AuthHelper authHelper;

    // Constructor injection
    public LearningPlanController(CertificateService certificateService, AuthHelper authHelper) {
        this.certificateService = certificateService;
        this.authHelper = authHelper;
    }

    // Helper to safely extract integer from Map
    private Integer getIntField(Map<String, Object> map, String key1, String key2) {
        Object val = map.get(key1);
        if (val == null && key2 != null) {
            val = map.get(key2);
        }
        if (val instanceof Number) {
            return ((Number) val).intValue();
        }
        if (val instanceof String) {
            try {
                return Integer.parseInt((String) val);
            } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    // Helper to safely extract string from Map
    private String getStringField(Map<String, Object> map, String key1, String key2) {
        Object val = map.get(key1);
        if (val == null && key2 != null) {
            val = map.get(key2);
        }
        return val != null ? val.toString() : null;
    }

    // POST /api/plans - Proposes a new learning plan for an accepted swap
    @PostMapping
    public ResponseEntity<Map<String, Object>> createPlan(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        Integer requestId = getIntField(body, "requestId", "request_id");
        Integer skillId = getIntField(body, "skillId", "skill_id");
        Integer plannedSessions = getIntField(body, "plannedSessions", "planned_sessions");
        String goal = getStringField(body, "goal", null);

        if (requestId == null || skillId == null || plannedSessions == null) {
            Map<String, Object> err = new HashMap<>();
            err.put("success", false);
            err.put("error", "requestId, skillId, and plannedSessions are required.");
            return ResponseEntity.badRequest().body(err);
        }

        LearningPlan plan = certificateService.createPlan(user.getId(), requestId, skillId, plannedSessions, goal);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("message", "Learning plan created successfully.");
        res.put("plan", plan);
        return ResponseEntity.status(HttpStatus.CREATED).body(res);
    }

    // GET /api/plans/request/{requestId} - Retrieves learning plan for a specific swap request
    @GetMapping("/request/{requestId}")
    public ResponseEntity<Map<String, Object>> getPlanByRequestId(
            @PathVariable("requestId") int requestId,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        LearningPlan plan = certificateService.getPlanByRequestId(user.getId(), requestId);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("plan", plan);
        return ResponseEntity.ok(res);
    }

    // GET /api/plans/{id} - Retrieves a single learning plan by ID
    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getPlanById(
            @PathVariable("id") int id,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        LearningPlan plan = certificateService.getPlan(user.getId(), id);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("plan", plan);
        return ResponseEntity.ok(res);
    }

    // POST /api/plans/{id}/confirm - Partner confirms proposed learning plan
    @PostMapping("/{id}/confirm")
    public ResponseEntity<Map<String, Object>> confirmPlan(
            @PathVariable("id") int id,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        LearningPlan plan = certificateService.confirmPlan(user.getId(), id);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("message", "Learning plan confirmed and active.");
        res.put("plan", plan);
        return ResponseEntity.ok(res);
    }

    // POST /api/plans/{id}/teacher-complete - Teacher marks course as completed with topics covered
    @PostMapping("/{id}/teacher-complete")
    public ResponseEntity<Map<String, Object>> teacherMarkComplete(
            @PathVariable("id") int id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        String topicsCovered = getStringField(body, "topicsCovered", "topics_covered");

        LearningPlan plan = certificateService.teacherMarkComplete(user.getId(), id, topicsCovered);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("message", "Course marked complete by teacher. Awaiting learner confirmation.");
        res.put("plan", plan);
        return ResponseEntity.ok(res);
    }

    // POST /api/plans/{id}/learner-confirm - Learner confirms course completion
    @PostMapping("/{id}/learner-confirm")
    public ResponseEntity<Map<String, Object>> learnerConfirm(
            @PathVariable("id") int id,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        LearningPlan plan = certificateService.learnerConfirm(user.getId(), id);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("message", "Course completion confirmed! Certificate is now ready to claim.");
        res.put("plan", plan);
        return ResponseEntity.ok(res);
    }

    // POST /api/plans/{id}/cancel - Cancels an active or proposed learning plan halfway
    @PostMapping("/{id}/cancel")
    public ResponseEntity<Map<String, Object>> cancelPlan(
            @PathVariable("id") int id,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        LearningPlan plan = certificateService.cancelPlan(user.getId(), id);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("message", "Learning plan cancelled successfully.");
        res.put("plan", plan);
        return ResponseEntity.ok(res);
    }
}
