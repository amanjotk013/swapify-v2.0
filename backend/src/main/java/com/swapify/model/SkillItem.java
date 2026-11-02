package com.swapify.model;

import com.fasterxml.jackson.annotation.JsonProperty;

// Plain model class representing a skill in a user's teaching or learning list.
public class SkillItem {

    private Integer id;

    @JsonProperty("skill_id")
    private Integer skillId;

    @JsonProperty("skill_name")
    private String skillName;

    private String name;
    private String type;
    private String level;
    private String description;

    @JsonProperty("category_name")
    private String categoryName;

    public SkillItem() {
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getSkillId() {
        return skillId;
    }

    public void setSkillId(Integer skillId) {
        this.skillId = skillId;
    }

    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String skillName) {
        this.skillName = skillName;
        this.name = skillName;
    }

    public String getName() {
        return name != null ? name : skillName;
    }

    public void setName(String name) {
        this.name = name;
        this.skillName = name;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getLevel() {
        return level;
    }

    public void setLevel(String level) {
        this.level = level;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }
}
