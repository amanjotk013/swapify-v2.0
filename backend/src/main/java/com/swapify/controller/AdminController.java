package com.swapify.controller;

import com.swapify.exception.CustomApiException;
import com.swapify.model.User;
import com.swapify.repository.SkillRepository;
import com.swapify.repository.WantedRepository;
import com.swapify.service.AdminService;
import com.swapify.service.CreditService;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// REST Controller exposing administrative operations: metrics, user management, safety reports moderation, and skills catalog.
// Matches routes/adminRoutes.js in Node.js.
// All endpoints are strictly protected with requireLogin and requireAdmin.
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final AuthHelper authHelper;
    private final CreditService creditService;
    private final SkillRepository skillRepository;
    private final WantedRepository wantedRepository;
    private final com.swapify.service.CertificateService certificateService;

    // Constructor injection
    public AdminController(AdminService adminService,
                           AuthHelper authHelper,
                           CreditService creditService,
                           SkillRepository skillRepository,
                           WantedRepository wantedRepository,
                           com.swapify.service.CertificateService certificateService) {
        this.adminService = adminService;
        this.authHelper = authHelper;
        this.creditService = creditService;
        this.skillRepository = skillRepository;
        this.wantedRepository = wantedRepository;
        this.certificateService = certificateService;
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

    // ==============================================================
    // 5. Credits Economy & Anti-Cheating Administration
    // ==============================================================

    // GET /api/admin/credits/overview - Returns platform credit circulation metrics
    @GetMapping("/credits/overview")
    public ResponseEntity<Map<String, Object>> getCreditOverview(
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        Map<String, Object> overview = creditService.getCreditOverview();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("overview", overview);
        return ResponseEntity.ok(result);
    }

    // GET /api/admin/credits/flagged-pairs - Identifies suspicious student trading pairs
    @GetMapping("/credits/flagged-pairs")
    public ResponseEntity<Map<String, Object>> getFlaggedPairs(
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        List<Map<String, Object>> flaggedPairs = creditService.getFlaggedPairs();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("flaggedPairs", flaggedPairs);
        result.put("count", flaggedPairs.size());
        return ResponseEntity.ok(result);
    }

    // GET /api/admin/credits/ledger or /api/admin/credits/transactions - Searches system-wide transactions ledger
    @GetMapping({"/credits/ledger", "/credits/transactions"})
    public ResponseEntity<Map<String, Object>> searchLedger(
            @RequestParam(required = false) Integer user_id,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int limit,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);

        int safePage = Math.max(1, page);
        int safeLimit = Math.min(100, Math.max(1, limit));
        int offset = (safePage - 1) * safeLimit;

        List<Map<String, Object>> transactions = creditService.searchAdminLedger(user_id, type, status, search, safeLimit, offset);
        int total = creditService.countAdminLedger(user_id, type, status, search);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("transactions", transactions);
        result.put("total", total);
        result.put("page", safePage);
        result.put("limit", safeLimit);
        result.put("totalPages", (int) Math.ceil((double) total / safeLimit));
        return ResponseEntity.ok(result);
    }

    // POST /api/admin/credits/adjust - Manually adjusts a student's balance with mandatory logged reason
    @PostMapping("/credits/adjust")
    public ResponseEntity<Map<String, Object>> adjustCredits(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        User admin = authHelper.requireAdmin(request, response);

        if (body == null || !body.containsKey("user_id") || !body.containsKey("amount")) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "user_id, amount, and reason are required.");
        }

        int targetUserId;
        int amount;
        String reason = (String) body.get("reason");

        try {
            targetUserId = ((Number) body.get("user_id")).intValue();
            amount = ((Number) body.get("amount")).intValue();
        } catch (Exception e) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Invalid numeric values for user_id or amount.");
        }

        creditService.adminAdjust(admin.getId(), targetUserId, amount, reason);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Successfully adjusted " + amount + " credit(s) for student #" + targetUserId + ".");
        return ResponseEntity.ok(result);
    }

    // POST /api/admin/credits/reverse - Reverses a transaction and writes an append-only reversal entry
    @PostMapping("/credits/reverse")
    public ResponseEntity<Map<String, Object>> reverseTransaction(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        User admin = authHelper.requireAdmin(request, response);

        if (body == null || !body.containsKey("transaction_id") || !body.containsKey("reason")) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "transaction_id and reason are required.");
        }

        int transactionId;
        String reason = (String) body.get("reason");

        try {
            transactionId = ((Number) body.get("transaction_id")).intValue();
        } catch (Exception e) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Invalid transaction_id.");
        }

        creditService.reverseTransaction(admin.getId(), transactionId, reason);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Transaction #" + transactionId + " was successfully reversed.");
        return ResponseEntity.ok(result);
    }

    // POST /api/admin/skills/{id}/toggle-demand - Toggles the is_in_demand flag on a skill
    @PostMapping({"/skills/{id}/toggle-demand", "/skills/{id}/demand"})
    public ResponseEntity<Map<String, Object>> toggleSkillDemand(
            @PathVariable("id") Integer id,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);

        boolean isDemand = skillRepository.toggleInDemand(id);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("skill_id", id);
        result.put("is_in_demand", isDemand);
        result.put("message", "Skill #" + id + " in-demand status set to: " + isDemand);
        return ResponseEntity.ok(result);
    }

    // DELETE /api/admin/wanted/{id} - Admin removal of a wanted post
    @DeleteMapping("/wanted/{id}")
    public ResponseEntity<Map<String, Object>> removeWantedPost(
            @PathVariable("id") Integer id,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);

        int affected = wantedRepository.closePostAdmin(id);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Wanted post #" + id + " has been closed by admin.");
        return ResponseEntity.ok(result);
    }

    // ==============================================================
    // 8. Completion Certificates Governance
    // ==============================================================

    // GET /api/admin/certificates - Searches and lists certificates with pagination and status filters
    @GetMapping("/certificates")
    public ResponseEntity<Map<String, Object>> searchCertificates(
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "status", required = false, defaultValue = "all") String status,
            @RequestParam(value = "page", required = false, defaultValue = "1") int page,
            @RequestParam(value = "limit", required = false, defaultValue = "15") int limit,
            HttpServletRequest request,
            HttpServletResponse response) {
        authHelper.requireAdmin(request, response);
        String searchTerm = (search != null && !search.isEmpty()) ? search : q;
        Map<String, Object> result = certificateService.adminSearchCertificates(searchTerm, status, page, limit);
        return ResponseEntity.ok(result);
    }

    // POST /api/admin/certificates/{id}/revoke - Revokes a completion certificate with mandatory reason
    @PostMapping("/certificates/{id}/revoke")
    public ResponseEntity<Map<String, Object>> revokeCertificate(
            @PathVariable("id") Integer id,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        User admin = authHelper.requireAdmin(request, response);
        String reason = (body != null) ? body.get("reason") : null;
        com.swapify.model.Certificate cert = certificateService.adminRevokeCertificate(admin.getId(), id, reason);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Certificate has been revoked successfully.");
        result.put("certificate", cert);
        return ResponseEntity.ok(result);
    }

    // POST /api/admin/certificates/{id}/correct-name - Corrects recipient name on certificate with mandatory reason
    @PostMapping("/certificates/{id}/correct-name")
    public ResponseEntity<Map<String, Object>> correctCertificateName(
            @PathVariable("id") Integer id,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        User admin = authHelper.requireAdmin(request, response);
        String newName = (body != null) ? body.get("newName") : null;
        String reason = (body != null) ? body.get("reason") : null;
        com.swapify.model.Certificate cert = certificateService.adminCorrectName(admin.getId(), id, newName, reason);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Certificate recipient name has been corrected successfully.");
        result.put("certificate", cert);
        return ResponseEntity.ok(result);
    }
}
