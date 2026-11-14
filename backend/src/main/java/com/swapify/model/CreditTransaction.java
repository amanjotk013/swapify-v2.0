package com.swapify.model;

import java.sql.Timestamp;

// Immutable ledger row representing a credit movement, bonus, spend, or adjustment.
public class CreditTransaction {
    private int id;
    private int userId;
    private Integer sessionId;
    private String type;
    private int amount;
    private String status;
    private String reason;
    private Timestamp createdAt;
    private Timestamp releaseAt;

    public CreditTransaction() {}

    public CreditTransaction(int id, int userId, Integer sessionId, String type, int amount, String status, String reason, Timestamp createdAt, Timestamp releaseAt) {
        this.id = id;
        this.userId = userId;
        this.sessionId = sessionId;
        this.type = type;
        this.amount = amount;
        this.status = status;
        this.reason = reason;
        this.createdAt = createdAt;
        this.releaseAt = releaseAt;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public Integer getSessionId() {
        return sessionId;
    }

    public void setSessionId(Integer sessionId) {
        this.sessionId = sessionId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public int getAmount() {
        return amount;
    }

    public void setAmount(int amount) {
        this.amount = amount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getReleaseAt() {
        return releaseAt;
    }

    public void setReleaseAt(Timestamp releaseAt) {
        this.releaseAt = releaseAt;
    }
}
