# AtharClean — 1 Project PHP Vanilla

Satu repo, satu project, tetap cPanel Fahmi. Tanpa framework, tanpa Cloudflare.

- `public/` — atharclean.id public page. HTML static identik SEO/GEO, di-deploy ke `public_html/`.
- `admin/` — app.atharclean.id admin login + API PHP + PDF + APK/version, di-deploy ke `public_html/app.atharclean.id/`.
- `shared/` — config bersama (sample saja). Secret asli `admin/api/config.php` hanya di server, tidak di repo, tidak ditimpa deploy.
- `android/` — source Kotlin native. API tetap `app.atharclean.id/api/api.php`, kompatibel.
- `.cpanel.yml` — push GitHub auto-deploy public + admin sekaligus. Sesudah setup Git di cPanel sekali, update cukup push, tanpa browser cPanel manual.

Database: MySQL existing yang sama (config server). Public page tidak butuh DB demi speed/SEO.
