package com.swapify.model;

import java.sql.Timestamp;

// Model class representing a review left for a student.
public class ReviewItem {

    private Integer id;
    private Integer sessionId;
    private int rating;
    private String comment;
    private Timestamp createdAt;
    private Timestamp updatedAt;
    private ReviewerInfo reviewer;

    public ReviewItem() {
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getSessionId() {
        return sessionId;
    }

    public void setSessionId(Integer sessionId) {
        this.sessionId = sessionId;
    }

    public int getRating() {
        return rating;
    }

    public void setRating(int rating) {
        this.rating = rating;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Timestamp updatedAt) {
        this.updatedAt = updatedAt;
    }

    public ReviewerInfo getReviewer() {
        return reviewer;
    }

    public void setReviewer(ReviewerInfo reviewer) {
        this.reviewer = reviewer;
    }
}
