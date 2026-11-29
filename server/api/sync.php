<?php
declare(strict_types=1);

require_once __DIR__ . '/bootstrap.php';

$user = require_user();
if (empty($user['email_verified_at'])) {
    fail('Email belum diverifikasi', 403, 'EMAIL_NOT_VERIFIED');
}
$userId = (int) $user['id'];

if (($_SERVER['REQUEST_METHOD'] ?? '') === 'GET') {
    pull_data($userId);
}
require_post();
push_data($userId);

function pull_data(int $userId): void
{
    $stmt = db()->prepare('SELECT payload, version, updated_at FROM taniku_data WHERE user_id = ?');
    $stmt->execute([$userId]);
    $row = $stmt->fetch();

    if (!$row) {
        json_out([
            'ok' => true,
            'empty' => true,
            'version' => 0,
            'data' => empty_payload()['data'],
            'meta' => new stdClass(),
        ]);
    }

    $payload = json_decode((string) $row['payload'], true);
    if (!is_array($payload) || !isset($payload['data']) || !is_array($payload['data'])) {
        $payload = empty_payload();
    }
    json_out([
        'ok' => true,
        'empty' => false,
        'version' => (int) $row['version'],
        'updatedAt' => $row['updated_at'],
        'deviceId' => (string) ($payload['deviceId'] ?? ''),
        'data' => $payload['data'],
        'meta' => $payload['meta'] ?? new stdClass(),
    ]);
}

function push_data(int $userId): void
{
    $length = (int) ($_SERVER['CONTENT_LENGTH'] ?? 0);
    $max = (int) (config()['max_payload_bytes'] ?? 2097152);
    if ($length > $max + 4096) {
        fail('Data terlalu besar untuk disinkronisasi', 413, 'PAYLOAD_TOO_LARGE');
    }

    $body = read_json();
    $baseVersion = isset($body['baseVersion']) ? (int) $body['baseVersion'] : -1;
    $payload = $body['payload'] ?? null;
    if (!is_array($payload)) {
        fail('Payload tidak valid', 400, 'INVALID_PAYLOAD');
    }
    $validated = validate_payload($payload, $max);

    $pdo = db();
    $pdo->beginTransaction();
    try {
        $stmt = $pdo->prepare('SELECT version FROM taniku_data WHERE user_id = ? FOR UPDATE');
        $stmt->execute([$userId]);
        $row = $stmt->fetch();

        $encoded = json_encode($validated, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
        if ($encoded === false || strlen($encoded) > $max) {
            throw new RuntimeException('Payload too large');
        }

        if (!$row) {
            $stmt = $pdo->prepare(
                'INSERT INTO taniku_data (user_id, payload, version, updated_at)
                 VALUES (?, ?, 1, NOW())'
            );
            $stmt->execute([$userId, $encoded]);
            $newVersion = 1;
        } else {
            $currentVersion = (int) $row['version'];
            if ($baseVersion !== $currentVersion) {
                $pdo->rollBack();
                fail(
                    'Data berubah di perangkat lain. Sinkronisasi ulang akan menggabungkannya.',
                    409,
                    'VERSION_CONFLICT'
                );
            }
            $stmt = $pdo->prepare(
                'UPDATE taniku_data SET payload = ?, version = version + 1, updated_at = NOW()
                 WHERE user_id = ?'
            );
            $stmt->execute([$encoded, $userId]);
            $newVersion = $currentVersion + 1;
        }

        $pdo->commit();
    } catch (Throwable $e) {
        if ($pdo->inTransaction()) {
            $pdo->rollBack();
        }
        fail('Gagal menyimpan data: ' . $e->getMessage(), 500, 'SAVE_ERROR');
    }

    json_out(['ok' => true, 'version' => $newVersion]);
}

function validate_payload(array $payload, int $max): array
{
    $data = $payload['data'] ?? null;
    $meta = $payload['meta'] ?? [];
    if (!is_array($data) || !is_array($meta)) {
        fail('Struktur data tidak valid', 400, 'INVALID_PAYLOAD');
    }

    $clean = ['lahan' => [], 'musimTanam' => [], 'aktivitas' => [], 'panen' => []];
    foreach ($clean as $key => $_) {
        $items = $data[$key] ?? [];
        if (!is_array($items) || count($items) > 20000) {
            fail('Jumlah catatan ' . $key . ' melebihi batas', 400, 'TOO_MANY_RECORDS');
        }
        foreach ($items as $item) {
            if (!is_array($item)) {
                continue;
            }
            $clean[$key][] = array_slice($item, 0, 60, true);
        }
    }

    $cleanMeta = [];
    foreach ($meta as $uid => $entry) {
        if (!is_array($entry)) {
            continue;
        }
        $metaEntry = [
            'u' => (int) ($entry['u'] ?? 0),
            'd' => !empty($entry['d']) ? 1 : 0,
        ];
        if (!empty($entry['d']) && is_array($entry['rec'] ?? null)) {
            $metaEntry['rec'] = array_slice($entry['rec'], 0, 60, true);
        }
        $cleanMeta[(string) $uid] = $metaEntry;
        if (count($cleanMeta) > 100000) {
            fail('Metadata terlalu banyak', 400, 'TOO_MANY_RECORDS');
        }
    }

    $deviceId = isset($payload['deviceId']) ? substr((string) $payload['deviceId'], 0, 64) : '';
    return ['data' => $clean, 'meta' => (object) $cleanMeta, 'deviceId' => $deviceId];
}
