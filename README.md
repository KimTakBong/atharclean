# AtharClean

Satu project untuk website, dashboard admin, dan aplikasi Android AtharClean — jasa vakum tungau & cuci kasur Jabodetabek.

[![Website](https://img.shields.io/badge/website-atharclean.id-1565c0)](https://atharclean.id)
[![Dashboard](https://img.shields.io/badge/dashboard-app.atharclean.id-0d3f7d)](https://app.atharclean.id)
[![Stack](https://img.shields.io/badge/stack-PHP%20vanilla%20%2B%20Kotlin%20native-137a3f)](#arsitektur)

## Ringkasan

| Bagian | Alamat | Isi |
| --- | --- | --- |
| Website publik | [atharclean.id](https://atharclean.id) | Landing page, halaman kota, artikel, pricelist |
| Dashboard admin | [app.atharclean.id](https://app.atharclean.id) | Invoice, customer, cleaner, pricelist, log, notifikasi |
| Aplikasi Android | APK dari dashboard | Buat invoice, tandai lunas, kirim PDF ke WhatsApp, push notification |

Satu repo, satu project. Push ke `main` otomatis deploy website + dashboard sekaligus. Tidak ada route `atharclean.id/admin` — admin hanya di subdomain `app.atharclean.id`.

## Struktur Repo

```text
.
├── public/     Website publik (HTML statis) → public_html/
├── admin/      Dashboard + API PHP + APK → public_html/app.atharclean.id/
│   ├── api/    API PHP vanilla (api.php, pdf_lib.php)
│   └── public/ APK + version.json buat update aplikasi
├── android/    Source aplikasi Android native Kotlin
├── shared/     Config bersama (contoh saja, tanpa secret)
└── docs/       Aturan landing page, checklist SEO/GEO, redirect map
```

## Arsitektur

- **PHP vanilla** di cPanel, tanpa framework. Database MySQL yang sama untuk dashboard dan aplikasi.
- **Website statis** murni HTML/CSS/JS ringan — cepat, tidak butuh database, aman buat SEO.
- **Android native Kotlin**, tanpa WebView. Update aplikasi lewat `version.json` + APK di dashboard.
- **Push notification** Firebase Cloud Messaging: token HP cleaner terdaftar ke server sesudah login, admin kirim dari menu Notifikasi dashboard (cleaner tertentu atau semua), semua kiriman tercatat di riwayat + log audit.
- **Log audit** admin-only, read-only: login, ubah pricelist, invoice, kirim WhatsApp, push notification, lengkap dengan IP, browser, device, dan lokasi perkiraan.

## SEO & GEO

- URL bersih tanpa `.html`, redirect 301 untuk URL lama dan trailing slash.
- Title, meta description, canonical, Open Graph, dan schema.org (LocalBusiness, Service, FAQ, Article) di setiap halaman.
- `sitemap.xml`, `robots.txt`, dan `llms.txt` untuk mesin pencari dan AI search.
- Artikel saling terhubung (internal link), halaman kota per area layanan.
- Tracking: Google Tag Manager, GA4, Meta Pixel, event klik WhatsApp.

Detail aturan dan checklist ada di folder [`docs/`](docs/).

## Dashboard

- Ringkasan income mingguan/bulanan/tahunan, tren, status pembayaran.
- Top service, income per kategori, top customer, customer baru vs repeat.
- Kelola customer, cleaner, pricelist + kategori, akun + hak akses per group (UACL).
- Setting rekening pembayaran dan nomor WhatsApp website (ganti sekali, semua tombol WhatsApp di website ikut berubah).
- Bahasa Indonesia / English, mode terang/gelap, responsif desktop dan mobile.

## Deploy

1. Push ke branch `main` di GitHub.
2. Cron di cPanel menarik repo dan menyalin `public/` ke `public_html/`, `admin/` ke `public_html/app.atharclean.id/`.
3. File secret di server tidak pernah ditimpa deploy.

Update APK: build dari `android/build.sh`, unggah APK + `version.json` ke `admin/public/`, cleaner menerima pemberitahuan update di aplikasi.

## Keamanan

- Secret hanya di server, tidak pernah masuk repo: config database dan service account Firebase.
- Config Firebase aplikasi Android di-inject saat build dari file lokal, tidak di-commit.
- Login PIN dengan penguncian percobaan gagal, hak akses dicek di server, error internal tidak pernah ditampilkan ke user.
- File internal (data, invoice, config) diblokir dari akses web.

## Pengembangan

```bash
# Build APK Android (butuh JDK 17 + Android SDK)
cd android && bash build.sh

# Dashboard dan website: edit file, push, auto-deploy
```

Dokumen pendukung: aturan landing page, checklist SEO/GEO, dan peta redirect ada di [`docs/`](docs/).
