<?php
// Generator PDF minimal tanpa library (cPanel shared hosting aman).
class SimplePDF {
  private $objs=[]; private $content=''; private $images=[]; private $title='';
  function setTitle($t){ $this->title=(string)$t; }
  function addImage($path){ $id=count($this->images)+1; $this->images[$id]=$path; return 'Im'.$id; }
  function text($x,$y,$s,$size=11,$bold=false,$color=[0.1,0.17,0.24]){
    $s=strtr($s,['—'=>'-','–'=>'-','•'=>'-','’'=>"'",'²'=>"\xB2"]);
    $s=preg_replace('/[^\x20-\x7E\xB2]/','',$s);
    $s=str_replace(['\\','(',')'],['\\\\','\\(','\\)'],$s);
    $f=$bold?'F2':'F1';
    $this->content.=sprintf("%.3f %.3f %.3f rg BT /%s %.1f Tf %.1f %.1f Td (%s) Tj ET\n",$color[0],$color[1],$color[2],$f,$size,$x,$y,$s);
  }
  function rect($x,$y,$w,$h,$color){ $this->content.=sprintf("%.3f %.3f %.3f rg %.1f %.1f %.1f %.1f re f\n",$color[0],$color[1],$color[2],$x,$y,$w,$h); }
  function line($x1,$y1,$x2,$y2,$color=[0.85,0.9,0.96]){ $this->content.=sprintf("%.3f %.3f %.3f RG 0.7 w %.1f %.1f m %.1f %.1f l S\n",$color[0],$color[1],$color[2],$x1,$y1,$x2,$y2); }
  function image($name,$x,$y,$w,$h){ $this->content.=sprintf("q %.1f 0 0 %.1f %.1f %.1f cm /%s Do Q\n",$w,$h,$x,$y,$name); }
  // Decode PNG 8-bit RGBA tanpa GD (cPanel aman), return [w,h,rgbGz,alphaGz]
  static function decodePngRgba($path){
    $d=file_get_contents($path); $pos=8; $idat=''; $w=$h=0;
    while($pos<strlen($d)){
      $len=unpack('N',substr($d,$pos,4))[1]; $type=substr($d,$pos+4,4); $chunk=substr($d,$pos+8,$len);
      if($type==='IHDR'){ $w=unpack('N',substr($chunk,0,4))[1]; $h=unpack('N',substr($chunk,4,4))[1]; }
      elseif($type==='IDAT'){ $idat.=$chunk; }
      elseif($type==='IEND'){ break; }
      $pos+=12+$len;
    }
    $raw=gzuncompress($idat); $bpp=4; $stride=$w*$bpp; $out=''; $prev=str_repeat("\0",$stride); $p=0;
    for($y=0;$y<$h;$y++){
      $filter=ord($raw[$p++]); $line=substr($raw,$p,$stride); $p+=$stride;
      if($filter===1){ for($i=$bpp;$i<$stride;$i++) $line[$i]=chr((ord($line[$i])+ord($line[$i-$bpp]))&0xFF); }
      elseif($filter===2){ for($i=0;$i<$stride;$i++) $line[$i]=chr((ord($line[$i])+ord($prev[$i]))&0xFF); }
      elseif($filter===3){ for($i=0;$i<$stride;$i++){ $a=$i>=$bpp?ord($line[$i-$bpp]):0; $line[$i]=chr((ord($line[$i])+(($a+ord($prev[$i]))>>1))&0xFF); } }
      elseif($filter===4){ for($i=0;$i<$stride;$i++){ $a=$i>=$bpp?ord($line[$i-$bpp]):0; $b=ord($prev[$i]); $c=$i>=$bpp?ord($prev[$i-$bpp]):0; $pp=$a+$b-$c; $pa=abs($pp-$a); $pb=abs($pp-$b); $pc=abs($pp-$c); $pr=($pa<=$pb&&$pa<=$pc)?$a:(($pb<=$pc)?$b:$c); $line[$i]=chr((ord($line[$i])+$pr)&0xFF); } }
      $out.=$line; $prev=$line;
    }
    $rgb=''; $alpha='';
    for($i=0;$i<strlen($out);$i+=4){ $rgb.=$out[$i].$out[$i+1].$out[$i+2]; $alpha.=$out[$i+3]; }
    return [$w,$h,gzcompress($rgb,9),gzcompress($alpha,9)];
  }
  function textWidth($s,$size=11){
    // Lebar glyph Helvetica asli, biar teks tengah benar-benar di tengah.
    $widths=[' '=>278,'.'=>278,','=>278,'-'=>333,'|'=>260,'('=>333,')'=>333,'%'=>889,'+'=>584,'/'=>278,
      '0'=>556,'1'=>556,'2'=>556,'3'=>556,'4'=>556,'5'=>556,'6'=>556,'7'=>556,'8'=>556,'9'=>556,
      'A'=>667,'B'=>667,'C'=>722,'D'=>722,'E'=>667,'F'=>611,'G'=>778,'H'=>722,'I'=>278,'J'=>500,'K'=>667,'L'=>556,'M'=>833,'N'=>722,'O'=>778,'P'=>667,'Q'=>778,'R'=>722,'S'=>667,'T'=>611,'U'=>722,'V'=>667,'W'=>944,'X'=>667,'Y'=>667,'Z'=>611,
      'a'=>556,'b'=>556,'c'=>500,'d'=>556,'e'=>556,'f'=>278,'g'=>556,'h'=>556,'i'=>222,'j'=>222,'k'=>500,'l'=>222,'m'=>833,'n'=>556,'o'=>556,'p'=>556,'q'=>556,'r'=>333,'s'=>500,'t'=>278,'u'=>556,'v'=>500,'w'=>722,'x'=>500,'y'=>500,'z'=>500];
    $w=0; foreach(str_split($s) as $ch) $w+=($widths[$ch]??600)*$size/1000; return $w;
  }
  function textRight($xRight,$y,$s,$size=11,$bold=false,$color=[0.1,0.17,0.24]){
    $this->text($xRight-$this->textWidth($s,$size),$y,$s,$size,$bold,$color);
  }
  // Harga coret: teks abu + garis coret di tengahnya.
  function textStrike($x,$y,$s,$size=11){
    $this->text($x,$y,$s,$size,false,[0.45,0.5,0.55]);
    $this->line($x-1,$y+$size*0.32,$x+$this->textWidth($s,$size)+1,$y+$size*0.32,[0.45,0.5,0.55]);
  }
  function output(){
    $objs=[];
    $objs[1]='<< /Type /Catalog /Pages 2 0 R >>';
    $objs[2]='<< /Type /Pages /Kids [3 0 R] /Count 1 >>';
    $xobj=''; $next=6; $imgObjs=[];
    foreach($this->images as $id=>$path){
      $info=getimagesize($path);
      $xobj.="/Im$id $next 0 R ";
      if($info[2]===IMAGETYPE_PNG){
        [$w,$h,$rgb,$alpha]=self::decodePngRgba($path);
        $mask=$next+1;
        $imgObjs[$next]="<< /Type /XObject /Subtype /Image /Width $w /Height $h /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /FlateDecode /SMask $mask 0 R /Length ".strlen($rgb)." >>\nstream\n$rgb\nendstream";
        $imgObjs[$mask]="<< /Type /XObject /Subtype /Image /Width $w /Height $h /ColorSpace /DeviceGray /BitsPerComponent 8 /Filter /FlateDecode /Length ".strlen($alpha)." >>\nstream\n$alpha\nendstream";
        $next+=2;
      } else {
        $data=file_get_contents($path);
        $imgObjs[$next]="<< /Type /XObject /Subtype /Image /Width {$info[0]} /Height {$info[1]} /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ".strlen($data)." >>\nstream\n$data\nendstream";
        $next++;
      }
    }
    $objs[3]="<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R /F2 $next 0 R >> /XObject << $xobj >> >> >>";
    $objs[4]="<< /Length ".strlen($this->content)." >>\nstream\n{$this->content}endstream";
    $objs[5]='<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>';
    foreach($imgObjs as $n=>$o) $objs[$n]=$o;
    $objs[$next]='<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>';
    $info=$next+1;
    $judul=str_replace(['\\','(',')'],['\\\\','\\(','\\)'],preg_replace('/[^\x20-\x7E]/','',$this->title));
    $objs[$info]="<< /Title ($judul) /Author (AtharClean) /Creator (AtharClean Invoice) >>";
    ksort($objs);
    $pdf="%PDF-1.4\n"; $offsets=[];
    foreach($objs as $n=>$o){ $offsets[$n]=strlen($pdf); $pdf.="$n 0 obj\n$o\nendobj\n"; }
    $xref=strlen($pdf); $count=max(array_keys($objs))+1;
    $pdf.="xref\n0 $count\n0000000000 65535 f \n";
    for($i=1;$i<$count;$i++) $pdf.=sprintf("%010d 00000 n \n",$offsets[$i]);
    $pdf.="trailer\n<< /Size $count /Root 1 0 R /Info $info 0 R >>\nstartxref\n$xref\n%%EOF";
    return $pdf;
  }
}
function rupiah($n){ return 'Rp'.number_format((int)$n,0,',','.'); }
// Qty desimal gaya Indonesia: 13.2 -> "13,2 m²", 2 -> "2".
function fmt_qty($qty,$satuan=''){
  $q=(float)$qty;
  $txt=$q==floor($q)?(string)(int)$q:rtrim(rtrim(number_format($q,2,',','.'),'0'),',');
  $satuan=trim((string)$satuan);
  return $satuan!==''?$txt.' '.$satuan:$txt;
}
function fmt_wa($raw){ $d=preg_replace('/\D/','',(string)$raw);
  if(str_starts_with($d,'0')) $d='62'.substr($d,1); elseif(str_starts_with($d,'8')) $d='62'.$d;
  if(!str_starts_with($d,'62')||strlen($d)<11) return (string)$raw;
  $rest=substr($d,2); $grup=[substr($rest,0,3)];
  for($i=3;$i<strlen($rest);$i+=4) $grup[]=substr($rest,$i,4);
  return '+62-'.implode('-',$grup); }
function tgl_id($ts){ $b=['Januari','Februari','Maret','April','Mei','Juni','Juli','Agustus','September','Oktober','November','Desember'];
  return date('j',$ts).' '.$b[(int)date('n',$ts)-1].' '.date('Y',$ts); }
function invoice_filename($inv){
  $nama=preg_replace('/[^A-Za-z0-9]+/','-',(string)($inv['client_nama']??''));
  $nama=trim(preg_replace('/-+/', '-', $nama),'-');
  if($nama==='') $nama='Customer';
  if(strlen($nama)>40) $nama=rtrim(substr($nama,0,40),'-');
  return 'Invoice-AtharClean-'.$inv['nomor'].'-'.$nama.'.pdf';
}
function invoice_pdf($inv,$items,$logoPath){
  $blue=[0.082,0.396,0.753]; $dark=[0.051,0.247,0.49]; $muted=[0.24,0.35,0.46]; $soft=[0.918,0.953,0.992]; $green=[0.05,0.55,0.25];
  $p=new SimplePDF();
  $p->setTitle('Invoice AtharClean '.$inv['nomor']);
  $p->rect(0,762,595,80,$dark);
  if($logoPath && file_exists($logoPath)){ $im=$p->addImage($logoPath); $p->image($im,32,766,77,72); }
  $p->text(124,812,'AtharClean',22,true,[1,1,1]);
  $p->text(124,794,'Clean It Like You Mean It',11,false,[0.74,0.84,0.96]);
  $p->text(124,778,'WA Admin: 0853-5124-2936  |  atharclean.id',10,false,[0.74,0.84,0.96]);
  $p->text(430,812,'INVOICE',20,true,[1,1,1]);
  $p->text(430,794,$inv['nomor'],11,true,[1,1,1]);
  $p->text(430,778,date('d F Y',strtotime($inv['created_at'])),10,false,[0.74,0.84,0.96]);
  $y=724;
  $p->text(40,$y,'Ditagihkan kepada:',11,true,$muted); $y-=20;
  $p->text(40,$y,$inv['client_nama'],15,true); $y-=18;
  foreach(explode("\n",wordwrap($inv['client_alamat'],62,"\n")) as $ln){ $p->text(40,$y,$ln,11,false,$muted); $y-=15; }
  $p->text(40,$y,'WA: '.fmt_wa($inv['client_wa']),11,false,$muted);
  $p->text(380,704,'Cleaner:',11,true,$muted);
  $p->text(380,684,$inv['cleaner']?:'-',13,true);
  $p->text(380,664,'Status bayar:',11,true,$muted);
  $st=strtoupper($inv['status_bayar']);
  $p->text(380,644,$st.($inv['metode_bayar']?' ('.$inv['metode_bayar'].')':''),13,true,$st==='LUNAS'?$green:[0.85,0.45,0]);
  $y=612;
  $p->rect(40,$y-6,515,26,$blue);
  $p->text(50,$y+2,'Layanan',11,true,[1,1,1]); $p->text(360,$y+2,'Qty',11,true,[1,1,1]);
  $p->text(405,$y+2,'Harga',11,true,[1,1,1]); $p->textRight(545,$y+2,'Subtotal',11,true,[1,1,1]);
  $y-=30;
  foreach($items as $it){
    $lines=explode("\n",wordwrap($it['nama'].' ('.$it['treatment'].')',52,"\n"));
    $topY=$y;
    $p->text(50,$y,$lines[0],11);
    for($i=1;$i<count($lines);$i++){ $y-=14; $p->text(50,$y,$lines[$i],10,false,$muted); }
    $pct=(int)($it['diskon_persen']??0); $disc=(int)($it['diskon_nominal']??0);
    $p->text(363,$topY,fmt_qty($it['qty'],$it['satuan']??''),11);
    if($pct>0 && $disc>0){
      // Harga coret + harga sesudah diskon per item, subtotal item otomatis.
      $y-=14; $p->text(50,$y,'Diskon '.$pct.'% (-'.rupiah($disc).')',10,true,$green);
      $p->textStrike(405,$topY,rupiah($it['harga']),11);
      $netUnit=(float)$it['qty']>0?(int)round($it['subtotal']/(float)$it['qty']):(int)$it['subtotal'];
      $p->text(405,$topY-14,rupiah($netUnit),11,true);
    } else {
      $p->text(405,$topY,rupiah($it['harga']),11);
    }
    $p->textRight(545,$topY,rupiah($it['subtotal']),11,true);
    $y-=16; $p->line(40,$y,555,$y); $y-=18;
  }
  $y-=6;
  $discItem=(int)($inv['diskon_item_total']??0);
  if($discItem>0){ $p->text(360,$y,'Total diskon item',12,false,$muted); $p->textRight(545,$y,'-'.rupiah($discItem),12); $y-=20; }
  if((int)$inv['diskon']>0){
    $dp=(int)($inv['diskon_persen']??0);
    $p->text(360,$y,'Diskon invoice'.($dp>0?' ('.$dp.'%)':''),12,false,$muted);
    $p->textRight(545,$y,'-'.rupiah($inv['diskon']),12); $y-=20;
  }
  if($discItem>0||(int)$inv['diskon']>0) $y-=14;
  $p->rect(370,$y-8,185,32,$soft);
  $p->text(380,$y+2,'TOTAL',14,true,$dark); $p->textRight(545,$y+2,rupiah($inv['total']),14,true,$dark);
  $y-=56;
  if($inv['catatan']){ $p->text(40,$y,'Catatan: '.$inv['catatan'],11,false,$muted); $y-=20; }
  // Note pembayaran: Transfer + info rekening, maksimal H+1 kalau belum lunas.
  $payLines=[];
  if(($inv['metode_bayar']??'')==='Transfer'){
    $payLines[]=['Pembayaran via Transfer',true,$dark];
    if(!empty($inv['rekening_nomor']) && !empty($inv['rekening_nama'])){
      $payLines[]=[trim(($inv['rekening_bank']??'').' '.$inv['rekening_nomor']),true,[0.1,0.17,0.24]];
      $payLines[]=['a.n. '.$inv['rekening_nama'],false,$muted];
    } else {
      $payLines[]=['Info rekening belum diisi admin. Hubungi WA Admin 0853-5124-2936.',false,$muted];
    }
  }
  if(strtoupper($inv['status_bayar']??'')!=='LUNAS'){
    $payLines[]=['Maksimal pembayaran H+1, paling lambat '.tgl_id(strtotime($inv['created_at'].' +1 day')).'.',true,[0.85,0.45,0]];
  }
  if($payLines){
    $boxH=count($payLines)*17+16;
    $top=min($y,92+$boxH+26);
    $p->rect(40,$top-$boxH+14,515,$boxH,$soft);
    $ly=$top-4;
    foreach($payLines as $ln){ $p->text(54,$ly,$ln[0],11,$ln[1],$ln[2]); $ly-=17; }
  }
  // Footer line-center: garis kiri-kanan, teks terima kasih di tengah.
  $thanks='Terima kasih sudah mempercayakan kebersihan rumah Anda ke AtharClean.';
  $tw=$p->textWidth($thanks,11); $tx=297.5-$tw/2;
  $p->line(40,78,$tx-14,78); $p->line($tx+$tw+14,78,555,78);
  $p->text($tx,74,$thanks,11,false,$muted);
  $rating='Rating Google 4,9 dari 216 review. Tanpa biaya transport, bayar setelah selesai.';
  $p->text(297.5-$p->textWidth($rating,10)/2,58,$rating,10,false,$muted);
  return $p->output();
}
