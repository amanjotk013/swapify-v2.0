package com.swapify.repository;

import com.swapify.model.NotificationItem;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

// Repository class handling database queries for in-app student notifications.
// Replicates queries found in queries/notificationQueries.js.
@Repository
public class NotificationRepository {

    private final JdbcTemplate jdbcTemplate;

    // Constructor injection for Spring JdbcTemplate
    public NotificationRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Fetches the most recent 50 notifications for a user, ordered by newest first.
    public List<NotificationItem> getUserNotifications(Integer userId) {
        String sql = "SELECT id, user_id, type, text, link, is_read, created_at " +
                     "FROM notifications " +
                     "WHERE user_id = ? " +
                     "ORDER BY created_at DESC " +
                     "LIMIT 50";

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            NotificationItem item = new NotificationItem();
            item.setId(rs.getInt("id"));
            item.setType(rs.getString("type"));
            item.setText(rs.getString("text"));
            String link = rs.getString("link");
            item.setLink(link != null ? link : "/dashboard");
            item.setRead(rs.getBoolean("is_read"));
            item.setCreatedAt(rs.getTimestamp("created_at"));
            return item;
        }, userId);
    }

    // Counts unread notifications for a user to display in the navbar badge.
    public int getUnreadNotificationsCount(Integer userId) {
        String sql = "SELECT COUNT(*) AS unread_count " +
                     "FROM notifications " +
                     "WHERE user_id = ? AND is_read = FALSE";

        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId);
        if (count != null) {
            return count;
        }
        return 0;
    }

    // Marks a single notification as read if it belongs to the given user.
    public int markOneNotificationRead(Integer notificationId, Integer userId) {
        String sql = "UPDATE notifications " +
                     "SET is_read = TRUE " +
                     "WHERE id = ? AND user_id = ?";

        return jdbcTemplate.update(sql, notificationId, userId);
    }

    // Marks all notifications as read for a given user.
    public int markAllNotificationsRead(Integer userId) {
        String sql = "UPDATE notifications " +
                     "SET is_read = TRUE " +
                     "WHERE user_id = ? AND is_read = FALSE";

        return jdbcTemplate.update(sql, userId);
    }

    // Inserts a new notification record for a student.
    public int insertNotification(Integer userId, String type, String text, String link) {
        String safeText = text;
        if (safeText != null && safeText.length() > 255) {
            safeText = safeText.substring(0, 255);
        }

        String sql = "INSERT INTO notifications (user_id, type, text, link) " +
                     "VALUES (?, ?, ?, ?)";

        return jdbcTemplate.update(sql, userId, type, safeText, link);
    }
}
