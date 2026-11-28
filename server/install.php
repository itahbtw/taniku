<?php
// Script instalasi sementara. Hapus dari server setelah selesai.
$key = $_GET['key'] ?? '';
if ($key !== 'taniku-install-2026') {
    http_response_code(403);
    exit('Forbidden');
}

$cfg = require __DIR__ . '/api/config.php';
$dsn = 'mysql:host=' . $cfg['db_host'] . ';dbname=' . $cfg['db_name'] . ';charset=utf8mb4';
$pdo = new PDO($dsn, $cfg['db_user'], $cfg['db_pass'], [
    PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
]);

$action = $_GET['action'] ?? 'install';
if ($action === 'cleanup') {
    $email = $_GET['email'] ?? '';
    $stmt = $pdo->prepare('DELETE FROM users WHERE email = ?');
    $stmt->execute([$email]);
    echo json_encode(['ok' => true, 'deleted' => $stmt->rowCount()]);
    exit;
}

$pdo->exec("CREATE TABLE IF NOT EXISTS users (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT,
  email VARCHAR(191) NOT NULL,
  name VARCHAR(80) DEFAULT NULL,
  password_hash VARCHAR(255) NOT NULL,
  token_hash CHAR(64) DEFAULT NULL,
  token_expires DATETIME DEFAULT NULL,
  failed_attempts INT NOT NULL DEFAULT 0,
  locked_until DATETIME DEFAULT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uniq_users_email (email),
  KEY idx_users_token (token_hash)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

$pdo->exec("CREATE TABLE IF NOT EXISTS taniku_data (
  user_id INT UNSIGNED NOT NULL,
  payload LONGTEXT NOT NULL,
  version INT UNSIGNED NOT NULL DEFAULT 1,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id),
  CONSTRAINT fk_taniku_data_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

echo json_encode(['ok' => true, 'tables' => 'ready']);
