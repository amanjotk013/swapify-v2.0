-- ==============================================================
-- Swapify Database Schema
-- Skill-swap platform for college students
-- ==============================================================

-- 1. Create database with UTF-8 character set support
CREATE DATABASE IF NOT EXISTS swapify_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE swapify_db;

-- 2. Drop existing tables if needed (in reverse order of dependencies)
DROP TABLE IF EXISTS notifications;
DROP TABLE IF EXISTS blocks;
DROP TABLE IF EXISTS reports;
DROP TABLE IF EXISTS reviews;
DROP TABLE IF EXISTS sessions;
DROP TABLE IF EXISTS messages;
DROP TABLE IF EXISTS swap_requests;
DROP TABLE IF EXISTS user_skills;
DROP TABLE IF EXISTS skills;
DROP TABLE IF EXISTS categories;
DROP TABLE IF EXISTS users;

-- ==============================================================
-- Table 1: users
-- Stores registered students and platform administrators
-- ==============================================================
CREATE TABLE users (
  id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  email VARCHAR(150) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role ENUM('user', 'admin') NOT NULL DEFAULT 'user',
  college VARCHAR(150) NULL,
  city VARCHAR(100) NULL,
  bio TEXT NULL,
  photo_url VARCHAR(255) NULL,
  availability VARCHAR(255) NULL,
  meeting_mode ENUM('online', 'in_person', 'both') NOT NULL DEFAULT 'both',
  status ENUM('active', 'suspended') NOT NULL DEFAULT 'active',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_users_city (city),
  INDEX idx_users_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 2: categories
-- High-level skill categories (e.g. Programming, Music, Languages)
-- ==============================================================
CREATE TABLE categories (
  id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL UNIQUE,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 3: skills
-- Specific skills belonging to a category
-- ==============================================================
CREATE TABLE skills (
  id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL UNIQUE,
  category_id INT NOT NULL,
  is_approved BOOLEAN NOT NULL DEFAULT TRUE,
  is_in_demand BOOLEAN NOT NULL DEFAULT FALSE,
  suggested_by INT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE CASCADE,
  FOREIGN KEY (suggested_by) REFERENCES users(id) ON DELETE SET NULL,
  INDEX idx_skills_category (category_id),
  INDEX idx_skills_approved (is_approved),
  INDEX idx_skills_suggested (suggested_by)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 4: user_skills
-- Junction table: skills each user teaches or wants to learn
-- ==============================================================
CREATE TABLE user_skills (
  id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  skill_id INT NOT NULL,
  type ENUM('teach', 'learn') NOT NULL,
  level ENUM('beginner', 'intermediate', 'advanced', 'expert') NOT NULL DEFAULT 'beginner',
  description VARCHAR(255) NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE,
  UNIQUE KEY uq_user_skill_type (user_id, skill_id, type),
  INDEX idx_user_skills_user (user_id),
  INDEX idx_user_skills_match (skill_id, type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 5: swap_requests
-- Swap proposals sent from one student to another
-- ==============================================================
CREATE TABLE swap_requests (
  id INT AUTO_INCREMENT PRIMARY KEY,
  sender_id INT NOT NULL,
  receiver_id INT NOT NULL,
  skill_wanted_id INT NOT NULL,
  skill_offered_id INT NULL,
  message TEXT NOT NULL,
  meeting_mode ENUM('online', 'in_person', 'both') NOT NULL DEFAULT 'online',
  status ENUM('pending', 'accepted', 'rejected', 'cancelled', 'completed') NOT NULL DEFAULT 'pending',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY (receiver_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY (skill_wanted_id) REFERENCES skills(id) ON DELETE CASCADE,
  FOREIGN KEY (skill_offered_id) REFERENCES skills(id) ON DELETE SET NULL,
  INDEX idx_swap_sender (sender_id),
  INDEX idx_swap_receiver (receiver_id),
  INDEX idx_swap_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 6: messages
-- Chat messages exchanged within an accepted swap request
-- ==============================================================
CREATE TABLE messages (
  id INT AUTO_INCREMENT PRIMARY KEY,
  request_id INT NOT NULL,
  sender_id INT NOT NULL,
  body TEXT NOT NULL,
  is_read BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (request_id) REFERENCES swap_requests(id) ON DELETE CASCADE,
  FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_messages_request (request_id, created_at),
  INDEX idx_messages_unread (sender_id, is_read)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 7: sessions
-- Scheduled learning sessions between swap partners
-- ==============================================================
CREATE TABLE sessions (
  id INT AUTO_INCREMENT PRIMARY KEY,
  request_id INT NOT NULL,
  creator_id INT NOT NULL,
  scheduled_at DATETIME NOT NULL,
  duration_minutes INT NOT NULL DEFAULT 60,
  mode ENUM('online', 'in_person') NOT NULL DEFAULT 'online',
  location_or_link VARCHAR(255) NOT NULL,
  video_room_token VARCHAR(64) UNIQUE NULL,
  call_started_at DATETIME NULL,
  status ENUM('scheduled', 'confirmed', 'completed', 'cancelled') NOT NULL DEFAULT 'scheduled',
  confirmed_by_other BOOLEAN NOT NULL DEFAULT FALSE,
  completed_by_user1 BOOLEAN NOT NULL DEFAULT FALSE,
  completed_by_user2 BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (request_id) REFERENCES swap_requests(id) ON DELETE CASCADE,
  FOREIGN KEY (creator_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_sessions_request (request_id),
  INDEX idx_sessions_creator (creator_id),
  INDEX idx_sessions_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 8: reviews
-- Ratings and feedback left after a completed session
-- One review allowed per reviewer per session
-- ==============================================================
CREATE TABLE reviews (
  id INT AUTO_INCREMENT PRIMARY KEY,
  session_id INT NOT NULL,
  reviewer_id INT NOT NULL,
  reviewee_id INT NOT NULL,
  rating TINYINT NOT NULL,
  comment TEXT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE,
  FOREIGN KEY (reviewer_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY (reviewee_id) REFERENCES users(id) ON DELETE CASCADE,
  UNIQUE KEY uq_review_per_session (session_id, reviewer_id),
  INDEX idx_reviews_reviewee (reviewee_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 9: reports
-- User safety reports filed to administrators for review
-- ==============================================================
CREATE TABLE reports (
  id INT AUTO_INCREMENT PRIMARY KEY,
  reporter_id INT NOT NULL,
  reported_user_id INT NOT NULL,
  reason VARCHAR(150) NOT NULL,
  details TEXT NULL,
  status ENUM('pending', 'reviewed', 'resolved', 'dismissed') NOT NULL DEFAULT 'pending',
  admin_note TEXT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (reporter_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY (reported_user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_reports_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 10: blocks
-- Prevents contact between two users (unique pair)
-- ==============================================================
CREATE TABLE blocks (
  id INT AUTO_INCREMENT PRIMARY KEY,
  blocker_id INT NOT NULL,
  blocked_id INT NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (blocker_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY (blocked_id) REFERENCES users(id) ON DELETE CASCADE,
  UNIQUE KEY uq_blocks_pair (blocker_id, blocked_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 11: notifications
-- In-app notifications for swap updates, messages, reviews
-- ==============================================================
CREATE TABLE notifications (
  id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  type VARCHAR(50) NOT NULL,
  text VARCHAR(255) NOT NULL,
  link VARCHAR(255) NULL,
  is_read BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_notifications_user_read (user_id, is_read)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- ==============================================================
-- Table 12: assistant_settings
-- AI Assistant preferences per user (bot name, tone, language, response length)
-- ==============================================================
CREATE TABLE assistant_settings (
  user_id INT PRIMARY KEY,
  bot_name VARCHAR(50) NOT NULL,
  tone VARCHAR(30) NOT NULL DEFAULT 'friendly',
  language VARCHAR(30) NOT NULL DEFAULT 'english',
  reply_length VARCHAR(30) NOT NULL DEFAULT 'medium',
  user_note VARCHAR(255) NULL DEFAULT '',
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 13: assistant_messages
-- AI Assistant conversational history (retains up to 50 latest messages per user)
-- ==============================================================
CREATE TABLE assistant_messages (
  id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  role VARCHAR(20) NOT NULL,
  body TEXT NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_assistant_messages_user_created (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- ==============================================================
-- Table 14: credit_accounts
-- Student credit wallet balances (available and 24-hr pending)
-- ==============================================================
CREATE TABLE credit_accounts (
  user_id INT PRIMARY KEY,
  available_balance INT NOT NULL DEFAULT 0,
  pending_balance INT NOT NULL DEFAULT 0,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 15: credit_transactions
-- Immutable append-only transaction ledger for credits
-- ==============================================================
CREATE TABLE credit_transactions (
  id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  session_id INT NULL,
  type ENUM(
    'signup_bonus',
    'profile_bonus',
    'session_earn',
    'session_spend',
    'demand_bonus',
    'review_bonus',
    'first_session_bonus',
    'boost_spend',
    'admin_adjustment',
    'reversal'
  ) NOT NULL,
  amount INT NOT NULL,
  status ENUM('pending', 'available', 'frozen', 'reversed') NOT NULL DEFAULT 'available',
  reason VARCHAR(255) NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  release_at TIMESTAMP NULL,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE SET NULL,
  UNIQUE KEY uq_credit_session_user_type (session_id, user_id, type),
  INDEX idx_credit_trans_user (user_id, created_at),
  INDEX idx_credit_trans_status_release (status, release_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 16: badges
-- Platform achievement and recognition badges
-- ==============================================================
CREATE TABLE badges (
  id INT AUTO_INCREMENT PRIMARY KEY,
  code VARCHAR(50) NOT NULL UNIQUE,
  name VARCHAR(100) NOT NULL,
  description VARCHAR(255) NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 17: user_badges
-- Badges awarded to student teachers
-- ==============================================================
CREATE TABLE user_badges (
  id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  badge_id INT NOT NULL,
  earned_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY (badge_id) REFERENCES badges(id) ON DELETE CASCADE,
  UNIQUE KEY uq_user_badge (user_id, badge_id),
  INDEX idx_user_badges_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 18: profile_boosts
-- Profile ranking boosts purchased with credits (valid for 7 days)
-- ==============================================================
CREATE TABLE profile_boosts (
  id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  starts_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  ends_at DATETIME NOT NULL,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_profile_boosts_active (user_id, is_active, ends_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Table 19: wanted_posts
-- Student skill wanted board requests
-- ==============================================================
CREATE TABLE wanted_posts (
  id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  skill_id INT NOT NULL,
  note VARCHAR(200) NOT NULL,
  status ENUM('open', 'closed', 'expired') NOT NULL DEFAULT 'open',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  expires_at DATETIME NOT NULL,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE,
  INDEX idx_wanted_status_expires (status, expires_at),
  INDEX idx_wanted_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==============================================================
-- Seed Data: badges
-- Platform achievement and recognition badges
-- ==============================================================
INSERT IGNORE INTO badges (id, code, name, description) VALUES
(1, 'first_step', 'First Step', 'Completed your first swap'),
(2, 'reliable', 'Reliable', '5 sessions without a cancellation'),
(3, 'high_five', 'High Five', 'Earned five 5-star reviews'),
(4, 'top_teacher', 'Top Teacher', 'Taught 20 confirmed sessions'),
(5, 'polymath', 'Polymath', 'Taught 3 different skills'),
(6, 'demand_crusher', 'Demand Crusher', 'Taught an in-demand skill 3 times'),
(7, 'early_bird', 'Early Bird', 'One of the first 100 students to complete a swap');

-- -------------------------------------------------------------
-- Completion Certificates & Learning Plans
-- -------------------------------------------------------------

CREATE TABLE IF NOT EXISTS learning_plans (
  id INT AUTO_INCREMENT PRIMARY KEY,
  request_id INT NOT NULL,
  skill_id INT NOT NULL,
  learner_id INT NOT NULL,
  teacher_id INT NOT NULL,
  planned_sessions INT NOT NULL,
  goal VARCHAR(150) NOT NULL,
  topics_covered VARCHAR(200) DEFAULT NULL,
  status ENUM('proposed', 'active', 'teacher_completed', 'completed', 'cancelled') NOT NULL DEFAULT 'proposed',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  completed_at TIMESTAMP NULL DEFAULT NULL,
  FOREIGN KEY (request_id) REFERENCES swap_requests(id) ON DELETE CASCADE,
  FOREIGN KEY (skill_id) REFERENCES skills(id),
  FOREIGN KEY (learner_id) REFERENCES users(id),
  FOREIGN KEY (teacher_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS certificates (
  id INT AUTO_INCREMENT PRIMARY KEY,
  certificate_code VARCHAR(32) NOT NULL UNIQUE,
  learning_plan_id INT NOT NULL UNIQUE,
  learner_id INT NOT NULL,
  teacher_id INT NOT NULL,
  skill_id INT NOT NULL,
  display_name VARCHAR(100) NOT NULL,
  teacher_name VARCHAR(100) NOT NULL,
  skill_name VARCHAR(100) NOT NULL,
  sessions_count INT NOT NULL,
  total_minutes INT NOT NULL,
  topics_covered VARCHAR(255) DEFAULT NULL,
  issued_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  status ENUM('valid', 'revoked') NOT NULL DEFAULT 'valid',
  revoked_reason VARCHAR(255) DEFAULT NULL,
  revoked_at TIMESTAMP NULL DEFAULT NULL,
  UNIQUE KEY unique_certificate_pair_skill (teacher_id, learner_id, skill_id),
  FOREIGN KEY (learning_plan_id) REFERENCES learning_plans(id) ON DELETE CASCADE,
  FOREIGN KEY (learner_id) REFERENCES users(id),
  FOREIGN KEY (teacher_id) REFERENCES users(id),
  FOREIGN KEY (skill_id) REFERENCES skills(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
