package com.swapify.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.sql.Timestamp;

// Plain model class representing a student's wanted post on the campus Wanted Board.
// Matches the "wanted_posts" table in MySQL.
public class WantedPost {

    private Integer id;

    @JsonProperty("user_id")
    private Integer userId;

    @JsonProperty("skill_id")
    private Integer skillId;

    private String note;
    private String status; // 'open', 'closed', 'expired'

    @JsonProperty("created_at")
    private Timestamp createdAt;

    @JsonProperty("expires_at")
    private Timestamp expiresAt;

    // Joined public user display fields
    @JsonProperty("user_name")
    private String userName;

    @JsonProperty("user_college")
    private String userCollege;

    @JsonProperty("user_city")
    private String userCity;

    @JsonProperty("user_photo")
    private String userPhoto;

    // Joined skill fields
    @JsonProperty("skill_name")
    private String skillName;

    @JsonProperty("category_id")
    private Integer categoryId;

    @JsonProperty("category_name")
    private String categoryName;

    @JsonProperty("is_in_demand")
    private Boolean isInDemand;

    // Default constructor
    public WantedPost() {
    }

    // Getters and Setters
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

    public Integer getSkillId() {
        return skillId;
    }

    public void setSkillId(Integer skillId) {
        this.skillId = skillId;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Timestamp expiresAt) {
        this.expiresAt = expiresAt;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getUserCollege() {
        return userCollege;
    }

    public void setUserCollege(String userCollege) {
        this.userCollege = userCollege;
    }

    public String getUserCity() {
        return userCity;
    }

    public void setUserCity(String userCity) {
        this.userCity = userCity;
    }

    public String getUserPhoto() {
        return userPhoto;
    }

    public void setUserPhoto(String userPhoto) {
        this.userPhoto = userPhoto;
    }

    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String skillName) {
        this.skillName = skillName;
    }

    public Integer getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Integer categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public Boolean getIsInDemand() {
        return isInDemand;
    }

    public void setIsInDemand(Boolean isInDemand) {
        this.isInDemand = isInDemand;
    }
}
