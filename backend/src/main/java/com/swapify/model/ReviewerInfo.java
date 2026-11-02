package com.swapify.model;

// Model class representing a reviewer's public identity.
public class ReviewerInfo {

    private Integer id;
    private String name;
    private String photoUrl;
    private String college;

    public ReviewerInfo() {
    }

    public ReviewerInfo(Integer id, String name, String photoUrl, String college) {
        this.id = id;
        this.name = name;
        this.photoUrl = photoUrl;
        this.college = college;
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

    public String getPhotoUrl() {
        return photoUrl;
    }

    public void setPhotoUrl(String photoUrl) {
        this.photoUrl = photoUrl;
    }

    public String getCollege() {
        return college;
    }

    public void setCollege(String college) {
        this.college = college;
    }
}
