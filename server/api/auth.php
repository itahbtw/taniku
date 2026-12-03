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
    case 'refresh':
        require_post();
        refresh_session();
        break;
    case 'verify':
        require_post();
        verify_email();
        break;
    case 'resend':
        require_post();
        resend_verification();
        break;
    case 'forgot':
        require_post();
        forgot_password();
        break;
    case 'reset':
        require_post();
        reset_password();
        break;
    case 'change_password':
        require_post();
        change_password();
        break;
    case 'change_email':
        require_post();
        change_email();
        break;
    case 'delete_account':
        require_post();
        delete_account();
        break;
    case 'logout_all':
        require_post();
        logout_all();
        break;
    case 'me':
        $user = require_user();
        json_out([
            'ok' => true,
            'userId' => (int) $user['id'],
            'email' => $user['email'],
            'name' => $user['name'],
            'emailVerified' => !empty($user['email_verified_at']),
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
    rate_limit('register', 10, 3600);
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

    $confirmation = is_string($body['password_confirmation'] ?? null)
        ? $body['password_confirmation']
        : '';
    if ($confirmation !== $password) {
        fail('Konfirmasi kata sandi tidak sama', 400, 'PASSWORD_MISMATCH');
    }

    $hash = password_hash($password, PASSWORD_DEFAULT);
    if ($hash === false) {
        fail('Gagal membuat kata sandi', 500, 'HASH_ERROR');
    }

    $verifyToken = verification_token();
    $verifyExpires = date('Y-m-d H:i:s', time() + 24 * 60 * 60);
    $now = date('Y-m-d H:i:s');
    // Kirim email sebelum INSERT. smtp_send() menghentikan request jika SMTP
    // gagal, sehingga akun tidak terlanjur dibuat dalam keadaan tidak bisa
    // diverifikasi (user bisa mencoba daftar lagi dengan email yang sama).
    send_verification_email($email, $verifyToken);
    $stmt = db()->prepare(
        'INSERT INTO users
         (email, name, password_hash, verify_token, verify_expires, verify_sent_at, created_at)
         VALUES (?, ?, ?, ?, ?, ?, ?)'
    );
    $stmt->execute([
        $email,
        $name,
        $hash,
        token_hash($verifyToken),
        $verifyExpires,
        $now,
        $now,
    ]);
    $userId = (int) db()->lastInsertId();

    // Registrasi belum punya access token, jadi refresh token belum bisa
    // dibuat. Refresh token baru diterbitkan saat login setelah verifikasi.
    json_out([
        'ok' => true,
        'needsVerification' => true,
        'userId' => $userId,
        'email' => $email,
        'name' => $name,
        'message' => 'Email verifikasi sudah dikirim. Silakan cek kotak masuk kamu.',
    ], 201);
}

function login_user(): void
{
    rate_limit('login', 20, 900);
    $body = read_json();
    $email = clean_email($body['email'] ?? null);
    $password = clean_password($body['password'] ?? null);

    $stmt = db()->prepare(
        'SELECT id, email, name, password_hash, email_verified_at,
                failed_attempts, locked_until
         FROM users WHERE email = ? AND deleted_at IS NULL'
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
            $lockedUntil = date('Y-m-d H:i:s', time() + 15 * 60);
            $stmt = db()->prepare('UPDATE users SET locked_until = ? WHERE id = ?');
            $stmt->execute([$lockedUntil, (int) $user['id']]);
        }
        fail('Email atau kata sandi salah', 401, 'BAD_CREDENTIALS');
    }

    if (empty($user['email_verified_at'])) {
        fail('Email belum diverifikasi. Cek email kamu.', 403, 'EMAIL_NOT_VERIFIED');
    }

    $stmt = db()->prepare(
        'UPDATE users SET failed_attempts = 0, locked_until = NULL WHERE id = ?'
    );
    $stmt->execute([(int) $user['id']]);

    $token = issue_token((int) $user['id']);
    $refreshToken = issue_refresh_token((int) $user['id'], $token);
    json_out([
        'ok' => true,
        'token' => $token,
        'refreshToken' => $refreshToken,
        'userId' => (int) $user['id'],
        'email' => $user['email'],
        'name' => $user['name'],
    ]);
}

function refresh_session(): void
{
    $body = read_json();
    $token = is_string($body['refreshToken'] ?? null) ? trim($body['refreshToken']) : '';
    if ($token === '') {
        fail('Refresh token tidak ada', 400, 'INVALID_TOKEN');
    }
    $session = refresh_access_token($token);
    if ($session === null) {
        fail('Sesi berakhir. Silakan masuk lagi.', 401, 'UNAUTHORIZED');
    }
    json_out($session);
}

function logout_user(): void
{
    $token = bearer_token();
    if ($token !== null) {
        db()->prepare('DELETE FROM sessions WHERE token_hash = ?')
            ->execute([token_hash($token)]);
    }
    json_out(['ok' => true]);
}

function verify_email(): void
{
    $body = read_json();
    $token = is_string($body['token'] ?? null) ? trim($body['token']) : '';
    if ($token === '') {
        fail('Token verifikasi tidak valid', 400, 'INVALID_TOKEN');
    }

    $stmt = db()->prepare(
        'SELECT id, email, verify_expires, email_verified_at
         FROM users WHERE verify_token = ?'
    );
    $stmt->execute([token_hash($token)]);
    $user = $stmt->fetch();
    if (!$user) {
        fail('Tautan verifikasi tidak valid atau sudah dipakai', 400, 'INVALID_TOKEN');
    }
    if (!empty($user['email_verified_at'])) {
        json_out(['ok' => true, 'alreadyVerified' => true]);
    }
    if (strtotime((string) $user['verify_expires']) < time()) {
        fail('Tautan verifikasi sudah kedaluwarsa. Minta kirim ulang.', 400, 'TOKEN_EXPIRED');
    }

    $stmt = db()->prepare(
        'UPDATE users SET email_verified_at = ?, verify_token = NULL,
         verify_expires = NULL WHERE id = ?'
    );
    $stmt->execute([date('Y-m-d H:i:s'), (int) $user['id']]);
    json_out(['ok' => true, 'email' => $user['email']]);
}

function resend_verification(): void
{
    rate_limit('resend', 10, 3600);
    $body = read_json();
    $email = clean_email($body['email'] ?? null);

    $stmt = db()->prepare(
        'SELECT id, email, email_verified_at, verify_sent_at
         FROM users WHERE email = ?'
    );
    $stmt->execute([$email]);
    $user = $stmt->fetch();
    if (!$user) {
        json_out(['ok' => true, 'message' => 'Jika email terdaftar, tautan akan dikirim.']);
    }
    if (!empty($user['email_verified_at'])) {
        json_out(['ok' => true, 'message' => 'Email ini sudah terverifikasi.']);
    }
    if (
        !empty($user['verify_sent_at']) &&
        strtotime((string) $user['verify_sent_at']) + 60 > time()
    ) {
        fail('Tunggu 1 menit sebelum meminta kirim ulang.', 429, 'TOO_SOON');
    }

    $token = verification_token();
    $stmt = db()->prepare(
        'UPDATE users SET verify_token = ?, verify_expires = ?, verify_sent_at = ?
         WHERE id = ?'
    );
    $stmt->execute([
        token_hash($token),
        date('Y-m-d H:i:s', time() + 24 * 60 * 60),
        date('Y-m-d H:i:s'),
        (int) $user['id'],
    ]);
    send_verification_email($email, $token);
    json_out(['ok' => true, 'message' => 'Email verifikasi sudah dikirim ulang.']);
}

function forgot_password(): void
{
    rate_limit('forgot', 5, 3600);
    $body = read_json();
    $email = clean_email($body['email'] ?? null);
    $stmt = db()->prepare('SELECT id, email FROM users WHERE email = ?');
    $stmt->execute([$email]);
    $user = $stmt->fetch();
    if (!$user) {
        json_out(['ok' => true, 'message' => 'Jika email terdaftar, tautan reset akan dikirim.']);
    }
    $token = verification_token();
    $stmt = db()->prepare(
        'UPDATE users SET reset_token = ?, reset_expires = ? WHERE id = ?'
    );
    $stmt->execute([
        token_hash($token),
        date('Y-m-d H:i:s', time() + 60 * 60),
        (int) $user['id'],
    ]);
    send_password_reset_email($email, $token);
    json_out(['ok' => true, 'message' => 'Tautan reset kata sandi sudah dikirim.']);
}

function reset_password(): void
{
    $body = read_json();
    $token = is_string($body['token'] ?? null) ? trim($body['token']) : '';
    if ($token === '') {
        fail('Token tidak valid', 400, 'INVALID_TOKEN');
    }
    $password = clean_password($body['password'] ?? null);
    $confirmation = is_string($body['password_confirmation'] ?? null)
        ? $body['password_confirmation']
        : '';
    if ($password !== $confirmation) {
        fail('Konfirmasi kata sandi tidak sama', 400, 'PASSWORD_MISMATCH');
    }

    $stmt = db()->prepare(
        'SELECT id, email, reset_expires FROM users WHERE reset_token = ?'
    );
    $stmt->execute([token_hash($token)]);
    $user = $stmt->fetch();
    if (!$user) {
        fail('Tautan reset tidak valid atau sudah dipakai', 400, 'INVALID_TOKEN');
    }
    if (strtotime((string) $user['reset_expires']) < time()) {
        fail('Tautan reset sudah kedaluwarsa. Minta lagi.', 400, 'TOKEN_EXPIRED');
    }

    $hash = password_hash($password, PASSWORD_DEFAULT);
    $stmt = db()->prepare(
        'UPDATE users SET password_hash = ?, reset_token = NULL, reset_expires = NULL,
         failed_attempts = 0, locked_until = NULL WHERE id = ?'
    );
    $stmt->execute([$hash, (int) $user['id']]);
    db()->prepare('DELETE FROM sessions WHERE user_id = ?')
        ->execute([(int) $user['id']]);
    json_out(['ok' => true, 'message' => 'Kata sandi berhasil diganti. Silakan masuk.']);
}

function change_password(): void
{
    $user = require_user();
    $body = read_json();
    $current = is_string($body['current_password'] ?? null) ? $body['current_password'] : '';
    $stmt = db()->prepare('SELECT password_hash FROM users WHERE id = ?');
    $stmt->execute([(int) $user['id']]);
    $row = $stmt->fetch();
    if (!$row || !password_verify($current, (string) $row['password_hash'])) {
        fail('Kata sandi lama salah', 403, 'BAD_PASSWORD');
    }
    $password = clean_password($body['new_password'] ?? null);
    $confirmation = is_string($body['new_password_confirmation'] ?? null)
        ? $body['new_password_confirmation']
        : '';
    if ($password !== $confirmation) {
        fail('Konfirmasi kata sandi tidak sama', 400, 'PASSWORD_MISMATCH');
    }
    $hash = password_hash($password, PASSWORD_DEFAULT);
    $stmt = db()->prepare('UPDATE users SET password_hash = ? WHERE id = ?');
    $stmt->execute([$hash, (int) $user['id']]);
    send_security_email(
        (string) $user['email'],
        'Kata sandi Taniku diubah',
        'Kata sandi akun kamu baru saja diubah.'
    );
    json_out(['ok' => true, 'message' => 'Kata sandi berhasil diperbarui.']);
}

function change_email(): void
{
    $user = require_user();
    $body = read_json();
    $email = clean_email($body['new_email'] ?? null);
    $current = is_string($body['password'] ?? null) ? $body['password'] : '';

    $stmt = db()->prepare('SELECT password_hash FROM users WHERE id = ?');
    $stmt->execute([(int) $user['id']]);
    $row = $stmt->fetch();
    if (!$row || !password_verify($current, (string) $row['password_hash'])) {
        fail('Kata sandi salah', 403, 'BAD_PASSWORD');
    }
    if ($email === strtolower((string) $user['email'])) {
        fail('Email baru sama dengan email saat ini', 400, 'SAME_EMAIL');
    }
    $stmt = db()->prepare('SELECT id FROM users WHERE email = ?');
    $stmt->execute([$email]);
    if ($stmt->fetch()) {
        fail('Email sudah dipakai akun lain', 409, 'EMAIL_TAKEN');
    }

    $verifyToken = verification_token();
    // Kirim email SEBELUM mengubah database: kalau SMTP gagal, alamat email
    // akun tetap seperti semula (tidak setengah berubah).
    send_verification_email($email, $verifyToken);
    send_security_email(
        (string) $user['email'],
        'Email akun Taniku diubah',
        'Email akun kamu diubah menjadi ' . $email . '.'
    );
    $stmt = db()->prepare(
        'UPDATE users SET email = ?, email_verified_at = NULL, verify_token = ?,
         verify_expires = ?, verify_sent_at = ? WHERE id = ?'
    );
    $stmt->execute([
        $email,
        token_hash($verifyToken),
        date('Y-m-d H:i:s', time() + 24 * 60 * 60),
        date('Y-m-d H:i:s'),
        (int) $user['id'],
    ]);
    json_out([
        'ok' => true,
        'email' => $email,
        'needsVerification' => true,
        'message' => 'Email berhasil diubah. Verifikasi email baru kamu.',
    ]);
}

function delete_account(): void
{
    $user = require_user();
    $body = read_json();
    $current = is_string($body['password'] ?? null) ? $body['password'] : '';
    $confirm = strtolower(trim(is_string($body['confirm'] ?? null) ? $body['confirm'] : ''));
    if ($confirm !== 'hapus akun') {
        fail('Konfirmasi tidak cocok', 400, 'BAD_CONFIRMATION');
    }
    $stmt = db()->prepare('SELECT password_hash FROM users WHERE id = ?');
    $stmt->execute([(int) $user['id']]);
    $row = $stmt->fetch();
    if (!$row || !password_verify($current, (string) $row['password_hash'])) {
        fail('Kata sandi salah', 403, 'BAD_PASSWORD');
    }
    $stmt = db()->prepare(
        'UPDATE users SET deleted_at = ?, delete_after = DATE_ADD(NOW(), INTERVAL 30 DAY)
         WHERE id = ?'
    );
    $stmt->execute([date('Y-m-d H:i:s'), (int) $user['id']]);
    db()->prepare('DELETE FROM sessions WHERE user_id = ?')
        ->execute([(int) $user['id']]);
    json_out(['ok' => true, 'message' => 'Akun dihapus. Data cloud dibersihkan dalam 30 hari.']);
}

function logout_all(): void
{
    $user = require_user();
    db()->prepare('DELETE FROM sessions WHERE user_id = ?')
        ->execute([(int) $user['id']]);
    json_out(['ok' => true, 'message' => 'Semua perangkat telah dikeluarkan.']);
}
