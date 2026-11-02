package com.swapify.repository;

import com.swapify.model.ReviewItem;
import com.swapify.model.ReviewerInfo;
import com.swapify.model.SkillItem;
import com.swapify.model.User;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Repository class managing raw SQL queries and prepared statements for users and profiles.
// Uses Spring JdbcTemplate to communicate with MySQL directly (no JPA or Hibernate).
@Repository
public class UserRepository {

    private final JdbcTemplate jdbcTemplate;

    // Injects JdbcTemplate
    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // RowMapper to map database result set into a User object
    private RowMapper<User> userRowMapper = new RowMapper<User>() {
        @Override
        public User mapRow(ResultSet rs, int rowNum) throws SQLException {
            User user = new User();
            user.setId(rs.getInt("id"));
            user.setName(rs.getString("name"));
            user.setEmail(rs.getString("email"));
            try {
                user.setPasswordHash(rs.getString("password_hash"));
            } catch (SQLException ignored) {
            }
            try {
                user.setRole(rs.getString("role"));
            } catch (SQLException ignored) {
            }
            user.setCollege(rs.getString("college"));
            user.setCity(rs.getString("city"));
            user.setBio(rs.getString("bio"));
            user.setPhotoUrl(rs.getString("photo_url"));
            user.setAvailability(rs.getString("availability"));
            user.setMeetingMode(rs.getString("meeting_mode"));
            try {
                user.setStatus(rs.getString("status"));
            } catch (SQLException ignored) {
            }
            user.setCreatedAt(rs.getTimestamp("created_at"));
            return user;
        }
    };

    // Finds a user by email address (used during login and registration duplicate checks).
    public User findByEmail(String email) {
        String sql = "SELECT id, name, email, password_hash, role, college, city, bio, photo_url, availability, meeting_mode, status, created_at FROM users WHERE email = ? LIMIT 1";
        try {
            return this.jdbcTemplate.queryForObject(sql, this.userRowMapper, email);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Finds a user by ID (used for private profile and auth checks).
    public User findById(Integer id) {
        String sql = "SELECT id, name, email, password_hash, role, college, city, bio, photo_url, availability, meeting_mode, status, created_at FROM users WHERE id = ? LIMIT 1";
        try {
            return this.jdbcTemplate.queryForObject(sql, this.userRowMapper, id);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Finds a public active user profile by ID (excludes password_hash and email).
    public User findPublicById(Integer id) {
        String sql = "SELECT id, name, college, city, bio, photo_url, availability, meeting_mode, created_at FROM users WHERE id = ? AND status = 'active' LIMIT 1";
        try {
            return this.jdbcTemplate.queryForObject(sql, new RowMapper<User>() {
                @Override
                public User mapRow(ResultSet rs, int rowNum) throws SQLException {
                    User user = new User();
                    user.setId(rs.getInt("id"));
                    user.setName(rs.getString("name"));
                    user.setCollege(rs.getString("college"));
                    user.setCity(rs.getString("city"));
                    user.setBio(rs.getString("bio"));
                    user.setPhotoUrl(rs.getString("photo_url"));
                    user.setAvailability(rs.getString("availability"));
                    user.setMeetingMode(rs.getString("meeting_mode"));
                    user.setCreatedAt(rs.getTimestamp("created_at"));
                    return user;
                }
            }, id);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    // Inserts a new student record into MySQL and returns the generated user ID.
    public Integer create(String name, String email, String passwordHash, String college, String city) {
        String sql = "INSERT INTO users (name, email, password_hash, college, city) VALUES (?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        this.jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, name);
            ps.setString(2, email);
            ps.setString(3, passwordHash);
            ps.setString(4, college);
            ps.setString(5, city);
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKey();
        return key != null ? key.intValue() : null;
    }

    // Updates profile information for the private edit profile page.
    public void updateProfile(Integer id, String name, String bio, String college, String city, String availability, String meetingMode) {
        String sql = "UPDATE users SET name = ?, bio = ?, college = ?, city = ?, availability = ?, meeting_mode = ? WHERE id = ?";
        this.jdbcTemplate.update(sql, name, bio, college, city, availability, meetingMode, id);
    }

    // Updates a user's photo URL in the database.
    public void updatePhoto(Integer id, String photoUrl) {
        String sql = "UPDATE users SET photo_url = ? WHERE id = ?";
        this.jdbcTemplate.update(sql, photoUrl, id);
    }

    // Retrieves skills taught or learned by a user for profile display.
    public List<SkillItem> getUserSkills(Integer userId) {
        String sql = "SELECT us.id, us.skill_id, us.type, us.level, us.description, s.name AS skill_name, c.name AS category_name " +
                     "FROM user_skills us " +
                     "JOIN skills s ON us.skill_id = s.id " +
                     "JOIN categories c ON s.category_id = c.id " +
                     "WHERE us.user_id = ? " +
                     "ORDER BY us.type DESC, s.name ASC";

        return this.jdbcTemplate.query(sql, (rs, rowNum) -> {
            SkillItem item = new SkillItem();
            item.setId(rs.getInt("id"));
            item.setSkillId(rs.getInt("skill_id"));
            item.setType(rs.getString("type"));
            item.setLevel(rs.getString("level"));
            item.setDescription(rs.getString("description"));
            item.setSkillName(rs.getString("skill_name"));
            item.setCategoryName(rs.getString("category_name"));
            return item;
        }, userId);
    }

    // Retrieves rating metrics (total reviews and average rating) for a student.
    public Map<String, Object> getUserRatingStats(Integer userId) {
        String sql = "SELECT COUNT(*) AS total_reviews, COALESCE(ROUND(AVG(rating), 1), 0) AS average_rating FROM reviews WHERE reviewee_id = ?";
        try {
            return this.jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("count", rs.getInt("total_reviews"));
                map.put("average", rs.getDouble("average_rating"));
                return map;
            }, userId);
        } catch (EmptyResultDataAccessException e) {
            Map<String, Object> defaultMap = new LinkedHashMap<>();
            defaultMap.put("count", 0);
            defaultMap.put("average", 0.0);
            return defaultMap;
        }
    }

    // Counts the total number of completed swaps for a student.
    public int countCompletedSwaps(Integer userId) {
        String sql = "SELECT COUNT(*) AS total_completed FROM swap_requests " +
                     "WHERE (sender_id = ? OR receiver_id = ?) AND status = 'completed'";
        Integer count = this.jdbcTemplate.queryForObject(sql, Integer.class, userId, userId);
        return count != null ? count : 0;
    }

    // Retrieves the most recent public reviews left for a student.
    public List<ReviewItem> getUserReviews(Integer userId) {
        String sql = "SELECT r.id, r.rating, r.comment, r.created_at, " +
                     "u.id AS reviewer_id, u.name AS reviewer_name, u.photo_url AS reviewer_photo, u.college AS reviewer_college " +
                     "FROM reviews r " +
                     "JOIN users u ON r.reviewer_id = u.id " +
                     "WHERE r.reviewee_id = ? " +
                     "ORDER BY r.created_at DESC " +
                     "LIMIT 10";

        return this.jdbcTemplate.query(sql, (rs, rowNum) -> {
            ReviewItem item = new ReviewItem();
            item.setId(rs.getInt("id"));
            item.setRating(rs.getInt("rating"));
            item.setComment(rs.getString("comment"));
            item.setCreatedAt(rs.getTimestamp("created_at"));

            ReviewerInfo reviewer = new ReviewerInfo(
                rs.getInt("reviewer_id"),
                rs.getString("reviewer_name"),
                rs.getString("reviewer_photo") != null ? rs.getString("reviewer_photo") : "/images/default-avatar.png",
                rs.getString("reviewer_college")
            );
            item.setReviewer(reviewer);
            return item;
        }, userId);
    }
}
