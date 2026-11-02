package com.swapify.repository;

import com.swapify.model.ReviewItem;
import com.swapify.model.ReviewerInfo;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Repository class handling database queries for ratings, feedback, and swap reviews.
// Replicates queries found in queries/reviewQueries.js.
@Repository
public class ReviewRepository {

    private final JdbcTemplate jdbcTemplate;

    // Constructor injection for Spring JdbcTemplate
    public ReviewRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Verifies that a session exists, is completed, and current user is one of the two participants.
    // Also computes reviewee_id (the partner to be reviewed).
    public Map<String, Object> verifySessionForReview(Integer reviewerId, Integer sessionId) {
        String sql = "SELECT s.id, s.request_id, s.status, s.scheduled_at, " +
                     "sr.sender_id, sr.receiver_id, " +
                     "CASE WHEN sr.sender_id = ? THEN sr.receiver_id ELSE sr.sender_id END AS reviewee_id " +
                     "FROM sessions s " +
                     "JOIN swap_requests sr ON s.request_id = sr.id " +
                     "WHERE s.id = ? AND (sr.sender_id = ? OR sr.receiver_id = ?) " +
                     "LIMIT 1";

        try {
            return jdbcTemplate.queryForMap(sql, reviewerId, sessionId, reviewerId, reviewerId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Checks whether a review already exists from this user for this session.
    public boolean checkExistingReview(Integer sessionId, Integer reviewerId) {
        String sql = "SELECT COUNT(*) FROM reviews " +
                     "WHERE session_id = ? AND reviewer_id = ?";

        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, sessionId, reviewerId);
        return count != null && count > 0;
    }

    // Inserts a new peer review and returns the newly generated review ID.
    public Integer createReview(Integer sessionId, Integer reviewerId, Integer revieweeId, int rating, String comment) {
        String sql = "INSERT INTO reviews (session_id, reviewer_id, reviewee_id, rating, comment) " +
                     "VALUES (?, ?, ?, ?, ?)";

        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, sessionId);
            ps.setInt(2, reviewerId);
            ps.setInt(3, revieweeId);
            ps.setInt(4, rating);
            ps.setString(5, comment);
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKey();
        if (key != null) {
            return key.intValue();
        }
        return null;
    }

    // Finds a review by its ID to check reviewer ownership and creation timestamp.
    public Map<String, Object> findReviewById(Integer reviewId) {
        String sql = "SELECT id, reviewer_id, created_at FROM reviews WHERE id = ?";

        try {
            return jdbcTemplate.queryForMap(sql, reviewId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Updates an existing review (rating and comment) within the 24-hour edit window.
    public int updateReview(int rating, String comment, Integer reviewId, Integer reviewerId) {
        String sql = "UPDATE reviews " +
                     "SET rating = ?, comment = ? " +
                     "WHERE id = ? AND reviewer_id = ?";

        return jdbcTemplate.update(sql, rating, comment, reviewId, reviewerId);
    }

    // Retrieves all public reviews left for a specific student, newest first.
    public List<ReviewItem> getUserReviews(Integer userId) {
        String sql = "SELECT " +
                     "  r.id, r.session_id, r.rating, r.comment, r.created_at, r.updated_at, " +
                     "  reviewer.id AS reviewer_id, reviewer.name AS reviewer_name, " +
                     "  reviewer.photo_url AS reviewer_photo, reviewer.college AS reviewer_college " +
                     "FROM reviews r " +
                     "JOIN users reviewer ON r.reviewer_id = reviewer.id " +
                     "WHERE r.reviewee_id = ? " +
                     "ORDER BY r.created_at DESC";

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            ReviewItem item = new ReviewItem();
            item.setId(rs.getInt("id"));
            item.setSessionId(rs.getInt("session_id"));
            item.setRating(rs.getInt("rating"));
            item.setComment(rs.getString("comment"));
            item.setCreatedAt(rs.getTimestamp("created_at"));
            item.setUpdatedAt(rs.getTimestamp("updated_at"));

            ReviewerInfo reviewer = new ReviewerInfo();
            reviewer.setId(rs.getInt("reviewer_id"));
            reviewer.setName(rs.getString("reviewer_name"));
            String photo = rs.getString("reviewer_photo");
            reviewer.setPhotoUrl(photo != null && !photo.trim().isEmpty() ? photo : "/images/default-avatar.png");
            reviewer.setCollege(rs.getString("reviewer_college"));

            item.setReviewer(reviewer);
            return item;
        }, userId);
    }

    // Aggregate rating statistics for a student (total reviews and average rating).
    public Map<String, Object> getUserRatingStats(Integer userId) {
        String sql = "SELECT " +
                     "  COUNT(*) AS total_reviews, " +
                     "  COALESCE(ROUND(AVG(rating), 1), 0) AS average_rating " +
                     "FROM reviews " +
                     "WHERE reviewee_id = ?";

        try {
            return jdbcTemplate.queryForMap(sql, userId);
        } catch (EmptyResultDataAccessException e) {
            Map<String, Object> empty = new HashMap<>();
            empty.put("total_reviews", 0);
            empty.put("average_rating", 0.0);
            return empty;
        }
    }

    // Counts the number of completed swaps for a student.
    public int countCompletedSwaps(Integer userId) {
        String sql = "SELECT COUNT(*) AS total_completed " +
                     "FROM swap_requests " +
                     "WHERE (sender_id = ? OR receiver_id = ?) AND status = 'completed'";

        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId, userId);
        if (count != null) {
            return count;
        }
        return 0;
    }
}
