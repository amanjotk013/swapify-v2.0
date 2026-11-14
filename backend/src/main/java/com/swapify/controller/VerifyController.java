package com.swapify.controller;

import com.swapify.exception.CustomApiException;
import com.swapify.service.CertificateService;
import com.swapify.util.VerifyRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

// Public REST controller providing rate-limited certificate verification lookups.
// Accessible without login. Returns strictly sanitized public metadata without exposing student emails, phones, or IDs.
@RestController
@RequestMapping("/api/verify")
public class VerifyController {

    private final CertificateService certificateService;
    private final VerifyRateLimiter verifyRateLimiter;

    public VerifyController(CertificateService certificateService, VerifyRateLimiter verifyRateLimiter) {
        this.certificateService = certificateService;
        this.verifyRateLimiter = verifyRateLimiter;
    }

    // GET /api/verify/{code} - Public certificate verification lookup
    // Enforces rate limit of 30 requests per minute per IP to prevent guessing or harvesting
    @GetMapping("/{code}")
    public ResponseEntity<Map<String, Object>> verifyCertificate(
            @PathVariable("code") String code,
            HttpServletRequest request) {

        String clientIp = getClientIp(request);

        if (!verifyRateLimiter.tryAcquire(clientIp)) {
            throw new CustomApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many verification requests. Please wait a minute and try again.");
        }

        Map<String, Object> publicData = certificateService.verifyCertificate(code);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("certificate", publicData);
        return ResponseEntity.ok(res);
    }

    // Extracts client IP address with proxy header fallback
    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.trim().isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
