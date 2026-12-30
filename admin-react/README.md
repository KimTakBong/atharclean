# Dashboard AtharClean — React + TypeScript (Vite)

Parity port dari `../admin/index.html` (vanilla). API PHP tidak diubah:
semua call pola sama `api/api.php?action=...`, `credentials:'same-origin'`,
JSON body, tanpa token (session cookie). Override endpoint bila perlu:
`VITE_API_URL=... npm run build`.

## Build
```bash
npm install
npm run build   # tsc -b && vite build, base './', output dist/
```

## Deploy (belum dilakukan)
Isi `dist/` diasumsikan ditaruh di root `admin/` (sejajar `api/`, `public/`,
`manifest.json`, `sw.js`) — sama seperti `index.html` vanilla, jadi path
relatif `api/api.php`, `public/icons/...`, `public/cleaner_atharclean.apk`
tetap valid. Kalau ditaruh di subfolder lain, sesuaikan `VITE_API_URL` dan
path aset logo/APK.

## Struktur
- `src/App.tsx` — shell, login Email+Password, sidebar collapse+tooltip, bottom nav, tema, bahasa
- `src/dashboard.tsx` — stats, Weekly/Monthly/Annually/custom date, semua chart + drill-down modal
- `src/views.tsx` — Invoice, Customer, Cleaner, Pricelist, Akun/UACL, Log, Notifikasi, Setting
- `src/invoice.tsx` — tabel/detail invoice, PDF, tandai lunas, hapus
- `src/ui.tsx` — icon SVG, burger menu, select searchable, modal stack, toast
- `src/lib.ts` — API + cache TTL, format Rp/tanggal/WA, Camel Case, menu/permission
- `src/styles.css` — CSS vanilla diekstrak apa adanya + tambahan kecil React
- `src/i18n.json` — kamus EN vanilla (415 entri)
