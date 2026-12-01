-- Taniku: skema database MySQL / MariaDB
-- Jalankan via cPanel -> phpMyAdmin -> pilih database -> tab SQL.

CREATE TABLE IF NOT EXISTS users (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT,
  email VARCHAR(191) NOT NULL,
  name VARCHAR(80) DEFAULT NULL,
  password_hash VARCHAR(255) NOT NULL,
  token_hash CHAR(64) DEFAULT NULL,
  token_expires DATETIME DEFAULT NULL,
  email_verified_at DATETIME DEFAULT NULL,
  verify_token CHAR(64) DEFAULT NULL,
  verify_expires DATETIME DEFAULT NULL,
  verify_sent_at DATETIME DEFAULT NULL,
  reset_token CHAR(64) DEFAULT NULL,
  reset_expires DATETIME DEFAULT NULL,
  refresh_hash CHAR(64) DEFAULT NULL,
  refresh_expires DATETIME DEFAULT NULL,
  deleted_at DATETIME DEFAULT NULL,
  delete_after DATETIME DEFAULT NULL,
  failed_attempts INT NOT NULL DEFAULT 0,
  locked_until DATETIME DEFAULT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uniq_users_email (email),
  KEY idx_users_token (token_hash)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS rate_limits (
  k VARCHAR(191) NOT NULL PRIMARY KEY,
  hits INT NOT NULL DEFAULT 0,
  window_start INT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS taniku_data (
  user_id INT UNSIGNED NOT NULL,
  payload LONGTEXT NOT NULL,
  version INT UNSIGNED NOT NULL DEFAULT 1,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id),
  CONSTRAINT fk_taniku_data_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sessions (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id INT UNSIGNED NOT NULL,
  token_hash CHAR(64) NOT NULL,
  token_expires DATETIME NOT NULL,
  refresh_hash CHAR(64) DEFAULT NULL,
  refresh_expires DATETIME DEFAULT NULL,
  device_id VARCHAR(64) DEFAULT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  last_used_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uniq_sessions_token (token_hash),
  KEY idx_sessions_user (user_id),
  KEY idx_sessions_refresh (refresh_hash),
  CONSTRAINT fk_sessions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
