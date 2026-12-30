# Clean URL AtharClean (tanpa .html)

Target: `/layanan`, `/artikel`, `/artikel/sofa-bau-apek` — file tetap `.html`.

## Config per hosting (sudah disiapkan di repo)
- **Vercel**: `vercel.json` (`cleanUrls: true`) — otomatis, termasuk redirect `.html` -> bersih.
- **Netlify**: `_redirects` + Pretty URLs otomatis.
- **Cloudflare Pages**: extensionless otomatis; `_redirects` untuk 301 dari `.html`.
- **Apache** (hosting WP owner): `.htaccess` di root.
- **Nginx**: tambahkan di server block:
  `location / { try_files $uri $uri.html $uri/ =404; }`
  plus redirect `.html`: `if ($request_uri ~ ^/(.+)\.html$) { return 301 /$1; }`

## Saat go-live (wajib, satu paket)
1. Ganti semua link internal `*.html` -> tanpa ekstensi (`layanan.html` -> `/layanan`, `artikel/x.html` -> `/artikel/x`, `index.html` -> `/`).
2. Canonical, og:url, schema `@id`/url, sitemap.xml, llms.txt ikut format bersih.
3. Pastikan redirect 301 `.html` -> bersih jalan (cek satu-satu).
4. Submit sitemap baru di Search Console.

## Kenapa belum diganti sekarang
Preview githack tidak mendukung routing; link bersih 404 di preview.
Link internal diganti tepat saat deploy ke hosting final.
