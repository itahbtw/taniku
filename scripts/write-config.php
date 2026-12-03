<?php
declare(strict_types=1);

/**
 * Membuat deploy/api/config.php dari environment variable.
 * Dipakai oleh .github/workflows/deploy.yml supaya nilai rahasia tidak
 * ditempel langsung ke dalam heredoc YAML.
 */

$domain = trim((string) (getenv('SITE_DOMAIN') ?: 'taniku.infinityfree.me'));
$domain = preg_replace('#^https?://#i', '', $domain);
$domain = rtrim($domain, '/');
$siteOrigin = 'https://' . $domain;
$siteUrl = $siteOrigin . '/';

$smtpUser = (string) (getenv('SMTP_USER') ?: '');
$smtpFrom = (string) (getenv('SMTP_FROM') ?: $smtpUser);

$required = ['DB_HOST', 'DB_NAME', 'DB_USER', 'DB_PASS'];
$missing = [];
foreach ($required as $name) {
    if (trim((string) (getenv($name) ?: '')) === '') {
        $missing[] = $name;
    }
}
if ($missing) {
    fwrite(STDERR, 'Secret belum diatur: ' . implode(', ', $missing) . "\n");
    exit(1);
}

$config = [
    'db_host' => (string) (getenv('DB_HOST') ?: ''),
    'db_name' => (string) (getenv('DB_NAME') ?: ''),
    'db_user' => (string) (getenv('DB_USER') ?: ''),
    'db_pass' => (string) (getenv('DB_PASS') ?: ''),
    'allowed_origins' => [
        'https://appassets.androidplatform.net',
        $siteOrigin,
        $siteUrl,
    ],
    'site_url' => $siteUrl,
    'smtp_host' => (string) (getenv('SMTP_HOST') ?: ''),
    'smtp_port' => (int) (getenv('SMTP_PORT') ?: 587),
    'smtp_user' => $smtpUser,
    'smtp_pass' => (string) (getenv('SMTP_PASS') ?: ''),
    'smtp_from' => $smtpFrom,
    'token_ttl' => 60 * 60 * 24 * 30,
    'max_payload_bytes' => 2 * 1024 * 1024,
];

$out = (string) (getenv('CONFIG_OUT') ?: 'deploy/api/config.php');
$dir = dirname($out);
if (!is_dir($dir)) {
    mkdir($dir, 0755, true);
}
file_put_contents(
    $out,
    "<?php\n// File dibuat otomatis oleh scripts/write-config.php. Jangan di-commit.\nreturn "
        . var_export($config, true)
        . ";\n"
);
echo "Config ditulis ke {$out}\n";
