USE swapify_db;

-- ==============================================================
-- Phase A Schema Alterations & New Tables
-- ==============================================================

-- 1. Alter existing tables
ALTER TABLE sessions ADD COLUMN IF NOT EXISTS duration_minutes INT NOT NULL DEFAULT 60;
ALTER TABLE skills ADD COLUMN IF NOT EXISTS is_in_demand BOOLEAN NOT NULL DEFAULT FALSE;

-- 2. Table: credit_accounts
CREATE TABLE IF NOT EXISTS credit_accounts (
  user_id INT PRIMARY KEY,
  available_balance INT NOT NULL DEFAULT 0,
  pending_balance INT NOT NULL DEFAULT 0,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Table: credit_transactions (immutable append-only ledger)
CREATE TABLE IF NOT EXISTS credit_transactions (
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

-- 4. Table: badges
CREATE TABLE IF NOT EXISTS badges (
  id INT AUTO_INCREMENT PRIMARY KEY,
  code VARCHAR(50) NOT NULL UNIQUE,
  name VARCHAR(100) NOT NULL,
  description VARCHAR(255) NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Table: user_badges
CREATE TABLE IF NOT EXISTS user_badges (
  id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  badge_id INT NOT NULL,
  earned_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY (badge_id) REFERENCES badges(id) ON DELETE CASCADE,
  UNIQUE KEY uq_user_badge (user_id, badge_id),
  INDEX idx_user_badges_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Table: profile_boosts
CREATE TABLE IF NOT EXISTS profile_boosts (
  id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  starts_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  ends_at DATETIME NOT NULL,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_profile_boosts_active (user_id, is_active, ends_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. Table: wanted_posts
CREATE TABLE IF NOT EXISTS wanted_posts (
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

-- 8. Seed Default Badges
INSERT INTO badges (code, name, description) VALUES
  ('FIRST_LESSON', 'First Lesson', 'Completed your first learning session as a teacher'),
  ('FIVE_SESSIONS', 'Five Sessions', 'Taught 5 completed skill exchange sessions'),
  ('TWENTY_FIVE_SESSIONS', 'Twenty-Five Sessions', 'Taught 25 completed skill exchange sessions'),
  ('WELL_RATED', 'Well Rated', 'Maintained an average rating of 4.5 or higher across 5+ reviews'),
  ('RELIABLE', 'Reliable', 'Completed 10 sessions with zero partner cancellations'),
  ('SKILL_SPREADER', 'Skill Spreader', 'Taught 3 or more different campus skills'),
  ('HELPING_HAND', 'Helping Hand', 'Taught in-demand skills at least 3 times')
ON DUPLICATE KEY UPDATE name = VALUES(name), description = VALUES(description);
