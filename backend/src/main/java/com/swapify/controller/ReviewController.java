package com.swapify.controller;

import com.swapify.model.User;
import com.swapify.service.ReviewService;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// REST Controller exposing peer review submission, 24-hour edits, and public profile rating stats.
// Matches routes/reviewRoutes.js in Node.js.
@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewService reviewService;
    private final AuthHelper authHelper;

    // Constructor injection
    public ReviewController(ReviewService reviewService, AuthHelper authHelper) {
        this.reviewService = reviewService;
        this.authHelper = authHelper;
    }

    // POST /api/reviews - Submits a 1-to-5 star rating and comment for a completed session
    @PostMapping
    public ResponseEntity<Map<String, Object>> createReview(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        Integer sessionId = null;
        Integer rating = null;
        String comment = null;

        if (body != null) {
            Object sObj = body.get("session_id");
            if (sObj instanceof Number) {
                sessionId = ((Number) sObj).intValue();
            } else if (sObj instanceof String) {
                try {
                    sessionId = Integer.parseInt((String) sObj);
                } catch (NumberFormatException ignored) {}
            }

            Object rObj = body.get("rating");
            if (rObj instanceof Number) {
                rating = ((Number) rObj).intValue();
            } else if (rObj instanceof String) {
                try {
                    rating = Integer.parseInt((String) rObj);
                } catch (NumberFormatException ignored) {}
            }

            comment = (String) body.get("comment");
        }

        Map<String, Object> result = reviewService.createReview(user, sessionId, rating, comment);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    // PUT /api/reviews/{id} - Edits an existing review within 24 hours
    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateReview(
            @PathVariable("id") Integer id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        Integer rating = null;
        String comment = null;

        if (body != null) {
            Object rObj = body.get("rating");
            if (rObj instanceof Number) {
                rating = ((Number) rObj).intValue();
            } else if (rObj instanceof String) {
                try {
                    rating = Integer.parseInt((String) rObj);
                } catch (NumberFormatException ignored) {}
            }

            comment = (String) body.get("comment");
        }

        Map<String, Object> result = reviewService.updateReview(user, id, rating, comment);
        return ResponseEntity.ok(result);
    }

    // GET /api/reviews/user/{id} - Retrieves public reviews and aggregate rating stats for a student
    @GetMapping("/user/{id}")
    public ResponseEntity<Map<String, Object>> getUserReviews(@PathVariable("id") Integer id) {
        Map<String, Object> result = reviewService.getUserReviews(id);
        return ResponseEntity.ok(result);
    }
}
