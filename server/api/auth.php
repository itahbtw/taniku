<?php
declare(strict_types=1);

require_once __DIR__ . '/bootstrap.php';

$action = $_GET['action'] ?? '';
if ($action === '') {
    $body = read_json();
    $action = is_string($body['action'] ?? null) ? $body['action'] : '';
}

switch ($action) {
    case 'register':
        require_post();
        register_user();
        break;
    case 'login':
        require_post();
        login_user();
        break;
    case 'logout':
        require_post();
        logout_user();
        break;
    case 'me':
        $user = require_user();
        json_out([
            'ok' => true,
            'userId' => (int) $user['id'],
            'email' => $user['email'],
            'name' => $user['name'],
        ]);
        break;
    default:
        fail('Aksi tidak dikenal', 400, 'UNKNOWN_ACTION');
}

function clean_email(mixed $value): string
{
    $email = is_string($value) ? strtolower(trim($value)) : '';
    if (!filter_var($email, FILTER_VALIDATE_EMAIL) || strlen($email) > 191) {
        fail('Alamat email tidak valid', 400, 'INVALID_EMAIL');
    }
    return $email;
}

function clean_password(mixed $value): string
{
    $password = is_string($value) ? $value : '';
    if (strlen($password) < 8 || strlen($password) > 200) {
        fail('Kata sandi minimal 8 karakter', 400, 'WEAK_PASSWORD');
    }
    return $password;
}

function register_user(): void
{
    $body = read_json();
    $email = clean_email($body['email'] ?? null);
    $password = clean_password($body['password'] ?? null);
    $nameRaw = is_string($body['name'] ?? null) ? trim($body['name']) : '';
    $name = $nameRaw !== ''
        ? (function_exists('mb_substr') ? mb_substr($nameRaw, 0, 80) : substr($nameRaw, 0, 80))
        : null;

    $stmt = db()->prepare('SELECT id FROM users WHERE email = ?');
    $stmt->execute([$email]);
    if ($stmt->fetch()) {
        fail('Email ini sudah terdaftar', 409, 'EMAIL_TAKEN');
    }

    $hash = password_hash($password, PASSWORD_DEFAULT);
    if ($hash === false) {
        fail('Gagal membuat kata sandi', 500, 'HASH_ERROR');
    }

    $stmt = db()->prepare(
        'INSERT INTO users (email, name, password_hash, created_at) VALUES (?, ?, ?, NOW())'
    );
    $stmt->execute([$email, $name, $hash]);
    $userId = (int) db()->lastInsertId();

    $token = issue_token($userId);
    json_out([
        'ok' => true,
        'token' => $token,
        'userId' => $userId,
        'email' => $email,
        'name' => $name,
    ], 201);
}

function login_user(): void
{
    $body = read_json();
    $email = clean_email($body['email'] ?? null);
    $password = clean_password($body['password'] ?? null);

    $stmt = db()->prepare(
        'SELECT id, email, name, password_hash, failed_attempts, locked_until
         FROM users WHERE email = ?'
    );
    $stmt->execute([$email]);
    $user = $stmt->fetch();

    if (!$user) {
        fail('Email atau kata sandi salah', 401, 'BAD_CREDENTIALS');
    }

    if (!empty($user['locked_until']) && strtotime((string) $user['locked_until']) > time()) {
        fail('Terlalu banyak percobaan. Coba lagi beberapa menit.', 429, 'TOO_MANY_ATTEMPTS');
    }

    if (!password_verify($password, (string) $user['password_hash'])) {
        $attempts = (int) $user['failed_attempts'] + 1;
        $stmt = db()->prepare('UPDATE users SET failed_attempts = ? WHERE id = ?');
        $stmt->execute([$attempts, (int) $user['id']]);
        if ($attempts >= 5) {
            $stmt = db()->prepare(
                'UPDATE users SET locked_until = DATE_ADD(NOW(), INTERVAL 15 MINUTE) WHERE id = ?'
            );
            $stmt->execute([(int) $user['id']]);
        }
        fail('Email atau kata sandi salah', 401, 'BAD_CREDENTIALS');
    }

    $stmt = db()->prepare(
        'UPDATE users SET failed_attempts = 0, locked_until = NULL WHERE id = ?'
    );
    $stmt->execute([(int) $user['id']]);

    $token = issue_token((int) $user['id']);
    json_out([
        'ok' => true,
        'token' => $token,
        'userId' => (int) $user['id'],
        'email' => $user['email'],
        'name' => $user['name'],
    ]);
}

function logout_user(): void
{
    $user = require_user();
    $stmt = db()->prepare('UPDATE users SET token_hash = NULL, token_expires = NULL WHERE id = ?');
    $stmt->execute([(int) $user['id']]);
    json_out(['ok' => true]);
}
