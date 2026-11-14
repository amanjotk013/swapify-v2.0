package com.swapify.service;

import com.swapify.exception.CustomApiException;
import com.swapify.model.User;
import com.swapify.repository.ChatRepository;
import com.swapify.repository.SessionRepository;
import com.swapify.repository.SwapRepository;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

// Service containing all business logic for scheduling, partner confirmation, dual completion,
// secure video calling with Jitsi room generation, and session dashboards.
// Matches controllers/sessionController.js in Node.js.
@Service
public class SessionService {

    private final SessionRepository sessionRepository;
    private final SwapRepository swapRepository;
    private final ChatRepository chatRepository;
    private final AuthHelper authHelper;
    private final CreditService creditService;
    private final SecureRandom secureRandom = new SecureRandom();

    // Constructor injection
    public SessionService(
            SessionRepository sessionRepository,
            SwapRepository swapRepository,
            ChatRepository chatRepository,
            AuthHelper authHelper,
            CreditService creditService) {
        this.sessionRepository = sessionRepository;
        this.swapRepository = swapRepository;
        this.chatRepository = chatRepository;
        this.authHelper = authHelper;
        this.creditService = creditService;
    }

    // Schedules a new learning session for an accepted swap.
    public Map<String, Object> scheduleSession(Map<String, Object> body, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        int userId = user.getId();

        Object rawRequestId = body != null ? body.get("request_id") : null;
        Object rawScheduledAt = body != null ? body.get("scheduled_at") : null;
        String mode = body != null && body.get("mode") != null ? body.get("mode").toString().trim() : "";
        String locationOrLink = body != null && body.get("location_or_link") != null ? body.get("location_or_link").toString().trim() : null;

        if (rawRequestId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid swap request ID is required.");
        }

        int requestId;
        try {
            requestId = Integer.parseInt(rawRequestId.toString().trim());
        } catch (NumberFormatException e) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid swap request ID is required.");
        }

        if (rawScheduledAt == null || rawScheduledAt.toString().trim().isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Please provide a date and time for the session.");
        }

        Timestamp scheduledTimestamp = parseTimestamp(rawScheduledAt.toString().trim());
        if (scheduledTimestamp == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Invalid date format provided.");
        }

        if (scheduledTimestamp.getTime() <= System.currentTimeMillis()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Session date and time must be in the future. Past dates are not allowed.");
        }

        if (!"online".equals(mode) && !"in_person".equals(mode)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Meeting mode must be either \"online\" or \"in_person\".");
        }

        if ((locationOrLink == null || locationOrLink.isEmpty()) && "online".equals(mode)) {
            locationOrLink = "Swapify In-Browser Video Call (Jitsi)";
        }

        if (locationOrLink == null || locationOrLink.isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Please provide a meeting link or location address.");
        }

        if (locationOrLink.length() > 255) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Location or link cannot exceed 255 characters.");
        }

        // Parse and validate duration_minutes (30, 60, 90, 120, default 60)
        int durationMinutes = 60;
        if (body != null && body.containsKey("duration_minutes") && body.get("duration_minutes") != null) {
            try {
                int parsed = Integer.parseInt(body.get("duration_minutes").toString().trim());
                if (parsed == 30 || parsed == 60 || parsed == 90 || parsed == 120) {
                    durationMinutes = parsed;
                } else {
                    throw new CustomApiException(HttpStatus.BAD_REQUEST, "Duration must be 30, 60, 90, or 120 minutes.");
                }
            } catch (NumberFormatException e) {
                throw new CustomApiException(HttpStatus.BAD_REQUEST, "Invalid duration format.");
            }
        }

        // Verify swap request participation
        Map<String, Object> swap = sessionRepository.verifySwapForSession(requestId, userId);
        if (swap == null) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "Sessions can only be scheduled for accepted swap requests you participate in.");
        }

        // Generate cryptographic video room token for online mode
        String videoRoomToken = null;
        if ("online".equals(mode)) {
            videoRoomToken = generateHexToken(16);
        }

        int newSessionId = sessionRepository.createSession(requestId, userId, scheduledTimestamp, durationMinutes, mode, locationOrLink, videoRoomToken);

        // Notify swap partner
        int partnerId = (int) swap.get("partner_id");
        String skillWantedName = (String) swap.get("skill_wanted_name");
        String notifText = user.getName() + " proposed a session for " + skillWantedName + " on " + formatFriendlyDate(scheduledTimestamp) + ". Please confirm.";
        swapRepository.createNotification(partnerId, "session_scheduled", notifText, "/sessions");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Session scheduled successfully! Waiting for your swap partner to confirm.");
        result.put("session_id", newSessionId);
        return result;
    }

    // Confirms a scheduled session (other participant only).
    public Map<String, Object> confirmSession(int sessionId, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        int userId = user.getId();

        Map<String, Object> session = sessionRepository.findSessionById(sessionId);
        if (session == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Session not found.");
        }

        int senderId = (int) session.get("sender_id");
        int receiverId = (int) session.get("receiver_id");
        if (userId != senderId && userId != receiverId) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not authorized to confirm this session.");
        }

        int creatorId = (int) session.get("creator_id");
        if (userId == creatorId) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "You cannot confirm a session you proposed. Please wait for your partner to confirm.");
        }

        String status = (String) session.get("status");
        if (!"scheduled".equalsIgnoreCase(status)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "This session cannot be confirmed because it is already " + status + ".");
        }

        sessionRepository.confirmSession(sessionId);

        // Notify session creator
        Timestamp scheduledAt = (Timestamp) session.get("scheduled_at");
        String notifText = user.getName() + " confirmed your learning session scheduled for " + formatFriendlyDate(scheduledAt) + "!";
        swapRepository.createNotification(creatorId, "session_confirmed", notifText, "/sessions");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Session confirmed successfully! It is now scheduled in your calendar.");
        return result;
    }

    // Securely retrieves the Jitsi video call link (verified against 5 security gates).
    public Map<String, Object> getVideoCall(int sessionId, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        int userId = user.getId();

        Map<String, Object> session = sessionRepository.getSessionForCall(sessionId);
        if (session == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Session not found.");
        }

        int senderId = (int) session.get("sender_id");
        int receiverId = (int) session.get("receiver_id");
        boolean isSender = (userId == senderId);
        boolean isReceiver = (userId == receiverId);

        // Gate 1: Participant check
        if (!isSender && !isReceiver) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not authorized to join this video call. Only the two swap participants can access it.");
        }

        // Gate 2: Session status check
        String status = (String) session.get("status");
        if ("cancelled".equalsIgnoreCase(status)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "This session has been cancelled. The video call is no longer active.");
        }

        if ("completed".equalsIgnoreCase(status)) {
            Map<String, Object> extra = new LinkedHashMap<>();
            extra.put("code", "CALL_EXPIRED");
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "This learning session has already been completed. The video call is closed.", extra);
        }

        boolean confirmedByOther = Boolean.TRUE.equals(session.get("confirmed_by_other"));
        if (!"confirmed".equalsIgnoreCase(status) || !confirmedByOther) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "You cannot join the video call until the session has been confirmed by your partner.");
        }

        // Gate 3: Online mode check
        String mode = (String) session.get("mode");
        String videoRoomToken = (String) session.get("video_room_token");
        if (!"online".equalsIgnoreCase(mode) || videoRoomToken == null || videoRoomToken.trim().isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Video calls are only available for online sessions.");
        }

        // Gate 4: Time window check (-15 mins to +2 hours)
        Timestamp scheduledAt = (Timestamp) session.get("scheduled_at");
        long scheduledTime = scheduledAt.getTime();
        long now = System.currentTimeMillis();
        long windowStart = scheduledTime - 15 * 60 * 1000L;
        long windowEnd = scheduledTime + 2 * 60 * 60 * 1000L;

        if (now < windowStart) {
            Map<String, Object> extra = new LinkedHashMap<>();
            extra.put("code", "CALL_TOO_EARLY");
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "You can join 15 minutes before the session starts.", extra);
        }

        if (now > windowEnd) {
            Map<String, Object> extra = new LinkedHashMap<>();
            extra.put("code", "CALL_EXPIRED");
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "The video call window has expired. Calls are available up to 2 hours after scheduled start time.", extra);
        }

        // Gate 5: Suspension & block check
        String senderStatus = (String) session.get("sender_status");
        String receiverStatus = (String) session.get("receiver_status");
        if ("suspended".equalsIgnoreCase(senderStatus) || "suspended".equalsIgnoreCase(receiverStatus)) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "Access denied: one of the session participants has been suspended.");
        }

        int isBlocked = (int) session.get("is_blocked");
        if (isBlocked > 0) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "Access denied: interaction between these accounts has been blocked.");
        }

        int partnerId = isSender ? receiverId : senderId;
        String partnerName = isSender ? (String) session.get("receiver_name") : (String) session.get("sender_name");
        String myName = isSender ? (String) session.get("sender_name") : (String) session.get("receiver_name");

        // Record call start time on first entrance
        if (session.get("call_started_at") == null) {
            sessionRepository.recordCallStarted(sessionId);

            // Notify partner
            swapRepository.createNotification(partnerId, "call_started", myName + " has joined the call! Click here to join.", "/sessions");

            // Post chat notice
            int requestId = (int) session.get("request_id");
            chatRepository.createChatMessage(requestId, userId, "📹 I joined the video call. Open Sessions to join!");
        }

        String roomName = "swapify-" + videoRoomToken;
        String callUrl = "https://meet.jit.si/" + roomName;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("callUrl", callUrl);
        result.put("roomName", roomName);
        result.put("partnerName", partnerName);
        return result;
    }

    // Edits or reschedules an existing session.
    public Map<String, Object> updateSession(int sessionId, Map<String, Object> body, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        int userId = user.getId();

        Map<String, Object> session = sessionRepository.findSessionById(sessionId);
        if (session == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Session not found.");
        }

        int senderId = (int) session.get("sender_id");
        int receiverId = (int) session.get("receiver_id");
        if (userId != senderId && userId != receiverId) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not authorized to edit this session.");
        }

        String status = (String) session.get("status");
        if ("completed".equalsIgnoreCase(status)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Completed sessions cannot be rescheduled or modified.");
        }
        if ("cancelled".equalsIgnoreCase(status)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Cancelled sessions cannot be edited.");
        }

        Object rawScheduledAt = body != null ? body.get("scheduled_at") : null;
        String mode = body != null && body.get("mode") != null ? body.get("mode").toString().trim() : (String) session.get("mode");
        String locationOrLink = body != null && body.get("location_or_link") != null ? body.get("location_or_link").toString().trim() : (String) session.get("location_or_link");

        Timestamp scheduledTimestamp = (Timestamp) session.get("scheduled_at");
        if (rawScheduledAt != null && !rawScheduledAt.toString().trim().isEmpty()) {
            Timestamp parsed = parseTimestamp(rawScheduledAt.toString().trim());
            if (parsed == null) {
                throw new CustomApiException(HttpStatus.BAD_REQUEST, "Invalid date format provided.");
            }
            if (parsed.getTime() <= System.currentTimeMillis()) {
                throw new CustomApiException(HttpStatus.BAD_REQUEST, "Session date and time must be in the future. Past dates are not allowed.");
            }
            scheduledTimestamp = parsed;
        }

        String videoRoomToken = (String) session.get("video_room_token");
        if ("online".equals(mode)) {
            if (videoRoomToken == null || videoRoomToken.trim().isEmpty()) {
                videoRoomToken = generateHexToken(16);
            }
        } else {
            videoRoomToken = null;
        }

        sessionRepository.updateSessionDetails(sessionId, scheduledTimestamp, mode, locationOrLink, videoRoomToken);

        // Notify partner
        int partnerId = (userId == senderId) ? receiverId : senderId;
        swapRepository.createNotification(partnerId, "session_rescheduled", user.getName() + " updated the details for your session. Please review and confirm.", "/sessions");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Session details updated. Your partner must re-confirm the new schedule.");
        return result;
    }

    // Cancels a scheduled session.
    public Map<String, Object> cancelSession(int sessionId, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        int userId = user.getId();

        Map<String, Object> session = sessionRepository.findSessionById(sessionId);
        if (session == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Session not found.");
        }

        int senderId = (int) session.get("sender_id");
        int receiverId = (int) session.get("receiver_id");
        if (userId != senderId && userId != receiverId) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not authorized to cancel this session.");
        }

        String status = (String) session.get("status");
        if ("completed".equalsIgnoreCase(status)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Completed sessions cannot be cancelled.");
        }
        if ("cancelled".equalsIgnoreCase(status)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "This session has already been cancelled.");
        }

        sessionRepository.cancelSession(sessionId);

        // Notify partner
        int partnerId = (userId == senderId) ? receiverId : senderId;
        Timestamp scheduledAt = (Timestamp) session.get("scheduled_at");
        swapRepository.createNotification(partnerId, "session_cancelled", user.getName() + " cancelled the learning session scheduled for " + formatFriendlyDate(scheduledAt) + ".", "/sessions");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Session has been cancelled successfully.");
        return result;
    }

    // Marks a session as completed (dual confirmation workflow).
    public Map<String, Object> completeSession(int sessionId, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        int userId = user.getId();

        Map<String, Object> session = sessionRepository.findSessionById(sessionId);
        if (session == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Session not found.");
        }

        int senderId = (int) session.get("sender_id");
        int receiverId = (int) session.get("receiver_id");
        boolean isSender = (userId == senderId);
        boolean isReceiver = (userId == receiverId);

        if (!isSender && !isReceiver) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not authorized to complete this session.");
        }

        String status = (String) session.get("status");
        if ("completed".equalsIgnoreCase(status)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "This session is already completed.");
        }
        if ("cancelled".equalsIgnoreCase(status)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Cancelled sessions cannot be marked as completed.");
        }

        // Mark completion for current user
        if (isSender) {
            sessionRepository.markCompletedUser1(sessionId);
        } else {
            sessionRepository.markCompletedUser2(sessionId);
        }

        // Check if partner has already completed
        boolean partnerCompleted = isSender ? Boolean.TRUE.equals(session.get("completed_by_user2")) : Boolean.TRUE.equals(session.get("completed_by_user1"));
        int partnerId = isSender ? receiverId : senderId;

        if (partnerCompleted) {
            // Both confirmed! Mark session and parent swap request as completed
            sessionRepository.setSessionCompleted(sessionId);
            int requestId = (int) session.get("request_id");
            sessionRepository.setSwapRequestCompleted(requestId);

            // Execute credit settlement and anti-cheating checks
            Map<String, Object> creditResult = creditService.completeSessionTransfer(sessionId);

            String myNotif = "Skill swap completed! You can now leave each other reviews!";
            String partnerNotif = "Skill swap completed! " + user.getName() + " also confirmed completion.";

            if (creditResult != null && creditResult.containsKey("teacherMessage")) {
                int teacherId = (int) creditResult.get("teacherId");
                if (userId == teacherId) {
                    myNotif += " " + creditResult.get("teacherMessage");
                    partnerNotif += " " + creditResult.get("learnerMessage");
                } else {
                    myNotif += " " + creditResult.get("learnerMessage");
                    partnerNotif += " " + creditResult.get("teacherMessage");
                }
            }

            // Notify both users
            swapRepository.createNotification(userId, "session_completed", myNotif, "/sessions?tab=completed");
            swapRepository.createNotification(partnerId, "session_completed", partnerNotif, "/sessions?tab=completed");

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("isFullyCompleted", true);
            result.put("creditResult", creditResult);
            String clientCreditMsg = (creditResult != null && creditResult.containsKey("learnerMessage"))
                    ? ((userId == (int) creditResult.get("teacherId")) ? (String) creditResult.get("teacherMessage") : (String) creditResult.get("learnerMessage"))
                    : "";
            result.put("message", "Both partners have confirmed completion! Swap is officially completed. " + clientCreditMsg);
            return result;
        } else {
            // Waiting for partner
            swapRepository.createNotification(partnerId, "session_pending_completion", user.getName() + " marked your session as completed. Please click \"Mark as completed\" to finish the swap!", "/sessions");

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("isFullyCompleted", false);
            result.put("message", "You have marked the session as completed! Waiting for your partner to also click completed.");
            return result;
        }
    }

    // Retrieves user sessions separated into Upcoming, Waiting for confirmation, and Completed.
    public Map<String, Object> getUserSessions(HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        int userId = user.getId();

        List<Map<String, Object>> rows = sessionRepository.getUserSessions(userId);
        long now = System.currentTimeMillis();

        List<Map<String, Object>> upcoming = new ArrayList<>();
        List<Map<String, Object>> waiting = new ArrayList<>();
        List<Map<String, Object>> completed = new ArrayList<>();

        for (Map<String, Object> s : rows) {
            int senderId = (int) s.get("sender_id");
            boolean isSender = (userId == senderId);
            boolean myCompleted = isSender ? Boolean.TRUE.equals(s.get("completed_by_user1")) : Boolean.TRUE.equals(s.get("completed_by_user2"));
            boolean partnerCompleted = isSender ? Boolean.TRUE.equals(s.get("completed_by_user2")) : Boolean.TRUE.equals(s.get("completed_by_user1"));
            int creatorId = (int) s.get("creator_id");
            boolean isCreator = (userId == creatorId);

            Timestamp scheduledAt = (Timestamp) s.get("scheduled_at");
            boolean hasTimePassed = scheduledAt != null && scheduledAt.getTime() <= now;

            Map<String, Object> myReview = null;
            Object reviewId = s.get("my_review_id");
            if (reviewId != null) {
                Timestamp revCreated = (Timestamp) s.get("my_review_created_at");
                boolean canEdit = revCreated != null && (now - revCreated.getTime()) <= 24 * 60 * 60 * 1000L;
                myReview = new LinkedHashMap<>();
                myReview.put("id", reviewId);
                myReview.put("rating", s.get("my_review_rating"));
                myReview.put("comment", s.get("my_review_comment"));
                myReview.put("createdAt", revCreated);
                myReview.put("canEdit", canEdit);
            }

            Map<String, Object> partner = new LinkedHashMap<>();
            partner.put("id", s.get("partner_id"));
            partner.put("name", s.get("partner_name"));
            String photo = (String) s.get("partner_photo");
            partner.put("photo_url", photo != null ? photo : "/images/default-avatar.png");
            partner.put("college", s.get("partner_college"));

            String sessionStatus = (String) s.get("status");

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", s.get("id"));
            item.put("requestId", s.get("request_id"));
            item.put("scheduledAt", scheduledAt);
            item.put("mode", s.get("mode"));
            item.put("locationOrLink", s.get("location_or_link"));
            item.put("hasVideoCall", Boolean.TRUE.equals(s.get("has_video_call")));
            item.put("callStartedAt", s.get("call_started_at"));
            item.put("status", sessionStatus);
            item.put("skillWanted", s.get("skill_wanted_name"));
            item.put("skillOffered", s.get("skill_offered_name"));
            item.put("durationMinutes", s.get("duration_minutes") != null ? s.get("duration_minutes") : 60);
            item.put("partner", partner);
            item.put("creatorName", s.get("creator_name"));
            item.put("isCreator", isCreator);
            item.put("needsMyConfirmation", "scheduled".equalsIgnoreCase(sessionStatus) && !isCreator);
            item.put("hasTimePassed", hasTimePassed);
            item.put("myCompleted", myCompleted);
            item.put("partnerCompleted", partnerCompleted);
            item.put("myReview", myReview);
            item.put("createdAt", s.get("created_at"));

            if ("confirmed".equalsIgnoreCase(sessionStatus)) {
                upcoming.add(item);
            } else if ("scheduled".equalsIgnoreCase(sessionStatus)) {
                waiting.add(item);
            } else if ("completed".equalsIgnoreCase(sessionStatus)) {
                completed.add(item);
            }
        }

        Map<String, Object> sessionsGroup = new LinkedHashMap<>();
        sessionsGroup.put("upcoming", upcoming);
        sessionsGroup.put("waiting", waiting);
        sessionsGroup.put("completed", completed);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("sessions", sessionsGroup);
        return result;
    }

    // Retrieves upcoming confirmed sessions specifically for the student dashboard.
    public Map<String, Object> getDashboardSessions(HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        int userId = user.getId();

        List<Map<String, Object>> rows = sessionRepository.getUpcomingDashboardSessions(userId);
        List<Map<String, Object>> sessions = new ArrayList<>();

        for (Map<String, Object> s : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", s.get("id"));
            item.put("requestId", s.get("request_id"));
            item.put("scheduledAt", s.get("scheduled_at"));
            item.put("mode", s.get("mode"));
            item.put("locationOrLink", s.get("location_or_link"));
            item.put("hasVideoCall", Boolean.TRUE.equals(s.get("has_video_call")));
            item.put("callStartedAt", s.get("call_started_at"));
            item.put("status", s.get("status"));
            item.put("skillWanted", s.get("skill_wanted_name"));
            item.put("skillOffered", s.get("skill_offered_name"));
            item.put("durationMinutes", s.get("duration_minutes") != null ? s.get("duration_minutes") : 60);
            item.put("partnerName", s.get("partner_name"));
            String photo = (String) s.get("partner_photo");
            item.put("partnerPhoto", photo != null ? photo : "/images/default-avatar.png");
            sessions.add(item);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("sessions", sessions);
        return result;
    }

    // Generates a cryptographically random hexadecimal string token.
    private String generateHexToken(int numBytes) {
        byte[] bytes = new byte[numBytes];
        secureRandom.nextBytes(bytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    // Formats a friendly date string for notifications.
    private String formatFriendlyDate(Timestamp ts) {
        if (ts == null) return "";
        LocalDateTime ldt = ts.toLocalDateTime();
        return ldt.format(DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.ENGLISH));
    }

    // Safely parses ISO or local datetime string into a Timestamp.
    private Timestamp parseTimestamp(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            return null;
        }
        dateStr = dateStr.trim();
        // 1. Try ISO offset / instant: 2026-11-02T14:30:00Z or +05:30
        try {
            return Timestamp.from(java.time.OffsetDateTime.parse(dateStr).toInstant());
        } catch (Exception ignored) {
        }
        try {
            return Timestamp.from(Instant.parse(dateStr));
        } catch (Exception ignored) {
        }
        // 2. Try Local date-time: 2026-11-02T14:30 or 2026-11-02 14:30:00
        try {
            String s = dateStr.replace("T", " ");
            if (s.length() == 16) {
                s += ":00";
            }
            if (s.contains(".")) {
                s = s.substring(0, s.indexOf('.'));
            }
            return Timestamp.valueOf(s);
        } catch (Exception ignored) {
        }
        return null;
    }
}
