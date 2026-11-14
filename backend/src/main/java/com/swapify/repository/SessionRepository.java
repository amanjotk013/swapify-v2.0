package com.swapify.repository;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Repository class managing raw SQL queries and prepared statements for learning sessions.
// Replicates queries/sessionQueries.js in Node.js.
@Repository
public class SessionRepository {

    private final JdbcTemplate jdbcTemplate;

    // Injects JdbcTemplate
    public SessionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Verifies that a swap request exists, is accepted, and current user is a participant.
    public Map<String, Object> verifySwapForSession(int requestId, int userId) {
        String sql = "SELECT " +
                     "  sr.id, sr.sender_id, sr.receiver_id, sr.status, " +
                     "  sw.name AS skill_wanted_name, so.name AS skill_offered_name, " +
                     "  CASE WHEN sr.sender_id = ? THEN sr.receiver_id ELSE sr.sender_id END AS partner_id " +
                     "FROM swap_requests sr " +
                     "JOIN skills sw ON sr.skill_wanted_id = sw.id " +
                     "LEFT JOIN skills so ON sr.skill_offered_id = so.id " +
                     "WHERE sr.id = ? AND (sr.sender_id = ? OR sr.receiver_id = ?) " +
                     "  AND sr.status IN ('accepted', 'completed') " +
                     "LIMIT 1";

        try {
            return this.jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("id", rs.getInt("id"));
                map.put("sender_id", rs.getInt("sender_id"));
                map.put("receiver_id", rs.getInt("receiver_id"));
                map.put("status", rs.getString("status"));
                map.put("skill_wanted_name", rs.getString("skill_wanted_name"));
                map.put("skill_offered_name", rs.getString("skill_offered_name"));
                map.put("partner_id", rs.getInt("partner_id"));
                return map;
            }, userId, requestId, userId, userId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Inserts a new learning session with duration in minutes.
    public int createSession(int requestId, int creatorId, Timestamp scheduledAt, int durationMinutes, String mode, String locationOrLink, String videoRoomToken) {
        String sql = "INSERT INTO sessions (request_id, creator_id, scheduled_at, duration_minutes, mode, location_or_link, video_room_token, status, confirmed_by_other, completed_by_user1, completed_by_user2) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, 'scheduled', FALSE, FALSE, FALSE)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        this.jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, requestId);
            ps.setInt(2, creatorId);
            ps.setTimestamp(3, scheduledAt);
            ps.setInt(4, durationMinutes);
            ps.setString(5, mode);
            ps.setString(6, locationOrLink);
            ps.setString(7, videoRoomToken);
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKey();
        return key != null ? key.intValue() : 0;
    }

    // Inserts a new learning session (defaults to 60 minutes).
    public int createSession(int requestId, int creatorId, Timestamp scheduledAt, String mode, String locationOrLink, String videoRoomToken) {
        return createSession(requestId, creatorId, scheduledAt, 60, mode, locationOrLink, videoRoomToken);
    }

    // Finds session by its ID with participant and skill names.
    public Map<String, Object> findSessionById(int sessionId) {
        String sql = "SELECT " +
                     "  s.id, s.request_id, s.creator_id, s.scheduled_at, s.duration_minutes, s.mode, s.location_or_link, " +
                     "  s.video_room_token, s.call_started_at, s.status, s.confirmed_by_other, " +
                     "  s.completed_by_user1, s.completed_by_user2, s.created_at, " +
                     "  sr.sender_id, sr.receiver_id, sr.status AS swap_status, " +
                     "  sw.name AS skill_wanted_name, so.name AS skill_offered_name, " +
                     "  creator.name AS creator_name, " +
                     "  sender.name AS sender_name, " +
                     "  receiver.name AS receiver_name " +
                     "FROM sessions s " +
                     "JOIN swap_requests sr ON s.request_id = sr.id " +
                     "JOIN users creator ON s.creator_id = creator.id " +
                     "JOIN users sender ON sr.sender_id = sender.id " +
                     "JOIN users receiver ON sr.receiver_id = receiver.id " +
                     "JOIN skills sw ON sr.skill_wanted_id = sw.id " +
                     "LEFT JOIN skills so ON sr.skill_offered_id = so.id " +
                     "WHERE s.id = ? " +
                     "LIMIT 1";

        try {
            return this.jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("id", rs.getInt("id"));
                map.put("request_id", rs.getInt("request_id"));
                map.put("creator_id", rs.getInt("creator_id"));
                map.put("scheduled_at", rs.getTimestamp("scheduled_at"));
                map.put("mode", rs.getString("mode"));
                map.put("location_or_link", rs.getString("location_or_link"));
                map.put("video_room_token", rs.getString("video_room_token"));
                map.put("call_started_at", rs.getTimestamp("call_started_at"));
                map.put("status", rs.getString("status"));
                map.put("confirmed_by_other", rs.getBoolean("confirmed_by_other"));
                map.put("completed_by_user1", rs.getBoolean("completed_by_user1"));
                map.put("completed_by_user2", rs.getBoolean("completed_by_user2"));
                map.put("created_at", rs.getTimestamp("created_at"));
                map.put("sender_id", rs.getInt("sender_id"));
                map.put("receiver_id", rs.getInt("receiver_id"));
                map.put("swap_status", rs.getString("swap_status"));
                map.put("skill_wanted_name", rs.getString("skill_wanted_name"));
                map.put("skill_offered_name", rs.getString("skill_offered_name"));
                map.put("creator_name", rs.getString("creator_name"));
                map.put("sender_name", rs.getString("sender_name"));
                map.put("receiver_name", rs.getString("receiver_name"));
                return map;
            }, sessionId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Retrieves session strictly for video call validation (gates 1-5).
    public Map<String, Object> getSessionForCall(int sessionId) {
        String sql = "SELECT " +
                     "  s.id, s.request_id, s.creator_id, s.scheduled_at, s.mode, s.status, " +
                     "  s.confirmed_by_other, s.video_room_token, s.call_started_at, " +
                     "  sr.sender_id, sr.receiver_id, " +
                     "  sender.name AS sender_name, sender.status AS sender_status, " +
                     "  receiver.name AS receiver_name, receiver.status AS receiver_status, " +
                     "  (SELECT COUNT(*) FROM blocks b WHERE (b.blocker_id = sr.sender_id AND b.blocked_id = sr.receiver_id) " +
                     "                                    OR (b.blocker_id = sr.receiver_id AND b.blocked_id = sr.sender_id)) AS is_blocked " +
                     "FROM sessions s " +
                     "JOIN swap_requests sr ON s.request_id = sr.id " +
                     "JOIN users sender ON sr.sender_id = sender.id " +
                     "JOIN users receiver ON sr.receiver_id = receiver.id " +
                     "WHERE s.id = ? " +
                     "LIMIT 1";

        try {
            return this.jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("id", rs.getInt("id"));
                map.put("request_id", rs.getInt("request_id"));
                map.put("creator_id", rs.getInt("creator_id"));
                map.put("scheduled_at", rs.getTimestamp("scheduled_at"));
                map.put("mode", rs.getString("mode"));
                map.put("status", rs.getString("status"));
                map.put("confirmed_by_other", rs.getBoolean("confirmed_by_other"));
                map.put("video_room_token", rs.getString("video_room_token"));
                map.put("call_started_at", rs.getTimestamp("call_started_at"));
                map.put("sender_id", rs.getInt("sender_id"));
                map.put("receiver_id", rs.getInt("receiver_id"));
                map.put("sender_name", rs.getString("sender_name"));
                map.put("sender_status", rs.getString("sender_status"));
                map.put("receiver_name", rs.getString("receiver_name"));
                map.put("receiver_status", rs.getString("receiver_status"));
                map.put("is_blocked", rs.getInt("is_blocked"));
                return map;
            }, sessionId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Records the timestamp when the first user enters the video room.
    public void recordCallStarted(int sessionId) {
        String sql = "UPDATE sessions SET call_started_at = NOW() WHERE id = ? AND call_started_at IS NULL";
        this.jdbcTemplate.update(sql, sessionId);
    }

    // Confirms a scheduled session.
    public void confirmSession(int sessionId) {
        String sql = "UPDATE sessions SET confirmed_by_other = TRUE, status = 'confirmed' WHERE id = ?";
        this.jdbcTemplate.update(sql, sessionId);
    }

    // Updates session details upon rescheduling or mode switch.
    public void updateSessionDetails(int sessionId, Timestamp scheduledAt, String mode, String locationOrLink, String videoRoomToken) {
        String sql = "UPDATE sessions SET scheduled_at = ?, mode = ?, location_or_link = ?, video_room_token = ?, " +
                     "confirmed_by_other = FALSE, status = 'scheduled', call_started_at = NULL WHERE id = ?";
        this.jdbcTemplate.update(sql, scheduledAt, mode, locationOrLink, videoRoomToken, sessionId);
    }

    // Cancels a scheduled session (clearing the video room token immediately).
    public void cancelSession(int sessionId) {
        String sql = "UPDATE sessions SET status = 'cancelled', video_room_token = NULL WHERE id = ?";
        this.jdbcTemplate.update(sql, sessionId);
    }

    // Marks completion by sender (user 1).
    public void markCompletedUser1(int sessionId) {
        String sql = "UPDATE sessions SET completed_by_user1 = TRUE WHERE id = ?";
        this.jdbcTemplate.update(sql, sessionId);
    }

    // Marks completion by receiver (user 2).
    public void markCompletedUser2(int sessionId) {
        String sql = "UPDATE sessions SET completed_by_user2 = TRUE WHERE id = ?";
        this.jdbcTemplate.update(sql, sessionId);
    }

    // Marks session as completed.
    public void setSessionCompleted(int sessionId) {
        String sql = "UPDATE sessions SET status = 'completed' WHERE id = ?";
        this.jdbcTemplate.update(sql, sessionId);
    }

    // Marks parent swap request as completed.
    public void setSwapRequestCompleted(int requestId) {
        String sql = "UPDATE swap_requests SET status = 'completed' WHERE id = ?";
        this.jdbcTemplate.update(sql, requestId);
    }

    // Retrieves all sessions for a user (categorized into upcoming, waiting, completed).
    public List<Map<String, Object>> getUserSessions(int userId) {
        String sql = "SELECT " +
                     "  s.id, s.request_id, s.creator_id, s.scheduled_at, s.duration_minutes, s.mode, s.location_or_link, " +
                     "  (s.video_room_token IS NOT NULL) AS has_video_call, s.call_started_at, " +
                     "  s.status, s.confirmed_by_other, s.completed_by_user1, s.completed_by_user2, s.created_at, " +
                     "  sr.sender_id, sr.receiver_id, " +
                     "  sw.name AS skill_wanted_name, so.name AS skill_offered_name, " +
                     "  CASE WHEN sr.sender_id = ? THEN receiver.id ELSE sender.id END AS partner_id, " +
                     "  CASE WHEN sr.sender_id = ? THEN receiver.name ELSE sender.name END AS partner_name, " +
                     "  CASE WHEN sr.sender_id = ? THEN receiver.photo_url ELSE sender.photo_url END AS partner_photo, " +
                     "  CASE WHEN sr.sender_id = ? THEN receiver.college ELSE sender.college END AS partner_college, " +
                     "  creator.name AS creator_name, " +
                     "  my_rev.id AS my_review_id, " +
                     "  my_rev.rating AS my_review_rating, " +
                     "  my_rev.comment AS my_review_comment, " +
                     "  my_rev.created_at AS my_review_created_at " +
                     "FROM sessions s " +
                     "JOIN swap_requests sr ON s.request_id = sr.id " +
                     "JOIN users creator ON s.creator_id = creator.id " +
                     "JOIN users sender ON sr.sender_id = sender.id " +
                     "JOIN users receiver ON sr.receiver_id = receiver.id " +
                     "JOIN skills sw ON sr.skill_wanted_id = sw.id " +
                     "LEFT JOIN skills so ON sr.skill_offered_id = so.id " +
                     "LEFT JOIN reviews my_rev ON (my_rev.session_id = s.id AND my_rev.reviewer_id = ?) " +
                     "WHERE sr.sender_id = ? OR sr.receiver_id = ? " +
                     "ORDER BY s.scheduled_at DESC";

        return this.jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", rs.getInt("id"));
            map.put("request_id", rs.getInt("request_id"));
            map.put("creator_id", rs.getInt("creator_id"));
            map.put("scheduled_at", rs.getTimestamp("scheduled_at"));
            map.put("mode", rs.getString("mode"));
            map.put("location_or_link", rs.getString("location_or_link"));
            map.put("has_video_call", rs.getBoolean("has_video_call"));
            map.put("call_started_at", rs.getTimestamp("call_started_at"));
            map.put("status", rs.getString("status"));
            map.put("confirmed_by_other", rs.getBoolean("confirmed_by_other"));
            map.put("completed_by_user1", rs.getBoolean("completed_by_user1"));
            map.put("completed_by_user2", rs.getBoolean("completed_by_user2"));
            map.put("created_at", rs.getTimestamp("created_at"));
            map.put("sender_id", rs.getInt("sender_id"));
            map.put("receiver_id", rs.getInt("receiver_id"));
            map.put("skill_wanted_name", rs.getString("skill_wanted_name"));
            map.put("skill_offered_name", rs.getString("skill_offered_name"));
            map.put("partner_id", rs.getInt("partner_id"));
            map.put("partner_name", rs.getString("partner_name"));
            map.put("partner_photo", rs.getString("partner_photo"));
            map.put("partner_college", rs.getString("partner_college"));
            map.put("creator_name", rs.getString("creator_name"));
            map.put("my_review_id", rs.getObject("my_review_id"));
            map.put("my_review_rating", rs.getObject("my_review_rating"));
            map.put("my_review_comment", rs.getString("my_review_comment"));
            map.put("my_review_created_at", rs.getTimestamp("my_review_created_at"));
            return map;
        }, userId, userId, userId, userId, userId, userId, userId);
    }

    // Retrieves upcoming confirmed sessions for dashboard widget.
    public List<Map<String, Object>> getUpcomingDashboardSessions(int userId) {
        String sql = "SELECT " +
                     "  s.id, s.request_id, s.scheduled_at, s.mode, s.location_or_link, " +
                     "  (s.video_room_token IS NOT NULL) AS has_video_call, s.call_started_at, s.status, " +
                     "  sw.name AS skill_wanted_name, so.name AS skill_offered_name, " +
                     "  CASE WHEN sr.sender_id = ? THEN receiver.name ELSE sender.name END AS partner_name, " +
                     "  CASE WHEN sr.sender_id = ? THEN receiver.photo_url ELSE sender.photo_url END AS partner_photo " +
                     "FROM sessions s " +
                     "JOIN swap_requests sr ON s.request_id = sr.id " +
                     "JOIN users sender ON sr.sender_id = sender.id " +
                     "JOIN users receiver ON sr.receiver_id = receiver.id " +
                     "JOIN skills sw ON sr.skill_wanted_id = sw.id " +
                     "LEFT JOIN skills so ON sr.skill_offered_id = so.id " +
                     "WHERE (sr.sender_id = ? OR sr.receiver_id = ?) " +
                     "  AND s.status = 'confirmed' " +
                     "  AND s.scheduled_at >= NOW() " +
                     "ORDER BY s.scheduled_at ASC " +
                     "LIMIT 5";

        return this.jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", rs.getInt("id"));
            map.put("request_id", rs.getInt("request_id"));
            map.put("scheduled_at", rs.getTimestamp("scheduled_at"));
            map.put("mode", rs.getString("mode"));
            map.put("location_or_link", rs.getString("location_or_link"));
            map.put("has_video_call", rs.getBoolean("has_video_call"));
            map.put("call_started_at", rs.getTimestamp("call_started_at"));
            map.put("status", rs.getString("status"));
            map.put("skill_wanted_name", rs.getString("skill_wanted_name"));
            map.put("skill_offered_name", rs.getString("skill_offered_name"));
            map.put("partner_name", rs.getString("partner_name"));
            map.put("partner_photo", rs.getString("partner_photo"));
            return map;
        }, userId, userId, userId, userId);
    }
}
