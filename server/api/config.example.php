<?php
/**
 * Konfigurasi server Taniku.
 * Salin file ini menjadi config.php, isi kredensial database milikmu,
 * lalu JANGAN commit config.php ke GitHub (sudah masuk .gitignore).
 *
 * Di alwaysdata: Administration -> Databases -> MySQL.
 * Host database: mysql-[akun].alwaysdata.net.
 */

return [
    'db_host' => 'mysql-taniku.alwaysdata.net', // ganti sesuai akun
    'db_name' => 'taniku_app',                  // ganti
    'db_user' => 'taniku',                      // ganti
    'db_pass' => 'password-database-kamu',      // ganti

    /**
     * Origin yang diizinkan memanggil API (dipakai untuk CORS).
     * Tambahkan domain website kamu setelah domain dibuat.
     * Origin WebView Android sudah include secara default.
     */
    'allowed_origins' => [
        'https://appassets.androidplatform.net',
        'https://taniku.alwaysdata.net',
        // 'https://domainkamu.com',
    ],

    // URL publik website, dipakai untuk tautan verifikasi/reset di email.
    'site_url' => 'https://taniku.alwaysdata.net/',

    // SMTP untuk email verifikasi. InfinityFree free memblokir mail(),
    // jadi pakai layanan SMTP eksternal (mis. Brevo / Gmail app password).
    'smtp_host' => 'smtp-relay.brevo.com',
    'smtp_port' => 587,
    'smtp_user' => 'login-smtp-kamu',
    'smtp_pass' => 'smtp-key-kamu',
    'smtp_from' => 'email-yang-sudah-diverifikasi',

    // Masa berlaku token login (detik). Default 30 hari.
    'token_ttl' => 60 * 60 * 24 * 30,

    // Batas ukuran payload sinkronisasi (byte). Default 2 MB.
    'max_payload_bytes' => 2 * 1024 * 1024,
];
