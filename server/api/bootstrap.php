<?php
declare(strict_types=1);

/**
 * Inisialisasi umum: CORS, database, dan helper response.
 * File ini tidak boleh diakses langsung dari browser (di-blok .htaccess).
 */

date_default_timezone_set('Asia/Jakarta');

if (PHP_SAPI === 'cli') {
    http_response_code(403);
    exit('Forbidden');
}

$configFile = __DIR__ . '/config.php';
if (!is_file($configFile)) {
    http_response_code(500);
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode([
        'ok' => false,
        'message' => 'Server belum dikonfigurasi. Salin config.example.php menjadi config.php lalu isi kredensialnya.',
    ]);
    exit;
}

/** @var array $tanikuConfig */
$tanikuConfig = require $configFile;

function config(): array
{
    global $tanikuConfig;
    return $tanikuConfig;
}

function site_url(): string
{
    $url = trim((string) (config()['site_url'] ?? 'https://taniku.alwaysdata.net/'));
    if ($url === '') {
        $url = 'https://taniku.alwaysdata.net/';
    }
    if (!preg_match('#^https?://#i', $url)) {
        $url = 'https://' . $url;
    }
    return rtrim($url, '/') . '/';
}

function send_cors(): void
{
    $origin = $_SERVER['HTTP_ORIGIN'] ?? '';
    $allowed = config()['allowed_origins'] ?? [];
    if ($origin !== '' && in_array($origin, $allowed, true)) {
        header('Access-Control-Allow-Origin: ' . $origin);
        header('Vary: Origin');
        header('Access-Control-Allow-Headers: Authorization, X-Taniku-Token, Content-Type');
        header('Access-Control-Allow-Methods: GET, POST, OPTIONS');
        header('Access-Control-Max-Age: 86400');
    }
    header('X-Content-Type-Options: nosniff');
    header('Referrer-Policy: no-referrer');

    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'OPTIONS') {
        http_response_code(204);
        exit;
    }
}

function json_out(array $data, int $status = 200): never
{
    http_response_code($status);
    header('Content-Type: application/json; charset=utf-8');
    header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');
    header('Pragma: no-cache');
    $data['serverTime'] = time();
    $encoded = json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    if ($encoded === false) {
        http_response_code(500);
        $encoded = '{"ok":false,"code":"SERVER_ERROR","message":"Gagal membuat respons"}';
    }
    echo $encoded;
    exit;
}

function fail(string $message, int $status = 400, string $code = 'ERROR'): never
{
    json_out(['ok' => false, 'code' => $code, 'message' => $message], $status);
}

function read_json(): array
{
    // Baca dengan batas agar body raksasa (termasuk chunked tanpa
    // Content-Length) tidak dimuat seluruhnya ke memori.
    $cap = (int) (config()['max_payload_bytes'] ?? 2097152) + 1024 * 1024;
    $handle = fopen('php://input', 'r');
    $raw = $handle !== false ? stream_get_contents($handle, $cap + 1) : false;
    if (is_string($raw) && strlen($raw) > $cap) {
        fail('Data terlalu besar', 413, 'PAYLOAD_TOO_LARGE');
    }
    if ($raw === false || $raw === '') {
        return [];
    }
    $data = json_decode($raw, true);
    if (!is_array($data)) {
        fail('Format JSON tidak valid', 400, 'INVALID_JSON');
    }
    return $data;
}

function db(): PDO
{
    static $pdo = null;
    if ($pdo instanceof PDO) {
        return $pdo;
    }
    $cfg = config();
    $dsn = sprintf(
        'mysql:host=%s;dbname=%s;charset=utf8mb4',
        $cfg['db_host'] ?? 'localhost',
        $cfg['db_name'] ?? ''
    );
    try {
        $pdo = new PDO($dsn, $cfg['db_user'] ?? '', $cfg['db_pass'] ?? '', [
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
            PDO::ATTR_EMULATE_PREPARES => false,
        ]);
    } catch (PDOException $e) {
        fail('Database belum terkonfigurasi atau tidak dapat dihubungi', 500, 'DB_ERROR');
    }
    return $pdo;
}

function rate_limit(string $action, int $limit, int $windowSeconds): void
{
    $ip = (string) ($_SERVER['REMOTE_ADDR'] ?? 'unknown');
    rate_limit_key($action . ':' . $ip, $limit, $windowSeconds);
}

function rate_limit_key(string $keyFull, int $limit, int $windowSeconds): void
{
    $key = substr($keyFull, 0, 191);
    $pdo = db();
    $now = time();
    $cutoff = $now - $windowSeconds;
    // Satu statement atomik: hit baru di jendela baru, selain itu tambah hit.
    $pdo->prepare(
        'INSERT INTO rate_limits (k, hits, window_start) VALUES (?, 1, ?)
         ON DUPLICATE KEY UPDATE
           hits = IF(window_start < ?, 1, hits + 1),
           window_start = IF(window_start < ?, ?, window_start)'
    )->execute([$key, $now, $cutoff, $cutoff, $now]);
    $stmt = $pdo->prepare('SELECT hits, window_start FROM rate_limits WHERE k = ?');
    $stmt->execute([$key]);
    $row = $stmt->fetch();
    if (!$row) {
        return;
    }
    if ((int) $row['hits'] > $limit) {
        fail('Terlalu banyak percobaan. Coba lagi nanti.', 429, 'RATE_LIMITED');
    }
    // Pembersihan hanya saat jendela baru dimulai, bukan setiap request.
    if ((int) $row['hits'] === 1) {
        try {
            $pdo->exec('DELETE FROM rate_limits WHERE window_start < ' . ($now - 7 * 86400));
        } catch (Throwable $e) {}
    }
}

function send_security_email(string $email, string $title, string $body, bool $fatal = true): bool
{
    $html = '<div style="font-family:Arial,sans-serif;max-width:480px;margin:auto">'
        . '<h2 style="color:#1b5e20">' . htmlspecialchars($title, ENT_QUOTES, 'UTF-8') . '</h2>'
        . '<p>' . htmlspecialchars($body, ENT_QUOTES, 'UTF-8') . '</p>'
        . '<p style="color:#757575;font-size:12px">Jika ini bukan kamu, segera ganti kata sandi.</p>'
        . '</div>';
    return smtp_send($email, $title, $html, $fatal);
}

function bearer_token(): ?string
{
    // InfinityFree menghapus header Authorization, jadi pakai header custom.
    $token = $_SERVER['HTTP_X_TANIKU_TOKEN'] ?? null;
    if (is_string($token) && trim($token) !== '') {
        return trim($token);
    }
    $header = $_SERVER['HTTP_AUTHORIZATION']
        ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION']
        ?? '';
    if (!is_string($header) || !preg_match('/^Bearer\s+(.+)$/i', trim($header), $m)) {
        return null;
    }
    $token = trim($m[1]);
    return $token !== '' ? $token : null;
}

function token_hash(string $token): string
{
    return hash('sha256', $token);
}

function issue_token(int $userId, ?string $deviceId = null): string
{
    $token = bin2hex(random_bytes(32));
    $ttl = (int) (config()['token_ttl'] ?? 2592000);
    $expires = date('Y-m-d H:i:s', time() + $ttl);
    $stmt = db()->prepare(
        'INSERT INTO sessions (user_id, token_hash, token_expires, device_id) VALUES (?, ?, ?, ?)'
    );
    $stmt->execute([$userId, token_hash($token), $expires, $deviceId]);
    return $token;
}

function issue_refresh_token(int $userId, string $accessToken): string
{
    $token = bin2hex(random_bytes(32));
    $expires = date('Y-m-d H:i:s', time() + 60 * 60 * 24 * 90);
    $stmt = db()->prepare(
        'UPDATE sessions SET refresh_hash = ?, refresh_expires = ? WHERE token_hash = ?'
    );
    $stmt->execute([token_hash($token), $expires, token_hash($accessToken)]);
    return $token;
}

function refresh_access_token(string $refreshToken): ?array
{
    $pdo = db();
    $pdo->beginTransaction();
    try {
        // Kunci baris sesi: refresh bersamaan dengan token yang sama hanya
        // bisa berhasil sekali; yang kedua menemukan token sudah terrotasi.
        $stmt = $pdo->prepare(
            'SELECT s.id AS session_id, s.user_id, u.email, u.name, u.email_verified_at
             FROM sessions s JOIN users u ON u.id = s.user_id
             WHERE s.refresh_hash = ? AND s.refresh_expires > ? AND u.deleted_at IS NULL
             FOR UPDATE'
        );
        $stmt->execute([token_hash($refreshToken), date('Y-m-d H:i:s')]);
        $row = $stmt->fetch();
        if (!$row) {
            $pdo->rollBack();
            return null;
        }
        $userId = (int) $row['user_id'];
        // Cabut sesi lama sepenuhnya (access token lama ikut mati), lalu
        // terbitkan pasangan token baru. Refresh token ikut dirotasi.
        $pdo->prepare('DELETE FROM sessions WHERE id = ?')
            ->execute([(int) $row['session_id']]);
        $access = issue_token($userId);
        $newRefresh = issue_refresh_token($userId, $access);
        $pdo->commit();
        return [
            'ok' => true,
            'token' => $access,
            'refreshToken' => $newRefresh,
            'userId' => $userId,
            'email' => $row['email'],
            'name' => $row['name'],
        ];
    } catch (Throwable $e) {
        if ($pdo->inTransaction()) {
            $pdo->rollBack();
        }
        error_log('taniku refresh failed: ' . $e->getMessage());
        return null;
    }
}

function verification_token(): string
{
    return bin2hex(random_bytes(32));
}

function smtp_send(string $to, string $subject, string $html, bool $fatal = true): bool
{
    $cfg = config();
    if (empty($cfg['smtp_host']) || empty($cfg['smtp_user']) || empty($cfg['smtp_pass'])) {
        error_log('taniku smtp: belum dikonfigurasi');
        if ($fatal) {
            fail('Email tidak dapat dikirim saat ini', 500, 'SMTP_NOT_CONFIGURED');
        }
        return false;
    }
    $host = (string) $cfg['smtp_host'];
    $port = (int) ($cfg['smtp_port'] ?? 587);
    $user = (string) $cfg['smtp_user'];
    $from = (string) ($cfg['smtp_from'] ?? $user);

    $socket = @stream_socket_client(
        'tcp://' . $host . ':' . $port,
        $errno,
        $errstr,
        15
    );
    if (!$socket) {
        error_log('taniku smtp connect failed: ' . $errstr);
        if ($fatal) {
            fail('Email tidak dapat dikirim saat ini', 500, 'SMTP_CONNECT_ERROR');
        }
        return false;
    }
    // Mode non-fatal memakai exception untuk menghentikan aliran SMTP.
    try {
    stream_set_timeout($socket, 20);

    $read = static function () use ($socket): string {
        $data = '';
        while (($line = fgets($socket, 2048)) !== false) {
            $data .= $line;
            if (strlen($line) < 4 || $line[3] === ' ') {
                break;
            }
        }
        return $data;
    };
    $send = static function (string $command) use ($socket): void {
        fwrite($socket, $command . "\r\n");
    };
    $expect = static function (string $code, string $label) use ($read, $socket, $fatal): void {
        $response = $read();
        if (strpos($response, $code) !== 0) {
            fclose($socket);
            error_log('taniku smtp ' . $label . ' failed: ' . trim($response));
            if ($fatal) {
                fail('Email tidak dapat dikirim saat ini', 500, 'SMTP_ERROR');
            }
            throw new RuntimeException('smtp ' . $label);
        }
    };

    $expect('220', 'koneksi');
    $send('EHLO taniku.alwaysdata.net');
    $expect('250', 'EHLO');
    $send('STARTTLS');
    $expect('220', 'STARTTLS');
    if (!stream_socket_enable_crypto($socket, true, STREAM_CRYPTO_METHOD_TLS_CLIENT)) {
        fclose($socket);
        error_log('taniku smtp TLS failed');
        if ($fatal) {
            fail('Email tidak dapat dikirim saat ini', 500, 'SMTP_TLS_ERROR');
        }
        throw new RuntimeException('smtp tls');
    }
    $send('EHLO taniku.alwaysdata.net');
    $expect('250', 'EHLO TLS');
    $send('AUTH LOGIN');
    $expect('334', 'AUTH LOGIN');
    $send(base64_encode($user));
    $expect('334', 'username');
    $send(base64_encode((string) $cfg['smtp_pass']));
    $expect('235', 'autentikasi');
    $send('MAIL FROM: <' . $from . '>');
    $expect('250', 'MAIL FROM');
    $send('RCPT TO: <' . $to . '>');
    $expect('250', 'RCPT TO');
    $send('DATA');
    $expect('354', 'DATA');

    $subjectEncoded = '=?UTF-8?B?' . base64_encode($subject) . '?=';
    fwrite(
        $socket,
        'From: Taniku <' . $from . ">\r\n"
        . 'To: ' . $to . "\r\n"
        . 'Subject: ' . $subjectEncoded . "\r\n"
        . "MIME-Version: 1.0\r\n"
        . "Content-Type: text/html; charset=UTF-8\r\n"
        . "\r\n"
        . str_replace("\n.", "\n..", $html) . "\r\n.\r\n"
    );
    $expect('250', 'pengiriman');
    $send('QUIT');
    fclose($socket);
    } catch (RuntimeException $e) {
        error_log('taniku smtp nonfatal failure: ' . $e->getMessage());
        return false;
    }
    return true;
}

function send_password_reset_email(string $email, string $token): void
{
    $link = site_url() . 'reset?token=' . urlencode($token);
    $safeLink = htmlspecialchars($link, ENT_QUOTES, 'UTF-8');
    $html = '<div style="font-family:Arial,sans-serif;max-width:480px;margin:auto">'
        . '<h2 style="color:#1b5e20">Reset kata sandi Taniku</h2>'
        . '<p>Halo,</p>'
        . '<p>Kami menerima permintaan ganti kata sandi. Klik tombol berikut:</p>'
        . '<p><a href="' . $safeLink . '" '
        . 'style="display:inline-block;padding:12px 20px;background:#2e7d32;color:white;'
        . 'text-decoration:none;border-radius:8px">Ganti Kata Sandi</a></p>'
        . '<p>Atau salin tautan ini ke browser:<br>' . $safeLink . '</p>'
        . '<p style="color:#757575;font-size:12px">Tautan berlaku 1 jam. '
        . 'Jika kamu tidak meminta ini, abaikan email ini.</p>'
        . '</div>';
    smtp_send($email, 'Reset kata sandi Taniku', $html);
}

function send_verification_email(string $email, string $token): void
{
    $link = site_url() . '?verify=' . urlencode($token);
    $safeLink = htmlspecialchars($link, ENT_QUOTES, 'UTF-8');
    $html = '<div style="font-family:Arial,sans-serif;max-width:480px;margin:auto">'
        . '<h2 style="color:#1b5e20">Verifikasi email Taniku</h2>'
        . '<p>Halo,</p>'
        . '<p>Silakan klik tombol berikut untuk mengaktifkan akun Taniku kamu:</p>'
        . '<p><a href="' . $safeLink . '" '
        . 'style="display:inline-block;padding:12px 20px;background:#2e7d32;color:white;'
        . 'text-decoration:none;border-radius:8px">Verifikasi Email</a></p>'
        . '<p>Atau salin tautan ini ke browser:<br>' . $safeLink . '</p>'
        . '<p style="color:#757575;font-size:12px">Tautan berlaku selama 24 jam. '
        . 'Jika kamu tidak mendaftar, abaikan email ini.</p>'
        . '</div>';
    smtp_send($email, 'Verifikasi email akun Taniku', $html);
}

function auth_user(): ?array
{
    $token = bearer_token();
    if ($token === null) {
        return null;
    }
    if (random_int(1, 100) === 1) {
        try {
            db()->exec('DELETE FROM users WHERE delete_after IS NOT NULL AND delete_after < NOW()');
        } catch (Throwable $e) {}
    }
    $stmt = db()->prepare(
        'SELECT s.id AS session_id, s.user_id, u.email, u.name, s.token_expires, s.last_used_at, u.email_verified_at
         FROM sessions s JOIN users u ON u.id = s.user_id
         WHERE s.token_hash = ? AND u.deleted_at IS NULL'
    );
    $stmt->execute([token_hash($token)]);
    $row = $stmt->fetch();
    if (!$row || strtotime((string) $row['token_expires']) < time()) {
        return null;
    }
    // Update last_used_at paling banyak sekali per jam, bukan setiap request.
    $lastUsed = (int) strtotime((string) ($row['last_used_at'] ?? ''));
    if ($lastUsed < time() - 3600) {
        db()->prepare('UPDATE sessions SET last_used_at = NOW() WHERE id = ?')
            ->execute([(int) $row['session_id']]);
    }
    return [
        'id' => (int) $row['user_id'],
        'email' => $row['email'],
        'name' => $row['name'],
        'token_expires' => $row['token_expires'],
        'email_verified_at' => $row['email_verified_at'],
    ];
}

function require_user(): array
{
    $user = auth_user();
    if ($user === null) {
        fail('Sesi berakhir. Silakan masuk lagi.', 401, 'UNAUTHORIZED');
    }
    return $user;
}

function require_post(): void
{
    if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') {
        fail('Metode tidak diizinkan', 405, 'METHOD_NOT_ALLOWED');
    }
}

function empty_payload(): array
{
    return [
        'data' => [
            'lahan' => [],
            'musimTanam' => [],
            'aktivitas' => [],
            'panen' => [],
            'saprotan' => [],
            'riwayatStok' => [],
        ],
        'meta' => new stdClass(),
    ];
}

send_cors();
