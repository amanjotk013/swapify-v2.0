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

// Repository class managing raw SQL queries and prepared statements for chat messaging.
// Replicates queries/chatQueries.js in Node.js.
@Repository
public class ChatRepository {

    private final JdbcTemplate jdbcTemplate;

    // Injects JdbcTemplate
    public ChatRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Verifies user participation, accepted status, and block status for a swap conversation.
    public Map<String, Object> verifyChatAccess(int requestId, int userId) {
        String sql = "SELECT " +
                     "  sr.id, sr.sender_id, sr.receiver_id, sr.status, sr.meeting_mode, " +
                     "  sw.name AS skill_wanted_name, so.name AS skill_offered_name, " +
                     "  CASE WHEN sr.sender_id = ? THEN sr.receiver_id ELSE sr.sender_id END AS partner_id, " +
                     "  u.name AS partner_name, u.photo_url AS partner_photo, u.college AS partner_college, " +
                     "  (SELECT COUNT(*) FROM blocks b WHERE (b.blocker_id = sr.sender_id AND b.blocked_id = sr.receiver_id) " +
                     "                                    OR (b.blocker_id = sr.receiver_id AND b.blocked_id = sr.sender_id)) AS is_blocked " +
                     "FROM swap_requests sr " +
                     "JOIN skills sw ON sr.skill_wanted_id = sw.id " +
                     "LEFT JOIN skills so ON sr.skill_offered_id = so.id " +
                     "JOIN users u ON u.id = CASE WHEN sr.sender_id = ? THEN sr.receiver_id ELSE sr.sender_id END " +
                     "WHERE sr.id = ? AND (sr.sender_id = ? OR sr.receiver_id = ?) " +
                     "LIMIT 1";

        try {
            return this.jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("id", rs.getInt("id"));
                map.put("sender_id", rs.getInt("sender_id"));
                map.put("receiver_id", rs.getInt("receiver_id"));
                map.put("status", rs.getString("status"));
                map.put("meeting_mode", rs.getString("meeting_mode"));
                map.put("skill_wanted_name", rs.getString("skill_wanted_name"));
                map.put("skill_offered_name", rs.getString("skill_offered_name"));
                map.put("partner_id", rs.getInt("partner_id"));
                map.put("partner_name", rs.getString("partner_name"));
                map.put("partner_photo", rs.getString("partner_photo"));
                map.put("partner_college", rs.getString("partner_college"));
                map.put("is_blocked", rs.getInt("is_blocked"));
                return map;
            }, userId, userId, requestId, userId, userId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Retrieves all active conversations for the chat list page.
    public List<Map<String, Object>> getConversations(int userId) {
        String sql = "SELECT " +
                     "  sr.id AS request_id, sr.status, " +
                     "  CASE WHEN sr.sender_id = ? THEN sr.receiver_id ELSE sr.sender_id END AS partner_id, " +
                     "  u.name AS partner_name, u.photo_url AS partner_photo, u.college AS partner_college, " +
                     "  sw.name AS skill_wanted_name, so.name AS skill_offered_name, " +
                     "  last_msg.body AS last_message_body, last_msg.created_at AS last_message_time, " +
                     "  last_msg.sender_id AS last_message_sender_id, " +
                     "  COALESCE(unread.unread_count, 0) AS unread_count " +
                     "FROM swap_requests sr " +
                     "JOIN users u ON u.id = CASE WHEN sr.sender_id = ? THEN sr.receiver_id ELSE sr.sender_id END " +
                     "JOIN skills sw ON sr.skill_wanted_id = sw.id " +
                     "LEFT JOIN skills so ON sr.skill_offered_id = so.id " +
                     "LEFT JOIN ( " +
                     "  SELECT m1.request_id, m1.body, m1.created_at, m1.sender_id " +
                     "  FROM messages m1 " +
                     "  JOIN ( " +
                     "    SELECT request_id, MAX(id) AS max_id " +
                     "    FROM messages " +
                     "    GROUP BY request_id " +
                     "  ) m2 ON m1.id = m2.max_id " +
                     ") last_msg ON last_msg.request_id = sr.id " +
                     "LEFT JOIN ( " +
                     "  SELECT request_id, COUNT(*) AS unread_count " +
                     "  FROM messages " +
                     "  WHERE is_read = FALSE AND sender_id != ? " +
                     "  GROUP BY request_id " +
                     ") unread ON unread.request_id = sr.id " +
                     "WHERE (sr.sender_id = ? OR sr.receiver_id = ?) " +
                     "  AND sr.status IN ('accepted', 'completed') " +
                     "  AND NOT EXISTS ( " +
                     "    SELECT 1 FROM blocks b " +
                     "    WHERE (b.blocker_id = sr.sender_id AND b.blocked_id = sr.receiver_id) " +
                     "       OR (b.blocker_id = sr.receiver_id AND b.blocked_id = sr.sender_id) " +
                     "  ) " +
                     "ORDER BY COALESCE(last_msg.created_at, sr.updated_at, sr.created_at) DESC";

        return this.jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("request_id", rs.getInt("request_id"));
            map.put("status", rs.getString("status"));
            map.put("partner_id", rs.getInt("partner_id"));
            map.put("partner_name", rs.getString("partner_name"));
            map.put("partner_photo", rs.getString("partner_photo"));
            map.put("partner_college", rs.getString("partner_college"));
            map.put("skill_wanted_name", rs.getString("skill_wanted_name"));
            map.put("skill_offered_name", rs.getString("skill_offered_name"));
            map.put("last_message_body", rs.getString("last_message_body"));
            map.put("last_message_time", rs.getTimestamp("last_message_time"));
            map.put("last_message_sender_id", rs.getObject("last_message_sender_id"));
            map.put("unread_count", rs.getInt("unread_count"));
            return map;
        }, userId, userId, userId, userId, userId);
    }

    // Retrieves all messages in a conversation ordered chronologically.
    public List<Map<String, Object>> getChatMessages(int requestId) {
        String sql = "SELECT m.id, m.request_id, m.sender_id, m.body, m.is_read, m.created_at, " +
                     "       u.name AS sender_name, u.photo_url AS sender_photo " +
                     "FROM messages m " +
                     "JOIN users u ON m.sender_id = u.id " +
                     "WHERE m.request_id = ? " +
                     "ORDER BY m.id ASC";

        return this.jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", rs.getInt("id"));
            row.put("request_id", rs.getInt("request_id"));
            row.put("sender_id", rs.getInt("sender_id"));
            row.put("body", rs.getString("body"));
            row.put("is_read", rs.getBoolean("is_read"));
            row.put("created_at", rs.getTimestamp("created_at"));
            row.put("sender_name", rs.getString("sender_name"));
            row.put("sender_photo", rs.getString("sender_photo"));
            return row;
        }, requestId);
    }

    // Retrieves only messages added after a given message ID (efficient polling).
    public List<Map<String, Object>> getChatMessagesAfterId(int requestId, int afterId) {
        String sql = "SELECT m.id, m.request_id, m.sender_id, m.body, m.is_read, m.created_at, " +
                     "       u.name AS sender_name, u.photo_url AS sender_photo " +
                     "FROM messages m " +
                     "JOIN users u ON m.sender_id = u.id " +
                     "WHERE m.request_id = ? AND m.id > ? " +
                     "ORDER BY m.id ASC";

        return this.jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", rs.getInt("id"));
            row.put("request_id", rs.getInt("request_id"));
            row.put("sender_id", rs.getInt("sender_id"));
            row.put("body", rs.getString("body"));
            row.put("is_read", rs.getBoolean("is_read"));
            row.put("created_at", rs.getTimestamp("created_at"));
            row.put("sender_name", rs.getString("sender_name"));
            row.put("sender_photo", rs.getString("sender_photo"));
            return row;
        }, requestId, afterId);
    }

    // Inserts a new chat message into the database.
    public int createChatMessage(int requestId, int senderId, String body) {
        String sql = "INSERT INTO messages (request_id, sender_id, body) VALUES (?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        this.jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, requestId);
            ps.setInt(2, senderId);
            ps.setString(3, body);
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKey();
        return key != null ? key.intValue() : 0;
    }

    // Marks all incoming messages from partner as read.
    public void markMessagesRead(int requestId, int currentUserId) {
        String sql = "UPDATE messages SET is_read = TRUE WHERE request_id = ? AND sender_id != ? AND is_read = FALSE";
        this.jdbcTemplate.update(sql, requestId, currentUserId);
    }
}
