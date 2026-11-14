package com.swapify.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.*;

// Repository class for dynamic partner browsing, multi-criteria filtering, and pagination.
// Matches buildSearchQuery and browsePartners in Node.js.
@Repository
public class SearchRepository {

    private final JdbcTemplate jdbcTemplate;

    // Injects JdbcTemplate
    public SearchRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Searches partners based on filter criteria, returning a map containing the users list and total count.
    public Map<String, Object> browsePartners(
            int currentUserId,
            String search,
            Integer categoryId,
            String level,
            String meetingMode,
            String location,
            String sort,
            int limit,
            int offset) {

        List<String> whereClauses = new ArrayList<>();
        List<Object> whereParams = new ArrayList<>();

        whereClauses.add("u.status = 'active'");
        whereClauses.add("u.id != ?");
        whereParams.add(currentUserId);

        // Block Filtering: Exclude users who blocked current user or whom current user blocked
        if (currentUserId > 0) {
            whereClauses.add("u.id NOT IN (SELECT blocked_id FROM blocks WHERE blocker_id = ?)");
            whereClauses.add("u.id NOT IN (SELECT blocker_id FROM blocks WHERE blocked_id = ?)");
            whereParams.add(currentUserId);
            whereParams.add(currentUserId);
        }

        // Text search: matches student name OR skill name
        if (search != null && !search.trim().isEmpty()) {
            whereClauses.add("(u.name LIKE ? OR s.name LIKE ?)");
            String searchPattern = "%" + search.trim() + "%";
            whereParams.add(searchPattern);
            whereParams.add(searchPattern);
        }

        // Category filter
        if (categoryId != null && categoryId > 0) {
            whereClauses.add("s.category_id = ?");
            whereParams.add(categoryId);
        }

        // Skill level filter
        if (level != null && !level.trim().isEmpty()) {
            whereClauses.add("us.level = ?");
            whereParams.add(level.trim());
        }

        // Meeting mode filter
        if (meetingMode != null && !meetingMode.trim().isEmpty() && !"all".equalsIgnoreCase(meetingMode.trim())) {
            whereClauses.add("(u.meeting_mode = ? OR u.meeting_mode = 'both')");
            whereParams.add(meetingMode.trim());
        }

        // Location filter: matches college or city
        if (location != null && !location.trim().isEmpty()) {
            whereClauses.add("(u.college LIKE ? OR u.city LIKE ?)");
            String locPattern = "%" + location.trim() + "%";
            whereParams.add(locPattern);
            whereParams.add(locPattern);
        }

        String whereSql = String.join(" AND ", whereClauses);

        // Sorting logic - Active profile boosts rank first, followed by requested sort criterion
        String orderSql = "is_boosted DESC, u.created_at DESC";
        String bestMatchSelect = "0 AS match_score";
        List<Object> selectParams = new ArrayList<>();

        if ("best_match".equalsIgnoreCase(sort) && currentUserId > 0) {
            bestMatchSelect = "SUM(CASE WHEN us.skill_id IN (SELECT skill_id FROM user_skills WHERE user_id = ? AND type = 'learn') THEN 1 ELSE 0 END) AS match_score";
            selectParams.add(currentUserId);
            orderSql = "is_boosted DESC, match_score DESC, u.created_at DESC";
        } else if ("highest_rated".equalsIgnoreCase(sort)) {
            orderSql = "is_boosted DESC, avg_rating DESC, review_count DESC, u.created_at DESC";
        } else {
            orderSql = "is_boosted DESC, u.created_at DESC";
        }

        // Data query
        String dataSql = "SELECT " +
                "u.id, u.name, u.college, u.city, u.photo_url, u.meeting_mode, u.created_at, " +
                "EXISTS (SELECT 1 FROM profile_boosts pb WHERE pb.user_id = u.id AND pb.is_active = TRUE AND pb.ends_at > NOW()) AS is_boosted, " +
                "COALESCE((SELECT ROUND(AVG(rating), 1) FROM reviews WHERE reviewee_id = u.id), 0) AS avg_rating, " +
                "COALESCE((SELECT COUNT(*) FROM reviews WHERE reviewee_id = u.id), 0) AS review_count, " +
                bestMatchSelect + ", " +
                "GROUP_CONCAT(DISTINCT CONCAT(s.name, '::', us.level, '::', s.is_in_demand) ORDER BY us.id ASC SEPARATOR '||') AS teach_skills_raw " +
                "FROM users u " +
                "JOIN user_skills us ON u.id = us.user_id AND us.type = 'teach' " +
                "JOIN skills s ON us.skill_id = s.id " +
                "WHERE " + whereSql + " " +
                "GROUP BY u.id " +
                "ORDER BY " + orderSql + " " +
                "LIMIT ? OFFSET ?";

        List<Object> allDataParams = new ArrayList<>();
        allDataParams.addAll(selectParams);
        allDataParams.addAll(whereParams);
        allDataParams.add(limit);
        allDataParams.add(offset);

        // Count query
        String countSql = "SELECT COUNT(DISTINCT u.id) AS total " +
                "FROM users u " +
                "JOIN user_skills us ON u.id = us.user_id AND us.type = 'teach' " +
                "JOIN skills s ON us.skill_id = s.id " +
                "WHERE " + whereSql;

        Integer totalCount = this.jdbcTemplate.queryForObject(countSql, Integer.class, whereParams.toArray());
        if (totalCount == null) {
            totalCount = 0;
        }

        // Execute data query
        List<Map<String, Object>> users = this.jdbcTemplate.query(dataSql, (rs, rowNum) -> {
            Map<String, Object> userMap = new LinkedHashMap<>();
            userMap.put("id", rs.getInt("id"));
            userMap.put("name", rs.getString("name"));
            userMap.put("college", rs.getString("college"));
            userMap.put("city", rs.getString("city"));
            userMap.put("photo_url", rs.getString("photo_url"));
            userMap.put("meeting_mode", rs.getString("meeting_mode"));
            userMap.put("created_at", rs.getTimestamp("created_at"));
            userMap.put("is_boosted", rs.getBoolean("is_boosted"));

            // Parse concatenated teach skills
            String rawSkills = rs.getString("teach_skills_raw");
            List<Map<String, Object>> teachSkills = new ArrayList<>();
            if (rawSkills != null && !rawSkills.trim().isEmpty()) {
                String[] items = rawSkills.split("\\|\\|");
                int count = 0;
                for (String item : items) {
                    if (count >= 3) break;
                    String[] parts = item.split("::");
                    if (parts.length >= 2) {
                        Map<String, Object> skillMap = new LinkedHashMap<>();
                        skillMap.put("skill_name", parts[0]);
                        skillMap.put("level", parts[1]);
                        boolean isInDemand = parts.length >= 3 && ("1".equals(parts[2]) || "true".equalsIgnoreCase(parts[2]));
                        skillMap.put("is_in_demand", isInDemand);
                        teachSkills.add(skillMap);
                        count++;
                    }
                }
            }
            userMap.put("teachSkills", teachSkills);

            // Rating calculations
            double avgRating = rs.getDouble("avg_rating");
            int reviewCount = rs.getInt("review_count");
            boolean isPlaceholder = (reviewCount == 0);
            double effectiveAvg = (avgRating > 0) ? avgRating : 5.0;
            String badge = (reviewCount > 0)
                    ? String.format(Locale.US, "★ %.1f (%d)", avgRating, reviewCount)
                    : "★ New Member";

            Map<String, Object> ratingMap = new LinkedHashMap<>();
            ratingMap.put("average", effectiveAvg);
            ratingMap.put("count", reviewCount);
            ratingMap.put("is_placeholder", isPlaceholder);
            ratingMap.put("badge", badge);

            userMap.put("rating", ratingMap);
            return userMap;
        }, allDataParams.toArray());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalCount", totalCount);
        result.put("users", users);
        return result;
    }
}
