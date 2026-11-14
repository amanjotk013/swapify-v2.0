package com.swapify.model;

import java.sql.Timestamp;

// Data model representing student AI assistant preferences and persona settings.
public class AssistantSettings {

    private Integer userId;
    private String botName;
    private String tone;
    private String language;
    private String replyLength;
    private String userNote;
    private Timestamp updatedAt;

    // Default constructor
    public AssistantSettings() {
    }

    // Full constructor
    public AssistantSettings(Integer userId, String botName, String tone, String language, String replyLength, String userNote, Timestamp updatedAt) {
        this.userId = userId;
        this.botName = botName;
        this.tone = tone;
        this.language = language;
        this.replyLength = replyLength;
        this.userNote = userNote;
        this.updatedAt = updatedAt;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getBotName() {
        return botName;
    }

    public void setBotName(String botName) {
        this.botName = botName;
    }

    public String getTone() {
        return tone;
    }

    public void setTone(String tone) {
        this.tone = tone;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getReplyLength() {
        return replyLength;
    }

    public void setReplyLength(String replyLength) {
        this.replyLength = replyLength;
    }

    public String getUserNote() {
        return userNote;
    }

    public void setUserNote(String userNote) {
        this.userNote = userNote;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Timestamp updatedAt) {
        this.updatedAt = updatedAt;
    }
}
