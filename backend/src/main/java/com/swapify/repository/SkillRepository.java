package com.swapify.repository;

import com.swapify.model.Category;
import com.swapify.model.Skill;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Repository class managing raw SQL queries and prepared statements for skills and categories.
// Replicates queries/skillQueries.js and notificationQueries.js in Node.js.
@Repository
public class SkillRepository {

    private final JdbcTemplate jdbcTemplate;

    // Injects JdbcTemplate
    public SkillRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Retrieves all high-level skill categories ordered alphabetically.
    public List<Category> getAllCategories() {
        String sql = "SELECT id, name FROM categories ORDER BY name ASC";
        return this.jdbcTemplate.query(sql, (rs, rowNum) -> {
            Category cat = new Category();
            cat.setId(rs.getInt("id"));
            cat.setName(rs.getString("name"));
            return cat;
        });
    }

    // Retrieves approved master skills plus any skills suggested by the requesting student.
    public List<Skill> getAvailableSkillsForUser(int userId) {
        String sql = "SELECT s.id, s.name, s.category_id, s.is_approved, s.suggested_by, s.is_in_demand, c.name AS category_name " +
                     "FROM skills s " +
                     "JOIN categories c ON s.category_id = c.id " +
                     "WHERE s.is_approved = TRUE OR s.suggested_by = ? " +
                     "ORDER BY c.name ASC, s.name ASC";

        return this.jdbcTemplate.query(sql, (rs, rowNum) -> {
            Skill skill = new Skill();
            skill.setId(rs.getInt("id"));
            skill.setName(rs.getString("name"));
            skill.setCategoryId(rs.getInt("category_id"));
            skill.setIsApproved(rs.getBoolean("is_approved"));
            int suggestedBy = rs.getInt("suggested_by");
            skill.setSuggestedBy(rs.wasNull() ? null : suggestedBy);
            skill.setIsInDemand(rs.getBoolean("is_in_demand"));
            skill.setCategoryName(rs.getString("category_name"));
            return skill;
        }, userId);
    }

    // Searches for an existing skill by name (case-insensitive).
    public Skill findSkillByName(String name) {
        String sql = "SELECT id, name, category_id, is_approved, suggested_by FROM skills WHERE LOWER(name) = LOWER(?) LIMIT 1";
        try {
            return this.jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
                Skill skill = new Skill();
                skill.setId(rs.getInt("id"));
                skill.setName(rs.getString("name"));
                skill.setCategoryId(rs.getInt("category_id"));
                skill.setIsApproved(rs.getBoolean("is_approved"));
                int suggestedBy = rs.getInt("suggested_by");
                skill.setSuggestedBy(rs.wasNull() ? null : suggestedBy);
                return skill;
            }, name);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Inserts a new user-suggested skill (pending approval, is_approved = FALSE).
    public int createSuggestedSkill(String name, int categoryId, int userId) {
        String sql = "INSERT INTO skills (name, category_id, is_approved, suggested_by) VALUES (?, ?, FALSE, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        this.jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, name);
            ps.setInt(2, categoryId);
            ps.setInt(3, userId);
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKey();
        return key != null ? key.intValue() : 0;
    }

    // Retrieves all skills associated with a user (both 'teach' and 'learn' entries).
    public List<Map<String, Object>> getUserSkills(int userId) {
        String sql = "SELECT us.id, us.user_id, us.skill_id, us.type, us.level, us.description, us.created_at, " +
                     "s.name AS skill_name, s.is_approved, s.is_in_demand, " +
                     "c.id AS category_id, c.name AS category_name " +
                     "FROM user_skills us " +
                     "JOIN skills s ON us.skill_id = s.id " +
                     "JOIN categories c ON s.category_id = c.id " +
                     "WHERE us.user_id = ? " +
                     "ORDER BY us.created_at DESC";

        return this.jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", rs.getInt("id"));
            map.put("user_id", rs.getInt("user_id"));
            map.put("skill_id", rs.getInt("skill_id"));
            map.put("type", rs.getString("type"));
            map.put("level", rs.getString("level"));
            map.put("description", rs.getString("description"));
            map.put("created_at", rs.getTimestamp("created_at"));
            map.put("skill_name", rs.getString("skill_name"));
            map.put("is_approved", rs.getBoolean("is_approved"));
            map.put("is_in_demand", rs.getBoolean("is_in_demand"));
            map.put("category_id", rs.getInt("category_id"));
            map.put("category_name", rs.getString("category_name"));
            return map;
        }, userId);
    }

    // Retrieves top 5 most wanted skills on campus based on learner requests and open wanted posts
    public List<Map<String, Object>> getTopDemandSkills() {
        String sql = "SELECT s.id, s.name, s.category_id, c.name AS category_name, s.is_in_demand, " +
                     "( " +
                     "  (SELECT COUNT(*) FROM user_skills us WHERE us.skill_id = s.id AND us.type = 'learn') + " +
                     "  (SELECT COUNT(*) FROM wanted_posts wp WHERE wp.skill_id = s.id AND wp.status = 'open') " +
                     ") AS wanted_count " +
                     "FROM skills s " +
                     "JOIN categories c ON s.category_id = c.id " +
                     "WHERE s.is_approved = TRUE " +
                     "ORDER BY s.is_in_demand DESC, wanted_count DESC, s.name ASC " +
                     "LIMIT 5";

        return this.jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", rs.getInt("id"));
            map.put("name", rs.getString("name"));
            map.put("category_id", rs.getInt("category_id"));
            map.put("category_name", rs.getString("category_name"));
            map.put("is_in_demand", rs.getBoolean("is_in_demand"));
            map.put("wanted_count", rs.getInt("wanted_count"));
            return map;
        });
    }

    // Counts the total skills a user has of a given type ('teach' or 'learn').
    public int countUserSkillsByType(int userId, String type) {
        String sql = "SELECT COUNT(*) FROM user_skills WHERE user_id = ? AND type = ?";
        Integer count = this.jdbcTemplate.queryForObject(sql, Integer.class, userId, type);
        return count != null ? count : 0;
    }

    // Checks whether a user has already added a specific skill to a specific list.
    public boolean checkUserSkillExists(int userId, int skillId, String type) {
        String sql = "SELECT COUNT(*) FROM user_skills WHERE user_id = ? AND skill_id = ? AND type = ?";
        Integer count = this.jdbcTemplate.queryForObject(sql, Integer.class, userId, skillId, type);
        return count != null && count > 0;
    }

    // Adds a skill entry to the user's teach or learn list.
    public int addUserSkill(int userId, int skillId, String type, String level, String description) {
        String sql = "INSERT INTO user_skills (user_id, skill_id, type, level, description) VALUES (?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        this.jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, userId);
            ps.setInt(2, skillId);
            ps.setString(3, type);
            ps.setString(4, level);
            ps.setString(5, description);
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKey();
        return key != null ? key.intValue() : 0;
    }

    // Finds a user_skill entry by its ID and user ID for ownership check.
    public Map<String, Object> findUserSkillById(int skillEntryId, int userId) {
        String sql = "SELECT id, user_id, skill_id, type, level, description FROM user_skills WHERE id = ? AND user_id = ? LIMIT 1";
        try {
            return this.jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("id", rs.getInt("id"));
                map.put("user_id", rs.getInt("user_id"));
                map.put("skill_id", rs.getInt("skill_id"));
                map.put("type", rs.getString("type"));
                map.put("level", rs.getString("level"));
                map.put("description", rs.getString("description"));
                return map;
            }, skillEntryId, userId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Updates level and description for an existing skill entry.
    public void updateUserSkill(int skillEntryId, int userId, String level, String description) {
        String sql = "UPDATE user_skills SET level = ?, description = ? WHERE id = ? AND user_id = ?";
        this.jdbcTemplate.update(sql, level, description, skillEntryId, userId);
    }

    // Handles cancellation of pending swap requests when a teaching skill is removed.
    public void cancelPendingRequestsForSkill(int userId, int skillId) {
        String findSql = "SELECT sr.id, sr.sender_id, s.name AS skill_name, u.name AS receiver_name " +
                         "FROM swap_requests sr " +
                         "JOIN skills s ON sr.skill_wanted_id = s.id " +
                         "JOIN users u ON sr.receiver_id = u.id " +
                         "WHERE sr.receiver_id = ? AND sr.skill_wanted_id = ? AND sr.status = 'pending'";

        List<Map<String, Object>> pending = this.jdbcTemplate.query(findSql, (rs, rowNum) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", rs.getInt("id"));
            row.put("sender_id", rs.getInt("sender_id"));
            row.put("skill_name", rs.getString("skill_name"));
            row.put("receiver_name", rs.getString("receiver_name"));
            return row;
        }, userId, skillId);

        if (!pending.isEmpty()) {
            String cancelSql = "UPDATE swap_requests SET status = 'cancelled' WHERE receiver_id = ? AND skill_wanted_id = ? AND status = 'pending'";
            this.jdbcTemplate.update(cancelSql, userId, skillId);

            String notifSql = "INSERT INTO notifications (user_id, type, text, link) VALUES (?, ?, ?, ?)";
            for (Map<String, Object> row : pending) {
                Integer senderId = (Integer) row.get("sender_id");
                String receiverName = (String) row.get("receiver_name");
                String skillName = (String) row.get("skill_name");
                String message = "⚠️ Your swap request to " + receiverName + " for " + skillName +
                        " was cancelled because they removed this skill from their teaching list.";
                this.jdbcTemplate.update(notifSql, senderId, "request_rejected", message, "/requests?tab=sent");
            }
        }

        // Set skill_offered_id to NULL for any pending requests sent by this user
        String clearOfferedSql = "UPDATE swap_requests SET skill_offered_id = NULL WHERE sender_id = ? AND skill_offered_id = ? AND status = 'pending'";
        this.jdbcTemplate.update(clearOfferedSql, userId, skillId);
    }

    // Deletes a user skill entry.
    public void deleteUserSkill(int skillEntryId, int userId) {
        String sql = "DELETE FROM user_skills WHERE id = ? AND user_id = ?";
        this.jdbcTemplate.update(sql, skillEntryId, userId);
    }

    // Toggles the is_in_demand status of a skill (admin operation)
    public boolean toggleInDemand(int skillId) {
        String updateSql = "UPDATE skills SET is_in_demand = NOT is_in_demand WHERE id = ?";
        this.jdbcTemplate.update(updateSql, skillId);
        String query = "SELECT is_in_demand FROM skills WHERE id = ?";
        Boolean val = this.jdbcTemplate.queryForObject(query, Boolean.class, skillId);
        return val != null && val;
    }
}
