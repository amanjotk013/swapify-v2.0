package com.swapify.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.sql.Timestamp;

// Model representing a platform achievement badge.
public class Badge {

    private Integer id;
    private String code;
    private String name;
    private String description;

    @JsonProperty("is_earned")
    private Boolean isEarned = false;

    @JsonProperty("earned_at")
    private Timestamp earnedAt;

    // Default constructor
    public Badge() {
    }

    public Badge(Integer id, String code, String name, String description) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.description = description;
    }

    // Getters and Setters
    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Boolean getIsEarned() {
        return isEarned;
    }

    public void setIsEarned(Boolean isEarned) {
        this.isEarned = isEarned;
    }

    public Timestamp getEarnedAt() {
        return earnedAt;
    }

    public void setEarnedAt(Timestamp earnedAt) {
        this.earnedAt = earnedAt;
    }
}
