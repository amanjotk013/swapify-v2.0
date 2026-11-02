package com.swapify.controller;

import com.swapify.service.SearchService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// REST Controller exposing the partner browsing, multi-criteria filtering, and search endpoint.
// Matches routes/searchRoutes.js in Node.js.
@RestController
@RequestMapping("/api/browse")
public class SearchController {

    private final SearchService searchService;

    // Constructor injection
    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    // GET /api/browse - Search and filter partners (supports optional authentication)
    @GetMapping
    public ResponseEntity<Map<String, Object>> browsePartners(
            @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "category_id", required = false) Integer categoryId,
            @RequestParam(value = "level", required = false) String level,
            @RequestParam(value = "meeting_mode", required = false) String meetingMode,
            @RequestParam(value = "location", required = false) String location,
            @RequestParam(value = "sort", required = false, defaultValue = "newest") String sort,
            @RequestParam(value = "page", required = false, defaultValue = "1") Integer page,
            @RequestParam(value = "limit", required = false, defaultValue = "12") Integer limit,
            HttpServletRequest request) {

        Map<String, Object> result = searchService.browsePartners(
                q, search, categoryId, level, meetingMode, location, sort, page, limit, request
        );
        return ResponseEntity.ok(result);
    }
}
