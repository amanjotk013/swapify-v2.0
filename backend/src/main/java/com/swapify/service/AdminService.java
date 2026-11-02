package com.swapify.service;

import com.swapify.exception.CustomApiException;
import com.swapify.repository.AdminRepository;
import com.swapify.repository.NotificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.*;

// Service class handling administrative oversight, metrics, student account controls, moderation reports, and curriculum catalogs.
// Replicates business logic from controllers/adminController.js in Node.js.
@Service
public class AdminService {

    private final AdminRepository adminRepository;
    private final NotificationRepository notificationRepository;

    // Constructor injection
    public AdminService(AdminRepository adminRepository, NotificationRepository notificationRepository) {
        this.adminRepository = adminRepository;
        this.notificationRepository = notificationRepository;
    }

    // ==============================================================
    // 1. Dashboard Metrics
    // ==============================================================

    // Retrieves top-level platform statistics for the administrator overview.
    public Map<String, Object> getDashboardStats() {
        Map<String, Object> rawStats = adminRepository.getDashboardStats();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalUsers", getNumber(rawStats.get("total_users")));
        stats.put("newUsersThisWeek", getNumber(rawStats.get("new_users_this_week")));
        stats.put("totalSwapRequests", getNumber(rawStats.get("total_swap_requests")));
        stats.put("completedSessions", getNumber(rawStats.get("completed_sessions")));
        stats.put("openReports", getNumber(rawStats.get("open_reports")));
        stats.put("pendingSkills", getNumber(rawStats.get("pending_skills")));

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("stats", stats);
        return response;
    }

    // ==============================================================
    // 2. User Management
    // ==============================================================

    // Searches and lists student accounts with pagination and status filters.
    public Map<String, Object> searchUsers(String search, String status, int page, int limit) {
        String cleanSearch = search != null ? search.trim() : "";
        String cleanStatus = ("active".equalsIgnoreCase(status) || "suspended".equalsIgnoreCase(status))
                ? status.toLowerCase()
                : "all";

        int safePage = Math.max(1, page);
        int safeLimit = Math.max(1, Math.min(50, limit));
        int offset = (safePage - 1) * safeLimit;

        int totalCount = adminRepository.countAdminUsers(cleanSearch, cleanStatus);
        int totalPages = (int) Math.ceil((double) totalCount / safeLimit);
        if (totalPages < 1) {
            totalPages = 1;
        }

        List<Map<String, Object>> rows = adminRepository.searchAdminUsers(cleanSearch, cleanStatus, safeLimit, offset);
        List<Map<String, Object>> formattedUsers = new ArrayList<>();

        for (Map<String, Object> row : rows) {
            Map<String, Object> user = new LinkedHashMap<>();
            user.put("id", row.get("id"));
            user.put("name", row.get("name"));
            user.put("email", row.get("email"));
            user.put("role", row.get("role"));
            user.put("college", row.get("college") != null ? row.get("college") : "Not specified");
            user.put("city", row.get("city") != null ? row.get("city") : "Not specified");
            user.put("status", row.get("status"));
            String photo = (String) row.get("photo_url");
            user.put("photoUrl", photo != null && !photo.trim().isEmpty() ? photo : "/images/default-avatar.png");
            user.put("teachSkillsCount", getNumber(row.get("teach_skills_count")));
            user.put("learnSkillsCount", getNumber(row.get("learn_skills_count")));
            user.put("swapsCount", getNumber(row.get("swaps_count")));
            user.put("reportsAgainstCount", getNumber(row.get("reports_against_count")));
            user.put("createdAt", row.get("created_at"));
            formattedUsers.add(user);
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("users", formattedUsers);
        response.put("totalCount", totalCount);
        response.put("page", safePage);
        response.put("totalPages", totalPages);
        response.put("limit", safeLimit);
        return response;
    }

    // Retrieves comprehensive student details, skills, and moderation history.
    public Map<String, Object> getUserDetails(Integer userId) {
        if (userId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid user ID is required.");
        }

        Map<String, Object> basic = adminRepository.getAdminUserBasic(userId);
        if (basic == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Student user not found.");
        }

        List<Map<String, Object>> teachSkills = adminRepository.getAdminUserTeachSkills(userId);
        List<Map<String, Object>> learnSkills = adminRepository.getAdminUserLearnSkills(userId);
        List<Map<String, Object>> reports = adminRepository.getAdminUserReports(userId);

        Map<String, Object> userMap = new LinkedHashMap<>();
        userMap.put("id", basic.get("id"));
        userMap.put("name", basic.get("name"));
        userMap.put("email", basic.get("email"));
        userMap.put("role", basic.get("role"));
        userMap.put("college", basic.get("college"));
        userMap.put("city", basic.get("city"));
        userMap.put("bio", basic.get("bio"));
        userMap.put("availability", basic.get("availability"));
        userMap.put("meetingMode", basic.get("meeting_mode"));
        userMap.put("status", basic.get("status"));
        String photo = (String) basic.get("photo_url");
        userMap.put("photoUrl", photo != null && !photo.trim().isEmpty() ? photo : "/images/default-avatar.png");
        userMap.put("createdAt", basic.get("created_at"));
        userMap.put("swapsCount", getNumber(basic.get("swaps_count")));
        userMap.put("completedSessionsCount", getNumber(basic.get("completed_sessions_count")));

        Map<String, Object> ratingMap = new LinkedHashMap<>();
        Object avgObj = basic.get("avg_rating");
        double avg = avgObj != null ? ((Number) avgObj).doubleValue() : 5.0;
        ratingMap.put("average", avg);
        ratingMap.put("count", getNumber(basic.get("reviews_count")));
        userMap.put("rating", ratingMap);

        userMap.put("teachingSkills", teachSkills);
        userMap.put("learningSkills", learnSkills);
        userMap.put("reportsHistory", reports);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("user", userMap);
        return response;
    }

    // Suspends a student account, cancels their active sessions and proposals, and alerts partners.
    public Map<String, Object> suspendUser(Integer userId) {
        if (userId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid user ID is required.");
        }

        Map<String, Object> targetUser = adminRepository.getAdminUserBasic(userId);
        if (targetUser == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "User not found.");
        }

        String role = (String) targetUser.get("role");
        if ("admin".equalsIgnoreCase(role)) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "Administrator accounts cannot be suspended.");
        }

        String currentStatus = (String) targetUser.get("status");
        if ("suspended".equalsIgnoreCase(currentStatus)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "This user account is already suspended.");
        }

        // Edge Case Handling:
        // 1. Identify all open/active scheduled or confirmed sessions involving this student
        List<Map<String, Object>> activeSessions = adminRepository.findActiveSessionsForSuspendedUser(userId);

        // 2. Cancel all active sessions and wipe out cryptographic video tokens
        adminRepository.cancelActiveSessionsForUser(userId);

        // 3. Cancel all pending swap proposals
        adminRepository.cancelPendingRequestsForUser(userId);

        // 4. Update the user status to 'suspended'
        adminRepository.updateUserStatus("suspended", userId);

        String targetUserName = (String) targetUser.get("name");

        // 5. Notify the other participant for each cancelled session
        for (Map<String, Object> session : activeSessions) {
            int partnerId = ((Number) session.get("partner_id")).intValue();
            Object scheduledAt = session.get("scheduled_at");
            String formattedDate = formatDateShort(scheduledAt);

            String notifText = "Your learning session scheduled for " + formattedDate + " with " + targetUserName + " has been cancelled because their account was suspended by moderation.";
            notificationRepository.insertNotification(partnerId, "session_cancelled", notifText, "/sessions");
        }

        // 6. Notify the suspended user
        notificationRepository.insertNotification(userId, "account_suspended",
                "Your Swapify account has been suspended by an administrator for violating community standards.", "/");

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("message", "User " + targetUserName + " has been suspended. " + activeSessions.size() + " active session(s) were cancelled and partners were notified.");
        response.put("cancelledSessionsCount", activeSessions.size());
        return response;
    }

    // Unsuspends a previously suspended user account.
    public Map<String, Object> unsuspendUser(Integer userId) {
        if (userId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid user ID is required.");
        }

        Map<String, Object> targetUser = adminRepository.getAdminUserBasic(userId);
        if (targetUser == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "User not found.");
        }

        String currentStatus = (String) targetUser.get("status");
        if ("active".equalsIgnoreCase(currentStatus)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "User account is already active.");
        }

        adminRepository.updateUserStatus("active", userId);

        // Notify user of reactivation
        notificationRepository.insertNotification(userId, "account_unsuspended",
                "Your Swapify account has been reactivated by an administrator. You can now browse skills and send swap requests!", "/dashboard");

        String targetUserName = (String) targetUser.get("name");
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("message", "User " + targetUserName + " has been reactivated successfully.");
        return response;
    }

    // Permanently removes a user account from Swapify.
    public Map<String, Object> deleteUser(Integer userId) {
        if (userId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid user ID is required.");
        }

        Map<String, Object> targetUser = adminRepository.getAdminUserBasic(userId);
        if (targetUser == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "User not found.");
        }

        String role = (String) targetUser.get("role");
        if ("admin".equalsIgnoreCase(role)) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "Administrator accounts cannot be deleted.");
        }

        // Cancel active sessions and notify partners prior to deletion
        List<Map<String, Object>> activeSessions = adminRepository.findActiveSessionsForSuspendedUser(userId);
        String targetUserName = (String) targetUser.get("name");

        for (Map<String, Object> session : activeSessions) {
            int partnerId = ((Number) session.get("partner_id")).intValue();
            String notifText = "Your session with " + targetUserName + " has been cancelled because their account was removed from the platform.";
            notificationRepository.insertNotification(partnerId, "session_cancelled", notifText, "/sessions");
        }

        adminRepository.deleteUserById(userId);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("message", "User " + targetUserName + " and all related records have been permanently deleted.");
        return response;
    }

    // ==============================================================
    // 3. Reports Moderation
    // ==============================================================

    // Lists platform moderation reports filtered by status ('open', 'closed', 'all').
    public Map<String, Object> getReports(String filter) {
        String cleanFilter = ("all".equalsIgnoreCase(filter) || "closed".equalsIgnoreCase(filter))
                ? filter.toLowerCase()
                : "open";

        List<Map<String, Object>> rows = adminRepository.getAdminReports(cleanFilter);
        List<Map<String, Object>> formattedReports = new ArrayList<>();

        for (Map<String, Object> r : rows) {
            formattedReports.add(formatReportMap(r));
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("filter", cleanFilter);
        response.put("reports", formattedReports);
        return response;
    }

    // Retrieves full details for a single moderation report.
    public Map<String, Object> getReportDetails(Integer reportId) {
        if (reportId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid report ID is required.");
        }

        Map<String, Object> row = adminRepository.getAdminReportById(reportId);
        if (row == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Report not found.");
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("report", formatReportMap(row));
        return response;
    }

    // Executes a moderation decision on a report: warn, suspend, or dismiss.
    public Map<String, Object> handleReportAction(Integer reportId, String action, String adminNote) {
        if (reportId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid report ID is required.");
        }

        if (action == null || (!"warn".equalsIgnoreCase(action) && !"suspend".equalsIgnoreCase(action) && !"dismiss".equalsIgnoreCase(action))) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid action is required: \"warn\", \"suspend\", or \"dismiss\".");
        }

        Map<String, Object> report = adminRepository.getAdminReportById(reportId);
        if (report == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Report not found.");
        }

        String trimmedNote = adminNote != null ? adminNote.trim() : "";
        String cleanAction = action.toLowerCase();
        String newStatus = "resolved";
        String responseMessage = "";

        int reportedUserId = ((Number) report.get("reported_user_id")).intValue();
        String reportedName = (String) report.get("reported_name");
        int reporterId = ((Number) report.get("reporter_id")).intValue();

        if ("warn".equals(cleanAction)) {
            newStatus = "resolved";
            String warningText = !trimmedNote.isEmpty()
                    ? "Formal Community Warning: An administrator reviewed a safety report filed regarding your account. Reason: \"" + report.get("reason") + "\". Moderator note: \"" + trimmedNote + "\". Please adhere to Swapify conduct guidelines."
                    : "Formal Community Warning: An administrator reviewed a safety report filed regarding your account. Reason: \"" + report.get("reason") + "\". Please review community safety standards.";

            notificationRepository.insertNotification(reportedUserId, "moderation_warning", warningText, "/safety");
            responseMessage = "Report #" + reportId + " resolved with a formal moderation warning issued to " + reportedName + ".";

        } else if ("suspend".equals(cleanAction)) {
            newStatus = "resolved";
            adminRepository.updateUserStatus("suspended", reportedUserId);
            adminRepository.cancelActiveSessionsForUser(reportedUserId);
            adminRepository.cancelPendingRequestsForUser(reportedUserId);

            String suspendNote = !trimmedNote.isEmpty() ? trimmedNote : "Violation of community standards";
            notificationRepository.insertNotification(reportedUserId, "account_suspended",
                    "Your account has been suspended following administrative review of a report. Note: \"" + suspendNote + "\"", "/");

            responseMessage = "Report #" + reportId + " resolved and student " + reportedName + " has been suspended.";

        } else if ("dismiss".equals(cleanAction)) {
            newStatus = "dismissed";
            responseMessage = "Report #" + reportId + " was dismissed.";
        }

        // Persist new status and administrative note on report
        adminRepository.updateReportAction(newStatus, trimmedNote, reportId);

        // Notify reporter that report has been processed
        notificationRepository.insertNotification(reporterId, "report_resolved",
                "Update: Your report regarding " + reportedName + " has been reviewed and resolved by our moderation team. Thank you for keeping Swapify safe!", "/safety");

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("message", responseMessage);
        response.put("status", newStatus);
        return response;
    }

    // ==============================================================
    // 4. Skills & Categories Management
    // ==============================================================

    // Lists pending skills suggested by students awaiting admin approval.
    public Map<String, Object> getPendingSkills() {
        List<Map<String, Object>> rows = adminRepository.getPendingSkills();
        List<Map<String, Object>> skills = new ArrayList<>();

        for (Map<String, Object> s : rows) {
            Map<String, Object> skill = new LinkedHashMap<>();
            skill.put("id", s.get("id"));
            skill.put("name", s.get("name"));
            skill.put("categoryId", s.get("category_id"));
            skill.put("categoryName", s.get("category_name"));

            Object suggesterId = s.get("suggester_id");
            if (suggesterId != null) {
                Map<String, Object> suggester = new LinkedHashMap<>();
                suggester.put("id", suggesterId);
                suggester.put("name", s.get("suggester_name"));
                suggester.put("email", s.get("suggester_email"));
                skill.put("suggester", suggester);
            } else {
                skill.put("suggester", null);
            }

            skill.put("createdAt", s.get("created_at"));
            skills.add(skill);
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("skills", skills);
        return response;
    }

    // Approves a suggested skill, making it visible to all platform users.
    public Map<String, Object> approveSkill(Integer skillId) {
        if (skillId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid skill ID is required.");
        }

        Map<String, Object> skill = adminRepository.getSkillById(skillId);
        if (skill == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Skill not found.");
        }

        boolean isApproved = Boolean.TRUE.equals(skill.get("is_approved"));
        if (isApproved) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Skill is already approved.");
        }

        adminRepository.approveSkill(skillId);

        String skillName = (String) skill.get("name");
        Object suggestedBy = skill.get("suggested_by");

        // If suggested by a student, notify them of the approval
        if (suggestedBy != null) {
            int suggesterId = ((Number) suggestedBy).intValue();
            notificationRepository.insertNotification(suggesterId, "skill_approved",
                    "Great news! Your suggested skill \"" + skillName + "\" has been approved by admin and is now available to all students!", "/skills");
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("message", "Skill \"" + skillName + "\" approved successfully! It is now visible to all students across Swapify.");
        return response;
    }

    // Rejects and removes a suggested skill.
    public Map<String, Object> rejectSkill(Integer skillId) {
        if (skillId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid skill ID is required.");
        }

        Map<String, Object> skill = adminRepository.getSkillById(skillId);
        if (skill == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Skill not found.");
        }

        boolean isApproved = Boolean.TRUE.equals(skill.get("is_approved"));
        if (isApproved) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Approved skills cannot be rejected via this endpoint.");
        }

        String skillName = (String) skill.get("name");
        Object suggestedBy = skill.get("suggested_by");

        // Notify suggester if user exists
        if (suggestedBy != null) {
            int suggesterId = ((Number) suggestedBy).intValue();
            notificationRepository.insertNotification(suggesterId, "skill_rejected",
                    "Your suggested skill \"" + skillName + "\" was reviewed by administration and not approved at this time.", "/skills");
        }

        adminRepository.rejectSkill(skillId);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("message", "Suggested skill \"" + skillName + "\" has been rejected and removed.");
        return response;
    }

    // Retrieves all skills across the platform for administrative editing.
    public Map<String, Object> getAllSkills() {
        List<Map<String, Object>> rows = adminRepository.getAllSkillsAdmin();
        List<Map<String, Object>> skills = new ArrayList<>();

        for (Map<String, Object> s : rows) {
            Map<String, Object> skill = new LinkedHashMap<>();
            skill.put("id", s.get("id"));
            skill.put("name", s.get("name"));
            skill.put("categoryId", s.get("category_id"));
            skill.put("categoryName", s.get("category_name"));
            skill.put("isApproved", Boolean.TRUE.equals(s.get("is_approved")));
            skill.put("usageCount", getNumber(s.get("usage_count")));
            skill.put("createdAt", s.get("created_at"));
            skills.add(skill);
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("skills", skills);
        return response;
    }

    // Updates an existing skill's name and/or category.
    public Map<String, Object> updateSkill(Integer skillId, String name, Integer categoryId) {
        if (skillId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid skill ID is required.");
        }

        if (categoryId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid category ID is required.");
        }

        if (name == null || name.trim().isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Skill name cannot be empty.");
        }

        String trimmedName = name.trim();
        if (trimmedName.length() > 100) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Skill name cannot exceed 100 characters.");
        }

        // Check duplicate name
        boolean nameExists = adminRepository.checkSkillNameExists(trimmedName, skillId);
        if (nameExists) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "A skill with this name already exists.");
        }

        adminRepository.updateSkillDetails(trimmedName, categoryId, skillId);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("message", "Skill updated successfully.");
        return response;
    }

    // Retrieves all categories with skill count metrics.
    public Map<String, Object> getCategories() {
        List<Map<String, Object>> rows = adminRepository.getCategoriesAdmin();
        List<Map<String, Object>> categories = new ArrayList<>();

        for (Map<String, Object> c : rows) {
            Map<String, Object> cat = new LinkedHashMap<>();
            cat.put("id", c.get("id"));
            cat.put("name", c.get("name"));
            cat.put("skillsCount", getNumber(c.get("skills_count")));
            cat.put("createdAt", c.get("created_at"));
            categories.add(cat);
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("categories", categories);
        return response;
    }

    // Adds a new category to the platform.
    public Map<String, Object> createCategory(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Category name cannot be empty.");
        }

        String trimmedName = name.trim();
        if (trimmedName.length() < 2 || trimmedName.length() > 100) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Category name must be between 2 and 100 characters.");
        }

        boolean exists = adminRepository.checkCategoryNameExists(trimmedName);
        if (exists) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "A category with this name already exists.");
        }

        Integer newId = adminRepository.createCategory(trimmedName);

        Map<String, Object> catObj = new LinkedHashMap<>();
        catObj.put("id", newId);
        catObj.put("name", trimmedName);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("message", "Category \"" + trimmedName + "\" created successfully!");
        response.put("category", catObj);
        return response;
    }

    // Helper: Formats a report row into structured JSON matching Node.js shape.
    private Map<String, Object> formatReportMap(Map<String, Object> r) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("id", r.get("id"));
        report.put("reason", r.get("reason"));
        report.put("details", r.get("details"));
        report.put("status", r.get("status"));
        report.put("adminNote", r.get("admin_note"));
        report.put("createdAt", r.get("created_at"));

        Map<String, Object> reporter = new LinkedHashMap<>();
        reporter.put("id", r.get("reporter_id"));
        reporter.put("name", r.get("reporter_name"));
        reporter.put("email", r.get("reporter_email"));
        reporter.put("college", r.get("reporter_college") != null ? r.get("reporter_college") : "Not specified");
        String reporterPhoto = (String) r.get("reporter_photo");
        reporter.put("photoUrl", reporterPhoto != null && !reporterPhoto.trim().isEmpty() ? reporterPhoto : "/images/default-avatar.png");
        report.put("reporter", reporter);

        Map<String, Object> reported = new LinkedHashMap<>();
        reported.put("id", r.get("reported_user_id"));
        reported.put("name", r.get("reported_name"));
        reported.put("email", r.get("reported_email"));
        reported.put("college", r.get("reported_college") != null ? r.get("reported_college") : "Not specified");
        String reportedPhoto = (String) r.get("reported_photo");
        reported.put("photoUrl", reportedPhoto != null && !reportedPhoto.trim().isEmpty() ? reportedPhoto : "/images/default-avatar.png");
        reported.put("status", r.get("reported_status"));
        reported.put("totalReportsOnUser", getNumber(r.get("total_reports_on_user")));
        report.put("reportedUser", reported);

        return report;
    }

    // Helper: Safely converts an Object to an integer number.
    private int getNumber(Object obj) {
        if (obj instanceof Number) {
            return ((Number) obj).intValue();
        }
        return 0;
    }

    // Helper: Formats timestamp/date/temporal to 'MMM d' e.g. 'Nov 2'.
    private String formatDateShort(Object dateObj) {
        if (dateObj == null) {
            return "";
        }
        if (dateObj instanceof Timestamp) {
            SimpleDateFormat sdf = new SimpleDateFormat("MMM d", Locale.ENGLISH);
            return sdf.format(new Date(((Timestamp) dateObj).getTime()));
        }
        if (dateObj instanceof Date) {
            SimpleDateFormat sdf = new SimpleDateFormat("MMM d", Locale.ENGLISH);
            return sdf.format((Date) dateObj);
        }
        if (dateObj instanceof java.time.temporal.TemporalAccessor) {
            java.time.format.DateTimeFormatter dtf = java.time.format.DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);
            return dtf.format((java.time.temporal.TemporalAccessor) dateObj);
        }
        return dateObj.toString();
    }
}
