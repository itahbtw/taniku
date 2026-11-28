<?php
declare(strict_types=1);

/**
 * Inisialisasi umum: CORS, database, dan helper response.
 * File ini tidak boleh diakses langsung dari browser (di-blok .htaccess).
 */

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

function json_out(array $data, int $status = 200)
{
    http_response_code($status);
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function fail(string $message, int $status = 400, string $code = 'ERROR')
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

function issue_token(int $userId): string
{
    $token = bin2hex(random_bytes(32));
    $ttl = (int) (config()['token_ttl'] ?? 2592000);
    $expires = date('Y-m-d H:i:s', time() + $ttl);
    $stmt = db()->prepare(
        'UPDATE users SET token_hash = ?, token_expires = ? WHERE id = ?'
    );
    $stmt->execute([token_hash($token), $expires, $userId]);
    return $token;
}

function auth_user(): ?array
{
    $token = bearer_token();
    if ($token === null) {
        return null;
    }
    $stmt = db()->prepare(
        'SELECT id, email, name, token_expires FROM users WHERE token_hash = ?'
    );
    $stmt->execute([token_hash($token)]);
    $row = $stmt->fetch();
    if (!$row || strtotime((string) $row['token_expires']) < time()) {
        return null;
    }
    return $row;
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
        ],
        'meta' => new stdClass(),
    ];
}

send_cors();
