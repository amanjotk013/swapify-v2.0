package com.swapify.controller;

import com.swapify.service.WantedService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// REST Controller exposing the campus Wanted Board endpoints.
@RestController
@RequestMapping("/api/wanted")
public class WantedController {

    private final WantedService wantedService;

    public WantedController(WantedService wantedService) {
        this.wantedService = wantedService;
    }

    // GET /api/wanted - Retrieves paginated list of wanted posts
    @GetMapping
    public ResponseEntity<Map<String, Object>> getWantedPosts(
            @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "category_id", required = false) Integer categoryId,
            @RequestParam(value = "skill_id", required = false) Integer skillId,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "my_posts", required = false, defaultValue = "false") Boolean myPosts,
            @RequestParam(value = "page", required = false, defaultValue = "1") Integer page,
            @RequestParam(value = "limit", required = false, defaultValue = "12") Integer limit,
            HttpServletRequest request) {

        String searchTerm = (q != null && !q.trim().isEmpty()) ? q : search;
        Map<String, Object> result = wantedService.getWantedPosts(
                searchTerm, categoryId, skillId, status, myPosts, page, limit, request
        );
        return ResponseEntity.ok(result);
    }

    // POST /api/wanted - Publishes a new wanted request
    @PostMapping
    public ResponseEntity<Map<String, Object>> createPost(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {

        Map<String, Object> result = wantedService.createPost(body, request, response);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    // PUT /api/wanted/{id}/close - Closes an open wanted request
    @PutMapping("/{id}/close")
    public ResponseEntity<Map<String, Object>> closePost(
            @PathVariable("id") int id,
            HttpServletRequest request,
            HttpServletResponse response) {

        Map<String, Object> result = wantedService.closePost(id, request, response);
        return ResponseEntity.ok(result);
    }

    // DELETE /api/wanted/{id} - Deletes a wanted request (owner or admin)
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deletePost(
            @PathVariable("id") int id,
            HttpServletRequest request,
            HttpServletResponse response) {

        Map<String, Object> result = wantedService.deletePost(id, request, response);
        return ResponseEntity.ok(result);
    }
}
