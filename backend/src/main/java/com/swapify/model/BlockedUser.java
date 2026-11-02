package com.swapify.model;

import java.sql.Timestamp;

// Model class representing a blocked student record.
public class BlockedUser {

    private Integer blockId;
    private Integer id;
    private String name;
    private String college;
    private String city;
    private String photoUrl;
    private Timestamp blockedAt;

    public BlockedUser() {
    }

    public BlockedUser(Integer blockId, Integer id, String name, String college, String city, String photoUrl, Timestamp blockedAt) {
        this.blockId = blockId;
        this.id = id;
        this.name = name;
        this.college = college;
        this.city = city;
        this.photoUrl = photoUrl;
        this.blockedAt = blockedAt;
    }

    public Integer getBlockId() {
        return blockId;
    }

    public void setBlockId(Integer blockId) {
        this.blockId = blockId;
    }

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

    public String getCollege() {
        return college;
    }

    public void setCollege(String college) {
        this.college = college;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getPhotoUrl() {
        return photoUrl;
    }

    public void setPhotoUrl(String photoUrl) {
        this.photoUrl = photoUrl;
    }

    public Timestamp getBlockedAt() {
        return blockedAt;
    }

    public void setBlockedAt(Timestamp blockedAt) {
        this.blockedAt = blockedAt;
    }
}
