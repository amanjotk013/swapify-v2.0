package com.swapify.service;

import com.swapify.config.CreditConfig;
import com.swapify.exception.CustomApiException;
import com.swapify.model.User;
import com.swapify.model.WantedPost;
import com.swapify.repository.SkillRepository;
import com.swapify.repository.WantedRepository;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Service handling business logic, validation, and anti-spam constraints for the campus Wanted Board.
@Service
public class WantedService {

    private final WantedRepository wantedRepository;
    private final SkillRepository skillRepository;
    private final CreditConfig creditConfig;
    private final AuthHelper authHelper;

    public WantedService(WantedRepository wantedRepository,
                         SkillRepository skillRepository,
                         CreditConfig creditConfig,
                         AuthHelper authHelper) {
        this.wantedRepository = wantedRepository;
        this.skillRepository = skillRepository;
        this.creditConfig = creditConfig;
        this.authHelper = authHelper;
    }

    // Publishes a new wanted post for a skill the student wants to learn
    public Map<String, Object> createPost(Map<String, Object> body, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        Object rawSkillId = body.get("skill_id");
        if (rawSkillId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Please select the skill you want to learn.");
        }

        int skillId;
        try {
            skillId = Integer.parseInt(rawSkillId.toString().trim());
        } catch (NumberFormatException e) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Invalid skill selected.");
        }

        String note = body.get("note") != null ? body.get("note").toString().trim() : "";
        if (note.isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Please enter a brief note describing what you want to learn.");
        }

        if (note.length() > 200) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Note cannot exceed 200 characters.");
        }

        // Rule: Max 3 open wanted posts per user
        int openPosts = wantedRepository.countOpenPostsByUser(user.getId());
        if (openPosts >= creditConfig.wantedMaxOpen) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST,
                    "Limit reached: You can have at most " + creditConfig.wantedMaxOpen + " active open wanted posts. Please close an existing post before creating a new one.");
        }

        // Auto-expires after 14 days (from CreditConfig)
        Timestamp expiresAt = Timestamp.from(Instant.now().plus(creditConfig.wantedExpiryDays, ChronoUnit.DAYS));

        int postId = wantedRepository.createPost(user.getId(), skillId, note, expiresAt);
        WantedPost created = wantedRepository.findById(postId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Wanted post published to campus board!");
        result.put("post", created);
        return result;
    }

    // Retrieves paginated list of wanted posts with filtering
    public Map<String, Object> getWantedPosts(String search,
                                            Integer categoryId,
                                            Integer skillId,
                                            String status,
                                            Boolean myPosts,
                                            Integer pageParam,
                                            Integer limitParam,
                                            HttpServletRequest request) {
        User currentUser = authHelper.getOptionalUser(request);
        Integer userIdFilter = null;

        if (Boolean.TRUE.equals(myPosts)) {
            if (currentUser == null) {
                throw new CustomApiException(HttpStatus.UNAUTHORIZED, "Please log in to view your wanted posts.");
            }
            userIdFilter = currentUser.getId();
        }

        int page = (pageParam != null && pageParam > 0) ? pageParam : 1;
        int limit = (limitParam != null && limitParam > 0) ? limitParam : 12;
        int offset = (page - 1) * limit;

        String effectiveStatus = (status != null && !status.trim().isEmpty()) ? status.trim() : "open";
        if (Boolean.TRUE.equals(myPosts) && (status == null || status.trim().isEmpty())) {
            effectiveStatus = "all"; // Show open, closed, and expired for "my posts" tab
        }

        List<WantedPost> posts = wantedRepository.getPosts(search, categoryId, skillId, effectiveStatus, userIdFilter, limit, offset);
        int totalCount = wantedRepository.countPosts(search, categoryId, skillId, effectiveStatus, userIdFilter);
        int totalPages = (int) Math.ceil((double) totalCount / limit);
        if (totalPages < 1) totalPages = 1;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("page", page);
        result.put("totalPages", totalPages);
        result.put("totalCount", totalCount);
        result.put("limit", limit);
        result.put("posts", posts);
        return result;
    }

    // Closes a wanted post (owner or administrator)
    public Map<String, Object> closePost(int postId, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        WantedPost post = wantedRepository.findById(postId);

        if (post == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Wanted post not found.");
        }

        boolean isAdmin = "admin".equalsIgnoreCase(user.getRole());
        if (!post.getUserId().equals(user.getId()) && !isAdmin) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You do not have permission to close this post.");
        }

        if ("closed".equalsIgnoreCase(post.getStatus())) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("message", "Wanted post is already closed.");
            return result;
        }

        if (isAdmin && !post.getUserId().equals(user.getId())) {
            wantedRepository.closePostAdmin(postId);
        } else {
            wantedRepository.closePost(postId, user.getId());
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Wanted post closed successfully.");
        return result;
    }

    // Deletes a wanted post (owner or administrator)
    public Map<String, Object> deletePost(int postId, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        WantedPost post = wantedRepository.findById(postId);

        if (post == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Wanted post not found.");
        }

        boolean isAdmin = "admin".equalsIgnoreCase(user.getRole());
        if (!post.getUserId().equals(user.getId()) && !isAdmin) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You do not have permission to delete this post.");
        }

        wantedRepository.deletePost(postId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Wanted post deleted successfully.");
        return result;
    }
}
