package com.swapify.controller;

import com.swapify.service.ProfileService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

// REST Controller exposing profile endpoints: private profile view, update, photo upload, and public profile view.
// Matches routes/profileRoutes.js in Node.js.
@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final ProfileService profileService;

    // Constructor injection for ProfileService
    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    // GET /api/profile/me - Retrieves current user's full private profile
    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> getMyProfile(
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = profileService.getMyProfile(request, response);
        return ResponseEntity.ok(result);
    }

    // PUT /api/profile/me - Updates current user's profile information
    @PutMapping("/me")
    public ResponseEntity<Map<String, Object>> updateMyProfile(
            @RequestBody Map<String, String> requestBody,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = profileService.updateMyProfile(requestBody, request, response);
        return ResponseEntity.ok(result);
    }

    // POST /api/profile/photo - Uploads new avatar photo (max 2 MB, jpg or png)
    @PostMapping("/photo")
    public ResponseEntity<Map<String, Object>> uploadPhoto(
            @RequestParam("photo") MultipartFile photo,
            HttpServletRequest request,
            HttpServletResponse response) {
        Map<String, Object> result = profileService.uploadPhoto(photo, request, response);
        return ResponseEntity.ok(result);
    }

    // GET /api/profile/{id} - Retrieves another student's public profile
    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getPublicProfile(@PathVariable("id") int id) {
        Map<String, Object> result = profileService.getPublicProfile(id);
        return ResponseEntity.ok(result);
    }
}
