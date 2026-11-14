package com.swapify.controller;

import com.swapify.service.SkillService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// REST Controller exposing skill and category management endpoints.
// Matches routes/skillRoutes.js in Node.js.
@RestController
@RequestMapping("/api/skills")
public class SkillController {

    private final SkillService skillService;

    // Constructor injection
    public SkillController(SkillService skillService) {
        this.skillService = skillService;
    }

    // GET /api/skills/categories - Retrieves all skill categories
    @GetMapping("/categories")
    public ResponseEntity<Map<String, Object>> getCategories() {
        Map<String, Object> result = skillService.getCategories();
        return ResponseEntity.ok(result);
    }

    // GET /api/skills/demand - Retrieves top 5 most in-demand skills on campus
    @GetMapping("/demand")
    public ResponseEntity<Map<String, Object>> getTopDemandSkills() {
        Map<String, Object> result = skillService.getTopDemandSkills();
        return ResponseEntity.ok(result);
    }

    // GET /api/skills/available - Retrieves master approved skills and current user's suggestions
    @GetMapping("/available")
    public ResponseEntity<Map<String, Object>> getAvailableSkills(
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = skillService.getAvailableSkills(request, response);
        return ResponseEntity.ok(result);
    }

    // GET /api/skills/me - Retrieves current logged-in user's teach and learn lists
    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> getMySkills(
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = skillService.getMySkills(request, response);
        return ResponseEntity.ok(result);
    }

    // POST /api/skills/me - Adds a skill to teach or learn list (supports proposing a new skill)
    @PostMapping("/me")
    public ResponseEntity<Map<String, Object>> addUserSkill(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = skillService.addUserSkill(body, request, response);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    // PUT /api/skills/me/{id} - Edits level and description/goal of an existing skill entry
    @PutMapping("/me/{id}")
    public ResponseEntity<Map<String, Object>> updateUserSkill(
            @PathVariable("id") int id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = skillService.updateUserSkill(id, body, request, response);
        return ResponseEntity.ok(result);
    }

    // DELETE /api/skills/me/{id} - Removes a skill entry from teach or learn list
    @DeleteMapping("/me/{id}")
    public ResponseEntity<Map<String, Object>> deleteUserSkill(
            @PathVariable("id") int id,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = skillService.deleteUserSkill(id, request, response);
        return ResponseEntity.ok(result);
    }
}
