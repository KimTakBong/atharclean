<?php
// API AtharClean Invoice. Production: MySQL via config.php. Lokal tanpa config: SQLite otomatis.
header('Content-Type: application/json; charset=utf-8');
require __DIR__.'/pdf_lib.php';

function db(){
  static $pdo=null; if($pdo) return $pdo;
  $cfg=__DIR__.'/config.php';
  if(file_exists($cfg)){
    $c=require $cfg;
    $pdo=new PDO("mysql:host={$c['host']};dbname={$c['dbname']};charset=utf8mb4",$c['user'],$c['pass'],
      [PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION,PDO::ATTR_DEFAULT_FETCH_MODE=>PDO::FETCH_ASSOC]);
  } else {
    $dir=__DIR__.'/../data'; if(!is_dir($dir)) mkdir($dir,0775,true);
    $pdo=new PDO('sqlite:'.$dir.'/app.sqlite',null,null,
      [PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION,PDO::ATTR_DEFAULT_FETCH_MODE=>PDO::FETCH_ASSOC]);
    $pdo->exec("CREATE TABLE IF NOT EXISTS clients(id INTEGER PRIMARY KEY AUTOINCREMENT,nama TEXT,alamat TEXT,wa TEXT UNIQUE,catatan TEXT,created_at TEXT DEFAULT CURRENT_TIMESTAMP);
    CREATE TABLE IF NOT EXISTS services(id INTEGER PRIMARY KEY AUTOINCREMENT,kategori TEXT,nama TEXT,treatment TEXT,harga INTEGER,aktif INTEGER DEFAULT 1);
    CREATE TABLE IF NOT EXISTS invoices(id INTEGER PRIMARY KEY AUTOINCREMENT,nomor TEXT UNIQUE,client_id INTEGER,cleaner TEXT,subtotal INTEGER,diskon INTEGER,total INTEGER,status_bayar TEXT,metode_bayar TEXT,catatan TEXT,created_at TEXT DEFAULT CURRENT_TIMESTAMP);
    CREATE TABLE IF NOT EXISTS invoice_items(id INTEGER PRIMARY KEY AUTOINCREMENT,invoice_id INTEGER,service_id INTEGER,nama TEXT,treatment TEXT,qty INTEGER,harga INTEGER,subtotal INTEGER);
    CREATE TABLE IF NOT EXISTS users(id INTEGER PRIMARY KEY AUTOINCREMENT,nama TEXT,username TEXT UNIQUE,password_hash TEXT,role TEXT);");
    if($pdo->query("SELECT COUNT(*) c FROM services")->fetch()['c']==0){
      $svc=json_decode(file_get_contents(__DIR__.'/../data/services.json'),true);
      $st=$pdo->prepare("INSERT INTO services(kategori,nama,treatment,harga) VALUES(?,?,?,?)");
      foreach($svc as $s) $st->execute([$s['kategori'],$s['nama'],$s['treatment'],$s['harga']]);
    }
  }
  return $pdo;
}
function out($d){ echo json_encode($d,JSON_UNESCAPED_UNICODE); exit; }
function base_url(){
  $https=(!empty($_SERVER['HTTPS'])&&$_SERVER['HTTPS']!=='off')||(($_SERVER['HTTP_X_FORWARDED_PROTO']??'')==='https');
  $dir=rtrim(str_replace('\\','/',dirname($_SERVER['SCRIPT_NAME'])),'/');
  return ($https?'https':'http').'://'.$_SERVER['HTTP_HOST'].$dir;
}

function is_mysql($pdo){ return $pdo->getAttribute(PDO::ATTR_DRIVER_NAME)==='mysql'; }
function migrate($pdo){
  $cols=function($t)use($pdo){
    if(is_mysql($pdo)) return array_column($pdo->query("SHOW COLUMNS FROM $t")->fetchAll(),'Field');
    return array_column($pdo->query("PRAGMA table_info($t)")->fetchAll(),'name');
  };
  $add=function($t,$c,$def)use($pdo,$cols){ if(!in_array($c,$cols($t))) $pdo->exec("ALTER TABLE $t ADD COLUMN $c $def"); };
  $vt=is_mysql($pdo)?'VARCHAR(255)':'TEXT'; $vi=is_mysql($pdo)?'INT':'INTEGER';
  $add('users','aktif',"$vi DEFAULT 1");
  $add('users','remember_token_hash',$vt);
  $add('users','remember_expires',$vt);
  $add('users','failed_attempts',"$vi DEFAULT 0");
  $add('users','locked_until',$vt);
  $add('invoices','cleaner_id',$vi);
  $add('services','aktif',"$vi DEFAULT 1");
  $add('invoices','rekening_bank',$vt);
  $add('invoices','rekening_nomor',$vt);
  $add('invoices','rekening_nama',$vt);
  // Kolom rekening pengirim lama dibiarkan ada, tidak dipakai dan tidak ditampilkan lagi.
  $add('invoices','pengirim_bank',$vt);
  $add('invoices','pengirim_nomor',$vt);
  $add('invoices','pengirim_nama',$vt);
  // Diskon persen: per item + invoice keseluruhan, snapshot persen+nominal.
  $add('invoices','diskon_persen',"$vi DEFAULT 0");
  $add('invoices','diskon_item_total',"$vi DEFAULT 0");
  $add('invoice_items','diskon_persen',"$vi DEFAULT 0");
  // Qty desimal per m² (gorden/karpet 13,2 m²) + satuan snapshot per item.
  $add('invoice_items','satuan',"VARCHAR(16) DEFAULT ''");
  if(is_mysql($pdo)){
    $t=$pdo->query("SELECT DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='invoice_items' AND COLUMN_NAME='qty'")->fetch();
    if($t && in_array(strtolower($t['DATA_TYPE']),['int','bigint','smallint','tinyint'],true))
      $pdo->exec("ALTER TABLE invoice_items MODIFY qty DECIMAL(10,2) NOT NULL DEFAULT 0");
  }
  $add('invoice_items','diskon_nominal',"$vi DEFAULT 0");
  $pdo->exec("CREATE TABLE IF NOT EXISTS app_settings(k VARCHAR(64) NOT NULL PRIMARY KEY,v TEXT)");
  // History perubahan status pembayaran: siapa, kapan, dari status apa ke apa. Bukti TF tidak disimpan.
  $pdo->exec("CREATE TABLE IF NOT EXISTS invoice_status_history(id ".(is_mysql($pdo)?'INT AUTO_INCREMENT':'INTEGER')." PRIMARY KEY".(is_mysql($pdo)?'':' AUTOINCREMENT').",invoice_id $vi NOT NULL,user_id $vi,user_nama VARCHAR(120),user_role VARCHAR(32),status_dari VARCHAR(32),status_ke VARCHAR(32),created_at ".(is_mysql($pdo)?'TIMESTAMP DEFAULT CURRENT_TIMESTAMP':'TEXT DEFAULT CURRENT_TIMESTAMP').")");
  // Kategori pricelist tabel sendiri, bisa ditambah/ubah nama/nonaktifkan admin.
  $pdo->exec("CREATE TABLE IF NOT EXISTS categories(id ".(is_mysql($pdo)?'INT AUTO_INCREMENT':'INTEGER')." PRIMARY KEY".(is_mysql($pdo)?'':' AUTOINCREMENT').",nama VARCHAR(120) NOT NULL UNIQUE,aktif $vi DEFAULT 1)");
  $insCat=is_mysql($pdo)?'INSERT IGNORE':'INSERT OR IGNORE';
  $pdo->exec("$insCat INTO categories(nama,aktif) SELECT DISTINCT kategori,1 FROM services WHERE kategori IS NOT NULL AND kategori<>''");
  $pdo->exec("CREATE TABLE IF NOT EXISTS activity_logs(id ".(is_mysql($pdo)?'INT AUTO_INCREMENT':'INTEGER')." PRIMARY KEY".(is_mysql($pdo)?'':' AUTOINCREMENT').",user_id $vi,user_nama VARCHAR(120),user_role VARCHAR(32),source VARCHAR(16) NOT NULL,action VARCHAR(64) NOT NULL,detail VARCHAR(255),created_at ".(is_mysql($pdo)?'TIMESTAMP DEFAULT CURRENT_TIMESTAMP':'TEXT DEFAULT CURRENT_TIMESTAMP').")");
  foreach(['ip'=>'VARCHAR(64)','user_agent'=>$vt,'browser'=>'VARCHAR(120)','device'=>'VARCHAR(120)','location'=>'VARCHAR(160)','lat'=>'VARCHAR(32)','lon'=>'VARCHAR(32)'] as $c=>$def) $add('activity_logs',$c,$def);
  $pdo->exec("CREATE TABLE IF NOT EXISTS ip_geo_cache(ip VARCHAR(64) NOT NULL PRIMARY KEY,location VARCHAR(160),lat VARCHAR(32),lon VARCHAR(32),checked_at $vi)");
  // Log lama pindah halaman dibersihkan: audit hanya aksi kritikal.
  try{ $pdo->exec("DELETE FROM activity_logs WHERE action IN ('me','list','chart','rekap','customers','customer_detail','cari_customer','services','services_all','categories','invoice_detail','users','permissions','pembayaran_info','logs','clients')"); }catch(Throwable $e){}
  $pdo->exec("CREATE TABLE IF NOT EXISTS request_hits(id ".(is_mysql($pdo)?'INT AUTO_INCREMENT':'INTEGER')." PRIMARY KEY".(is_mysql($pdo)?'':' AUTOINCREMENT').",ip VARCHAR(64),action VARCHAR(64),hit_at $vi)");
  $pdo->exec("CREATE TABLE IF NOT EXISTS group_permissions(role VARCHAR(32) NOT NULL,menu VARCHAR(32) NOT NULL,allowed $vi DEFAULT 0,PRIMARY KEY(role,menu))");
  $pdo->exec("CREATE TABLE IF NOT EXISTS push_tokens(id ".(is_mysql($pdo)?'INT AUTO_INCREMENT':'INTEGER')." PRIMARY KEY".(is_mysql($pdo)?'':' AUTOINCREMENT').",user_id $vi NOT NULL,token VARCHAR(255) NOT NULL UNIQUE,device VARCHAR(120),platform VARCHAR(32) DEFAULT 'android',created_at ".(is_mysql($pdo)?'TIMESTAMP DEFAULT CURRENT_TIMESTAMP':'TEXT DEFAULT CURRENT_TIMESTAMP').",updated_at ".(is_mysql($pdo)?'TIMESTAMP DEFAULT CURRENT_TIMESTAMP':'TEXT DEFAULT CURRENT_TIMESTAMP').")");
  $pdo->exec("CREATE TABLE IF NOT EXISTS push_notifications(id ".(is_mysql($pdo)?'INT AUTO_INCREMENT':'INTEGER')." PRIMARY KEY".(is_mysql($pdo)?'':' AUTOINCREMENT').",sender_id $vi,sender_nama VARCHAR(120),target_user_id $vi,target_label VARCHAR(120),title VARCHAR(120),body TEXT,sent_count $vi DEFAULT 0,fail_count $vi DEFAULT 0,status VARCHAR(32),created_at ".(is_mysql($pdo)?'TIMESTAMP DEFAULT CURRENT_TIMESTAMP':'TEXT DEFAULT CURRENT_TIMESTAMP').")");
  $ins=is_mysql($pdo)?'INSERT IGNORE':'INSERT OR IGNORE';
  // Migrasi hak lama riwayat+rekap -> report (boleh kalau salah satu boleh).
  // Dilakukan sebelum seed default supaya pilihan admin lama tidak tertimpa.
  foreach(['admin','cleaner'] as $role){
    $q=$pdo->prepare("SELECT menu,allowed FROM group_permissions WHERE role=? AND menu IN ('riwayat','rekap','report')");
    $q->execute([$role]); $rows=[]; foreach($q->fetchAll() as $r) $rows[$r['menu']]=(int)$r['allowed'];
    if(!isset($rows['report']) && (isset($rows['riwayat'])||isset($rows['rekap']))){
      $ok=(!empty($rows['riwayat'])||!empty($rows['rekap']))?1:0;
      $pdo->prepare("$ins INTO group_permissions(role,menu,allowed) VALUES(?,?,?)")->execute([$role,'report',$ok]);
    }
  }
  $st=$pdo->prepare("$ins INTO group_permissions(role,menu,allowed) VALUES(?,?,?)");
  foreach(perm_defaults() as $role=>$menus) foreach($menus as $menu=>$ok) $st->execute([$role,$menu,$ok?1:0]);
  // Pricelist Fahmi 26 Des 2026 (Daftar Harga + Bolak Balik/Antibakterial kasur).
  // Sekali jalan saja (gate app_settings): menyelaraskan harga reguler + menambah
  // treatment Antibakterial Service / Baby Spray, Reguler Bolak Balik, dan
  // Antibakterial Service Bolak Balik. Sesudah gate terpasang, editan admin
  // (termasuk item di daftar ini) tidak ditimpa lagi. Item existing di luar
  // daftar (mis. Ultimate Wash, Konfirmasi WA) tidak disentuh/dihapus.
  $gate=$pdo->prepare("SELECT v FROM app_settings WHERE k='pricelist_fahmi_20261226'");
  $gate->execute();
  if(!$gate->fetch()){
    $rows=[
      ['Kasur','Kasur — Super King (200x200) (Incl 2 bantal/2 guling)','Hydrovakum',190000],
      ['Kasur','Kasur — King (180x200) (Incl 2 bantal/2 guling)','Hydrovakum',165000],
      ['Kasur','Kasur — Queen (160x200) (Incl 2 bantal/2 guling)','Hydrovakum',140000],
      ['Kasur','Kasur — Single (120x200) (Incl 1 bantal/1 guling)','Hydrovakum',115000],
      ['Kasur','Kasur — Single (100x200) (Incl 1 bantal/1 guling)','Hydrovakum',90000],
      ['Kasur Lipat / Kasur Tipis Pelapis','Kasur Lipat / Kasur Tipis Pelapis — Super King (200x200)','Hydrovakum',165000],
      ['Kasur Lipat / Kasur Tipis Pelapis','Kasur Lipat / Kasur Tipis Pelapis — King (180x200)','Hydrovakum',140000],
      ['Kasur Lipat / Kasur Tipis Pelapis','Kasur Lipat / Kasur Tipis Pelapis — Queen (160x200)','Hydrovakum',115000],
      ['Kasur Lipat / Kasur Tipis Pelapis','Kasur Lipat / Kasur Tipis Pelapis — Single (120x200)','Hydrovakum',90000],
      ['Kasur Lipat / Kasur Tipis Pelapis','Kasur Lipat / Kasur Tipis Pelapis — Single (100x200)','Hydrovakum',90000],
      ['Kasur Protector / Bed Cover / Blanket','Kasur Protector / Bed Cover / Blanket — Super King (200x200)','Hydrovakum',115000],
      ['Kasur Protector / Bed Cover / Blanket','Kasur Protector / Bed Cover / Blanket — King (180x200)','Hydrovakum',90000],
      ['Kasur Protector / Bed Cover / Blanket','Kasur Protector / Bed Cover / Blanket — Queen (160x200)','Hydrovakum',65000],
      ['Kasur Protector / Bed Cover / Blanket','Kasur Protector / Bed Cover / Blanket — Single (120x200)','Hydrovakum',40000],
      ['Kasur Protector / Bed Cover / Blanket','Kasur Protector / Bed Cover / Blanket — Single (100x200)','Hydrovakum',40000],
      ['Baby Stuff & Bantal','Bantal / Guling','Hydrovakum',10000],
      ['Baby Stuff & Bantal','Bantal / Guling — Bantal Panjang non Reguler Size','Hydrovakum',20000],
      ['Baby Stuff & Bantal','Baby Box','Hydrovakum',60000],
      ['Baby Stuff & Bantal','Baby Kasur','Hydrovakum',60000],
      ['Baby Stuff & Bantal','Baby Car Seat','Hydrovakum',40000],
      ['Baby Stuff & Bantal','Stroller','Hydrovakum',40000],
      ['Baby Stuff & Bantal','Bantal Sofa — Bantal Sofa Besar (> 45cm)','Hydrovakum',20000],
      ['Baby Stuff & Bantal','Bantal Sofa — Bantal Sofa Medium (< 45cm)','Hydrovakum',15000],
      ['Baby Stuff & Bantal','Bantal Sofa — Bantal Sofa Kecil (< 30cm)','Hydrovakum',10000],
      ['Baby Stuff & Bantal','Bantal Baby','Hydrovakum',10000],
      ['Baby Stuff & Bantal','Boneka — Boneka Kecil','Hydrovakum',7000],
      ['Baby Stuff & Bantal','Boneka — Boneka Medium (< 50cm)','Hydrovakum',20000],
      ['Baby Stuff & Bantal','Boneka — Boneka Besar (> 80cm)','Hydrovakum',50000],
      ['Headboard & Divan','Headboard — Super King (200x200)','Hydrovakum',115000],
      ['Headboard & Divan','Headboard — King (180x200)','Hydrovakum',90000],
      ['Headboard & Divan','Headboard — Queen (160x200)','Hydrovakum',65000],
      ['Headboard & Divan','Headboard — Single (120x200) (100x200)','Hydrovakum',45000],
      ['Headboard & Divan','Headboard + Divan — Headboard+Divan Super King (200x200)','Hydrovakum',190000],
      ['Headboard & Divan','Headboard + Divan — Headboard+Divan King (180x200)','Hydrovakum',140000],
      ['Headboard & Divan','Headboard + Divan — Headboard+Divan Queen (160x200)','Hydrovakum',140000],
      ['Headboard & Divan','Headboard + Divan — Headboard+Divan Single (120x200)','Hydrovakum',100000],
      ['Kursi & Sofa','Kursi Makan — Kursi Makan Sandaran Kayu + Dudukan Sofa','Hydrovakum',15000],
      ['Kursi & Sofa','Kursi Makan — Kursi Makan Sandaran Busa/Kain + Dudukan Sofa','Hydrovakum',40000],
      ['Kursi & Sofa','Kursi Kantor','Hydrovakum',40000],
      ['Kursi & Sofa','Sofa Panjang — Sofa Panjang < 100cm','Hydrovakum',90000],
      ['Kursi & Sofa','Sofa Panjang — Sofa Panjang 101-170 cm','Hydrovakum',160000],
      ['Kursi & Sofa','Sofa Panjang — Sofa Panjang 171-240 cm','Hydrovakum',230000],
      ['Kursi & Sofa','Sofa Panjang — Sofa Panjang 241-300 cm','Hydrovakum',280000],
      ['Kursi & Sofa','Sofa L Panjang — Sofa L Panjang 171-240 cm','Hydrovakum',280000],
      ['Kursi & Sofa','Sofa L Panjang — Sofa L Panjang 241-300 cm','Hydrovakum',360000],
      ['Kursi & Sofa','Sofa Lepasan Dudukan — Sofa Lepasan Dudukan Panjang < 100cm','Hydrovakum',115000],
      ['Kursi & Sofa','Sofa Lepasan Dudukan — Sofa Lepasan Dudukan Panjang 101-170 cm','Hydrovakum',215000],
      ['Kursi & Sofa','Sofa Lepasan Dudukan — Sofa Lepasan Dudukan Panjang 171-240 cm','Hydrovakum',315000],
      ['Kursi & Sofa','Sofa Lepasan Dudukan — Sofa Lepasan Dudukan Panjang 241-300 cm','Hydrovakum',390000],
      ['Kursi & Sofa','Sofa L Lepasan Dudukan — Sofa L Lepasan Dudukan Panjang 171-240 cm','Hydrovakum',390000],
      ['Kursi & Sofa','Sofa L Lepasan Dudukan — Sofa L Lepasan Dudukan Panjang 241-300 cm','Hydrovakum',480000],
      ['Kursi & Sofa','Sofabed Reguler — Sofabed Reguler Size 1.8 (2 lipatan dengan 2 kaki besi)','Hydrovakum',150000],
      ['Kursi & Sofa','Sofa Kayu — Sofa Kayu per 50cm','Hydrovakum',40000],
      ['Kursi & Sofa','Sofabed Lipatan — Sofabed 2/3 lipatan (bentuk seperti kasur)','Hydrovakum',250000],
      ['Gorden (Per M²)','Gorden Lurus — Gorden Lurus termasuk vitrase','Hydrovakum',40000],
      ['Gorden (Per M²)','Gorden Lurus — Gorden Lurus tanpa vitrase','Hydrovakum',25000],
      ['Gorden (Per M²)','Gorden Lipatan — Gorden Lipatan termasuk vitrase','Hydrovakum',45000],
      ['Gorden (Per M²)','Gorden Lipatan — Gorden Lipatan tanpa vitrase','Hydrovakum',25000],
      ['Gorden (Per M²)','Vitrase','Hydrovakum',20000],
      ['Karpet (Per M²)','Karpet','Hydrovakum',40000],
      ['UV C + Ozone','UV C + Ozone — Waktu 30 Menit (Ukuran Ruangan < 12 M²)','Hydrovakum',150000],
      ['UV C + Ozone','UV C + Ozone — Waktu 60 Menit (Ukuran Ruangan < 30 M²)','Hydrovakum',300000],
      ['UV C + Ozone','UV C + Ozone — Waktu 90 Menit (Ukuran Ruangan < 50 M²)','Hydrovakum',450000],
      ['Antibakteri','Kasur — Super King (200x200) (Incl 2 bantal/2 guling)','Antibakterial Service / Baby Spray',247000],
      ['Antibakteri','Kasur — King (180x200) (Incl 2 bantal/2 guling)','Antibakterial Service / Baby Spray',214500],
      ['Antibakteri','Kasur — Queen (160x200) (Incl 2 bantal/2 guling)','Antibakterial Service / Baby Spray',182000],
      ['Antibakteri','Kasur — Single (120x200) (Incl 1 bantal/1 guling)','Antibakterial Service / Baby Spray',149500],
      ['Antibakteri','Kasur — Single (100x200) (Incl 1 bantal/1 guling)','Antibakterial Service / Baby Spray',117000],
      ['Antibakteri','Kasur Lipat / Kasur Tipis Pelapis — Super King (200x200)','Antibakterial Service / Baby Spray',214500],
      ['Antibakteri','Kasur Lipat / Kasur Tipis Pelapis — King (180x200)','Antibakterial Service / Baby Spray',182000],
      ['Antibakteri','Kasur Lipat / Kasur Tipis Pelapis — Queen (160x200)','Antibakterial Service / Baby Spray',149500],
      ['Antibakteri','Kasur Lipat / Kasur Tipis Pelapis — Single (120x200)','Antibakterial Service / Baby Spray',117000],
      ['Antibakteri','Kasur Lipat / Kasur Tipis Pelapis — Single (100x200)','Antibakterial Service / Baby Spray',117000],
      ['Antibakteri','Kasur Protector / Bed Cover / Blanket — Super King (200x200)','Antibakterial Service / Baby Spray',149500],
      ['Antibakteri','Kasur Protector / Bed Cover / Blanket — King (180x200)','Antibakterial Service / Baby Spray',117000],
      ['Antibakteri','Kasur Protector / Bed Cover / Blanket — Queen (160x200)','Antibakterial Service / Baby Spray',84500],
      ['Antibakteri','Kasur Protector / Bed Cover / Blanket — Single (120x200)','Antibakterial Service / Baby Spray',52000],
      ['Antibakteri','Kasur Protector / Bed Cover / Blanket — Single (100x200)','Antibakterial Service / Baby Spray',52000],
      ['Antibakteri','Bantal / Guling','Antibakterial Service / Baby Spray',13000],
      ['Antibakteri','Bantal / Guling — Bantal Panjang non Reguler Size','Antibakterial Service / Baby Spray',26000],
      ['Antibakteri','Baby Box','Antibakterial Service / Baby Spray',78000],
      ['Antibakteri','Baby Kasur','Antibakterial Service / Baby Spray',78000],
      ['Antibakteri','Baby Car Seat','Antibakterial Service / Baby Spray',52000],
      ['Antibakteri','Stroller','Antibakterial Service / Baby Spray',52000],
      ['Antibakteri','Bantal Sofa — Bantal Sofa Besar (> 45cm)','Antibakterial Service / Baby Spray',26000],
      ['Antibakteri','Bantal Sofa — Bantal Sofa Medium (< 45cm)','Antibakterial Service / Baby Spray',19500],
      ['Antibakteri','Bantal Sofa — Bantal Sofa Kecil (< 30cm)','Antibakterial Service / Baby Spray',13000],
      ['Antibakteri','Bantal Baby','Antibakterial Service / Baby Spray',13000],
      ['Antibakteri','Boneka — Boneka Kecil','Antibakterial Service / Baby Spray',9000],
      ['Antibakteri','Boneka — Boneka Medium (< 50cm)','Antibakterial Service / Baby Spray',26000],
      ['Antibakteri','Boneka — Boneka Besar (> 80cm)','Antibakterial Service / Baby Spray',65000],
      ['Antibakteri','Headboard — Super King (200x200)','Antibakterial Service / Baby Spray',149500],
      ['Antibakteri','Headboard — King (180x200)','Antibakterial Service / Baby Spray',117000],
      ['Antibakteri','Headboard — Queen (160x200)','Antibakterial Service / Baby Spray',84500],
      ['Antibakteri','Headboard — Single (120x200) (100x200)','Antibakterial Service / Baby Spray',58500],
      ['Antibakteri','Headboard + Divan — Headboard+Divan Super King (200x200)','Antibakterial Service / Baby Spray',247000],
      ['Antibakteri','Headboard + Divan — Headboard+Divan King (180x200)','Antibakterial Service / Baby Spray',182000],
      ['Antibakteri','Headboard + Divan — Headboard+Divan Queen (160x200)','Antibakterial Service / Baby Spray',182000],
      ['Antibakteri','Headboard + Divan — Headboard+Divan Single (120x200)','Antibakterial Service / Baby Spray',130000],
      ['Antibakteri','Kursi Makan — Kursi Makan Sandaran Kayu + Dudukan Sofa','Antibakterial Service / Baby Spray',19500],
      ['Antibakteri','Kursi Makan — Kursi Makan Sandaran Busa/Kain + Dudukan Sofa','Antibakterial Service / Baby Spray',52000],
      ['Antibakteri','Kursi Kantor','Antibakterial Service / Baby Spray',52000],
      ['Antibakteri','Sofa Panjang — Sofa Panjang < 100cm','Antibakterial Service / Baby Spray',117000],
      ['Antibakteri','Sofa Panjang — Sofa Panjang 101-170 cm','Antibakterial Service / Baby Spray',208000],
      ['Antibakteri','Sofa Panjang — Sofa Panjang 171-240 cm','Antibakterial Service / Baby Spray',299000],
      ['Antibakteri','Sofa Panjang — Sofa Panjang 241-300 cm','Antibakterial Service / Baby Spray',364000],
      ['Antibakteri','Sofa L Panjang — Sofa L Panjang 171-240 cm','Antibakterial Service / Baby Spray',364000],
      ['Antibakteri','Sofa L Panjang — Sofa L Panjang 241-300 cm','Antibakterial Service / Baby Spray',468000],
      ['Antibakteri','Sofa Lepasan Dudukan — Sofa Lepasan Dudukan Panjang < 100cm','Antibakterial Service / Baby Spray',149500],
      ['Antibakteri','Sofa Lepasan Dudukan — Sofa Lepasan Dudukan Panjang 101-170 cm','Antibakterial Service / Baby Spray',279500],
      ['Antibakteri','Sofa Lepasan Dudukan — Sofa Lepasan Dudukan Panjang 171-240 cm','Antibakterial Service / Baby Spray',409500],
      ['Antibakteri','Sofa Lepasan Dudukan — Sofa Lepasan Dudukan Panjang 241-300 cm','Antibakterial Service / Baby Spray',507000],
      ['Antibakteri','Sofa L Lepasan Dudukan — Sofa L Lepasan Dudukan Panjang 171-240 cm','Antibakterial Service / Baby Spray',507000],
      ['Antibakteri','Sofa L Lepasan Dudukan — Sofa L Lepasan Dudukan Panjang 241-300 cm','Antibakterial Service / Baby Spray',624000],
      ['Antibakteri','Sofabed Reguler — Sofabed Reguler Size 1.8 (2 lipatan dengan 2 kaki besi)','Antibakterial Service / Baby Spray',195000],
      ['Antibakteri','Sofa Kayu — Sofa Kayu per 50cm','Antibakterial Service / Baby Spray',52000],
      ['Antibakteri','Sofabed Lipatan — Sofabed 2/3 lipatan (bentuk seperti kasur)','Antibakterial Service / Baby Spray',325000],
      ['Antibakteri','Gorden Lurus — Gorden Lurus termasuk vitrase','Antibakterial Service / Baby Spray',52000],
      ['Antibakteri','Gorden Lurus — Gorden Lurus tanpa vitrase','Antibakterial Service / Baby Spray',32500],
      ['Antibakteri','Gorden Lipatan — Gorden Lipatan termasuk vitrase','Antibakterial Service / Baby Spray',58500],
      ['Antibakteri','Gorden Lipatan — Gorden Lipatan tanpa vitrase','Antibakterial Service / Baby Spray',32500],
      ['Antibakteri','Vitrase','Antibakterial Service / Baby Spray',26000],
      ['Antibakteri','Karpet','Antibakterial Service / Baby Spray',52000],
      ['Bolak Balik','Kasur — Super King (200x200) (Incl 2 bantal/2 guling)','Reguler Bolak Balik',285000],
      ['Bolak Balik','Kasur — King (180x200) (Incl 2 bantal/2 guling)','Reguler Bolak Balik',247500],
      ['Bolak Balik','Kasur — Queen (160x200) (Incl 2 bantal/2 guling)','Reguler Bolak Balik',210000],
      ['Bolak Balik','Kasur — Single (120x200) (Incl 1 bantal/1 guling)','Reguler Bolak Balik',172500],
      ['Bolak Balik','Kasur — Single (100x200) (Incl 1 bantal/1 guling)','Reguler Bolak Balik',135000],
      ['Bolak Balik','Kasur — Super King (200x200) (Incl 2 bantal/2 guling)','Antibakterial Service Bolak Balik',370500],
      ['Bolak Balik','Kasur — King (180x200) (Incl 2 bantal/2 guling)','Antibakterial Service Bolak Balik',321750],
      ['Bolak Balik','Kasur — Queen (160x200) (Incl 2 bantal/2 guling)','Antibakterial Service Bolak Balik',273000],
      ['Bolak Balik','Kasur — Single (120x200) (Incl 1 bantal/1 guling)','Antibakterial Service Bolak Balik',224250],
      ['Bolak Balik','Kasur — Single (100x200) (Incl 1 bantal/1 guling)','Antibakterial Service Bolak Balik',175500],
    ];
    $pdo->beginTransaction();
    try{
      $find=$pdo->prepare("SELECT id FROM services WHERE kategori=? AND nama=? AND treatment=? LIMIT 1");
      $upd=$pdo->prepare("UPDATE services SET harga=? WHERE id=?");
      $insS=$pdo->prepare("INSERT INTO services(kategori,nama,treatment,harga,aktif) VALUES(?,?,?,?,1)");
      foreach($rows as $r){
        $pdo->prepare("$insCat INTO categories(nama,aktif) VALUES(?,1)")->execute([$r[0]]);
        $find->execute([$r[0],$r[1],$r[2]]); $ex=$find->fetch();
        if($ex) $upd->execute([$r[3],$ex['id']]); else $insS->execute($r);
      }
      if(is_mysql($pdo)) $pdo->prepare("INSERT INTO app_settings(k,v) VALUES('pricelist_fahmi_20261226','1') ON DUPLICATE KEY UPDATE v='1'")->execute();
      else $pdo->prepare("INSERT INTO app_settings(k,v) VALUES('pricelist_fahmi_20261226','1') ON CONFLICT(k) DO UPDATE SET v='1'")->execute();
      $pdo->commit();
    }catch(Throwable $e){ if($pdo->inTransaction()) $pdo->rollBack(); throw $e; }
  }
  // Kategori Antibakteri + Bolak Balik terpisah (permintaan Alfan 26 Des 2026):
  // item treatment Antibakterial Service / Baby Spray dipindah ke kategori
  // "Antibakteri", item bolak-balik (Reguler Bolak Balik + Antibakterial
  // Service Bolak Balik) ke kategori "Bolak Balik". Tadinya semua nyampur di
  // kategori barang. Harga tidak diubah. Sekali jalan saja (gate), sesudah
  // itu editan admin (termasuk memindah item keluar) tidak ditimpa lagi.
  $gate2=$pdo->prepare("SELECT v FROM app_settings WHERE k='kategori_antibakteri_20261226'");
  $gate2->execute();
  if(!$gate2->fetch()){
    $pdo->prepare("$insCat INTO categories(nama,aktif) VALUES('Antibakteri',1)")->execute();
    $pdo->prepare("$insCat INTO categories(nama,aktif) VALUES('Bolak Balik',1)")->execute();
    $pdo->exec("UPDATE categories SET aktif=1 WHERE nama IN ('Antibakteri','Bolak Balik')");
    $pdo->exec("UPDATE services SET kategori='Antibakteri' WHERE treatment LIKE 'Antibakterial%'");
    $pdo->exec("UPDATE services SET kategori='Bolak Balik' WHERE treatment LIKE '%Bolak Balik%'");
    if(is_mysql($pdo)) $pdo->prepare("INSERT INTO app_settings(k,v) VALUES('kategori_antibakteri_20261226','1') ON DUPLICATE KEY UPDATE v='1'")->execute();
    else $pdo->prepare("INSERT INTO app_settings(k,v) VALUES('kategori_antibakteri_20261226','1') ON CONFLICT(k) DO UPDATE SET v='1'")->execute();
  }
}
// Hak akses per user group, dinamis dari server. Admin selalu bisa menu Akun (anti terkunci).
function perm_menus(){ return ['buat','report','customer','cleaner','pricelist','hapus_kategori','akun','log','notifikasi','setting']; }
function perm_defaults(){
  return [
    'admin'=>['buat'=>true,'report'=>true,'customer'=>true,'cleaner'=>true,'akun'=>true,'pricelist'=>true,'hapus_kategori'=>true,'log'=>true,'notifikasi'=>true,'setting'=>true],
    'cleaner'=>['buat'=>true,'report'=>true,'customer'=>false,'cleaner'=>false,'akun'=>false,'pricelist'=>false,'hapus_kategori'=>false,'log'=>false,'notifikasi'=>false,'setting'=>true],
  ];
}
function permissions_for($pdo,$role){
  $perms=perm_defaults()[$role]??perm_defaults()['cleaner'];
  try{
    $st=$pdo->prepare("SELECT menu,allowed FROM group_permissions WHERE role=?"); $st->execute([$role]);
    $legacy=[]; $reportRow=false;
    foreach($st->fetchAll() as $r){
      if($r['menu']==='report') $reportRow=true;
      if(in_array($r['menu'],perm_menus(),true)) $perms[$r['menu']]=(bool)(int)$r['allowed'];
      elseif(in_array($r['menu'],['riwayat','rekap'],true)) $legacy[$r['menu']]=(bool)(int)$r['allowed'];
    }
    if(!$reportRow && $legacy) $perms['report']=!empty($legacy['riwayat'])||!empty($legacy['rekap']);
  }catch(Throwable $e){}
  if($role==='admin') $perms['akun']=true;
  // Kompat aplikasi lama (2.9): riwayat+rekap mengikuti report.
  $perms['riwayat']=$perms['report']; $perms['rekap']=$perms['report'];
  return $perms;
}
function can($pdo,$u,$menu){ $p=permissions_for($pdo,$u['role']); return !empty($p[$menu]); }
function log_source(){
  $ua=$_SERVER['HTTP_USER_AGENT']??'';
  return (str_contains($ua,'AtharCleanInvoice')||str_contains($ua,'Dalvik'))?'app':'dashboard';
}
function client_ip(){ return substr($_SERVER['REMOTE_ADDR']??'',0,64); }
function client_browser($ua){
  foreach([['Edg/','Edge'],['OPR/','Opera'],['Chrome/','Chrome'],['Firefox/','Firefox'],['Safari/','Safari'],['Dalvik','Android App'],['AtharCleanInvoice','AtharClean App']] as $b)
    if(str_contains($ua,$b[0])) return $b[1];
  return 'Tidak dikenal';
}
function client_device($ua){
  if(preg_match('/Android ([0-9.]+).*?; ([^;)]+) Build/i',$ua,$m)) return trim($m[2]).' Android '.$m[1];
  if(str_contains($ua,'iPhone')) return 'iPhone';
  if(str_contains($ua,'iPad')) return 'iPad';
  if(str_contains($ua,'Android')) return 'Android';
  if(str_contains($ua,'Windows')) return 'Windows';
  if(str_contains($ua,'Macintosh')) return 'Mac';
  if(str_contains($ua,'Linux')) return 'Linux';
  return 'Tidak dikenal';
}
function ip_geo($pdo,$ip){
  // Geolokasi IP gratis ipwho.is, cache DB per IP. IP privat/lokal dilewati.
  $none=['location'=>null,'lat'=>null,'lon'=>null];
  if(!$ip || !filter_var($ip,FILTER_VALIDATE_IP,FILTER_FLAG_NO_PRIV_RANGE|FILTER_FLAG_NO_RES_RANGE)) return $none;
  try{
    $st=$pdo->prepare("SELECT location,lat,lon,checked_at FROM ip_geo_cache WHERE ip=?"); $st->execute([$ip]);
    $r=$st->fetch();
    if($r && (int)$r['checked_at']>time()-2592000) return $r;
    $ctx=stream_context_create(['http'=>['timeout'=>2,'ignore_errors'=>true,'header'=>"User-Agent: AtharClean/1.0\r\n"]]);
    $raw=@file_get_contents('https://ipwho.is/'.urlencode($ip),false,$ctx);
    $d=$raw?json_decode($raw,true):null;
    if(!$d || empty($d['success'])){ // gagal: cache kosong 1 hari biar tidak lambat
      $pdo->prepare("REPLACE INTO ip_geo_cache(ip,location,lat,lon,checked_at) VALUES(?,NULL,NULL,NULL,?)")->execute([$ip,time()-2505600]);
      return $none;
    }
    $loc=trim(implode(', ',array_filter([$d['city']??'',$d['region']??'',$d['country']??''])));
    $out=['location'=>$loc?:null,'lat'=>isset($d['latitude'])?(string)$d['latitude']:null,'lon'=>isset($d['longitude'])?(string)$d['longitude']:null];
    $pdo->prepare("REPLACE INTO ip_geo_cache(ip,location,lat,lon,checked_at) VALUES(?,?,?,?,?)")->execute([$ip,$out['location'],$out['lat'],$out['lon'],time()]);
    return $out;
  }catch(Throwable $e){ return $none; }
}
function log_activity($pdo,$u,$action,$detail=''){
  try{
    $labels=['login'=>'Login berhasil','login_failed'=>'Percobaan login gagal','logout'=>'Logout','create_category'=>'Tambah kategori','update_category'=>'Ubah kategori','delete_category'=>'Hapus kategori','create_service'=>'Tambah layanan','update_service'=>'Ubah layanan','create_invoice'=>'Buat invoice','update_invoice_status'=>'Ubah status invoice','invoice_pdf'=>'Lihat / kirim PDF invoice','send_whatsapp'=>'Kirim invoice ke WhatsApp','delete_invoice'=>'Hapus invoice','delete_customer'=>'Hapus customer','create_customer'=>'Tambah customer','update_customer'=>'Ubah customer','update_whatsapp'=>'Ubah nomor WhatsApp website','create_user'=>'Tambah akun','update_user'=>'Ubah akun / reset password','delete_user'=>'Hapus akun','update_permissions'=>'Ubah hak akses','update_pembayaran'=>'Ubah rekening pembayaran','spam_refresh'=>'Refresh spam terdeteksi','send_push'=>'Kirim push notification','delete_push_history'=>'Hapus riwayat notifikasi','register_push_token'=>'Daftar token push notification','client_error'=>'Error di aplikasi','server_error'=>'Error di server'];
    $ua=substr($_SERVER['HTTP_USER_AGENT']??'',0,255);
    $ip=client_ip();
    // Lokasi TIDAK dicari di sini: lookup ipwho.is bisa menggantung ~20 detik
    // (DNS server lambat) dan menahan login + bikin log hilang kalau client
    // disconnect duluan. Endpoint logs mengisi lokasi belakangan (backfill).
    $pdo->prepare("INSERT INTO activity_logs(user_id,user_nama,user_role,source,action,detail,ip,user_agent,browser,device,location,lat,lon) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)")
      ->execute([$u&&isset($u['id'])?(int)$u['id']:null,$u['nama']??'Tidak dikenal',$u['role']??'',log_source(),$action,mb_substr($detail!==''?$detail:($labels[$action]??$action),0,255),$ip,$ua,client_browser($ua),client_device($ua),null,null,null]);
  }catch(Throwable $e){}
}
function log_spam_check($pdo,$u,$action){
  // Pindah halaman tidak dilog. Hanya spam refresh puluhan kali dalam 5 detik.
  try{
    $now=time(); $ip=client_ip();
    $pdo->prepare("DELETE FROM request_hits WHERE hit_at<?")->execute([$now-60]);
    $pdo->prepare("INSERT INTO request_hits(ip,action,hit_at) VALUES(?,?,?)")->execute([$ip,$action,$now]);
    $st=$pdo->prepare("SELECT COUNT(*) c FROM request_hits WHERE ip=? AND hit_at>=?"); $st->execute([$ip,$now-5]);
    if((int)$st->fetch()['c']===31) log_activity($pdo,$u,'spam_refresh','Refresh spam: 31 request/5 detik, aksi '.$action);
  }catch(Throwable $e){}
}
// Info rekening pembayaran, diatur admin, tersimpan server. Kosong = belum diisi, jangan karang.
function pembayaran_info($pdo){
  $r=['bank'=>'','nomor'=>'','nama'=>'','wa'=>'6285351242936'];
  try{
    $st=$pdo->query("SELECT k,v FROM app_settings WHERE k IN ('rekening_bank','rekening_nomor','rekening_nama','site_wa')");
    foreach($st->fetchAll() as $row){ $key=$row['k']==='site_wa'?'wa':str_replace('rekening_','',$row['k']); if((string)$row['v']!=='') $r[$key]=(string)$row['v']; }
  }catch(Throwable $e){}
  $r['terisi']=($r['nomor']!=='' && $r['nama']!=='');
  return $r;
}
// Snapshot rekening di invoice; invoice lama tanpa snapshot pakai info terkini.
function pembayaran_invoice($pdo,$inv){
  $r=['bank'=>(string)($inv['rekening_bank']??''),'nomor'=>(string)($inv['rekening_nomor']??''),'nama'=>(string)($inv['rekening_nama']??'')];
  if($r['nomor']===''||$r['nama']==='') $r=pembayaran_info($pdo);
  $r['terisi']=($r['nomor']!=='' && $r['nama']!=='');
  return $r;
}

// Push notification cleaner via Firebase Cloud Messaging HTTP v1.
// Service account key RAHASIA di api/fcm-service-account.json (server saja,
// tidak masuk repo, diblokir .htaccess). Tanpa key, kirim ditolak jelas.
function fcm_service_account(){
  $f=__DIR__.'/fcm-service-account.json';
  if(!is_readable($f)) return null;
  $d=json_decode((string)file_get_contents($f),true);
  return ($d && !empty($d['project_id']) && !empty($d['client_email']) && !empty($d['private_key']))?$d:null;
}
function fcm_b64url($s){ return rtrim(strtr(base64_encode($s),'+/','-_'),'='); }
function fcm_access_token($sa){
  $now=time();
  $jwt=fcm_b64url(json_encode(['alg'=>'RS256','typ'=>'JWT'])).'.'.fcm_b64url(json_encode([
    'iss'=>$sa['client_email'],'scope'=>'https://www.googleapis.com/auth/firebase.messaging',
    'aud'=>'https://oauth2.googleapis.com/token','iat'=>$now,'exp'=>$now+3600]));
  if(!openssl_sign($jwt,$sig,$sa['private_key'],OPENSSL_ALGO_SHA256)) return null;
  $jwt.='.'.fcm_b64url($sig);
  $ctx=stream_context_create(['http'=>['method'=>'POST','timeout'=>10,'ignore_errors'=>true,
    'header'=>"Content-Type: application/x-www-form-urlencoded\r\n",
    'content'=>http_build_query(['grant_type'=>'urn:ietf:params:oauth:grant-type:jwt-bearer','assertion'=>$jwt])]]);
  $raw=@file_get_contents('https://oauth2.googleapis.com/token',false,$ctx);
  $d=$raw?json_decode($raw,true):null;
  return $d['access_token']??null;
}
function fcm_send_one($sa,$access,$token,$title,$body){
  $payload=['message'=>['token'=>$token,
    'notification'=>['title'=>$title,'body'=>$body],
    'android'=>['priority'=>'HIGH','notification'=>['channel_id'=>'atharclean_push','sound'=>'default']],
    'data'=>['type'=>'admin_push','title'=>$title,'body'=>$body]]];
  $ctx=stream_context_create(['http'=>['method'=>'POST','timeout'=>10,'ignore_errors'=>true,
    'header'=>"Content-Type: application/json\r\nAuthorization: Bearer $access\r\n",
    'content'=>json_encode($payload)]]);
  $raw=@file_get_contents('https://fcm.googleapis.com/v1/projects/'.urlencode($sa['project_id']).'/messages:send',false,$ctx);
  $status=0;
  foreach($http_response_header??[] as $h) if(preg_match('#^HTTP/\S+ (\d+)#',$h,$m)) $status=(int)$m[1];
  $d=$raw?json_decode($raw,true):null;
  $err=$d['error']['status']??'';
  return ['ok'=>$status>=200&&$status<300,'status'=>$status,'error'=>$err,
    'invalid'=>in_array($err,['UNREGISTERED','INVALID_ARGUMENT'],true)];
}
function require_perm($pdo,$menu){
  $u=require_auth($pdo);
  if(!can($pdo,$u,$menu)){ http_response_code(403); out(['error'=>'Tidak ada hak akses ke menu ini.']); }
  return $u;
}
function start_sess(){
  if(session_status()===PHP_SESSION_ACTIVE) return;
  $https=(!empty($_SERVER['HTTPS'])&&$_SERVER['HTTPS']!=='off')||(($_SERVER['HTTP_X_FORWARDED_PROTO']??'')==='https');
  session_set_cookie_params(['lifetime'=>0,'path'=>'/','secure'=>$https,'httponly'=>true,'samesite'=>'Lax']);
  session_start();
}
function pub_user($u,$pdo=null){ $r=['id'=>(int)$u['id'],'nama'=>$u['nama'],'username'=>$u['username'],'role'=>$u['role']]; if($pdo) $r['permissions']=permissions_for($pdo,$u['role']); return $r; }
function current_user($pdo){
  start_sess();
  if(!empty($_SESSION['uid'])){
    $st=$pdo->prepare("SELECT * FROM users WHERE id=? AND aktif=1"); $st->execute([$_SESSION['uid']]);
    if($u=$st->fetch()) return $u;
    $_SESSION=[];
  }
  $tok=$_COOKIE['ac_remember']??'';
  if($tok){
    $st=$pdo->prepare("SELECT * FROM users WHERE remember_token_hash=? AND aktif=1"); $st->execute([hash('sha256',$tok)]);
    $u=$st->fetch();
    if($u && $u['remember_expires'] && strtotime($u['remember_expires'])>time()){
      $_SESSION['uid']=(int)$u['id']; return $u;
    }
  }
  return null;
}
function require_auth($pdo){
  $u=current_user($pdo);
  if(!$u){ http_response_code(401); out(['error'=>'Silakan login dulu.']); }
  return $u;
}
function require_admin($pdo){
  $u=require_auth($pdo);
  if($u['role']!=='admin'){ http_response_code(403); out(['error'=>'Hanya admin.']); }
  return $u;
}
function body(){ return json_decode(file_get_contents('php://input'),true)?:[]; }
// Periode rekap: minggu = Senin–Minggu minggu berjalan.
function in_periode($created_at,$periode){
  $d=substr((string)$created_at,0,10);
  return match($periode){
    'hari_ini'=>$d===date('Y-m-d'),
    'minggu_ini'=>$d>=date('Y-m-d',strtotime('-'.((int)date('N')-1).' days')) && $d<=date('Y-m-d',strtotime('+'.(7-(int)date('N')).' days')),
    'bulan_ini'=>substr($d,0,7)===date('Y-m'),
    'tahun_ini'=>substr($d,0,4)===date('Y'),
    default=>false,
  };
}

// migrate() berat (~50 query: SHOW COLUMNS, CREATE TABLE, seed). Jangan jalan
// tiap request: cukup sekali per versi skema. NAIKKAN versi ini tiap mengubah
// isi migrate(), kalau tidak perubahan skema tidak akan pernah jalan di server.
define('SCHEMA_VERSION','20270102');
function migrate_gate($pdo){
  try{
    $pdo->exec("CREATE TABLE IF NOT EXISTS app_settings(k VARCHAR(64) NOT NULL PRIMARY KEY,v TEXT)");
    $st=$pdo->prepare("SELECT v FROM app_settings WHERE k='schema_version'"); $st->execute();
    if(($st->fetch()['v']??'')===SCHEMA_VERSION) return;
  }catch(Throwable $e){}
  migrate($pdo);
  try{
    if(is_mysql($pdo)) $pdo->prepare("INSERT INTO app_settings(k,v) VALUES('schema_version',?) ON DUPLICATE KEY UPDATE v=VALUES(v)")->execute([SCHEMA_VERSION]);
    else $pdo->prepare("INSERT INTO app_settings(k,v) VALUES('schema_version',?) ON CONFLICT(k) DO UPDATE SET v=excluded.v")->execute([SCHEMA_VERSION]);
  }catch(Throwable $e){}
}

$action=$_GET['action']??'';
try{
  $pdo=db(); migrate_gate($pdo);
  $critical=['create_customer','update_customer','update_whatsapp','create_category','update_category','delete_category','create_service','update_service','create_invoice','update_invoice_status','invoice_pdf','delete_invoice','delete_customer','create_user','update_user','delete_user','update_permissions','update_pembayaran'];
  if($action!==''&&!in_array($action,['login','logout','me','client_error'],true)){
    $actor=current_user($pdo);
    if($actor && in_array($action,$critical,true)) log_activity($pdo,$actor,$action);
    elseif($actor) log_spam_check($pdo,$actor,$action);
  }

  if($action==='register_push_token' && $_SERVER['REQUEST_METHOD']==='POST'){
    $u=require_auth($pdo); $in=body();
    $token=trim((string)($in['token']??'')); $device=mb_substr(trim((string)($in['device']??'')),0,120);
    if(strlen($token)<20||strlen($token)>255) out(['error'=>'Token notifikasi tidak valid.']);
    if(is_mysql($pdo)) $pdo->prepare("INSERT INTO push_tokens(user_id,token,device,platform) VALUES(?,?,?,'android') ON DUPLICATE KEY UPDATE user_id=VALUES(user_id),device=VALUES(device),updated_at=CURRENT_TIMESTAMP")->execute([(int)$u['id'],$token,$device]);
    else $pdo->prepare("INSERT INTO push_tokens(user_id,token,device,platform) VALUES(?,?,?,'android') ON CONFLICT(token) DO UPDATE SET user_id=excluded.user_id,device=excluded.device,updated_at=CURRENT_TIMESTAMP")->execute([(int)$u['id'],$token,$device]);
    out(['ok'=>true]);
  }
  if($action==='unregister_push_token' && $_SERVER['REQUEST_METHOD']==='POST'){
    $u=require_auth($pdo); $in=body();
    $pdo->prepare("DELETE FROM push_tokens WHERE user_id=? AND token=?")->execute([(int)$u['id'],trim((string)($in['token']??''))]);
    out(['ok'=>true]);
  }
  if($action==='push_targets'){
    require_admin($pdo);
    $rows=$pdo->query("SELECT u.id,u.nama,u.username,u.role,u.aktif,COUNT(t.id) token_count FROM users u LEFT JOIN push_tokens t ON t.user_id=u.id WHERE u.aktif=1 GROUP BY u.id,u.nama,u.username,u.role,u.aktif ORDER BY u.role DESC,u.nama")->fetchAll();
    foreach($rows as &$r){ $r['id']=(int)$r['id']; $r['token_count']=(int)$r['token_count']; }
    $hist=$pdo->query("SELECT id,sender_nama,target_label,title,body,sent_count,fail_count,status,created_at FROM push_notifications ORDER BY id DESC LIMIT 100")->fetchAll();
    out(['targets'=>$rows,'history'=>$hist,'key_ready'=>fcm_service_account()!==null]);
  }
  if($action==='send_push' && $_SERVER['REQUEST_METHOD']==='POST'){
    $actor=require_admin($pdo); $in=body();
    $target=(int)($in['target_user_id']??0);
    $title=mb_substr(trim((string)($in['title']??'')),0,120);
    $bodyTxt=mb_substr(trim((string)($in['body']??'')),0,500);
    if($title===''||$bodyTxt==='') out(['error'=>'Judul dan isi notifikasi wajib diisi.']);
    if($target>0){
      $st=$pdo->prepare("SELECT id,nama,role FROM users WHERE id=? AND aktif=1"); $st->execute([$target]); $tu=$st->fetch();
      if(!$tu) out(['error'=>'Cleaner tujuan tidak ditemukan.']);
      $label=$tu['nama'];
      $st=$pdo->prepare("SELECT token FROM push_tokens WHERE user_id=?"); $st->execute([$target]);
    }else{
      $label='Semua cleaner';
      $st=$pdo->query("SELECT t.token FROM push_tokens t JOIN users u ON u.id=t.user_id WHERE u.role='cleaner' AND u.aktif=1");
    }
    $tokens=array_column($st->fetchAll(),'token');
    $sa=fcm_service_account();
    if(!$sa){
      $pdo->prepare("INSERT INTO push_notifications(sender_id,sender_nama,target_user_id,target_label,title,body,sent_count,fail_count,status) VALUES(?,?,?,?,?,?,0,?,'belum_terkonfigurasi')")
        ->execute([(int)$actor['id'],$actor['nama'],$target?:null,$label,$title,$bodyTxt,count($tokens)]);
      log_activity($pdo,$actor,'send_push','Push ke '.$label.' gagal: service account Firebase belum dipasang. Judul: '.$title);
      http_response_code(503); out(['error'=>'Service account Firebase belum dipasang di server. Notifikasi belum terkirim.','key_ready'=>false,'token_count'=>count($tokens)]);
    }
    if(!$tokens) out(['error'=>'Belum ada HP cleaner terdaftar. Cleaner harus update aplikasi dan login dulu.','token_count'=>0]);
    $access=fcm_access_token($sa);
    if(!$access){
      $pdo->prepare("INSERT INTO push_notifications(sender_id,sender_nama,target_user_id,target_label,title,body,sent_count,fail_count,status) VALUES(?,?,?,?,?,?,0,?,'gagal_auth')")
        ->execute([(int)$actor['id'],$actor['nama'],$target?:null,$label,$title,$bodyTxt,count($tokens)]);
      log_activity($pdo,$actor,'send_push','Push ke '.$label.' gagal auth Firebase. Judul: '.$title);
      http_response_code(502); out(['error'=>'Firebase menolak service account. Cek key di server.']);
    }
    $sent=0;$fail=0;
    foreach($tokens as $tok){
      $r=fcm_send_one($sa,$access,$tok,$title,$bodyTxt);
      if($r['ok']) $sent++; else { $fail++; if($r['invalid']) $pdo->prepare("DELETE FROM push_tokens WHERE token=?")->execute([$tok]); }
    }
    $status=$fail===0?'terkirim':($sent>0?'sebagian':'gagal');
    $pdo->prepare("INSERT INTO push_notifications(sender_id,sender_nama,target_user_id,target_label,title,body,sent_count,fail_count,status) VALUES(?,?,?,?,?,?,?,?,?)")
      ->execute([(int)$actor['id'],$actor['nama'],$target?:null,$label,$title,$bodyTxt,$sent,$fail,$status]);
    log_activity($pdo,$actor,'send_push','Push ke '.$label.': '.$sent.' terkirim, '.$fail.' gagal. Judul: '.$title);
    out(['ok'=>true,'sent'=>$sent,'failed'=>$fail,'status'=>$status]);
  }
  if($action==='delete_push_history' && $_SERVER['REQUEST_METHOD']==='POST'){
    $actor=require_admin($pdo); $in=body(); $id=(int)($in['id']??0);
    if($id<=0) out(['error'=>'Riwayat tidak ditemukan.']);
    $st=$pdo->prepare("SELECT title FROM push_notifications WHERE id=?"); $st->execute([$id]); $row=$st->fetch();
    if(!$row) out(['error'=>'Riwayat tidak ditemukan.']);
    $pdo->prepare("DELETE FROM push_notifications WHERE id=?")->execute([$id]);
    log_activity($pdo,$actor,'delete_push_history','Hapus riwayat notifikasi: '.$row['title']);
    out(['ok'=>true]);
  }
  if($action==='send_whatsapp' && $_SERVER['REQUEST_METHOD']==='POST'){
    $u=require_auth($pdo); $in=body();
    log_activity($pdo,$u,'send_whatsapp','Kirim invoice ke WhatsApp'.(!empty($in['nomor'])?' '.$in['nomor']:''));
    out(['ok'=>true]);
  }

  // Laporan error dari aplikasi (exception jaringan dll). Auth opsional:
  // error pas login justru terjadi sebelum ada sesi. Antrean di HP dikirim
  // ulang saat koneksi pulih, jadi detail menyertakan waktu kejadian.
  if($action==='client_error' && $_SERVER['REQUEST_METHOD']==='POST'){
    $in=body();
    $u=current_user($pdo);
    $aksi=mb_substr(preg_replace('/[^a-z0-9_]/','',strtolower((string)($in['aksi']??''))),0,40);
    $pesan=mb_substr(trim((string)($in['pesan']??'')),0,160);
    $versi=mb_substr(trim((string)($in['versi']??'')),0,20);
    $waktu=mb_substr(trim((string)($in['waktu']??'')),0,30);
    $detail='Error aplikasi'.($aksi!==''?' saat '.$aksi:'').($pesan!==''?': '.$pesan:'')
      .($versi!==''?' (versi '.$versi.')':'').($waktu!==''?' kejadian '.$waktu:'');
    log_activity($pdo,$u?:['nama'=>mb_substr(trim((string)($in['user']??'')),0,60)?:'Tidak dikenal','role'=>''],'client_error',$detail);
    out(['ok'=>true]);
  }
  if($action==='login' && $_SERVER['REQUEST_METHOD']==='POST'){
    $in=body(); $user=trim($in['user']??''); $pin=(string)($in['pin']??'');
    $st=$pdo->prepare("SELECT * FROM users WHERE username=?"); $st->execute([$user]); $u=$st->fetch();
    if($u && $u['locked_until'] && strtotime($u['locked_until'])>time()){
      log_activity($pdo,$u,'login_failed','Percobaan login saat akun terkunci: '.$user);
      http_response_code(429); out(['error'=>'Terlalu banyak password salah. Coba lagi 15 menit.']);
    }
    if(!$u || !(int)$u['aktif'] || !password_verify($pin,$u['password_hash']??'')){
      if($u){
        $n=(int)$u['failed_attempts']+1;
        $lock=$n>=5?date('Y-m-d H:i:s',time()+900):null;
        $pdo->prepare("UPDATE users SET failed_attempts=?,locked_until=? WHERE id=?")->execute([$n>=5?0:$n,$lock,$u['id']]);
      }
      log_activity($pdo,$u?:['nama'=>$user,'role'=>''],'login_failed','Percobaan login gagal: '.$user);
      http_response_code(401); out(['error'=>'Email atau password salah.']);
    }
    $pdo->prepare("UPDATE users SET failed_attempts=0,locked_until=NULL WHERE id=?")->execute([$u['id']]);
    start_sess(); session_regenerate_id(true); $_SESSION['uid']=(int)$u['id'];
    if(!empty($in['remember'])){
      $tok=bin2hex(random_bytes(32));
      $pdo->prepare("UPDATE users SET remember_token_hash=?,remember_expires=? WHERE id=?")
        ->execute([hash('sha256',$tok),date('Y-m-d H:i:s',time()+30*86400),$u['id']]);
      $https=(!empty($_SERVER['HTTPS'])&&$_SERVER['HTTPS']!=='off')||(($_SERVER['HTTP_X_FORWARDED_PROTO']??'')==='https');
      setcookie('ac_remember',$tok,['expires'=>time()+30*86400,'path'=>'/','secure'=>$https,'httponly'=>true,'samesite'=>'Lax']);
    }
    log_activity($pdo,$u,'login','Login berhasil');
    out(['user'=>pub_user($u,$pdo)]);
  }
  if($action==='logout' && $_SERVER['REQUEST_METHOD']==='POST'){
    $u=current_user($pdo);
    if($u) log_activity($pdo,$u,'logout','Logout');
    if($u) $pdo->prepare("UPDATE users SET remember_token_hash=NULL,remember_expires=NULL WHERE id=?")->execute([$u['id']]);
    start_sess(); $_SESSION=[]; session_destroy();
    setcookie('ac_remember','',['expires'=>time()-3600,'path'=>'/','httponly'=>true,'samesite'=>'Lax']);
    out(['ok'=>true]);
  }
  if($action==='me'){
    $u=current_user($pdo);
    if(!$u){ http_response_code(401); out(['error'=>'Belum login.']); }
    out(['user'=>pub_user($u,$pdo)]);
  }
  if($action==='site_wa'){
    header('Access-Control-Allow-Origin: *'); header('Cache-Control: public, max-age=60');
    out(['wa'=>pembayaran_info($pdo)['wa']]);
  }
  if($action==='update_whatsapp' && $_SERVER['REQUEST_METHOD']==='POST'){
    require_admin($pdo); $in=body();
    $wa=preg_replace('/\D/','',$in['wa']??'');
    if(str_starts_with($wa,'0')) $wa='62'.substr($wa,1);
    elseif(str_starts_with($wa,'8')) $wa='62'.$wa;
    if(strlen($wa)<10||strlen($wa)>15) out(['error'=>'Nomor WhatsApp tidak valid.']);
    if(is_mysql($pdo)) $pdo->prepare("INSERT INTO app_settings(k,v) VALUES('site_wa',?) ON DUPLICATE KEY UPDATE v=VALUES(v)")->execute([$wa]);
    else $pdo->prepare("INSERT INTO app_settings(k,v) VALUES('site_wa',?) ON CONFLICT(k) DO UPDATE SET v=excluded.v")->execute([$wa]);
    out(['ok'=>true,'pembayaran'=>pembayaran_info($pdo)]);
  }
  if($action==='pembayaran_info'){
    require_auth($pdo);
    out(['pembayaran'=>pembayaran_info($pdo)]);
  }
  if($action==='update_pembayaran' && $_SERVER['REQUEST_METHOD']==='POST'){
    require_admin($pdo); $in=body();
    $bank=trim($in['bank']??''); $nomor=trim($in['nomor']??''); $nama=trim($in['nama']??'');
    if(($nomor==='' xor $nama==='')) out(['error'=>'Nomor rekening dan nama rekening harus diisi dua-duanya.']);
    if($nomor!=='' && !preg_match('/^[0-9][0-9 .\-]{4,30}$/',$nomor)) out(['error'=>'Nomor rekening tidak valid.']);
    if(mb_strlen($bank)>40||mb_strlen($nama)>80) out(['error'=>'Nama bank/rekening kepanjangan.']);
    $vals=['rekening_bank'=>$bank,'rekening_nomor'=>$nomor,'rekening_nama'=>$nama];
    foreach($vals as $k=>$v){
      if(is_mysql($pdo)) $pdo->prepare("INSERT INTO app_settings(k,v) VALUES(?,?) ON DUPLICATE KEY UPDATE v=VALUES(v)")->execute([$k,$v]);
      else $pdo->prepare("INSERT INTO app_settings(k,v) VALUES(?,?) ON CONFLICT(k) DO UPDATE SET v=excluded.v")->execute([$k,$v]);
    }
    out(['ok'=>true,'pembayaran'=>pembayaran_info($pdo)]);
  }
  if($action==='permissions'){
    require_perm($pdo,'akun');
    out(['menus'=>perm_menus(),'permissions'=>['admin'=>permissions_for($pdo,'admin'),'cleaner'=>permissions_for($pdo,'cleaner')]]);
  }
  if($action==='update_permissions' && $_SERVER['REQUEST_METHOD']==='POST'){
    require_perm($pdo,'akun'); $in=body();
    $role=$in['role']??''; $menu=$in['menu']??''; $allowed=!empty($in['allowed'])?1:0;
    if(!in_array($role,['admin','cleaner'],true)||!in_array($menu,perm_menus(),true)) out(['error'=>'Group atau menu tidak dikenal.']);
    if($role==='admin'&&$menu==='akun'&&!$allowed) out(['error'=>'Admin tidak boleh dikunci dari menu Akun.']);
    $menusSync=$menu==='report'?['report','riwayat','rekap']:[$menu];
    foreach($menusSync as $mSync){
      if(is_mysql($pdo)) $pdo->prepare("INSERT INTO group_permissions(role,menu,allowed) VALUES(?,?,?) ON DUPLICATE KEY UPDATE allowed=VALUES(allowed)")->execute([$role,$mSync,$allowed]);
      else $pdo->prepare("INSERT INTO group_permissions(role,menu,allowed) VALUES(?,?,?) ON CONFLICT(role,menu) DO UPDATE SET allowed=excluded.allowed")->execute([$role,$mSync,$allowed]);
    }
    out(['ok'=>true,'permissions'=>['admin'=>permissions_for($pdo,'admin'),'cleaner'=>permissions_for($pdo,'cleaner')]]);
  }
  if($action==='users'){
    require_perm($pdo,'akun');
    out(['users'=>$pdo->query("SELECT id,nama,username,role,aktif FROM users ORDER BY role DESC,nama")->fetchAll()]);
  }
  if($action==='create_user' && $_SERVER['REQUEST_METHOD']==='POST'){
    require_perm($pdo,'akun'); $in=body();
    $nama=trim($in['nama']??''); $user=trim($in['user']??''); $pin=(string)($in['pin']??'');
    $role=in_array($in['role']??'cleaner',['admin','cleaner'],true)?$in['role']:'cleaner';
    if(!$nama||!$user||strlen($pin)<4) out(['error'=>'Nama, email, dan password minimal 4 karakter wajib diisi.']);
    try{
      $pdo->prepare("INSERT INTO users(nama,username,password_hash,role,aktif) VALUES(?,?,?,?,1)")
        ->execute([$nama,$user,password_hash($pin,PASSWORD_DEFAULT),$role]);
    }catch(Throwable $e){ out(['error'=>'User itu sudah dipakai.']); }
    out(['ok'=>true,'id'=>(int)$pdo->lastInsertId()]);
  }
  if($action==='update_user' && $_SERVER['REQUEST_METHOD']==='POST'){
    $actor=require_perm($pdo,'akun'); $in=body(); $id=(int)($in['id']??0);
    $st=$pdo->prepare("SELECT * FROM users WHERE id=?"); $st->execute([$id]); $target=$st->fetch();
    if(!$target) out(['error'=>'User tidak ditemukan.']);
    $newRole=isset($in['role'])&&in_array($in['role'],['admin','cleaner'],true)?$in['role']:$target['role'];
    $newAktif=isset($in['aktif'])?($in['aktif']?1:0):(int)$target['aktif'];
    if((int)$actor['id']===$id && $actor['role']==='admin' && ($newRole!=='admin'||!$newAktif))
      out(['error'=>'Kamu tidak bisa menonaktifkan atau menurunkan admin kamu sendiri.']);
    if($target['role']==='admin' && (int)$target['aktif'] && ($newRole!=='admin'||!$newAktif)){
      $n=(int)$pdo->query("SELECT COUNT(*) c FROM users WHERE role='admin' AND aktif=1")->fetch()['c'];
      if($n<=1) out(['error'=>'Harus ada minimal 1 admin aktif.']);
    }
    if(isset($in['role'])||isset($in['aktif']))
      $pdo->prepare("UPDATE users SET role=?,aktif=? WHERE id=?")->execute([$newRole,$newAktif,$id]);
    if(!empty($in['pin'])){
      if(strlen((string)$in['pin'])<4) out(['error'=>'Password minimal 4 karakter.']);
      $pdo->prepare("UPDATE users SET password_hash=?,failed_attempts=0,locked_until=NULL,remember_token_hash=NULL,remember_expires=NULL WHERE id=?")
        ->execute([password_hash((string)$in['pin'],PASSWORD_DEFAULT),$id]);
    }
    out(['ok'=>true]);
  }
  if($action==='delete_user' && $_SERVER['REQUEST_METHOD']==='POST'){
    $actor=require_admin($pdo); $in=body(); $id=(int)($in['id']??0);
    if((int)$actor['id']===$id) out(['error'=>'Kamu tidak bisa menghapus akun kamu sendiri.']);
    $st=$pdo->prepare("SELECT * FROM users WHERE id=?"); $st->execute([$id]); $target=$st->fetch();
    if(!$target){ http_response_code(404); out(['error'=>'User tidak ditemukan.']); }
    if($target['role']==='admin' && (int)$target['aktif']){
      $n=(int)$pdo->query("SELECT COUNT(*) c FROM users WHERE role='admin' AND aktif=1")->fetch()['c'];
      if($n<=1) out(['error'=>'Harus ada minimal 1 admin aktif.']);
    }
    $pdo->beginTransaction();
    // Invoice tetap ada buat riwayat/rekap, nama cleaner snapshot di invoices.cleaner.
    $pdo->prepare("UPDATE invoices SET cleaner_id=NULL WHERE cleaner_id=?")->execute([$id]);
    try{ $pdo->prepare("UPDATE invoice_status_history SET user_id=NULL WHERE user_id=?")->execute([$id]); }catch(Throwable $e){}
    $pdo->prepare("DELETE FROM users WHERE id=?")->execute([$id]);
    $pdo->commit();
    out(['ok'=>true]);
  }
  if($action==='create_customer' && $_SERVER['REQUEST_METHOD']==='POST'){
    require_perm($pdo,'customer'); $in=body();
    $nama=trim($in['nama']??''); $alamat=trim($in['alamat']??'');
    $wa=preg_replace('/\D/','',$in['wa']??'');
    if(str_starts_with($wa,'0')) $wa='62'.substr($wa,1);
    elseif(str_starts_with($wa,'8')) $wa='62'.$wa;
    if(!$nama||strlen($wa)<10) out(['error'=>'Nama dan nomor WhatsApp wajib diisi.']);
    $st=$pdo->prepare("SELECT id FROM clients WHERE wa=?"); $st->execute([$wa]);
    if($st->fetch()) out(['error'=>'Nomor WhatsApp ini sudah dipakai customer lain.']);
    $pdo->prepare("INSERT INTO clients(nama,alamat,wa) VALUES(?,?,?)")->execute([$nama,$alamat,$wa]);
    out(['ok'=>true,'id'=>(int)$pdo->lastInsertId()]);
  }
  if($action==='update_customer' && $_SERVER['REQUEST_METHOD']==='POST'){
    require_perm($pdo,'customer'); $in=body(); $id=(int)($in['id']??0);
    $nama=trim($in['nama']??''); $alamat=trim($in['alamat']??'');
    $wa=preg_replace('/\D/','',$in['wa']??'');
    if(str_starts_with($wa,'0')) $wa='62'.substr($wa,1);
    elseif(str_starts_with($wa,'8')) $wa='62'.$wa;
    if(!$id||!$nama||strlen($wa)<10) out(['error'=>'Nama dan nomor WhatsApp wajib diisi.']);
    $st=$pdo->prepare("SELECT id FROM clients WHERE wa=? AND id<>?"); $st->execute([$wa,$id]);
    if($st->fetch()) out(['error'=>'Nomor WhatsApp ini sudah dipakai customer lain.']);
    $pdo->prepare("UPDATE clients SET nama=?,alamat=?,wa=? WHERE id=?")->execute([$nama,$alamat,$wa,$id]);
    out(['ok'=>true]);
  }
  if($action==='delete_customer' && $_SERVER['REQUEST_METHOD']==='POST'){
    require_admin($pdo); $in=body(); $id=(int)($in['id']??0);
    $st=$pdo->prepare("SELECT id,nama FROM clients WHERE id=?"); $st->execute([$id]); $client=$st->fetch();
    if(!$client){ http_response_code(404); out(['error'=>'Customer tidak ditemukan.']); }
    $pdo->beginTransaction();
    $st=$pdo->prepare("SELECT id FROM invoices WHERE client_id=?"); $st->execute([$id]);
    $invIds=array_map(fn($r)=>(int)$r['id'],$st->fetchAll());
    foreach($invIds as $iid){
      $pdo->prepare("DELETE FROM invoice_items WHERE invoice_id=?")->execute([$iid]);
      try{ $pdo->prepare("DELETE FROM invoice_status_history WHERE invoice_id=?")->execute([$iid]); }catch(Throwable $e){}
    }
    $pdo->prepare("DELETE FROM invoices WHERE client_id=?")->execute([$id]);
    $pdo->prepare("DELETE FROM clients WHERE id=?")->execute([$id]);
    $pdo->commit();
    out(['ok'=>true,'deleted_invoices'=>count($invIds)]);
  }
  if($action==='logs'){
    $u=require_admin($pdo);
    if(!can($pdo,$u,'log')){ http_response_code(403); out(['error'=>'Tidak ada hak akses ke menu ini.']); }
    $source=($_GET['source']??'dashboard')==='app'?'app':'dashboard';
    $st=$pdo->prepare("SELECT id,user_nama,user_role,source,action,detail,ip,user_agent,browser,device,location,lat,lon,created_at FROM activity_logs WHERE source=? ORDER BY id DESC LIMIT 500");
    $st->execute([$source]); $rows=$st->fetchAll(); $seen=[];
    foreach($rows as &$r){
      if(empty($r['location']) && !empty($r['ip']) && count($seen)<15){
        if(!isset($seen[$r['ip']])) $seen[$r['ip']]=ip_geo($pdo,$r['ip']);
        $g=$seen[$r['ip']];
        if(!empty($g['location'])){
          $r['location']=$g['location']; $r['lat']=$g['lat']; $r['lon']=$g['lon'];
          try{ $pdo->prepare("UPDATE activity_logs SET location=?,lat=?,lon=? WHERE ip=? AND (location IS NULL OR location='')")->execute([$g['location'],$g['lat'],$g['lon'],$r['ip']]); }catch(Throwable $e){}
        }
      }
    }
    out(['logs'=>$rows,'source'=>$source]);
  }
  if($action==='delete_category' && $_SERVER['REQUEST_METHOD']==='POST'){
    $u=require_admin($pdo);
    if(!can($pdo,$u,'hapus_kategori')){ http_response_code(403); out(['error'=>'Tidak ada hak akses hapus kategori.']); }
    $in=body(); $id=(int)($in['id']??0);
    $st=$pdo->prepare("SELECT * FROM categories WHERE id=?"); $st->execute([$id]); $cat=$st->fetch();
    if(!$cat){ http_response_code(404); out(['error'=>'Kategori tidak ditemukan.']); }
    $st=$pdo->prepare("SELECT COUNT(*) c FROM services WHERE kategori=?"); $st->execute([$cat['nama']]);
    if((int)$st->fetch()['c']>0) out(['error'=>'Kategori masih dipakai layanan. Pindahkan atau hapus layanannya dulu.']);
    $pdo->prepare("DELETE FROM categories WHERE id=?")->execute([$id]);
    out(['ok'=>true]);
  }
  // Kategori pricelist: daftar buat filter Buat + pilihan tambah item.
  if($action==='categories'){
    $all=($_GET['all']??'')==='1';
    if($all) require_perm($pdo,'pricelist'); else require_auth($pdo);
    $sql="SELECT c.id,c.nama,c.aktif,COUNT(s.id) jumlah_layanan FROM categories c
          LEFT JOIN services s ON s.kategori=c.nama"
          .($all?'':' WHERE c.aktif=1')." GROUP BY c.id ORDER BY c.nama";
    $rows=array_map(fn($r)=>['id'=>(int)$r['id'],'nama'=>$r['nama'],'aktif'=>(int)$r['aktif'],
      'jumlah_layanan'=>(int)$r['jumlah_layanan']],$pdo->query($sql)->fetchAll());
    out(['categories'=>$rows]);
  }
  if($action==='create_category' && $_SERVER['REQUEST_METHOD']==='POST'){
    require_perm($pdo,'pricelist'); $in=body(); $nama=trim($in['nama']??'');
    if(!$nama||mb_strlen($nama)>120) out(['error'=>'Nama kategori wajib valid.']);
    $st=$pdo->prepare("SELECT id,aktif FROM categories WHERE nama=?"); $st->execute([$nama]); $ex=$st->fetch();
    if($ex && (int)$ex['aktif']) out(['error'=>'Kategori itu sudah ada.']);
    if($ex){ $pdo->prepare("UPDATE categories SET aktif=1 WHERE id=?")->execute([$ex['id']]);
      out(['ok'=>true,'id'=>(int)$ex['id'],'diaktifkan_lagi'=>true]); }
    $pdo->prepare("INSERT INTO categories(nama,aktif) VALUES(?,1)")->execute([$nama]);
    out(['ok'=>true,'id'=>(int)$pdo->lastInsertId()]);
  }
  if($action==='update_category' && $_SERVER['REQUEST_METHOD']==='POST'){
    require_perm($pdo,'pricelist'); $in=body(); $id=(int)($in['id']??0);
    $st=$pdo->prepare("SELECT * FROM categories WHERE id=?"); $st->execute([$id]); $cat=$st->fetch();
    if(!$cat) out(['error'=>'Kategori tidak ditemukan.']);
    $pdo->beginTransaction();
    if(isset($in['nama'])){
      $nama=trim($in['nama']);
      if(!$nama||mb_strlen($nama)>120){ $pdo->rollBack(); out(['error'=>'Nama kategori wajib valid.']); }
      if($nama!==$cat['nama']){
        $st=$pdo->prepare("SELECT id FROM categories WHERE nama=? AND id<>?"); $st->execute([$nama,$id]);
        if($st->fetch()){ $pdo->rollBack(); out(['error'=>'Kategori itu sudah ada.']); }
        $pdo->prepare("UPDATE categories SET nama=? WHERE id=?")->execute([$nama,$id]);
        $pdo->prepare("UPDATE services SET kategori=? WHERE kategori=?")->execute([$nama,$cat['nama']]);
      }
    }
    if(isset($in['aktif']))
      $pdo->prepare("UPDATE categories SET aktif=? WHERE id=?")->execute([$in['aktif']?1:0,$id]);
    $pdo->commit();
    out(['ok'=>true]);
  }
  // Pricelist dinamis: CRUD khusus admin, cleaner 403.
  if($action==='services_all'){
    require_perm($pdo,'pricelist');
    out(['services'=>$pdo->query("SELECT * FROM services ORDER BY kategori,nama,treatment")->fetchAll()]);
  }
  if($action==='create_service' && $_SERVER['REQUEST_METHOD']==='POST'){
    require_perm($pdo,'pricelist'); $in=body();
    $kat=trim($in['kategori']??''); $nama=trim($in['nama']??''); $tr=trim($in['treatment']??''); $harga=(int)($in['harga']??0);
    if(!$kat||!$nama||!$tr||$harga<0) out(['error'=>'Kategori, nama, treatment, harga wajib valid.']);
    $insC=is_mysql($pdo)?'INSERT IGNORE':'INSERT OR IGNORE';
    $pdo->prepare("$insC INTO categories(nama,aktif) VALUES(?,1)")->execute([$kat]);
    $pdo->prepare("INSERT INTO services(kategori,nama,treatment,harga,aktif) VALUES(?,?,?,?,1)")->execute([$kat,$nama,$tr,$harga]);
    out(['ok'=>true,'id'=>(int)$pdo->lastInsertId()]);
  }
  if($action==='update_service' && $_SERVER['REQUEST_METHOD']==='POST'){
    require_perm($pdo,'pricelist'); $in=body(); $id=(int)($in['id']??0);
    if(!$id) out(['error'=>'Layanan tidak ditemukan.']);
    if(isset($in['kategori']) && trim($in['kategori'])!==''){
      $insC=is_mysql($pdo)?'INSERT IGNORE':'INSERT OR IGNORE';
      $pdo->prepare("$insC INTO categories(nama,aktif) VALUES(?,1)")->execute([trim($in['kategori'])]);
    }
    foreach(['kategori','nama','treatment'] as $f)
      if(isset($in[$f]) && trim($in[$f])!=='') $pdo->prepare("UPDATE services SET $f=? WHERE id=?")->execute([trim($in[$f]),$id]);
    if(isset($in['harga'])) $pdo->prepare("UPDATE services SET harga=? WHERE id=?")->execute([max(0,(int)$in['harga']),$id]);
    if(isset($in['aktif'])) $pdo->prepare("UPDATE services SET aktif=? WHERE id=?")->execute([$in['aktif']?1:0,$id]);
    out(['ok'=>true]);
  }
  // Semua endpoint di bawah wajib login.
  $me=require_auth($pdo);
  $need=['services'=>['buat','pricelist'],'create_invoice'=>['buat'],'cari_customer'=>['buat','customer'],
         'customers'=>['customer'],'customer_detail'=>['customer'],
         'invoice_pdf'=>['report','customer'],'invoice_detail'=>['report','customer'],'update_invoice_status'=>['report','customer'],
         'rekap'=>['report'],'chart'=>['report'],'clients'=>['akun'],'list'=>['report']];
  if(isset($need[$action])){
    $ok=false; foreach($need[$action] as $m) if(can($pdo,$me,$m)) $ok=true;
    if(!$ok){ http_response_code(403); out(['error'=>'Tidak ada hak akses ke menu ini.']); }
  }
  if($action==='services'){
    $svc=$pdo->query("SELECT s.* FROM services s LEFT JOIN categories c ON c.nama=s.kategori
      WHERE s.aktif=1 AND (c.id IS NULL OR c.aktif=1) ORDER BY s.id")->fetchAll();
    $cats=array_column($pdo->query("SELECT nama FROM categories WHERE aktif=1 ORDER BY nama")->fetchAll(),'nama');
    out(['services'=>$svc,'categories'=>$cats]);
  }
  // Autocomplete customer repeat order. Wajib login + hak menu Buat (di atas).
  // Nomor WA = identitas unik; nama/alamat cuma pembeda visual buat cleaner.
  // Data minimal: id, nama, alamat, wa, jumlah order, order terakhir. Maks 8 saran.
  if($action==='cari_customer'){
    $q=trim($_GET['q']??'');
    $digits=preg_replace('/\D/','',$q);
    $isNumber=$digits!=='' && strlen($digits)>=3 && strlen($digits)>=strlen($q)-2;
    if(!$isNumber && mb_strlen($q)<2) out(['customers'=>[]]);
    if($isNumber && strlen($digits)<3) out(['customers'=>[]]);
    $esc=fn($s)=>strtr($s,['!'=>'!!','%'=>'!%','_'=>'!_']);
    if($isNumber){
      $norm=$digits;
      if(str_starts_with($norm,'0')) $norm='62'.substr($norm,1);
      elseif(str_starts_with($norm,'8')) $norm='62'.$norm;
      $st=$pdo->prepare("SELECT c.id,c.nama,c.alamat,c.wa,COUNT(i.id) jumlah_order,MAX(i.created_at) terakhir_order
        FROM clients c LEFT JOIN invoices i ON i.client_id=c.id
        WHERE c.wa LIKE ? ESCAPE '!' OR c.wa LIKE ? ESCAPE '!'
        GROUP BY c.id ORDER BY terakhir_order DESC LIMIT 8");
      $st->execute(['%'.$esc($digits).'%','%'.$esc($norm).'%']);
    } else {
      $st=$pdo->prepare("SELECT c.id,c.nama,c.alamat,c.wa,COUNT(i.id) jumlah_order,MAX(i.created_at) terakhir_order
        FROM clients c LEFT JOIN invoices i ON i.client_id=c.id
        WHERE c.nama LIKE ? ESCAPE '!'
        GROUP BY c.id ORDER BY terakhir_order DESC LIMIT 8");
      $st->execute(['%'.$esc($q).'%']);
    }
    $rows=array_map(fn($r)=>['id'=>(int)$r['id'],'nama'=>$r['nama'],'alamat'=>$r['alamat'],'wa'=>$r['wa'],
      'jumlah_order'=>(int)$r['jumlah_order'],'terakhir_order'=>$r['terakhir_order']],$st->fetchAll());
    out(['customers'=>$rows]);
  }
  // Menu Customer: daftar customer pernah diinput. Wajib login + hak menu Customer.
  // Admin semua customer; cleaner hanya customer yang pernah dia invoice (agregat invoice sendiri).
  if($action==='customers'){
    $q=trim($_GET['q']??'');
    // Filter tanggal invoice + urutan pembayaran (permintaan Fahmi 26 Des 2026).
    // from/to format Y-m-d; agregat jumlah_order/total_belanja/terakhir_order ikut rentang.
    $from=trim($_GET['from']??''); $to=trim($_GET['to']??'');
    $validDate=fn($d)=>preg_match('/^\d{4}-\d{2}-\d{2}$/',$d) && strtotime($d)!==false;
    if($from!=='' && !$validDate($from)) $from='';
    if($to!=='' && !$validDate($to)) $to='';
    if($from!=='' && $to!=='' && $from>$to){ [$from,$to]=[$to,$from]; }
    $sort=$_GET['sort']??'terakhir';
    $orderBy=match($sort){
      'bayar_desc'=>'total_belanja DESC,terakhir_order DESC,c.nama',
      'bayar_asc'=>'total_belanja ASC,terakhir_order DESC,c.nama',
      default=>'terakhir_order DESC,c.nama',
    };
    $digits=preg_replace('/\D/','',$q);
    $esc=fn($x)=>strtr($x,['!'=>'!!','%'=>'!%','_'=>'!_']);
    $where=[]; $args=[];
    if($me['role']!=='admin'){ $where[]='i.cleaner_id=?'; $args[]=(int)$me['id']; }
    if($q!==''){
      if($digits!=='' && strlen($digits)>=3 && strlen($digits)>=strlen($q)-2){
        $norm=$digits;
        if(str_starts_with($norm,'0')) $norm='62'.substr($norm,1);
        elseif(str_starts_with($norm,'8')) $norm='62'.$norm;
        $where[]="(c.wa LIKE ? ESCAPE '!' OR c.wa LIKE ? ESCAPE '!')";
        $args[]='%'.$esc($digits).'%'; $args[]='%'.$esc($norm).'%';
      } else { $where[]="c.nama LIKE ? ESCAPE '!'"; $args[]='%'.$esc($q).'%'; }
    }
    $join=($me['role']==='admin' && $from==='' && $to==='')?'LEFT JOIN':'JOIN';
    $on='i.client_id=c.id';
    if($from!==''){ $on.=' AND DATE(i.created_at)>=?'; $args[]=$from; }
    if($to!==''){ $on.=' AND DATE(i.created_at)<=?'; $args[]=$to; }
    // args urutan: cleaner/q di WHERE, tanggal di ON harus duluan — susun ulang.
    $onArgs=[]; if($from!=='') $onArgs[]=$from; if($to!=='') $onArgs[]=$to;
    $whereArgs=array_slice($args,0,count($args)-count($onArgs));
    $sql="SELECT c.id,c.nama,c.alamat,c.wa,COUNT(i.id) jumlah_order,MAX(i.created_at) terakhir_order,
            COALESCE(SUM(i.total),0) total_belanja
          FROM clients c $join invoices i ON $on"
          .($where?' WHERE '.implode(' AND ',$where):'')
          ." GROUP BY c.id ORDER BY $orderBy LIMIT 500";
    $st=$pdo->prepare($sql); $st->execute(array_merge($onArgs,$whereArgs));
    $rows=array_map(fn($r)=>['id'=>(int)$r['id'],'nama'=>$r['nama'],'alamat'=>$r['alamat'],'wa'=>$r['wa'],
      'jumlah_order'=>(int)$r['jumlah_order'],'terakhir_order'=>$r['terakhir_order'],
      'total_belanja'=>(int)$r['total_belanja']],$st->fetchAll());
    out(['customers'=>$rows]);
  }
  if($action==='customer_detail'){
    $id=(int)($_GET['id']??0);
    $st=$pdo->prepare("SELECT id,nama,alamat,wa FROM clients WHERE id=?"); $st->execute([$id]);
    $client=$st->fetch();
    if(!$client){ http_response_code(404); out(['error'=>'Customer tidak ditemukan.']); }
    $sql="SELECT i.*,c.nama client_nama,c.alamat client_alamat,c.wa client_wa,COALESCE(u.nama,i.cleaner) cleaner_nama
          FROM invoices i JOIN clients c ON c.id=i.client_id LEFT JOIN users u ON u.id=i.cleaner_id
          WHERE i.client_id=?";
    if($me['role']!=='admin'){ $sql.=" AND i.cleaner_id=?"; $args=[$id,(int)$me['id']]; } else $args=[$id];
    $st=$pdo->prepare($sql." ORDER BY i.id DESC"); $st->execute($args);
    $invoices=$st->fetchAll();
    if($me['role']!=='admin' && !count($invoices)){ http_response_code(403); out(['error'=>'Bukan customer kamu.']); }
    $client['id']=(int)$client['id'];
    $client['jumlah_order']=count($invoices);
    $client['terakhir_order']=$invoices[0]['created_at']??null;
    $client['total_belanja']=array_sum(array_map(fn($r)=>(int)$r['total'],$invoices));
    out(['customer'=>$client,'invoices'=>$invoices]);
  }
  if($action==='create_invoice' && $_SERVER['REQUEST_METHOD']==='POST'){
    $in=json_decode(file_get_contents('php://input'),true);
    $nama=trim($in['client']['nama']??''); $alamat=trim($in['client']['alamat']??'');
    $wa=preg_replace('/\D/','',$in['client']['wa']??'');
    if(str_starts_with($wa,'0')) $wa='62'.substr($wa,1);
    elseif(str_starts_with($wa,'8')) $wa='62'.$wa;
    $items=$in['items']??[];
    if(!$nama||strlen($wa)<10||!count($items)) out(['error'=>'Nama, nomor WA valid, dan minimal 1 layanan wajib diisi.']);
    // Diskon persen per item dulu, lalu diskon persen invoice dari sisa.
    // Snapshot persen+nominal per item; subtotal item & invoice = sesudah diskon item.
    $subtotal=0; $diskonItemTotal=0; $itemsCalc=[];
    foreach($items as $it){
      // Qty desimal diterima: 13.2 maupun "13,2" (koma Indonesia).
      $qtyRaw=str_replace(',','.',trim((string)($it['qty']??'')));
      $qty=is_numeric($qtyRaw)?round((float)$qtyRaw,2):0;
      $harga=max(0,(int)($it['harga']??0));
      $namaItem=trim((string)($it['nama']??''));
      if($namaItem===''||mb_strlen($namaItem)>120||$qty<=0||$qty>10000||$harga>100000000)
        out(['error'=>'Ada item yang belum valid. Cek nama, qty, dan harganya ya.']);
      $satuan=trim((string)($it['satuan']??''));
      if($satuan==='m2') $satuan='m²';
      if(!in_array($satuan,['','pcs','m²'],true)) $satuan='';
      $pct=max(0,min(100,(int)($it['diskon_persen']??0)));
      $gross=(int)round($qty*$harga); $disc=(int)round($gross*$pct/100); $net=$gross-$disc;
      $subtotal+=$net; $diskonItemTotal+=$disc;
      $itemsCalc[]=['it'=>$it,'nama'=>$namaItem,'treatment'=>trim((string)($it['treatment']??''))?:'Custom',
        'qty'=>$qty,'satuan'=>$satuan,'harga'=>$harga,'pct'=>$pct,'disc'=>$disc,'net'=>$net];
    }
    if(isset($in['diskon_persen'])){
      $diskonPersen=max(0,min(100,(int)$in['diskon_persen']));
      $diskon=(int)round($subtotal*$diskonPersen/100);
    } else { // klien lama kirim nominal
      $diskon=max(0,min($subtotal,(int)($in['diskon']??0)));
      $diskonPersen=$subtotal>0?(int)round($diskon*100/$subtotal):0;
    }
    $total=$subtotal-$diskon;
    $pdo->beginTransaction();
    // Nomor sama = customer sama, pakai client existing, jangan dobel.
    // client_id dari autocomplete hanya dipakai kalau nomornya cocok persis.
    $client=null; $cidIn=(int)($in['client']['id']??0);
    if($cidIn){ $st=$pdo->prepare("SELECT id FROM clients WHERE id=? AND wa=?"); $st->execute([$cidIn,$wa]); $client=$st->fetch()?:null; }
    if(!$client){ $st=$pdo->prepare("SELECT id FROM clients WHERE wa=?"); $st->execute([$wa]); $client=$st->fetch()?:null; }
    $repeatKe=1;
    if($client){
      $cid=$client['id'];
      $st=$pdo->prepare("SELECT COUNT(*) c FROM invoices WHERE client_id=?"); $st->execute([$cid]);
      $repeatKe=(int)$st->fetch()['c']+1;
      $pdo->prepare("UPDATE clients SET nama=?,alamat=? WHERE id=?")->execute([$nama,$alamat,$cid]);
    }
    else { $pdo->prepare("INSERT INTO clients(nama,alamat,wa) VALUES(?,?,?)")->execute([$nama,$alamat,$wa]); $cid=$pdo->lastInsertId(); }
    $nomor='INV-'.date('Ymd').'-'.str_pad((string)random_int(1,9999),4,'0',STR_PAD_LEFT);
    $metode=$in['metode_bayar']??'';
    $status=$in['status_bayar']??'Lunas';
    $pay=$metode==='Transfer'?pembayaran_info($pdo):['bank'=>'','nomor'=>'','nama'=>'','terisi'=>false];
    $pdo->prepare("INSERT INTO invoices(nomor,client_id,cleaner,cleaner_id,subtotal,diskon,diskon_persen,diskon_item_total,total,status_bayar,metode_bayar,catatan,rekening_bank,rekening_nomor,rekening_nama) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)")
      ->execute([$nomor,$cid,$me['nama'],(int)$me['id'],$subtotal,$diskon,$diskonPersen,$diskonItemTotal,$total,$status,$metode,trim($in['catatan']??''),$pay['bank'],$pay['nomor'],$pay['nama']]);
    $iid=$pdo->lastInsertId();
    $st=$pdo->prepare("INSERT INTO invoice_items(invoice_id,service_id,nama,treatment,qty,satuan,harga,subtotal,diskon_persen,diskon_nominal) VALUES(?,?,?,?,?,?,?,?,?,?)");
    foreach($itemsCalc as $c) $st->execute([$iid,!empty($c['it']['service_id'])?(int)$c['it']['service_id']:null,$c['nama'],$c['treatment'],$c['qty'],$c['satuan'],$c['harga'],$c['net'],$c['pct'],$c['disc']]);
    $pdo->commit();
    // PDF tidak disimpan di server; dibuat on-demand dari data DB saat kirim (action=invoice_pdf).
    out(['id'=>(int)$iid,'nomor'=>$nomor,'subtotal'=>$subtotal,'diskon'=>$diskon,'diskon_persen'=>$diskonPersen,'diskon_item_total'=>$diskonItemTotal,'total'=>$total,'wa'=>$wa,'client_id'=>(int)$cid,'order_ke'=>$repeatKe,'pembayaran'=>$pay]);
  }
  if($action==='invoice_detail'){
    $id=(int)($_GET['id']??0);
    $st=$pdo->prepare("SELECT cleaner_id FROM invoices WHERE id=?"); $st->execute([$id]); $row=$st->fetch();
    if(!$row){ http_response_code(404); out(['error'=>'Invoice tidak ditemukan.']); }
    if($me['role']!=='admin' && (int)$row['cleaner_id']!==(int)$me['id']){ http_response_code(403); out(['error'=>'Bukan invoice kamu.']); }
    $d=get_invoice($pdo,$id); $d['pembayaran']=pembayaran_invoice($pdo,$d['invoice']); $d['history']=status_history($pdo,$id); out($d);
  }
  // Ubah status pembayaran invoice yang sama (bukan invoice baru). Cleaner hanya
  // invoice sendiri, admin semua. History tercatat, bukti TF tidak disimpan.
  if($action==='update_invoice_status' && $_SERVER['REQUEST_METHOD']==='POST'){
    $in=body(); $id=(int)($in['id']??0); $baru=trim((string)($in['status_bayar']??''));
    if(!in_array($baru,['Lunas','DP','Belum Bayar'],true)){ http_response_code(400); out(['error'=>'Status pembayaran tidak dikenal.']); }
    $st=$pdo->prepare("SELECT id,nomor,cleaner_id,status_bayar FROM invoices WHERE id=?"); $st->execute([$id]); $row=$st->fetch();
    if(!$row){ http_response_code(404); out(['error'=>'Invoice tidak ditemukan.']); }
    if($me['role']!=='admin' && (int)$row['cleaner_id']!==(int)$me['id']){ http_response_code(403); out(['error'=>'Bukan invoice kamu.']); }
    $dari=(string)$row['status_bayar'];
    if($dari!==$baru){
      $pdo->beginTransaction();
      $pdo->prepare("UPDATE invoices SET status_bayar=? WHERE id=?")->execute([$baru,$id]);
      $pdo->prepare("INSERT INTO invoice_status_history(invoice_id,user_id,user_nama,user_role,status_dari,status_ke) VALUES(?,?,?,?,?,?)")
        ->execute([$id,(int)$me['id'],$me['nama'],$me['role'],$dari,$baru]);
      $pdo->commit();
    }
    $d=get_invoice($pdo,$id); $d['pembayaran']=pembayaran_invoice($pdo,$d['invoice']);
    $d['history']=status_history($pdo,$id); $d['ok']=true; out($d);
  }
  if($action==='invoice_pdf'){
    $nomor=$_GET['nomor']??'';
    $st=$pdo->prepare("SELECT id,cleaner_id FROM invoices WHERE nomor=?"); $st->execute([$nomor]); $row=$st->fetch();
    if(!$row){ http_response_code(404); out(['error'=>'Invoice tidak ditemukan.']); }
    if($me['role']!=='admin' && (int)$row['cleaner_id']!==(int)$me['id']){ http_response_code(403); out(['error'=>'Bukan invoice kamu.']); }
    $inv=get_invoice($pdo,$row['id']);
    $pay=pembayaran_invoice($pdo,$inv['invoice']);
    $inv['invoice']['rekening_bank']=$pay['bank']; $inv['invoice']['rekening_nomor']=$pay['nomor']; $inv['invoice']['rekening_nama']=$pay['nama'];
    // Logo PDF 200px JPEG flattened di warna header (pdf_lib $dark): embed DCT langsung, tanpa decode PNG 600px per piksel tiap generate. Kalau warna header berubah, buat ulang logo-pdf.jpg dari logo-hd.png.
    $pdf=invoice_pdf($inv['invoice'],$inv['items'],__DIR__.'/../public/icons/logo-pdf.jpg');
    header('Content-Type: application/pdf');
    $filename=invoice_filename($inv['invoice']);
    header('Content-Disposition: attachment; filename="'.$filename.'"; filename*=UTF-8\'\''.rawurlencode($filename));
    header('Content-Length: '.strlen($pdf));
    echo $pdf; exit;
  }
  if($action==='list'){
    $periode=$_GET['periode']??'';
    if($periode!=='' && !in_array($periode,['hari_ini','minggu_ini','bulan_ini','tahun_ini'],true)){
      http_response_code(400); out(['error'=>'Periode tidak dikenal.']);
    }
    $sql="SELECT i.*,c.nama client_nama,c.alamat client_alamat,c.wa client_wa,COALESCE(u.nama,i.cleaner) cleaner_nama FROM invoices i JOIN clients c ON c.id=i.client_id LEFT JOIN users u ON u.id=i.cleaner_id";
    if($me['role']!=='admin'){ $st=$pdo->prepare($sql." WHERE i.cleaner_id=? ORDER BY i.id DESC"); $st->execute([$me['id']]); }
    else $st=$pdo->query($sql." ORDER BY i.id DESC");
    $rows=$st->fetchAll();
    foreach($rows as &$r){ unset($r['pengirim_bank'],$r['pengirim_nomor'],$r['pengirim_nama']); } unset($r);
    if($periode!=='') $rows=array_values(array_filter($rows,fn($r)=>in_periode($r['created_at'],$periode)));
    out(['periode'=>$periode,'invoices'=>array_slice($rows,0,$periode===''?100:500)]);
  }
  // Hapus invoice hard delete khusus admin (invalidkan data testing). Client tidak ikut terhapus.
  if($action==='delete_invoice' && $_SERVER['REQUEST_METHOD']==='POST'){
    require_admin($pdo); $in=body(); $id=(int)($in['id']??0);
    $st=$pdo->prepare("SELECT id,nomor,total FROM invoices WHERE id=?"); $st->execute([$id]); $row=$st->fetch();
    if(!$row){ http_response_code(404); out(['error'=>'Invoice tidak ditemukan.']); }
    $pdo->beginTransaction();
    $pdo->prepare("DELETE FROM invoice_items WHERE invoice_id=?")->execute([$id]);
    try{ $pdo->prepare("DELETE FROM invoice_status_history WHERE invoice_id=?")->execute([$id]); }catch(Throwable $e){}
    $pdo->prepare("DELETE FROM invoices WHERE id=?")->execute([$id]);
    $pdo->commit();
    out(['ok'=>true,'deleted'=>$row['nomor']]);
  }
  if($action==='clients'){
    out(['clients'=>$pdo->query("SELECT c.*,COUNT(i.id) transaksi,COALESCE(SUM(i.total),0) total_belanja FROM clients c LEFT JOIN invoices i ON i.client_id=c.id GROUP BY c.id ORDER BY c.nama")->fetchAll()]);
  }
  if($action==='rekap'){
    $rekap=['hari_ini'=>['n'=>0,'total'=>0],'minggu_ini'=>['n'=>0,'total'=>0],
            'bulan_ini'=>['n'=>0,'total'=>0],'tahun_ini'=>['n'=>0,'total'=>0]];
    $rq=$me['role']==='admin'?$pdo->query("SELECT total,created_at FROM invoices"):$pdo->prepare("SELECT total,created_at FROM invoices WHERE cleaner_id=?");
    if($me['role']!=='admin') $rq->execute([$me['id']]);
    foreach($rq->fetchAll() as $r)
      foreach(array_keys($rekap) as $p)
        if(in_periode($r['created_at'],$p)){ $rekap[$p]['n']++; $rekap[$p]['total']+=(int)$r['total']; }
    out($rekap);
  }
  // Agregat chart dashboard: tren, top layanan, status, cleaner teratas, belum lunas.
  // Filter periode: hari_ini|minggu_ini|bulan_ini|tahun_ini|custom(from,to). Legacy days=14|30.
  if($action==='chart'){
    $periode=$_GET['periode']??'';
    $validDate=fn($d)=>preg_match('/^\d{4}-\d{2}-\d{2}$/',$d) && strtotime($d)!==false;
    if($periode==='hari_ini'){ $dari=$sampai=date('Y-m-d'); }
    elseif($periode==='minggu_ini'){ $dari=date('Y-m-d',strtotime('-'.((int)date('N')-1).' days')); $sampai=date('Y-m-d',strtotime('+'.(7-(int)date('N')).' days')); }
    elseif($periode==='bulan_ini'){ $dari=date('Y-m-01'); $sampai=date('Y-m-t'); }
    elseif($periode==='tahun_ini'){ $dari=date('Y-01-01'); $sampai=date('Y-12-31'); }
    elseif($periode==='custom'){
      $dari=trim($_GET['from']??''); $sampai=trim($_GET['to']??'');
      if(!$validDate($dari)||!$validDate($sampai)){ http_response_code(400); out(['error'=>'Tanggal custom tidak valid.']); }
      if($dari>$sampai) [$dari,$sampai]=[$sampai,$dari];
    } else {
      $days=(int)($_GET['days']??30); if(!in_array($days,[14,30],true)) $days=30;
      $dari=date('Y-m-d',strtotime('-'.($days-1).' days')); $sampai=date('Y-m-d'); $periode='custom';
    }
    $scope=$me['role']==='admin'?'':' AND i.cleaner_id='.(int)$me['id'];
    $inv=$pdo->query("SELECT i.id,i.nomor,i.total,i.created_at,i.status_bayar,i.metode_bayar,c.nama client_nama,COALESCE(u.nama,i.cleaner) cleaner_nama
      FROM invoices i JOIN clients c ON c.id=i.client_id LEFT JOIN users u ON u.id=i.cleaner_id
      WHERE substr(i.created_at,1,10)>='$dari' AND substr(i.created_at,1,10)<='$sampai'$scope ORDER BY i.id DESC")->fetchAll();
    // Tren: harian bila <=62 hari, bulanan bila lebih panjang (tahun/custom panjang).
    $span=(int)((strtotime($sampai)-strtotime($dari))/86400)+1;
    $tren=[]; $bulanan=$span>62;
    if($bulanan){
      $cur=strtotime(substr($dari,0,7).'-01'); $end=strtotime(substr($sampai,0,7).'-01');
      while($cur<=$end){ $k=date('Y-m',$cur); $tren[$k]=['tanggal'=>$k.'-01','label'=>date('M Y',$cur),'total'=>0,'n'=>0]; $cur=strtotime('+1 month',$cur); }
    } else {
      for($t=strtotime($dari);$t<=strtotime($sampai);$t+=86400){ $d=date('Y-m-d',$t); $tren[$d]=['tanggal'=>$d,'total'=>0,'n'=>0]; }
    }
    $status=[]; $cleaner=[]; $belum=[]; $income=0;
    foreach($inv as $r){
      $income+=(int)$r['total'];
      $k=$bulanan?substr($r['created_at'],0,7):substr($r['created_at'],0,10);
      if(isset($tren[$k])){ $tren[$k]['total']+=(int)$r['total']; $tren[$k]['n']++; }
      $st=$r['status_bayar']?:'-';
      $status[$st]??=['status'=>$st,'n'=>0,'total'=>0];
      $status[$st]['n']++; $status[$st]['total']+=(int)$r['total'];
      $cn=$r['cleaner_nama']?:'-';
      $cleaner[$cn]??=['nama'=>$cn,'n'=>0,'total'=>0];
      $cleaner[$cn]['n']++; $cleaner[$cn]['total']+=(int)$r['total'];
      if(strcasecmp((string)$r['status_bayar'],'Lunas')!==0)
        $belum[]=['id'=>(int)$r['id'],'nomor'=>$r['nomor'],'client_nama'=>$r['client_nama'],
          'cleaner_nama'=>$r['cleaner_nama'],'status_bayar'=>$r['status_bayar'],
          'metode_bayar'=>$r['metode_bayar'],'total'=>(int)$r['total'],'created_at'=>$r['created_at']];
    }
    $items=$pdo->query("SELECT it.invoice_id,it.nama,it.treatment,it.qty,it.satuan,it.subtotal FROM invoice_items it
      JOIN invoices i ON i.id=it.invoice_id WHERE substr(i.created_at,1,10)>='$dari' AND substr(i.created_at,1,10)<='$sampai'$scope")->fetchAll();
    $top=[];
    foreach($items as $r){
      $k=$r['nama'].'|'.$r['treatment'];
      $top[$k]??=['nama'=>$r['nama'],'treatment'=>$r['treatment'],'qty'=>0,'orders'=>0,'satuan'=>$r['satuan']??'','total'=>0,'_inv'=>[]];
      $top[$k]['qty']=round($top[$k]['qty']+(float)$r['qty'],2); $top[$k]['total']+=(int)$r['subtotal'];
      $top[$k]['_inv'][(int)$r['invoice_id']]=true;
    }
    foreach($top as &$t){ $t['orders']=count($t['_inv']); $t['invoice_ids']=array_keys($t['_inv']); unset($t['_inv']); } unset($t);
    $top=array_values($top);
    $topByQty=$top; usort($topByQty,fn($a,$b)=>($b['qty']<=>$a['qty'])?:($b['total']<=>$a['total']));
    usort($top,fn($a,$b)=>$b['total']<=>$a['total']);
    $cleaner=array_values($cleaner); usort($cleaner,fn($a,$b)=>$b['total']<=>$a['total']);
    $status=array_values($status); usort($status,fn($a,$b)=>$b['n']<=>$a['n']);
    out(['periode'=>$periode,'dari'=>$dari,'sampai'=>$sampai,'income'=>$income,'invoice_n'=>count($inv),
         'tren'=>array_values($tren),'tren_bulanan'=>$bulanan,
         'top_layanan'=>array_slice($top,0,10),'top_layanan_semua'=>$topByQty,
         'status'=>$status,'belum_lunas'=>$belum,
         'cleaner_top'=>$me['role']==='admin'?$cleaner:[]]);
  }
  out(['error'=>'Action tidak dikenal.']);
}catch(Throwable $e){
  error_log('AtharClean API: '.$e->getMessage());
  // Error server juga masuk Log Aplikasi/Dashboard, bukan cuma error_log hosting.
  if(isset($pdo)&&$pdo){ try{ $actor=current_user($pdo); }catch(Throwable $x){ $actor=null; }
    log_activity($pdo,$actor,'server_error','Error server saat '.($action?:'?').': '.get_class($e).' '.mb_substr($e->getMessage(),0,160)); }
  http_response_code(500); out(['error'=>'Gagal memuat, coba lagi.']);
}

function status_history($pdo,$id){
  try{ $st=$pdo->prepare("SELECT user_nama,user_role,status_dari,status_ke,created_at FROM invoice_status_history WHERE invoice_id=? ORDER BY id DESC");
    $st->execute([$id]); return $st->fetchAll(); }catch(Throwable $e){ return []; }
}
function get_invoice($pdo,$id){
  $st=$pdo->prepare("SELECT i.*,c.nama client_nama,c.alamat client_alamat,c.wa client_wa FROM invoices i JOIN clients c ON c.id=i.client_id WHERE i.id=?");
  $st->execute([$id]); $inv=$st->fetch();
  if($inv) unset($inv['pengirim_bank'],$inv['pengirim_nomor'],$inv['pengirim_nama']);
  $st=$pdo->prepare("SELECT * FROM invoice_items WHERE invoice_id=?"); $st->execute([$id]);
  $items=$st->fetchAll();
  foreach($items as &$it){ $q=(float)$it['qty']; $it['qty']=$q==floor($q)?(int)$q:$q; $it['satuan']=$it['satuan']??''; }
  return ['invoice'=>$inv,'items'=>$items];
}
