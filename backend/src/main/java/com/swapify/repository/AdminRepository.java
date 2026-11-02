package com.swapify.repository;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Repository class handling database queries for administrator operations.
// Replicates queries found in queries/adminQueries.js.
@Repository
public class AdminRepository {

    private final JdbcTemplate jdbcTemplate;

    // Constructor injection for Spring JdbcTemplate
    public AdminRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Retrieves dashboard metrics: total users, new users this week, swap requests, completed sessions, open reports, pending skills.
    public Map<String, Object> getDashboardStats() {
        String sql = "SELECT " +
                     "  (SELECT COUNT(*) FROM users WHERE role = 'user') AS total_users, " +
                     "  (SELECT COUNT(*) FROM users WHERE role = 'user' AND created_at >= DATE_SUB(NOW(), INTERVAL 7 DAY)) AS new_users_this_week, " +
                     "  (SELECT COUNT(*) FROM swap_requests) AS total_swap_requests, " +
                     "  (SELECT COUNT(*) FROM sessions WHERE status = 'completed') AS completed_sessions, " +
                     "  (SELECT COUNT(*) FROM reports WHERE status IN ('pending', 'reviewed')) AS open_reports, " +
                     "  (SELECT COUNT(*) FROM skills WHERE is_approved = FALSE) AS pending_skills";

        try {
            return jdbcTemplate.queryForMap(sql);
        } catch (EmptyResultDataAccessException e) {
            Map<String, Object> fallback = new HashMap<>();
            fallback.put("total_users", 0);
            fallback.put("new_users_this_week", 0);
            fallback.put("total_swap_requests", 0);
            fallback.put("completed_sessions", 0);
            fallback.put("open_reports", 0);
            fallback.put("pending_skills", 0);
            return fallback;
        }
    }

    // Counts total users matching search and status filters.
    public int countAdminUsers(String search, String status) {
        String sql = "SELECT COUNT(*) AS total " +
                     "FROM users u " +
                     "WHERE u.role = 'user' " +
                     "  AND (? = '' OR u.name LIKE ? OR u.email LIKE ? OR u.college LIKE ? OR u.city LIKE ?) " +
                     "  AND (? = 'all' OR u.status = ?)";

        String pattern = "%" + search + "%";
        Integer total = jdbcTemplate.queryForObject(sql, Integer.class,
                search, pattern, pattern, pattern, pattern,
                status, status);

        return total != null ? total : 0;
    }

    // Searches and lists student users with pagination, activity metrics, and filters.
    public List<Map<String, Object>> searchAdminUsers(String search, String status, int limit, int offset) {
        String sql = "SELECT " +
                     "  u.id, u.name, u.email, u.role, u.college, u.city, u.status, u.photo_url, u.created_at, " +
                     "  (SELECT COUNT(*) FROM user_skills WHERE user_id = u.id AND type = 'teach') AS teach_skills_count, " +
                     "  (SELECT COUNT(*) FROM user_skills WHERE user_id = u.id AND type = 'learn') AS learn_skills_count, " +
                     "  (SELECT COUNT(*) FROM swap_requests WHERE sender_id = u.id OR receiver_id = u.id) AS swaps_count, " +
                     "  (SELECT COUNT(*) FROM reports WHERE reported_user_id = u.id) AS reports_against_count " +
                     "FROM users u " +
                     "WHERE u.role = 'user' " +
                     "  AND (? = '' OR u.name LIKE ? OR u.email LIKE ? OR u.college LIKE ? OR u.city LIKE ?) " +
                     "  AND (? = 'all' OR u.status = ?) " +
                     "ORDER BY u.created_at DESC " +
                     "LIMIT ? OFFSET ?";

        String pattern = "%" + search + "%";
        return jdbcTemplate.queryForList(sql,
                search, pattern, pattern, pattern, pattern,
                status, status,
                limit, offset);
    }

    // Retrieves basic profile and activity summary for an individual student user.
    public Map<String, Object> getAdminUserBasic(int userId) {
        String sql = "SELECT " +
                     "  u.id, u.name, u.email, u.role, u.college, u.city, u.bio, u.availability, " +
                     "  u.meeting_mode, u.status, u.photo_url, u.created_at, " +
                     "  (SELECT COUNT(*) FROM swap_requests WHERE sender_id = u.id OR receiver_id = u.id) AS swaps_count, " +
                     "  (SELECT COUNT(*) FROM sessions s JOIN swap_requests sr ON s.request_id = sr.id WHERE (sr.sender_id = u.id OR sr.receiver_id = u.id) AND s.status = 'completed') AS completed_sessions_count, " +
                     "  (SELECT ROUND(AVG(rating), 1) FROM reviews WHERE reviewee_id = u.id) AS avg_rating, " +
                     "  (SELECT COUNT(*) FROM reviews WHERE reviewee_id = u.id) AS reviews_count " +
                     "FROM users u " +
                     "WHERE u.id = ? " +
                     "LIMIT 1";

        try {
            return jdbcTemplate.queryForMap(sql, userId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Retrieves all teaching skills for an individual user.
    public List<Map<String, Object>> getAdminUserTeachSkills(int userId) {
        String sql = "SELECT s.id, s.name, us.level, us.description " +
                     "FROM user_skills us " +
                     "JOIN skills s ON us.skill_id = s.id " +
                     "WHERE us.user_id = ? AND us.type = 'teach' " +
                     "ORDER BY s.name ASC";

        return jdbcTemplate.queryForList(sql, userId);
    }

    // Retrieves all learning skills for an individual user.
    public List<Map<String, Object>> getAdminUserLearnSkills(int userId) {
        String sql = "SELECT s.id, s.name, us.level, us.description " +
                     "FROM user_skills us " +
                     "JOIN skills s ON us.skill_id = s.id " +
                     "WHERE us.user_id = ? AND us.type = 'learn' " +
                     "ORDER BY s.name ASC";

        return jdbcTemplate.queryForList(sql, userId);
    }

    // Retrieves all reports filed against an individual user.
    public List<Map<String, Object>> getAdminUserReports(int userId) {
        String sql = "SELECT " +
                     "  r.id, r.reason, r.details, r.status, r.admin_note, r.created_at, " +
                     "  reporter.name AS reporter_name, reporter.email AS reporter_email " +
                     "FROM reports r " +
                     "JOIN users reporter ON r.reporter_id = reporter.id " +
                     "WHERE r.reported_user_id = ? " +
                     "ORDER BY r.created_at DESC";

        return jdbcTemplate.queryForList(sql, userId);
    }

    // Updates a user's account status (e.g. 'active', 'suspended').
    public int updateUserStatus(String status, int userId) {
        String sql = "UPDATE users SET status = ? WHERE id = ?";
        return jdbcTemplate.update(sql, status, userId);
    }

    // Identifies all active scheduled or confirmed sessions involving a student.
    public List<Map<String, Object>> findActiveSessionsForSuspendedUser(int userId) {
        String sql = "SELECT " +
                     "  s.id, s.scheduled_at, s.mode, s.location_or_link, " +
                     "  sr.id AS request_id, " +
                     "  CASE WHEN sr.sender_id = ? THEN sr.receiver_id ELSE sr.sender_id END AS partner_id, " +
                     "  CASE WHEN sr.sender_id = ? THEN receiver.name ELSE sender.name END AS partner_name " +
                     "FROM sessions s " +
                     "JOIN swap_requests sr ON s.request_id = sr.id " +
                     "JOIN users sender ON sr.sender_id = sender.id " +
                     "JOIN users receiver ON sr.receiver_id = receiver.id " +
                     "WHERE (sr.sender_id = ? OR sr.receiver_id = ?) " +
                     "  AND s.status IN ('scheduled', 'confirmed')";

        return jdbcTemplate.queryForList(sql, userId, userId, userId, userId);
    }

    // Cancels all active scheduled/confirmed sessions and revokes video room tokens for a user.
    public int cancelActiveSessionsForUser(int userId) {
        String sql = "UPDATE sessions s " +
                     "JOIN swap_requests sr ON s.request_id = sr.id " +
                     "SET s.status = 'cancelled', s.video_room_token = NULL " +
                     "WHERE (sr.sender_id = ? OR sr.receiver_id = ?) " +
                     "  AND s.status IN ('scheduled', 'confirmed')";

        return jdbcTemplate.update(sql, userId, userId);
    }

    // Cancels pending swap requests involving a user.
    public int cancelPendingRequestsForUser(int userId) {
        String sql = "UPDATE swap_requests " +
                     "SET status = 'cancelled' " +
                     "WHERE (sender_id = ? OR receiver_id = ?) " +
                     "  AND status = 'pending'";

        return jdbcTemplate.update(sql, userId, userId);
    }

    // Permanently deletes a non-admin user by ID.
    public int deleteUserById(int userId) {
        String sql = "DELETE FROM users WHERE id = ? AND role != 'admin'";
        return jdbcTemplate.update(sql, userId);
    }

    // Retrieves all platform safety reports matching a status filter ('open', 'closed', 'all').
    public List<Map<String, Object>> getAdminReports(String filter) {
        String sql = "SELECT " +
                     "  r.id, r.reason, r.details, r.status, r.admin_note, r.created_at, " +
                     "  reporter.id AS reporter_id, reporter.name AS reporter_name, reporter.email AS reporter_email, reporter.college AS reporter_college, reporter.photo_url AS reporter_photo, " +
                     "  reported.id AS reported_user_id, reported.name AS reported_name, reported.email AS reported_email, reported.college AS reported_college, reported.photo_url AS reported_photo, reported.status AS reported_status, " +
                     "  (SELECT COUNT(*) FROM reports WHERE reported_user_id = reported.id) AS total_reports_on_user " +
                     "FROM reports r " +
                     "JOIN users reporter ON r.reporter_id = reporter.id " +
                     "JOIN users reported ON r.reported_user_id = reported.id " +
                     "WHERE (? = 'all' OR (? = 'open' AND r.status IN ('pending', 'reviewed')) OR (? = 'closed' AND r.status IN ('resolved', 'dismissed'))) " +
                     "ORDER BY r.created_at DESC";

        return jdbcTemplate.queryForList(sql, filter, filter, filter);
    }

    // Retrieves complete details for a single moderation report.
    public Map<String, Object> getAdminReportById(int reportId) {
        String sql = "SELECT " +
                     "  r.id, r.reason, r.details, r.status, r.admin_note, r.created_at, " +
                     "  reporter.id AS reporter_id, reporter.name AS reporter_name, reporter.email AS reporter_email, reporter.college AS reporter_college, reporter.photo_url AS reporter_photo, " +
                     "  reported.id AS reported_user_id, reported.name AS reported_name, reported.email AS reported_email, reported.college AS reported_college, reported.photo_url AS reported_photo, reported.status AS reported_status, " +
                     "  (SELECT COUNT(*) FROM reports WHERE reported_user_id = reported.id) AS total_reports_on_user " +
                     "FROM reports r " +
                     "JOIN users reporter ON r.reporter_id = reporter.id " +
                     "JOIN users reported ON r.reported_user_id = reported.id " +
                     "WHERE r.id = ? " +
                     "LIMIT 1";

        try {
            return jdbcTemplate.queryForMap(sql, reportId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Updates a report's moderation status and administrative notes.
    public int updateReportAction(String status, String adminNote, int reportId) {
        String sql = "UPDATE reports SET status = ?, admin_note = ? WHERE id = ?";
        return jdbcTemplate.update(sql, status, adminNote, reportId);
    }

    // Retrieves all user-suggested skills awaiting administrator approval.
    public List<Map<String, Object>> getPendingSkills() {
        String sql = "SELECT " +
                     "  s.id, s.name, s.category_id, s.created_at, " +
                     "  c.name AS category_name, " +
                     "  u.id AS suggester_id, u.name AS suggester_name, u.email AS suggester_email " +
                     "FROM skills s " +
                     "JOIN categories c ON s.category_id = c.id " +
                     "LEFT JOIN users u ON s.suggested_by = u.id " +
                     "WHERE s.is_approved = FALSE " +
                     "ORDER BY s.created_at DESC";

        return jdbcTemplate.queryForList(sql);
    }

    // Approves a suggested skill, making it official across Swapify.
    public int approveSkill(int skillId) {
        String sql = "UPDATE skills SET is_approved = TRUE WHERE id = ?";
        return jdbcTemplate.update(sql, skillId);
    }

    // Rejects and permanently removes an unapproved skill.
    public int rejectSkill(int skillId) {
        String sql = "DELETE FROM skills WHERE id = ? AND is_approved = FALSE";
        return jdbcTemplate.update(sql, skillId);
    }

    // Retrieves basic skill record by ID to check approval state and suggester.
    public Map<String, Object> getSkillById(int skillId) {
        String sql = "SELECT s.id, s.name, s.category_id, s.is_approved, s.suggested_by " +
                     "FROM skills s " +
                     "WHERE s.id = ? " +
                     "LIMIT 1";

        try {
            return jdbcTemplate.queryForMap(sql, skillId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Retrieves all skills across the platform for curriculum administration.
    public List<Map<String, Object>> getAllSkillsAdmin() {
        String sql = "SELECT " +
                     "  s.id, s.name, s.category_id, s.is_approved, s.created_at, " +
                     "  c.name AS category_name, " +
                     "  (SELECT COUNT(*) FROM user_skills WHERE skill_id = s.id) AS usage_count " +
                     "FROM skills s " +
                     "JOIN categories c ON s.category_id = c.id " +
                     "ORDER BY s.is_approved ASC, s.name ASC";

        return jdbcTemplate.queryForList(sql);
    }

    // Updates a skill's name and category assignment.
    public int updateSkillDetails(String name, int categoryId, int skillId) {
        String sql = "UPDATE skills SET name = ?, category_id = ? WHERE id = ?";
        return jdbcTemplate.update(sql, name, categoryId, skillId);
    }

    // Checks whether another skill already has the same name (case-insensitive).
    public boolean checkSkillNameExists(String name, int skillId) {
        String sql = "SELECT COUNT(*) FROM skills WHERE LOWER(name) = LOWER(?) AND id != ?";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, name, skillId);
        return count != null && count > 0;
    }

    // Retrieves all categories along with count of assigned skills.
    public List<Map<String, Object>> getCategoriesAdmin() {
        String sql = "SELECT " +
                     "  c.id, c.name, c.created_at, " +
                     "  COUNT(s.id) AS skills_count " +
                     "FROM categories c " +
                     "LEFT JOIN skills s ON c.id = s.category_id " +
                     "GROUP BY c.id " +
                     "ORDER BY c.name ASC";

        return jdbcTemplate.queryForList(sql);
    }

    // Inserts a new skill category and returns generated ID.
    public Integer createCategory(String name) {
        String sql = "INSERT INTO categories (name) VALUES (?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, name);
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKey();
        return key != null ? key.intValue() : null;
    }

    // Checks whether a category already exists with the given name (case-insensitive).
    public boolean checkCategoryNameExists(String name) {
        String sql = "SELECT COUNT(*) FROM categories WHERE LOWER(name) = LOWER(?)";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, name);
        return count != null && count > 0;
    }
}
