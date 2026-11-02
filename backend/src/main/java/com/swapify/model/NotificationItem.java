package com.swapify.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.sql.Timestamp;

// Model class representing an in-app notification for a student.
public class NotificationItem {

    private Integer id;
    private String type;
    private String text;
    private String link;
    private boolean isRead;
    private Timestamp createdAt;

    public NotificationItem() {
    }

    public NotificationItem(Integer id, String type, String text, String link, boolean isRead, Timestamp createdAt) {
        this.id = id;
        this.type = type;
        this.text = text;
        this.link = link;
        this.isRead = isRead;
        this.createdAt = createdAt;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public String getLink() {
        return link;
    }

    public void setLink(String link) {
        this.link = link;
    }

    @JsonProperty("isRead")
    public boolean isRead() {
        return isRead;
    }

    @JsonProperty("isRead")
    public void setRead(boolean isRead) {
        this.isRead = isRead;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}
