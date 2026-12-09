<?php
declare(strict_types=1);

require_once __DIR__ . '/../server/api/record-validation.php';

function expect_valid(?array $error, string $label): void
{
    if ($error !== null) {
        throw new RuntimeException($label . ': semestinya valid, mendapat ' . $error['code'] . ' / ' . $error['message']);
    }
}

function expect_error(?array $error, string $code, string $label): void
{
    if ($error === null || $error['code'] !== $code) {
        throw new RuntimeException($label . ': mengharapkan ' . $code . ', mendapat ' . json_encode($error));
    }
}

$base = [
    'id' => 1,
    'tglPanen' => '2026-12-01',
    'kuantitas' => 100,
    'satuan' => 'kg',
];

expect_valid(taniku_record_validation_error('panen', $base), 'Panen tanpa penjualan');

$withinStock = $base + [];
$withinStock['penjualan'] = [
    ['id' => 1, 'pembeli' => 'Pengepul A', 'tglJual' => '2026-12-02', 'kuantitasJual' => 40, 'hargaSatuan' => 6000],
    ['id' => 2, 'pembeli' => 'Pasar', 'tglJual' => '2026-12-03', 'kuantitasJual' => 60, 'hargaSatuan' => 5500],
];
expect_valid(taniku_record_validation_error('panen', $withinStock), 'Penjualan sesuai hasil panen');

$overSold = $base;
$overSold['penjualan'] = [
    ['id' => 1, 'pembeli' => 'A', 'tglJual' => '2026-12-02', 'kuantitasJual' => 70, 'hargaSatuan' => 6000],
    ['id' => 2, 'pembeli' => 'B', 'tglJual' => '2026-12-03', 'kuantitasJual' => 40, 'hargaSatuan' => 5500],
];
expect_error(taniku_record_validation_error('panen', $overSold), 'SALE_EXCEEDS_HARVEST', 'Penjualan melebihi hasil panen');

$beforeHarvest = $base;
$beforeHarvest['penjualan'] = [
    ['id' => 1, 'pembeli' => 'A', 'tglJual' => '2026-11-30', 'kuantitasJual' => 10, 'hargaSatuan' => 6000],
];
expect_error(taniku_record_validation_error('panen', $beforeHarvest), 'INVALID_DATE', 'Tanggal jual sebelum panen');

$invalidCalendarDate = $base;
$invalidCalendarDate['tglPanen'] = '2026-02-30';
expect_error(taniku_record_validation_error('panen', $invalidCalendarDate), 'INVALID_DATE', 'Tanggal kalender mustahil');

$missingBuyer = $base;
$missingBuyer['penjualan'] = [
    ['id' => 1, 'pembeli' => ' ', 'tglJual' => '2026-12-02', 'kuantitasJual' => 10, 'hargaSatuan' => 6000],
];
expect_error(taniku_record_validation_error('panen', $missingBuyer), 'INVALID_SALE', 'Nama pembeli kosong');

$zeroQuantity = $base;
$zeroQuantity['penjualan'] = [
    ['id' => 1, 'pembeli' => 'A', 'tglJual' => '2026-12-02', 'kuantitasJual' => 0, 'hargaSatuan' => 6000],
];
expect_error(taniku_record_validation_error('panen', $zeroQuantity), 'INVALID_NUMBER', 'Kuantitas penjualan nol');

$legacySale = $base + [
    'tglJual' => '2026-12-02',
    'pembeli' => 'Pembeli Lama',
    'hargaSatuan' => 6500,
];
expect_valid(taniku_record_validation_error('panen', $legacySale), 'Format penjualan lama satu pembeli');

if (!taniku_finite_number(123.5) || taniku_finite_number('1e309')) {
    throw new RuntimeException('Validasi angka finite tidak bekerja');
}

echo "Validasi record Taniku: semua tes lulus.\n";
