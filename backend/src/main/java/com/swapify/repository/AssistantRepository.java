package com.swapify.repository;

import com.swapify.model.AssistantMessage;
import com.swapify.model.AssistantSettings;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

// Repository managing persistence for AI assistant preferences and conversation history.
@Repository
public class AssistantRepository {

    private final JdbcTemplate jdbcTemplate;

    // RowMapper for assistant settings
    private final RowMapper<AssistantSettings> settingsRowMapper = (rs, rowNum) -> {
        AssistantSettings settings = new AssistantSettings();
        settings.setUserId(rs.getInt("user_id"));
        settings.setBotName(rs.getString("bot_name"));
        settings.setTone(rs.getString("tone"));
        settings.setLanguage(rs.getString("language"));
        settings.setReplyLength(rs.getString("reply_length"));
        settings.setUserNote(rs.getString("user_note"));
        settings.setUpdatedAt(rs.getTimestamp("updated_at"));
        return settings;
    };

    // RowMapper for assistant messages
    private final RowMapper<AssistantMessage> messageRowMapper = (rs, rowNum) -> {
        AssistantMessage msg = new AssistantMessage();
        msg.setId(rs.getInt("id"));
        msg.setUserId(rs.getInt("user_id"));
        msg.setRole(rs.getString("role"));
        msg.setBody(rs.getString("body"));
        msg.setCreatedAt(rs.getTimestamp("created_at"));
        return msg;
    };

    public AssistantRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Finds assistant settings for a user
    public Optional<AssistantSettings> findSettingsByUserId(int userId) {
        String sql = "SELECT user_id, bot_name, tone, language, reply_length, user_note, updated_at " +
                     "FROM assistant_settings WHERE user_id = ?";
        try {
            AssistantSettings settings = jdbcTemplate.queryForObject(sql, settingsRowMapper, userId);
            return Optional.ofNullable(settings);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    // Upserts assistant settings (creates new or updates existing)
    public void saveSettings(AssistantSettings settings) {
        String sql = "INSERT INTO assistant_settings (user_id, bot_name, tone, language, reply_length, user_note) " +
                     "VALUES (?, ?, ?, ?, ?, ?) " +
                     "ON DUPLICATE KEY UPDATE " +
                     "bot_name = VALUES(bot_name), " +
                     "tone = VALUES(tone), " +
                     "language = VALUES(language), " +
                     "reply_length = VALUES(reply_length), " +
                     "user_note = VALUES(user_note)";
        jdbcTemplate.update(sql,
                settings.getUserId(),
                settings.getBotName(),
                settings.getTone(),
                settings.getLanguage(),
                settings.getReplyLength(),
                settings.getUserNote() != null ? settings.getUserNote() : ""
        );
    }

    // Retrieves up to limit recent messages in chronological order (oldest to newest)
    public List<AssistantMessage> findRecentMessages(int userId, int limit) {
        String sql = "SELECT id, user_id, role, body, created_at FROM assistant_messages " +
                     "WHERE user_id = ? ORDER BY id DESC LIMIT ?";
        List<AssistantMessage> list = jdbcTemplate.query(sql, messageRowMapper, userId, limit);
        Collections.reverse(list);
        return list;
    }

    // Inserts a new user or assistant message
    public void saveMessage(int userId, String role, String body) {
        String sql = "INSERT INTO assistant_messages (user_id, role, body) VALUES (?, ?, ?)";
        jdbcTemplate.update(sql, userId, role, body);
    }

    // Prunes conversation history, retaining only the latest maxKeep messages
    public void pruneOldMessages(int userId, int maxKeep) {
        String sql = "DELETE FROM assistant_messages WHERE user_id = ? AND id NOT IN (" +
                     "  SELECT id FROM (" +
                     "    SELECT id FROM assistant_messages WHERE user_id = ? ORDER BY id DESC LIMIT ?" +
                     "  ) AS keep_table" +
                     ")";
        try {
            jdbcTemplate.update(sql, userId, userId, maxKeep);
        } catch (Exception ignored) {
            // Non-blocking cleanup
        }
    }

    // Deletes all assistant messages for a user (clear history)
    public void clearMessages(int userId) {
        String sql = "DELETE FROM assistant_messages WHERE user_id = ?";
        jdbcTemplate.update(sql, userId);
    }

    // Counts user messages sent since a timestamp (for hourly and daily rate limits)
    public int countUserMessagesSince(int userId, Timestamp since) {
        String sql = "SELECT COUNT(*) FROM assistant_messages WHERE user_id = ? AND role = 'user' AND created_at >= ?";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId, since);
        return count != null ? count : 0;
    }
}
