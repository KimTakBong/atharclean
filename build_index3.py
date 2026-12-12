import re, pathlib
s = pathlib.Path('index.html').read_text()
hero = re.search(r'--hero-bg:url\("(data:[^"]+)"\)', s).group(1)
logo = re.search(r'<img src="(data:image/png[^"]+)"', s).group(1)
slides = re.findall(r'class="slide"[^>]*>.*?<img src="(data:[^"]+)".*?href="(https://www\.instagram\.com/[^"]+)"', s, re.S)
quotes = re.findall(r'class="quote">.*?<p>(.*?)</p><b>(.*?)</b>', s, re.S)
scripts = re.findall(r'<script>(.*?)</script>', s, re.S)
marquee = [x for x in scripts if 'function marquee' in x][0]
morph = [x for x in scripts if 'heroLayananBtn' in x][0]
switcher = s[s.index('<style>\n.design-switch'):s.index('</body>')]
wa = 'https://wa.me/6285351242936?text=Hallo%20Admin%20Website%20saya%20mau%20informasi%20pricelist'
slide_html = ''.join(f'<div class="slide" tabindex="0"><img src="{i}" alt="Hasil kerja AtharClean"><div class="slide-overlay"><a href="{u}" target="_blank" rel="noopener">Lihat Detail</a></div></div>' for i,u in slides)
quote_html = ''.join(f'<article class="quote"><div class="stars">★★★★★</div><p>{q}</p><b>{n}</b> <small>· Google</small></article>' for q,n in quotes)
html = f'''<!DOCTYPE html><html lang="id"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Design 3 — AtharClean — Bersih Sampai ke Dalam</title>
<link href="https://fonts.googleapis.com/css2?family=Sora:wght@500;700;800&family=Inter:wght@400;600;700&display=swap" rel="stylesheet">
<style>
*{{box-sizing:border-box}}html{{scroll-behavior:smooth}}body{{margin:0;font-family:Inter,sans-serif;color:#0b2545;background:#f4f9ff;overflow-x:hidden}}
h1,h2,h3{{font-family:Sora,sans-serif;margin:0}}a{{color:inherit;text-decoration:none}}.wrap{{max-width:1120px;margin:auto;padding:0 22px}}
@view-transition{{navigation:auto}}::view-transition-old(root){{animation:vtOut .28s ease both}}::view-transition-new(root){{animation:vtIn .34s ease both}}
@keyframes vtOut{{to{{opacity:0;transform:translateY(8px)}}}}@keyframes vtIn{{from{{opacity:0;transform:translateY(12px)}}}}
.design-switch{{view-transition-name:design-switch}}::view-transition-group(design-switch){{animation-duration:.4s;animation-timing-function:cubic-bezier(.22,1,.36,1)}}
.design-modal .badge{{position:static!important;transform:none!important}}
header{{position:fixed;top:14px;left:0;right:0;z-index:900;padding:0 16px}}
.nav{{max-width:1040px;margin:auto;display:flex;align-items:center;gap:24px;padding:10px 18px;background:rgba(255,255,255,.78);backdrop-filter:blur(16px);border:1px solid rgba(21,101,192,.18);border-radius:999px;box-shadow:0 16px 44px rgba(13,63,125,.14)}}
.logo{{height:32px}}nav{{margin-left:auto;display:flex;gap:20px;align-items:center;font-weight:600;font-size:15px}}
.cta-nav{{background:linear-gradient(135deg,#1565c0,#42a5f5);color:#fff!important;padding:11px 20px;border-radius:999px}}
#burger{{display:none;margin-left:auto;background:#eaf3fd;border:0;border-radius:999px;font-size:19px;padding:6px 14px;cursor:pointer}}
.hero{{position:relative;padding:168px 0 70px;text-align:center;background:radial-gradient(720px 420px at 18% 0%,#bbdefb,transparent 65%),radial-gradient(760px 460px at 86% 8%,#dbeafe,transparent 65%),linear-gradient(#fff,#f4f9ff)}}
.pill{{display:inline-flex;gap:8px;align-items:center;background:#fff;border:1px solid #cfe4fb;border-radius:999px;padding:8px 16px;font-weight:700;font-size:13px;color:#1565c0;box-shadow:0 8px 24px rgba(21,101,192,.12)}}
.hero h1{{font-size:clamp(44px,7.4vw,88px);line-height:1.02;letter-spacing:-.03em;margin:26px auto 18px;max-width:860px}}
.hero h1 span{{background:linear-gradient(92deg,#1565c0,#42a5f5);-webkit-background-clip:text;background-clip:text;color:transparent}}
.hero p{{font-size:18px;line-height:1.7;color:#47617f;max-width:640px;margin:0 auto}}
.hero-cta{{display:flex;gap:14px;justify-content:center;flex-wrap:wrap;margin:32px 0 44px}}
.btn{{display:inline-block;background:linear-gradient(135deg,#1565c0,#42a5f5);color:#fff;font-weight:700;padding:16px 30px;border-radius:999px;box-shadow:0 14px 34px rgba(21,101,192,.35)}}
.btn.alt{{background:#fff;color:#0b2545;box-shadow:0 10px 28px rgba(13,63,125,.14)}}
.hero-shot{{position:relative;max-width:960px;margin:auto}}
.hero-shot img{{width:100%;height:min(480px,62vw);object-fit:cover;object-position:82% center;border-radius:40px;box-shadow:0 34px 80px rgba(13,63,125,.28)}}
.glass{{position:absolute;background:rgba(255,255,255,.82);backdrop-filter:blur(14px);border:1px solid rgba(255,255,255,.9);border-radius:22px;padding:16px 20px;box-shadow:0 18px 44px rgba(13,63,125,.2);text-align:left}}
.glass b{{font-family:Sora;font-size:24px;color:#1565c0;display:block}}.glass small{{color:#47617f;font-weight:600}}
.g1{{left:-18px;top:36px}}.g2{{right:-18px;bottom:36px}}
.stats{{display:grid;grid-template-columns:repeat(4,1fr);gap:14px;margin:26px auto 0;max-width:960px}}
.stat{{background:#fff;border-radius:24px;padding:22px 12px;box-shadow:0 12px 32px rgba(13,63,125,.09)}}
.stat b{{font-family:Sora;font-size:30px;color:#1565c0;display:block}}.stat small{{color:#47617f;font-weight:600}}
section{{padding:84px 0;scroll-margin-top:96px}}.sec-head{{text-align:center;max-width:660px;margin:0 auto 42px}}
.sec-head h2{{font-size:clamp(32px,4.8vw,54px);letter-spacing:-.02em}}.sec-head p{{color:#47617f;line-height:1.7}}
.svc{{display:grid;grid-template-columns:repeat(2,1fr);gap:18px}}
.scard{{display:flex;gap:20px;background:#fff;border-radius:32px;padding:30px;box-shadow:0 16px 42px rgba(13,63,125,.1)}}
.scard .ico{{flex:0 0 62px;height:62px;border-radius:20px;background:linear-gradient(135deg,#eaf3fd,#bbdefb);display:grid;place-items:center;font-size:29px}}
.scard h3{{font-size:23px;margin-bottom:8px}}.scard p{{color:#47617f;line-height:1.65;margin:0}}.scard .price{{color:#1565c0;font-weight:800;display:block;margin-top:14px}}
.timeline{{max-width:760px;margin:auto;position:relative;padding-left:38px}}
.timeline:before{{content:"";position:absolute;left:13px;top:8px;bottom:8px;width:3px;border-radius:3px;background:linear-gradient(#1565c0,#bbdefb)}}
.tstep{{position:relative;background:#fff;border-radius:28px;padding:26px 30px;margin-bottom:18px;box-shadow:0 14px 36px rgba(13,63,125,.1)}}
.tstep:before{{content:"";position:absolute;left:-36px;top:30px;width:17px;height:17px;border-radius:50%;background:#1565c0;border:4px solid #dbeafe}}
.tstep small{{color:#1565c0;font-weight:800;letter-spacing:.08em}}.tstep h3{{font-size:22px;margin:6px 0}}.tstep p{{color:#47617f;line-height:1.65;margin:0}}
.carousel,.quotes{{overflow:hidden!important;touch-action:pan-y;cursor:grab}}.mtrack{{display:flex;gap:16px;width:max-content}}
.slide{{position:relative;flex:0 0 min(290px,76vw);border-radius:30px;overflow:hidden;user-select:none;box-shadow:0 16px 40px rgba(13,63,125,.18)}}
.slide img{{width:100%;aspect-ratio:4/5;object-fit:cover;display:block;pointer-events:none}}
.slide-overlay{{position:absolute;inset:0;background:rgba(13,63,125,.55);display:grid;place-items:center;opacity:0;transition:.3s}}
.slide.active .slide-overlay{{opacity:1}}.slide-overlay a{{background:#fff;color:#1565c0;font-weight:800;padding:12px 24px;border-radius:999px}}
.quote{{flex:0 0 min(360px,84vw);background:#fff;border-radius:30px;padding:28px;box-shadow:0 14px 36px rgba(13,63,125,.1)}}
.quote .stars{{color:#f5a623;letter-spacing:3px}}.quote p{{line-height:1.7;color:#33475f}}
.faq{{max-width:780px;margin:auto}}details{{background:#fff;border-radius:24px;padding:20px 26px;margin-bottom:12px;box-shadow:0 10px 28px rgba(13,63,125,.08)}}
summary{{font-family:Sora;font-weight:700;cursor:pointer}}details p{{color:#47617f;line-height:1.7}}
.cta{{background:linear-gradient(135deg,#0d3f7d,#1565c0 55%,#42a5f5);color:#fff;border-radius:44px;padding:64px 34px;text-align:center;box-shadow:0 30px 70px rgba(21,101,192,.35)}}
.cta h2{{font-size:clamp(32px,5vw,56px)}}.cta p{{opacity:.88;line-height:1.7}}.cta .btn{{background:#fff;color:#1565c0;box-shadow:none}}
footer{{padding:44px 0 110px;text-align:center;color:#47617f}}
.wa-float{{position:fixed;right:18px;bottom:18px;z-index:950;background:#25d366;color:#fff;font-weight:800;padding:14px 22px;border-radius:999px;box-shadow:0 16px 38px rgba(37,211,102,.45)}}
.layanan-float{{display:none}}
@media(max-width:860px){{nav{{display:none;position:absolute;top:74px;left:16px;right:16px;background:#fff;border-radius:24px;padding:20px;flex-direction:column;align-items:stretch;box-shadow:0 24px 54px rgba(13,63,125,.22)}}nav.open{{display:flex}}#burger{{display:block}}
.stats{{grid-template-columns:repeat(2,1fr)}}.svc{{grid-template-columns:1fr}}.g1{{left:10px}}.g2{{right:10px}}.hero{{padding-top:138px}}
.layanan-float.show{{display:block;position:fixed;left:18px;bottom:18px;z-index:950;background:#1565c0;color:#fff;font-weight:800;padding:14px 20px;border-radius:999px;box-shadow:0 16px 38px rgba(21,101,192,.4)}}}}
</style></head><body>
<header><div class="nav"><a href="index-3.html"><img class="logo" src="{logo}" alt="AtharClean"></a>
<button id="burger" aria-label="Menu">☰</button>
<nav id="mainNav"><a href="#layanan">Layanan</a><a href="layanan-3.html">Layanan &amp; Harga</a><a href="#galeri">Galeri</a><a href="#testimoni">Testimoni</a><a class="cta-nav" href="{wa}" target="_blank" rel="noopener">Pesan Sekarang</a></nav></div></header>
<div class="hero"><div class="wrap">
<span class="pill">⭐ 4.9 dari 184 review Google</span>
<h1>Bersihnya nggak cuma di permukaan. <span>Sampai 20 cm ke dalam.</span></h1>
<p>Hydrovakum 20.000 rpm menyedot tungau dan debu dari kasur, sofa, karpet, dan gorden — berulang sampai airnya mendekati jernih. 100% kering, tanpa bahan kimia berbahaya.</p>
<div class="hero-cta"><a class="btn" id="heroLayananBtn" href="layanan-3.html">Lihat Layanan &amp; Harga</a><a class="btn alt" href="{wa}" target="_blank" rel="noopener">Konsultasi Gratis</a></div>
<div class="hero-shot"><img src="{hero}" alt="Teknisi AtharClean memvakum kasur">
<div class="glass g1"><b>20.000 rpm</b><small>putaran Hydrovakum</small></div>
<div class="glass g2"><b>Rp0</b><small>biaya transport &amp; minimum order</small></div></div>
<div class="stats"><div class="stat"><b>20 cm</b><small>kedalaman sedot</small></div><div class="stat"><b>5+ tahun</b><small>pengalaman staff</small></div><div class="stat"><b>4 kota</b><small>Jakarta · Depok · Tangerang · Bekasi</small></div><div class="stat"><b>100%</b><small>kering setelah vakum</small></div></div>
</div></div>
<section id="layanan"><div class="wrap"><div class="sec-head"><h2>Pilih cara bersih-bersihmu</h2><p>Empat layanan, satu tujuan: rumah yang beneran bersih dan aman buat alergi maupun asma.</p></div>
<div class="svc">
<article class="scard"><div class="ico">🌀</div><div><h3>Hydrovakum</h3><p>Layanan utama kami. Tungau dan debu disedot dari dalam serat, bukan cuma di permukaan.</p><span class="price">Mulai Rp10.000</span></div></article>
<article class="scard"><div class="ico">🫧</div><div><h3>Ultimate Wash</h3><p>Cuci mendalam buat noda dan bau yang sudah nempel lama di kasur atau sofa.</p><span class="price">Mulai Rp20.000</span></div></article>
<article class="scard"><div class="ico">👶</div><div><h3>Baby Spray</h3><p>Semprotan lembut khusus perlengkapan bayi, aman buat kulit sensitif si kecil.</p><span class="price">Tanya admin</span></div></article>
<article class="scard"><div class="ico">✨</div><div><h3>UV-C + Ozone</h3><p>Sterilisasi ruangan dari bakteri dan bau tak sedap, tanpa residu kimia.</p><span class="price">Tanya admin</span></div></article>
</div></div></section>
<section><div class="wrap"><div class="sec-head"><h2>Semudah ini prosesnya</h2><p>Staff resmi AtharClean, bukan mitra. Bayar setelah selesai.</p></div>
<div class="timeline">
<div class="tstep"><small>LANGKAH 1</small><h3>Chat &amp; pilih jadwal</h3><p>Ceritakan kebutuhanmu lewat WhatsApp, admin bantu pilihkan layanan dan jadwal yang cocok.</p></div>
<div class="tstep"><small>LANGKAH 2</small><h3>Tim datang &amp; vakum berulang</h3><p>Teknisi memvakum berulang kali sampai air di tabung mendekati jernih — bukti debunya benar-benar keluar.</p></div>
<div class="tstep"><small>LANGKAH 3</small><h3>Cek hasil, baru bayar</h3><p>Kamu lihat sendiri hasilnya. Puas, baru bayar. Tanpa biaya transport, tanpa minimum order.</p></div>
</div></div></section>
<section id="galeri"><div class="sec-head"><h2>Bukti dari lapangan</h2><p>Geser, atau ketuk foto buat lihat postingannya di Instagram.</p></div>
<div class="carousel" id="carousel"><div class="mtrack">{slide_html}</div></div></section>
<section id="testimoni"><div class="sec-head"><h2>Kata mereka yang sudah coba</h2><p>Review asli pelanggan AtharClean di Google.</p></div>
<div class="quotes" id="quotes"><div class="mtrack">{quote_html}</div></div></section>
<section><div class="wrap"><div class="sec-head"><h2>Sering ditanyakan</h2></div><div class="faq">
<details><summary>Area mana saja yang dilayani?</summary><p>Jakarta, Depok, Tangerang kota, dan Bekasi kota. Tanpa biaya transport.</p></details>
<details><summary>Kasurnya basah nggak setelah divakum?</summary><p>Nggak. Hydrovakum itu kering — kasur bisa langsung dipakai lagi setelah selesai.</p></details>
<details><summary>Aman buat penderita alergi dan asma?</summary><p>Aman. Tanpa bahan kimia berbahaya, dan tungau penyebab alergi ikut tersedot keluar.</p></details>
<details><summary>Bayarnya kapan?</summary><p>Setelah pekerjaan selesai dan kamu puas dengan hasilnya.</p></details>
</div></div></section>
<section><div class="wrap"><div class="cta"><h2>Kasur bersih, tidur pun nyenyak.</h2><p>Konsultasi gratis, tanpa minimum order. Chat admin sekarang, jadwalkan kunjungan tim kami.</p><a class="btn" href="{wa}" target="_blank" rel="noopener">Chat Admin WhatsApp</a></div></div></section>
<footer><img class="logo" src="{logo}" alt="AtharClean"><p>CV Atharklin Indonesia · Jakarta, Depok, Tangerang kota, Bekasi kota<br>Instagram @atharclean.id · Clean It Like You Mean It</p></footer>
<a class="wa-float" href="{wa}" target="_blank" rel="noopener">💬 Chat Admin</a>
<a class="layanan-float" href="layanan-3.html">Layanan &amp; Harga</a>
<script>document.getElementById('burger').addEventListener('click',function(){{document.getElementById('mainNav').classList.toggle('open');}});</script>
<script>{marquee}</script>
<script>{morph}</script>
{switcher}
</body></html>'''
pathlib.Path('index-3.html').write_text(html)
print('ok', len(html), 'slides', len(slides), 'quotes', len(quotes))
