package com.swapify.model;

import java.sql.Timestamp;

// Data model representing an AI Assistant conversation entry (user prompt or assistant reply).
public class AssistantMessage {

    private Integer id;
    private Integer userId;
    private String role; // 'user' or 'assistant'
    private String body;
    private Timestamp createdAt;

    // Default constructor
    public AssistantMessage() {
    }

    // Full constructor
    public AssistantMessage(Integer id, Integer userId, String role, String body, Timestamp createdAt) {
        this.id = id;
        this.userId = userId;
        this.role = role;
        this.body = body;
        this.createdAt = createdAt;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}
