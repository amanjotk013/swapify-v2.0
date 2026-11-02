package com.swapify.service;

import com.swapify.exception.CustomApiException;
import com.swapify.model.User;
import com.swapify.repository.ChatRepository;
import com.swapify.repository.SwapRepository;
import com.swapify.util.AuthHelper;
import com.swapify.util.MessageRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

// Service containing all business logic for Chat conversations, message history, polling,
// rate limiting (20 msg/min), and XSS prevention.
// Matches controllers/chatController.js in Node.js.
@Service
public class ChatService {

    private static final int MAX_MESSAGE_LENGTH = 1000;

    private final ChatRepository chatRepository;
    private final SwapRepository swapRepository;
    private final AuthHelper authHelper;
    private final MessageRateLimiter messageRateLimiter;

    // Constructor injection
    public ChatService(
            ChatRepository chatRepository,
            SwapRepository swapRepository,
            AuthHelper authHelper,
            MessageRateLimiter messageRateLimiter) {
        this.chatRepository = chatRepository;
        this.swapRepository = swapRepository;
        this.authHelper = authHelper;
        this.messageRateLimiter = messageRateLimiter;
    }

    // Safely escapes HTML special characters to prevent Cross-Site Scripting (XSS).
    public static String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("'", "&#039;");
    }

    // Retrieves all active chat conversations for the logged-in student.
    public Map<String, Object> getConversations(HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        int userId = user.getId();

        List<Map<String, Object>> rows = chatRepository.getConversations(userId);
        List<Map<String, Object>> conversations = new ArrayList<>();

        for (Map<String, Object> row : rows) {
            Map<String, Object> conv = new LinkedHashMap<>();
            conv.put("requestId", row.get("request_id"));
            conv.put("status", row.get("status"));

            Map<String, Object> partner = new LinkedHashMap<>();
            partner.put("id", row.get("partner_id"));
            partner.put("name", row.get("partner_name"));
            String photo = (String) row.get("partner_photo");
            partner.put("photo_url", photo != null ? photo : "/images/default-avatar.png");
            partner.put("college", row.get("partner_college"));
            conv.put("partner", partner);

            conv.put("skillWanted", row.get("skill_wanted_name"));
            conv.put("skillOffered", row.get("skill_offered_name"));

            String lastBody = (String) row.get("last_message_body");
            if (lastBody != null) {
                Map<String, Object> lastMsg = new LinkedHashMap<>();
                lastMsg.put("body", lastBody);
                lastMsg.put("time", row.get("last_message_time"));
                Object lastSenderId = row.get("last_message_sender_id");
                boolean isMine = (lastSenderId instanceof Number) && ((Number) lastSenderId).intValue() == userId;
                lastMsg.put("isMine", isMine);
                conv.put("lastMessage", lastMsg);
            } else {
                conv.put("lastMessage", null);
            }

            conv.put("unreadCount", row.get("unread_count"));
            conversations.add(conv);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("conversations", conversations);
        return result;
    }

    // Retrieves details and metadata for a specific chat room.
    public Map<String, Object> getChatDetails(int requestId, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        int userId = user.getId();

        Map<String, Object> swap = chatRepository.verifyChatAccess(requestId, userId);
        if (swap == null) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not authorized to access this conversation.");
        }

        int isBlocked = (int) swap.get("is_blocked");
        if (isBlocked > 0) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "This conversation is closed because one of the participants has been blocked.");
        }

        String status = (String) swap.get("status");
        if (!"accepted".equalsIgnoreCase(status) && !"completed".equalsIgnoreCase(status)) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "Chat is locked. Conversations are only unlocked when a swap request has been accepted.");
        }

        Map<String, Object> partner = new LinkedHashMap<>();
        partner.put("id", swap.get("partner_id"));
        partner.put("name", swap.get("partner_name"));
        String photo = (String) swap.get("partner_photo");
        partner.put("photo_url", photo != null ? photo : "/images/default-avatar.png");
        partner.put("college", swap.get("partner_college"));

        Map<String, Object> chat = new LinkedHashMap<>();
        chat.put("requestId", swap.get("id"));
        chat.put("status", swap.get("status"));
        chat.put("meetingMode", swap.get("meeting_mode"));
        chat.put("skillWanted", swap.get("skill_wanted_name"));
        chat.put("skillOffered", swap.get("skill_offered_name"));
        chat.put("partner", partner);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("chat", chat);
        return result;
    }

    // Retrieves chat messages for a swap request (supports polling via ?after_id=).
    public Map<String, Object> getMessages(int requestId, Integer afterId, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        int userId = user.getId();

        Map<String, Object> swap = chatRepository.verifyChatAccess(requestId, userId);
        if (swap == null) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not authorized to view messages in this conversation.");
        }

        int isBlocked = (int) swap.get("is_blocked");
        if (isBlocked > 0) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "This conversation is closed because one of the participants has been blocked.");
        }

        String status = (String) swap.get("status");
        if (!"accepted".equalsIgnoreCase(status) && !"completed".equalsIgnoreCase(status)) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "Chat is locked. Messages are only available for accepted swap requests.");
        }

        List<Map<String, Object>> rawMessages;
        if (afterId != null && afterId > 0) {
            rawMessages = chatRepository.getChatMessagesAfterId(requestId, afterId);
        } else {
            rawMessages = chatRepository.getChatMessages(requestId);
        }

        // Mark incoming messages as read
        chatRepository.markMessagesRead(requestId, userId);

        List<Map<String, Object>> formattedMessages = new ArrayList<>();
        for (Map<String, Object> m : rawMessages) {
            Map<String, Object> msg = new LinkedHashMap<>();
            msg.put("id", m.get("id"));
            msg.put("requestId", m.get("request_id"));
            int senderId = (int) m.get("sender_id");
            msg.put("senderId", senderId);
            msg.put("senderName", m.get("sender_name"));
            String photo = (String) m.get("sender_photo");
            msg.put("senderPhoto", photo != null ? photo : "/images/default-avatar.png");
            msg.put("body", m.get("body"));
            msg.put("isMine", senderId == userId);
            msg.put("isRead", m.get("is_read"));
            msg.put("createdAt", m.get("created_at"));
            formattedMessages.add(msg);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("messages", formattedMessages);
        return result;
    }

    // Sends a new message in the chat conversation.
    public Map<String, Object> sendMessage(int requestId, Map<String, Object> bodyMap, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        int userId = user.getId();

        // Rate limiter check: maximum 20 messages per minute
        if (!messageRateLimiter.isAllowed(userId)) {
            throw new CustomApiException(HttpStatus.TOO_MANY_REQUESTS, "You are sending messages too fast. Maximum 20 messages per minute allowed.");
        }

        String rawBody = bodyMap != null && bodyMap.get("body") != null ? bodyMap.get("body").toString() : null;
        if (rawBody == null || rawBody.trim().isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Message text cannot be empty.");
        }

        String trimmed = rawBody.trim();
        if (trimmed.length() > MAX_MESSAGE_LENGTH) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Message exceeds the maximum limit of " + MAX_MESSAGE_LENGTH + " characters.");
        }

        Map<String, Object> swap = chatRepository.verifyChatAccess(requestId, userId);
        if (swap == null) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not authorized to send messages in this conversation.");
        }

        int isBlocked = (int) swap.get("is_blocked");
        if (isBlocked > 0) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "This conversation is closed because one of the participants has been blocked.");
        }

        String status = (String) swap.get("status");
        if (!"accepted".equalsIgnoreCase(status) && !"completed".equalsIgnoreCase(status)) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "Chat is locked. Messages can only be sent once the swap is accepted.");
        }

        // Record timestamp in rate limiter
        messageRateLimiter.recordMessage(userId);

        // Escape HTML special characters for XSS protection
        String sanitizedBody = escapeHtml(trimmed);

        int newMsgId = chatRepository.createChatMessage(requestId, userId, sanitizedBody);

        // Send in-app notification to partner
        int partnerId = (int) swap.get("partner_id");
        String previewText = sanitizedBody.length() > 50 ? sanitizedBody.substring(0, 47) + "..." : sanitizedBody;
        swapRepository.createNotification(partnerId, "new_message", user.getName() + ": \"" + previewText + "\"", "/chat/" + requestId);

        Map<String, Object> msgObject = new LinkedHashMap<>();
        msgObject.put("id", newMsgId);
        msgObject.put("requestId", requestId);
        msgObject.put("senderId", userId);
        msgObject.put("senderName", user.getName());
        msgObject.put("body", sanitizedBody);
        msgObject.put("isMine", true);
        msgObject.put("createdAt", Timestamp.from(Instant.now()));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", msgObject);
        return result;
    }

    // Marks all incoming messages from partner as read.
    public Map<String, Object> markAsRead(int requestId, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        chatRepository.markMessagesRead(requestId, user.getId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Messages marked as read.");
        return result;
    }
}
