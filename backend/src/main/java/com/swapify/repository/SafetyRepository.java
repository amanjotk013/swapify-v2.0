package com.swapify.repository;

import com.swapify.model.BlockedUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

// Repository class handling database queries for safety reports, student blocking, and unblocking.
// Replicates queries found in queries/safetyQueries.js.
@Repository
public class SafetyRepository {

    private final JdbcTemplate jdbcTemplate;

    // Constructor injection for Spring JdbcTemplate
    public SafetyRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Checks whether an open report already exists from this reporter for this student.
    public boolean checkOpenReport(Integer reporterId, Integer reportedUserId) {
        String sql = "SELECT COUNT(*) FROM reports " +
                     "WHERE reporter_id = ? AND reported_user_id = ? AND status IN ('pending', 'reviewed')";

        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, reporterId, reportedUserId);
        return count != null && count > 0;
    }

    // Submits a new safety report with initial status 'pending'.
    public void createReport(Integer reporterId, Integer reportedUserId, String reason, String details) {
        String sql = "INSERT INTO reports (reporter_id, reported_user_id, reason, details, status) " +
                     "VALUES (?, ?, ?, ?, 'pending')";

        jdbcTemplate.update(sql, reporterId, reportedUserId, reason, details);
    }

    // Checks whether blockerId has already blocked blockedId.
    public boolean checkIsBlocked(Integer blockerId, Integer blockedId) {
        String sql = "SELECT COUNT(*) FROM blocks " +
                     "WHERE blocker_id = ? AND blocked_id = ?";

        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, blockerId, blockedId);
        return count != null && count > 0;
    }

    // Blocks another user by creating a record in the blocks table.
    public void createBlock(Integer blockerId, Integer blockedId) {
        String sql = "INSERT INTO blocks (blocker_id, blocked_id) " +
                     "VALUES (?, ?)";

        jdbcTemplate.update(sql, blockerId, blockedId);
    }

    // Unblocks a student by deleting their block record.
    public int removeBlock(Integer blockerId, Integer blockedId) {
        String sql = "DELETE FROM blocks " +
                     "WHERE blocker_id = ? AND blocked_id = ?";

        return jdbcTemplate.update(sql, blockerId, blockedId);
    }

    // Retrieves all students blocked by the logged-in student.
    public List<BlockedUser> getBlockedUsers(Integer blockerId) {
        String sql = "SELECT b.id AS block_id, b.blocked_id, b.created_at, " +
                     "u.name, u.college, u.city, u.photo_url " +
                     "FROM blocks b " +
                     "JOIN users u ON b.blocked_id = u.id " +
                     "WHERE b.blocker_id = ? " +
                     "ORDER BY b.created_at DESC";

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            BlockedUser user = new BlockedUser();
            user.setBlockId(rs.getInt("block_id"));
            user.setId(rs.getInt("blocked_id"));
            user.setName(rs.getString("name"));
            user.setCollege(rs.getString("college"));
            user.setCity(rs.getString("city"));
            String photo = rs.getString("photo_url");
            user.setPhotoUrl(photo != null && !photo.trim().isEmpty() ? photo : "/images/default-avatar.png");
            user.setBlockedAt(rs.getTimestamp("created_at"));
            return user;
        }, blockerId);
    }

    // Cancels any pending or accepted swap proposals between two blocked users.
    public int cancelRequestsBetweenUsers(Integer user1, Integer user2) {
        String sql = "UPDATE swap_requests " +
                     "SET status = 'cancelled' " +
                     "WHERE ((sender_id = ? AND receiver_id = ?) OR (sender_id = ? AND receiver_id = ?)) " +
                     "  AND status IN ('pending', 'accepted')";

        return jdbcTemplate.update(sql, user1, user2, user2, user1);
    }

    // Cancels any scheduled or confirmed learning sessions and revokes video room tokens between two blocked users.
    public int cancelSessionsBetweenUsers(Integer user1, Integer user2) {
        String sql = "UPDATE sessions s " +
                     "JOIN swap_requests sr ON s.request_id = sr.id " +
                     "SET s.status = 'cancelled', s.video_room_token = NULL " +
                     "WHERE ((sr.sender_id = ? AND sr.receiver_id = ?) OR (sr.sender_id = ? AND sr.receiver_id = ?)) " +
                     "  AND s.status IN ('scheduled', 'confirmed')";

        return jdbcTemplate.update(sql, user1, user2, user2, user1);
    }
}
