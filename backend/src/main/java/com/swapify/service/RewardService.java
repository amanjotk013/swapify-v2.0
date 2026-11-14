package com.swapify.service;

import com.swapify.model.Badge;
import com.swapify.model.User;
import com.swapify.repository.BadgeRepository;
import com.swapify.repository.NotificationRepository;
import com.swapify.repository.UserRepository;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Service;

import java.util.*;

// Service managing teacher rewards, achievement badges, levels, and monthly leaderboard ranking.
@Service
public class RewardService {

    private final BadgeRepository badgeRepository;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final AuthHelper authHelper;

    public RewardService(BadgeRepository badgeRepository,
                         NotificationRepository notificationRepository,
                         UserRepository userRepository,
                         AuthHelper authHelper) {
        this.badgeRepository = badgeRepository;
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.authHelper = authHelper;
    }

    // Evaluates all platform badge conditions for a student and awards newly earned badges
    public List<Badge> checkAndAwardBadges(int userId) {
        List<Badge> allBadges = badgeRepository.getAllBadges();
        List<Badge> newlyAwarded = new ArrayList<>();

        int completedSessions = badgeRepository.countCompletedSessions(userId);
        int sessionsTaught = badgeRepository.countConfirmedSessionsTaught(userId);
        int cancellations = badgeRepository.countUserCancellations(userId);
        int fiveStarReviews = badgeRepository.countFiveStarReviews(userId);
        int distinctSkills = badgeRepository.countDistinctSkillsTaught(userId);
        int inDemandSessions = badgeRepository.countInDemandSessionsTaught(userId);
        boolean isEarlyBirdUser = badgeRepository.isEarlyBird(userId);

        for (Badge badge : allBadges) {
            String code = badge.getCode();
            boolean meetsCondition = false;

            switch (code) {
                case "first_step":
                    // Completed first swap (as learner or teacher)
                    meetsCondition = (completedSessions >= 1);
                    break;
                case "reliable":
                    // 5 sessions without a cancellation
                    meetsCondition = (completedSessions >= 5 && cancellations == 0);
                    break;
                case "high_five":
                    // Five 5-star reviews
                    meetsCondition = (fiveStarReviews >= 5);
                    break;
                case "top_teacher":
                    // 20 sessions taught
                    meetsCondition = (sessionsTaught >= 20);
                    break;
                case "polymath":
                    // Taught 3 different skills
                    meetsCondition = (distinctSkills >= 3);
                    break;
                case "demand_crusher":
                    // Taught an in-demand skill 3 times
                    meetsCondition = (inDemandSessions >= 3);
                    break;
                case "early_bird":
                    // One of the first 100 users to complete a swap
                    meetsCondition = isEarlyBirdUser;
                    break;
                default:
                    break;
            }

            if (meetsCondition) {
                boolean awarded = badgeRepository.awardBadge(userId, badge.getId());
                if (awarded) {
                    newlyAwarded.add(badge);
                    try {
                        notificationRepository.insertNotification(
                                userId,
                                "badge_earned",
                                "🎉 You earned the " + badge.getName() + " badge: " + badge.getDescription(),
                                "/profile/" + userId
                        );
                    } catch (Exception ignored) {
                    }
                }
            }
        }

        return newlyAwarded;
    }

    // Calculates teacher level (Level 1 to 4) based strictly on confirmed sessions taught and ratings
    public Map<String, Object> getUserLevel(int userId) {
        int sessionsTaught = badgeRepository.countConfirmedSessionsTaught(userId);
        Map<String, Object> ratingStats = userRepository.getUserRatingStats(userId);
        double avgRating = (ratingStats.get("average") instanceof Number) ? ((Number) ratingStats.get("average")).doubleValue() : 5.0;
        int reviewCount = (ratingStats.get("count") instanceof Number) ? ((Number) ratingStats.get("count")).intValue() : 0;

        return calculateLevelDetails(sessionsTaught, avgRating, reviewCount);
    }

    // Pure level formula matching platform specification
    public Map<String, Object> calculateLevelDetails(int sessionsTaught, double avgRating, int reviewCount) {
        int level = 1;
        String title = "Newbie";
        String nextRequirement = "Teach 3 confirmed sessions to become a Helper.";
        int progressPercent = 0;

        if (sessionsTaught >= 25 && reviewCount > 0 && avgRating >= 4.8) {
            level = 4;
            title = "Master";
            nextRequirement = "Maximum campus teaching level achieved!";
            progressPercent = 100;
        } else if (sessionsTaught >= 10 && reviewCount > 0 && avgRating >= 4.5) {
            level = 3;
            title = "Mentor";
            nextRequirement = "Teach 25 confirmed sessions with >= 4.8 rating to become a Master.";
            progressPercent = Math.min(100, (int) ((sessionsTaught / 25.0) * 100));
        } else if (sessionsTaught >= 3) {
            level = 2;
            title = "Helper";
            nextRequirement = "Teach 10 confirmed sessions with >= 4.5 rating to become a Mentor.";
            progressPercent = Math.min(100, (int) ((sessionsTaught / 10.0) * 100));
        } else {
            level = 1;
            title = "Newbie";
            nextRequirement = "Teach 3 confirmed sessions to become a Helper.";
            progressPercent = Math.min(100, (int) ((sessionsTaught / 3.0) * 100));
        }

        Map<String, Object> levelMap = new LinkedHashMap<>();
        levelMap.put("level", level);
        levelMap.put("title", title);
        levelMap.put("label", "Level " + level + " • " + title);
        levelMap.put("sessionsTaught", sessionsTaught);
        levelMap.put("avgRating", avgRating);
        levelMap.put("reviewCount", reviewCount);
        levelMap.put("nextRequirement", nextRequirement);
        levelMap.put("progressPercent", progressPercent);
        return levelMap;
    }

    // Retrieves all platform badges with earned status for a given student
    public List<Badge> getUserBadgesWithStatus(int userId) {
        List<Badge> allBadges = badgeRepository.getAllBadges();
        List<Badge> userBadges = badgeRepository.getUserBadges(userId);

        Map<Integer, Badge> earnedMap = new HashMap<>();
        for (Badge b : userBadges) {
            earnedMap.put(b.getId(), b);
        }

        List<Badge> result = new ArrayList<>();
        for (Badge b : allBadges) {
            Badge copy = new Badge(b.getId(), b.getCode(), b.getName(), b.getDescription());
            if (earnedMap.containsKey(b.getId())) {
                copy.setIsEarned(true);
                copy.setEarnedAt(earnedMap.get(b.getId()).getEarnedAt());
            } else {
                copy.setIsEarned(false);
            }
            result.add(copy);
        }
        return result;
    }

    // Retrieves the current month's top 20 teachers ordered by confirmed sessions taught
    // Tie-break: average rating, then earliest signup. Never displays credits.
    public Map<String, Object> getMonthlyLeaderboard() {
        List<Map<String, Object>> teachers = badgeRepository.getMonthlyTopTeachers(20);

        List<Map<String, Object>> rankedList = new ArrayList<>();
        int rank = 1;
        for (Map<String, Object> teacher : teachers) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("rank", rank);
            item.put("id", teacher.get("id"));
            item.put("name", teacher.get("name"));
            item.put("college", teacher.get("college"));
            item.put("city", teacher.get("city"));
            item.put("photo_url", teacher.get("photo_url"));
            item.put("sessions_taught_month", teacher.get("sessions_taught_month"));
            item.put("avg_rating", teacher.get("avg_rating"));
            item.put("review_count", teacher.get("review_count"));
            item.put("badges_count", teacher.get("badges_count"));

            int sessionsTaught = ((Number) teacher.get("sessions_taught_month")).intValue();
            double avgRating = ((Number) teacher.get("avg_rating")).doubleValue();
            int reviewCount = ((Number) teacher.get("review_count")).intValue();
            item.put("level", calculateLevelDetails(sessionsTaught, avgRating, reviewCount));

            rankedList.add(item);
            rank++;
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("leaderboard", rankedList);
        response.put("month", java.time.LocalDate.now().getMonth().toString());
        response.put("year", java.time.LocalDate.now().getYear());
        return response;
    }
}
