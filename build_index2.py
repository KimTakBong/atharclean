import re, pathlib, json, base64

s = pathlib.Path('index.html').read_text()
hero = re.search(r'--hero-bg:url\("(data:[^"]+)"\)', s).group(1)
logo = re.search(r'<img src="(data:image/png[^"]+)"', s).group(1)
slides = re.findall(r'class="slide"[^>]*>.*?<img src="(data:[^"]+)".*?href="(https://www\.instagram\.com/[^"]+)"', s, re.S)
quotes = re.findall(r'class="quote">.*?<p>(.*?)</p><b>(.*?)</b>', s, re.S)
# ambil script marquee + morph + switcher dari index
scripts = re.findall(r'<script>(.*?)</script>', s, re.S)
marquee = [x for x in scripts if 'function marquee' in x][0]
morph = [x for x in scripts if 'heroLayananBtn' in x][0]
switcher = s[s.index('<style>\n.design-switch'):s.index('</body>')]
wa = 'https://wa.me/6285351242936?text=Hallo%20Admin%20Website%20saya%20mau%20informasi%20pricelist'

slide_html = ''.join(
    f'<div class="slide" tabindex="0"><img src="{img}" alt="Hasil kerja AtharClean">'
    f'<div class="slide-overlay"><a href="{url}" target="_blank" rel="noopener">Lihat Detail</a></div></div>'
    for img, url in slides)
quote_html = ''.join(
    f'<article class="quote"><div class="stars">★★★★★</div><p>{q}</p><b>{n}</b> <small>· Google</small></article>'
    for q, n in quotes)

html = f'''<!DOCTYPE html>
<html lang="id"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Design 2 — AtharClean — Tidur Bersih, Napas Lega</title>
<link rel="preconnect" href="https://fonts.googleapis.com"><link href="https://fonts.googleapis.com/css2?family=Fraunces:opsz,wght@9..144,600;9..144,900&family=Plus+Jakarta+Sans:wght@400;600;800&display=swap" rel="stylesheet">
<style>
*{{box-sizing:border-box}}body{{margin:0;font-family:'Plus Jakarta Sans',sans-serif;background:#ffffff;color:#0d2b4d;overflow-x:hidden}}
h1,h2,h3{{font-family:Fraunces,serif;margin:0}}
a{{color:inherit}} .wrap{{max-width:1180px;margin:auto;padding:0 22px}}
header{{position:sticky;top:0;z-index:900;background:rgba(255,247,236,.92);backdrop-filter:blur(8px);border-bottom:2px solid #0d2b4d}}
.nav{{display:flex;align-items:center;gap:26px;padding:14px 22px;max-width:1180px;margin:auto}}
.logo{{height:36px}} nav{{margin-left:auto;display:flex;gap:22px;align-items:center;font-weight:600}}
nav a{{text-decoration:none}} .cta-nav{{background:#1565c0;color:#fff!important;padding:11px 20px;border-radius:999px;border:2px solid #0d2b4d;box-shadow:3px 3px 0 #0d2b4d}}
#burger{{display:none;margin-left:auto;background:none;border:2px solid #0d2b4d;border-radius:10px;font-size:20px;padding:4px 12px;cursor:pointer}}
.hero{{padding:56px 0 30px}} .hero-grid{{display:grid;grid-template-columns:1.05fr .95fr;gap:44px;align-items:center}}
.kicker{{display:inline-block;background:#dbeafe;border:2px solid #0d2b4d;border-radius:999px;padding:6px 14px;font-weight:800;font-size:13px;box-shadow:3px 3px 0 #0d2b4d;transform:rotate(-2deg)}}
.hero h1{{font-size:clamp(42px,6.4vw,76px);line-height:.98;font-weight:900;margin:20px 0}}
.hero h1 em{{color:#1565c0;font-style:italic}} .hero p{{font-size:18px;line-height:1.65;color:#47617f;max-width:520px}}
.hero-cta{{display:flex;gap:14px;flex-wrap:wrap;margin-top:26px}}
.btn{{display:inline-block;background:#1565c0;color:#fff;text-decoration:none;font-weight:800;padding:16px 28px;border-radius:999px;border:2px solid #0d2b4d;box-shadow:4px 4px 0 #0d2b4d}}
.btn.alt{{background:#fff;color:#0d2b4d}}
.hero-photo{{position:relative}} .hero-photo img{{width:100%;height:520px;object-fit:cover;object-position:82% center;border:3px solid #0d2b4d;border-radius:28px;box-shadow:10px 10px 0 #dbeafe}}
.badge-rot{{position:absolute;left:-26px;bottom:34px;background:#fff;border:2px solid #0d2b4d;border-radius:18px;padding:14px 18px;box-shadow:5px 5px 0 #0d2b4d;transform:rotate(-3deg);font-weight:800}}
.badge-rot b{{color:#1565c0;font-size:22px;display:block}}
.ticker{{background:#1565c0;color:#ffffff;border-block:2px solid #0d2b4d;overflow:hidden;white-space:nowrap;padding:13px 0;font-family:Fraunces,serif;font-size:20px}}
.ticker div{{display:inline-block;animation:tick 26s linear infinite}} @keyframes tick{{to{{transform:translateX(-50%)}}}}
section{{padding:72px 0;scroll-margin-top:84px}} .sec-head{{max-width:640px;margin-bottom:36px}} .sec-head h2{{font-size:clamp(32px,4.6vw,52px);line-height:1.05}}
.sec-head p{{color:#47617f;line-height:1.65}}
.bento{{display:grid;grid-template-columns:repeat(4,1fr);gap:18px}}
.bcard{{border:2px solid #0d2b4d;border-radius:24px;padding:26px;background:#fff;box-shadow:5px 5px 0 #0d2b4d}}
.bcard.big{{grid-column:span 2;background:#1565c0;color:#ffffff}} .bcard.yellow{{background:#dbeafe}} .bcard.pink{{background:#ffe8d6}}
.bcard h3{{font-size:26px;margin-bottom:10px}} .bcard p{{line-height:1.6;margin:0}} .bcard .price{{font-weight:800;margin-top:16px;display:block}}
.problem{{background:#0d2b4d;color:#ffffff;border-radius:36px;padding:56px}} .problem h2{{font-size:clamp(30px,4.4vw,48px)}}
.problem-grid{{display:grid;grid-template-columns:1fr 1fr;gap:36px;margin-top:28px}} .problem li{{margin-bottom:14px;line-height:1.6}}
.sop{{display:grid;grid-template-columns:repeat(3,1fr);gap:18px}} .step{{background:#fff;border:2px solid #0d2b4d;border-radius:24px;padding:26px}}
.step:nth-child(2){{transform:translateY(26px);background:#dbeafe}} .step .no{{font-family:Fraunces,serif;font-size:52px;font-weight:900;color:#1565c0}}
.carousel,.quotes{{overflow:hidden!important;touch-action:pan-y;cursor:grab}} .mtrack{{display:flex;gap:16px;width:max-content}}
.slide{{position:relative;flex:0 0 min(290px,76vw);border:2px solid #0d2b4d;border-radius:22px;overflow:hidden;user-select:none}}
.slide img{{width:100%;aspect-ratio:4/5;object-fit:cover;display:block;pointer-events:none}}
.slide-overlay{{position:absolute;inset:0;background:rgba(13,63,125,.78);display:grid;place-items:center;opacity:0;transform:translateY(8%);transition:.3s;pointer-events:none}}
.slide.active .slide-overlay{{opacity:1;transform:none;pointer-events:auto}}
.slide-overlay a{{background:#dbeafe;color:#0d2b4d;font-weight:800;text-decoration:none;padding:12px 26px;border-radius:999px;border:2px solid #0d2b4d}}
.quote{{flex:0 0 min(420px,86vw);background:#fff;border:2px solid #0d2b4d;border-radius:24px;padding:28px;box-shadow:5px 5px 0 #0d2b4d}}
.quote p{{font-family:Fraunces,serif;font-size:20px;line-height:1.5}} .stars{{color:#e8a100;letter-spacing:3px}}
.faq details{{background:#fff;border:2px solid #0d2b4d;border-radius:18px;padding:20px 24px;margin-bottom:14px}}
.faq summary{{font-weight:800;cursor:pointer;font-size:17px}} .faq p{{color:#47617f;line-height:1.65}}
.bigcta{{background:#dbeafe;border:3px solid #0d2b4d;border-radius:36px;padding:60px;text-align:center;box-shadow:8px 8px 0 #0d2b4d}}
.bigcta h2{{font-size:clamp(34px,5vw,58px)}} footer{{padding:34px 0;color:#47617f}}
.wa-float{{position:fixed;right:20px;bottom:20px;z-index:1100;background:#25d366;color:#fff;text-decoration:none;font-weight:800;padding:14px 22px;border-radius:999px;border:2px solid #0d2b4d;box-shadow:4px 4px 0 #0d2b4d;display:flex;gap:9px;align-items:center}}
.wa-float svg{{width:22px;height:22px;fill:#fff}}
.layanan-float{{display:none}}
@media(max-width:860px){{
 nav{{display:none;position:absolute;top:100%;left:0;right:0;background:#ffffff;flex-direction:column;padding:20px;border-bottom:2px solid #0d2b4d}}
 nav.open{{display:flex}} #burger{{display:block}}
 .hero-grid,.problem-grid{{grid-template-columns:1fr}} .hero-photo img{{height:380px}}
 .bento{{grid-template-columns:1fr 1fr}} .bcard.big{{grid-column:span 2}} .sop{{grid-template-columns:1fr}} .step:nth-child(2){{transform:none}}
 .problem,.bigcta{{padding:34px 24px}}
 .layanan-float{{display:block;position:fixed;left:20px;bottom:20px;z-index:1100;background:#1565c0;color:#fff;text-decoration:none;font-weight:800;padding:14px 20px;border-radius:999px;border:2px solid #0d2b4d;box-shadow:4px 4px 0 #0d2b4d;opacity:0;pointer-events:none;transition:opacity .3s}}
 .layanan-float.show{{opacity:1;pointer-events:auto}}
}}
</style></head><body>
<header><div class="nav"><img class="logo" src="{logo}" alt="AtharClean">
<button id="burger" aria-label="Menu" aria-expanded="false">☰</button>
<nav id="mainNav"><a href="layanan-2.html">Layanan &amp; Harga</a><a href="#cara">Cara Kerja</a><a href="#galeri">Galeri</a><a href="#testimoni">Testimoni</a><a class="cta-nav" href="{wa}" target="_blank" rel="noopener">Pesan Sekarang</a></nav></div></header>

<div class="hero"><div class="wrap hero-grid">
<div><span class="kicker">✦ Jakarta · Depok · Tangerang · Bekasi</span>
<h1>Tidur di kasur <em>bersih beneran,</em> bukan cuma kelihatan bersih.</h1>
<p>Tungau dan debu halus tinggal jauh di dalam kasur, sofa, dan karpet kamu. Hydrovakum AtharClean menyedotnya keluar sampai air di tangki mendekati jernih — tanpa bahan kimia berbahaya, tetap 100% kering.</p>
<div class="hero-cta"><a id="heroLayananBtn" class="btn" href="layanan.html">Lihat Layanan &amp; Harga</a>
<a class="btn alt" href="{wa}" target="_blank" rel="noopener">Konsultasi Gratis</a></div>
<p style="font-size:14px;margin-top:18px">✓ Tanpa ongkos transport &nbsp; ✓ Tanpa minimum order &nbsp; ✓ Bayar setelah selesai</p></div>
<div class="hero-photo"><img src="{hero}" alt="Teknisi AtharClean memvakum kasur">
<div class="badge-rot"><b>4.9 ★</b>184 review Google</div></div>
</div></div>

<div class="ticker"><div>Hydrovakum 20.000 rpm ✦ Sedot sampai ±20 cm ✦ 100% kering ✦ Aman alergi &amp; asma ✦ Staff resmi, bukan mitra ✦ Hydrovakum 20.000 rpm ✦ Sedot sampai ±20 cm ✦ 100% kering ✦ Aman alergi &amp; asma ✦ Staff resmi, bukan mitra ✦&nbsp;</div></div>

<section id="layanan"><div class="wrap">
<div class="sec-head"><h2>Pilih yang mau dibersihkan hari ini</h2><p>Semua dikerjakan di tempat kamu, berulang sampai bersihnya kelihatan di air tangki.</p></div>
<div class="bento">
<div class="bcard big"><h3>Hydrovakum</h3><p>Layanan utama kami. Separator 20.000 rpm menyedot tungau, debu, dan kotoran halus dari kasur, sofa, karpet, sampai gorden — diulang terus sampai airnya mendekati jernih.</p><span class="price">Matras mulai Rp. 90-190 rb</span></div>
<div class="bcard yellow"><h3>Ultimate Wash</h3><p>Cuci basah mendalam untuk noda dan bau membandel, sudah termasuk Hydrovakum 1x.</p><span class="price">Matras Rp. 180-380 rb</span></div>
<div class="bcard pink"><h3>Baby Spray</h3><p>Semprotan anti tungau yang aman untuk perlengkapan bayi dan anak.</p></div>
<div class="bcard"><h3>UV-C + Ozone</h3><p>Sterilisasi ruangan dari bakteri dan bau dengan sinar UV-C plus ozon.</p></div>
<div class="bcard"><h3>5+ tahun</h3><p>Pengalaman staff resmi AtharClean, bukan mitra lepas.</p></div>
<div class="bcard yellow" style="grid-column:span 2"><h3>0 rupiah</h3><p>Ongkos transport dan minimum order. Satu item pun kami datang.</p></div>
</div></div></section>

<section style="padding-top:0"><div class="wrap"><div class="problem">
<h2>Kenapa kasur yang kelihatan bersih belum tentu bersih?</h2>
<div class="problem-grid"><ul>
<li>Tungau hidup dari serpihan kulit mati dan berkembang biak di dalam kasur yang hangat dan lembap.</li>
<li>Kotoran tungau adalah pemicu umum alergi, bersin pagi, dan gatal tanpa sebab jelas.</li>
<li>Vakum rumahan hanya menyedot permukaan, tidak sampai ke kedalaman serat.</li></ul>
<ul>
<li>Hydrovakum AtharClean menjangkau sampai ±20 cm ke dalam soft furniture.</li>
<li>Air di tangki jadi bukti: kamu lihat sendiri kotoran yang keluar, divakum berulang sampai mendekati jernih.</li>
<li>Tanpa bahan kimia berbahaya, aman untuk bayi, alergi, dan asma.</li></ul></div>
</div></div></section>

<section id="cara" style="padding-top:0"><div class="wrap">
<div class="sec-head"><h2>Semudah pesan kopi</h2></div>
<div class="sop">
<div class="step"><div class="no">01</div><h3>Chat WhatsApp</h3><p>Ceritakan yang mau dibersihkan, admin bantu pilihkan layanan dan jadwalnya. Konsultasi gratis.</p></div>
<div class="step"><div class="no">02</div><h3>Kami datang &amp; kerjakan</h3><p>Staff resmi datang ke rumahmu, vakum berulang sampai air tangki mendekati jernih.</p></div>
<div class="step"><div class="no">03</div><h3>Bayar setelah selesai</h3><p>Cek hasilnya dulu, baru bayar. Tanpa ongkos transport, tanpa minimum order.</p></div>
</div></div></section>

<section id="galeri" style="padding-top:0"><div class="wrap sec-head"><h2>Bukti kerja, bukan janji</h2><p>Klik thumbnail untuk lihat postingan aslinya di Instagram.</p></div>
<div class="carousel" id="carousel">{slide_html}</div></section>

<section id="testimoni" style="padding-top:0"><div class="wrap sec-head"><h2>Kata mereka yang sudah tidur lebih nyenyak</h2></div>
<div class="quotes" id="quotes">{quote_html}</div></section>

<section class="faq" style="padding-top:0"><div class="wrap">
<div class="sec-head"><h2>Sering ditanyakan</h2></div>
<details><summary>Kasurnya basah nggak setelah divakum?</summary><p>Nggak. Hydrovakum adalah vakum kering dengan separator air di mesinnya, soft furniture kamu tetap 100% kering dan bisa langsung dipakai.</p></details>
<details><summary>Aman buat bayi dan penderita asma?</summary><p>Aman. Kami tidak memakai bahan kimia berbahaya, justru tungau dan debunya yang kami keluarkan dari kasur.</p></details>
<details><summary>Area mana saja yang dilayani?</summary><p>Jakarta, Depok, Tangerang kota, dan Bekasi kota. Tanpa ongkos transport dan tanpa minimum order.</p></details>
<details><summary>Bayarnya kapan?</summary><p>Setelah pengerjaan selesai dan kamu cek hasilnya.</p></details>
</div></section>

<section style="padding-top:0"><div class="wrap"><div class="bigcta">
<h2>Clean It Like You Mean It</h2><p style="font-size:18px">Jadwalkan Hydrovakum pertamamu hari ini.</p>
<a class="btn" href="{wa}" target="_blank" rel="noopener">Chat WhatsApp</a></div></div></section>

<footer><div class="wrap">© 2023 CV Atharklin Indonesia · Jakarta · Depok · Tangerang kota · Bekasi kota · <a href="https://www.instagram.com/atharclean.id/" target="_blank" rel="noopener">@atharclean.id</a></div></footer>

<a class="layanan-float" href="layanan.html">Layanan &amp; Harga</a>
<a class="wa-float" href="{wa}" target="_blank" rel="noopener" aria-label="Chat WhatsApp AtharClean"><svg viewBox="0 0 32 32"><path d="M16 3C9.4 3 4 8.3 4 14.9c0 2.3.7 4.6 1.9 6.5L4 29l7.8-2c1.3.7 2.7 1 4.2 1 6.6 0 12-5.3 12-11.9S22.6 3 16 3z"/></svg><span>Chat Admin</span></a>
<script>
var burger=document.getElementById('burger'),mainNav=document.getElementById('mainNav');
burger.addEventListener('click',function(){{var o=mainNav.classList.toggle('open');burger.setAttribute('aria-expanded',o);}});
</script>
<script>{marquee}</script>
<script>{morph}</script>
{switcher}
</body></html>'''
pathlib.Path('index-2.html').write_text(html)
print('ok', len(html), 'slides', len(slides), 'quotes', len(quotes))
