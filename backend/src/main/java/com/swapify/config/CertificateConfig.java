package com.swapify.config;

import org.springframework.stereotype.Component;

// Central configuration for course learning plans and completion certificates.
// Keeps all business rules and validation thresholds in one single place.
@Component
public class CertificateConfig {

    // Minimum completed sessions required to certify a course
    public int minCompletedSessions = 3;

    // Minimum planned sessions allowed in a learning plan
    public int minPlannedSessions = 3;

    // Maximum planned sessions allowed in a learning plan
    public int maxPlannedSessions = 10;

    // Minimum total confirmed duration minutes required for certification (2 hours)
    public int minTotalMinutes = 120;

    // Maximum character length for a learning plan goal line
    public int maxGoalLength = 150;

    // Maximum character length for topics covered summary
    public int maxTopicsCoveredLength = 200;

    // Minimum and maximum character length for recipient display name
    public int minDisplayNameLength = 2;
    public int maxDisplayNameLength = 60;

    // Rate limit for public verification endpoint (requests per minute per IP)
    public int verifyRateLimitPerMinute = 30;

    // Forbidden keywords in certificate recipient display names
    public static final String[] FORBIDDEN_NAME_KEYWORDS = {
            "admin", "administrator", "swapify", "official", "support", "moderator", "staff", "root", "system"
    };

    // Offensive words list for server-side name validation
    public static final String[] OFFENSIVE_WORDS = {
            "abuse", "asshole", "bastard", "bitch", "crap", "damn", "dick", "idiot", "nigger", "porn", "sex", "slut", "whore"
    };
}
