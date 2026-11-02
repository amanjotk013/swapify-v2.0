package com.swapify.controller;

import com.swapify.service.AdminService;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// REST Controller exposing administrative operations: metrics, user management, safety reports moderation, and skills catalog.
// Matches routes/adminRoutes.js in Node.js.
// All endpoints are strictly protected with requireLogin and requireAdmin.
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final AuthHelper authHelper;

    // Constructor injection
    public AdminController(AdminService adminService, AuthHelper authHelper) {
        this.adminService = adminService;
        this.authHelper = authHelper;
    }

    // ==============================================================
    // 1. Dashboard Metrics
    // ==============================================================

    // GET /api/admin/stats - Retrieves platform top-level metrics
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getDashboardStats(
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        Map<String, Object> result = adminService.getDashboardStats();
        return ResponseEntity.ok(result);
    }

    // ==============================================================
    // 2. User Management
    // ==============================================================

    // GET /api/admin/users - Searches and lists student accounts
    @GetMapping("/users")
    public ResponseEntity<Map<String, Object>> searchUsers(
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "status", required = false, defaultValue = "all") String status,
            @RequestParam(value = "page", required = false, defaultValue = "1") int page,
            @RequestParam(value = "limit", required = false, defaultValue = "15") int limit,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        String searchTerm = (search != null && !search.isEmpty()) ? search : q;
        Map<String, Object> result = adminService.searchUsers(searchTerm, status, page, limit);
        return ResponseEntity.ok(result);
    }

    // GET /api/admin/users/{id} - Retrieves full details and activity for a student
    @GetMapping("/users/{id}")
    public ResponseEntity<Map<String, Object>> getUserDetails(
            @PathVariable("id") Integer id,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        Map<String, Object> result = adminService.getUserDetails(id);
        return ResponseEntity.ok(result);
    }

    // POST /api/admin/users/{id}/suspend - Suspends a student account
    @PostMapping("/users/{id}/suspend")
    public ResponseEntity<Map<String, Object>> suspendUser(
            @PathVariable("id") Integer id,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        Map<String, Object> result = adminService.suspendUser(id);
        return ResponseEntity.ok(result);
    }

    // POST /api/admin/users/{id}/unsuspend - Reactivates a suspended student account
    @PostMapping("/users/{id}/unsuspend")
    public ResponseEntity<Map<String, Object>> unsuspendUser(
            @PathVariable("id") Integer id,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        Map<String, Object> result = adminService.unsuspendUser(id);
        return ResponseEntity.ok(result);
    }

    // DELETE /api/admin/users/{id} - Permanently deletes a student account
    @DeleteMapping("/users/{id}")
    public ResponseEntity<Map<String, Object>> deleteUser(
            @PathVariable("id") Integer id,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        Map<String, Object> result = adminService.deleteUser(id);
        return ResponseEntity.ok(result);
    }

    // ==============================================================
    // 3. Reports Moderation
    // ==============================================================

    // GET /api/admin/reports - Lists moderation reports by status filter
    @GetMapping("/reports")
    public ResponseEntity<Map<String, Object>> getReports(
            @RequestParam(value = "filter", required = false, defaultValue = "open") String filter,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        Map<String, Object> result = adminService.getReports(filter);
        return ResponseEntity.ok(result);
    }

    // GET /api/admin/reports/{id} - Retrieves single report details
    @GetMapping("/reports/{id}")
    public ResponseEntity<Map<String, Object>> getReportDetails(
            @PathVariable("id") Integer id,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        Map<String, Object> result = adminService.getReportDetails(id);
        return ResponseEntity.ok(result);
    }

    // POST /api/admin/reports/{id}/action - Moderation action on report (warn, suspend, dismiss)
    @PostMapping("/reports/{id}/action")
    public ResponseEntity<Map<String, Object>> handleReportAction(
            @PathVariable("id") Integer id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);

        String action = null;
        String adminNote = null;
        if (body != null) {
            action = (String) body.get("action");
            adminNote = (String) body.get("admin_note");
        }

        Map<String, Object> result = adminService.handleReportAction(id, action, adminNote);
        return ResponseEntity.ok(result);
    }

    // ==============================================================
    // 4. Skills & Categories Management
    // ==============================================================

    // GET /api/admin/skills/pending - Lists pending suggested skills
    @GetMapping("/skills/pending")
    public ResponseEntity<Map<String, Object>> getPendingSkills(
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        Map<String, Object> result = adminService.getPendingSkills();
        return ResponseEntity.ok(result);
    }

    // POST /api/admin/skills/{id}/approve - Approves a suggested skill
    @PostMapping("/skills/{id}/approve")
    public ResponseEntity<Map<String, Object>> approveSkill(
            @PathVariable("id") Integer id,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        Map<String, Object> result = adminService.approveSkill(id);
        return ResponseEntity.ok(result);
    }

    // DELETE /api/admin/skills/{id}/reject - Rejects a suggested skill
    @DeleteMapping("/skills/{id}/reject")
    public ResponseEntity<Map<String, Object>> rejectSkill(
            @PathVariable("id") Integer id,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        Map<String, Object> result = adminService.rejectSkill(id);
        return ResponseEntity.ok(result);
    }

    // GET /api/admin/skills - Retrieves all skills across platform
    @GetMapping("/skills")
    public ResponseEntity<Map<String, Object>> getAllSkills(
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        Map<String, Object> result = adminService.getAllSkills();
        return ResponseEntity.ok(result);
    }

    // PUT /api/admin/skills/{id} - Edits an existing skill name or category
    @PutMapping("/skills/{id}")
    public ResponseEntity<Map<String, Object>> updateSkill(
            @PathVariable("id") Integer id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);

        String name = null;
        Integer categoryId = null;

        if (body != null) {
            name = (String) body.get("name");
            Object catObj = body.get("category_id");
            if (catObj instanceof Number) {
                categoryId = ((Number) catObj).intValue();
            } else if (catObj instanceof String) {
                try {
                    categoryId = Integer.parseInt((String) catObj);
                } catch (NumberFormatException ignored) {}
            }
        }

        Map<String, Object> result = adminService.updateSkill(id, name, categoryId);
        return ResponseEntity.ok(result);
    }

    // GET /api/admin/categories - Lists all categories with skills count
    @GetMapping("/categories")
    public ResponseEntity<Map<String, Object>> getCategories(
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        Map<String, Object> result = adminService.getCategories();
        return ResponseEntity.ok(result);
    }

    // POST /api/admin/categories - Creates a new curriculum category
    @PostMapping("/categories")
    public ResponseEntity<Map<String, Object>> createCategory(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);

        String name = null;
        if (body != null) {
            name = (String) body.get("name");
        }

        Map<String, Object> result = adminService.createCategory(name);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }
}
