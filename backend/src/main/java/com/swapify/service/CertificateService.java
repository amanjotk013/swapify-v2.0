package com.swapify.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.swapify.config.CertificateConfig;
import com.swapify.exception.CustomApiException;
import com.swapify.model.Certificate;
import com.swapify.model.LearningPlan;
import com.swapify.model.User;
import com.swapify.repository.CertificateRepository;
import com.swapify.repository.NotificationRepository;
import com.swapify.repository.SwapRepository;
import com.swapify.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Authoritative service coordinating course learning plans and completion certificates.
@Service
public class CertificateService {

    private static final Logger logger = LoggerFactory.getLogger(CertificateService.class);
    private static final String CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final CertificateRepository certificateRepository;
    private final SwapRepository swapRepository;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final CertificateConfig certificateConfig;

    public CertificateService(CertificateRepository certificateRepository,
                              SwapRepository swapRepository,
                              NotificationRepository notificationRepository,
                              UserRepository userRepository,
                              CertificateConfig certificateConfig) {
        this.certificateRepository = certificateRepository;
        this.swapRepository = swapRepository;
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.certificateConfig = certificateConfig;
    }

    // Proposes a structured learning plan for an accepted swap request
    @Transactional
    public LearningPlan createPlan(int userId, int requestId, int skillId, int plannedSessions, String goal) {
        Map<String, Object> req = swapRepository.findSwapRequestById(requestId);
        if (req == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Swap request #" + requestId + " not found.");
        }

        String reqStatus = (String) req.get("status");
        if (!"accepted".equalsIgnoreCase(reqStatus) && !"completed".equalsIgnoreCase(reqStatus)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "A learning plan can only be created for an accepted swap request.");
        }

        int senderId = (int) req.get("sender_id");
        int receiverId = (int) req.get("receiver_id");

        if (userId != senderId && userId != receiverId) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not a participant in this swap request.");
        }

        // Determine learner and teacher roles based on the requested skill
        int learnerId;
        int teacherId;
        int skillWantedId = (int) req.get("skill_wanted_id");
        Object skillOfferedObj = req.get("skill_offered_id");
        Integer skillOfferedId = skillOfferedObj instanceof Number ? ((Number) skillOfferedObj).intValue() : null;

        if (skillId == skillWantedId) {
            learnerId = senderId;
            teacherId = receiverId;
        } else if (skillOfferedId != null && skillId == skillOfferedId) {
            learnerId = receiverId;
            teacherId = senderId;
        } else {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Selected skill is not part of this swap proposal.");
        }

        if (learnerId == teacherId) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "A student cannot teach and learn from themselves.");
        }

        // Validate planned session count (3 to 10)
        if (plannedSessions < certificateConfig.minPlannedSessions || plannedSessions > certificateConfig.maxPlannedSessions) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Planned sessions must be between " +
                    certificateConfig.minPlannedSessions + " and " + certificateConfig.maxPlannedSessions + ".");
        }

        // Validate goal length (max 150 characters)
        if (goal == null || goal.trim().isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "A short goal line is required.");
        }
        String cleanGoal = goal.trim();
        if (cleanGoal.length() > certificateConfig.maxGoalLength) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Goal cannot exceed " + certificateConfig.maxGoalLength + " characters.");
        }

        // Check if either user is blocked or suspended
        if (certificateRepository.isUserBlockedOrSuspended(learnerId, teacherId)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Cannot create a learning plan involving a blocked or suspended student.");
        }

        // Check if a valid certificate already exists for this (teacher, learner, skill) triplet
        if (certificateRepository.hasExistingCertificate(teacherId, learnerId, skillId)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "A completion certificate has already been issued for this teacher, learner, and skill.");
        }

        // Check if an active plan already exists for this triplet
        if (certificateRepository.hasActivePlanForTriplet(teacherId, learnerId, skillId)) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "An active learning plan already exists for this course.");
        }

        int planId = certificateRepository.createPlan(requestId, skillId, learnerId, teacherId, plannedSessions, cleanGoal);
        LearningPlan plan = certificateRepository.getPlanById(planId);

        // Notify the partner to review and confirm the proposed plan
        int recipientId = (userId == learnerId) ? teacherId : learnerId;
        String notifMsg = "📋 A new " + plannedSessions + "-session learning plan for " + plan.getSkillName() + " has been proposed! Please review and confirm.";
        try {
            notificationRepository.insertNotification(recipientId, "plan_proposed", notifMsg, "/requests");
        } catch (Exception ignored) {}

        return plan;
    }

    // Confirms a proposed learning plan, activating it for session tracking
    @Transactional
    public LearningPlan confirmPlan(int userId, int planId) {
        LearningPlan plan = certificateRepository.getPlanById(planId);
        if (plan == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Learning plan #" + planId + " not found.");
        }

        if (!"proposed".equalsIgnoreCase(plan.getStatus())) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Learning plan is already " + plan.getStatus() + ".");
        }

        if (userId != plan.getLearnerId() && userId != plan.getTeacherId()) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not a participant in this learning plan.");
        }

        certificateRepository.confirmPlan(planId);
        LearningPlan updated = certificateRepository.getPlanById(planId);

        // Notify the other partner that the plan is active
        int partnerId = (userId == plan.getLearnerId()) ? plan.getTeacherId() : plan.getLearnerId();
        String notifMsg = "✅ The learning plan for " + plan.getSkillName() + " is confirmed and active! Completed sessions will count towards course completion.";
        try {
            notificationRepository.insertNotification(partnerId, "plan_confirmed", notifMsg, "/requests");
        } catch (Exception ignored) {}

        return updated;
    }

    // Retrieves learning plan details with real-time session progress
    public LearningPlan getPlan(int userId, int planId) {
        LearningPlan plan = certificateRepository.getPlanById(planId);
        if (plan == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Learning plan #" + planId + " not found.");
        }

        if (userId != plan.getLearnerId() && userId != plan.getTeacherId()) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You do not have access to this learning plan.");
        }

        return plan;
    }

    // Retrieves the active or proposed learning plan for a specific swap request
    public LearningPlan getPlanByRequestId(int userId, int requestId) {
        Map<String, Object> req = swapRepository.findSwapRequestById(requestId);
        if (req == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Swap request #" + requestId + " not found.");
        }

        int senderId = (int) req.get("sender_id");
        int receiverId = (int) req.get("receiver_id");
        if (userId != senderId && userId != receiverId) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not a participant in this swap request.");
        }

        return certificateRepository.getPlanByRequestId(requestId);
    }

    // Teacher marks course completed with summary of topics covered
    @Transactional
    public LearningPlan teacherMarkComplete(int teacherId, int planId, String topicsCovered) {
        LearningPlan plan = certificateRepository.getPlanById(planId);
        if (plan == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Learning plan #" + planId + " not found.");
        }

        if (teacherId != plan.getTeacherId()) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "Only the designated teacher can mark the course complete.");
        }

        if (!"active".equalsIgnoreCase(plan.getStatus())) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Course cannot be completed because plan status is '" + plan.getStatus() + "'.");
        }

        if (topicsCovered == null || topicsCovered.trim().isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Please provide a brief summary of topics covered.");
        }
        String cleanTopics = topicsCovered.trim();
        if (cleanTopics.length() > certificateConfig.maxTopicsCoveredLength) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Topics covered cannot exceed " + certificateConfig.maxTopicsCoveredLength + " characters.");
        }

        // Server-side audit of completed sessions and duration minutes directly from database
        int completedSessions = certificateRepository.countCompletedSessions(plan.getRequestId());
        int totalMinutes = certificateRepository.sumCompletedMinutes(plan.getRequestId());

        if (completedSessions < plan.getPlannedSessions()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Cannot mark course complete: Only " + completedSessions +
                    " of " + plan.getPlannedSessions() + " planned sessions have been confirmed.");
        }

        if (completedSessions < certificateConfig.minCompletedSessions) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "A minimum of " + certificateConfig.minCompletedSessions +
                    " confirmed sessions are required for a certificate (current: " + completedSessions + ").");
        }

        if (totalMinutes < certificateConfig.minTotalMinutes) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "A minimum of " + certificateConfig.minTotalMinutes +
                    " total confirmed minutes are required (current: " + totalMinutes + " mins).");
        }

        certificateRepository.teacherMarkComplete(planId, cleanTopics);
        LearningPlan updated = certificateRepository.getPlanById(planId);

        // Notify learner to confirm course completion
        String notifMsg = "🎓 Teacher " + plan.getTeacherName() + " has marked your " + plan.getSkillName() + " course complete! Please confirm to claim your certificate.";
        try {
            notificationRepository.insertNotification(plan.getLearnerId(), "course_marked_complete", notifMsg, "/requests");
        } catch (Exception ignored) {}

        return updated;
    }

    // Learner confirms course completion
    @Transactional
    public LearningPlan learnerConfirm(int learnerId, int planId) {
        LearningPlan plan = certificateRepository.getPlanById(planId);
        if (plan == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Learning plan #" + planId + " not found.");
        }

        if (learnerId != plan.getLearnerId()) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "Only the learner can confirm completion of this course.");
        }

        if (!"teacher_completed".equalsIgnoreCase(plan.getStatus())) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Teacher has not yet marked this course as completed.");
        }

        certificateRepository.learnerConfirm(planId);
        LearningPlan updated = certificateRepository.getPlanById(planId);

        // Notify learner that certificate is ready to be claimed
        String notifMsg = "🎉 You have completed your " + plan.getSkillName() + " course! Click to claim your certificate.";
        try {
            notificationRepository.insertNotification(learnerId, "certificate_ready", notifMsg, "/requests");
        } catch (Exception ignored) {}

        return updated;
    }

    // Cancels a learning plan halfway, preventing completion or certificate issuance
    @Transactional
    public LearningPlan cancelPlan(int userId, int planId) {
        LearningPlan plan = certificateRepository.getPlanById(planId);
        if (plan == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Learning plan #" + planId + " not found.");
        }

        if (userId != plan.getLearnerId() && userId != plan.getTeacherId()) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You are not a participant in this learning plan.");
        }

        if ("completed".equalsIgnoreCase(plan.getStatus())) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Cannot cancel a course that has already been completed.");
        }

        certificateRepository.cancelPlan(planId);
        LearningPlan updated = certificateRepository.getPlanById(planId);

        // Notify partner that plan was cancelled
        int partnerId = (userId == plan.getLearnerId()) ? plan.getTeacherId() : plan.getLearnerId();
        String notifMsg = "❌ The learning plan for " + plan.getSkillName() + " has been cancelled.";
        try {
            notificationRepository.insertNotification(partnerId, "plan_cancelled", notifMsg, "/requests");
        } catch (Exception ignored) {}

        return updated;
    }

    // Scans for plans where teacher marked complete >= 3 days ago and learner has not confirmed, sending a friendly reminder while keeping plan open
    public int sendPendingConfirmationReminders() {
        List<LearningPlan> pendingPlans = certificateRepository.findPlansNeedingConfirmationReminder();
        int count = 0;
        for (LearningPlan plan : pendingPlans) {
            String notifMsg = "⏰ Reminder: Teacher " + plan.getTeacherName() + " marked your " +
                    plan.getSkillName() + " course complete 3 days ago. Please confirm to claim your certificate!";
            try {
                notificationRepository.insertNotification(plan.getLearnerId(), "confirmation_reminder", notifMsg, "/requests");
                count++;
            } catch (Exception ignored) {}
        }
        return count;
    }

    // Validates recipient display name according to strict server rules (length, Unicode letters, forbidden words)
    public void validateDisplayName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Certificate recipient name cannot be empty.");
        }
        String cleanName = name.trim();
        if (cleanName.length() < certificateConfig.minDisplayNameLength || cleanName.length() > certificateConfig.maxDisplayNameLength) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST,
                    "Recipient name must be between " + certificateConfig.minDisplayNameLength + " and " + certificateConfig.maxDisplayNameLength + " characters.");
        }

        // Allow all Unicode letters (\p{L}) and combining marks (\p{M}) for Indic/Hindi scripts, spaces, dots, hyphens, apostrophes
        if (!cleanName.matches("^[\\p{L}\\p{M}\\s.\\-']+$")) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST,
                    "Recipient name may only contain letters, spaces, dots, hyphens, and apostrophes.");
        }

        String lower = cleanName.toLowerCase();
        for (String kw : CertificateConfig.FORBIDDEN_NAME_KEYWORDS) {
            if (lower.contains(kw.toLowerCase())) {
                throw new CustomApiException(HttpStatus.BAD_REQUEST,
                        "Name contains prohibited title or system keyword: '" + kw + "'. Please use your real name.");
            }
        }
        for (String off : CertificateConfig.OFFENSIVE_WORDS) {
            if (lower.contains(off.toLowerCase())) {
                throw new CustomApiException(HttpStatus.BAD_REQUEST,
                        "Inappropriate or offensive names cannot be used on certificates.");
            }
        }
    }

    // Generates a collision-resistant unique certificate code with format SWP-YYMM-XXXXXXXX
    public String generateUniqueCertificateCode() {
        LocalDate now = LocalDate.now();
        String yymm = String.format("%02d%02d", now.getYear() % 100, now.getMonthValue());

        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder("SWP-").append(yymm).append("-");
            for (int i = 0; i < 8; i++) {
                int idx = SECURE_RANDOM.nextInt(CODE_ALPHABET.length());
                sb.append(CODE_ALPHABET.charAt(idx));
            }
            String candidate = sb.toString();
            if (!certificateRepository.isCodeTaken(candidate)) {
                return candidate;
            }
        }
        throw new CustomApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to generate unique certificate identifier. Please try again.");
    }

    // Issues and persists a completion certificate in an atomic database transaction
    @Transactional
    public Certificate claimCertificate(int learnerId, int planId, String chosenNameType, String customName) {
        LearningPlan plan = certificateRepository.getPlanById(planId);
        if (plan == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Learning plan #" + planId + " not found.");
        }

        if (learnerId != plan.getLearnerId()) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "Only the designated learner can claim this certificate.");
        }

        if (!"completed".equalsIgnoreCase(plan.getStatus())) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Course completion must be confirmed before claiming a certificate.");
        }

        // Check if either participant is blocked or suspended
        if (certificateRepository.isUserBlockedOrSuspended(plan.getLearnerId(), plan.getTeacherId())) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Cannot issue certificate for an account that is suspended or blocked.");
        }

        // Idempotency: Return existing certificate if already claimed for this learning plan
        Certificate existing = certificateRepository.getCertificateByPlanId(planId);
        if (existing != null) {
            return existing;
        }

        // Recount completed sessions and total minutes directly from database
        int completedSessions = certificateRepository.countCompletedSessions(plan.getRequestId());
        int totalMinutes = certificateRepository.sumCompletedMinutes(plan.getRequestId());

        if (completedSessions < certificateConfig.minCompletedSessions) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST,
                    "A minimum of " + certificateConfig.minCompletedSessions + " confirmed sessions are required (found: " + completedSessions + ").");
        }
        if (totalMinutes < certificateConfig.minTotalMinutes) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST,
                    "A minimum of " + certificateConfig.minTotalMinutes + " total confirmed minutes are required (found: " + totalMinutes + " mins).");
        }

        // Resolve display name: either profile name or validated custom real name
        String finalDisplayName;
        if ("custom".equalsIgnoreCase(chosenNameType)) {
            finalDisplayName = (customName != null) ? customName.trim() : "";
        } else {
            User user = userRepository.findById(learnerId);
            finalDisplayName = (user != null) ? user.getName() : plan.getLearnerName();
        }

        validateDisplayName(finalDisplayName);

        String certificateCode = generateUniqueCertificateCode();

        int certId = certificateRepository.createCertificate(
                certificateCode,
                plan.getId(),
                plan.getLearnerId(),
                plan.getTeacherId(),
                plan.getSkillId(),
                finalDisplayName,
                plan.getTeacherName(),
                plan.getSkillName(),
                completedSessions,
                totalMinutes,
                plan.getTopicsCovered()
        );

        Certificate certificate = certificateRepository.getCertificateById(certId);

        // Notify learner and teacher
        String learnerMsg = "🎓 Congratulations! Your completion certificate for " + plan.getSkillName() + " has been issued (ID: " + certificateCode + ").";
        String teacherMsg = "📜 Your student " + finalDisplayName + " has officially claimed their completion certificate for " + plan.getSkillName() + "!";
        try {
            notificationRepository.insertNotification(plan.getLearnerId(), "certificate_issued", learnerMsg, "/certificates/" + certId);
            notificationRepository.insertNotification(plan.getTeacherId(), "student_certified", teacherMsg, "/certificates/" + certId);
        } catch (Exception ignored) {}

        return certificate;
    }

    // Retrieves certificate details with authorization check (only learner or teacher can view full details)
    public Certificate getCertificate(int userId, int certId) {
        Certificate cert = certificateRepository.getCertificateById(certId);
        if (cert == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Certificate #" + certId + " not found.");
        }

        User user = userRepository.findById(userId);
        boolean isAdmin = user != null && "admin".equalsIgnoreCase(user.getRole());

        if (!isAdmin && userId != cert.getLearnerId() && userId != cert.getTeacherId()) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You do not have permission to view this certificate.");
        }

        return cert;
    }

    // Retrieves certificate by code directly without access control (for public demo lookup)
    public Certificate getCertificateByCodeDirect(String code) {
        return certificateRepository.getCertificateByCode(code);
    }

    // Retrieves certificate by associated learning plan ID
    public Certificate getCertificateByPlanId(int userId, int planId) {
        LearningPlan plan = certificateRepository.getPlanById(planId);
        if (plan == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Learning plan #" + planId + " not found.");
        }

        if (userId != plan.getLearnerId() && userId != plan.getTeacherId()) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You do not have access to certificates for this plan.");
        }

        return certificateRepository.getCertificateByPlanId(planId);
    }

    // Retrieves all certificates for the current logged-in user
    public List<Certificate> getUserCertificates(int userId) {
        return certificateRepository.getUserCertificates(userId);
    }

    // Retrieves certificate by public certificate code with caller authorization
    public Certificate getCertificateByCode(int userId, String code) {
        Certificate cert = certificateRepository.getCertificateByCode(code);
        if (cert == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Certificate with ID '" + code + "' not found.");
        }

        User user = userRepository.findById(userId);
        boolean isAdmin = user != null && "admin".equalsIgnoreCase(user.getRole());

        if (!isAdmin && userId != cert.getLearnerId() && userId != cert.getTeacherId()) {
            throw new CustomApiException(HttpStatus.FORBIDDEN, "You do not have permission to view this certificate.");
        }

        return cert;
    }

    // Retrieves certificate by code directly without access control (for public demo lookup)
    public Certificate getCertificateByCodeDirect(String code) {
        return certificateRepository.getCertificateByCode(code);
    }

    // Generates a real PNG QR code image byte array using the Google ZXing library
    public byte[] generateQrCodePng(String text, int width, int height) {
        try {
            QRCodeWriter qrCodeWriter = new QRCodeWriter();
            BitMatrix bitMatrix = qrCodeWriter.encode(text, BarcodeFormat.QR_CODE, width, height);
            ByteArrayOutputStream pngOutputStream = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(bitMatrix, "PNG", pngOutputStream);
            return pngOutputStream.toByteArray();
        } catch (Exception e) {
            throw new CustomApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to generate QR code: " + e.getMessage());
        }
    }

    // Public verification lookup returning strictly sanitized public metadata
    // Returns identical 404 message for invalid format or nonexistent code to prevent enumeration guessing
    public Map<String, Object> verifyCertificate(String code) {
        if (code == null || !code.matches("^SWP-[0-9]{4}-[A-HJ-NP-Z2-9]{8}$")) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Certificate not found.");
        }

        Certificate cert = certificateRepository.getCertificateByCode(code);
        if (cert == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Certificate not found.");
        }

        Map<String, Object> pub = new LinkedHashMap<>();
        pub.put("certificateCode", cert.getCertificateCode());
        pub.put("status", cert.getStatus());
        pub.put("displayName", cert.getDisplayName());
        pub.put("skillName", cert.getSkillName());
        pub.put("sessionsCount", cert.getSessionsCount());
        double hours = Math.round((cert.getTotalMinutes() / 60.0) * 10.0) / 10.0;
        pub.put("totalHours", hours);
        pub.put("totalMinutes", cert.getTotalMinutes());
        pub.put("teacherName", cert.getTeacherName());
        pub.put("topicsCovered", cert.getTopicsCovered());
        pub.put("issuedAt", cert.getIssuedAt());

        if ("revoked".equalsIgnoreCase(cert.getStatus())) {
            pub.put("revokedReason", cert.getRevokedReason());
            pub.put("revokedAt", cert.getRevokedAt());
        }

        return pub;
    }

    // Searches certificates with pagination and status filters for administrative governance
    public Map<String, Object> adminSearchCertificates(String search, String status, int page, int limit) {
        int safePage = Math.max(1, page);
        int safeLimit = Math.max(1, Math.min(100, limit));
        int offset = (safePage - 1) * safeLimit;

        int totalCount = certificateRepository.countAdminCertificates(search, status);
        List<Map<String, Object>> certs = certificateRepository.searchAdminCertificates(search, status, safeLimit, offset);
        int totalPages = (int) Math.ceil((double) totalCount / safeLimit);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("certificates", certs);
        res.put("totalCount", totalCount);
        res.put("page", safePage);
        res.put("totalPages", totalPages);
        res.put("limit", safeLimit);
        return res;
    }

    // Revokes an existing certificate with mandatory recorded reason and notifies student
    @Transactional
    public Certificate adminRevokeCertificate(int adminUserId, int certId, String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "A reason is required to revoke a completion certificate.");
        }

        Certificate cert = certificateRepository.getCertificateById(certId);
        if (cert == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Certificate #" + certId + " not found.");
        }

        if ("revoked".equalsIgnoreCase(cert.getStatus())) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Certificate is already revoked.");
        }

        String cleanReason = reason.trim();
        certificateRepository.revokeCertificate(certId, cleanReason);

        logger.warn("AUDIT: Admin [userId={}] revoked certificate [id={}, code={}] - Reason: {}",
                adminUserId, certId, cert.getCertificateCode(), cleanReason);

        // Notify learner that certificate has been revoked
        String notifMsg = "⚠️ Your completion certificate for " + cert.getSkillName() +
                " (" + cert.getCertificateCode() + ") has been revoked by platform administration. Reason: " + cleanReason;
        try {
            notificationRepository.insertNotification(cert.getLearnerId(), "certificate_revoked", notifMsg, "/certificates/my");
        } catch (Exception ignored) {}

        return certificateRepository.getCertificateById(certId);
    }

    // Corrects recipient name on an issued certificate with mandatory justification and audit logging
    @Transactional
    public Certificate adminCorrectName(int adminUserId, int certId, String newName, String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "A reason is required to correct a certificate recipient name.");
        }

        Certificate cert = certificateRepository.getCertificateById(certId);
        if (cert == null) {
            throw new CustomApiException(HttpStatus.NOT_FOUND, "Certificate #" + certId + " not found.");
        }

        if ("revoked".equalsIgnoreCase(cert.getStatus())) {
            throw new CustomApiException(HttpStatus.BAD_REQUEST, "Cannot correct name on a revoked certificate.");
        }

        String cleanName = (newName != null) ? newName.trim() : "";
        validateDisplayName(cleanName);

        String cleanReason = reason.trim();
        certificateRepository.correctCertificateName(certId, cleanName);

        logger.info("AUDIT: Admin [userId={}] corrected certificate [id={}, code={}] recipient name from '{}' to '{}' - Reason: {}",
                adminUserId, certId, cert.getCertificateCode(), cert.getDisplayName(), cleanName, cleanReason);

        // Notify learner that certificate name was updated
        String notifMsg = "✏️ The recipient name on your completion certificate (" + cert.getCertificateCode() +
                ") was updated to '" + cleanName + "' by administration.";
        try {
            notificationRepository.insertNotification(cert.getLearnerId(), "certificate_name_updated", notifMsg, "/certificates/" + certId);
        } catch (Exception ignored) {}

        return certificateRepository.getCertificateById(certId);
    }
}
