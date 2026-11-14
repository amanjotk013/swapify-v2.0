package com.swapify.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

// Single central configuration class holding all Credit & Reward constants and parameters.
// Every number is centralized here so numbers can be adjusted without modifying business logic.
@Configuration
public class CreditConfig {

    // 1 credit represents 30 minutes of confirmed session duration
    @Value("${swapify.credits.minutes-per-credit:30}")
    public int minutesPerCredit = 30;

    // Capped maximum credits transferrable in a single session
    @Value("${swapify.credits.max-per-session:4}")
    public int maxCreditsPerSession = 4;

    // Initial bonus awarded immediately upon account signup
    @Value("${swapify.credits.signup-bonus:5}")
    public int signupBonus = 5;

    // One-time bonus awarded when profile is 100% complete and at least 1 teach skill is added
    @Value("${swapify.credits.profile-bonus:3}")
    public int profileBonus = 3;

    // Minimum debt floor: balance can drop to -2 via completed session deductions
    @Value("${swapify.credits.min-debt-limit:-2}")
    public int minDebtLimit = -2;

    // Balance threshold at or below which credit-costing requests are blocked
    @Value("${swapify.credits.spending-floor:0}")
    public int spendingFloor = 0;

    // Bonus credits for teaching an admin-designated in-demand skill
    @Value("${swapify.credits.demand-bonus:1}")
    public int demandBonus = 1;

    // Bonus credits awarded once per session for receiving a 5-star review
    @Value("${swapify.credits.review-bonus:1}")
    public int reviewBonus = 1;

    // Bonus credits awarded for completing the user's very first session as a teacher
    @Value("${swapify.credits.first-session-bonus:2}")
    public int firstSessionBonus = 2;

    // Maximum total credits a user can earn in a single calendar day
    @Value("${swapify.credits.max-earned-per-day:8}")
    public int maxEarnedPerDay = 8;

    // Maximum credited sessions allowed between the exact same pair of students in a 7-day rolling window
    @Value("${swapify.credits.max-pair-sessions-7-days:2}")
    public int maxPairSessions7Days = 2;

    // Threshold of session exchanges within 7 days that flags a student pair for admin inspection
    @Value("${swapify.credits.flag-pair-threshold-7-days:3}")
    public int flagPairThreshold7Days = 3;

    // Minimum minutes that must elapse between scheduled start and mutual completion
    @Value("${swapify.credits.min-session-elapsed-minutes:15}")
    public int minSessionElapsedMinutes = 15;

    // Hours earned credits remain in pending state before becoming available
    @Value("${swapify.credits.pending-release-hours:24}")
    public int pendingReleaseHours = 24;

    // Credit cost to activate 7-day profile search boost
    @Value("${swapify.credits.profile-boost-cost:5}")
    public int profileBoostCost = 5;

    // Number of days a profile boost remains active
    @Value("${swapify.credits.profile-boost-days:7}")
    public int profileBoostDays = 7;

    // Maximum open wanted board requests per student
    @Value("${swapify.credits.wanted-max-open:3}")
    public int wantedMaxOpen = 3;

    // Days before an open wanted post automatically expires
    @Value("${swapify.credits.wanted-expiry-days:14}")
    public int wantedExpiryDays = 14;

    // Low-balance threshold triggering assistance cards and wanted board links
    @Value("${swapify.credits.low-balance-threshold:2}")
    public int lowBalanceThreshold = 2;

    // Core platform rules disclaimer
    public static final String RULES_DISCLAIMER =
            "Credits are NOT money. They cannot be bought, sold, gifted or cashed out. Every skill is valued equally per minute.";
}
