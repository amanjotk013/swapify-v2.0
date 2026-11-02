package com.swapify.controller;

import com.swapify.service.MatchService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// REST Controller exposing smart matching recommendations.
// Matches routes/matchRoutes.js in Node.js.
@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchService matchService;

    // Constructor injection
    public MatchController(MatchService matchService) {
        this.matchService = matchService;
    }

    // GET /api/matches - Retrieves scored smart matches (perfect & one-way)
    @GetMapping
    public ResponseEntity<Map<String, Object>> getSmartMatches(
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = matchService.getSmartMatches(request, response);
        return ResponseEntity.ok(result);
    }
}
