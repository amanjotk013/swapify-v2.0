package com.swapify.scheduler;

import com.swapify.repository.NotificationRepository;
import com.swapify.service.CreditService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

// Background scheduled jobs for releasing matured pending credits and expiring outdated posts.
@Component
public class CreditScheduledTasks {

    private final CreditService creditService;
    private final NotificationRepository notificationRepository;
    private final JdbcTemplate jdbcTemplate;

    public CreditScheduledTasks(CreditService creditService,
                                NotificationRepository notificationRepository,
                                JdbcTemplate jdbcTemplate) {
        this.creditService = creditService;
        this.notificationRepository = notificationRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    // Runs every 10 minutes (600,000 milliseconds)
    @Scheduled(fixedRate = 600000)
    public void runPeriodicCreditTasks() {
        // 1. Release pending credits that reached 24 hours without being frozen
        try {
            int releasedCount = creditService.releasePendingCredits();
            if (releasedCount > 0) {
                System.out.println("[Credit Scheduler] Released " + releasedCount + " matured pending credit transaction(s).");
            }
        } catch (Exception e) {
            System.err.println("[Credit Scheduler] Error releasing pending credits: " + e.getMessage());
        }

        // 2. Expire old wanted posts older than 14 days
        try {
            String expireWantedSql = "UPDATE wanted_posts SET status = 'expired' WHERE status = 'open' AND expires_at <= NOW()";
            int expiredWanted = jdbcTemplate.update(expireWantedSql);
            if (expiredWanted > 0) {
                System.out.println("[Credit Scheduler] Expired " + expiredWanted + " outdated wanted board post(s).");
            }
        } catch (Exception e) {
            System.err.println("[Credit Scheduler] Error expiring wanted posts: " + e.getMessage());
        }

        // 3. Deactivate expired profile boosts past their 7-day window and notify users
        try {
            String findExpiredSql = "SELECT user_id FROM profile_boosts WHERE is_active = TRUE AND ends_at <= NOW()";
            List<Integer> expiredUserIds = jdbcTemplate.queryForList(findExpiredSql, Integer.class);
            if (!expiredUserIds.isEmpty()) {
                String expireBoostsSql = "UPDATE profile_boosts SET is_active = FALSE WHERE is_active = TRUE AND ends_at <= NOW()";
                int expiredBoosts = jdbcTemplate.update(expireBoostsSql);
                for (Integer uid : expiredUserIds) {
                    try {
                        notificationRepository.insertNotification(
                                uid,
                                "boost_ended",
                                "Your 7-day profile boost has ended. Boost your profile again anytime from your wallet!",
                                "/wallet"
                        );
                    } catch (Exception ignored) {}
                }
                System.out.println("[Credit Scheduler] Deactivated " + expiredBoosts + " expired profile boost(s).");
            }
        } catch (Exception e) {
            System.err.println("[Credit Scheduler] Error deactivating profile boosts: " + e.getMessage());
        }
    }
}
