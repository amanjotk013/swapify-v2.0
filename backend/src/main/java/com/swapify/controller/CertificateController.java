package com.swapify.controller;

import com.swapify.exception.CustomApiException;
import com.swapify.model.Certificate;
import com.swapify.model.User;
import com.swapify.service.CertificateService;
import com.swapify.util.AuthHelper;
import com.swapify.util.VerifyRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

// REST Controller managing course completion certificates (claim, view, user certificates)
@RestController
@RequestMapping("/api/certificates")
public class CertificateController {

    private final CertificateService certificateService;
    private final AuthHelper authHelper;
    private final VerifyRateLimiter verifyRateLimiter;

    // Constructor injection
    public CertificateController(CertificateService certificateService,
                                 AuthHelper authHelper,
                                 VerifyRateLimiter verifyRateLimiter) {
        this.certificateService = certificateService;
        this.authHelper = authHelper;
        this.verifyRateLimiter = verifyRateLimiter;
    }

    // Helper to safely extract integer from Map
    private Integer getIntField(Map<String, Object> map, String key1, String key2) {
        Object val = map.get(key1);
        if (val == null && key2 != null) {
            val = map.get(key2);
        }
        if (val instanceof Number) {
            return ((Number) val).intValue();
        }
        if (val instanceof String) {
            try {
                return Integer.parseInt((String) val);
            } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    // Helper to safely extract string from Map
    private String getStringField(Map<String, Object> map, String key1, String key2) {
        Object val = map.get(key1);
        if (val == null && key2 != null) {
            val = map.get(key2);
        }
        return val != null ? val.toString() : null;
    }

    // POST /api/certificates/claim - Learner claims completion certificate with chosen display name
    @PostMapping("/claim")
    public ResponseEntity<Map<String, Object>> claimCertificate(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        Integer planId = getIntField(body, "planId", "plan_id");
        String chosenNameType = getStringField(body, "chosenNameType", "chosen_name_type");
        String customName = getStringField(body, "customName", "custom_name");

        if (planId == null) {
            Map<String, Object> err = new HashMap<>();
            err.put("success", false);
            err.put("error", "planId is required.");
            return ResponseEntity.badRequest().body(err);
        }

        Certificate cert = certificateService.claimCertificate(user.getId(), planId, chosenNameType, customName);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("message", "Congratulations! Your completion certificate has been generated.");
        res.put("certificate", cert);
        return ResponseEntity.status(HttpStatus.CREATED).body(res);
    }

    // GET /api/certificates/{id} - View certificate details (Authorized: learner or teacher only)
    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getCertificateById(
            @PathVariable("id") int id,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        Certificate cert = certificateService.getCertificate(user.getId(), id);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("certificate", cert);
        return ResponseEntity.ok(res);
    }

    // GET /api/certificates/plan/{planId} - Get certificate associated with a learning plan
    @GetMapping("/plan/{planId}")
    public ResponseEntity<Map<String, Object>> getCertificateByPlanId(
            @PathVariable("planId") int planId,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        Certificate cert = certificateService.getCertificateByPlanId(user.getId(), planId);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("certificate", cert);
        return ResponseEntity.ok(res);
    }

    // GET /api/certificates/my - List all certificates earned or taught by logged-in user
    @GetMapping("/my")
    public ResponseEntity<Map<String, Object>> getMyCertificates(
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        List<Certificate> certificates = certificateService.getUserCertificates(user.getId());

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("certificates", certificates);
        return ResponseEntity.ok(res);
    }

    // GET /api/certificates/code/{code} - View certificate by code (Authorized: learner or teacher only)
    @GetMapping("/code/{code}")
    public ResponseEntity<Map<String, Object>> getCertificateByCode(
            @PathVariable("code") String code,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        Certificate cert = certificateService.getCertificateByCode(user.getId(), code);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("certificate", cert);
        return ResponseEntity.ok(res);
    }

    // GET /api/certificates/{code}/qr - Returns a real PNG QR code image linking to public verification
    @GetMapping(value = "/{code}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> getCertificateQrCode(
            @PathVariable("code") String code,
            HttpServletRequest request) {
        String scheme = request.getScheme();
        String serverName = request.getServerName();
        int serverPort = request.getServerPort();

        String baseUrl = scheme + "://" + serverName + ((serverPort == 80 || serverPort == 443) ? "" : ":" + serverPort);
        String verifyUrl = baseUrl + "/verify/" + code;

        byte[] qrBytes = certificateService.generateQrCodePng(verifyUrl, 250, 250);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS))
                .body(qrBytes);
    }

    // GET /api/certificates/verify/{code} - Public verification endpoint (rate limited to 30 req/min per IP)
    @GetMapping("/verify/{code}")
    public ResponseEntity<Map<String, Object>> verifyCertificatePublic(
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

    // Helper method to retrieve client IP from request headers or remote address
    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.trim().isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
