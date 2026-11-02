package com.swapify.repository;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Repository class managing raw SQL queries and prepared statements for swap requests and mutual blocks.
// Replicates queries/swapQueries.js in Node.js.
@Repository
public class SwapRepository {

    private final JdbcTemplate jdbcTemplate;

    // Injects JdbcTemplate
    public SwapRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Checks whether either student has blocked the other.
    public boolean checkMutualBlock(int user1Id, int user2Id) {
        String sql = "SELECT COUNT(*) FROM blocks " +
                     "WHERE (blocker_id = ? AND blocked_id = ?) OR (blocker_id = ? AND blocked_id = ?)";
        Integer count = this.jdbcTemplate.queryForObject(sql, Integer.class, user1Id, user2Id, user2Id, user1Id);
        return count != null && count > 0;
    }

    // Verifies whether a student actually teaches the specified skill.
    public boolean verifyUserTeachesSkill(int userId, int skillId) {
        String sql = "SELECT COUNT(*) FROM user_skills WHERE user_id = ? AND skill_id = ? AND type = 'teach'";
        Integer count = this.jdbcTemplate.queryForObject(sql, Integer.class, userId, skillId);
        return count != null && count > 0;
    }

    // Counts active pending requests sent by a student (max 10 limit).
    public int countPendingSentRequests(int senderId) {
        String sql = "SELECT COUNT(*) FROM swap_requests WHERE sender_id = ? AND status = 'pending'";
        Integer count = this.jdbcTemplate.queryForObject(sql, Integer.class, senderId);
        return count != null ? count : 0;
    }

    // Checks for a reciprocal pending request sent by the receiver to the sender.
    public Map<String, Object> checkInboundPendingRequest(int receiverId, int senderId) {
        String sql = "SELECT id, sender_id, receiver_id, skill_wanted_id, skill_offered_id, status " +
                     "FROM swap_requests WHERE sender_id = ? AND receiver_id = ? AND status = 'pending' LIMIT 1";
        try {
            return this.jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("id", rs.getInt("id"));
                map.put("sender_id", rs.getInt("sender_id"));
                map.put("receiver_id", rs.getInt("receiver_id"));
                map.put("skill_wanted_id", rs.getInt("skill_wanted_id"));
                map.put("skill_offered_id", rs.getObject("skill_offered_id"));
                map.put("status", rs.getString("status"));
                return map;
            }, receiverId, senderId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Checks whether a duplicate pending request for the same skill already exists.
    public boolean checkDuplicatePendingRequest(int senderId, int receiverId, int skillWantedId) {
        String sql = "SELECT COUNT(*) FROM swap_requests " +
                     "WHERE sender_id = ? AND receiver_id = ? AND skill_wanted_id = ? AND status = 'pending'";
        Integer count = this.jdbcTemplate.queryForObject(sql, Integer.class, senderId, receiverId, skillWantedId);
        return count != null && count > 0;
    }

    // Inserts a new swap proposal record.
    public int createSwapRequest(int senderId, int receiverId, int skillWantedId, Integer skillOfferedId, String message, String meetingMode) {
        String sql = "INSERT INTO swap_requests (sender_id, receiver_id, skill_wanted_id, skill_offered_id, message, meeting_mode, status) " +
                     "VALUES (?, ?, ?, ?, ?, ?, 'pending')";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        this.jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, senderId);
            ps.setInt(2, receiverId);
            ps.setInt(3, skillWantedId);
            if (skillOfferedId != null) {
                ps.setInt(4, skillOfferedId);
            } else {
                ps.setNull(4, java.sql.Types.INTEGER);
            }
            ps.setString(5, message);
            ps.setString(6, meetingMode);
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKey();
        return key != null ? key.intValue() : 0;
    }

    // Retrieves a single swap request with partner and skill names by its ID.
    public Map<String, Object> findSwapRequestById(int requestId) {
        String sql = "SELECT " +
                     "  sr.id, sr.sender_id, sr.receiver_id, sr.skill_wanted_id, sr.skill_offered_id, " +
                     "  sr.message, sr.meeting_mode, sr.status, sr.created_at, sr.updated_at, " +
                     "  u_sender.name AS sender_name, u_sender.photo_url AS sender_photo, " +
                     "  u_receiver.name AS receiver_name, u_receiver.photo_url AS receiver_photo, " +
                     "  s_wanted.name AS skill_wanted_name, " +
                     "  s_offered.name AS skill_offered_name " +
                     "FROM swap_requests sr " +
                     "JOIN users u_sender ON sr.sender_id = u_sender.id " +
                     "JOIN users u_receiver ON sr.receiver_id = u_receiver.id " +
                     "JOIN skills s_wanted ON sr.skill_wanted_id = s_wanted.id " +
                     "LEFT JOIN skills s_offered ON sr.skill_offered_id = s_offered.id " +
                     "WHERE sr.id = ? " +
                     "LIMIT 1";

        try {
            return this.jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", rs.getInt("id"));
                row.put("sender_id", rs.getInt("sender_id"));
                row.put("receiver_id", rs.getInt("receiver_id"));
                row.put("skill_wanted_id", rs.getInt("skill_wanted_id"));
                row.put("skill_offered_id", rs.getObject("skill_offered_id"));
                row.put("message", rs.getString("message"));
                row.put("meeting_mode", rs.getString("meeting_mode"));
                row.put("status", rs.getString("status"));
                row.put("created_at", rs.getTimestamp("created_at"));
                row.put("updated_at", rs.getTimestamp("updated_at"));
                row.put("sender_name", rs.getString("sender_name"));
                row.put("sender_photo", rs.getString("sender_photo"));
                row.put("receiver_name", rs.getString("receiver_name"));
                row.put("receiver_photo", rs.getString("receiver_photo"));
                row.put("skill_wanted_name", rs.getString("skill_wanted_name"));
                row.put("skill_offered_name", rs.getString("skill_offered_name"));
                return row;
            }, requestId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Updates the status of a swap request ('accepted', 'rejected', 'cancelled').
    public void updateSwapRequestStatus(int requestId, String status) {
        String sql = "UPDATE swap_requests SET status = ? WHERE id = ?";
        this.jdbcTemplate.update(sql, status, requestId);
    }

    // Inserts an in-app notification.
    public void createNotification(int userId, String type, String text, String link) {
        String sql = "INSERT INTO notifications (user_id, type, text, link) VALUES (?, ?, ?, ?)";
        this.jdbcTemplate.update(sql, userId, type, text, link);
    }

    // Retrieves all received swap requests for a student (excluding blocked peers).
    public List<Map<String, Object>> getReceivedRequests(int userId) {
        String sql = "SELECT " +
                     "  sr.id, sr.sender_id, sr.receiver_id, sr.skill_wanted_id, sr.skill_offered_id, " +
                     "  sr.message, sr.meeting_mode, sr.status, sr.created_at, sr.updated_at, " +
                     "  u.name AS sender_name, u.college AS sender_college, u.city AS sender_city, u.photo_url AS sender_photo, " +
                     "  s_wanted.name AS skill_wanted_name, " +
                     "  s_offered.name AS skill_offered_name " +
                     "FROM swap_requests sr " +
                     "JOIN users u ON sr.sender_id = u.id " +
                     "JOIN skills s_wanted ON sr.skill_wanted_id = s_wanted.id " +
                     "LEFT JOIN skills s_offered ON sr.skill_offered_id = s_offered.id " +
                     "WHERE sr.receiver_id = ? " +
                     "  AND u.id NOT IN (SELECT blocked_id FROM blocks WHERE blocker_id = ?) " +
                     "  AND u.id NOT IN (SELECT blocker_id FROM blocks WHERE blocked_id = ?) " +
                     "ORDER BY sr.created_at DESC";

        return this.jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", rs.getInt("id"));
            row.put("sender_id", rs.getInt("sender_id"));
            row.put("receiver_id", rs.getInt("receiver_id"));
            row.put("skill_wanted_id", rs.getInt("skill_wanted_id"));
            row.put("skill_offered_id", rs.getObject("skill_offered_id"));
            row.put("message", rs.getString("message"));
            row.put("meeting_mode", rs.getString("meeting_mode"));
            row.put("status", rs.getString("status"));
            row.put("created_at", rs.getTimestamp("created_at"));
            row.put("updated_at", rs.getTimestamp("updated_at"));
            row.put("sender_name", rs.getString("sender_name"));
            row.put("sender_college", rs.getString("sender_college"));
            row.put("sender_city", rs.getString("sender_city"));
            row.put("sender_photo", rs.getString("sender_photo"));
            row.put("skill_wanted_name", rs.getString("skill_wanted_name"));
            row.put("skill_offered_name", rs.getString("skill_offered_name"));
            return row;
        }, userId, userId, userId);
    }

    // Retrieves all sent swap requests for a student (excluding blocked peers).
    public List<Map<String, Object>> getSentRequests(int userId) {
        String sql = "SELECT " +
                     "  sr.id, sr.sender_id, sr.receiver_id, sr.skill_wanted_id, sr.skill_offered_id, " +
                     "  sr.message, sr.meeting_mode, sr.status, sr.created_at, sr.updated_at, " +
                     "  u.name AS receiver_name, u.college AS receiver_college, u.city AS receiver_city, u.photo_url AS receiver_photo, " +
                     "  s_wanted.name AS skill_wanted_name, " +
                     "  s_offered.name AS skill_offered_name " +
                     "FROM swap_requests sr " +
                     "JOIN users u ON sr.receiver_id = u.id " +
                     "JOIN skills s_wanted ON sr.skill_wanted_id = s_wanted.id " +
                     "LEFT JOIN skills s_offered ON sr.skill_offered_id = s_offered.id " +
                     "WHERE sr.sender_id = ? " +
                     "  AND u.id NOT IN (SELECT blocked_id FROM blocks WHERE blocker_id = ?) " +
                     "  AND u.id NOT IN (SELECT blocker_id FROM blocks WHERE blocked_id = ?) " +
                     "ORDER BY sr.created_at DESC";

        return this.jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", rs.getInt("id"));
            row.put("sender_id", rs.getInt("sender_id"));
            row.put("receiver_id", rs.getInt("receiver_id"));
            row.put("skill_wanted_id", rs.getInt("skill_wanted_id"));
            row.put("skill_offered_id", rs.getObject("skill_offered_id"));
            row.put("message", rs.getString("message"));
            row.put("meeting_mode", rs.getString("meeting_mode"));
            row.put("status", rs.getString("status"));
            row.put("created_at", rs.getTimestamp("created_at"));
            row.put("updated_at", rs.getTimestamp("updated_at"));
            row.put("receiver_name", rs.getString("receiver_name"));
            row.put("receiver_college", rs.getString("receiver_college"));
            row.put("receiver_city", rs.getString("receiver_city"));
            row.put("receiver_photo", rs.getString("receiver_photo"));
            row.put("skill_wanted_name", rs.getString("skill_wanted_name"));
            row.put("skill_offered_name", rs.getString("skill_offered_name"));
            return row;
        }, userId, userId, userId);
    }
}
