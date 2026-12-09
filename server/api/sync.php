<?php
declare(strict_types=1);

require_once __DIR__ . '/bootstrap.php';
require_once __DIR__ . '/record-validation.php';

$user = require_user();
if (empty($user['email_verified_at'])) {
    fail('Email belum diverifikasi', 403, 'EMAIL_NOT_VERIFIED');
}
$userId = (int) $user['id'];
rate_limit('sync:' . $userId, 60, 60);

if (($_SERVER['REQUEST_METHOD'] ?? '') === 'GET') {
    pull_data($userId);
}
require_post();
push_changes($userId);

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
            'deviceId' => '',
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

function push_changes(int $userId): void
{
    $length = (int) ($_SERVER['CONTENT_LENGTH'] ?? 0);
    $max = (int) (config()['max_payload_bytes'] ?? 2097152);
    if ($length > $max + 8192) {
        fail('Data terlalu besar', 413, 'PAYLOAD_TOO_LARGE');
    }

    $body = read_json();
    $baseVersion = isset($body['baseVersion']) ? (int) $body['baseVersion'] : -1;
    $changes = $body['changes'] ?? null;

    // Kompatibel dengan APK lama yang masih mengirim payload lengkap.
    if (!is_array($changes) && isset($body['payload']) && is_array($body['payload'])) {
        $old = $body['payload'];
        $changes = [];
        foreach (['lahan', 'musimTanam', 'aktivitas', 'panen'] as $key) {
            foreach (($old['data'][$key] ?? []) as $rec) {
                if (!is_array($rec) || !isset($rec['id'])) {
                    continue;
                }
                $uid = $key . ':' . (int) $rec['id'];
                $meta = $old['meta'][$uid] ?? [];
                $changes[] = [
                    'uid' => $uid,
                    'key' => $key,
                    'id' => (int) $rec['id'],
                    'd' => !empty($meta['d']) ? 1 : 0,
                    'rec' => $rec,
                    'f' => $meta['f'] ?? [],
                ];
            }
        }
    }

    if (!is_array($changes) || count($changes) > 20000) {
        fail('Daftar perubahan tidak valid', 400, 'INVALID_CHANGES');
    }
    $deviceId = isset($body['deviceId'])
        ? substr((string) $body['deviceId'], 0, 64)
        : '';
    $pdo = db();
    $pdo->beginTransaction();
    try {
        $stmt = $pdo->prepare('SELECT payload, version FROM taniku_data WHERE user_id = ? FOR UPDATE');
        $stmt->execute([$userId]);
        $row = $stmt->fetch();
        $currentVersion = $row ? (int) $row['version'] : 0;
        $payload = $row
            ? json_decode((string) $row['payload'], true)
            : empty_payload();
        if (!is_array($payload) || !isset($payload['data']) || !is_array($payload['data'])) {
            $payload = empty_payload();
        }
        if (!isset($payload['meta']) || !is_array($payload['meta'])) {
            $payload['meta'] = [];
        }

        if ($baseVersion !== $currentVersion) {
            $pdo->rollBack();
            fail('Data berubah di perangkat lain. Sinkronisasi ulang.', 409, 'VERSION_CONFLICT');
        }

        $newVersion = $currentVersion + 1;
        $newU = time() * 1000;
        foreach ($changes as $change) {
            $validated = validate_change($change, $newU);
            $uid = $validated['uid'];
            $key = $validated['key'];
            $id = $validated['id'];
            $d = $validated['d'];

            $payload['data'][$key] = array_values(array_filter(
                $payload['data'][$key] ?? [],
                static fn($item) => !is_array($item) || (int) ($item['id'] ?? -1) !== $id
            ));

            if ($d === 1) {
                $payload['meta'][$uid] = [
                    'u' => $newU,
                    'd' => 1,
                    'rec' => $validated['rec'],
                ];
            } else {
                $payload['data'][$key][] = $validated['rec'];
                $fields = [];
                foreach (array_keys($validated['rec']) as $field) {
                    $fields[(string) $field] = $newU;
                }
                $payload['meta'][$uid] = [
                    'u' => $newU,
                    'd' => 0,
                    'f' => $fields,
                ];
            }
        }

        $payload['deviceId'] = $deviceId;
        $encoded = json_encode($payload, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
        if ($encoded === false || strlen($encoded) > $max) {
            throw new RuntimeException('Payload too large');
        }

        if (!$row) {
            $stmt = $pdo->prepare(
                'INSERT INTO taniku_data (user_id, payload, version, updated_at)
                 VALUES (?, ?, ?, NOW())'
            );
            $stmt->execute([$userId, $encoded, $newVersion]);
        } else {
            $stmt = $pdo->prepare(
                'UPDATE taniku_data SET payload = ?, version = ?, updated_at = NOW()
                 WHERE user_id = ?'
            );
            $stmt->execute([$encoded, $newVersion, $userId]);
        }
        $pdo->commit();
    } catch (Throwable $e) {
        if ($pdo->inTransaction()) {
            $pdo->rollBack();
        }
        // Jangan bocorkan detail database ke client.
        error_log('taniku sync save failed: ' . $e->getMessage());
        fail('Gagal menyimpan data', 500, 'SAVE_ERROR');
    }

    json_out(['ok' => true, 'version' => $newVersion]);
}

function validate_penjualan($value): void
{
    if (!is_array($value)) {
        fail('Data penjualan tidak valid', 400, 'INVALID_CHANGE');
    }
    if (count($value) > 500) {
        fail('Data penjualan terlalu banyak', 400, 'INVALID_CHANGE');
    }
    foreach ($value as $sale) {
        if (!is_array($sale)) {
            fail('Data penjualan tidak valid', 400, 'INVALID_CHANGE');
        }
        $tgl = $sale['tglJual'] ?? '';
        if ($tgl !== '' && !preg_match('/^\d{4}-\d{2}-\d{2}$/', (string) $tgl)) {
            fail('Format tanggal tidak valid', 400, 'INVALID_DATE');
        }
        foreach (['kuantitasJual', 'hargaSatuan'] as $num) {
            if (isset($sale[$num]) && (!is_numeric($sale[$num]) || (float) $sale[$num] < 0)) {
                fail('Angka tidak valid', 400, 'INVALID_NUMBER');
            }
        }
        if (isset($sale['pembeli']) && is_string($sale['pembeli']) && strlen($sale['pembeli']) > 200) {
            fail('Teks terlalu panjang', 400, 'TOO_LONG');
        }
    }
}

function validate_change(array $change, int $newU): array
{
    $key = (string) ($change['key'] ?? '');
    if (!in_array($key, ['lahan', 'musimTanam', 'aktivitas', 'panen', 'saprotan'], true)) {
        fail('Jenis data tidak valid', 400, 'INVALID_CHANGE');
    }
    $id = (int) ($change['id'] ?? 0);
    if ($id <= 0) {
        fail('ID tidak valid', 400, 'INVALID_CHANGE');
    }
    $uid = $key . ':' . $id;
    if ((string) ($change['uid'] ?? '') !== $uid) {
        fail('UID tidak cocok', 400, 'INVALID_CHANGE');
    }
    $d = !empty($change['d']) ? 1 : 0;
    $rec = $change['rec'] ?? null;
    if (!is_array($rec) || (int) ($rec['id'] ?? 0) !== $id) {
        fail('Isi catatan tidak valid', 400, 'INVALID_CHANGE');
    }
    $rec = array_slice($rec, 0, 60, true);
    foreach ($rec as $field => $value) {
        $field = (string) $field;
        if (in_array($field, ['tanggal', 'tglMulai', 'tglSelesai', 'tglPanen', 'tglJual'], true)) {
            if ($value !== null && $value !== '' && !preg_match('/^\d{4}-\d{2}-\d{2}$/', (string) $value)) {
                fail('Format tanggal tidak valid', 400, 'INVALID_DATE');
            }
        } elseif (in_array($field, ['luas', 'jumlah', 'nominal', 'kuantitas', 'hargaSatuan'], true)) {
            if (!taniku_finite_number($value) || (float) $value < 0) {
                fail('Angka tidak valid', 400, 'INVALID_NUMBER');
            }
        } elseif ($field === 'penjualan') {
            validate_penjualan($value);
        } elseif (is_string($value) && strlen($value) > 500) {
            fail('Teks terlalu panjang', 400, 'TOO_LONG');
        }
    }

    $recordError = taniku_record_validation_error($key, $rec);
    if ($recordError !== null) {
        fail($recordError['message'], 400, $recordError['code']);
    }

    return ['uid' => $uid, 'key' => $key, 'id' => $id, 'd' => $d, 'rec' => $rec];
}
