package com.swapify.service;

import com.swapify.model.User;
import com.swapify.repository.MatchRepository;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Service;

import java.util.*;

// Service containing Smart Match partner recommendation and scoring business logic.
// Matches controllers/matchController.js in Node.js.
@Service
public class MatchService {

    private final MatchRepository matchRepository;
    private final AuthHelper authHelper;

    // Constructor injection
    public MatchService(MatchRepository matchRepository, AuthHelper authHelper) {
        this.matchRepository = matchRepository;
        this.authHelper = authHelper;
    }

    // Calculates mutual matches and scores candidates for the logged-in student.
    public Map<String, Object> getSmartMatches(HttpServletRequest request, HttpServletResponse response) {
        User currentUser = authHelper.requireLogin(request, response);
        int currentUserId = currentUser.getId();

        // Fetch current student's skills
        List<Map<String, Object>> userSkills = matchRepository.getUserSkills(currentUserId);

        Set<Integer> myLearnSkillIds = new HashSet<>();
        Set<Integer> myTeachSkillIds = new HashSet<>();

        for (Map<String, Object> s : userSkills) {
            String type = (String) s.get("type");
            Integer skillId = (Integer) s.get("skill_id");
            if ("learn".equalsIgnoreCase(type)) {
                myLearnSkillIds.add(skillId);
            } else if ("teach".equalsIgnoreCase(type)) {
                myTeachSkillIds.add(skillId);
            }
        }

        // If no skills to learn are listed, prompt student
        if (myLearnSkillIds.isEmpty()) {
            Map<String, Object> emptyResult = new LinkedHashMap<>();
            emptyResult.put("success", true);
            emptyResult.put("perfectMatches", Collections.emptyList());
            emptyResult.put("oneWayMatches", Collections.emptyList());
            emptyResult.put("totalCount", 0);
            emptyResult.put("emptyReason", "no_learn_skills");
            emptyResult.put("message", "No matches yet. Add skills you want to learn so we can match you with partners!");
            return emptyResult;
        }

        // Fetch matching candidates from database
        List<Map<String, Object>> candidates = matchRepository.findMatchCandidates(currentUserId);

        List<Map<String, Object>> perfectMatches = new ArrayList<>();
        List<Map<String, Object>> oneWayMatches = new ArrayList<>();

        for (Map<String, Object> row : candidates) {
            // Parse candidate teaching skills: id::name::level
            String teachRaw = (String) row.get("teach_skills_raw");
            List<Map<String, Object>> theirTeachSkills = parseSkillsRaw(teachRaw);

            // Parse candidate learning skills: id::name::level
            String learnRaw = (String) row.get("learn_skills_raw");
            List<Map<String, Object>> theirLearnSkills = parseSkillsRaw(learnRaw);

            // Filter overlap
            List<Map<String, Object>> theyTeachWhatIWant = new ArrayList<>();
            for (Map<String, Object> s : theirTeachSkills) {
                Integer skillId = (Integer) s.get("id");
                if (myLearnSkillIds.contains(skillId)) {
                    theyTeachWhatIWant.add(s);
                }
            }

            List<Map<String, Object>> theyWantWhatITeach = new ArrayList<>();
            for (Map<String, Object> s : theirLearnSkills) {
                Integer skillId = (Integer) s.get("id");
                if (myTeachSkillIds.contains(skillId)) {
                    theyWantWhatITeach.add(s);
                }
            }

            // Candidate must teach at least one skill I want
            if (theyTeachWhatIWant.isEmpty()) {
                continue;
            }

            boolean isPerfectMatch = !theyWantWhatITeach.isEmpty();
            int score = isPerfectMatch ? 100 : 50;
            List<String> bonusBreakdown = new ArrayList<>();

            // College Bonus (+10 points)
            String myCollege = currentUser.getCollege();
            String theirCollege = (String) row.get("college");
            if (myCollege != null && theirCollege != null &&
                    myCollege.trim().equalsIgnoreCase(theirCollege.trim())) {
                score += 10;
                bonusBreakdown.add("Same College (+10)");
            }

            // City Bonus (+5 points)
            String myCity = currentUser.getCity();
            String theirCity = (String) row.get("city");
            if (myCity != null && theirCity != null &&
                    myCity.trim().equalsIgnoreCase(theirCity.trim())) {
                score += 5;
                bonusBreakdown.add("Same City (+5)");
            }

            // Meeting Mode Compatibility Bonus (+5 points)
            String myMode = currentUser.getMeetingMode() != null ? currentUser.getMeetingMode() : "both";
            String theirMode = row.get("meeting_mode") != null ? (String) row.get("meeting_mode") : "both";
            boolean isModeCompatible = myMode.equalsIgnoreCase(theirMode) ||
                    "both".equalsIgnoreCase(myMode) ||
                    "both".equalsIgnoreCase(theirMode);

            if (isModeCompatible) {
                score += 5;
                bonusBreakdown.add("Compatible Meeting Mode (+5)");
            }

            // Rating Bonus (up to +10 points)
            double avgRating = ((Number) row.get("avg_rating")).doubleValue();
            int reviewCount = ((Number) row.get("review_count")).intValue();
            int ratingBonus = Math.min(10, (int) Math.round(avgRating * 2));
            if (ratingBonus > 0) {
                score += ratingBonus;
                bonusBreakdown.add("High Rating (" + avgRating + "★) (+" + ratingBonus + ")");
            }

            // Format match reason
            String matchReason;
            if (isPerfectMatch) {
                String myOfferedSkill = (String) theyWantWhatITeach.get(0).get("name");
                String myWantedSkill = (String) theyTeachWhatIWant.get(0).get("name");
                matchReason = "You teach " + myOfferedSkill + ", they want " + myOfferedSkill +
                        ". They teach " + myWantedSkill + ", you want " + myWantedSkill + ".";
            } else {
                String wantedSkill = (String) theyTeachWhatIWant.get(0).get("name");
                matchReason = "They teach " + wantedSkill + ", which you want to learn.";
            }

            // Top 3 teaching skills
            List<Map<String, Object>> topTeachSkills = theirTeachSkills.subList(0, Math.min(3, theirTeachSkills.size()));

            Map<String, Object> matchCard = new LinkedHashMap<>();
            matchCard.put("id", row.get("id"));
            matchCard.put("name", row.get("name"));
            matchCard.put("college", row.get("college"));
            matchCard.put("city", row.get("city"));
            matchCard.put("photo_url", row.get("photo_url"));
            matchCard.put("meeting_mode", row.get("meeting_mode"));
            matchCard.put("score", score);
            matchCard.put("bonusBreakdown", bonusBreakdown);
            matchCard.put("isPerfectMatch", isPerfectMatch);

            Map<String, Object> ratingMap = new LinkedHashMap<>();
            ratingMap.put("average", avgRating);
            ratingMap.put("count", reviewCount);
            matchCard.put("rating", ratingMap);

            matchCard.put("matchReason", matchReason);
            matchCard.put("theyTeachWhatIWant", theyTeachWhatIWant);
            matchCard.put("theyWantWhatITeach", theyWantWhatITeach);
            matchCard.put("allTeachSkills", topTeachSkills);

            if (isPerfectMatch) {
                perfectMatches.add(matchCard);
            } else {
                oneWayMatches.add(matchCard);
            }
        }

        // Sort descending by score
        Comparator<Map<String, Object>> scoreComparator = (a, b) -> {
            int scoreA = (int) a.get("score");
            int scoreB = (int) b.get("score");
            return Integer.compare(scoreB, scoreA);
        };

        perfectMatches.sort(scoreComparator);
        oneWayMatches.sort(scoreComparator);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("perfectMatches", perfectMatches);
        result.put("oneWayMatches", oneWayMatches);
        result.put("totalCount", perfectMatches.size() + oneWayMatches.size());
        return result;
    }

    // Helper method to parse concatenated skills string (id::name::level||...)
    private List<Map<String, Object>> parseSkillsRaw(String raw) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) {
            return list;
        }
        String[] items = raw.split("\\|\\|");
        for (String item : items) {
            String[] parts = item.split("::");
            if (parts.length >= 3) {
                try {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", Integer.parseInt(parts[0]));
                    map.put("name", parts[1]);
                    map.put("level", parts[2]);
                    list.add(map);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return list;
    }
}
