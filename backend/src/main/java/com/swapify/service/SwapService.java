package com.swapify.service;

import com.swapify.exception.CustomApiException;
import com.swapify.model.User;
import com.swapify.repository.SwapRepository;
import com.swapify.repository.UserRepository;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.*;

// Service containing all business logic for creating, accepting, rejecting, cancelling,
// and retrieving skill swap proposals.
// Matches controllers/swapController.js in Node.js.
@Service
public class SwapService {

    private final SwapRepository swapRepository;
    private final UserRepository userRepository;
    private final AuthHelper authHelper;
    private final CreditService creditService;

    // Constructor injection
    public SwapService(SwapRepository swapRepository, UserRepository userRepository, AuthHelper authHelper, CreditService creditService) {
        this.swapRepository = swapRepository;
        this.userRepository = userRepository;
        this.authHelper = authHelper;
        this.creditService = creditService;
    }

    // Sends a new swap proposal to another student.
    public Map<String, Object> sendSwapRequest(Map<String, Object> body, HttpServletRequest request, HttpServletResponse response) {
        User currentUser = authHelper.requireLogin(request, response);
        int senderId = currentUser.getId();

        Object rawReceiverId = body.get("receiver_id");
        Object rawSkillWantedId = body.get("skill_wanted_id");
        Object rawSkillOfferedId = body.get("skill_offered_id");
        String message = body.get("message") != null ? body.get("message").toString().trim() : "";
        String meetingMode = body.get("meeting_mode") != null ? body.get("meeting_mode").toString().trim() : "online";

        if (!Arrays.asList("online", "in_person", "both").contains(meetingMode)) {
            meetingMode = "online";
        }

        if (rawReceiverId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "The selected student is not available.");
        }

        int receiverId;
        try {
            receiverId = Integer.parseInt(rawReceiverId.toString().trim());
        } catch (NumberFormatException e) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "The selected student is not available.");
        }

        // Rule 1: Cannot send a request to yourself
        if (senderId == receiverId) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "You cannot send a swap request to yourself.");
        }

        // Safety check: Check mutual blocks
        if (swapRepository.checkMutualBlock(senderId, receiverId)) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You cannot send a swap request to this student.");
        }

        if (rawSkillWantedId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Please specify the skill you want to learn from this user.");
        }

        int skillWantedId;
        try {
            skillWantedId = Integer.parseInt(rawSkillWantedId.toString().trim());
        } catch (NumberFormatException e) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Please specify the skill you want to learn from this user.");
        }

        if (message.length() > 300) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Message cannot exceed 300 characters.");
        }

        // Rule 2: Verify receiver exists and is active
        User receiver = userRepository.findById(receiverId);
        if (receiver == null || !"active".equalsIgnoreCase(receiver.getStatus())) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "The selected student is not available.");
        }

        // Rule 3: Verify at least one participant teaches the requested skill
        boolean receiverTeaches = swapRepository.verifyUserTeachesSkill(receiverId, skillWantedId);
        boolean senderTeaches = swapRepository.verifyUserTeachesSkill(senderId, skillWantedId);
        if (!receiverTeaches && !senderTeaches) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "The requested skill is not in either student's teaching list.");
        }

        // Rule 4: If an offered skill is specified, verify sender teaches it
        Integer skillOfferedId = null;
        if (rawSkillOfferedId != null && !rawSkillOfferedId.toString().trim().isEmpty()) {
            try {
                skillOfferedId = Integer.parseInt(rawSkillOfferedId.toString().trim());
                boolean senderTeachesOffered = swapRepository.verifyUserTeachesSkill(senderId, skillOfferedId);
                if (!senderTeachesOffered) {
                    throw new CustomApiException(HttpStatus.BAD_REQUEST, "You can only offer skills from your own \"I can teach\" list.");
                }
            } catch (NumberFormatException ignored) {
            }
        }

        // Credit balance check for one-way learning requests
        if (skillOfferedId == null) {
            int learnerId = receiverTeaches ? senderId : receiverId;
            com.swapify.model.CreditBalance balance = creditService.getBalance(learnerId);
            if (balance.getAvailableBalance() <= 0) {
                if (learnerId == senderId) {
                    throw new CustomApiException(HttpStatus.BAD_REQUEST,
                            "You have " + balance.getAvailableBalance() + " credits. At 0 or below, you cannot send requests that cost credits. Teach a session to earn credits or propose a 2-way skill swap!");
                } else {
                    throw new CustomApiException(HttpStatus.BAD_REQUEST,
                            receiver.getName() + " currently has insufficient credits (" + balance.getAvailableBalance() + ") to request this session. Propose a 2-way skill swap instead!");
                }
            }
        }

        // Rule 5: Maximum 10 pending sent requests per user
        int pendingCount = swapRepository.countPendingSentRequests(senderId);
        if (pendingCount >= 10) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Limit reached: You can have at most 10 active pending requests at a time. Please wait for replies or cancel pending requests.");
        }

        // Rule 6: Reciprocal / Inbound Request Check
        Map<String, Object> inbound = swapRepository.checkInboundPendingRequest(receiverId, senderId);
        if (inbound != null) {
            Map<String, Object> conflictFields = new LinkedHashMap<>();
            conflictFields.put("mutual_request_found", true);
            conflictFields.put("existing_request_id", inbound.get("id"));
            String msg = receiver.getName() + " has already sent you a swap request! You can accept their request directly in your Received tab.";
            throw new CustomApiException(HttpStatus.CONFLICT, msg, conflictFields);
        }

        // Rule 7: Duplicate pending request check
        boolean duplicate = swapRepository.checkDuplicatePendingRequest(senderId, receiverId, skillWantedId);
        if (duplicate) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "You already have a pending swap request with this student for this skill.");
        }

        // Create swap request
        int newRequestId = swapRepository.createSwapRequest(senderId, receiverId, skillWantedId, skillOfferedId, message, meetingMode);

        // Fetch request details for notification
        Map<String, Object> requestDetails = swapRepository.findSwapRequestById(newRequestId);
        String skillWantedName = requestDetails != null ? (String) requestDetails.get("skill_wanted_name") : "skills";

        // Dispatch in-app notification to the receiver
        String notifText = currentUser.getName() + " sent you a skill swap proposal to learn " + skillWantedName + "!";
        swapRepository.createNotification(receiverId, "request_received", notifText, "/requests?tab=received");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Swap proposal sent! You will be notified when they respond.");
        result.put("request_id", newRequestId);
        return result;
    }

    // Accepts an incoming swap request (Receiver only).
    public Map<String, Object> acceptSwapRequest(int requestId, HttpServletRequest request, HttpServletResponse response) {
        User currentUser = authHelper.requireLogin(request, response);

        Map<String, Object> reqData = swapRepository.findSwapRequestById(requestId);
        if (reqData == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Swap request not found.");
        }

        int receiverId = (int) reqData.get("receiver_id");
        if (receiverId != currentUser.getId()) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not authorized to accept this request.");
        }

        String status = (String) reqData.get("status");
        if (!"pending".equalsIgnoreCase(status)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "This request cannot be accepted because it is already " + status + ".");
        }

        // Verify receiver still teaches the requested skill
        int skillWantedId = (int) reqData.get("skill_wanted_id");
        boolean stillTeaches = swapRepository.verifyUserTeachesSkill(currentUser.getId(), skillWantedId);
        if (!stillTeaches) {
            swapRepository.updateSwapRequestStatus(requestId, "cancelled");
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "You can no longer accept this swap request because you have removed this skill from your teaching list.");
        }

        swapRepository.updateSwapRequestStatus(requestId, "accepted");

        // Notify the sender
        int senderId = (int) reqData.get("sender_id");
        String skillWantedName = (String) reqData.get("skill_wanted_name");
        String notifText = currentUser.getName() + " accepted your swap request for " + skillWantedName + "!";
        swapRepository.createNotification(senderId, "request_accepted", notifText, "/requests?tab=sent");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Swap request accepted! You can now chat and schedule your learning session.");
        return result;
    }

    // Rejects an incoming swap request (Receiver only).
    public Map<String, Object> rejectSwapRequest(int requestId, HttpServletRequest request, HttpServletResponse response) {
        User currentUser = authHelper.requireLogin(request, response);

        Map<String, Object> reqData = swapRepository.findSwapRequestById(requestId);
        if (reqData == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Swap request not found.");
        }

        int receiverId = (int) reqData.get("receiver_id");
        if (receiverId != currentUser.getId()) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not authorized to reject this request.");
        }

        String status = (String) reqData.get("status");
        if (!"pending".equalsIgnoreCase(status)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "This request is already " + status + ".");
        }

        swapRepository.updateSwapRequestStatus(requestId, "rejected");

        // Notify the sender
        int senderId = (int) reqData.get("sender_id");
        String notifText = currentUser.getName() + " was unable to accept your swap request at this time.";
        swapRepository.createNotification(senderId, "request_rejected", notifText, "/requests?tab=sent");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Swap request rejected.");
        return result;
    }

    // Cancels a sent swap request while pending (Sender only).
    public Map<String, Object> cancelSwapRequest(int requestId, HttpServletRequest request, HttpServletResponse response) {
        User currentUser = authHelper.requireLogin(request, response);

        Map<String, Object> reqData = swapRepository.findSwapRequestById(requestId);
        if (reqData == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Swap request not found.");
        }

        int senderId = (int) reqData.get("sender_id");
        if (senderId != currentUser.getId()) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You can only cancel requests you have sent.");
        }

        String status = (String) reqData.get("status");
        if (!"pending".equalsIgnoreCase(status)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Only pending requests can be cancelled. This request is already " + status + ".");
        }

        swapRepository.updateSwapRequestStatus(requestId, "cancelled");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Swap request cancelled successfully.");
        return result;
    }

    // Retrieves all swap proposals for the logged-in user (Received or Sent tab).
    public Map<String, Object> getMyRequests(String tabParam, HttpServletRequest request, HttpServletResponse response) {
        User currentUser = authHelper.requireLogin(request, response);
        int userId = currentUser.getId();

        String tab = "sent".equalsIgnoreCase(tabParam) ? "sent" : "received";

        List<Map<String, Object>> receivedRows = swapRepository.getReceivedRequests(userId);
        List<Map<String, Object>> sentRows = swapRepository.getSentRequests(userId);

        int pendingReceivedCount = 0;
        for (Map<String, Object> r : receivedRows) {
            if ("pending".equalsIgnoreCase((String) r.get("status"))) {
                pendingReceivedCount++;
            }
        }

        int pendingSentCount = 0;
        for (Map<String, Object> r : sentRows) {
            if ("pending".equalsIgnoreCase((String) r.get("status"))) {
                pendingSentCount++;
            }
        }

        List<Map<String, Object>> activeList = "sent".equals(tab) ? sentRows : receivedRows;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("tab", tab);
        result.put("requests", activeList);
        result.put("pendingReceivedCount", pendingReceivedCount);
        result.put("pendingSentCount", pendingSentCount);
        return result;
    }
}
