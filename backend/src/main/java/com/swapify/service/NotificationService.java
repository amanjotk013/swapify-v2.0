package com.swapify.service;

import com.swapify.exception.CustomApiException;
import com.swapify.model.NotificationItem;
import com.swapify.model.User;
import com.swapify.repository.NotificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Service class handling student notifications, unread counts, and read receipts.
// Replicates business logic from controllers/notificationController.js in Node.js.
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    // Constructor injection
    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    // Retrieves recent notifications and unread count for the logged-in student.
    public Map<String, Object> getNotifications(User user) {
        List<NotificationItem> list = notificationRepository.getUserNotifications(user.getId());
        int unreadCount = notificationRepository.getUnreadNotificationsCount(user.getId());

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("unreadCount", unreadCount);
        response.put("notifications", list);
        return response;
    }

    // Retrieves just the unread count for lightweight polling in the navbar.
    public Map<String, Object> getUnreadCount(User user) {
        int unreadCount = notificationRepository.getUnreadNotificationsCount(user.getId());

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("unreadCount", unreadCount);
        return response;
    }

    // Marks a single notification as read.
    public Map<String, Object> markOneRead(User user, Integer notificationId) {
        if (notificationId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Invalid notification ID.");
        }

        notificationRepository.markOneNotificationRead(notificationId, user.getId());

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "Notification marked as read.");
        return response;
    }

    // Marks all notifications as read for the logged-in user.
    public Map<String, Object> markAllRead(User user) {
        notificationRepository.markAllNotificationsRead(user.getId());

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "All notifications marked as read.");
        return response;
    }

    // Helper method to insert a new in-app notification.
    public void insertNotification(Integer userId, String type, String text, String link) {
        notificationRepository.insertNotification(userId, type, text, link);
    }
}
