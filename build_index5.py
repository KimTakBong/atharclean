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
<title>Design 5 — AtharClean — Poster Bersih</title>
<link href="https://fonts.googleapis.com/css2?family=Archivo+Black&family=Libre+Franklin:wght@400;600;800&family=Special+Elite&display=swap" rel="stylesheet">
<style>
*{{box-sizing:border-box}}html{{scroll-behavior:smooth}}
body{{margin:0;font-family:'Libre Franklin',sans-serif;color:#123;background:#fdfbf4;background-image:radial-gradient(#dbeafe 1.2px,transparent 1.3px);background-size:22px 22px;overflow-x:hidden}}
h1,h2,h3{{font-family:'Archivo Black',sans-serif;margin:0;text-transform:uppercase}}a{{color:inherit;text-decoration:none}}
.wrap{{max-width:1120px;margin:auto;padding:0 22px}}
@view-transition{{navigation:auto}}::view-transition-old(root){{animation:vtOut .28s ease both}}::view-transition-new(root){{animation:vtIn .34s ease both}}
@keyframes vtOut{{to{{opacity:0;transform:translateY(8px)}}}}@keyframes vtIn{{from{{opacity:0;transform:translateY(12px)}}}}
.design-switch{{view-transition-name:design-switch}}::view-transition-group(design-switch){{animation-duration:.4s;animation-timing-function:cubic-bezier(.22,1,.36,1)}}
.design-modal .badge{{position:static!important;transform:none!important}}
header{{position:sticky;top:0;z-index:900;background:#fdfbf4;border-bottom:3px double #123}}
.nav{{display:flex;align-items:center;gap:26px;padding:14px 22px;max-width:1120px;margin:auto}}
.logo{{height:34px}}nav{{margin-left:auto;display:flex;gap:24px;align-items:center;font-weight:800;text-transform:uppercase;font-size:14px;letter-spacing:.05em}}
.cta-nav{{background:#1565c0;color:#fff!important;padding:11px 20px;border:2px solid #123;box-shadow:3px 3px 0 #123}}
#burger{{display:none;margin-left:auto;background:none;border:2px solid #123;font-size:19px;padding:4px 12px;cursor:pointer}}
.poster{{text-align:center;padding:64px 22px 54px;border-bottom:3px double #123}}
.est{{font-family:'Special Elite',monospace;letter-spacing:.18em;text-transform:uppercase;font-size:13px;color:#1565c0}}
.poster h1{{font-size:clamp(46px,8.6vw,112px);line-height:.96;margin:22px auto;color:#0d3f7d}}
.poster h1 span{{color:#1565c0}}
.rule{{display:flex;align-items:center;gap:16px;max-width:760px;margin:26px auto;font-weight:800;text-transform:uppercase;letter-spacing:.14em;font-size:13px}}
.rule:before,.rule:after{{content:"";flex:1;border-top:2px solid #123}}
.poster p{{font-size:18px;line-height:1.7;color:#3d5875;max-width:640px;margin:0 auto}}
.hero-cta{{display:flex;gap:16px;justify-content:center;flex-wrap:wrap;margin-top:32px}}
.btn{{display:inline-block;background:#1565c0;color:#fff;font-weight:800;text-transform:uppercase;letter-spacing:.06em;padding:17px 32px;border:2px solid #123;box-shadow:5px 5px 0 #123}}
.btn.alt{{background:#fff;color:#123}}
.photo-frame{{max-width:920px;margin:46px auto 0;position:relative;background:#fff;border:2px solid #123;padding:14px 14px 58px;box-shadow:10px 10px 0 #bbdefb;transform:rotate(-1.2deg)}}
.photo-frame img{{width:100%;height:min(440px,58vw);object-fit:cover;object-position:82% center;display:block;filter:sepia(.18) saturate(1.05)}}
.photo-frame figcaption{{font-family:'Special Elite',monospace;position:absolute;left:0;right:0;bottom:16px;text-align:center;font-size:15px}}
.stamp{{position:absolute;right:-16px;top:-26px;width:128px;height:128px;border:3px solid #f57c00;color:#f57c00;border-radius:50%;display:grid;place-items:center;text-align:center;font-family:'Archivo Black';font-size:15px;line-height:1.25;transform:rotate(12deg);background:rgba(253,251,244,.85);padding:12px}}
section{{padding:78px 0;scroll-margin-top:84px}}
.sec-head{{text-align:center;margin-bottom:42px}}.sec-head h2{{font-size:clamp(34px,5.4vw,60px);color:#0d3f7d}}
.sec-head p{{color:#3d5875;line-height:1.7;max-width:620px;margin:14px auto 0}}
.tickets{{display:grid;grid-template-columns:repeat(2,1fr);gap:22px}}
.ticket{{position:relative;background:#fff;border:2px dashed #1565c0;padding:30px}}
.ticket .no{{font-family:'Special Elite',monospace;color:#f57c00;font-weight:700}}
.ticket h3{{font-size:25px;margin:10px 0;color:#0d3f7d}}.ticket p{{color:#3d5875;line-height:1.65;margin:0}}
.ticket .price{{display:block;margin-top:16px;font-weight:800;color:#1565c0;text-transform:uppercase;letter-spacing:.06em}}
.myth{{display:grid;grid-template-columns:repeat(3,1fr);gap:20px}}
.mcard{{background:#0d3f7d;color:#fff;padding:30px;transform:rotate(-1deg)}}
.mcard:nth-child(2){{background:#1565c0;transform:rotate(1.2deg)}}.mcard:nth-child(3){{transform:rotate(-.6deg)}}
.mcard small{{font-family:'Special Elite',monospace;letter-spacing:.16em;color:#bbdefb}}
.mcard h3{{font-size:21px;line-height:1.3;margin:12px 0}}.mcard p{{color:#dbeafe;line-height:1.65;margin:0}}
.quiz{{background:#fff;border:3px double #123;padding:42px;max-width:820px;margin:auto;box-shadow:10px 10px 0 #bbdefb}}
.quiz h3{{font-size:28px;color:#0d3f7d;text-align:center}}
.qrow{{display:grid;grid-template-columns:1fr auto;gap:16px;align-items:center;padding:18px 0;border-bottom:1px dashed #90caf9}}
.qrow b{{line-height:1.5}}.qbtns{{display:flex;gap:8px}}
.qbtns button{{border:2px solid #123;background:#fff;font-weight:800;padding:9px 16px;cursor:pointer;font-family:inherit}}
.qbtns button.on{{background:#1565c0;color:#fff}}
.qresult{{text-align:center;margin-top:28px}}.qresult .score{{font-family:'Archivo Black';font-size:64px;color:#1565c0;line-height:1}}
.qresult p{{color:#3d5875;line-height:1.7}}
.carousel,.quotes{{overflow:hidden!important;touch-action:pan-y;cursor:grab}}.mtrack{{display:flex;gap:16px;width:max-content}}
.slide{{position:relative;flex:0 0 min(280px,76vw);background:#fff;border:2px solid #123;padding:10px 10px 34px;user-select:none}}
.slide img{{width:100%;aspect-ratio:4/5;object-fit:cover;display:block;pointer-events:none;filter:sepia(.15)}}
.slide-overlay{{position:absolute;inset:0;background:rgba(13,63,125,.6);display:grid;place-items:center;opacity:0;transition:.3s}}
.slide.active .slide-overlay{{opacity:1}}.slide-overlay a{{background:#fff;color:#1565c0;font-weight:800;padding:12px 24px;border:2px solid #123}}
.quote{{flex:0 0 min(360px,84vw);background:#fff;border:2px solid #123;padding:28px;box-shadow:6px 6px 0 #bbdefb}}
.quote .stars{{color:#f57c00;letter-spacing:3px}}.quote p{{line-height:1.7;color:#33475f}}
.areas{{display:flex;gap:12px;justify-content:center;flex-wrap:wrap}}
.areas span{{border:2px solid #123;background:#fff;font-weight:800;text-transform:uppercase;letter-spacing:.06em;padding:12px 22px;box-shadow:4px 4px 0 #123}}
.cta{{text-align:center;border:3px double #123;background:#eaf3fd;padding:60px 30px}}
.cta h2{{font-size:clamp(34px,5.6vw,62px);color:#0d3f7d}}.cta p{{color:#3d5875;line-height:1.7}}
footer{{border-top:3px double #123;padding:36px 0 110px;text-align:center;color:#3d5875}}
.wa-float{{position:fixed;right:18px;bottom:18px;z-index:950;background:#25d366;color:#fff;font-weight:800;padding:15px 24px;border:2px solid #123;box-shadow:5px 5px 0 #123}}
.layanan-float{{display:none}}
@media(max-width:860px){{nav{{display:none;position:absolute;top:65px;left:0;right:0;background:#fdfbf4;border-bottom:3px double #123;padding:22px;flex-direction:column;align-items:stretch}}nav.open{{display:flex}}#burger{{display:block}}
.tickets,.myth{{grid-template-columns:1fr}}.stamp{{width:104px;height:104px;right:2px;font-size:13px}}
.layanan-float.show{{display:block;position:fixed;left:18px;bottom:18px;z-index:950;background:#1565c0;color:#fff;font-weight:800;padding:15px 22px;border:2px solid #123;box-shadow:5px 5px 0 #123}}}}
</style></head><body>
<header><div class="nav"><a href="index-5.html"><img class="logo" src="{logo}" alt="AtharClean"></a>
<button id="burger" aria-label="Menu">☰</button>
<nav id="mainNav"><a href="#layanan">Layanan</a><a href="layanan-5.html">Layanan &amp; Harga</a><a href="#galeri">Galeri</a><a href="#testimoni">Testimoni</a><a class="cta-nav" href="{wa}" target="_blank" rel="noopener">Pesan Sekarang</a></nav></div></header>
<div class="poster">
<span class="est">★ Jasa Vakum Tungau Terpercaya ★</span>
<h1>Kasur Bersih<br><span>Tidur Pun Pulas</span></h1>
<div class="rule">Hydrovakum 20.000 RPM</div>
<p>Poster boleh jadul, mesinnya nggak. Tungau dan debu disedot dari kedalaman 20 cm, berulang sampai airnya jernih. 100% kering, tanpa kimia berbahaya, bayar setelah selesai.</p>
<div class="hero-cta"><a class="btn" id="heroLayananBtn" href="layanan-5.html">Lihat Layanan &amp; Harga</a><a class="btn alt" href="{wa}" target="_blank" rel="noopener">Konsultasi Gratis</a></div>
<figure class="photo-frame"><img src="{hero}" alt="Teknisi AtharClean memvakum kasur">
<div class="stamp">4.9 ★<br>184 Review Google</div>
<figcaption>— teknisi kami sedang bekerja, bukan foto stok —</figcaption></figure>
</div>
<section id="layanan"><div class="wrap"><div class="sec-head"><h2>Karcis Layanan</h2><p>Empat pilihan, semua dikerjakan staff resmi berpengalaman 5+ tahun. Tanpa biaya transport, tanpa minimum order.</p></div>
<div class="tickets">
<article class="ticket"><span class="no">No. 001</span><h3>Hydrovakum</h3><p>Layanan utama: sedot tungau &amp; debu dari kasur, sofa, karpet, gorden sampai ke dalam serat.</p><span class="price">Mulai Rp10.000</span></article>
<article class="ticket"><span class="no">No. 002</span><h3>Ultimate Wash</h3><p>Cuci mendalam buat noda membandel dan bau yang sudah lama tinggal.</p><span class="price">Mulai Rp20.000</span></article>
<article class="ticket"><span class="no">No. 003</span><h3>Baby Spray</h3><p>Perawatan lembut perlengkapan bayi, aman untuk kulit sensitif.</p><span class="price">Tanya Admin</span></article>
<article class="ticket"><span class="no">No. 004</span><h3>UV-C + Ozone</h3><p>Sterilisasi bakteri dan bau ruangan, tanpa residu kimia.</p><span class="price">Tanya Admin</span></article>
</div></div></section>
<section style="padding-top:0"><div class="wrap"><div class="sec-head"><h2>Mitos vs Fakta</h2><p>Yang sering salah kaprah soal kasur bersih.</p></div>
<div class="myth">
<article class="mcard"><small>MITOS</small><h3>“Kasurku kelihatan bersih, berarti bersih.”</h3><p>Fakta: tungau hidup di dalam serat, nggak kelihatan mata. Yang kelihatan cuma permukaannya.</p></article>
<article class="mcard"><small>MITOS</small><h3>“Dijemur matahari saja cukup.”</h3><p>Fakta: jemur membantu, tapi debu dan kotoran di kedalaman 20 cm tetap tinggal di dalam.</p></article>
<article class="mcard"><small>MITOS</small><h3>“Vakum bikin kasur basah.”</h3><p>Fakta: Hydrovakum bekerja kering. Selesai divakum, kasur langsung bisa dipakai tidur lagi.</p></article>
</div></div></section>
<section style="padding-top:0"><div class="wrap"><div class="sec-head"><h2>Cek Kasurmu</h2><p>Jawab jujur, kami hitungkan skor kotornya.</p></div>
<div class="quiz"><h3>Seberapa Kotor Kasurmu?</h3>
<div class="qrow"><b>Terakhir divakum mendalam kapan?</b><div class="qbtns" data-q="0"><button data-v="0">&lt; 3 bln</button><button data-v="1">3–12 bln</button><button data-v="2">&gt; 1 thn</button></div></div>
<div class="qrow"><b>Sering bersin / gatal pas bangun tidur?</b><div class="qbtns" data-q="1"><button data-v="0">Nggak</button><button data-v="1">Kadang</button><button data-v="2">Sering</button></div></div>
<div class="qrow"><b>Ada hewan peliharaan naik ke kasur/sofa?</b><div class="qbtns" data-q="2"><button data-v="0">Nggak</button><button data-v="2">Iya</button></div></div>
<div class="qresult"><div class="score" id="qScore">–</div><p id="qText">Pilih jawaban di atas, skornya muncul di sini.</p>
<a class="btn" href="{wa}" target="_blank" rel="noopener">Jadwalkan Vakum</a></div>
</div></div></section>
<section id="galeri" style="padding-top:0"><div class="sec-head"><h2>Album Lapangan</h2><p>Geser fotonya, ketuk buat lihat postingan Instagram-nya.</p></div>
<div class="carousel" id="carousel"><div class="mtrack">{slide_html}</div></div></section>
<section id="testimoni" style="padding-top:0"><div class="sec-head"><h2>Kata Tetangga</h2><p>Review asli pelanggan di Google, rating rata-rata 4.9.</p></div>
<div class="quotes" id="quotes"><div class="mtrack">{quote_html}</div></div></section>
<section style="padding-top:0"><div class="wrap"><div class="sec-head"><h2>Kami Datang Ke</h2></div>
<div class="areas"><span>Jakarta</span><span>Depok</span><span>Tangerang Kota</span><span>Bekasi Kota</span></div>
<div class="cta" style="margin-top:56px"><h2>Jangan Tunggu Gatal Dulu</h2>
<p>Konsultasi gratis, tanpa minimum order, bayar setelah selesai.<br>Chat admin sekarang, kami yang datang ke rumahmu.</p>
<a class="btn" href="{wa}" target="_blank" rel="noopener">Chat Admin WhatsApp</a></div>
</div></section>
<footer><img class="logo" src="{logo}" alt="AtharClean"><p>CV Atharklin Indonesia · Clean It Like You Mean It<br>Instagram @atharclean.id</p></footer>
<a class="wa-float" href="{wa}" target="_blank" rel="noopener">💬 Chat Admin</a>
<a class="layanan-float" href="layanan-5.html">Layanan &amp; Harga</a>
<script>document.getElementById('burger').addEventListener('click',function(){{document.getElementById('mainNav').classList.toggle('open');}});
(function(){{var ans=[null,null,null];
document.querySelectorAll('.qbtns').forEach(function(g){{g.addEventListener('click',function(e){{
 if(e.target.tagName!=='BUTTON')return;
 g.querySelectorAll('button').forEach(function(b){{b.classList.remove('on');}});
 e.target.classList.add('on');ans[+g.dataset.q]=+e.target.dataset.v;
 if(ans.indexOf(null)>-1)return;
 var total=ans[0]+ans[1]+ans[2],pct=Math.round(total/6*100);
 document.getElementById('qScore').textContent=pct+'%';
 document.getElementById('qText').textContent=pct<=33?'Masih tergolong bersih. Vakum rutin 3–6 bulan sekali biar tetap begitu.':pct<=66?'Sudah mulai kotor. Tungau betah di kondisi begini, waktunya vakum mendalam.':'Kotor berat. Ini yang bikin bersin dan gatal tiap bangun. Segera jadwalkan vakum ya.';
}});}});}})();
</script>
<script>{marquee}</script>
<script>{morph}</script>
{switcher}
</body></html>'''
pathlib.Path('index-5.html').write_text(html)
print('ok', len(html), 'slides', len(slides), 'quotes', len(quotes))
