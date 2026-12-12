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
<title>Design 4 — AtharClean — Vakum Tungau Presisi</title>
<link href="https://fonts.googleapis.com/css2?family=Space+Grotesk:wght@500;700&family=IBM+Plex+Mono:wght@400;600&display=swap" rel="stylesheet">
<style>
*{{box-sizing:border-box}}html{{scroll-behavior:smooth}}body{{margin:0;font-family:'Space Grotesk',sans-serif;color:#0a1f3d;background:#fff;overflow-x:hidden}}
h1,h2,h3{{margin:0;letter-spacing:-.03em}}a{{color:inherit;text-decoration:none}}.wrap{{max-width:1240px;margin:auto;padding:0 28px}}
.mono{{font-family:'IBM Plex Mono',monospace;text-transform:uppercase;letter-spacing:.14em;font-size:12px}}
@view-transition{{navigation:auto}}::view-transition-old(root){{animation:vtOut .28s ease both}}::view-transition-new(root){{animation:vtIn .34s ease both}}
@keyframes vtOut{{to{{opacity:0;transform:translateY(8px)}}}}@keyframes vtIn{{from{{opacity:0;transform:translateY(12px)}}}}
.design-switch{{view-transition-name:design-switch}}::view-transition-group(design-switch){{animation-duration:.4s;animation-timing-function:cubic-bezier(.22,1,.36,1)}}
.design-modal .badge{{position:static!important;transform:none!important}}
header{{position:sticky;top:0;z-index:900;background:#fff;border-bottom:1px solid #0a1f3d}}
.nav{{display:flex;align-items:center;gap:34px;padding:16px 28px;max-width:1240px;margin:auto}}
.logo{{height:34px}}nav{{margin-left:auto;display:flex;gap:28px;align-items:center;font-weight:700}}
nav a:hover{{color:#1565c0}}.cta-nav{{background:#1565c0;color:#fff!important;padding:12px 22px}}
#burger{{display:none;margin-left:auto;background:none;border:1px solid #0a1f3d;font-size:19px;padding:5px 13px;cursor:pointer}}
.hero{{display:grid;grid-template-columns:1.15fr .85fr;border-bottom:1px solid #0a1f3d}}
.hero-left{{padding:84px 28px 70px max(28px,calc((100vw - 1240px)/2 + 28px));border-right:1px solid #0a1f3d}}
.hero .mono{{color:#1565c0;font-weight:600}}
.hero h1{{font-size:clamp(52px,7.6vw,104px);line-height:.94;margin:24px 0}}
.hero h1 em{{font-style:normal;color:#1565c0}}
.hero p{{font-size:18px;line-height:1.7;color:#47617f;max-width:540px}}
.hero-cta{{display:flex;gap:0;margin-top:36px;flex-wrap:wrap}}
.btn{{display:inline-block;background:#1565c0;color:#fff;font-weight:700;padding:18px 32px;border:1px solid #1565c0}}
.btn.alt{{background:#fff;color:#0a1f3d;border-color:#0a1f3d}}
.hero-right{{position:relative;min-height:560px}}
.hero-right img{{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;object-position:82% center}}
.hero-tag{{position:absolute;left:0;bottom:0;background:#1565c0;color:#fff;padding:18px 24px}}
.hero-tag b{{font-size:34px;display:block;line-height:1}}
.strip{{display:grid;grid-template-columns:repeat(4,1fr);border-bottom:1px solid #0a1f3d}}
.strip div{{padding:26px 28px;border-right:1px solid #dbeafe}}.strip div:last-child{{border-right:0}}
.strip b{{font-size:38px;color:#1565c0;display:block}}.strip small{{color:#47617f;font-weight:600}}
section{{padding:88px 0;scroll-margin-top:84px}}
.sec-row{{display:grid;grid-template-columns:280px 1fr;gap:44px}}
.sec-row .mono{{color:#1565c0;font-weight:600;padding-top:14px}}
.sec-row h2{{font-size:clamp(36px,5vw,64px);line-height:1.02;margin-bottom:18px}}
.sec-row .lead{{color:#47617f;font-size:17px;line-height:1.7;max-width:620px}}
.rows{{margin-top:44px;border-top:1px solid #0a1f3d}}
.row{{display:grid;grid-template-columns:90px 1fr 1.2fr 170px;gap:24px;align-items:center;padding:28px 6px;border-bottom:1px solid #dbeafe;transition:.25s}}
.row:hover{{background:#eaf3fd;padding-left:18px}}
.row .no{{font-family:'IBM Plex Mono',monospace;color:#1565c0;font-weight:600}}
.row h3{{font-size:27px}}.row p{{color:#47617f;line-height:1.6;margin:0}}.row .price{{font-weight:700;text-align:right;color:#1565c0}}
.blueband{{background:#0d3f7d;color:#fff}}
.blueband .mono{{color:#90caf9}}.blueband .lead{{color:#cfe4fb}}
.steps{{display:grid;grid-template-columns:repeat(3,1fr);gap:0;margin-top:48px;border:1px solid rgba(255,255,255,.35)}}
.step{{padding:34px;border-right:1px solid rgba(255,255,255,.35)}}.step:last-child{{border-right:0}}
.step .big{{font-size:76px;font-weight:700;color:#42a5f5;line-height:1}}
.step h3{{font-size:24px;margin:18px 0 10px}}.step p{{color:#cfe4fb;line-height:1.7;margin:0}}
.carousel,.quotes{{overflow:hidden!important;touch-action:pan-y;cursor:grab;margin-top:44px}}.mtrack{{display:flex;gap:14px;width:max-content}}
.slide{{position:relative;flex:0 0 min(280px,76vw);overflow:hidden;user-select:none}}
.slide img{{width:100%;aspect-ratio:4/5;object-fit:cover;display:block;pointer-events:none;filter:saturate(.92)}}
.slide-overlay{{position:absolute;inset:0;background:rgba(13,63,125,.6);display:grid;place-items:center;opacity:0;transition:.3s}}
.slide.active .slide-overlay{{opacity:1}}.slide-overlay a{{background:#fff;color:#1565c0;font-weight:700;padding:12px 24px}}
.quote{{flex:0 0 min(370px,84vw);border:1px solid #0a1f3d;padding:30px;background:#fff}}
.quote .stars{{color:#1565c0;letter-spacing:4px}}.quote p{{line-height:1.7;color:#33475f;font-size:17px}}
.faq{{margin-top:40px;border-top:1px solid #0a1f3d}}
details{{border-bottom:1px solid #dbeafe;padding:22px 6px}}summary{{font-weight:700;font-size:19px;cursor:pointer}}
details p{{color:#47617f;line-height:1.7}}
.cta{{display:grid;grid-template-columns:1.3fr .7fr;border:1px solid #0a1f3d}}
.cta div{{padding:56px}}.cta h2{{font-size:clamp(36px,5vw,62px);line-height:1.02}}
.cta .side{{background:#1565c0;color:#fff;display:flex;flex-direction:column;justify-content:center;gap:18px}}
.cta .side .btn{{background:#fff;color:#1565c0;border-color:#fff;text-align:center}}
footer{{border-top:1px solid #0a1f3d;padding:36px 0 110px}}
.foot{{display:flex;justify-content:space-between;gap:24px;flex-wrap:wrap;color:#47617f}}
.wa-float{{position:fixed;right:18px;bottom:18px;z-index:950;background:#25d366;color:#fff;font-weight:700;padding:15px 24px;box-shadow:6px 6px 0 #0a1f3d}}
.layanan-float{{display:none}}
@media(max-width:860px){{nav{{display:none;position:absolute;top:67px;left:0;right:0;background:#fff;border-bottom:1px solid #0a1f3d;padding:22px 28px;flex-direction:column;align-items:stretch}}nav.open{{display:flex}}#burger{{display:block}}
.hero{{grid-template-columns:1fr}}.hero-left{{border-right:0;padding:56px 28px 44px}}.hero-right{{min-height:380px}}
.strip{{grid-template-columns:repeat(2,1fr)}}.sec-row{{grid-template-columns:1fr;gap:8px}}
.row{{grid-template-columns:56px 1fr;row-gap:8px}}.row p{{grid-column:2}}.row .price{{grid-column:2;text-align:left}}
.steps{{grid-template-columns:1fr}}.step{{border-right:0;border-bottom:1px solid rgba(255,255,255,.35)}}
.cta{{grid-template-columns:1fr}}.cta div{{padding:38px 28px}}
.layanan-float.show{{display:block;position:fixed;left:18px;bottom:18px;z-index:950;background:#1565c0;color:#fff;font-weight:700;padding:15px 22px;box-shadow:6px 6px 0 #0a1f3d}}}}
</style></head><body>
<header><div class="nav"><a href="index-4.html"><img class="logo" src="{logo}" alt="AtharClean"></a>
<button id="burger" aria-label="Menu">☰</button>
<nav id="mainNav"><a href="#layanan">Layanan</a><a href="layanan-4.html">Layanan &amp; Harga</a><a href="#galeri">Galeri</a><a href="#testimoni">Testimoni</a><a class="cta-nav" href="{wa}" target="_blank" rel="noopener">Pesan Sekarang</a></nav></div></header>
<div class="hero"><div class="hero-left">
<span class="mono">Jasa Vakum Tungau — Jakarta · Depok · Tangerang · Bekasi</span>
<h1>Debu keluar.<br><em>Tungau tamat.</em></h1>
<p>Mesin Hydrovakum 20.000 rpm menyedot kotoran dari kedalaman 20 cm di kasur, sofa, karpet, dan gorden. Diulang sampai airnya jernih. Itu standar kami, bukan janji manis.</p>
<div class="hero-cta"><a class="btn" id="heroLayananBtn" href="layanan-4.html">Lihat Layanan &amp; Harga</a><a class="btn alt" href="{wa}" target="_blank" rel="noopener">Konsultasi Gratis</a></div>
</div><div class="hero-right"><img src="{hero}" alt="Teknisi AtharClean memvakum kasur">
<div class="hero-tag"><b>4.9 ★</b><span class="mono">184 review Google</span></div></div></div>
<div class="strip"><div><b>20.000</b><small>rpm putaran mesin</small></div><div><b>20 cm</b><small>kedalaman sedot</small></div><div><b>5+ thn</b><small>pengalaman staff resmi</small></div><div><b>Rp0</b><small>transport &amp; minimum order</small></div></div>
<section id="layanan"><div class="wrap"><div class="sec-row"><span class="mono">01 — Layanan</span><div>
<h2>Empat layanan.<br>Nol kompromi.</h2><p class="lead">Semua dikerjakan staff resmi AtharClean, 100% kering, tanpa bahan kimia berbahaya. Aman buat alergi dan asma.</p>
<div class="rows">
<div class="row"><span class="no">/01</span><h3>Hydrovakum</h3><p>Sedot tungau &amp; debu dari dalam serat kasur, sofa, karpet, gorden.</p><span class="price">Mulai Rp10.000</span></div>
<div class="row"><span class="no">/02</span><h3>Ultimate Wash</h3><p>Cuci mendalam untuk noda dan bau yang sudah lama nempel.</p><span class="price">Mulai Rp20.000</span></div>
<div class="row"><span class="no">/03</span><h3>Baby Spray</h3><p>Perawatan lembut perlengkapan bayi, aman di kulit sensitif.</p><span class="price">Tanya admin</span></div>
<div class="row"><span class="no">/04</span><h3>UV-C + Ozone</h3><p>Sterilisasi bakteri dan bau ruangan tanpa residu kimia.</p><span class="price">Tanya admin</span></div>
</div></div></div></div></section>
<section class="blueband"><div class="wrap"><div class="sec-row"><span class="mono">02 — Proses</span><div>
<h2>Terukur, terlihat,<br>baru dibayar.</h2><p class="lead">Kamu bisa lihat sendiri air kotornya berubah jernih. Bukti dulu, bayar belakangan.</p>
<div class="steps">
<div class="step"><div class="big">1</div><h3>Jadwalkan</h3><p>Chat WhatsApp, pilih layanan dan waktu. Konsultasi gratis, tanpa minimum order.</p></div>
<div class="step"><div class="big">2</div><h3>Vakum berulang</h3><p>Teknisi memvakum berkali-kali sampai air di tabung mendekati jernih.</p></div>
<div class="step"><div class="big">3</div><h3>Cek &amp; bayar</h3><p>Periksa hasilnya. Puas, baru bayar. Tanpa biaya transport sepeser pun.</p></div>
</div></div></div></div></section>
<section id="galeri"><div class="wrap"><div class="sec-row"><span class="mono">03 — Galeri</span><div>
<h2>Kerja nyata,<br>bukan stok foto.</h2><p class="lead">Geser untuk lihat, ketuk foto untuk buka postingannya di Instagram @atharclean.id.</p>
</div></div></div><div class="carousel" id="carousel"><div class="mtrack">{slide_html}</div></div></section>
<section id="testimoni" style="padding-top:0"><div class="wrap"><div class="sec-row"><span class="mono">04 — Testimoni</span><div>
<h2>184 review.<br>Rata-rata 4.9.</h2></div></div></div>
<div class="quotes" id="quotes"><div class="mtrack">{quote_html}</div></div></section>
<section style="padding-top:0"><div class="wrap"><div class="sec-row"><span class="mono">05 — FAQ</span><div>
<h2>Yang sering<br>ditanyakan.</h2><div class="faq">
<details><summary>Area layanannya di mana saja?</summary><p>Jakarta, Depok, Tangerang kota, dan Bekasi kota — tanpa biaya transport.</p></details>
<details><summary>Setelah divakum kasurnya basah?</summary><p>Tidak. Hydrovakum bekerja kering, kasur langsung bisa dipakai lagi.</p></details>
<details><summary>Aman untuk alergi dan asma?</summary><p>Aman. Tanpa bahan kimia berbahaya, tungau penyebab alergi ikut tersedot.</p></details>
<details><summary>Kapan saya bayar?</summary><p>Setelah pekerjaan selesai dan hasilnya kamu periksa sendiri.</p></details>
</div></div></div></div></section>
<section style="padding-top:0"><div class="wrap"><div class="cta"><div>
<span class="mono" style="color:#1565c0;font-weight:600">Mulai hari ini</span>
<h2 style="margin-top:16px">Kasurmu menyimpan lebih banyak dari yang kamu kira.</h2></div>
<div class="side"><p style="margin:0;line-height:1.7">Konsultasi gratis. Tanpa minimum order. Bayar setelah selesai.</p>
<a class="btn" href="{wa}" target="_blank" rel="noopener">Chat Admin WhatsApp</a></div></div></div></section>
<footer><div class="wrap foot"><img class="logo" src="{logo}" alt="AtharClean">
<span>CV Atharklin Indonesia — Clean It Like You Mean It</span><span class="mono">IG @atharclean.id</span></div></footer>
<a class="wa-float" href="{wa}" target="_blank" rel="noopener">💬 Chat Admin</a>
<a class="layanan-float" href="layanan-4.html">Layanan &amp; Harga</a>
<script>document.getElementById('burger').addEventListener('click',function(){{document.getElementById('mainNav').classList.toggle('open');}});</script>
<script>{marquee}</script>
<script>{morph}</script>
{switcher}
</body></html>'''
pathlib.Path('index-4.html').write_text(html)
print('ok', len(html), 'slides', len(slides), 'quotes', len(quotes))
