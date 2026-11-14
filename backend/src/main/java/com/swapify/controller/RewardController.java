package com.swapify.controller;

import com.swapify.model.Badge;
import com.swapify.model.User;
import com.swapify.service.RewardService;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// REST Controller exposing teacher reward badges, levels, and campus leaderboard endpoints.
@RestController
@RequestMapping("/api")
public class RewardController {

    private final RewardService rewardService;
    private final AuthHelper authHelper;

    public RewardController(RewardService rewardService, AuthHelper authHelper) {
        this.rewardService = rewardService;
        this.authHelper = authHelper;
    }

    // GET /api/badges/me - Retrieves current logged-in student's earned badges and level details
    @GetMapping("/badges/me")
    public ResponseEntity<Map<String, Object>> getMyBadges(
            HttpServletRequest request,
            HttpServletResponse response) {

        User user = authHelper.requireLogin(request, response);
        // Trigger fresh evaluation in case any condition became newly met
        rewardService.checkAndAwardBadges(user.getId());

        List<Badge> badges = rewardService.getUserBadgesWithStatus(user.getId());
        Map<String, Object> level = rewardService.getUserLevel(user.getId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("level", level);
        result.put("badges", badges);
        return ResponseEntity.ok(result);
    }

    // GET /api/badges/user/{id} - Retrieves another student's public badges and level
    @GetMapping("/badges/user/{id}")
    public ResponseEntity<Map<String, Object>> getUserBadges(@PathVariable("id") int targetUserId) {
        List<Badge> badges = rewardService.getUserBadgesWithStatus(targetUserId);
        Map<String, Object> level = rewardService.getUserLevel(targetUserId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("level", level);
        result.put("badges", badges);
        return ResponseEntity.ok(result);
    }

    // GET /api/leaderboard - Retrieves top 20 teachers of the month (never exposes credits)
    @GetMapping("/leaderboard")
    public ResponseEntity<Map<String, Object>> getLeaderboard() {
        Map<String, Object> result = rewardService.getMonthlyLeaderboard();
        return ResponseEntity.ok(result);
    }
}
