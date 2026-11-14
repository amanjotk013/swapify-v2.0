package com.swapify.service;

import com.swapify.exception.CustomApiException;
import com.swapify.model.*;
import com.swapify.repository.UserRepository;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.*;

// Service containing profile retrieval, updates, photo uploads, and public profile view.
// Matches the functionality of controllers/profileController.js in Node.js.
@Service
public class ProfileService {

    private static final int MAX_BIO_LENGTH = 300;
    private static final long MAX_PHOTO_SIZE = 2 * 1024 * 1024L; // 2 MB
    private static final Set<String> ALLOWED_EXTENSIONS = new HashSet<>(Arrays.asList(".jpg", ".jpeg", ".png"));
    private static final Set<String> ALLOWED_MIME_TYPES = new HashSet<>(Arrays.asList("image/jpeg", "image/png", "image/jpg"));
    private static final Set<String> VALID_MEETING_MODES = new HashSet<>(Arrays.asList("online", "in_person", "both"));

    private final UserRepository userRepository;
    private final AuthService authService;
    private final AuthHelper authHelper;
    private final CreditService creditService;
    private final RewardService rewardService;

    // Constructor injection for dependencies
    public ProfileService(UserRepository userRepository,
                          AuthService authService,
                          AuthHelper authHelper,
                          CreditService creditService,
                          RewardService rewardService) {
        this.userRepository = userRepository;
        this.authService = authService;
        this.authHelper = authHelper;
        this.creditService = creditService;
        this.rewardService = rewardService;
    }

    // Retrieves the private profile of the currently logged-in user.
    public Map<String, Object> getMyProfile(HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        Completeness completeness = authService.calculateCompleteness(user);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("profile", user);
        result.put("completeness", completeness);
        result.put("level", rewardService.getUserLevel(user.getId()));
        result.put("badges", rewardService.getUserBadgesWithStatus(user.getId()));
        return result;
    }

    // Updates the profile fields of the currently logged-in user.
    public Map<String, Object> updateMyProfile(Map<String, String> requestBody, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        String name = requestBody.get("name") != null ? requestBody.get("name").trim() : "";
        String bio = requestBody.get("bio") != null ? requestBody.get("bio").trim() : null;
        String college = requestBody.get("college") != null ? requestBody.get("college").trim() : null;
        String city = requestBody.get("city") != null ? requestBody.get("city").trim() : null;
        String availability = requestBody.get("availability") != null ? requestBody.get("availability").trim() : null;
        String meetingMode = requestBody.get("meeting_mode") != null ? requestBody.get("meeting_mode").trim() : "both";

        // Validate name minimum length
        if (name.length() < 2) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Name is required (minimum 2 characters).");
        }

        // Validate bio maximum length
        if (bio != null && bio.length() > MAX_BIO_LENGTH) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Bio cannot exceed " + MAX_BIO_LENGTH + " characters.");
        }

        // Validate meeting mode value
        if (!VALID_MEETING_MODES.contains(meetingMode)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Invalid meeting mode. Must be online, in_person, or both.");
        }

        // Update profile in database
        userRepository.updateProfile(user.getId(), name, bio, college, city, availability, meetingMode);

        // Fetch updated record and recalculate completeness
        User updatedUser = userRepository.findById(user.getId());
        Completeness completeness = authService.calculateCompleteness(updatedUser);

        // Evaluate profile completion bonus (+3 credits)
        if (completeness.getPercentage() >= 100) {
            creditService.grantProfileBonus(user.getId());
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Profile updated successfully!");
        result.put("profile", updatedUser);
        result.put("completeness", completeness);
        return result;
    }

    // Handles avatar photo upload (validates 2 MB limit, jpg/png format, and saves to /uploads).
    public Map<String, Object> uploadPhoto(MultipartFile file, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        if (file == null || file.isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Please select an image file to upload.");
        }

        // Check file size (max 2 MB)
        if (file.getSize() > MAX_PHOTO_SIZE) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Profile photo is too large. Maximum size allowed is 2 MB.");
        }

        // Validate file extension and MIME type
        String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "";
        String ext = "";
        int dotIndex = originalFilename.lastIndexOf('.');
        if (dotIndex >= 0) {
            ext = originalFilename.substring(dotIndex).toLowerCase();
        }

        String mimeType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";

        if (!ALLOWED_EXTENSIONS.contains(ext) || !ALLOWED_MIME_TYPES.contains(mimeType)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Invalid file type. Only JPG, JPEG, and PNG images are allowed.");
        }

        // Ensure the uploads directory exists on disk in the application root
        File uploadsDir = new File(System.getProperty("user.dir"), "uploads");
        if (!uploadsDir.exists()) {
            uploadsDir.mkdirs();
        }

        // Generate safe unique filename: avatar-<userId>-<timestamp>.<ext>
        String safeFilename = "avatar-" + user.getId() + "-" + System.currentTimeMillis() + ext;
        File destination = new File(uploadsDir, safeFilename);

        try {
            // Save file to disk using standard Java NIO
            java.nio.file.Files.copy(file.getInputStream(), destination.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new CustomApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save uploaded photo: " + e.getMessage());
        }

        String photoUrl = "/uploads/" + safeFilename;

        // Save new photo URL in database
        userRepository.updatePhoto(user.getId(), photoUrl);

        // Recalculate completeness
        User updatedUser = userRepository.findById(user.getId());
        Completeness completeness = authService.calculateCompleteness(updatedUser);

        // Evaluate profile completion bonus (+3 credits)
        if (completeness.getPercentage() >= 100) {
            creditService.grantProfileBonus(user.getId());
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Profile photo uploaded successfully!");
        result.put("photo_url", photoUrl);
        result.put("completeness", completeness);
        return result;
    }

    // Retrieves another student's public profile (never exposes email or password).
    public Map<String, Object> getPublicProfile(int targetUserId) {
        User publicUser = userRepository.findPublicById(targetUserId);

        if (publicUser == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "User not found or account is currently inactive.");
        }

        // Fetch skills taught and wanted
        List<SkillItem> allSkills = userRepository.getUserSkills(targetUserId);
        List<SkillItem> teachingSkills = new ArrayList<>();
        List<SkillItem> learningSkills = new ArrayList<>();

        for (SkillItem skill : allSkills) {
            if ("teach".equalsIgnoreCase(skill.getType())) {
                teachingSkills.add(skill);
            } else if ("learn".equalsIgnoreCase(skill.getType())) {
                learningSkills.add(skill);
            }
        }

        // Fetch review statistics and completed swap count
        Map<String, Object> ratingStats = userRepository.getUserRatingStats(targetUserId);
        int completedSwaps = userRepository.countCompletedSwaps(targetUserId);
        List<ReviewItem> reviews = userRepository.getUserReviews(targetUserId);

        // Build the public user map with identical JSON shape to Node.js
        Map<String, Object> userMap = new LinkedHashMap<>();
        userMap.put("id", publicUser.getId());
        userMap.put("name", publicUser.getName());
        userMap.put("college", publicUser.getCollege());
        userMap.put("city", publicUser.getCity());
        userMap.put("bio", publicUser.getBio());
        userMap.put("photo_url", publicUser.getPhotoUrl());
        userMap.put("availability", publicUser.getAvailability());
        userMap.put("meeting_mode", publicUser.getMeetingMode());
        userMap.put("created_at", publicUser.getCreatedAt());
        userMap.put("teachingSkills", teachingSkills);
        userMap.put("learningSkills", learningSkills);
        userMap.put("rating", ratingStats);
        userMap.put("completedSwaps", completedSwaps);
        userMap.put("reviews", reviews);
        userMap.put("level", rewardService.getUserLevel(targetUserId));
        userMap.put("badges", rewardService.getUserBadgesWithStatus(targetUserId));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("user", userMap);
        return result;
    }
}
