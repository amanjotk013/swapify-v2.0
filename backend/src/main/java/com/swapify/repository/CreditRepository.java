package com.swapify.repository;

import com.swapify.model.CreditBalance;
import com.swapify.model.CreditTransaction;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Data access layer for credit accounts, transaction ledger, and anti-cheating audit queries.
@Repository
public class CreditRepository {

    private final JdbcTemplate jdbcTemplate;

    // RowMapper for CreditBalance
    private final RowMapper<CreditBalance> balanceRowMapper = (rs, rowNum) -> new CreditBalance(
            rs.getInt("user_id"),
            rs.getInt("available_balance"),
            rs.getInt("pending_balance")
    );

    // RowMapper for CreditTransaction
    private final RowMapper<CreditTransaction> transactionRowMapper = (rs, rowNum) -> {
        Integer sessionId = rs.getObject("session_id") != null ? rs.getInt("session_id") : null;
        return new CreditTransaction(
                rs.getInt("id"),
                rs.getInt("user_id"),
                sessionId,
                rs.getString("type"),
                rs.getInt("amount"),
                rs.getString("status"),
                rs.getString("reason"),
                rs.getTimestamp("created_at"),
                rs.getTimestamp("release_at")
        );
    };

    public CreditRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Retrieves or creates a credit account without locking (for fast reads)
    public CreditBalance getOrCreateAccount(int userId) {
        String insertSql = "INSERT IGNORE INTO credit_accounts (user_id, available_balance, pending_balance) VALUES (?, 0, 0)";
        jdbcTemplate.update(insertSql, userId);

        String selectSql = "SELECT user_id, available_balance, pending_balance FROM credit_accounts WHERE user_id = ?";
        return jdbcTemplate.queryForObject(selectSql, balanceRowMapper, userId);
    }

    // Selects and locks a credit account row with FOR UPDATE inside a transaction
    public CreditBalance lockAccountForUpdate(int userId) {
        String insertSql = "INSERT IGNORE INTO credit_accounts (user_id, available_balance, pending_balance) VALUES (?, 0, 0)";
        jdbcTemplate.update(insertSql, userId);

        String lockSql = "SELECT user_id, available_balance, pending_balance FROM credit_accounts WHERE user_id = ? FOR UPDATE";
        return jdbcTemplate.queryForObject(lockSql, balanceRowMapper, userId);
    }

    // Modifies available and pending balances for a user account
    public void updateBalances(int userId, int availableDelta, int pendingDelta) {
        String sql = "UPDATE credit_accounts SET available_balance = available_balance + ?, pending_balance = pending_balance + ? WHERE user_id = ?";
        jdbcTemplate.update(sql, availableDelta, pendingDelta, userId);
    }

    // Records a new immutable credit transaction in the ledger
    public void insertTransaction(int userId, Integer sessionId, String type, int amount, String status, String reason, Timestamp releaseAt) {
        String sql = "INSERT INTO credit_transactions (user_id, session_id, type, amount, status, reason, release_at) VALUES (?, ?, ?, ?, ?, ?, ?)";
        jdbcTemplate.update(sql, userId, sessionId, type, amount, status, reason, releaseAt);
    }

    // Checks if a one-time transaction type has already been granted to a user (e.g. signup_bonus, profile_bonus)
    public boolean hasTransactionType(int userId, String type) {
        String sql = "SELECT COUNT(*) FROM credit_transactions WHERE user_id = ? AND type = ?";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId, type);
        return count != null && count > 0;
    }

    // Checks if a session has already paid a specific transaction type to a user
    public boolean hasSessionTransactionType(int sessionId, int userId, String type) {
        String sql = "SELECT COUNT(*) FROM credit_transactions WHERE session_id = ? AND user_id = ? AND type = ?";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, sessionId, userId, type);
        return count != null && count > 0;
    }

    // Counts how many teach skills a user currently has in their profile
    public int countTeachSkills(int userId) {
        String sql = "SELECT COUNT(*) FROM user_skills WHERE user_id = ? AND type = 'teach'";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId);
        return count != null ? count : 0;
    }

    // Retrieves paginated transaction history for a user
    public List<CreditTransaction> getUserTransactions(int userId, int limit, int offset) {
        String sql = "SELECT id, user_id, session_id, type, amount, status, reason, created_at, release_at FROM credit_transactions " +
                     "WHERE user_id = ? ORDER BY id DESC LIMIT ? OFFSET ?";
        return jdbcTemplate.query(sql, transactionRowMapper, userId, limit, offset);
    }

    // Counts total transactions for a user
    public int countUserTransactions(int userId) {
        String sql = "SELECT COUNT(*) FROM credit_transactions WHERE user_id = ?";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId);
        return count != null ? count : 0;
    }

    // Finds pending transactions that are due for release (24 hours passed, not frozen or reversed)
    public List<CreditTransaction> findPendingDueForRelease(Timestamp now) {
        String sql = "SELECT id, user_id, session_id, type, amount, status, reason, created_at, release_at FROM credit_transactions " +
                     "WHERE status = 'pending' AND release_at IS NOT NULL AND release_at <= ?";
        return jdbcTemplate.query(sql, transactionRowMapper, now);
    }

    // Updates transaction status
    public void updateTransactionStatus(int transactionId, String status) {
        String sql = "UPDATE credit_transactions SET status = ? WHERE id = ?";
        jdbcTemplate.update(sql, status, transactionId);
    }

    // Freezes all transactions associated with a reported session
    public int freezeSessionTransactions(int sessionId) {
        String sql = "UPDATE credit_transactions SET status = 'frozen' WHERE session_id = ? AND status = 'pending'";
        return jdbcTemplate.update(sql, sessionId);
    }

    // Freezes pending transactions for sessions between two users (e.g. on safety report)
    public int freezePendingTransactionsBetween(int user1, int user2) {
        String sql = "UPDATE credit_transactions ct " +
                     "JOIN sessions s ON ct.session_id = s.id " +
                     "JOIN swap_requests r ON s.request_id = r.id " +
                     "SET ct.status = 'frozen' " +
                     "WHERE ((r.sender_id = ? AND r.receiver_id = ?) OR (r.sender_id = ? AND r.receiver_id = ?)) " +
                     "AND ct.status = 'pending'";
        return jdbcTemplate.update(sql, user1, user2, user2, user1);
    }

    // Checks if either user is suspended, mutually blocked, or has an open safety report
    public boolean isUserBlockedSuspendedOrReported(int user1, int user2) {
        // 1. Suspended check
        String suspendedSql = "SELECT COUNT(*) FROM users WHERE id IN (?, ?) AND status = 'suspended'";
        Integer suspended = jdbcTemplate.queryForObject(suspendedSql, Integer.class, user1, user2);
        if (suspended != null && suspended > 0) return true;

        // 2. Block check
        String blockSql = "SELECT COUNT(*) FROM blocks WHERE (blocker_id = ? AND blocked_id = ?) OR (blocker_id = ? AND blocked_id = ?)";
        Integer blocked = jdbcTemplate.queryForObject(blockSql, Integer.class, user1, user2, user2, user1);
        if (blocked != null && blocked > 0) return true;

        // 3. Report check
        String reportSql = "SELECT COUNT(*) FROM reports WHERE ((reporter_id = ? AND reported_user_id = ?) OR (reporter_id = ? AND reported_user_id = ?)) AND status IN ('pending', 'reviewed')";
        Integer reported = jdbcTemplate.queryForObject(reportSql, Integer.class, user1, user2, user2, user1);
        return reported != null && reported > 0;
    }

    // Checks if a user has ever completed a session as the teacher
    public boolean hasEverTaughtSession(int userId) {
        String sql = "SELECT COUNT(*) FROM credit_transactions WHERE user_id = ? AND type = 'session_earn'";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId);
        return count != null && count > 0;
    }

    // Calculates credits earned by user today (excluding reversals)
    public int getCreditsEarnedSince(int userId, Timestamp since) {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM credit_transactions " +
                     "WHERE user_id = ? AND amount > 0 AND type IN ('session_earn', 'demand_bonus', 'review_bonus', 'first_session_bonus') " +
                     "AND created_at >= ?";
        Integer sum = jdbcTemplate.queryForObject(sql, Integer.class, userId, since);
        return sum != null ? sum : 0;
    }

    // Counts credited sessions between two users within a time window
    public int countCreditedSessionsBetween(int user1, int user2, Timestamp since) {
        String sql = "SELECT COUNT(DISTINCT s.id) FROM sessions s " +
                     "JOIN swap_requests r ON s.request_id = r.id " +
                     "JOIN credit_transactions t ON t.session_id = s.id " +
                     "WHERE ((r.sender_id = ? AND r.receiver_id = ?) OR (r.sender_id = ? AND r.receiver_id = ?)) " +
                     "AND s.status = 'completed' AND s.created_at >= ?";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, user1, user2, user2, user1, since);
        return count != null ? count : 0;
    }

    // Checks if user currently has an active profile boost
    public boolean hasActiveBoost(int userId) {
        String sql = "SELECT COUNT(*) FROM profile_boosts WHERE user_id = ? AND is_active = TRUE AND ends_at > NOW()";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId);
        return count != null && count > 0;
    }

    // Retrieves current active profile boost record for user if any
    public Map<String, Object> getActiveBoost(int userId) {
        String sql = "SELECT id, user_id, starts_at, ends_at, is_active FROM profile_boosts " +
                     "WHERE user_id = ? AND is_active = TRUE AND ends_at > NOW() " +
                     "ORDER BY ends_at DESC LIMIT 1";
        try {
            return jdbcTemplate.queryForMap(sql, userId);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Retrieves a single credit transaction by ID
    public CreditTransaction getTransactionById(int id) {
        String sql = "SELECT id, user_id, session_id, type, amount, status, reason, release_at, created_at " +
                     "FROM credit_transactions WHERE id = ?";
        try {
            return jdbcTemplate.queryForObject(sql, transactionRowMapper, id);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Retrieves system-wide credit economy overview metrics for admin dashboard
    public Map<String, Object> getCreditOverview() {
        Map<String, Object> map = new LinkedHashMap<>();
        Integer totalAvailable = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(available_balance), 0) FROM credit_accounts", Integer.class);
        Integer totalPending = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(pending_balance), 0) FROM credit_accounts", Integer.class);
        Integer totalAccounts = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM credit_accounts", Integer.class);
        Integer totalTransactions = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM credit_transactions", Integer.class);
        Integer activeBoosts = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM profile_boosts WHERE is_active = TRUE AND ends_at > NOW()", Integer.class);
        Integer frozenCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM credit_transactions WHERE status = 'frozen'", Integer.class);

        int avail = totalAvailable != null ? totalAvailable : 0;
        int pend = totalPending != null ? totalPending : 0;

        map.put("totalAvailableCredits", avail);
        map.put("totalPendingCredits", pend);
        map.put("totalCreditsInCirculation", avail + pend);
        map.put("totalAccounts", totalAccounts != null ? totalAccounts : 0);
        map.put("totalTransactions", totalTransactions != null ? totalTransactions : 0);
        map.put("activeBoosts", activeBoosts != null ? activeBoosts : 0);
        map.put("frozenTransactions", frozenCount != null ? frozenCount : 0);

        List<Map<String, Object>> breakdown = jdbcTemplate.queryForList(
                "SELECT type, COUNT(*) as count, COALESCE(SUM(amount), 0) as total_amount FROM credit_transactions GROUP BY type ORDER BY count DESC"
        );
        map.put("breakdown", breakdown);

        return map;
    }

    // Identifies suspicious student trading pairs for admin review
    public List<Map<String, Object>> getFlaggedPairs() {
        List<Map<String, Object>> results = new ArrayList<>();

        // 1. Excessive trading (> 3 credited sessions between the same pair in 7 days)
        String sqlExcessive =
            "SELECT " +
            "  LEAST(r.sender_id, r.receiver_id) AS user_a_id, " +
            "  u1.name AS user_a_name, " +
            "  u1.email AS user_a_email, " +
            "  GREATEST(r.sender_id, r.receiver_id) AS user_b_id, " +
            "  u2.name AS user_b_name, " +
            "  u2.email AS user_b_email, " +
            "  COUNT(DISTINCT s.id) AS session_count, " +
            "  'Excessive credit trading (> 3 sessions in 7 days)' AS flag_reason " +
            "FROM sessions s " +
            "JOIN swap_requests r ON s.request_id = r.id " +
            "JOIN credit_transactions t ON t.session_id = s.id " +
            "JOIN users u1 ON LEAST(r.sender_id, r.receiver_id) = u1.id " +
            "JOIN users u2 ON GREATEST(r.sender_id, r.receiver_id) = u2.id " +
            "WHERE s.status = 'completed' AND s.created_at >= DATE_SUB(NOW(), INTERVAL 7 DAY) " +
            "GROUP BY LEAST(r.sender_id, r.receiver_id), GREATEST(r.sender_id, r.receiver_id), u1.name, u1.email, u2.name, u2.email " +
            "HAVING COUNT(DISTINCT s.id) > 3";
        results.addAll(jdbcTemplate.queryForList(sqlExcessive));

        // 2. Single-source earner (earns exclusively from one single other account)
        String sqlSingleSource =
            "SELECT " +
            "  t.user_id AS user_a_id, " +
            "  ue.name AS user_a_name, " +
            "  ue.email AS user_a_email, " +
            "  (CASE WHEN r.sender_id = t.user_id THEN r.receiver_id ELSE r.sender_id END) AS user_b_id, " +
            "  us.name AS user_b_name, " +
            "  us.email AS user_b_email, " +
            "  COUNT(DISTINCT t.session_id) AS session_count, " +
            "  'Exclusive single-partner earner (100% of credits earned from one account)' AS flag_reason " +
            "FROM credit_transactions t " +
            "JOIN sessions s ON t.session_id = s.id " +
            "JOIN swap_requests r ON s.request_id = r.id " +
            "JOIN users ue ON t.user_id = ue.id " +
            "JOIN users us ON (CASE WHEN r.sender_id = t.user_id THEN r.receiver_id ELSE r.sender_id END) = us.id " +
            "WHERE t.type = 'session_earn' AND t.status IN ('available', 'pending') " +
            "GROUP BY t.user_id, ue.name, ue.email, (CASE WHEN r.sender_id = t.user_id THEN r.receiver_id ELSE r.sender_id END), us.name, us.email " +
            "HAVING session_count >= 2 AND ( " +
            "  SELECT COUNT(DISTINCT CASE WHEN r2.sender_id = t.user_id THEN r2.receiver_id ELSE r2.sender_id END) " +
            "  FROM credit_transactions t2 " +
            "  JOIN sessions s2 ON t2.session_id = s2.id " +
            "  JOIN swap_requests r2 ON s2.request_id = r2.id " +
            "  WHERE t2.user_id = t.user_id AND t2.type = 'session_earn' AND t2.status IN ('available', 'pending') " +
            ") = 1";
        results.addAll(jdbcTemplate.queryForList(sqlSingleSource));

        return results;
    }

    // Searches system-wide credit transactions ledger for administrative audits
    public List<Map<String, Object>> searchAdminLedger(Integer userId, String type, String status, String search, int limit, int offset) {
        StringBuilder sql = new StringBuilder(
                "SELECT t.id, t.user_id, u.name AS user_name, u.email AS user_email, " +
                "t.session_id, t.type, t.amount, t.status, t.reason, t.release_at, t.created_at " +
                "FROM credit_transactions t " +
                "JOIN users u ON t.user_id = u.id " +
                "WHERE 1=1 "
        );
        List<Object> params = new ArrayList<>();

        if (userId != null && userId > 0) {
            sql.append("AND t.user_id = ? ");
            params.add(userId);
        }
        if (type != null && !type.trim().isEmpty() && !"all".equalsIgnoreCase(type.trim())) {
            sql.append("AND t.type = ? ");
            params.add(type.trim().toLowerCase());
        }
        if (status != null && !status.trim().isEmpty() && !"all".equalsIgnoreCase(status.trim())) {
            sql.append("AND t.status = ? ");
            params.add(status.trim().toLowerCase());
        }
        if (search != null && !search.trim().isEmpty()) {
            sql.append("AND (u.name LIKE ? OR u.email LIKE ? OR t.reason LIKE ?) ");
            String pat = "%" + search.trim() + "%";
            params.add(pat);
            params.add(pat);
            params.add(pat);
        }

        sql.append("ORDER BY t.id DESC LIMIT ? OFFSET ?");
        params.add(limit);
        params.add(offset);

        return jdbcTemplate.queryForList(sql.toString(), params.toArray());
    }

    // Counts matching transactions for administrative pagination
    public int countAdminLedger(Integer userId, String type, String status, String search) {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) FROM credit_transactions t JOIN users u ON t.user_id = u.id WHERE 1=1 "
        );
        List<Object> params = new ArrayList<>();

        if (userId != null && userId > 0) {
            sql.append("AND t.user_id = ? ");
            params.add(userId);
        }
        if (type != null && !type.trim().isEmpty() && !"all".equalsIgnoreCase(type.trim())) {
            sql.append("AND t.type = ? ");
            params.add(type.trim().toLowerCase());
        }
        if (status != null && !status.trim().isEmpty() && !"all".equalsIgnoreCase(status.trim())) {
            sql.append("AND t.status = ? ");
            params.add(status.trim().toLowerCase());
        }
        if (search != null && !search.trim().isEmpty()) {
            sql.append("AND (u.name LIKE ? OR u.email LIKE ? OR t.reason LIKE ?) ");
            String pat = "%" + search.trim() + "%";
            params.add(pat);
            params.add(pat);
            params.add(pat);
        }

        Integer count = jdbcTemplate.queryForObject(sql.toString(), Integer.class, params.toArray());
        return count != null ? count : 0;
    }
}
