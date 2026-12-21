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
    if (strlen($password) < 8) {
        fail('Kata sandi minimal 8 karakter', 400, 'WEAK_PASSWORD');
    }
    // bcrypt hanya memakai 72 byte pertama; lebih dari itu dibuang diam-diam.
    if (strlen($password) > 72) {
        fail('Kata sandi terlalu panjang (maksimal 72 karakter)', 400, 'WEAK_PASSWORD');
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

    // Akun terhapus yang masa tenggangnya lewat dibersihkan agar emailnya
    // bisa dipakai daftar lagi tanpa menunggu request lain.
    db()->prepare(
        'DELETE FROM users WHERE email = ? AND deleted_at IS NOT NULL
         AND delete_after IS NOT NULL AND delete_after < ?'
    )->execute([$email, date('Y-m-d H:i:s')]);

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
    try {
        $stmt->execute([
            $email,
            $name,
            $hash,
            token_hash($verifyToken),
            $verifyExpires,
            $now,
            $now,
        ]);
    } catch (PDOException $e) {
        if ((string) $e->getCode() === '23000') {
            fail('Email ini sudah terdaftar', 409, 'EMAIL_TAKEN');
        }
        error_log('taniku register failed: ' . $e->getMessage());
        fail('Gagal membuat akun', 500, 'SERVER_ERROR');
    }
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
        // Samakan waktu respons dengan kasus password salah (bcrypt verify).
        // Hash dummy tidak mungkin cocok dengan pengguna mana pun.
        if (password_verify($password, '$2y$12$vNCugsXUuOm38nXFyPM22ustcGSRG2VUum.qChue5GEaaJkGOkw16')) {
            fail('Email atau kata sandi salah', 401, 'BAD_CREDENTIALS');
        }
        fail('Email atau kata sandi salah', 401, 'BAD_CREDENTIALS');
    }

    if (!empty($user['locked_until']) && strtotime((string) $user['locked_until']) > time()) {
        fail('Terlalu banyak percobaan. Coba lagi beberapa menit.', 429, 'TOO_MANY_ATTEMPTS');
    }

    if (!password_verify($password, (string) $user['password_hash'])) {
        $nowStr = date('Y-m-d H:i:s');
        // Atomik di satu statement. Lock yang sudah lewat mereset counter ke 1
        // (bukan melanjutkan dari 5 sehingga satu tebakan langsung terkunci lagi).
        db()->prepare(
            'UPDATE users SET
               failed_attempts = IF(locked_until IS NOT NULL AND locked_until <= ?, 1, failed_attempts + 1),
               locked_until = IF(locked_until IS NOT NULL AND locked_until <= ?, NULL, locked_until)
             WHERE id = ?'
        )->execute([$nowStr, $nowStr, (int) $user['id']]);
        $stmt = db()->prepare('SELECT failed_attempts FROM users WHERE id = ?');
        $stmt->execute([(int) $user['id']]);
        $attempts = (int) ($stmt->fetch()['failed_attempts'] ?? 0);
        if ($attempts >= 5) {
            $lockedUntil = date('Y-m-d H:i:s', time() + 15 * 60);
            db()->prepare('UPDATE users SET locked_until = ? WHERE id = ?')
                ->execute([$lockedUntil, (int) $user['id']]);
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
         FROM users WHERE verify_token = ? AND deleted_at IS NULL'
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
         FROM users WHERE email = ? AND deleted_at IS NULL'
    );
    $stmt->execute([$email]);
    $user = $stmt->fetch();
    if (!$user || !empty($user['email_verified_at'])) {
        // Pesan sama untuk semua kasus agar status akun tidak bocor.
        json_out(['ok' => true, 'message' => 'Jika email terdaftar dan belum terverifikasi, tautan akan dikirim.']);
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
    json_out(['ok' => true, 'message' => 'Jika email terdaftar dan belum terverifikasi, tautan akan dikirim.']);
}

function forgot_password(): void
{
    rate_limit('forgot', 5, 3600);
    $body = read_json();
    $email = clean_email($body['email'] ?? null);
    // Batasi juga per alamat tujuan: rotasi IP tidak boleh membanjiri satu inbox.
    rate_limit_key('forgot_email:' . hash('sha256', $email), 5, 3600);
    $stmt = db()->prepare('SELECT id, email FROM users WHERE email = ? AND deleted_at IS NULL');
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
        'SELECT id, email, reset_expires FROM users WHERE reset_token = ? AND deleted_at IS NULL'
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
    $pdo = db();
    $pdo->beginTransaction();
    try {
        $pdo->prepare(
            'UPDATE users SET password_hash = ?, reset_token = NULL, reset_expires = NULL,
             failed_attempts = 0, locked_until = NULL WHERE id = ?'
        )->execute([$hash, (int) $user['id']]);
        $pdo->prepare('DELETE FROM sessions WHERE user_id = ?')
            ->execute([(int) $user['id']]);
        $pdo->commit();
    } catch (Throwable $e) {
        if ($pdo->inTransaction()) {
            $pdo->rollBack();
        }
        error_log('taniku reset failed: ' . $e->getMessage());
        fail('Gagal mengganti kata sandi', 500, 'SERVER_ERROR');
    }
    json_out(['ok' => true, 'message' => 'Kata sandi berhasil diganti. Silakan masuk.']);
}

function change_password(): void
{
    rate_limit('change_password', 5, 900);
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
    $pdo = db();
    $pdo->beginTransaction();
    try {
        // Cabut juga token reset yang terbit sebelum perubahan ini.
        $pdo->prepare(
            'UPDATE users SET password_hash = ?, reset_token = NULL, reset_expires = NULL WHERE id = ?'
        )->execute([$hash, (int) $user['id']]);
        // Cabut semua sesi lain; sesi yang sedang dipakai tetap hidup.
        $currentToken = bearer_token();
        if ($currentToken !== null) {
            $pdo->prepare('DELETE FROM sessions WHERE user_id = ? AND token_hash != ?')
                ->execute([(int) $user['id'], token_hash($currentToken)]);
        } else {
            $pdo->prepare('DELETE FROM sessions WHERE user_id = ?')
                ->execute([(int) $user['id']]);
        }
        $pdo->commit();
    } catch (Throwable $e) {
        if ($pdo->inTransaction()) {
            $pdo->rollBack();
        }
        error_log('taniku change_password failed: ' . $e->getMessage());
        fail('Gagal memperbarui kata sandi', 500, 'SERVER_ERROR');
    }
    // Email keamanan bersifat pemberitahuan: kegagalannya tidak boleh
    // membuat perubahan yang sudah berhasil dilaporkan gagal.
    send_security_email(
        (string) $user['email'],
        'Kata sandi Taniku diubah',
        'Kata sandi akun kamu baru saja diubah.',
        false
    );
    json_out(['ok' => true, 'message' => 'Kata sandi berhasil diperbarui.']);
}

function change_email(): void
{
    rate_limit('change_email', 5, 900);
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
        'Email akun kamu diubah menjadi ' . $email . '.',
        false
    );
    $pdo = db();
    $pdo->beginTransaction();
    try {
        $pdo->prepare(
            'UPDATE users SET email = ?, email_verified_at = NULL, verify_token = ?,
             verify_expires = ?, verify_sent_at = ?, reset_token = NULL, reset_expires = NULL
             WHERE id = ?'
        )->execute([
            $email,
            token_hash($verifyToken),
            date('Y-m-d H:i:s', time() + 24 * 60 * 60),
            date('Y-m-d H:i:s'),
            (int) $user['id'],
        ]);
        $currentToken = bearer_token();
        if ($currentToken !== null) {
            $pdo->prepare('DELETE FROM sessions WHERE user_id = ? AND token_hash != ?')
                ->execute([(int) $user['id'], token_hash($currentToken)]);
        } else {
            $pdo->prepare('DELETE FROM sessions WHERE user_id = ?')
                ->execute([(int) $user['id']]);
        }
        $pdo->commit();
    } catch (PDOException $e) {
        if ($pdo->inTransaction()) {
            $pdo->rollBack();
        }
        if ((string) $e->getCode() === '23000') {
            fail('Email sudah dipakai akun lain', 409, 'EMAIL_TAKEN');
        }
        error_log('taniku change_email failed: ' . $e->getMessage());
        fail('Gagal mengubah email', 500, 'SERVER_ERROR');
    } catch (Throwable $e) {
        if ($pdo->inTransaction()) {
            $pdo->rollBack();
        }
        error_log('taniku change_email failed: ' . $e->getMessage());
        fail('Gagal mengubah email', 500, 'SERVER_ERROR');
    }
    json_out([
        'ok' => true,
        'email' => $email,
        'needsVerification' => true,
        'message' => 'Email berhasil diubah. Verifikasi email baru kamu.',
    ]);
}

function delete_account(): void
{
    rate_limit('delete_account', 5, 900);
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
    $pdo = db();
    $pdo->beginTransaction();
    try {
        $pdo->prepare(
            'UPDATE users SET deleted_at = ?, delete_after = DATE_ADD(NOW(), INTERVAL 30 DAY)
             WHERE id = ?'
        )->execute([date('Y-m-d H:i:s'), (int) $user['id']]);
        $pdo->prepare('DELETE FROM sessions WHERE user_id = ?')
            ->execute([(int) $user['id']]);
        $pdo->commit();
    } catch (Throwable $e) {
        if ($pdo->inTransaction()) {
            $pdo->rollBack();
        }
        error_log('taniku delete_account failed: ' . $e->getMessage());
        fail('Gagal menghapus akun', 500, 'SERVER_ERROR');
    }
    json_out(['ok' => true, 'message' => 'Akun dihapus. Data cloud dibersihkan dalam 30 hari.']);
}

function logout_all(): void
{
    $user = require_user();
    db()->prepare('DELETE FROM sessions WHERE user_id = ?')
        ->execute([(int) $user['id']]);
    json_out(['ok' => true, 'message' => 'Semua perangkat telah dikeluarkan.']);
}
