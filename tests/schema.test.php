<?php
$host = getenv('DB_HOST') ?: '127.0.0.1';
$name = getenv('DB_NAME') ?: 'taniku_test';
$user = getenv('DB_USER') ?: 'root';
$pass = getenv('DB_PASS') ?: 'root';

$pdo = new PDO(
    'mysql:host=' . $host . ';charset=utf8mb4',
    $user,
    $pass,
    [PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION]
);
$pdo->exec('CREATE DATABASE IF NOT EXISTS `' . $name . '`');
$pdo->exec('USE `' . $name . '`');
$pdo->exec(file_get_contents(__DIR__ . '/../server/schema.sql'));

$tables = $pdo->query('SHOW TABLES')->fetchAll(PDO::FETCH_COLUMN);
foreach (['users', 'taniku_data', 'rate_limits'] as $table) {
    if (!in_array($table, $tables, true)) {
        fwrite(STDERR, "Missing table: $table\n");
        exit(1);
    }
}

$columns = $pdo->query('SHOW COLUMNS FROM users')->fetchAll(PDO::FETCH_COLUMN);
foreach (['email_verified_at', 'reset_token', 'refresh_hash', 'deleted_at', 'delete_after'] as $column) {
    if (!in_array($column, $columns, true)) {
        fwrite(STDERR, "Missing column: $column\n");
        exit(1);
    }
}

echo "Schema OK\n";
