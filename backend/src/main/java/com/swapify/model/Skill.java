package com.swapify.model;

import com.fasterxml.jackson.annotation.JsonProperty;

// Plain model class representing a master skill or user-suggested skill.
// Matches the "skills" table in the MySQL database.
public class Skill {

    private Integer id;
    private String name;

    @JsonProperty("category_id")
    private Integer categoryId;

    @JsonProperty("is_approved")
    private Boolean isApproved;

    @JsonProperty("suggested_by")
    private Integer suggestedBy;

    @JsonProperty("category_name")
    private String categoryName;

    @JsonProperty("is_in_demand")
    private Boolean isInDemand = false;

    @JsonProperty("wanted_count")
    private Integer wantedCount;

    // Default constructor
    public Skill() {
    }

    // Getters and Setters
    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Integer categoryId) {
        this.categoryId = categoryId;
    }

    public Boolean getIsApproved() {
        return isApproved;
    }

    public void setIsApproved(Boolean isApproved) {
        this.isApproved = isApproved;
    }

    public Integer getSuggestedBy() {
        return suggestedBy;
    }

    public void setSuggestedBy(Integer suggestedBy) {
        this.suggestedBy = suggestedBy;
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

    public Integer getWantedCount() {
        return wantedCount;
    }

    public void setWantedCount(Integer wantedCount) {
        this.wantedCount = wantedCount;
    }
}
