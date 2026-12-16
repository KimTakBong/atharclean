# Redirect Map atharclean.id — audit 2026-12-16
Sumber URL lama: sitemap Yoast live (page 14 + post 29 = 43 URL). Semua 301 ke URL baru.

## Sama persis, tanpa redirect
- / -> /
- /artikel/ -> /artikel
- /sterilisasi-ruangan/ -> /sterilisasi-ruangan (halaman baru slug sama, jangan di-redirect ke /uv-c-ozone)
- /jasa-cuci-sofa/ -> /jasa-cuci-sofa (halaman baru slug sama)

## Halaman lama -> baru
- /about/ -> /
- /gallery-jasa-vakum/ -> /#galeri
- /contact-us/ -> /
- /vacuum-kasur/ -> /hydrovakum
- /vacuum-karpet-untuk-kenyamanan-rumah/ -> /hydrovakum
- /jasa-vakum-debu-dan-tungau/ -> /hydrovakum
- /vacuum-gorden/ -> /hydrovakum
- /jasa-cuci-kasur/ -> /ultimate-wash
- /jasa-vakum-kasur/ -> /hydrovakum
- /jasa-akum-debu-dan-tungau-di-kasur/ -> /hydrovakum
- /vacuum-tungau-dan-debu-di-depok/ -> /vakum-tungau-depok

## Artikel lama -> baru
- /jasa-cuci-sofa-jakarta/ -> /artikel/jasa-cuci-sofa-jakarta
- /jasa-vacuum-tungau-kasur/ -> /artikel/jasa-vacuum-tungau-kasur
- /jasa-vacuum-kasur-jakarta-terbaik/ -> /artikel/jasa-vacuum-kasur-jakarta-terbaik
- /bahaya-debu-dan-tungau/ -> /artikel/bahaya-debu-dan-tungau
- /jasa-vakum-kasur-terdekat/ -> /artikel/jasa-vakum-kasur-terdekat
- /jasa-vakum-kasur-busa-terbaik/ -> /artikel/jasa-vakum-kasur-busa-terbaik
- /jasa-vacuum-tungau-jakarta/ -> /artikel/jasa-vacuum-tungau-jakarta
- /blog-tungau-dan-debu-pada-kasur/ -> /artikel/blog-tungau-dan-debu-pada-kasur
- /jasa-vacuum/ -> /artikel/jasa-vacuum
- /gatal-gatal-saat-bangun-tidur/ -> /artikel/gatal-gatal-saat-bangun-tidur
- /cara-membersihkan-tungau-dan-debu-pada-soft-furniture-di-rumah/ -> /artikel/cara-membersihkan-tungau-dan-debu-pada-soft-furniture-di-rumah
- /dari-mana-datangnya-tungau-kasur/ -> /artikel/dari-mana-datangnya-tungau-kasur
- /jangan-asal-cuci-kasur-hydrovakum-lebih-direkomendasikan/ -> /artikel/jangan-asal-cuci-kasur-hydrovakum-lebih-direkomendasikan
- /tips-design-kamar-tidur-kamu-agar-lebih-nyaman/ -> /artikel/tips-design-kamar-tidur-kamu-agar-lebih-nyaman
- /kenali-ciri-alergi-debu-dan-cara-menanganinya/ -> /artikel/kenali-ciri-alergi-debu-dan-cara-menanganinya
- /penyakit-asma-hindari-tungau-dan-debu-rumah/ -> /artikel/penyakit-asma-hindari-tungau-dan-debu-rumah
- /berapa-lama-tungau-hidup-dikasur-kita/ -> /artikel/berapa-lama-tungau-hidup-dikasur-kita
- /rumah-nyaman/ -> /artikel/rumah-nyaman
- /cara-mencegah-datangnya-kutu-kasur/ -> /artikel/cara-mencegah-datangnya-kutu-kasur
- /anak-tiba-tiba-gatal-awas-bisa-jadi-gejala-alergi-tungau/ -> /artikel/anak-tiba-tiba-gatal-awas-bisa-jadi-gejala-alergi-tungau
- /jasa-vacuum-tungau-dan-debu/ -> /artikel/jasa-vacuum-tungau-dan-debu
- /jasa-vacuum-kasur-terdekat/ -> /artikel/jasa-vacuum-kasur-terdekat
- /jasa-vacuum-kasur-jakarta-terdekat/ -> /artikel/jasa-vacuum-kasur-jakarta-terdekat
- /cara-mengatasi-alergi-debu/ -> /artikel/cara-mengatasi-alergi-debu
- /harga-jasa-vacuum-kasur-untuk-bersihkan-tungau/ -> /artikel/harga-jasa-vacuum-kasur-untuk-bersihkan-tungau
- /jasa-cuci-kasur-jakarta/ -> /artikel/jasa-cuci-kasur-jakarta
- /batuk-yang-tak-kunjung-sembuh/ -> /artikel/batuk-yang-tak-kunjung-sembuh
- /cara-mencuci-kasur/ -> /artikel/cara-mencuci-kasur
- /jasa-pembersih-kasur/ -> /artikel/jasa-pembersih-kasur

## Catatan
- Update 2026-12-16 malam: 29 artikel lama sudah dimigrasi ke /artikel/<slug-lama> (total 35 artikel). 41 rule 301 sudah ditulis ke vercel.json (redirects) + .htaccess (RedirectMatch), lokal, belum push.
- Update 2026-12-16 dari GSC: /harga-jasa-vakum-tungau-kasur-dan-sofa/ -> /layanan (187 impresi/28 hari), /tag/jasa-vakum-kasur/ -> /artikel (82 impresi, posisi 10,8). Keduanya sudah masuk vercel.json + .htaccess lokal.
- Koreksi 2026-12-16: rule /sterilisasi-ruangan -> /uv-c-ozone DICABUT dari vercel.json + .htaccess. Halaman baru /sterilisasi-ruangan ada di sitemap + footer, rule lama akan membunuhnya pas go-live.
- Total rule redirect lokal sekarang 42. Belum push, nunggu Alfan bilang bener / go-live.
- Sitemap lama juga ada attachment/category/elementor-hf, itu bukan halaman ranking, abaikan.
