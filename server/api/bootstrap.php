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
    echo json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function fail(string $message, int $status = 400, string $code = 'ERROR'): never
{
    json_out(['ok' => false, 'code' => $code, 'message' => $message], $status);
}

function read_json(): array
{
    $raw = file_get_contents('php://input');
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
        $cfg['db_host'],
        $cfg['db_name']
    );
    try {
        $pdo = new PDO($dsn, $cfg['db_user'], $cfg['db_pass'], [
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
    $key = substr($action . ':' . $ip, 0, 191);
    $pdo = db();
    $pdo->prepare(
        'INSERT INTO rate_limits (k, hits, window_start) VALUES (?, 1, ?)
         ON DUPLICATE KEY UPDATE hits = hits + 1'
    )->execute([$key, time()]);
    $stmt = $pdo->prepare('SELECT hits, window_start FROM rate_limits WHERE k = ?');
    $stmt->execute([$key]);
    $row = $stmt->fetch();
    if ($row && time() - (int) $row['window_start'] > $windowSeconds) {
        $pdo->prepare('UPDATE rate_limits SET hits = 1, window_start = ? WHERE k = ?')
            ->execute([time(), $key]);
        return;
    }
    if ($row && (int) $row['hits'] > $limit) {
        fail('Terlalu banyak percobaan. Coba lagi nanti.', 429, 'RATE_LIMITED');
    }
    // Bersihkan rate_limits lama secara berkala.
    try {
        $pdo->exec('DELETE FROM rate_limits WHERE window_start < ' . (time() - 7 * 86400));
    } catch (Throwable $e) {}
}

function send_security_email(string $email, string $title, string $body): void
{
    $html = '<div style="font-family:Arial,sans-serif;max-width:480px;margin:auto">'
        . '<h2 style="color:#1b5e20">' . htmlspecialchars($title, ENT_QUOTES, 'UTF-8') . '</h2>'
        . '<p>' . htmlspecialchars($body, ENT_QUOTES, 'UTF-8') . '</p>'
        . '<p style="color:#757575;font-size:12px">Jika ini bukan kamu, segera ganti kata sandi.</p>'
        . '</div>';
    smtp_send($email, $title, $html);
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
    $stmt = db()->prepare(
        'SELECT s.id AS session_id, s.user_id, u.email, u.name, u.email_verified_at
         FROM sessions s JOIN users u ON u.id = s.user_id
         WHERE s.refresh_hash = ? AND s.refresh_expires > NOW()
         AND u.deleted_at IS NULL'
    );
    $stmt->execute([token_hash($refreshToken)]);
    $row = $stmt->fetch();
    if (!$row) {
        return null;
    }
    $access = issue_token((int) $row['user_id']);
    // Link refresh token to new session
    db()->prepare('UPDATE sessions SET refresh_hash = ?, refresh_expires = ? WHERE token_hash = ?')
        ->execute([token_hash($refreshToken), date('Y-m-d H:i:s', time() + 60 * 60 * 24 * 90), token_hash($access)]);
    // Remove refresh from old session
    db()->prepare('UPDATE sessions SET refresh_hash = NULL, refresh_expires = NULL WHERE id = ?')
        ->execute([(int) $row['session_id']]);
    return [
        'ok' => true,
        'token' => $access,
        'refreshToken' => $refreshToken,
        'userId' => (int) $row['user_id'],
        'email' => $row['email'],
        'name' => $row['name'],
    ];
}

function verification_token(): string
{
    return bin2hex(random_bytes(32));
}

function smtp_send(string $to, string $subject, string $html): void
{
    $cfg = config();
    if (empty($cfg['smtp_host']) || empty($cfg['smtp_user']) || empty($cfg['smtp_pass'])) {
        fail('SMTP belum dikonfigurasi', 500, 'SMTP_NOT_CONFIGURED');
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
        fail('Gagal terhubung ke SMTP: ' . $errstr, 500, 'SMTP_CONNECT_ERROR');
    }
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
    $expect = static function (string $code, string $label) use ($read, $socket): void {
        $response = $read();
        if (strpos($response, $code) !== 0) {
            fclose($socket);
            fail('SMTP gagal pada ' . $label . ': ' . trim($response), 500, 'SMTP_ERROR');
        }
    };

    $expect('220', 'koneksi');
    $send('EHLO taniku.alwaysdata.net');
    $expect('250', 'EHLO');
    $send('STARTTLS');
    $expect('220', 'STARTTLS');
    if (!stream_socket_enable_crypto($socket, true, STREAM_CRYPTO_METHOD_TLS_CLIENT)) {
        fclose($socket);
        fail('Gagal mengaktifkan TLS SMTP', 500, 'SMTP_TLS_ERROR');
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
    db()->exec('DELETE FROM users WHERE delete_after IS NOT NULL AND delete_after < NOW()');
    $stmt = db()->prepare(
        'SELECT s.id AS session_id, s.user_id, u.email, u.name, s.token_expires, u.email_verified_at
         FROM sessions s JOIN users u ON u.id = s.user_id
         WHERE s.token_hash = ? AND u.deleted_at IS NULL'
    );
    $stmt->execute([token_hash($token)]);
    $row = $stmt->fetch();
    if (!$row || strtotime((string) $row['token_expires']) < time()) {
        return null;
    }
    // Update last_used_at
    db()->prepare('UPDATE sessions SET last_used_at = NOW() WHERE id = ?')
        ->execute([(int) $row['session_id']]);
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
        ],
        'meta' => [],
    ];
}

send_cors();
