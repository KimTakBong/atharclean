# Rules Landing Page — Gaya Alfan

Base knowledge untuk semua agent Alfan. Setiap kali Alfan minta dibuatkan homepage / landing page bisnis jasa seperti AtharClean, ikuti semua aturan di file ini tanpa perlu ditanya ulang. Contoh referensi yang sudah jadi: AtharClean (repo KimTakBong/atharclean, index.html + layanan.html).

Terakhir diperbarui: 2026-12-12.

## 1. Prinsip umum

- Bahasa copy: Bahasa Indonesia natural, bukan kaku ala Google Translate.
- Desain bersih, dominan putih, satu warna aksen utama dari brand bisnisnya (ambil dari logo/foto aslinya, mis. AtharClean biru seragam #1565c0, dark #0d3f7d, soft #eaf3fd). Warna kedua hanya aksen kecil (mis. oranye #f57c00), jangan ramai.
- Font: Poppins untuk heading/tombol, Open Sans untuk body.
- Jangan desain generik AI-slop. Pakai aset asli bisnisnya: logo asli, foto asli, thumbnail postingan Instagram asli, review asli.
- Logo TIDAK BOLEH digambar ulang/redraw. Pakai file asli. Kalau upscale AI mengubah detail logo, wajib flag ke Alfan secara eksplisit sebelum dipakai.
- Hero background: gambar asli bisnis, dibersihkan dari tulisan/logo bawaan gambar (edit AI boleh untuk menghapus teks), teks hero ditaruh di sisi yang tidak menutupi subjek foto. Overlay putih tipis ±20% supaya teks kebaca tapi gambar tetap dominan terlihat (80%).
- Favicon dari huruf/simbol logo asli.
- Mobile-first dalam arti semua fitur wajib jalan mulus di mobile, bukan cuma desktop yang diperkecil. Breakpoint mobile ≤860px.
- Setiap perubahan: verifikasi di output akhir (grep file hasil build / tes browser), jangan klaim beres dari niat kode. Alfan menangkap perubahan yang tidak ter-apply.
- Source code selalu dipush ke GitHub supaya Alfan yang pegang, jangan agent satu-satunya holder.

## 2. Struktur halaman utama (index)

Contoh urutan section Design 1 (alternatif lain bebas beda):
1. Header sticky: logo asli kiri, navbar, tombol CTA utama kanan.
2. Hero: background foto asli + overlay 20%, headline, subheadline, tombol "Lihat Layanan & Harga" (ke halaman layanan) + CTA WhatsApp.
3. Stats band: angka kepercayaan bisnis (mis. 20.000 rpm / 20 cm / 5+ tahun / 0 minimal order).
4. Layanan Kami: card per layanan utama (4 card).
5. SOP / Cara Kerja: background parallax + overlay 50%.
6. Galeri: carousel thumbnail Instagram asli.
7. Testimoni: carousel review Google asli bintang 5, background parallax + overlay putih 50%, box review solid putih + shadow (tidak transparan).
8. Instagram: embed resmi postingan akun bisnis, border/shadow embed dihilangkan.
9. CTA penutup.
10. Footer: copyright, area layanan, link situs + Instagram.
11. Floating buttons (lihat bagian 5).

## 3. Navbar

- Desktop: Beranda / Layanan & Harga / Galeri / Instagram / tombol CTA "Pesan Sekarang" (teks putih di atas tombol aksen).
- Halaman index TIDAK ada tombol Keranjang. Halaman layanan TIDAK ada tombol "Pesan Sekarang", yang ada Keranjang. Jangan diseragamkan.
- Mobile: logo + hamburger. Klik hamburger, menu turun ke bawah, CTA utama ada di dalam menu. Hamburger wajib jalan di semua halaman.

## 4. Parallax

- Desktop: parallax di hero, SOP, testimoni. Gambar diam, konten yang jalan.
- Mobile: TIDAK parallax. Background nempel section seperti biasa, ukuran cover normal. Parallax mobile menurut Alfan jelek, jangan diaktifkan lagi.
- Overlay SOP 50%, overlay testimoni putih 50%.

## 5. Floating buttons

- Floating WhatsApp: pill hijau kanan bawah, ikon WA + label "Chat Admin", selalu tampil di semua halaman.
- Link WA wajib format `https://wa.me/<nomor>?text=...`. JANGAN pakai web.whatsapp.com, di mobile tidak membuka aplikasi WA.
- Teks WA default: "Hallo Admin Website saya mau informasi pricelist".
- Floating "Layanan & Harga" (mobile, halaman index saja): pill biru kiri bawah, sejajar floating WA. Desktop tidak muncul.
  - Muncul hanya setelah scroll mencapai section "Layanan Kami", bukan dari awal halaman.
  - Animasinya morph: tombol hero "Lihat Layanan & Harga" seakan terbang turun dan menyusut jadi floating button. Bukan muncul tiba-tiba dari bawah.
  - Animasi halus: transform + scale (bukan animasi top/left), durasi ±0,9 detik, easing cubic-bezier(.22,1,.36,1).
  - Scroll balik ke atas: floating button terbang balik dan menyatu persis ke posisi + ukuran tombol hero, bukan hilang ke atas layar. Tombol hero asli disembunyikan selama floating tampil, muncul lagi tepat di akhir animasi balik.
  - Teks floating: "Layanan & Harga" (tanpa "Lihat").
- Floating Keranjang (mobile, halaman layanan): pill kiri bawah dengan badge jumlah, menggantikan tombol keranjang navbar yang disembunyikan di mobile. Mirror posisi floating WA.

## 6. Carousel (galeri + testimoni)

- Mesin transform-based marquee, BUKAN scrollLeft bawaan browser (bentrok sama scroll sentuh HP, bug terus).
- Endless dua arah: item diduplikasi 3x, offset modulo lebar satu set, tidak ada ujung.
- Auto-scroll pelan selalu jalan (galeri ±0,9, testimoni ±0,75 px/frame), supaya user ngeh itemnya banyak.
- Hover / sentuh / drag: auto-scroll melambat ke ±45%, TIDAK berhenti total.
- Drag mouse + jari fluid dengan momentum/glide setelah dilepas. Horizontal wheel/trackpad didukung.
- Desktop full-bleed edge-to-edge selebar layar, heading section tetap di container.
- Galeri: thumbnail asli postingan Instagram (ambil og:image tiap postingan), tanpa label/chip, tanpa border, radius ±26px, murni thumbnail.
- Klik/tap thumbnail: muncul overlay biru animasi dengan tombol "Lihat Detail" yang link ke postingan Instagram spesifik itu, BUKAN homepage profil. Klik tidak langsung buka tab baru.
- Tap harus andal: deteksi tap saat pointer dilepas, tap singkat tanpa geser = overlay, geser = drag. Hati-hati tiga jebakan yang pernah kejadian: (1) setPointerCapture menelan event klik, (2) handler klik lama dobel men-toggle overlay nyala-mati, (3) pengecekan "klik link" yang ikut memblokir klik gambar. Verifikasi klik galeri di browser sungguhan sebelum bilang beres.
- Testimoni: review Google asli bintang 5, box solid putih + shadow. Kalau mau live review: Google Places API butuh billing + kartu, SKU Enterprise+Atmosphere 1.000 call gratis/bulan lalu $25/1.000, maks 5 review, wajib quota cap + restrict domain + caching. Default pakai review statis asli.

## 7. Halaman layanan & harga (layanan.html)

- Data harga dari pricelist resmi bisnis, ditranskrip persis. Jangan mengarang harga. Item tanpa harga di pricelist tampil "Via WA".
- Card ala online shop, dikelompokkan per item: satu grid rapat kontinu, TIDAK ada section per kategori yang bikin blank space. Kategori jadi label kecil di card.
- Ada pencarian layanan (filter).
- Card: gambar contoh per item, badge kanan atas = jumlah varian ("5 varian"), judul, baris harga per tipe layanan.
- Format harga range persis: `Rp. 10-20 rb` (contoh Matras Hydrovacuum Rp. 90-190 rb). Harga tunggal tampil penuh (Rp40.000).
- SEMUA teks card satu baris, tidak boleh wrap: nowrap + ellipsis. Tinggi card seragam, tombol sejajar. Judul panjang terpotong …, nama lengkap tampil di modal.
- Tombol per card: "Order" (putih, border + teks hijau tua #146c2e) dan "+ Keranjang" (putih, border + teks biru). Bukan tombol filled.
- Klik Order / +Keranjang membuka modal pilih varian ukuran (bottom sheet di mobile): baris varian dengan tombol harga per tipe layanan.
  - Mode Order: langsung ke wa.me tab baru.
  - Mode Keranjang: masuk keranjang + toast.
- Keranjang: drawer kanan, qty +/-, total, simpan di localStorage, checkout via WA.
- Template pesan WA satu baris, tidak wrap:
  - Order: "Hallo Admin Website, saya mau order 1x Hydrovacuum — Matras Super King (200x200) (Incl 2 bantal/2 guling) (Rp190.000), mohon info jadwalnya."
  - Checkout keranjang: "Hallo Admin Website, saya mau order: 1x... (Rp...); 2x... (Rp...). Total Rp..., mohon info jadwalnya."
- Catatan kaki pricelist ikut ditampilkan (syarat/ketentuan harga dari pricelist asli).
- Tidak ada pembayaran online, tidak ada form booking. Checkout cukup WhatsApp, kecuali Alfan minta lain.

## 8. Teknis

- Sample cukup HTML statis (index.html + layanan.html), gambar boleh tertanam data URI kalau jalur push tidak bisa binary, tapi sadari berat halaman; untuk hosting beneran pakai file gambar terpisah.
- Body overflow-x hidden, tidak boleh ada scroll horizontal bocor.
- Animasi pakai transform/opacity, bukan top/left/width/height, supaya halus.
- Coding: perubahan terkecil yang lengkap, reuse yang ada, jangan tambah dependency untuk beberapa baris, jangan potong validasi/keamanan/aksesibilitas.
- UI: aksesibilitas dulu, lalu touch/interaction, performa, gaya, layout, tipografi/warna, animasi, form, navigasi, chart.
- Setelah build: grep output untuk memastikan rule yang diminta benar-benar ada, dan tes interaksi kunci (klik galeri, hamburger, floating button, modal, keranjang) di browser sebelum lapor beres.
- Lapor ke Alfan: singkat, Bahasa Indonesia informal gw/lo, sebut commit, lampirkan file hasil, sebut yang di-skip dan risikonya. Jangan panjang lebar.

## 9. Pemeliharaan rules ini

- Setiap Alfan minta fitur baru / perubahan gaya di landing page, agent WAJIB update file rules.md ini DAN halaman Notion "Rules Landing Page — Gaya Alfan" di turn yang sama, supaya base knowledge selalu terbaru untuk semua agent.
- Alternatif desain boleh beda bahasa desain (warna, tipografi, bentuk), tapi semua fitur dan perilaku di rules ini tetap wajib ada.

## 10. Switcher design alternatif

- Kalau ada lebih dari satu alternatif design, kasih floating button "🎨 Ganti Design" di tengah atas halaman index (fixed, pill gelap), selalu terlihat.
- Klik membuka modal "Pilih Design": daftar Design 1, Design 2, dst dengan deskripsi singkat bahasa desainnya, design yang sedang dibuka ditandai badge "Sedang dibuka".
- Modal bisa ditutup lewat tombol Tutup, klik area luar, atau tombol Escape. Animasi modal halus (pop + fade).
- Switcher dipasang di semua versi design supaya bisa pindah bolak-balik. Design pertama (utama) selalu disebut Design 1.
- Floating button switcher bisa di-drag n drop ke mana saja di halaman (mouse + jari), supaya kalau menutupi konten tinggal digeser. Drag tidak memicu klik/modal, klik singkat tetap membuka modal. Posisi terakhir disimpan di localStorage dan dipakai lagi saat halaman dibuka / pindah design.
- Penamaan file alternatif: Design 1 = index.html, Design 2 = index-2.html, Design 3 = index-3.html, dan seterusnya. Jangan pakai nama index-alt.
- Layout dan susunan konten TIDAK dikunci rules: tiap alternatif design wajib beda bahasa desain DAN beda layout/susunan konten (bukan cuma ganti warna), supaya owner punya pilihan nyata. Yang wajib sama hanya fitur dan perilaku (floating, carousel, modal, WA, dll). Isi copy boleh dibedakan antar design.
- Tema warna selalu putih + biru brand/seragam bisnisnya di semua alternatif design. Jangan ganti hue tema (mis. hijau) walau layoutnya beda; yang dibedakan layout, tipografi, bentuk, dan susunan konten.
- Tiap design punya halaman layanannya sendiri: Design 1 = layanan.html, Design 2 = layanan-2.html, dst. Link layanan di index tiap design menunjuk ke layanan design itu, dan switcher Ganti Design juga dipasang di halaman layanan (pindah ke layanan design lain).
- Transisi antar halaman harus halus, tidak snap: pakai View Transitions API cross-document (@view-transition navigation:auto, fade + geser halus ±0,3 detik) di semua halaman, dengan animasi masuk body sebagai fallback browser lama.
- Menu navbar halaman index wajib ada "Layanan & Harga" yang link ke halaman layanan design itu.
- Tombol floating Ganti Design adalah shared element antar halaman: view-transition-name:design-switch, jadi tombolnya meluncur halus ke posisi di halaman tujuan saat pindah design/halaman, bukan fade bareng root.
- Klik menu navbar yang lompat ke section harus smooth scroll (html scroll-behavior:smooth + scroll-margin-top setinggi header), tidak snap; hormati prefers-reduced-motion.
- Modal varian dibuka dengan animasi shared element (FLIP dari card yang diklik, ±420ms), ditutup dengan exit animation (turun + mengecil + fade ±240ms). Pilih varian + Keranjang: chip item terbang melengkung ke tombol keranjang (floating mobile / navbar desktop) lalu tombol keranjang pulse.
- Klik varian di modal Order langsung buka tab baru WhatsApp (wa.me) dengan template item + harga terpilih, dan modal otomatis tertutup dengan exit animation.
- Tombol varian Order adalah link asli <a target="_blank" href="wa.me/...">, bukan window.open, supaya tidak ke-block popup blocker / preview iframe.
- Design 3 = index-3.html + layanan-3.html: glass modern gradasi biru, nav pill melayang, hero tengah tipografi besar, kartu layanan 2 kolom ikon, timeline vertikal proses, CTA gradasi. Tetap putih-biru seragam dan semua fitur rules.
- Design 4 = index-4.html + layanan-4.html: Swiss grid tegas sudut siku, Space Grotesk + IBM Plex Mono, hero split garis, strip statistik, layanan daftar baris bernomor, band biru proses angka raksasa, CTA kotak split. Tetap putih-biru dan semua fitur rules.

## Design 5 — Retro poster (2026-12-12)
- index-5.html + layanan-5.html: poster jadul putih-biru, Archivo Black + Libre Franklin + Special Elite, latar titik halftone, garis double, foto polaroid miring + stempel rating, layanan bentuk karcis dashed.
- Konten baru (anti bosan): Mitos vs Fakta (3 kartu miring), kuis interaktif "Seberapa Kotor Kasurmu?" (3 pertanyaan, skor %, CTA WA), area layanan chips, CTA "Jangan Tunggu Gatal Dulu". Galeri = Album Lapangan, testimoni = Kata Tetangga.
- Ide konten lain yang bisa dipakai design berikutnya: before/after slider, kalkulator harga cepat, cek area by kecamatan, timeline "hari H kedatangan teknisi", garansi poster, FAQ bergaya tanya-jawab koran.
- Konten Design 5 (Mitos vs Fakta, kuis Seberapa Kotor Kasurmu, Album Lapangan, Kata Tetangga, CTA Jangan Tunggu Gatal Dulu) diterapkan juga ke Design 1-4 (2026-12-12), gaya kartu menyesuaikan tiap design.
- Template WhatsApp multi-line (2026-12-12): default/order/tanya/checkout pakai enter (baris kosong antar bagian, bullet • per item, total baris sendiri), bukan satu baris.
- Semi-form biodata di paling bawah template WA (2026-12-12): baris "Nama: " dan "Alamat: " kosong untuk diisi customer, ditaruh terakhir biar dekat scroll.
- Form biodata sebelum WhatsApp (2026-12-12): semua klik link WA (order/checkout/chat admin) membuka modal nama+alamat dulu; submit mengisi otomatis baris Nama/Alamat di template dan membuka tab WA; ada tombol lewati (semi-form kosong tetap di template); biodata tersimpan localStorage atharclean-biodata untuk prefill berikutnya.
- Tombol form biodata wajib link asli target-blank (bukan window.open — ke-block di preview Alfan, 2026-12-12); href diperbarui live saat nama/alamat diketik.
- SEO+GEO fondasi (2026-12-13, index.html dulu): title keyword+area, meta description, canonical atharclean.id, OG/Twitter, schema LocalBusiness+WebSite+FAQPage (FAQ harus tampil visible), llms.txt, robots.txt, sitemap.xml. Design alternatif jangan diindeks semua saat live.
- Analytics placeholder (2026-12-13, index dulu): GA4 + Meta Pixel config kosong = tidak aktif; event whatsapp_click, whatsapp_submit (form/lewati), view_layanan. ID dari owner.
- SEO halaman layanan (2026-12-13, layanan.html Design 1): title/meta harga mulai nyata, canonical, OG/Twitter, schema WebPage + BreadcrumbList + ItemList layanan utama, nyambung ke entitas bisnis index.
- Kompresi gambar tertanam (2026-12-13, index dulu): WebP + resize + lazy-load di bawah fold (index 1.142 KB → 619 KB sebelum thumbnail artikel). Gambar biner tidak bisa push lewat connector GitHub, jadi tertanam dulu; pas go-live pisah jadi file img/*.webp biar cache browser jalan. Rollout ke layanan/design lain tunggu approval Alfan.
- Artikel statis SEO/GEO (2026-12-13): tanpa fullstack/CMS. Section artikel di index = carousel card bergambar (mesin sama galeri/review: auto-scroll endless, hover/touch melambat, drag tidak ikut ngeklik), background parallax desktop saja dengan overlay 50%, thumbnail generate sesuai judul artikel (bukan foto galeri), button "Baca Artikel" pill biru TANPA panah rata nempel bawah card (flex column, margin-top:auto), button "Lihat Semua Artikel" di tengah, TANPA panah, gradasi biru teks putih tebal + shadow biru (eye catching, bukan pill putih). Halaman daftar artikel.html (navbar sama index, hero gradasi biru, grid card) + artikel satu file per judul di artikel/*.html, schema Article + Breadcrumb, canonical, OG, CTA WhatsApp + floating Chat Admin (modal biodata "Satu langkah lagi" terpasang di artikel.html + 6 artikel/*.html, 2026-12-13). Artikel baru wajib masuk sitemap.xml + llms.txt. Isi faktual dari data bisnis sendiri (harga, area, cara kerja), bukan artikel generik massal; 4–6 artikel pilar cukup.
- Go-live AtharClean (2026-12-13): fondasi SEO/GEO + artikel masih di repo, domain atharclean.id masih WordPress lama owner. Live butuh owner pilih 1 design final + akses hosting/domain; design alternatif wajib noindex sebelum live. Checklist di go-live-checklist.md.
- Detail artikel (2026-12-13): navbar sama persis index (link ../), hero image 16:9 thumbnail generate sesuai judul, judul + meta, isi card putih, box CTA gradasi, footer sama. Dilarang href/teks link polos ("href kosongan") di mana pun: semua aksi jadi button pill (Baca Artikel, Lihat semua artikel, ← Semua artikel).
- Menu navbar SELALU sama di semua halaman (index, layanan, artikel, detail): Beranda, Layanan & Harga, Galery, Instagram, Artikel, FAQ, Pesan Sekarang (urutan konten). Layanan tanpa Pesan Sekarang, gantinya tombol Keranjang. Anchor sehalaman: scroll halus tanpa refresh, URL tanpa hash; Beranda scroll ke atas, klik logo baru refresh.
- Navbar kapsul Design 1 (2026-12-14): pill glass melayang ±14px dari atas, sama di index/layanan/artikel/detail. Belakang kapsul TIDAK boleh ada band putih / blur putih (layanan + artikel dibersihkan 2026-12-14); background halaman naik sampai atas di belakang pill. Anchor dari halaman lain (index.html#galeri dll) mendarat di section lalu hash dibersihkan dari URL via history.replaceState.

- Client fix pilih Design 1 (2026-12-14): design alternatif 2-5 dihapus, tombol Ganti Design dihapus. Satu design final saja.
- Menu Artikel navbar (2026-12-14): di index klik Artikel scroll ke section artikel; di luar index (layanan, artikel, detail artikel) klik Artikel redirect ke halaman semua artikel (artikel.html).
- Judul section galeri = "Galery" (2026-12-14, bukan "Album Lapangan" lagi), sama dengan label menu navbar.
- Transisi antar halaman WAJIB fluid di SEMUA halaman (index, layanan, artikel, detail artikel): View Transitions cross-document fade+geser 0,28-0,34 detik, tidak boleh snap. Halaman baru wajib dipasang CSS yang sama.
- Menu aktif navbar (2026-12-14): scrollspy di index mengikuti posisi scroll (Beranda/Layanan/Galery/Instagram/Artikel/FAQ); halaman lain menu aktif sesuai halamannya (layanan = Layanan & Harga, artikel/detail = Artikel). Penanda aktif = pill biru muda (aria-current), semua menu padding sama supaya layout tidak geser, perpindahan pill fade 0,4 detik (fluid, tidak snap).
- Halaman error (2026-12-14): 404.html + 403.html + 500.html wajib ada, tema putih-biru brand, logo, tombol Beranda + Layanan & Harga + Chat Admin (link asli target-blank), noindex, path aset absolut (/img/...) supaya tetap tampil di URL dalam. Animasi: partikel debu biru besar & jelas kesedot ke logo, logo melayang, angka error shine, elemen masuk stagger, tombol WA pulse; hormati prefers-reduced-motion. Di cPanel/Apache/LiteSpeed pasang ErrorDocument 404/403/500 di .htaccess; status HTTP harus beneran 404, bukan 200 palsu.
- Clean URL live (2026-12-14): link internal, canonical, sitemap, llms.txt tanpa .html (/layanan, /artikel, /artikel/slug). Config cleanUrls Vercel + .htaccess LiteSpeed/Apache wajib ikut deploy.
- Prerender antar halaman (2026-12-14): speculation-rules prerender moderate + prefetch fallback, halaman Layanan eager-prerender karena link selalu kelihatan. Folder img/ cache 1 tahun immutable; gambar yang diganti wajib cache-bust ?v=2 dst, kalau tidak browser tetap tampilkan versi lama.
- Section Tim Kami (2026-12-14): poster profil cleaner asli dari owner (Our Commitment, ejaan dibetulkan), carousel mesin sama Galery/review (auto-scroll endless, hover melambat, drag), klik poster muncul overlay Lihat Detail, klik lagi buka modal poster besar (tutup ✕ / klik luar / Esc). Poster di-crop strip putih kosong bawahnya. TANPA caption nama/pengalaman di bawah poster, sudah ada di gambar. Modal wajib z-index di atas navbar kapsul (navbar 900, modal 1000) supaya tidak kepotong.
- Favicon (2026-12-14): logo asli owner versi HD transparan, tulisan hitam jadi putih, ditaruh di kotak biru tua rounded 512x512 (img/favicon.png) supaya tidak hilang di tab terang. Logo tidak boleh digambar ulang.
- Gambar baru (2026-12-14): repo GitHub sudah punya folder img/ dan Vercel auto-deploy dari repo. Teks push lewat connector, gambar biner baru upload lewat web GitHub pakai akun Alfan. Zip manual pensiun.

## Koreksi + tambahan 2026-12-14 s/d 2026-12-15 (mengalahkan entri lama yang bertentangan)

- Design final BELUM fix: client minta check ulang (2026-12-14). Design 2-5 + floating Ganti Design dipulihkan (noindex), Design 1 tetap utama. Entri lama "client fix Design 1, design alternatif dihapus" sudah tidak berlaku. Switcher wajib menandai design yang sedang dibuka, termasuk di clean URL tanpa .html.
- Aturan push AtharClean (Alfan, 2026-12-14): jangan langsung push. Kasih lihat dulu ke Alfan di chat, push hanya setelah dia bilang bener.
- Logo navbar hybrid: huruf A dari logo lingkaran asli owner (PNG transparan), teks "tharclean" + sparkles dari logo horizontal sebelumnya. Logo lingkaran utuh BUKAN buat navbar. Ukuran terkunci 169x32 px di semua halaman, tidak boleh menyusut kena flex. File: img/logo-navbar.png?v=5.
- Footer sama persis di semua halaman (index/layanan/artikel/detail/kota): bg putih, border atas biru muda, isi copyright CV Atharklin Indonesia, tagline, area layanan, atharclean.id, @atharclean.id, WhatsApp +62 853-5124-2936. Halaman error tanpa footer.
- Header layanan sama kayak artikel: gradasi biru, teks putih, rata kiri. Search layanan auto-focus desktop saja, mobile tidak (jangan buka keyboard). Card layanan 1 tombol biru "Lihat detail"; modal varian berisi +Keranjang dan Order langsung per opsi layanan. Tanpa toast "masuk keranjang".
- Keranjang: drawer membesar dari tombol Keranjang navbar dan mengecil balik ke tombol itu saat ditutup (WAAPI element.animate, bukan transisi transform inline). Tutup via tombol × dan klik luar. Drawer full kotak, tanpa sudut rounded (2026-12-15).
- Halaman error TANPA logo (keputusan akhir Alfan 2026-12-14, mengalahkan entri lama). Partikel debu kesedot ke tengah-atas viewport, bukan ke logo.
- Floating Chat Admin di artikel + detail artikel sama persis gaya index (pill hijau, logo WA, Poppins 600), bukan gaya lama yang lebih kecil.
- SOP index (2026-12-16, wording final dari Alfan, 3 langkah): 1) "Chat & pilih jadwal" — Ceritakan kebutuhanmu lewat WhatsApp, admin bantu pilihkan layanan dan jadwal yang cocok. 2) "Tim datang proses pengerjaan" — Teknisi memvakum berulang kali sampai air di tabung mendekati jernih — bukti debunya benar-benar keluar. 3) "Cek hasil, baru bayar" — Kamu lihat sendiri hasilnya. Puas, baru bayar. Tanpa biaya transport, tanpa minimum order. Design: kolom kiri tetap Design 1, kolom kanan ada garis timeline + titik kayak Design 3.
- Kapsul navbar (2026-12-16): tinggi terkunci 56px seragam di semua halaman (index/layanan/artikel/kota/detail artikel), fill putih pekat 94% supaya warna tidak beda antar halaman gara-gara background tembus.
- Nama layanan: Antibacterial Spray (bukan Baby Spray lagi, di semua tempat termasuk llms.txt dan artikel). Istilah "matras" diganti "kasur" di layanan.
- FAQ wajib sinkron visible + schema, termasuk "Apa itu Ultimate Wash?" dan "Perbedaan Hydrovacuum dan Ultimate Wash".
- Area layanan resmi: Jakarta, Bogor, Depok, Tangerang, Bekasi, Surabaya. Sinkron di FAQ, footer, schema, meta, llms.txt.
- Foto card Layanan Kami pakai foto asli dari owner/Alfan, full-bleed atas card, rasio 4:3 object-fit cover posisi atas, jangan kepotong kotak.
- Galery = thumbnail story highlight Instagram (35 item), klik thumbnail membuka story itu di Instagram. Thumbnail tidak boleh blank/hitam; frame video diambil dari videonya kalau thumbnail kosong.
- SEO/GEO: og:image pakai file sendiri (img/hydrovakum2.webp), bukan file WordPress lama. Alt gambar tidak boleh kosong, termasuk gambar modal Tim Kami.
- Halaman per kota (2026-12-15): 6 halaman vakum-tungau-{jakarta,bogor,depok,tangerang,bekasi,surabaya} di folder kota/, URL tetap /vakum-tungau-<kota> lewat rewrite (vercel.json + .htaccess). Tanpa menu navbar baru; pintu masuknya section "Area Layanan" di homepage + footer + sitemap + llms.txt. Card kota pakai foto landmark ikonik tiap kota (Jakarta Monas, Bogor Tugu Kujang, Depok Masjid Kubah Mas, Tangerang BSD, Bekasi Summarecon, Surabaya Patung Suro-Boyo), grid 3-3 desktop, 2 kolom mobile. Bukan ikon garis.
- Hero mobile index: background-position 60%, overlay putih 50% khusus mobile supaya tulisan kebaca. Desktop tetap overlay 20%.
- Struktur repo (2026-12-15): README.md di root menjelaskan struktur. Halaman kota di kota/, artikel di artikel/, index/layanan/design alternatif/error di root. Folder repo boleh rapi, URL publik tidak berubah.
- Navbar disederhanakan (2026-12-16, keputusan Alfan, mengalahkan menu lama Beranda/Layanan & Harga/Galery/Instagram/Artikel/FAQ): semua halaman Design 1 menu-nya Beranda, Harga, FAQ saja. Index/artikel/detail/kota tombol Pesan Sekarang, halaman Harga (layanan.html, URL tetap /layanan) tombol Keranjang. Konten/section index TIDAK berubah, tidak semua section jadi menu navbar. Alasan Alfan: lebih fokus, lebih bagus buat SEO/GEO.
- Halaman detail 4 layanan utama (2026-12-16): /hydrovakum, /ultimate-wash, /antibacterial-spray, /uv-c-ozone (file root hydrovakum.html dst, clean URL generik). Isi: hero foto asli layanan, deskripsi, cocok untuk apa, cara kerja 4 langkah, harga mulai (angka hanya yang faktual dari pricelist; Antibacterial/UV-C arahkan cek halaman Harga, jangan karang angka), FAQ mini, CTA Chat Admin WA per-layanan + Lihat Harga, footer sama, floating Chat Admin + modal biodata, schema Service + BreadcrumbList, canonical atharclean.id/<slug>, og:image foto sendiri. Wajib masuk sitemap.xml + llms.txt. Card 4 layanan di index ada button pill biru "Lihat Detail" bottom-aligned ke detail masing-masing.
- Panel menu mobile (2026-12-16): panel dropdown burger seragam semua halaman — baris full kiri-kanan, teks rata kiri (bukan kapsul ngikutin panjang teks rata tengah kayak index lama), tinggi baris seragam, ada jarak antar kapsul menu (6px, jangan mepet), tombol Pesan Sekarang di panel full width teks tengah (halaman Harga tanpa tombol itu, ada Keranjang).
- Animasi expand utama (2026-12-16, keputusan Alfan): semua redirect internal pakai View Transition 0,45 detik cubic-bezier(.22,1,.36,1), hormati prefers-reduced-motion. Card/foto sumber membesar ke foto tujuan: card layanan index ke foto detail layanan, card kota ke foto kota, card artikel carousel index + list artikel ke hero detail artikel (nama view-transition unik per slug, foto list = foto hero). Carousel yang di-clone untuk marquee TIDAK boleh menduplikat view-transition-name (clone di-strip, nama dipasang ke card yang diklik) — nama dobel bikin browser membatalkan transisi. Halaman tanpa pasangan foto tetap transisi root yang sama.
- Tap highlight mobile (2026-12-18, perintah Alfan "semua halaman gw mau gitu"): semua halaman live wajib `*{-webkit-tap-highlight-color:transparent}` sebelum `</head>`, supaya highlight biru default pas elemen di-tap hilang di Chrome Android + Safari iOS. Halaman baru wajib dipasang juga. Jangan sekalian hapus outline focus keyboard (aksesibilitas).

## Tambahan 2026-12-21 (mengalahkan entri footer lama)
- Footer baru (2026-12-21, perintah Alfan "footernya harus konsisten di semua halaman, cakepin lagi"): biru tua gradient #0a2f5e → #1565c0, 4 kolom desktop / 2 tablet / 1 mobile, sama persis di 56 halaman live (utama, layanan, artikel list + 36 artikel, 6 kota, 7 detail, 4 trust). Isi: logo di pill putih + tagline + deskripsi + badge rating 4,9/216; Layanan (7 + Lihat Harga); Area 6 kota + Artikel; alamat link Google Maps + jam tiap hari 07.00–23.00 WIB + Instagram + tombol WhatsApp hijau. Bottom bar: © CV Atharklin Indonesia + Tentang/Kontak/Privasi/Syarat. Halaman error tetap tanpa footer. Entri footer putih lama tidak berlaku.
- Halaman trust (2026-12-21): /tentang, /kontak, /kebijakan-privasi, /syarat-layanan. Data nyata saja, email/tahun berdiri jangan dikarang, kontak diarahkan WhatsApp. Wajib masuk sitemap.xml + llms.txt + footer. Redirect /about/ → /tentang, /contact-us/ → /kontak.
- llms.txt wajib sinkron fakta live: rating/review, area, alamat, jam, halaman baru. Rating per 2026-12-21: 4,9 dari 216 review.
