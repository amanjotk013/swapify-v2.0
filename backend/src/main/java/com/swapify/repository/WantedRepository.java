package com.swapify.repository;

import com.swapify.model.WantedPost;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

// Repository class managing SQL queries for the student skill wanted board.
// Interfaces with the "wanted_posts" table joined with users, skills, and categories.
@Repository
public class WantedRepository {

    private final JdbcTemplate jdbcTemplate;

    public WantedRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // RowMapper converting SQL query rows into WantedPost objects
    private final RowMapper<WantedPost> wantedPostRowMapper = (rs, rowNum) -> {
        WantedPost post = new WantedPost();
        post.setId(rs.getInt("id"));
        post.setUserId(rs.getInt("user_id"));
        post.setSkillId(rs.getInt("skill_id"));
        post.setNote(rs.getString("note"));
        post.setStatus(rs.getString("status"));
        post.setCreatedAt(rs.getTimestamp("created_at"));
        post.setExpiresAt(rs.getTimestamp("expires_at"));

        post.setUserName(rs.getString("user_name"));
        post.setUserCollege(rs.getString("user_college"));
        post.setUserCity(rs.getString("user_city"));
        post.setUserPhoto(rs.getString("user_photo"));

        post.setSkillName(rs.getString("skill_name"));
        post.setCategoryId(rs.getInt("category_id"));
        post.setCategoryName(rs.getString("category_name"));
        post.setIsInDemand(rs.getBoolean("is_in_demand"));

        return post;
    };

    // Inserts a new wanted post and returns generated ID
    public int createPost(int userId, int skillId, String note, Timestamp expiresAt) {
        String sql = "INSERT INTO wanted_posts (user_id, skill_id, note, status, created_at, expires_at) " +
                     "VALUES (?, ?, ?, 'open', NOW(), ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        this.jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, userId);
            ps.setInt(2, skillId);
            ps.setString(3, note);
            ps.setTimestamp(4, expiresAt);
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKey();
        return key != null ? key.intValue() : 0;
    }

    // Counts how many currently open posts a specific student has
    public int countOpenPostsByUser(int userId) {
        String sql = "SELECT COUNT(*) FROM wanted_posts WHERE user_id = ? AND status = 'open' AND expires_at > NOW()";
        Integer count = this.jdbcTemplate.queryForObject(sql, Integer.class, userId);
        return count != null ? count : 0;
    }

    // Finds a single wanted post by its primary ID
    public WantedPost findById(int id) {
        String sql = "SELECT wp.id, wp.user_id, wp.skill_id, wp.note, wp.status, wp.created_at, wp.expires_at, " +
                     "u.name AS user_name, u.college AS user_college, u.city AS user_city, u.photo_url AS user_photo, " +
                     "s.name AS skill_name, s.category_id, s.is_in_demand, c.name AS category_name " +
                     "FROM wanted_posts wp " +
                     "JOIN users u ON wp.user_id = u.id " +
                     "JOIN skills s ON wp.skill_id = s.id " +
                     "JOIN categories c ON s.category_id = c.id " +
                     "WHERE wp.id = ?";
        try {
            return this.jdbcTemplate.queryForObject(sql, wantedPostRowMapper, id);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Retrieves paginated list of wanted posts matching search, category, status, or user filter
    public List<WantedPost> getPosts(String search, Integer categoryId, Integer skillId, String status, Integer userIdFilter, int limit, int offset) {
        StringBuilder sql = new StringBuilder(
                "SELECT wp.id, wp.user_id, wp.skill_id, wp.note, wp.status, wp.created_at, wp.expires_at, " +
                "u.name AS user_name, u.college AS user_college, u.city AS user_city, u.photo_url AS user_photo, " +
                "s.name AS skill_name, s.category_id, s.is_in_demand, c.name AS category_name " +
                "FROM wanted_posts wp " +
                "JOIN users u ON wp.user_id = u.id " +
                "JOIN skills s ON wp.skill_id = s.id " +
                "JOIN categories c ON s.category_id = c.id " +
                "WHERE 1=1 "
        );
        List<Object> params = new ArrayList<>();

        if (status != null && !status.trim().isEmpty() && !"all".equalsIgnoreCase(status.trim())) {
            sql.append("AND wp.status = ? ");
            params.add(status.trim().toLowerCase());
        }

        if (userIdFilter != null && userIdFilter > 0) {
            sql.append("AND wp.user_id = ? ");
            params.add(userIdFilter);
        }

        if (categoryId != null && categoryId > 0) {
            sql.append("AND s.category_id = ? ");
            params.add(categoryId);
        }

        if (skillId != null && skillId > 0) {
            sql.append("AND wp.skill_id = ? ");
            params.add(skillId);
        }

        if (search != null && !search.trim().isEmpty()) {
            sql.append("AND (s.name LIKE ? OR wp.note LIKE ? OR u.name LIKE ? OR u.college LIKE ?) ");
            String pat = "%" + search.trim() + "%";
            params.add(pat);
            params.add(pat);
            params.add(pat);
            params.add(pat);
        }

        sql.append("ORDER BY wp.created_at DESC LIMIT ? OFFSET ?");
        params.add(limit);
        params.add(offset);

        return this.jdbcTemplate.query(sql.toString(), wantedPostRowMapper, params.toArray());
    }

    // Counts total matching wanted posts for pagination
    public int countPosts(String search, Integer categoryId, Integer skillId, String status, Integer userIdFilter) {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) " +
                "FROM wanted_posts wp " +
                "JOIN users u ON wp.user_id = u.id " +
                "JOIN skills s ON wp.skill_id = s.id " +
                "JOIN categories c ON s.category_id = c.id " +
                "WHERE 1=1 "
        );
        List<Object> params = new ArrayList<>();

        if (status != null && !status.trim().isEmpty() && !"all".equalsIgnoreCase(status.trim())) {
            sql.append("AND wp.status = ? ");
            params.add(status.trim().toLowerCase());
        }

        if (userIdFilter != null && userIdFilter > 0) {
            sql.append("AND wp.user_id = ? ");
            params.add(userIdFilter);
        }

        if (categoryId != null && categoryId > 0) {
            sql.append("AND s.category_id = ? ");
            params.add(categoryId);
        }

        if (skillId != null && skillId > 0) {
            sql.append("AND wp.skill_id = ? ");
            params.add(skillId);
        }

        if (search != null && !search.trim().isEmpty()) {
            sql.append("AND (s.name LIKE ? OR wp.note LIKE ? OR u.name LIKE ? OR u.college LIKE ?) ");
            String pat = "%" + search.trim() + "%";
            params.add(pat);
            params.add(pat);
            params.add(pat);
            params.add(pat);
        }

        Integer count = this.jdbcTemplate.queryForObject(sql.toString(), Integer.class, params.toArray());
        return count != null ? count : 0;
    }

    // Updates post status to 'closed'
    public int closePost(int postId, int userId) {
        String sql = "UPDATE wanted_posts SET status = 'closed' WHERE id = ? AND user_id = ?";
        return this.jdbcTemplate.update(sql, postId, userId);
    }

    // Closes post unconditionally (for admin use)
    public int closePostAdmin(int postId) {
        String sql = "UPDATE wanted_posts SET status = 'closed' WHERE id = ?";
        return this.jdbcTemplate.update(sql, postId);
    }

    // Deletes a post completely
    public int deletePost(int postId) {
        String sql = "DELETE FROM wanted_posts WHERE id = ?";
        return this.jdbcTemplate.update(sql, postId);
    }
}
