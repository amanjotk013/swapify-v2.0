package com.swapify.service;

import com.swapify.exception.CustomApiException;
import com.swapify.model.Category;
import com.swapify.model.Skill;
import com.swapify.model.User;
import com.swapify.repository.SkillRepository;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.*;

// Service containing all business logic for skill categories, master/suggested skills,
// and student teach/learn list management.
// Matches controllers/skillController.js in Node.js.
@Service
public class SkillService {

    private static final int MAX_SKILLS_PER_TYPE = 10;
    private static final Set<String> VALID_LEVELS = new HashSet<>(
            Arrays.asList("beginner", "intermediate", "advanced", "expert")
    );

    private final SkillRepository skillRepository;
    private final AuthHelper authHelper;
    private final CreditService creditService;

    // Constructor injection
    public SkillService(SkillRepository skillRepository, AuthHelper authHelper, CreditService creditService) {
        this.skillRepository = skillRepository;
        this.authHelper = authHelper;
        this.creditService = creditService;
    }

    // Retrieves all categories for selection dropdowns.
    public Map<String, Object> getCategories() {
        List<Category> categories = skillRepository.getAllCategories();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("categories", categories);
        return result;
    }

    // Retrieves available master skills (approved) plus skills suggested by the requesting user.
    public Map<String, Object> getAvailableSkills(HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        List<Skill> skills = skillRepository.getAvailableSkillsForUser(user.getId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("skills", skills);
        return result;
    }

    // Retrieves the current logged-in user's teach and learn lists.
    public Map<String, Object> getMySkills(HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        List<Map<String, Object>> allSkills = skillRepository.getUserSkills(user.getId());

        List<Map<String, Object>> teachSkills = new ArrayList<>();
        List<Map<String, Object>> learnSkills = new ArrayList<>();

        for (Map<String, Object> s : allSkills) {
            String type = (String) s.get("type");
            if ("teach".equalsIgnoreCase(type)) {
                teachSkills.add(s);
            } else if ("learn".equalsIgnoreCase(type)) {
                learnSkills.add(s);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("teachSkills", teachSkills);
        result.put("learnSkills", learnSkills);
        return result;
    }

    // Adds a skill to the user's teach or learn list.
    public Map<String, Object> addUserSkill(Map<String, Object> body, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        String type = body.get("type") != null ? body.get("type").toString().trim() : "";
        String level = body.get("level") != null ? body.get("level").toString().trim() : "";
        String description = body.get("description") != null ? body.get("description").toString().trim() : null;
        Object rawSkillId = body.get("skill_id");
        String suggestedName = body.get("suggested_skill_name") != null ? body.get("suggested_skill_name").toString().trim() : "";
        Object rawCategoryId = body.get("category_id");

        // Validate type ('teach' or 'learn')
        if (!"teach".equals(type) && !"learn".equals(type)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Skill type must be either 'teach' or 'learn'.");
        }

        // Validate level
        if (!VALID_LEVELS.contains(level)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Skill level must be one of: beginner, intermediate, advanced, expert.");
        }

        // Check skill limit: maximum 10 teach and 10 learn skills per user
        int currentCount = skillRepository.countUserSkillsByType(user.getId(), type);
        if (currentCount >= MAX_SKILLS_PER_TYPE) {
            String listName = "teach".equals(type) ? "'I can teach'" : "'I want to learn'";
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Limit reached: You can add a maximum of " + MAX_SKILLS_PER_TYPE + " skills to your " + listName + " list.");
        }

        // Resolve target skill ID
        Integer targetSkillId = null;
        if (rawSkillId != null && !rawSkillId.toString().trim().isEmpty()) {
            try {
                targetSkillId = Integer.parseInt(rawSkillId.toString().trim());
            } catch (NumberFormatException ignored) {
            }
        }

        if (targetSkillId == null && !suggestedName.isEmpty()) {
            if (suggestedName.length() < 2) {
                throw new CustomApiException(HttpStatus.BAD_REQUEST, "Suggested skill name must be at least 2 characters long.");
            }

            if (rawCategoryId == null || rawCategoryId.toString().trim().isEmpty()) {
                throw new CustomApiException(HttpStatus.BAD_REQUEST, "Please select a category for your suggested skill.");
            }

            int categoryId;
            try {
                categoryId = Integer.parseInt(rawCategoryId.toString().trim());
            } catch (NumberFormatException e) {
                throw new CustomApiException(HttpStatus.BAD_REQUEST, "Please select a category for your suggested skill.");
            }

            Skill existingSkill = skillRepository.findSkillByName(suggestedName);
            if (existingSkill != null) {
                targetSkillId = existingSkill.getId();
            } else {
                targetSkillId = skillRepository.createSuggestedSkill(suggestedName, categoryId, user.getId());
            }
        }

        if (targetSkillId == null) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Please select a skill or provide a suggested skill name.");
        }

        // Check for duplicate skill in the same list
        boolean alreadyAdded = skillRepository.checkUserSkillExists(user.getId(), targetSkillId, type);
        if (alreadyAdded) {
            String listName = "teach".equals(type) ? "'I can teach'" : "'I want to learn'";
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "You have already added this skill to your " + listName + " list.");
        }

        // Insert skill entry
        int newEntryId = skillRepository.addUserSkill(user.getId(), targetSkillId, type, level, description);

        // Evaluate profile completion bonus (+3 credits) if user just added a teach skill
        if ("teach".equals(type)) {
            creditService.grantProfileBonus(user.getId());
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Skill added to your " + ("teach".equals(type) ? "teaching" : "learning") + " list!");
        result.put("skill_entry_id", newEntryId);
        return result;
    }

    // Updates level and description/goal for an existing user skill entry.
    public Map<String, Object> updateUserSkill(int id, Map<String, Object> body, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        String level = body.get("level") != null ? body.get("level").toString().trim() : "";
        String description = body.get("description") != null ? body.get("description").toString().trim() : null;

        if (!VALID_LEVELS.contains(level)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Valid level is required (beginner, intermediate, advanced, expert).");
        }

        // Check ownership
        Map<String, Object> existing = skillRepository.findUserSkillById(id, user.getId());
        if (existing == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Skill entry not found or unauthorized.");
        }

        skillRepository.updateUserSkill(id, user.getId(), level, description);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Skill details updated successfully.");
        return result;
    }

    // Deletes an existing user skill entry.
    public Map<String, Object> deleteUserSkill(int id, HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        // Check ownership
        Map<String, Object> existing = skillRepository.findUserSkillById(id, user.getId());
        if (existing == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Skill entry not found or unauthorized.");
        }

        String type = (String) existing.get("type");
        Integer skillId = (Integer) existing.get("skill_id");

        // Edge case: if teaching skill is removed, cancel active pending requests
        if ("teach".equalsIgnoreCase(type) && skillId != null) {
            skillRepository.cancelPendingRequestsForSkill(user.getId(), skillId);
        }

        skillRepository.deleteUserSkill(id, user.getId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Skill removed from your list.");
        return result;
    }

    // Retrieves top 5 most wanted skills on campus based on demand counts
    public Map<String, Object> getTopDemandSkills() {
        List<Map<String, Object>> skills = skillRepository.getTopDemandSkills();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("skills", skills);
        return result;
    }
}
