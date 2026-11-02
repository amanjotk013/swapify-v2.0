package com.swapify.controller;

import com.swapify.service.SwapService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// REST Controller exposing skill-swap proposal endpoints: create, list, accept, reject, and cancel.
// Matches routes/swapRoutes.js in Node.js.
@RestController
@RequestMapping("/api/requests")
public class SwapController {

    private final SwapService swapService;

    // Constructor injection
    public SwapController(SwapService swapService) {
        this.swapService = swapService;
    }

    // POST /api/requests - Sends a new swap proposal
    @PostMapping
    public ResponseEntity<Map<String, Object>> sendSwapRequest(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = swapService.sendSwapRequest(body, request, response);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    // GET /api/requests - Retrieves received or sent swap proposals
    @GetMapping
    public ResponseEntity<Map<String, Object>> getMyRequests(
            @RequestParam(value = "tab", required = false, defaultValue = "received") String tab,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = swapService.getMyRequests(tab, request, response);
        return ResponseEntity.ok(result);
    }

    // PUT /api/requests/{id}/accept - Accepts an incoming swap proposal
    @PutMapping("/{id}/accept")
    public ResponseEntity<Map<String, Object>> acceptSwapRequest(
            @PathVariable("id") int id,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = swapService.acceptSwapRequest(id, request, response);
        return ResponseEntity.ok(result);
    }

    // PUT /api/requests/{id}/reject - Rejects an incoming swap proposal
    @PutMapping("/{id}/reject")
    public ResponseEntity<Map<String, Object>> rejectSwapRequest(
            @PathVariable("id") int id,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = swapService.rejectSwapRequest(id, request, response);
        return ResponseEntity.ok(result);
    }

    // PUT /api/requests/{id}/cancel - Cancels a sent pending swap proposal
    @PutMapping("/{id}/cancel")
    public ResponseEntity<Map<String, Object>> cancelSwapRequest(
            @PathVariable("id") int id,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = swapService.cancelSwapRequest(id, request, response);
        return ResponseEntity.ok(result);
    }
}
