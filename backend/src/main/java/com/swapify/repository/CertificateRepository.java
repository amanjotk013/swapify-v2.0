package com.swapify.repository;

import com.swapify.model.Certificate;
import com.swapify.model.LearningPlan;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

// Data access layer for learning plans, completion validation, and certificates.
// Strictly uses prepared statements via Spring JdbcTemplate.
@Repository
public class CertificateRepository {

    private final JdbcTemplate jdbcTemplate;

    public CertificateRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // RowMapper for LearningPlan
    private final RowMapper<LearningPlan> planRowMapper = (rs, rowNum) -> {
        LearningPlan plan = new LearningPlan();
        plan.setId(rs.getInt("id"));
        plan.setRequestId(rs.getInt("request_id"));
        plan.setSkillId(rs.getInt("skill_id"));
        plan.setLearnerId(rs.getInt("learner_id"));
        plan.setTeacherId(rs.getInt("teacher_id"));
        plan.setPlannedSessions(rs.getInt("planned_sessions"));
        plan.setGoal(rs.getString("goal"));
        plan.setTopicsCovered(rs.getString("topics_covered"));
        plan.setStatus(rs.getString("status"));
        plan.setCreatedAt(rs.getTimestamp("created_at"));
        plan.setCompletedAt(rs.getTimestamp("completed_at"));
        plan.setSkillName(rs.getString("skill_name"));
        plan.setLearnerName(rs.getString("learner_name"));
        plan.setTeacherName(rs.getString("teacher_name"));
        return plan;
    };

    // Creates a new learning plan proposal
    public int createPlan(int requestId, int skillId, int learnerId, int teacherId, int plannedSessions, String goal) {
        String sql = "INSERT INTO learning_plans (request_id, skill_id, learner_id, teacher_id, planned_sessions, goal, status) " +
                     "VALUES (?, ?, ?, ?, ?, ?, 'proposed')";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, requestId);
            ps.setInt(2, skillId);
            ps.setInt(3, learnerId);
            ps.setInt(4, teacherId);
            ps.setInt(5, plannedSessions);
            ps.setString(6, goal);
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKey();
        return key != null ? key.intValue() : 0;
    }

    // Retrieves learning plan by primary ID with joined usernames and skill
    public LearningPlan getPlanById(int planId) {
        String sql = "SELECT p.*, s.name AS skill_name, ul.name AS learner_name, ut.name AS teacher_name " +
                     "FROM learning_plans p " +
                     "JOIN skills s ON p.skill_id = s.id " +
                     "JOIN users ul ON p.learner_id = ul.id " +
                     "JOIN users ut ON p.teacher_id = ut.id " +
                     "WHERE p.id = ?";
        try {
            LearningPlan plan = jdbcTemplate.queryForObject(sql, planRowMapper, planId);
            if (plan != null) {
                plan.setCompletedSessions(countCompletedSessions(plan.getRequestId()));
                plan.setTotalMinutes(sumCompletedMinutes(plan.getRequestId()));
            }
            return plan;
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Retrieves the active or proposed learning plan for a swap request
    public LearningPlan getPlanByRequestId(int requestId) {
        String sql = "SELECT p.*, s.name AS skill_name, ul.name AS learner_name, ut.name AS teacher_name " +
                     "FROM learning_plans p " +
                     "JOIN skills s ON p.skill_id = s.id " +
                     "JOIN users ul ON p.learner_id = ul.id " +
                     "JOIN users ut ON p.teacher_id = ut.id " +
                     "WHERE p.request_id = ? AND p.status != 'cancelled' " +
                     "ORDER BY p.id DESC LIMIT 1";
        try {
            LearningPlan plan = jdbcTemplate.queryForObject(sql, planRowMapper, requestId);
            if (plan != null) {
                plan.setCompletedSessions(countCompletedSessions(plan.getRequestId()));
                plan.setTotalMinutes(sumCompletedMinutes(plan.getRequestId()));
            }
            return plan;
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Confirms a proposed learning plan, moving it to 'active'
    public int confirmPlan(int planId) {
        String sql = "UPDATE learning_plans SET status = 'active' WHERE id = ? AND status = 'proposed'";
        return jdbcTemplate.update(sql, planId);
    }

    // Teacher marks course complete with topics covered summary
    public int teacherMarkComplete(int planId, String topicsCovered) {
        String sql = "UPDATE learning_plans SET status = 'teacher_completed', topics_covered = ? " +
                     "WHERE id = ? AND status = 'active'";
        return jdbcTemplate.update(sql, topicsCovered, planId);
    }

    // Learner confirms course completion
    public int learnerConfirm(int planId) {
        String sql = "UPDATE learning_plans SET status = 'completed', completed_at = NOW() " +
                     "WHERE id = ? AND status = 'teacher_completed'";
        return jdbcTemplate.update(sql, planId);
    }

    // Cancels an active or proposed learning plan halfway
    public int cancelPlan(int planId) {
        String sql = "UPDATE learning_plans SET status = 'cancelled' WHERE id = ? AND status IN ('proposed', 'active')";
        return jdbcTemplate.update(sql, planId);
    }

    // Finds learning plans in teacher_completed status that are 3 or more days old where the learner has not confirmed
    public List<LearningPlan> findPlansNeedingConfirmationReminder() {
        String sql = "SELECT p.*, s.name AS skill_name, ul.name AS learner_name, ut.name AS teacher_name " +
                     "FROM learning_plans p " +
                     "JOIN skills s ON p.skill_id = s.id " +
                     "JOIN users ul ON p.learner_id = ul.id " +
                     "JOIN users ut ON p.teacher_id = ut.id " +
                     "WHERE p.status = 'teacher_completed' " +
                     "AND p.created_at <= DATE_SUB(NOW(), INTERVAL 3 DAY)";
        return jdbcTemplate.query(sql, planRowMapper);
    }

    // Counts confirmed completed sessions for a swap request directly from sessions table
    public int countCompletedSessions(int requestId) {
        String sql = "SELECT COUNT(*) FROM sessions WHERE request_id = ? AND status = 'completed'";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, requestId);
        return count != null ? count : 0;
    }

    // Sums confirmed duration minutes for completed sessions under a swap request
    public int sumCompletedMinutes(int requestId) {
        String sql = "SELECT COALESCE(SUM(duration_minutes), 0) FROM sessions WHERE request_id = ? AND status = 'completed'";
        Integer sum = jdbcTemplate.queryForObject(sql, Integer.class, requestId);
        return sum != null ? sum : 0;
    }

    // Checks if a certificate already exists for a specific (teacher, learner, skill) triplet
    public boolean hasExistingCertificate(int teacherId, int learnerId, int skillId) {
        String sql = "SELECT COUNT(*) FROM certificates WHERE teacher_id = ? AND learner_id = ? AND skill_id = ? AND status = 'valid'";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, teacherId, learnerId, skillId);
        return count != null && count > 0;
    }

    // Checks if an active learning plan already exists for a (teacher, learner, skill) triplet
    public boolean hasActivePlanForTriplet(int teacherId, int learnerId, int skillId) {
        String sql = "SELECT COUNT(*) FROM learning_plans WHERE teacher_id = ? AND learner_id = ? AND skill_id = ? " +
                     "AND status IN ('proposed', 'active', 'teacher_completed', 'completed')";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, teacherId, learnerId, skillId);
        return count != null && count > 0;
    }

    // Checks if either user is blocked or suspended
    public boolean isUserBlockedOrSuspended(int user1, int user2) {
        // 1. Account status check
        String statusSql = "SELECT COUNT(*) FROM users WHERE id IN (?, ?) AND status != 'active'";
        Integer nonActive = jdbcTemplate.queryForObject(statusSql, Integer.class, user1, user2);
        if (nonActive != null && nonActive > 0) return true;

        // 2. Block check
        String blockSql = "SELECT COUNT(*) FROM blocks WHERE (blocker_id = ? AND blocked_id = ?) OR (blocker_id = ? AND blocked_id = ?)";
        Integer blocked = jdbcTemplate.queryForObject(blockSql, Integer.class, user1, user2, user2, user1);
        return blocked != null && blocked > 0;
    }

    // RowMapper for Certificate
    private final RowMapper<Certificate> certRowMapper = (rs, rowNum) -> {
        Certificate cert = new Certificate();
        cert.setId(rs.getInt("id"));
        cert.setCertificateCode(rs.getString("certificate_code"));
        cert.setLearningPlanId(rs.getInt("learning_plan_id"));
        cert.setLearnerId(rs.getInt("learner_id"));
        cert.setTeacherId(rs.getInt("teacher_id"));
        cert.setSkillId(rs.getInt("skill_id"));
        cert.setDisplayName(rs.getString("display_name"));
        cert.setTeacherName(rs.getString("teacher_name"));
        cert.setSkillName(rs.getString("skill_name"));
        cert.setSessionsCount(rs.getInt("sessions_count"));
        cert.setTotalMinutes(rs.getInt("total_minutes"));
        cert.setTopicsCovered(rs.getString("topics_covered"));
        cert.setIssuedAt(rs.getTimestamp("issued_at"));
        cert.setStatus(rs.getString("status"));
        cert.setRevokedReason(rs.getString("revoked_reason"));
        cert.setRevokedAt(rs.getTimestamp("revoked_at"));
        return cert;
    };

    // Creates and persists a new completion certificate record
    public int createCertificate(String certificateCode, int learningPlanId, int learnerId, int teacherId,
                                 int skillId, String displayName, String teacherName, String skillName,
                                 int sessionsCount, int totalMinutes, String topicsCovered) {
        String sql = "INSERT INTO certificates (certificate_code, learning_plan_id, learner_id, teacher_id, " +
                     "skill_id, display_name, teacher_name, skill_name, sessions_count, total_minutes, " +
                     "topics_covered, status, issued_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'valid', NOW())";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, certificateCode);
            ps.setInt(2, learningPlanId);
            ps.setInt(3, learnerId);
            ps.setInt(4, teacherId);
            ps.setInt(5, skillId);
            ps.setString(6, displayName);
            ps.setString(7, teacherName);
            ps.setString(8, skillName);
            ps.setInt(9, sessionsCount);
            ps.setInt(10, totalMinutes);
            ps.setString(11, topicsCovered);
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKey();
        return key != null ? key.intValue() : 0;
    }

    // Retrieves certificate by primary database ID
    public Certificate getCertificateById(int id) {
        String sql = "SELECT * FROM certificates WHERE id = ?";
        try {
            return jdbcTemplate.queryForObject(sql, certRowMapper, id);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Retrieves certificate by public unique certificate code
    public Certificate getCertificateByCode(String code) {
        String sql = "SELECT * FROM certificates WHERE certificate_code = ?";
        try {
            return jdbcTemplate.queryForObject(sql, certRowMapper, code);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Retrieves certificate by associated learning plan ID
    public Certificate getCertificateByPlanId(int planId) {
        String sql = "SELECT * FROM certificates WHERE learning_plan_id = ?";
        try {
            return jdbcTemplate.queryForObject(sql, certRowMapper, planId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Checks whether a certificate code already exists in the database
    public boolean isCodeTaken(String code) {
        String sql = "SELECT COUNT(*) FROM certificates WHERE certificate_code = ?";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, code);
        return count != null && count > 0;
    }

    // Retrieves all certificates for a specific student (either earned as learner or taught as teacher)
    public List<Certificate> getUserCertificates(int userId) {
        String sql = "SELECT * FROM certificates WHERE learner_id = ? OR teacher_id = ? ORDER BY issued_at DESC";
        return jdbcTemplate.query(sql, certRowMapper, userId, userId);
    }

    // Updates recipient display name with audit trail
    public int correctCertificateName(int certId, String newName) {
        String sql = "UPDATE certificates SET display_name = ? WHERE id = ?";
        return jdbcTemplate.update(sql, newName, certId);
    }

    // Revokes an existing certificate with required explanation
    public int revokeCertificate(int certId, String reason) {
        String sql = "UPDATE certificates SET status = 'revoked', revoked_reason = ?, revoked_at = NOW() WHERE id = ?";
        return jdbcTemplate.update(sql, reason, certId);
    }

    // Counts certificates matching optional search query and status filter for admin dashboard
    public int countAdminCertificates(String search, String status) {
        String cleanSearch = search != null ? search.trim() : "";
        String cleanStatus = status != null ? status.trim().toLowerCase() : "all";
        String pattern = "%" + cleanSearch + "%";

        String sql = "SELECT COUNT(*) FROM certificates c " +
                     "WHERE (? = '' OR c.certificate_code LIKE ? OR c.display_name LIKE ? OR c.teacher_name LIKE ? OR c.skill_name LIKE ?) " +
                     "AND (? = 'all' OR c.status = ?)";

        Integer count = jdbcTemplate.queryForObject(sql, Integer.class,
                cleanSearch, pattern, pattern, pattern, pattern,
                cleanStatus, cleanStatus);
        return count != null ? count : 0;
    }

    // Retrieves paginated list of certificates with learner and teacher account details for administrative oversight
    public List<Map<String, Object>> searchAdminCertificates(String search, String status, int limit, int offset) {
        String cleanSearch = search != null ? search.trim() : "";
        String cleanStatus = status != null ? status.trim().toLowerCase() : "all";
        String pattern = "%" + cleanSearch + "%";

        String sql = "SELECT c.*, " +
                     "  ul.name AS learner_user_name, ul.email AS learner_email, ul.college AS learner_college, " +
                     "  ut.name AS teacher_user_name, ut.email AS teacher_email, ut.college AS teacher_college " +
                     "FROM certificates c " +
                     "JOIN users ul ON c.learner_id = ul.id " +
                     "JOIN users ut ON c.teacher_id = ut.id " +
                     "WHERE (? = '' OR c.certificate_code LIKE ? OR c.display_name LIKE ? OR c.teacher_name LIKE ? OR c.skill_name LIKE ?) " +
                     "AND (? = 'all' OR c.status = ?)" +
                     "ORDER BY c.issued_at DESC " +
                     "LIMIT ? OFFSET ?";

        return jdbcTemplate.queryForList(sql,
                cleanSearch, pattern, pattern, pattern, pattern,
                cleanStatus, cleanStatus,
                limit, offset);
    }
}
