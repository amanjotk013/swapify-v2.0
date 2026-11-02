package com.swapify.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Repository class managing raw SQL queries for smart match candidate retrieval.
// Replicates queries/swapQueries.js match queries in Node.js.
@Repository
public class MatchRepository {

    private final JdbcTemplate jdbcTemplate;

    // Injects JdbcTemplate
    public MatchRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Retrieves current user's teach and learn skill IDs and names.
    public List<Map<String, Object>> getUserSkills(int userId) {
        String sql = "SELECT us.skill_id, us.type, s.name AS skill_name " +
                     "FROM user_skills us " +
                     "JOIN skills s ON us.skill_id = s.id " +
                     "WHERE us.user_id = ?";

        return this.jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("skill_id", rs.getInt("skill_id"));
            map.put("type", rs.getString("type"));
            map.put("skill_name", rs.getString("skill_name"));
            return map;
        }, userId);
    }

    // Retrieves candidate swap partners who teach at least one skill the current user wants to learn (excluding blocked peers).
    public List<Map<String, Object>> findMatchCandidates(int currentUserId) {
        String sql = "SELECT " +
                     "  u.id, u.name, u.college, u.city, u.photo_url, u.meeting_mode, u.created_at, " +
                     "  COALESCE(rating_data.avg_rating, 0) AS avg_rating, " +
                     "  COALESCE(rating_data.review_count, 0) AS review_count, " +
                     "  GROUP_CONCAT(DISTINCT CONCAT(s_teach.id, '::', s_teach.name, '::', us_teach.level) ORDER BY s_teach.name ASC SEPARATOR '||') AS teach_skills_raw, " +
                     "  GROUP_CONCAT(DISTINCT CONCAT(s_learn.id, '::', s_learn.name, '::', us_learn.level) ORDER BY s_learn.name ASC SEPARATOR '||') AS learn_skills_raw " +
                     "FROM users u " +
                     "JOIN user_skills us_teach ON u.id = us_teach.user_id AND us_teach.type = 'teach' " +
                     "JOIN skills s_teach ON us_teach.skill_id = s_teach.id " +
                     "LEFT JOIN user_skills us_learn ON u.id = us_learn.user_id AND us_learn.type = 'learn' " +
                     "LEFT JOIN skills s_learn ON us_learn.skill_id = s_learn.id " +
                     "LEFT JOIN ( " +
                     "  SELECT reviewee_id, ROUND(AVG(rating), 1) AS avg_rating, COUNT(*) AS review_count " +
                     "  FROM reviews " +
                     "  GROUP BY reviewee_id " +
                     ") rating_data ON u.id = rating_data.reviewee_id " +
                     "WHERE u.status = 'active' AND u.id != ? " +
                     "  AND us_teach.skill_id IN (SELECT skill_id FROM user_skills WHERE user_id = ? AND type = 'learn') " +
                     "  AND u.id NOT IN (SELECT blocked_id FROM blocks WHERE blocker_id = ?) " +
                     "  AND u.id NOT IN (SELECT blocker_id FROM blocks WHERE blocked_id = ?) " +
                     "GROUP BY u.id";

        return this.jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", rs.getInt("id"));
            map.put("name", rs.getString("name"));
            map.put("college", rs.getString("college"));
            map.put("city", rs.getString("city"));
            map.put("photo_url", rs.getString("photo_url"));
            map.put("meeting_mode", rs.getString("meeting_mode"));
            map.put("created_at", rs.getTimestamp("created_at"));
            map.put("avg_rating", rs.getDouble("avg_rating"));
            map.put("review_count", rs.getInt("review_count"));
            map.put("teach_skills_raw", rs.getString("teach_skills_raw"));
            map.put("learn_skills_raw", rs.getString("learn_skills_raw"));
            return map;
        }, currentUserId, currentUserId, currentUserId, currentUserId);
    }
}
