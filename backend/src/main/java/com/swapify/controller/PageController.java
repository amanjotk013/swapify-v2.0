package com.swapify.controller;

import com.swapify.model.User;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

// Controller that routes clean frontend URLs to their respective HTML templates in static/html.
// Replicates the clean frontend page routes defined in server.js.
@Controller
public class PageController {

    private final AuthHelper authHelper;

    // Constructor injection
    public PageController(AuthHelper authHelper) {
        this.authHelper = authHelper;
    }

    // Landing page
    @GetMapping("/")
    public String home() {
        return "forward:/html/index.html";
    }

    // Student dashboard
    @GetMapping("/dashboard")
    public String dashboard() {
        return "forward:/html/dashboard.html";
    }

    // Browse and search student skills directory
    @GetMapping("/browse")
    public String browse() {
        return "forward:/html/browse.html";
    }

    // Smart match recommendations
    @GetMapping("/matches")
    public String matches() {
        return "forward:/html/matches.html";
    }

    // Swap proposals management
    @GetMapping("/requests")
    public String requests() {
        return "forward:/html/requests.html";
    }

    // Active conversations list
    @GetMapping("/chats")
    public String chats() {
        return "forward:/html/chats.html";
    }

    // 1-on-1 direct chat view
    @GetMapping("/chat/{requestId}")
    public String chatRoom(@PathVariable("requestId") String requestId) {
        return "forward:/html/chat.html";
    }

    // Learning sessions & schedule view
    @GetMapping("/sessions")
    public String sessions() {
        return "forward:/html/sessions.html";
    }

    // Personal skill inventory
    @GetMapping("/skills")
    public String skills() {
        return "forward:/html/skills.html";
    }

    // Current student profile
    @GetMapping("/profile")
    public String myProfile() {
        return "forward:/html/profile.html";
    }

    // Public student profile
    @GetMapping("/profile/{id}")
    public String studentProfile(@PathVariable("id") String id) {
        return "forward:/html/profile.html";
    }

    // Edit profile settings
    @GetMapping("/edit-profile")
    public String editProfile() {
        return "forward:/html/edit-profile.html";
    }

    // Notifications activity drawer
    @GetMapping("/notifications")
    public String notifications() {
        return "forward:/html/notifications.html";
    }

    // Community trust & safety guidelines
    @GetMapping({"/safety", "/safety-tips"})
    public String safety() {
        return "forward:/html/safety.html";
    }

    // Blocked accounts management
    @GetMapping("/blocked-users")
    public String blockedUsers() {
        return "forward:/html/blocked-users.html";
    }

    // Registration page
    @GetMapping("/signup")
    public String signup() {
        return "forward:/html/signup.html";
    }

    // Login page
    @GetMapping("/login")
    public String login() {
        return "forward:/html/login.html";
    }

    // Admin dashboard - protected by requireAdminPage check
    @GetMapping({"/admin", "/admin/dashboard"})
    public String adminDashboard(HttpServletRequest request, HttpServletResponse response) {
        return checkAdminPage(request, response, "/html/admin-dashboard.html");
    }

    // Admin user directory - protected by requireAdminPage check
    @GetMapping("/admin/users")
    public String adminUsers(HttpServletRequest request, HttpServletResponse response) {
        return checkAdminPage(request, response, "/html/admin-users.html");
    }

    // Admin safety reports - protected by requireAdminPage check
    @GetMapping("/admin/reports")
    public String adminReports(HttpServletRequest request, HttpServletResponse response) {
        return checkAdminPage(request, response, "/html/admin-reports.html");
    }

    // Admin skill catalog governance - protected by requireAdminPage check
    @GetMapping("/admin/skills")
    public String adminSkills(HttpServletRequest request, HttpServletResponse response) {
        return checkAdminPage(request, response, "/html/admin-skills.html");
    }

    // Access restricted (403 Forbidden) page
    @GetMapping("/403")
    public String accessRestricted(HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        return "forward:/html/403.html";
    }

    // Helper: Validates admin privileges for HTML pages; returns 403 Access Denied if unauthorized.
    // Matches requireAdminPage middleware in Node.js.
    private String checkAdminPage(HttpServletRequest request, HttpServletResponse response, String targetHtml) {
        try {
            authHelper.requireAdmin(request, response);
            return "forward:" + targetHtml;
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return "forward:/html/403.html";
        }
    }
}
