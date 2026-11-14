package com.swapify.service;

import com.swapify.exception.CustomApiException;
import com.swapify.model.BlockedUser;
import com.swapify.model.User;
import com.swapify.repository.SafetyRepository;
import com.swapify.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Service class handling user safety reports, blocking, unblocking, and student safety workflows.
// Replicates business rules from controllers/safetyController.js in Node.js.
@Service
public class SafetyService {

    private static final List<String> VALID_REPORT_REASONS = Arrays.asList(
            "fake_profile",
            "abusive",
            "spam",
            "unsafe_behaviour",
            "other"
    );

    private final SafetyRepository safetyRepository;
    private final UserRepository userRepository;
    private final CreditService creditService;

    // Constructor injection
    public SafetyService(SafetyRepository safetyRepository, UserRepository userRepository, CreditService creditService) {
        this.safetyRepository = safetyRepository;
        this.userRepository = userRepository;
        this.creditService = creditService;
    }

    // Submits a safety report against another student.
    public Map<String, Object> reportUser(User reporter, Integer reportedUserId, String reason, String details) {
        if (reportedUserId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid reported user ID is required.");
        }

        // Rule: Cannot report yourself
        if (reporter.getId().equals(reportedUserId)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "You cannot submit a report against yourself.");
        }

        if (reason == null || !VALID_REPORT_REASONS.contains(reason.trim())) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST,
                    "Please select a valid report reason: " + String.join(", ", VALID_REPORT_REASONS) + ".");
        }

        String trimmedDetails = details != null ? details.trim() : "";
        if (trimmedDetails.length() > 1000) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Details cannot exceed 1000 characters.");
        }

        // Verify reported user exists
        User targetUser = userRepository.findById(reportedUserId);
        if (targetUser == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "The student you are reporting could not be found.");
        }

        // Rule: One open report per reporter per user
        boolean hasOpenReport = safetyRepository.checkOpenReport(reporter.getId(), reportedUserId);
        if (hasOpenReport) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "You already have an open report pending review for this student.");
        }

        safetyRepository.createReport(reporter.getId(), reportedUserId, reason.trim(), trimmedDetails);

        // Rule 7: Freezes pending session credits between these users until admin resolution
        creditService.freezeForReportBetween(reporter.getId(), reportedUserId);

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "Your report has been submitted. Our safety team will review it promptly to keep our community safe.");
        return response;
    }

    // Blocks another student and cancels open swap requests and sessions between them.
    public Map<String, Object> blockUser(User blocker, Integer blockedId) {
        if (blockedId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid student ID to block is required.");
        }

        // Rule: Cannot block yourself
        if (blocker.getId().equals(blockedId)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "You cannot block yourself.");
        }

        // Verify target student exists
        User targetUser = userRepository.findById(blockedId);
        if (targetUser == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Student not found.");
        }

        // Check if already blocked
        boolean alreadyBlocked = safetyRepository.checkIsBlocked(blocker.getId(), blockedId);
        if (alreadyBlocked) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "You have already blocked this student.");
        }

        // 1. Insert block record
        safetyRepository.createBlock(blocker.getId(), blockedId);

        // 2. Edge Case Handling: Cancel any open swap proposals between the two users
        safetyRepository.cancelRequestsBetweenUsers(blocker.getId(), blockedId);

        // 3. Edge Case Handling: Cancel any open learning sessions and revoke video room tokens
        safetyRepository.cancelSessionsBetweenUsers(blocker.getId(), blockedId);

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "Student has been blocked. They will no longer appear in your search results, matches, or conversations.");
        return response;
    }

    // Unblocks a previously blocked user.
    public Map<String, Object> unblockUser(User blocker, Integer blockedId) {
        if (blockedId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid student ID is required.");
        }

        safetyRepository.removeBlock(blocker.getId(), blockedId);

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "Student has been unblocked.");
        return response;
    }

    // Retrieves all students blocked by the logged-in student.
    public Map<String, Object> getBlockedUsers(User blocker) {
        List<BlockedUser> blockedUsers = safetyRepository.getBlockedUsers(blocker.getId());

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("blockedUsers", blockedUsers);
        return response;
    }
}
