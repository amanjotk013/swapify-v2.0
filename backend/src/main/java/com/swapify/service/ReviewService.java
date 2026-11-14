package com.swapify.service;

import com.swapify.exception.CustomApiException;
import com.swapify.model.ReviewItem;
import com.swapify.model.User;
import com.swapify.repository.NotificationRepository;
import com.swapify.repository.ReviewRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Service class handling ratings, reviews, feedback submission, 24-hour edit windows, and profile review queries.
// Replicates business rules from controllers/reviewController.js in Node.js.
@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final NotificationRepository notificationRepository;
    private final CreditService creditService;
    private final com.swapify.config.CreditConfig creditConfig;
    private final RewardService rewardService;

    // Constructor injection
    public ReviewService(ReviewRepository reviewRepository,
                         NotificationRepository notificationRepository,
                         CreditService creditService,
                         com.swapify.config.CreditConfig creditConfig,
                         RewardService rewardService) {
        this.reviewRepository = reviewRepository;
        this.notificationRepository = notificationRepository;
        this.creditService = creditService;
        this.creditConfig = creditConfig;
        this.rewardService = rewardService;
    }

    // Submits a 1-to-5 star rating and feedback comment for a completed session.
    public Map<String, Object> createReview(User reviewer, Integer sessionId, Integer rating, String comment) {
        if (sessionId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid session ID is required.");
        }

        if (rating == null || rating < 1 || rating > 5) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Rating must be an integer between 1 and 5 stars.");
        }

        String trimmedComment = comment != null ? comment.trim() : "";
        if (trimmedComment.length() > 300) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Review comment cannot exceed 300 characters.");
        }

        // Security Gate 1: Session must exist, user must participate, and status must be 'completed'
        Map<String, Object> session = reviewRepository.verifySessionForReview(reviewer.getId(), sessionId);
        if (session == null) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not authorized to review this session.");
        }

        String status = (String) session.get("status");
        if (!"completed".equalsIgnoreCase(status)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST,
                    "Reviews can only be submitted after the learning session has been marked as completed by both participants.");
        }

        Integer revieweeId = ((Number) session.get("reviewee_id")).intValue();

        // Security Gate 2: Enforce one review per person per session
        boolean alreadyReviewed = reviewRepository.checkExistingReview(sessionId, reviewer.getId());
        if (alreadyReviewed) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST,
                    "You have already submitted a review for this session. Only one review per participant is permitted.");
        }

        // Persist review to database
        Integer reviewId = reviewRepository.createReview(sessionId, reviewer.getId(), revieweeId, rating, trimmedComment);

        // Rule 8: 5-star review bonus (+1 credit pending 24hr, once per session)
        if (rating == 5) {
            creditService.awardBonus(revieweeId, sessionId, "review_bonus", creditConfig.reviewBonus, "5-star review bonus for session #" + sessionId);
        }

        // Check and award badges (e.g. high_five)
        try {
            rewardService.checkAndAwardBadges(revieweeId);
        } catch (Exception ignored) {
        }

        // Send in-app notification to reviewee
        String shortComment = trimmedComment.length() > 30 ? trimmedComment.substring(0, 27) + "..." : trimmedComment;
        String notifText = reviewer.getName() + " left you a " + rating + "-star review: \"" + shortComment + "\"";
        notificationRepository.insertNotification(revieweeId, "new_review", notifText, "/profile/" + revieweeId);

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "Review submitted successfully! Thank you for helping build trust in our community.");
        response.put("reviewId", reviewId);
        return response;
    }

    // Edits an existing review if within the 24-hour window.
    public Map<String, Object> updateReview(User reviewer, Integer reviewId, Integer rating, String comment) {
        if (reviewId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Invalid review ID provided.");
        }

        if (rating == null || rating < 1 || rating > 5) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Rating must be an integer between 1 and 5 stars.");
        }

        String trimmedComment = comment != null ? comment.trim() : "";
        if (trimmedComment.length() > 300) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Review comment cannot exceed 300 characters.");
        }

        // Fetch review to check ownership and creation time
        Map<String, Object> review = reviewRepository.findReviewById(reviewId);
        if (review == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Review not found.");
        }

        Integer ownerId = ((Number) review.get("reviewer_id")).intValue();
        if (!reviewer.getId().equals(ownerId)) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not authorized to edit this review.");
        }

        // Rule: Cannot be edited after 24 hours
        Timestamp createdAt = (Timestamp) review.get("created_at");
        long elapsedMs = System.currentTimeMillis() - createdAt.getTime();
        long twentyFourHoursMs = 24 * 60 * 60 * 1000L;

        if (elapsedMs > twentyFourHoursMs) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Reviews cannot be edited after 24 hours have passed.");
        }

        reviewRepository.updateReview(rating, trimmedComment, reviewId, reviewer.getId());

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "Review updated successfully.");
        return response;
    }

    // Retrieves all public reviews and rating statistics for a student.
    public Map<String, Object> getUserReviews(Integer targetUserId) {
        if (targetUserId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Invalid user ID provided.");
        }

        List<ReviewItem> reviews = reviewRepository.getUserReviews(targetUserId);
        Map<String, Object> ratingStats = reviewRepository.getUserRatingStats(targetUserId);
        int completedSwaps = reviewRepository.countCompletedSwaps(targetUserId);

        double avgRating = 0.0;
        int totalReviews = 0;

        if (ratingStats != null) {
            Object avgObj = ratingStats.get("average_rating");
            if (avgObj != null) {
                avgRating = ((Number) avgObj).doubleValue();
            }
            Object countObj = ratingStats.get("total_reviews");
            if (countObj != null) {
                totalReviews = ((Number) countObj).intValue();
            }
        }

        Map<String, Object> stats = new HashMap<>();
        stats.put("averageRating", avgRating);
        stats.put("totalReviews", totalReviews);
        stats.put("completedSwaps", completedSwaps);

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("stats", stats);
        response.put("reviews", reviews);
        return response;
    }
}
