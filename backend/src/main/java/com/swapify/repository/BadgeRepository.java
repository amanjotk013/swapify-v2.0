package com.swapify.repository;

import com.swapify.model.Badge;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Repository class managing raw SQL queries for achievements, badges, user levels, and leaderboard ranking.
@Repository
public class BadgeRepository {

    private final JdbcTemplate jdbcTemplate;

    public BadgeRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<Badge> badgeRowMapper = (rs, rowNum) -> {
        Badge badge = new Badge();
        badge.setId(rs.getInt("id"));
        badge.setCode(rs.getString("code"));
        badge.setName(rs.getString("name"));
        badge.setDescription(rs.getString("description"));
        return badge;
    };

    // Retrieves all platform badges defined in system
    public List<Badge> getAllBadges() {
        String sql = "SELECT id, code, name, description FROM badges ORDER BY id ASC";
        return jdbcTemplate.query(sql, badgeRowMapper);
    }

    // Retrieves all badges earned by a user
    public List<Badge> getUserBadges(int userId) {
        String sql = "SELECT b.id, b.code, b.name, b.description, ub.earned_at " +
                     "FROM badges b " +
                     "JOIN user_badges ub ON b.id = ub.badge_id " +
                     "WHERE ub.user_id = ? " +
                     "ORDER BY ub.earned_at ASC";

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Badge badge = new Badge();
            badge.setId(rs.getInt("id"));
            badge.setCode(rs.getString("code"));
            badge.setName(rs.getString("name"));
            badge.setDescription(rs.getString("description"));
            badge.setIsEarned(true);
            badge.setEarnedAt(rs.getTimestamp("earned_at"));
            return badge;
        }, userId);
    }

    // Checks whether user already has a specific badge
    public boolean hasBadge(int userId, String badgeCode) {
        String sql = "SELECT COUNT(*) FROM user_badges ub JOIN badges b ON ub.badge_id = b.id WHERE ub.user_id = ? AND b.code = ?";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId, badgeCode);
        return count != null && count > 0;
    }

    // Idempotently awards a badge to a user (unique constraint ignores duplicates)
    public boolean awardBadge(int userId, int badgeId) {
        String sql = "INSERT IGNORE INTO user_badges (user_id, badge_id, earned_at) VALUES (?, ?, NOW())";
        int affected = jdbcTemplate.update(sql, userId, badgeId);
        return affected > 0;
    }

    // Finds a badge by code
    public Badge findBadgeByCode(String code) {
        String sql = "SELECT id, code, name, description FROM badges WHERE code = ? LIMIT 1";
        List<Badge> list = jdbcTemplate.query(sql, badgeRowMapper, code);
        return list.isEmpty() ? null : list.get(0);
    }

    // Counts confirmed completed sessions where user acted as teacher
    public int countConfirmedSessionsTaught(int userId) {
        String sql = "SELECT COUNT(DISTINCT s.id) " +
                     "FROM sessions s " +
                     "JOIN swap_requests r ON s.request_id = r.id " +
                     "WHERE s.status = 'completed' " +
                     "  AND ( " +
                     "    (r.skill_offered_id IS NOT NULL AND (r.sender_id = ? OR r.receiver_id = ?)) " +
                     "    OR (r.skill_offered_id IS NULL AND ( " +
                     "        (r.receiver_id = ? AND EXISTS (SELECT 1 FROM user_skills WHERE user_id = r.receiver_id AND skill_id = r.skill_wanted_id AND type = 'teach')) " +
                     "        OR " +
                     "        (r.sender_id = ? AND EXISTS (SELECT 1 FROM user_skills WHERE user_id = r.sender_id AND skill_id = r.skill_wanted_id AND type = 'teach')) " +
                     "    )) " +
                     "  )";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId, userId, userId, userId);
        return count != null ? count : 0;
    }

    // Counts total completed sessions (as learner or teacher)
    public int countCompletedSessions(int userId) {
        String sql = "SELECT COUNT(DISTINCT s.id) " +
                     "FROM sessions s " +
                     "JOIN swap_requests r ON s.request_id = r.id " +
                     "WHERE s.status = 'completed' AND (r.sender_id = ? OR r.receiver_id = ?)";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId, userId);
        return count != null ? count : 0;
    }

    // Counts cancellations caused by user
    public int countUserCancellations(int userId) {
        String sql = "SELECT COUNT(DISTINCT s.id) " +
                     "FROM sessions s " +
                     "WHERE s.status = 'cancelled' AND s.creator_id = ?";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId);
        return count != null ? count : 0;
    }

    // Counts 5-star reviews received by user
    public int countFiveStarReviews(int userId) {
        String sql = "SELECT COUNT(*) FROM reviews WHERE reviewee_id = ? AND rating = 5";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId);
        return count != null ? count : 0;
    }

    // Counts distinct skills taught by user in completed sessions
    public int countDistinctSkillsTaught(int userId) {
        String sql = "SELECT COUNT(DISTINCT skill_id) FROM ( " +
                     "  SELECT r.skill_wanted_id AS skill_id " +
                     "  FROM sessions s " +
                     "  JOIN swap_requests r ON s.request_id = r.id " +
                     "  WHERE s.status = 'completed' " +
                     "    AND ( " +
                     "      (r.receiver_id = ? AND EXISTS (SELECT 1 FROM user_skills WHERE user_id = r.receiver_id AND skill_id = r.skill_wanted_id AND type = 'teach')) " +
                     "      OR " +
                     "      (r.sender_id = ? AND EXISTS (SELECT 1 FROM user_skills WHERE user_id = r.sender_id AND skill_id = r.skill_wanted_id AND type = 'teach')) " +
                     "    ) " +
                     "  UNION " +
                     "  SELECT r.skill_offered_id AS skill_id " +
                     "  FROM sessions s " +
                     "  JOIN swap_requests r ON s.request_id = r.id " +
                     "  WHERE s.status = 'completed' AND r.skill_offered_id IS NOT NULL AND r.sender_id = ? " +
                     ") t WHERE skill_id IS NOT NULL";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId, userId, userId);
        return count != null ? count : 0;
    }

    // Counts completed sessions where user taught an in-demand skill
    public int countInDemandSessionsTaught(int userId) {
        String sql = "SELECT COUNT(DISTINCT s.id) " +
                     "FROM sessions s " +
                     "JOIN swap_requests r ON s.request_id = r.id " +
                     "JOIN skills sk ON (r.skill_wanted_id = sk.id OR r.skill_offered_id = sk.id) " +
                     "WHERE s.status = 'completed' " +
                     "  AND sk.is_in_demand = TRUE " +
                     "  AND ( " +
                     "    (r.skill_offered_id = sk.id AND r.sender_id = ?) " +
                     "    OR (r.skill_wanted_id = sk.id AND ( " +
                     "        (r.receiver_id = ? AND EXISTS (SELECT 1 FROM user_skills WHERE user_id = r.receiver_id AND skill_id = sk.id AND type = 'teach')) " +
                     "        OR " +
                     "        (r.sender_id = ? AND EXISTS (SELECT 1 FROM user_skills WHERE user_id = r.sender_id AND skill_id = sk.id AND type = 'teach')) " +
                     "    )) " +
                     "  )";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId, userId, userId);
        return count != null ? count : 0;
    }

    // Checks if user was one of the first 100 distinct students to complete a swap on Swapify
    public boolean isEarlyBird(int userId) {
        String sql = "SELECT COUNT(*) FROM ( " +
                     "  SELECT DISTINCT participant_id FROM ( " +
                     "    SELECT r.sender_id AS participant_id, s.created_at " +
                     "    FROM sessions s " +
                     "    JOIN swap_requests r ON s.request_id = r.id " +
                     "    WHERE s.status = 'completed' " +
                     "    UNION " +
                     "    SELECT r.receiver_id AS participant_id, s.created_at " +
                     "    FROM sessions s " +
                     "    JOIN swap_requests r ON s.request_id = r.id " +
                     "    WHERE s.status = 'completed' " +
                     "    ORDER BY created_at ASC " +
                     "    LIMIT 100 " +
                     "  ) early_pool " +
                     "  WHERE participant_id = ? " +
                     ") m";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId);
        return count != null && count > 0;
    }

    // Retrieves top 20 teachers of the current calendar month ordered by confirmed sessions taught
    // Tie-break: average rating, then earliest signup date. Never shows credits.
    public List<Map<String, Object>> getMonthlyTopTeachers(int limit) {
        String sql = "SELECT u.id, u.name, u.college, u.city, u.photo_url, u.created_at, " +
                     "       COUNT(DISTINCT s.id) AS sessions_taught_month, " +
                     "       COALESCE((SELECT ROUND(AVG(rating), 1) FROM reviews WHERE reviewee_id = u.id), 0) AS avg_rating, " +
                     "       COALESCE((SELECT COUNT(*) FROM reviews WHERE reviewee_id = u.id), 0) AS review_count, " +
                     "       (SELECT COUNT(*) FROM user_badges WHERE user_id = u.id) AS badges_count " +
                     "FROM users u " +
                     "JOIN swap_requests r ON (r.sender_id = u.id OR r.receiver_id = u.id) " +
                     "JOIN sessions s ON s.request_id = r.id " +
                     "WHERE s.status = 'completed' " +
                     "  AND MONTH(s.created_at) = MONTH(CURRENT_DATE()) " +
                     "  AND YEAR(s.created_at) = YEAR(CURRENT_DATE()) " +
                     "  AND ( " +
                     "    (r.skill_offered_id IS NOT NULL) " +
                     "    OR (r.receiver_id = u.id AND EXISTS (SELECT 1 FROM user_skills WHERE user_id = u.id AND skill_id = r.skill_wanted_id AND type = 'teach')) " +
                     "    OR (r.sender_id = u.id AND EXISTS (SELECT 1 FROM user_skills WHERE user_id = u.id AND skill_id = r.skill_wanted_id AND type = 'teach')) " +
                     "  ) " +
                     "  AND u.status = 'active' " +
                     "GROUP BY u.id, u.name, u.college, u.city, u.photo_url, u.created_at " +
                     "ORDER BY sessions_taught_month DESC, avg_rating DESC, u.created_at ASC " +
                     "LIMIT ?";

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", rs.getInt("id"));
            map.put("name", rs.getString("name"));
            map.put("college", rs.getString("college"));
            map.put("city", rs.getString("city"));
            map.put("photo_url", rs.getString("photo_url"));
            map.put("sessions_taught_month", rs.getInt("sessions_taught_month"));
            map.put("avg_rating", rs.getDouble("avg_rating"));
            map.put("review_count", rs.getInt("review_count"));
            map.put("badges_count", rs.getInt("badges_count"));
            map.put("created_at", rs.getTimestamp("created_at"));
            return map;
        }, limit);
    }
}
