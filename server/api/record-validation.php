<?php
declare(strict_types=1);

/**
 * Memeriksa tanggal ISO secara kalender, bukan hanya bentuk YYYY-MM-DD.
 */
function taniku_valid_iso_date(mixed $value): bool
{
    if (!is_string($value) || !preg_match('/^\d{4}-\d{2}-\d{2}$/D', $value)) {
        return false;
    }

    $date = DateTimeImmutable::createFromFormat('!Y-m-d', $value);
    $errors = DateTimeImmutable::getLastErrors();

    return $date !== false
        && ($errors === false || ($errors['warning_count'] === 0 && $errors['error_count'] === 0))
        && $date->format('Y-m-d') === $value;
}

/**
 * Angka JSON harus finite. is_numeric() saja masih menerima notasi eksponen
 * yang dapat meluap menjadi INF saat dikonversi menjadi float.
 */
function taniku_finite_number(mixed $value): bool
{
    return is_numeric($value) && is_finite((float) $value);
}

/**
 * Mengembalikan error bisnis untuk record yang diterima API, atau null.
 *
 * @return array{code: string, message: string}|null
 */
function taniku_record_validation_error(string $key, array $record): ?array
{
    foreach (['tanggal', 'tglMulai', 'tglSelesai', 'tglPanen', 'tglJual'] as $field) {
        $value = $record[$field] ?? null;
        if ($value !== null && $value !== '' && !taniku_valid_iso_date($value)) {
            return ['code' => 'INVALID_DATE', 'message' => 'Tanggal kalender tidak valid'];
        }
    }

    if ($key !== 'panen') {
        return null;
    }

    $harvestDate = $record['tglPanen'] ?? '';
    if (!taniku_valid_iso_date($harvestDate)) {
        return ['code' => 'INVALID_DATE', 'message' => 'Tanggal panen wajib diisi dengan tanggal yang valid'];
    }

    $harvestQuantity = $record['kuantitas'] ?? null;
    if (!taniku_finite_number($harvestQuantity) || (float) $harvestQuantity <= 0) {
        return ['code' => 'INVALID_NUMBER', 'message' => 'Kuantitas panen harus lebih dari 0'];
    }

    $sales = $record['penjualan'] ?? null;
    if (is_array($sales) && count($sales) > 0) {
        $totalQuantity = 0.0;
        foreach ($sales as $sale) {
            if (!is_array($sale)) {
                return ['code' => 'INVALID_SALE', 'message' => 'Data penjualan tidak valid'];
            }

            $buyer = $sale['pembeli'] ?? null;
            if (!is_string($buyer) || trim($buyer) === '') {
                return ['code' => 'INVALID_SALE', 'message' => 'Nama pembeli wajib diisi'];
            }

            $saleDate = $sale['tglJual'] ?? '';
            if (!taniku_valid_iso_date($saleDate) || $saleDate < $harvestDate) {
                return ['code' => 'INVALID_DATE', 'message' => 'Tanggal jual harus valid dan tidak boleh sebelum panen'];
            }

            $quantity = $sale['kuantitasJual'] ?? null;
            $price = $sale['hargaSatuan'] ?? null;
            if (!taniku_finite_number($quantity) || (float) $quantity <= 0) {
                return ['code' => 'INVALID_NUMBER', 'message' => 'Kuantitas dijual harus lebih dari 0'];
            }
            if (!taniku_finite_number($price) || (float) $price <= 0) {
                return ['code' => 'INVALID_NUMBER', 'message' => 'Harga jual harus lebih dari 0'];
            }

            $totalQuantity += (float) $quantity;
        }

        if ($totalQuantity > (float) $harvestQuantity + 1e-9) {
            return ['code' => 'SALE_EXCEEDS_HARVEST', 'message' => 'Total penjualan melebihi kuantitas panen'];
        }

        return null;
    }

    // Kompatibilitas untuk catatan versi lama yang menyimpan satu pembeli
    // langsung pada field tglJual/pembeli/hargaSatuan.
    $legacyDate = (string) ($record['tglJual'] ?? '');
    $legacyPrice = $record['hargaSatuan'] ?? 0;
    if ($legacyDate !== '' || (taniku_finite_number($legacyPrice) && (float) $legacyPrice > 0)) {
        if (!is_string($record['pembeli'] ?? null) || trim($record['pembeli']) === '') {
            return ['code' => 'INVALID_SALE', 'message' => 'Nama pembeli wajib diisi'];
        }
        if (!taniku_valid_iso_date($legacyDate) || $legacyDate < $harvestDate) {
            return ['code' => 'INVALID_DATE', 'message' => 'Tanggal jual harus valid dan tidak boleh sebelum panen'];
        }
        if (!taniku_finite_number($legacyPrice) || (float) $legacyPrice <= 0) {
            return ['code' => 'INVALID_NUMBER', 'message' => 'Harga jual harus lebih dari 0'];
        }
    }

    return null;
}
