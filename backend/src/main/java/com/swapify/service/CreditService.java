package com.swapify.service;

import com.swapify.config.CreditConfig;
import com.swapify.exception.CustomApiException;
import com.swapify.model.Completeness;
import com.swapify.model.CreditBalance;
import com.swapify.model.CreditTransaction;
import com.swapify.model.User;
import com.swapify.repository.CreditRepository;
import com.swapify.repository.NotificationRepository;
import com.swapify.repository.UserRepository;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Single authoritative credit management service.
// Enforces that every balance change is recorded in the append-only ledger within a locked transaction.
@Service
public class CreditService {

    private final CreditRepository creditRepository;
    private final CreditConfig creditConfig;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;
    private final JdbcTemplate jdbcTemplate;
    private final RewardService rewardService;

    public CreditService(CreditRepository creditRepository,
                         CreditConfig creditConfig,
                         UserRepository userRepository,
                         NotificationRepository notificationRepository,
                         JdbcTemplate jdbcTemplate,
                         RewardService rewardService) {
        this.creditRepository = creditRepository;
        this.creditConfig = creditConfig;
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.rewardService = rewardService;
    }

    // 1. Returns current available and pending balances for a user.
    public CreditBalance getBalance(int userId) {
        // Ensure student has received their initial signup bonus
        if (!creditRepository.hasTransactionType(userId, "signup_bonus")) {
            try {
                grantSignupBonus(userId);
            } catch (Exception ignored) {
            }
        }
        // Ensure student has received profile completion bonus if eligible
        if (!creditRepository.hasTransactionType(userId, "profile_bonus")) {
            try {
                grantProfileBonus(userId);
            } catch (Exception ignored) {
            }
        }
        return creditRepository.getOrCreateAccount(userId);
    }

    // 2. Checks whether a user can afford a credit cost without violating spending limits.
    // Users at or below 0 available credits cannot initiate requests that cost credits.
    public boolean canAfford(int userId, int cost) {
        if (cost <= 0) return true;
        CreditBalance balance = creditRepository.getOrCreateAccount(userId);
        return balance.getAvailableBalance() > creditConfig.spendingFloor &&
               balance.getAvailableBalance() >= cost;
    }

    // 3. Grants the initial signup bonus (5 credits) once per user account.
    @Transactional
    public void grantSignupBonus(int userId) {
        creditRepository.lockAccountForUpdate(userId);

        if (creditRepository.hasTransactionType(userId, "signup_bonus")) {
            return; // Idempotent: signup bonus already granted
        }

        int amount = creditConfig.signupBonus;
        creditRepository.updateBalances(userId, amount, 0);
        creditRepository.insertTransaction(
                userId,
                null,
                "signup_bonus",
                amount,
                "available",
                "Welcome bonus on account registration",
                null
        );

        // In-app notification for starting credits
        String notifMsg = "Welcome to Swapify! You received " + amount + " starting credits to begin learning.";
        notificationRepository.insertNotification(userId, "signup_bonus", notifMsg, "/wallet");
    }

    // 4. Grants profile completion bonus (+3 credits) when profile reaches 100% and has a teach skill.
    @Transactional
    public void grantProfileBonus(int userId) {
        creditRepository.lockAccountForUpdate(userId);

        if (creditRepository.hasTransactionType(userId, "profile_bonus")) {
            return; // Idempotent: profile bonus is strictly once-only per user
        }

        User user = userRepository.findById(userId);
        if (user == null) return;

        Completeness completeness = AuthService.calculateCompleteness(user);
        int teachCount = creditRepository.countTeachSkills(userId);

        if (completeness.getPercentage() >= 100 && teachCount >= 1) {
            int amount = creditConfig.profileBonus;
            creditRepository.updateBalances(userId, amount, 0);
            creditRepository.insertTransaction(
                    userId,
                    null,
                    "profile_bonus",
                    amount,
                    "available",
                    "One-time reward for 100% complete profile and teaching skill",
                    null
            );

            // In-app notification for profile bonus
            String notifMsg = "🎉 Profile 100% complete bonus! You earned +" + amount + " credits.";
            notificationRepository.insertNotification(userId, "bonus_awarded", notifMsg, "/wallet");
        }
    }

    private Instant toInstant(Object obj) {
        if (obj == null) return null;
        if (obj instanceof Timestamp) {
            return ((Timestamp) obj).toInstant();
        }
        if (obj instanceof java.time.LocalDateTime) {
            return ((java.time.LocalDateTime) obj).atZone(java.time.ZoneId.systemDefault()).toInstant();
        }
        if (obj instanceof java.util.Date) {
            return ((java.util.Date) obj).toInstant();
        }
        return null;
    }

    // 5. Dual completion credit settlement.
    // Transports credits from learner to teacher, enforces daily earning caps, pair limits,
    // and anti-cheating checks (e.g. 15-min elapsed requirement and safety checks).
    @Transactional
    public Map<String, Object> completeSessionTransfer(int sessionId) {
        Map<String, Object> result = new LinkedHashMap<>();

        // Query session, swap request, and duration details
        String sessionSql = "SELECT s.id, s.request_id, s.creator_id, s.scheduled_at, s.duration_minutes, " +
                            "r.sender_id, r.receiver_id, r.skill_wanted_id, r.skill_offered_id, " +
                            "u1.name AS sender_name, u2.name AS receiver_name " +
                            "FROM sessions s " +
                            "JOIN swap_requests r ON s.request_id = r.id " +
                            "JOIN users u1 ON r.sender_id = u1.id " +
                            "JOIN users u2 ON r.receiver_id = u2.id " +
                            "WHERE s.id = ?";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sessionSql, sessionId);
        if (rows.isEmpty()) {
            result.put("status", "NOT_FOUND");
            result.put("message", "Session not found.");
            return result;
        }
        Map<String, Object> sessionData = rows.get(0);

        int senderId = (Integer) sessionData.get("sender_id");
        int receiverId = (Integer) sessionData.get("receiver_id");
        String senderName = (String) sessionData.get("sender_name");
        String receiverName = (String) sessionData.get("receiver_name");
        Integer skillOfferedId = (Integer) sessionData.get("skill_offered_id");
        int durationMinutes = sessionData.get("duration_minutes") != null ? (Integer) sessionData.get("duration_minutes") : 60;
        Instant scheduledInstant = toInstant(sessionData.get("scheduled_at"));

        // Determine learner and teacher roles:
        // In a 2-way swap, transfers cancel out.
        // In a 1-way session, the participant teaching skill_wanted is the teacher.
        int skillWantedId = (Integer) sessionData.get("skill_wanted_id");
        String checkReceiverTeachesSql = "SELECT COUNT(*) FROM user_skills WHERE user_id = ? AND skill_id = ? AND type = 'teach'";
        Integer receiverTeachCount = jdbcTemplate.queryForObject(checkReceiverTeachesSql, Integer.class, receiverId, skillWantedId);
        boolean receiverTeaches = receiverTeachCount != null && receiverTeachCount > 0;

        int learnerId = receiverTeaches ? senderId : receiverId;
        int teacherId = receiverTeaches ? receiverId : senderId;
        String learnerName = receiverTeaches ? senderName : receiverName;
        String teacherName = receiverTeaches ? receiverName : senderName;
        boolean isMutualSwap = skillOfferedId != null;

        result.put("sessionId", sessionId);
        result.put("learnerId", learnerId);
        result.put("teacherId", teacherId);
        result.put("learnerName", learnerName);
        result.put("teacherName", teacherName);
        result.put("isMutualSwap", isMutualSwap);

        // Lock both user accounts in consistent order to prevent deadlocks
        int firstLock = Math.min(learnerId, teacherId);
        int secondLock = Math.max(learnerId, teacherId);
        creditRepository.lockAccountForUpdate(firstLock);
        creditRepository.lockAccountForUpdate(secondLock);

        // Check if session transfer was already executed
        if (creditRepository.hasSessionTransactionType(sessionId, teacherId, "session_earn") ||
            creditRepository.hasSessionTransactionType(sessionId, learnerId, "session_spend")) {
            result.put("status", "ALREADY_PROCESSED");
            result.put("creditsTransferred", 0);
            result.put("message", "Session credits have already been processed.");
            return result;
        }

        // Anti-cheating rule 9: no credits for sessions involving a blocked, suspended or reported user
        if (creditRepository.isUserBlockedSuspendedOrReported(learnerId, teacherId)) {
            result.put("status", "BLOCKED_OR_SUSPENDED");
            result.put("creditsTransferred", 0);
            result.put("message", "Credits withheld due to an active safety report, account suspension, or block between participants.");
            result.put("teacherMessage", "Session completed, but credits were withheld due to a safety flag on an account.");
            result.put("learnerMessage", "Session completed, but credits were withheld due to a safety flag on an account.");
            return result;
        }

        // Anti-cheating rule 9: at least 15 minutes must have passed between scheduled start and mutual completion
        Instant now = Instant.now();
        if (scheduledInstant != null) {
            long minutesPassed = ChronoUnit.MINUTES.between(scheduledInstant, now);
            if (minutesPassed < creditConfig.minSessionElapsedMinutes) {
                result.put("status", "TOO_EARLY");
                result.put("creditsTransferred", 0);
                String msg = "Session was marked completed before 15 minutes had passed (" + Math.max(0, minutesPassed) + " min elapsed), so no credits were transferred. Both users must participate for the scheduled duration.";
                result.put("message", msg);
                result.put("teacherMessage", msg);
                result.put("learnerMessage", msg);
                return result;
            }
        }

        // Anti-cheating rule 9: max 2 credited sessions between the same two users per 7 days
        Timestamp sevenDaysAgo = Timestamp.from(now.minus(7, ChronoUnit.DAYS));
        int pairCount = creditRepository.countCreditedSessionsBetween(learnerId, teacherId, sevenDaysAgo);
        if (pairCount >= creditConfig.maxPairSessions7Days) {
            result.put("status", "PAIR_LIMIT_REACHED");
            result.put("creditsTransferred", 0);
            String msg = "Weekly pair limit reached (maximum 2 credited sessions between the same two students per 7 days). No credits were transferred.";
            result.put("message", msg);
            result.put("teacherMessage", msg);
            result.put("learnerMessage", msg);
            return result;
        }

        // 1 credit per 30 minutes, capped at maxCreditsPerSession (4 credits)
        int calculatedCredits = Math.min(creditConfig.maxCreditsPerSession, Math.max(1, durationMinutes / creditConfig.minutesPerCredit));

        // Anti-cheating rule 9: max 8 credits earned per user per day
        Timestamp startOfDay = Timestamp.from(now.truncatedTo(ChronoUnit.DAYS));
        int earnedToday = creditRepository.getCreditsEarnedSince(teacherId, startOfDay);
        int remainingDailyQuota = Math.max(0, creditConfig.maxEarnedPerDay - earnedToday);
        int effectiveCredits = Math.min(calculatedCredits, remainingDailyQuota);

        if (isMutualSwap) {
            result.put("status", "MUTUAL_SWAP");
            result.put("creditsTransferred", 0);
            String msg = "Mutual 2-way skill swap completed! Transfers cancel out (no credits transferred).";
            result.put("message", msg);
            result.put("teacherMessage", msg);
            result.put("learnerMessage", msg);
        } else if (effectiveCredits > 0) {
            // Deduct from learner immediately (available balance may drop to minDebtLimit -2)
            CreditBalance learnerBal = creditRepository.getOrCreateAccount(learnerId);
            if (learnerBal.getAvailableBalance() - effectiveCredits >= creditConfig.minDebtLimit) {
                creditRepository.updateBalances(learnerId, -effectiveCredits, 0);
                creditRepository.insertTransaction(
                        learnerId,
                        sessionId,
                        "session_spend",
                        -effectiveCredits,
                        "available",
                        "Completed session payment for " + durationMinutes + " min learning with " + teacherName,
                        null
                );

                // Add to teacher's pending_balance for 24 hours
                Timestamp releaseAt = Timestamp.from(now.plus(creditConfig.pendingReleaseHours, ChronoUnit.HOURS));
                creditRepository.updateBalances(teacherId, 0, effectiveCredits);
                creditRepository.insertTransaction(
                        teacherId,
                        sessionId,
                        "session_earn",
                        effectiveCredits,
                        "pending",
                        "Earned teaching session (" + durationMinutes + " min, pending 24hr)",
                        releaseAt
                );

                result.put("status", "SUCCESS");
                result.put("creditsTransferred", effectiveCredits);
                result.put("teacherMessage", "You earned " + effectiveCredits + " credits! They will be available in 24 hours.");
                result.put("learnerMessage", effectiveCredits + " credits transferred to " + teacherName + ".");
            } else {
                result.put("status", "INSUFFICIENT_FUNDS");
                result.put("creditsTransferred", 0);
                String msg = "Learner reached the maximum allowed debt limit (-2 credits). No credits were transferred.";
                result.put("message", msg);
                result.put("teacherMessage", msg);
                result.put("learnerMessage", msg);
            }
        } else {
            result.put("status", "DAILY_CAP_REACHED");
            result.put("creditsTransferred", 0);
            String msg = "Teacher reached the daily cap of 8 credits earned today. No additional credits transferred.";
            result.put("message", msg);
            result.put("teacherMessage", msg);
            result.put("learnerMessage", msg);
        }

        // Bonuses for teacher (awarded on valid completed sessions, pending for 24 hours)
        String transferStatus = (String) result.get("status");
        if (!"BLOCKED_OR_SUSPENDED".equals(transferStatus) && !"TOO_EARLY".equals(transferStatus) && !"PAIR_LIMIT_REACHED".equals(transferStatus)) {
            // First-session bonus (+2 credits once ever)
            if (!creditRepository.hasEverTaughtSession(teacherId)) {
                awardBonus(teacherId, sessionId, "first_session_bonus", creditConfig.firstSessionBonus, "First session taught on Swapify (pending 24hr)");
                result.put("firstSessionBonus", creditConfig.firstSessionBonus);
            }

            // Demand bonus (+1 credit) if skill is marked in_demand
            if (skillWantedId > 0) {
                String demandCheckSql = "SELECT is_in_demand FROM skills WHERE id = ?";
                try {
                    Boolean inDemand = jdbcTemplate.queryForObject(demandCheckSql, Boolean.class, skillWantedId);
                    if (Boolean.TRUE.equals(inDemand)) {
                        awardBonus(teacherId, sessionId, "demand_bonus", creditConfig.demandBonus, "Taught an in-demand campus skill (pending 24hr)");
                        result.put("demandBonus", creditConfig.demandBonus);
                    }
                } catch (EmptyResultDataAccessException ignored) {}
            }
        }

        // Evaluate and award achievement badges for both participants (first_step, reliable, top_teacher, polymath, etc.)
        try {
            rewardService.checkAndAwardBadges(teacherId);
            rewardService.checkAndAwardBadges(learnerId);
        } catch (Exception ignored) {
        }

        return result;
    }

    // 6. Scheduled release of pending credits that have completed the 24-hour verification window.
    @Transactional
    public int releasePendingCredits() {
        Timestamp now = Timestamp.from(Instant.now());
        List<CreditTransaction> pending = creditRepository.findPendingDueForRelease(now);
        int count = 0;

        for (CreditTransaction tx : pending) {
            creditRepository.lockAccountForUpdate(tx.getUserId());
            // Move amount from pending_balance to available_balance
            creditRepository.updateBalances(tx.getUserId(), tx.getAmount(), -tx.getAmount());
            creditRepository.updateTransactionStatus(tx.getId(), "available");
            count++;

            // In-app notification when pending credits mature and become available
            String notifMsg = "Your " + tx.getAmount() + " pending credit" + (tx.getAmount() > 1 ? "s" : "") + " from " + tx.getReason() + " are now available in your wallet!";
            notificationRepository.insertNotification(tx.getUserId(), "credits_available", notifMsg, "/wallet");
        }
        return count;
    }

    // 7. Freezes pending credits associated with a reported session until admin resolution.
    @Transactional
    public void freezeForReport(int sessionId) {
        creditRepository.freezeSessionTransactions(sessionId);
    }

    // Freezes pending credits between two users when a user safety report is filed
    @Transactional
    public void freezeForReportBetween(int userA, int userB) {
        creditRepository.freezePendingTransactionsBetween(userA, userB);
    }

    // 8. Awards bonus credits (e.g. demand_bonus, review_bonus, first_session_bonus).
    // Session-related teacher bonuses remain pending for 24 hours to match Rule 7.
    @Transactional
    public void awardBonus(int userId, int sessionId, String bonusType, int amount, String reason) {
        if (amount <= 0) return;
        creditRepository.lockAccountForUpdate(userId);

        if (creditRepository.hasSessionTransactionType(sessionId, userId, bonusType)) {
            return; // Idempotent: bonus already awarded for this session
        }

        boolean isPending = "demand_bonus".equals(bonusType) || "first_session_bonus".equals(bonusType) || "review_bonus".equals(bonusType);
        Timestamp releaseAt = isPending ? Timestamp.from(Instant.now().plus(creditConfig.pendingReleaseHours, ChronoUnit.HOURS)) : null;
        String status = isPending ? "pending" : "available";

        if (isPending) {
            creditRepository.updateBalances(userId, 0, amount);
        } else {
            creditRepository.updateBalances(userId, amount, 0);
        }

        creditRepository.insertTransaction(
                userId,
                sessionId,
                bonusType,
                amount,
                status,
                reason,
                releaseAt
        );

        // In-app notification for awarded bonus
        String notifMsg = "🎉 You received " + amount + " bonus credit" + (amount > 1 ? "s" : "") + " (" + reason + ")!";
        notificationRepository.insertNotification(userId, "bonus_awarded", notifMsg, "/wallet");
    }

    // 9. Purchases a 7-day profile boost for 5 credits.
    @Transactional
    public void buyBoost(int userId) {
        creditRepository.lockAccountForUpdate(userId);

        int cost = creditConfig.profileBoostCost;
        if (!canAfford(userId, cost)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Insufficient credits to boost profile. Boost costs " + cost + " credits.");
        }

        // Check if an active boost already exists
        String activeBoostSql = "SELECT COUNT(*) FROM profile_boosts WHERE user_id = ? AND is_active = TRUE AND ends_at > NOW()";
        Integer active = jdbcTemplate.queryForObject(activeBoostSql, Integer.class, userId);
        if (active != null && active > 0) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "You already have an active profile boost.");
        }

        // Deduct credits
        creditRepository.updateBalances(userId, -cost, 0);
        creditRepository.insertTransaction(
                userId,
                null,
                "boost_spend",
                -cost,
                "available",
                "Profile boost activation for " + creditConfig.profileBoostDays + " days",
                null
        );

        // Record boost
        Instant now = Instant.now();
        Instant endsAt = now.plus(creditConfig.profileBoostDays, ChronoUnit.DAYS);
        String insertBoostSql = "INSERT INTO profile_boosts (user_id, starts_at, ends_at, is_active) VALUES (?, ?, ?, TRUE)";
        jdbcTemplate.update(insertBoostSql, userId, Timestamp.from(now), Timestamp.from(endsAt));

        // In-app notification for boost activation
        try {
            notificationRepository.insertNotification(
                    userId,
                    "boost_activated",
                    "⚡ Your profile is now boosted for " + creditConfig.profileBoostDays + " days! You will rank higher in Explore with a Boosted badge.",
                    "/browse"
            );
        } catch (Exception ignored) {
        }
    }

    // Retrieves current active profile boost for user
    public Map<String, Object> getActiveBoost(int userId) {
        return creditRepository.getActiveBoost(userId);
    }

    // 10. Allows platform administrators to adjust a student's credit balance with a mandatory reason.
    @Transactional
    public void adminAdjust(int adminUserId, int targetUserId, int amount, String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "A specific reason is required for administrator credit adjustments.");
        }
        if (amount == 0) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Adjustment amount cannot be zero.");
        }

        creditRepository.lockAccountForUpdate(targetUserId);

        creditRepository.updateBalances(targetUserId, amount, 0);
        creditRepository.insertTransaction(
                targetUserId,
                null,
                "admin_adjustment",
                amount,
                "available",
                "Admin #" + adminUserId + ": " + reason.trim(),
                null
        );

        // Notify user about administrative credit adjustment
        try {
            String sign = amount > 0 ? "+" : "";
            notificationRepository.insertNotification(
                    targetUserId,
                    "admin_adjustment",
                    "An administrator adjusted your credit balance (" + sign + amount + " credits). Reason: " + reason.trim(),
                    "/wallet"
            );
        } catch (Exception ignored) {
        }
    }

    // 11. Reverses a previous credit transaction with an append-only reversal entry in the ledger.
    @Transactional
    public void reverseTransaction(int adminUserId, int transactionId, String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "A specific reason is required to reverse a transaction.");
        }

        CreditTransaction tx = creditRepository.getTransactionById(transactionId);
        if (tx == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Transaction #" + transactionId + " not found.");
        }

        if ("reversed".equalsIgnoreCase(tx.getStatus())) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Transaction #" + transactionId + " has already been reversed.");
        }

        if ("reversal".equalsIgnoreCase(tx.getType())) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Cannot reverse an existing reversal transaction.");
        }

        int userId = tx.getUserId();
        int origAmount = tx.getAmount();
        String origStatus = tx.getStatus();

        creditRepository.lockAccountForUpdate(userId);

        // Reversal inverts the original transaction effect
        int reversalAmount = -origAmount;

        // If the original transaction was available, adjust available_balance (balance may go negative).
        // If it was pending or frozen, adjust pending_balance.
        if ("available".equalsIgnoreCase(origStatus)) {
            creditRepository.updateBalances(userId, reversalAmount, 0);
        } else if ("pending".equalsIgnoreCase(origStatus) || "frozen".equalsIgnoreCase(origStatus)) {
            creditRepository.updateBalances(userId, 0, reversalAmount);
        }

        // Mark original transaction as reversed
        creditRepository.updateTransactionStatus(transactionId, "reversed");

        // Append reversal row to the immutable ledger
        creditRepository.insertTransaction(
                userId,
                tx.getSessionId(),
                "reversal",
                reversalAmount,
                "available",
                "Reversal of Tx #" + transactionId + " by Admin #" + adminUserId + ": " + reason.trim(),
                null
        );

        // Notify user of reversal
        try {
            String sign = reversalAmount > 0 ? "+" : "";
            notificationRepository.insertNotification(
                    userId,
                    "admin_adjustment",
                    "An administrator reversed transaction #" + transactionId + " (" + sign + reversalAmount + " credits). Reason: " + reason.trim(),
                    "/wallet"
            );
        } catch (Exception ignored) {
        }
    }

    // Retrieves system-wide credit economy metrics for admin overview
    public Map<String, Object> getCreditOverview() {
        return creditRepository.getCreditOverview();
    }

    // Retrieves flagged trading pairs violating anti-cheating policies
    public List<Map<String, Object>> getFlaggedPairs() {
        return creditRepository.getFlaggedPairs();
    }

    // Searches credit ledger across all users for admin moderation
    public List<Map<String, Object>> searchAdminLedger(Integer userId, String type, String status, String search, int limit, int offset) {
        return creditRepository.searchAdminLedger(userId, type, status, search, limit, offset);
    }

    // Counts matching transactions for admin pagination
    public int countAdminLedger(Integer userId, String type, String status, String search) {
        return creditRepository.countAdminLedger(userId, type, status, search);
    }
}
