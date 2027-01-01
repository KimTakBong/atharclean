package id.atharclean.invoice

import android.app.Activity
import android.app.Dialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.pm.PackageManager
import android.os.Build
import android.content.Intent
import android.content.res.Configuration
import android.provider.Settings
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.view.View
import android.view.ViewGroup
import android.widget.*
import com.google.firebase.messaging.FirebaseMessaging
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.NumberFormat
import java.util.Locale
import kotlin.concurrent.thread

// AtharClean Invoice NATIVE. Data dinamis dari app.atharclean.id, tanpa WebView.
class MainActivity : Activity() {
    val BASE = "https://app.atharclean.id/api/api.php"
    // Tema terang/gelap: semua warna dinamis dari `dark`, tersimpan di HP.
    var dark = false
    // Gelap = abu-abu netral, biru hanya aksen (tombol utama, menu aktif, highlight).
    val BLUE get() = Color.parseColor(if (dark) "#7ab8f5" else "#1565c0")
    val DARK get() = Color.parseColor(if (dark) "#e8e8e8" else "#0d3f7d")
    val SOFT get() = Color.parseColor(if (dark) "#2b2b2b" else "#eaf3fd")
    val BG get() = Color.parseColor(if (dark) "#121212" else "#f4f7fb")
    val INK get() = Color.parseColor(if (dark) "#f2f2f2" else "#16283c")
    val MUTED get() = Color.parseColor(if (dark) "#ababab" else "#5b7186")
    val SURFACE get() = Color.parseColor(if (dark) "#1e1e1e" else "#ffffff")
    val BORDER get() = Color.parseColor(if (dark) "#3a3a3a" else "#d3e2f2")
    val ERR get() = Color.parseColor(if (dark) "#ff8a80" else "#c62828")
    val WA = Color.parseColor("#0b6b34") // hijau WA + teks putih tetap di dua tema
    fun temaPilihan() = prefs().getString("tema", "sistem") ?: "sistem"
    fun sistemGelap(config: Configuration = resources.configuration) =
        (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    fun resolveDark(config: Configuration = resources.configuration) {
        dark = when (temaPilihan()) {
            "gelap" -> true
            "terang" -> false
            else -> sistemGelap(config) // "sistem" = Ikut HP
        }
        window.statusBarColor = BG; window.navigationBarColor = BG
        // Ikon status/nav bar ikut tema biar tetap terbaca.
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = if (dark) 0
            else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    }
    // Terapkan tema ke layar yang sedang tampil, tanpa restart aplikasi.
    fun terapkanTema() {
        resolveDark()
        if (!::root.isInitialized) return
        root.setBackgroundColor(BG)
        if (me != null) showShell(tab) else showLogin()
    }

    // ---------- BAHASA Indonesia / English, tersimpan di HP ----------
    var lang = "id"
    // Force update: overlay wajib tidak bisa ditutup, banner lembut bisa nanti.
    // Kunci itu STATE, bukan cuma view: sekali wajib terdeteksi, terkunci
    // permanen sampai update. Render login/Buat tidak boleh menghapusnya.
    var forceOverlay: View? = null
    var forceLocked = false
    var forceVerName = ""; var forceCatatan = ""; var forceApkUrl = ""
    var softBanner: View? = null
    var updateCheckRunning = false
    var lastUpdateCheckAt = 0L
    fun en() = lang == "en"
    val TR: Map<String, String> = mapOf(
        "Batal" to "Cancel",
        "Gagal memuat, coba lagi." to "Failed to load, please try again.",
        "Memuat aplikasi…" to "Loading app…",
        "Gagal muat pricelist" to "Failed to load pricelist",
        "Invoice cleaner — masuk dulu ya" to "Cleaner invoice — please sign in first",
        "Masuk" to "Sign in",
        "User (username atau email)" to "User (username or email)",
        "Ingat saya di HP ini" to "Remember me on this phone",
        "Memproses…" to "Processing…",
        "Login gagal" to "Sign-in failed",
        "Keluar" to "Sign out",
        "Kirim ke WhatsApp" to "Send to WhatsApp",
        "Buat Invoice" to "Create Invoice",
        "Report" to "Report",
        "Diskon %" to "Discount %",
        "Diskon item" to "Item discount",
        "Diskon invoice (%)" to "Invoice discount (%)",
        "Diskon invoice" to "Invoice discount",
        "Total diskon item" to "Total item discount",
        "Tanpa diskon" to "No discount",
        "Persen diskon (0-100)" to "Discount percent (0-100)",
        "Diskon harus 0 sampai 100 persen." to "Discount must be between 0 and 100 percent.",
        "Semua invoice" to "All invoices",
        "Ringkasan periode + semua invoice. Tap kartu periode buat filter daftarnya." to "Period summary + all invoices. Tap a period card to filter the list.",
        "Report ini hanya invoice kamu sendiri." to "This report only includes your own invoices.",
        "Memuat report…" to "Loading report…",
        "Tarik ke bawah buat refresh" to "Pull down to refresh",
        "Memperbarui…" to "Refreshing…",
        "Kategori pricelist" to "Pricelist categories",
        "Item Pricelist" to "Pricelist Items",
        "Kategori dan item pricelist dipisah biar jelas. Ubah di sini, cleaner langsung lihat harga baru." to "Categories and pricelist items are separated to keep things clear. Edit here and cleaners see the new prices right away.",
        "Item pricelist: layanan dan harganya." to "Pricelist items: services and their prices.",
        "Kategori pricelist: kelompok layanannya." to "Pricelist categories: the service groups.",
        "*Matras divakum sisi atas + 4 sisi samping. Vakum bolak balik tambah setengah harga normal." to "*Mattresses are vacuumed on top + 4 sides. Both-sides vacuuming adds half the normal price.",
        "Item tidak ditemukan." to "No items found.",
        "Belum ada kategori. Tap + Tambah kategori." to "No categories yet. Tap + Add category.",
        "+ Tambah kategori" to "+ Add category",
        "Tambah kategori" to "Add category",
        "Nama kategori" to "Category name",
        "Ubah nama kategori" to "Rename category",
        "Kategori tersimpan" to "Category saved",
        "Kategori itu sudah ada." to "That category already exists.",
        "Kategori tidak ditemukan." to "Category not found.",
        "Nama kategori wajib valid." to "Category name must be valid.",
        "Buat" to "Create",
        "Riwayat" to "History",
        "Rekap" to "Summary",
        "Akun" to "Account",
        "Akun kamu belum diberi hak akses menu apa pun. Hubungi admin ya." to "Your account has no menu access yet. Please contact the admin.",
        "Tidak ada hak akses ke menu ini" to "You do not have access to this menu",
        "Kategori" to "Category",
        "1. Pilih layanan" to "1. Choose services",
        "Cari layanan…" to "Search services…",
        "Memuat layanan…" to "Loading services…",
        "Layanan belum termuat. Cek koneksi ya." to "Services not loaded yet. Check your connection.",
        "Muat ulang layanan" to "Reload services",
        "Di keranjang" to "In cart",
        "+ Tambah" to "+ Add",
        "+ Item custom" to "+ Custom item",
        "Item custom" to "Custom item",
        "Tambah item custom" to "Add custom item",
        "Ubah item custom" to "Edit custom item",
        "Nama item (mis. Cuci karpet masjid)" to "Item name (e.g. Mosque carpet cleaning)",
        "Harga satuan (Rp)" to "Unit price (Rp)",
        "Qty (boleh desimal, mis. 13,2)" to "Qty (decimals allowed, e.g. 13.2)",
        "Ukuran (m²)" to "Area (m²)",
        "Ubah ukuran" to "Change area",
        "Hapus" to "Remove",
        "Ubah" to "Edit",
        "per m²" to "per m²",
        "Nama item wajib diisi." to "Item name is required.",
        "Harga satuan harus angka lebih dari 0." to "Unit price must be a number above 0.",
        "Qty harus angka lebih dari 0, mis. 13,2." to "Qty must be a number above 0, e.g. 13.2.",
        "Ukuran harus angka lebih dari 0, mis. 13,2." to "Area must be a number above 0, e.g. 13.2.",
        "Tidak ada layanan cocok." to "No matching services.",
        "Semua kategori" to "All categories",
        "Pilih kategori" to "Choose category",
        "Tutup" to "Close",
        "Selanjutnya: data customer & pembayaran" to "Next: customer details & payment",
        "Klik Buat Invoice di bawah, nanti muncul popup step by step: 1 Data Customer, 2 Pembayaran, 3 Kirim." to "Tap Send to WhatsApp below and a step-by-step popup appears: 1 Customer Details, 2 Payment, 3 Send.",
        "Isi nama dan nomor WA dulu ya" to "Please fill in the name and WhatsApp number first",
        "Aplikasi kontak tidak ditemukan" to "Contacts app not found",
        "belum pernah order" to "never ordered",
        "1\nData Customer" to "1\nCustomer Details",
        "2\nPembayaran" to "2\nPayment",
        "3\nKirim" to "3\nSend",
        "✓\nData Customer" to "✓\nCustomer Details",
        "✓\nPembayaran" to "✓\nPayment",
        "✓\nKirim" to "✓\nSend",
        "Info rekening belum diisi admin. Admin isi di Setting, Rekening pembayaran." to "Bank account info has not been filled in by the admin yet. Admin can add it in Settings, Payment account.",
        "Pembayaran via Transfer" to "Payment by bank transfer",
        "Pilih minimal 1 layanan dulu ya" to "Please choose at least 1 service first",
        "Kirim invoice" to "Send invoice",
        "Data customer" to "Customer details",
        "Customer-nya baru, atau sudah pernah order?" to "Is this a new customer, or have they ordered before?",
        "Customer Baru" to "New Customer",
        "Belum pernah order. Isi nama, alamat, nomor WA." to "Never ordered. Fill in name, address, WhatsApp number.",
        "Customer Lama" to "Existing Customer",
        "Sudah pernah order. Cari nama atau nomornya." to "Has ordered before. Search by name or number.",
        "Alamat (boleh diubah kalau pindah)" to "Address (can be changed if they moved)",
        "Alamat customer" to "Customer address",
        "Ganti customer" to "Change customer",
        "Lanjut ke Pembayaran" to "Continue to Payment",
        "Cari customer lama" to "Find existing customer",
        "Ketik nama atau nomor WhatsApp-nya, lalu tap customer yang benar. Nama sama dibedakan nomor, alamat, dan order terakhir." to "Type their name or WhatsApp number, then tap the right customer. Same names are told apart by number, address, and last order.",
        "Cari nama atau nomor customer…" to "Search customer name or number…",
        "Ketik minimal 2 huruf nama atau 3 digit nomor." to "Type at least 2 letters of the name or 3 digits of the number.",
        "Mencari customer…" to "Searching customers…",
        "Gagal mencari customer, coba lagi ya." to "Failed to search customers, please try again.",
        "Customer tidak ketemu. Cek nama/nomornya, atau kalau memang belum pernah order pilih Customer Baru di atas." to "Customer not found. Check the name/number, or if they have never ordered, choose New Customer above.",
        "Ini Customer Baru" to "This is a New Customer",
        "Pilih customer lama dulu dari hasil pencarian ya." to "Please pick an existing customer from the search results first.",
        "Customer baru: isi nomor WhatsApp dulu, kami cek terdaftar atau belum." to "New customer: enter the WhatsApp number first, we check whether it is registered.",
        "Mengecek nomor…" to "Checking number…",
        "Nomor belum terdaftar. Lanjut isi nama dan alamat ya." to "Number not registered yet. Continue with name and address.",
        "Pakai Customer Lama" to "Use Existing Customer",
        "Nama customer *" to "Customer name *",
        "Alamat (boleh kosong)" to "Address (optional)",
        "Nomor WhatsApp * (08…)" to "WhatsApp number * (08…)",
        "Simpan sebagai kontak HP" to "Save as phone contact",
        "Pindah ke Customer Lama" to "Switch to Existing Customer",
        "✓ Sudah tersimpan • Customer repeat" to "✓ Already saved • Repeat customer",
        "Biar pas kirim PDF ke WhatsApp tinggal pilih nama kontaknya." to "So when sending the PDF to WhatsApp you just pick the contact name.",
        "Nama customer wajib diisi." to "Customer name is required.",
        "Wajib diisi" to "Required",
        "Nomor WhatsApp belum valid. Contoh: 081234567890" to "WhatsApp number is not valid. Example: 081234567890",
        "Nomor belum valid" to "Invalid number",
        "Pilih Customer Baru atau Customer Lama dulu ya, biar datanya tidak dobel." to "Please choose New Customer or Existing Customer first, so the data is not duplicated.",
        "Pilih Customer Baru atau Customer Lama dulu ya." to "Please choose New Customer or Existing Customer first.",
        "Pembayaran" to "Payment",
        "Diskon (Rp, boleh kosong)" to "Discount (Rp, optional)",
        "Belum Bayar" to "Unpaid",
        "Lunas" to "Paid",
        "Tunai" to "Cash",
        "Lainnya" to "Other",
        "DP" to "Down payment",
        "Catatan (boleh kosong)" to "Notes (optional)",
        "Status bayar" to "Payment status",
        "Metode bayar" to "Payment method",
        "Kembali" to "Back",
        "Lanjut ke Ringkasan" to "Continue to Summary",
        "Diskon harus angka." to "Discount must be a number.",
        "Harus angka" to "Must be a number",
        "Terlalu besar" to "Too large",
        "Ringkasan, cek dulu ya" to "Summary, please check first",
        "Mengirim…" to "Sending…",
        "Gagal simpan invoice, coba lagi ya" to "Failed to save invoice, please try again",
        "PDF gagal dibuat" to "Failed to create PDF",
        "Lihat Invoice" to "View Invoice",
        "Kirim ulang PDF" to "Resend PDF",
        "Tandai Lunas" to "Mark as Paid",
        "Invoice ini ditandai lunas?" to "Mark this invoice as paid?",
        "Ya, tandai lunas" to "Yes, mark paid",
        "Status pembayaran diubah jadi Lunas. Kirim ulang PDF ke customer?" to "Payment status changed to Paid. Resend the PDF to the customer?",
        "Invoice ditandai lunas" to "Invoice marked as paid",
        "Gagal ubah status, coba lagi" to "Failed to update status, try again",
        "Ditagihkan kepada:" to "Billed to:",
        "Cleaner:" to "Cleaner:",
        "Status bayar:" to "Payment status:",
        "Layanan" to "Service",
        "Harga" to "Price",
        "Memuat item invoice…" to "Loading invoice items…",
        "Diskon" to "Discount",
        "Terima kasih sudah mempercayakan kebersihan rumah Anda ke AtharClean." to "Thank you for trusting AtharClean with your home cleaning.",
        "Rating Google 4,9 dari 216 review. Tanpa biaya transport, bayar setelah selesai." to "Google rating 4.9 from 216 reviews. No transport fee, pay after completion.",
        "Item invoice gagal dimuat. Coba tutup lalu buka lagi ya." to "Invoice items failed to load. Close and reopen to try again.",
        "Tidak ada item." to "No items.",
        "Hapus Invoice" to "Delete Invoice",
        "Hapus invoice ini?" to "Delete this invoice?",
        "Ya, hapus permanen" to "Yes, delete permanently",
        "Gagal hapus invoice" to "Failed to delete invoice",
        "Riwayat invoice" to "Invoice history",
        "Memuat riwayat invoice…" to "Loading invoice history…",
        "Gagal muat" to "Failed to load",
        "Belum ada invoice." to "No invoices yet.",
        "Hari ini" to "Today",
        "Minggu ini" to "This week",
        "Bulan ini" to "This month",
        "Tahun ini" to "This year",
        "Rekap pemasukan" to "Income summary",
        "Memuat rekap pemasukan…" to "Loading income summary…",
        "Tap kartu periode untuk lihat daftar invoicenya." to "Tap a period card to see its invoices.",
        "Rekap ini hanya invoice kamu sendiri." to "This summary only includes your own invoices.",
        "‹ Kembali ke Rekap" to "‹ Back to Summary",
        "Memuat daftar invoice…" to "Loading invoices…",
        "Belum ada invoice di periode ini." to "No invoices in this period.",
        "Semua customer yang pernah diinput. Tap buat lihat riwayat invoicenya." to "All customers ever entered. Tap to see their invoice history.",
        "Customer yang pernah kamu invoice. Tap buat lihat riwayat invoicenya." to "Customers you have invoiced. Tap to see their invoice history.",
        "Memuat customer…" to "Loading customers…",
        "Gagal muat customer" to "Failed to load customers",
        "Belum ada customer. Customer muncul setelah invoice pertama dibuat." to "No customers yet. Customers appear after the first invoice is created.",
        "Customer tidak ketemu. Cek nama atau nomornya ya." to "Customer not found. Check the name or number.",
        "‹ Kembali ke Customer" to "‹ Back to Customers",
        "Semua tanggal" to "All dates",
        "Hari ini" to "Today",
        "Bulan ini" to "This month",
        "Order terakhir" to "Last order",
        "Bayar terbesar" to "Highest payment",
        "Bayar terkecil" to "Lowest payment",
        "Memuat detail customer…" to "Loading customer details…",
        "Belum ada invoice customer ini." to "No invoices for this customer yet.",
        "Kelola akun" to "Manage accounts",
        "Kelola akun user dan hak akses menu per group." to "Manage user accounts and menu access per group.",
        "Pengaturan saja: rekening, bahasa, tema, penyimpanan, dan update." to "Settings only: payment account, language, theme, storage, and updates.",
        "Tambah cleaner atau admin, ubah role, nonaktifkan, reset password." to "Add cleaners or admins, change roles, deactivate, reset passwords.",
        "+ Tambah akun" to "+ Add account",
        "Nama" to "Name",
        "User (username)" to "User (username)",
        "Password (min. 4 karakter)" to "Password (min. 4 characters)",
        "Tambah akun" to "Add account",
        "Simpan" to "Save",
        "Gagal" to "Failed",
        "Akun ditambah" to "Account added",
        "Memuat daftar akun…" to "Loading accounts…",
        "Jadikan Cleaner" to "Make Cleaner",
        "Jadikan Admin" to "Make Admin",
        "Role diganti" to "Role changed",
        "Nonaktifkan" to "Deactivate",
        "Aktifkan" to "Activate",
        "Reset Password" to "Reset Password",
        "Password baru (min. 4 karakter)" to "New password (min. 4 characters)",
        "Password diganti" to "Password changed",
        "Hak akses per group" to "Access rights per group",
        "Atur menu mana yang boleh dibuka group Admin dan Cleaner. Menu yang dimatikan tidak muncul di aplikasi mereka. Berlaku saat mereka login berikutnya." to "Choose which menus the Admin and Cleaner groups can open. Disabled menus do not appear in their app. Takes effect at their next sign-in.",
        "Memuat hak akses…" to "Loading access rights…",
        "Gagal muat hak akses" to "Failed to load access rights",
        "Group Admin" to "Admin Group",
        "Group Cleaner" to "Cleaner Group",
        "Gagal simpan hak akses" to "Failed to save access rights",
        "Nama layanan" to "Service name",
        "Treatment (Hydrovakum/Ultimate Wash/…)" to "Treatment (Hydrovakum/Ultimate Wash/…)",
        "Harga (Rp)" to "Price (Rp)",
        "Tambah layanan" to "Add service",
        "Ubah layanan" to "Edit service",
        "Gagal simpan" to "Failed to save",
        "Pricelist tersimpan" to "Pricelist saved",
        "Pricelist (dinamis dari server)" to "Pricelist (dynamic from server)",
        "Ubah di sini, cleaner langsung lihat harga baru." to "Change it here and cleaners immediately see the new price.",
        "+ Tambah layanan" to "+ Add service",
        "Memuat pricelist…" to "Loading pricelist…",
        "Ubah" to "Edit",
        "Tampilan" to "Appearance",
        "Pilih terang, gelap, atau ikut setting HP. Tersimpan di HP ini." to "Choose light, dark, or follow the phone setting. Saved on this phone.",
        "Terang" to "Light",
        "Gelap" to "Dark",
        "Ikut HP" to "Follow phone",
        "✓ Terpilih" to "✓ Selected",
        "Aktif sekarang: Gelap (pilihan manual)." to "Currently active: Dark (manual choice).",
        "Aktif sekarang: Terang (pilihan manual)." to "Currently active: Light (manual choice).",
        "Rekening pembayaran" to "Payment account",
        "Tampil di invoice kalau metode bayarnya Transfer, plus catatan maksimal pembayaran H+1. Kosongkan semua kalau belum mau ditampilkan." to "Shown on invoices when the payment method is Transfer, plus the pay-within-1-day note. Clear all fields if you do not want it shown yet.",
        "Nama bank (mis. BCA)" to "Bank name (e.g. BCA)",
        "Nomor rekening" to "Account number",
        "Nama rekening (a.n.)" to "Account name",
        "Memuat info rekening…" to "Loading account info…",
        "Simpan Rekening" to "Save Account",
        "Menyimpan…" to "Saving…",
        "Tersimpan. Info ini tampil di invoice Transfer berikutnya." to "Saved. This info will appear on the next Transfer invoice.",
        "Rekening kosong. Invoice Transfer menampilkan placeholder buat admin isi." to "Account is empty. Transfer invoices show a placeholder for the admin to fill in.",
        "Rekening pembayaran tersimpan" to "Payment account saved",
        "Gagal simpan rekening, coba lagi." to "Failed to save account, please try again.",
        "Info rekening aktif, tampil di invoice Transfer." to "Account info is active and shown on Transfer invoices.",
        "Belum diisi. Invoice Transfer menampilkan placeholder, bukan nomor karangan." to "Not filled in yet. Transfer invoices show a placeholder, not a made-up number.",
        "Cek Update aplikasi" to "Check for app updates",
        "Test Push Notification" to "Test Push Notification",
        "Kirim notifikasi test ke HP ini. Khusus admin." to "Send a test notification to this phone. Admin only.",
        "Notifikasi test terkirim. Cek panel notifikasi HP ya." to "Test notification sent. Check your phone notification panel.",
        "Izinkan notifikasi dulu ya, biar test-nya muncul." to "Please allow notifications first so the test can appear.",
        "AtharClean Test" to "AtharClean Test",
        "Push notification jalan. Ini notifikasi test dari AtharClean." to "Push notifications work. This is a test notification from AtharClean.",
        "Install Update" to "Install Update",
        "Langkah 3 dari 3 • Installer dibuka. Tap Install di layar berikutnya, aplikasi restart jadi versi baru." to "Step 3 of 3 • Installer opened. Tap Install on the next screen and the app restarts as the new version.",
        "Installer tidak bisa dibuka. Izinkan install dari aplikasi ini di Setting HP, lalu tap Install Update lagi." to "The installer could not be opened. Allow installs from this app in phone Settings, then tap Install Update again.",
        "Mengunduh update…" to "Downloading update…",
        "Coba lagi" to "Try again",
        "Gagal unduh update, coba lagi nanti." to "Failed to download the update, please try again later.",
        "Mengecek update…" to "Checking for updates…",
        "Langkah 1 dari 3 • Mengecek versi terbaru di server…" to "Step 1 of 3 • Checking the latest version on the server…",
        "✓ Sudah versi terbaru" to "✓ Already the latest version",
        "Gagal cek update, coba lagi nanti." to "Failed to check for updates, please try again later.",
        "Update wajib" to "Update required",
        "Versi aplikasi ini sudah tidak didukung. Update dulu ya, baru bisa lanjut pakai aplikasi." to "This app version is no longer supported. Please update first to keep using the app.",
        "Update Sekarang" to "Update Now",
        "Nanti" to "Later",
        "Ada versi baru" to "New version available",
        "Update sekarang biar dapat fitur dan perbaikan terbaru." to "Update now to get the latest features and fixes.",
        "Silakan login dulu." to "Please sign in first.",
        "Belum login." to "Not signed in.",
        "Tidak ada hak akses ke menu ini." to "You do not have access to this menu.",
        "Hanya admin." to "Admins only.",
        "Email atau password salah." to "Wrong email or password.",
        "Terlalu banyak password salah. Coba lagi 15 menit." to "Too many wrong passwords. Try again in 15 minutes.",
        "Nama, email, dan password minimal 4 karakter wajib diisi." to "Name, email, and a password of at least 4 characters are required.",
        "User itu sudah dipakai." to "That user is already taken.",
        "User tidak ditemukan." to "User not found.",
        "Kamu tidak bisa menonaktifkan atau menurunkan admin kamu sendiri." to "You cannot deactivate or demote your own admin account.",
        "Harus ada minimal 1 admin aktif." to "There must be at least 1 active admin.",
        "Password minimal 4 karakter." to "Password must be at least 4 characters.",
        "Kategori, nama, treatment, harga wajib valid." to "Category, name, treatment, and price must be valid.",
        "Layanan tidak ditemukan." to "Service not found.",
        "Customer tidak ditemukan." to "Customer not found.",
        "Bukan customer kamu." to "Not your customer.",
        "Invoice tidak ditemukan." to "Invoice not found.",
        "Bukan invoice kamu." to "Not your invoice.",
        "Periode tidak dikenal." to "Unknown period.",
        "Nama, nomor WA valid, dan minimal 1 layanan wajib diisi." to "Name, a valid WhatsApp number, and at least 1 service are required.",
        "Nomor rekening dan nama rekening harus diisi dua-duanya." to "Account number and account name must both be filled in.",
        "Nomor rekening tidak valid." to "Invalid account number.",
        "Nama bank/rekening kepanjangan." to "Bank/account name is too long.",
        "Admin tidak boleh dikunci dari menu Akun." to "Admins cannot be locked out of the Account menu.",
        "Group atau menu tidak dikenal." to "Unknown group or menu.",
        "Action tidak dikenal." to "Unknown action.",
        "Bahasa" to "Language", "Anda ingin keluar aplikasi?" to "Do you want to exit the app?", "Keluar aplikasi" to "Exit app",
        "Pilih bahasa aplikasi. Tersimpan di HP ini." to "Choose the app language. Saved on this phone.",
        "Penyimpanan" to "Storage",
        "Bersihkan file update lama dan cache PDF biar HP tidak penuh. Login dan draft invoice tidak dihapus." to "Clean old update files and PDF cache so the phone does not fill up. Login and invoice drafts are not deleted.",
        "Bersihkan sekarang" to "Clean now",
        "Bersihkan penyimpanan?" to "Clean storage?",
        "File update dan cache PDF dihapus. Login, draft invoice, dan data server tetap aman. Update yang belum terinstall harus diunduh ulang." to "Update files and PDF cache will be deleted. Login, invoice drafts, and server data stay safe. An update that is not installed yet must be downloaded again.",
        "Ya, bersihkan" to "Yes, clean"
    )
    fun tr(s: String): String {
        if (!en() || s.isBlank()) return s
        TR[s]?.let { return it }
        var r = s
        // Pola dengan nilai dinamis (angka/nama/data server tetap apa adanya).
        r = r.replace(Regex("^Langkah (\\d) dari 3$"), "Step $1 of 3")
        r = r.replace(Regex("^Langkah (\\d) dari 3 • "), "Step $1 of 3 • ")
        r = r.replace("Mengunduh versi ", "Downloading version ")
        r = r.replace("Mengunduh… ", "Downloading… ")
        r = r.replace("Unduhan selesai, versi ", "Download complete, version ")
        r = r.replace(" siap. Tap Install Update.", " is ready. Tap Install Update.")
        r = r.replace("Ada versi baru ", "New version available: ")
        r = r.replace(Regex("^Versi baru: "), "New version: ")
        r = r.replace(", tunggu sebentar…", ", please wait…")
        r = r.replace(Regex("^Total layanan "), "Services total ")
        r = r.replace(Regex("^Total bayar: "), "Total to pay: ")
        r = r.replace(Regex("^Total: "), "Total: ")
        r = r.replace(Regex("^Diskon: "), "Discount: ")
        r = r.replace("Total diskon item: ", "Total item discount: ")
        r = r.replace(Regex("^Diskon invoice \\((\\d+)%\\): "), "Invoice discount ($1%): ")
        r = r.replace(Regex("^Diskon (\\d+)% • "), "Discount $1% • ")
        r = r.replace("Subtotal sesudah diskon item: ", "Subtotal after item discounts: ")
        r = r.replace(Regex("^Catatan: "), "Notes: ")
        r = r.replace(Regex("^Di keranjang ×"), "In cart ×")
        r = r.replace("customer ketemu, tap yang benar ya:", "customers found, tap the right one:")
        r = r.replace("Order terakhir ", "Last order ")
        r = r.replace("x order", "orders")
        r = r.replace("sudah ", "already ")
        r = r.replace("ini order ke-", "this is order #")
        r = r.replace("Customer repeat, order ke-", "Repeat customer, order #")
        r = r.replace("Nomor ini sudah terdaftar: ", "This number is already registered: ")
        r = r.replace("Ini customer lama ya.", "This is an existing customer.")
        r = r.replace("Diskon tidak boleh lebih besar dari total ", "Discount cannot be larger than the total ")
        r = r.replace("Transfer ke ", "Transfer to ")
        r = r.replace("Maksimal pembayaran H+1, paling lambat ", "Please pay within 1 day, by ")
        r = r.replace("Customer: ", "Customer: ")
        r = r.replace("Alamat: ", "Address: ")
        r = r.replace("Tanggal: ", "Date: ")
        r = r.replace("Status: ", "Status: ")
        r = r.replace("Metode: ", "Method: ")
        r = r.replace("Invoice dan itemnya dihapus permanen, tidak masuk rekap lagi. Data customer tetap tersimpan. Tidak bisa dibatalkan.",
            "The invoice and its items will be permanently deleted and removed from summaries. Customer data stays saved. This cannot be undone.")
        r = r.replace(Regex(" dihapus$"), " deleted")
        r = r.replace("Invoice ", "Invoice ")
        r = r.replace("Total belanja ", "Total spent ")
        r = r.replace("Terakhir ", "Last ")
        r = r.replace("Invoice ", "Invoice ")
        r = r.replace("(selalu aktif, biar admin tidak terkunci)", "(always on, so admins cannot be locked out)")
        r = r.replace("Hak akses ", "Access ")
        r = r.replace("dinyalakan", "turned on").replace("dimatikan", "turned off")
        r = r.replace("Tampilan: Ikut HP (sekarang gelap)", "Appearance: Follow phone (currently dark)")
        r = r.replace("Tampilan: Ikut HP (sekarang terang)", "Appearance: Follow phone (currently light)")
        r = r.replace("Tampilan: ", "Appearance: ")
        r = r.replace(", terpilih", ", selected")
        r = r.replace("Aktif sekarang: Gelap, mengikuti setting HP. Ganti tema HP, aplikasi langsung ikut.",
            "Currently active: Dark, following the phone setting. Change the phone theme and the app follows instantly.")
        r = r.replace("Aktif sekarang: Terang, mengikuti setting HP. Ganti tema HP, aplikasi langsung ikut.",
            "Currently active: Light, following the phone setting. Change the phone theme and the app follows instantly.")
        r = r.replace("Versi terpasang: ", "Installed version: ")
        r = r.replace("File update lama: ", "Old update file: ")
        r = r.replace("Cache PDF invoice: ", "Invoice PDF cache: ")
        r = r.replace(Regex("\\((\\d+) file\\)"), "($1 files)")
        r = r.replace("Cache halaman/data: ", "Page/data cache: ")
        r = r.replace(" di memori", " in memory")
        r = r.replace("Total bisa dibersihkan: ", "Total cleanable: ")
        r = r.replace(Regex("^Bersih! (.*) dibebaskan\\.$"), "Clean! $1 freed.")
        r = r.replace("Sudah bersih, tidak ada file sisa.", "Already clean, no leftover files.")
        r = r.replace("Masuk sebagai ", "Signed in as ")
        r = r.replace("Aplikasi kamu sudah paling baru (", "Your app is already up to date (")
        r = r.replace("). Tap tombol buat cek lagi kapan pun.", "). Tap the button to check again anytime.")
        r = r.replace(" • Lunas • ", " • Paid • ").replace(" • Belum Bayar • ", " • Unpaid • ")
        r = r.replace(" • Tunai", " • Cash").replace(" • Lainnya", " • Other")
        r = r.replace("LUNAS", "PAID").replace("BELUM BAYAR", "UNPAID")
        r = r.replace("(Tunai)", "(Cash)").replace("(Lainnya)", "(Other)")
        r = r.replace("Kategori  ▾", "Category  ▾")
        r = r.replace(" (kamu)", " (you)").replace(" (nonaktif)", " (inactive)")
        r = r.replace("Invoice Hari ini", "Today's invoices").replace("Invoice Minggu ini", "This week's invoices")
        r = r.replace("Invoice Bulan ini", "This month's invoices").replace("Invoice Tahun ini", "This year's invoices")
        return r
    }
    fun reducedMotion() = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    val ui = Handler(Looper.getMainLooper())
    var cookies = ""
    var me: JSONObject? = null
    fun canRaw(menu: String): Boolean {
        val perms = me?.optJSONObject("permissions")
        if (perms != null) {
            if (menu == "report" && !perms.has("report"))
                return perms.optBoolean("riwayat", false) || perms.optBoolean("rekap", false)
            return perms.optBoolean(menu, false)
        }
        // fallback server lama: admin semua, cleaner Buat/Report/Setting
        return isAdmin() || menu in listOf("buat", "report", "setting")
    }
    // Akun menu sendiri, Setting menu sendiri: hak masing-masing berdiri sendiri.
    fun can(menu: String): Boolean = canRaw(menu)
    var services = JSONArray()
    var allServices = JSONArray()
    var kategoriList = listOf<String>() // kategori aktif dari server, termasuk yang belum ada itemnya
    val cart = LinkedHashMap<Int, Double>() // service index -> qty (desimal buat per m²)
    val cartDiskon = HashMap<Int, Int>() // service index -> diskon persen per item
    // Item custom bebas di luar pricelist: nama, harga satuan, qty desimal, satuan.
    data class CustomItem(var nama: String, var harga: Long, var qty: Double,
                          var satuan: String, var diskonPersen: Int = 0)
    val customItems = mutableListOf<CustomItem>()
    fun cartKosong() = cart.isEmpty() && customItems.isEmpty()
    // Qty gaya Indonesia: 13.2 -> "13,2", 2.0 -> "2", + satuan bila ada.
    fun fmtQty(q: Double, satuan: String = ""): String {
        val t = if (q == Math.floor(q)) q.toLong().toString()
            else String.format(Locale.US, "%.2f", q).trimEnd('0').trimEnd('.').replace('.', ',')
        return if (satuan.isBlank()) t else "$t $satuan"
    }
    // Terima koma Indonesia "13,2" maupun titik "13.2", maks 2 desimal.
    fun parseQty(raw: String): Double? {
        val t = raw.trim().replace(',', '.')
        if (!t.matches(Regex("^\\d+(\\.\\d{1,2})?$"))) return null
        val v = t.toDoubleOrNull() ?: return null
        return if (v > 0 && v <= 10000) v else null
    }
    // Per m²: kategori "(Per M²)", plus gorden/vitrase/karpet di kategori
    // Antibakteri (item antibakterial dipisah ke kategori sendiri 26 Des 2026).
    fun isPerM2(s: JSONObject): Boolean {
        if (s.optString("kategori").contains("Per M")) return true
        val nama = s.optString("nama")
        return s.optString("kategori") == "Antibakteri" &&
            (nama.startsWith("Gorden") || nama.startsWith("Vitrase") || nama.startsWith("Karpet"))
    }
    fun satuanService(s: JSONObject) = if (isPerM2(s)) "m²" else ""
    var reportPeriode = ""
    var pricelistSeg = "item" // tab di halaman Pricelist: "item" | "kategori"
    var priceQ = ""; var priceKat = "Semua" // search + filter kategori tab Item // filter periode di Report, kosong = semua
    var custQ = ""
    var custPeriode = "" // "" semua | "hari" | "bulan"
    var custSort = "terakhir" // terakhir | bayar_desc | bayar_asc
    // Cache menu: tampil instan, refresh background hanya bila basi (TTL) / invalidate lokal.
    val cacheData = HashMap<String, Pair<JSONObject, Long>>()
    fun cacheTtl(key: String) = if (key.startsWith("pricelist") || key.startsWith("akun")) 300_000L else 120_000L
    fun invalidateCache(vararg prefix: String) {
        cacheData.keys.removeAll { k -> prefix.any { k.startsWith(it) } }
        // Halaman terkait ikut dibuang dari cache view, biar swipe/tap
        // berikutnya render data segar, bukan view lama.
        for (pre in prefix) when (pre) {
            "report" -> pageCache.remove("report")
            "customer" -> pageCache.remove("customer")
            "pricelist" -> { pageCache.remove("pricelist"); pageCache.remove("buat") }
            "akun" -> pageCache.remove("akun")
            "pay" -> pageCache.remove("setting")
        }
    }
    // cb(code, json, dariCache). Cache segar: tanpa network. Cache basi: tampil dulu, refresh background.
    // Cache kosong: loading ditampilkan pemanggil, hasil fetch di-cache.
    fun apiCache(key: String, action: String, force: Boolean = false, cb: (Int, JSONObject, Boolean) -> Unit) {
        val hit = cacheData[key]
        if (hit != null && !force) {
            cb(200, hit.first, true)
            if (System.currentTimeMillis() - hit.second < cacheTtl(key)) return
            api("GET", action) { code, j ->
                if (code == 200 && !j.has("error")) { cacheData[key] = j to System.currentTimeMillis(); cb(200, j, false) }
            }
            return
        }
        api("GET", action) { code, j ->
            if (code == 200 && !j.has("error")) cacheData[key] = j to System.currentTimeMillis()
            cb(code, j, false)
        }
    }
    var filterKat = "Semua"; var query = ""
    lateinit var root: FrameLayout
    lateinit var content: SwipeContent
    var tab = "buat"
    val tabViews = HashMap<String, LinearLayout>()
    val tabIcons = HashMap<String, LineIcon>()
    val tabLabels = HashMap<String, TextView>()
    var tabOrder: List<String> = emptyList()
    var pillView: View? = null
    var swipeAnimating = false
    // Cache view halaman per tab: swipe tidak membangun ulang halaman
    // (viewBuat 100+ kartu) di tengah animasi, itu sumber patah-patah.
    val pageCache = HashMap<String, View>()
    var currentPage: View? = null
    var swipeNeighbor: View? = null
    var swipeNeighborKey: String? = null
    var swipeArah = 0
    lateinit var totalBar: LinearLayout
    lateinit var totalLabel: TextView
    // draft flow kirim (tersimpan walau popup ditutup/mundur)
    var dNama = ""; var dAlamat = ""; var dWa = ""; var dDiskonPersen = ""; var dCatatan = ""
    var dStatus = "Lunas"; var dMetode = "Transfer"
    // customer repeat: nomor WA identitas unik, repeatCount = jumlah order sebelumnya
    var dClientId = 0; var dRepeatCount = 0; var dRepeatWa = ""
    var pembayaranInfo: JSONObject? = null // info rekening dari server, diatur admin


    // ---------- GERAK HALUS: easing konsisten, tidak snap ----------
    val EASE_OUT = PathInterpolator(0.22f, 1f, 0.36f, 1f)
    val EASE_IN_OUT = PathInterpolator(0.42f, 0f, 0.58f, 1f)
    // Animasi tekan lembut: scale turun halus saat disentuh, balik saat lepas.
    fun pasangTekan(v: View) {
        v.setOnTouchListener { view, ev ->
            if (!reducedMotion() && view.isClickable && view.isEnabled) {
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.97f).scaleY(0.97f)
                        .setDuration(120).setInterpolator(EASE_OUT).start()
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> view.animate().scaleX(1f).scaleY(1f)
                        .setDuration(220).setInterpolator(EASE_OUT).start()
                }
            }
            false // tidak menelan sentuhan, klik/scroll tetap jalan
        }
    }
    fun popHalus(v: View) {
        if (reducedMotion()) return
        v.scaleX = 0.6f; v.scaleY = 0.6f
        v.animate().scaleX(1.12f).scaleY(1.12f).setDuration(160).setInterpolator(EASE_OUT)
            .withEndAction { v.animate().scaleX(1f).scaleY(1f).setDuration(180).setInterpolator(EASE_OUT).start() }.start()
    }
    fun animasiMasuk(v: View) {
        if (swipeAnimating) return
        if (reducedMotion()) { v.alpha = 1f; v.translationY = 0f; return }
        v.alpha = 0f; v.translationY = dp(12).toFloat()
        v.animate().alpha(1f).translationY(0f).setDuration(300).setInterpolator(EASE_OUT)
            .withEndAction { v.alpha = 1f; v.translationY = 0f }.start()
    }
    fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    fun rp(n: Long) = "Rp" + NumberFormat.getInstance(Locale("id","ID")).format(n)
    fun prefs() = getSharedPreferences("ac", MODE_PRIVATE)

    fun bg(color: Int, radius: Int = 16, stroke: Int = 0): GradientDrawable {
        val g = GradientDrawable(); g.setColor(color); g.cornerRadius = dp(radius).toFloat()
        if (stroke != 0) g.setStroke(dp(1), stroke); return g
    }
    fun grad(c1: Int, c2: Int, radius: Int = 16): GradientDrawable {
        val g = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(c1, c2))
        g.cornerRadius = dp(radius).toFloat(); return g
    }
    fun tv(text: String, size: Float = 15f, color: Int = INK, bold: Boolean = false): TextView {
        val t = TextView(this); t.text = tr(text); t.textSize = size; t.setTextColor(color)
        if (bold) t.typeface = Typeface.DEFAULT_BOLD; return t
    }
    fun btn(text: String, color: Int, textColor: Int = Color.WHITE): Button {
        val b = Button(this); b.text = tr(text); b.textSize = 15f; b.setTextColor(textColor)
        val dasar = bg(when (color) { BLUE -> Color.parseColor("#1565c0"); DARK -> Color.parseColor("#0d3f7d"); else -> color }, 16)
        val rippleWarna = if (textColor == Color.WHITE) Color.argb(70, 255, 255, 255) else Color.argb(45, 21, 101, 192)
        b.background = RippleDrawable(ColorStateList.valueOf(rippleWarna), dasar, bg(Color.WHITE, 16))
        b.isAllCaps = false; pasangTekan(b)
        b.minWidth = 0; b.minimumWidth = 0; b.setPadding(dp(10), 0, dp(10), 0)
        b.layoutParams = LinearLayout.LayoutParams(-1, dp(52)); return b
    }
    fun input(hint: String, type: Int = InputType.TYPE_CLASS_TEXT): EditText {
        val e = EditText(this); e.hint = tr(hint); e.textSize = 16f; e.setTextColor(INK)
        e.inputType = type; e.background = bg(SURFACE, 16, BORDER); e.setHintTextColor(MUTED)
        e.setPadding(dp(14), dp(12), dp(14), dp(12))
        val lp = LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(10); e.layoutParams = lp
        return e
    }
    fun card(): LinearLayout {
        val c = LinearLayout(this); c.orientation = LinearLayout.VERTICAL
        c.background = bg(SURFACE, 20, BORDER); c.elevation = dp(2).toFloat()
        c.setPadding(dp(16), dp(14), dp(16), dp(14))
        val lp = LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(12); c.layoutParams = lp
        pasangTekan(c)
        return c
    }
    fun toast(s: String) = ui.post { Toast.makeText(this, tr(s), Toast.LENGTH_LONG).show() }

    // Sudut membulat sebagian (mis. header invoice: atas saja, sticky: bawah saja).
    fun bgCorners(color: Int, tl: Int, tr: Int, br: Int, bl: Int, stroke: Int = 0): GradientDrawable {
        val g = GradientDrawable(); g.setColor(color)
        val r = floatArrayOf(dp(tl).toFloat(), dp(tl).toFloat(), dp(tr).toFloat(), dp(tr).toFloat(),
            dp(br).toFloat(), dp(br).toFloat(), dp(bl).toFloat(), dp(bl).toFloat())
        g.cornerRadii = r
        if (stroke != 0) g.setStroke(dp(1), stroke)
        return g
    }
    // Ikon garis satu warna, warna mengikuti teks (aktif/nonaktif/terang/gelap). Bukan emoji.
    inner class LineIcon(val kind: String, var color: Int) : Drawable() {
        override fun draw(canvas: Canvas) {
            val b = bounds; val w = b.width().toFloat(); val h = b.height().toFloat()
            if (w <= 0 || h <= 0) return
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = w * 0.085f
                strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; this.color = this@LineIcon.color
            }
            fun x(f: Float) = b.left + w * f
            fun y(f: Float) = b.top + h * f
            fun line(x1: Float, y1: Float, x2: Float, y2: Float) = canvas.drawLine(x(x1), y(y1), x(x2), y(y2), paint)
            fun circle(cx: Float, cy: Float, r: Float) = canvas.drawCircle(x(cx), y(cy), w * r, paint)
            fun rrect(x1: Float, y1: Float, x2: Float, y2: Float, r: Float) =
                canvas.drawRoundRect(RectF(x(x1), y(y1), x(x2), y(y2)), w * r, w * r, paint)
            when (kind) {
                "buat" -> { circle(0.5f, 0.5f, 0.38f); line(0.5f, 0.32f, 0.5f, 0.68f); line(0.32f, 0.5f, 0.68f, 0.5f) }
                "report" -> {
                    line(0.18f, 0.84f, 0.86f, 0.84f)
                    line(0.32f, 0.84f, 0.32f, 0.58f); line(0.52f, 0.84f, 0.52f, 0.34f); line(0.72f, 0.84f, 0.72f, 0.48f)
                }
                "riwayat" -> {
                    for (yy in listOf(0.28f, 0.5f, 0.72f)) { circle(0.24f, yy, 0.045f); line(0.42f, yy, 0.82f, yy) }
                }
                "rekap" -> {
                    line(0.18f, 0.84f, 0.86f, 0.84f)
                    line(0.32f, 0.84f, 0.32f, 0.58f); line(0.52f, 0.84f, 0.52f, 0.34f); line(0.72f, 0.84f, 0.72f, 0.48f)
                }
                "customer" -> {
                    circle(0.36f, 0.34f, 0.16f)
                    canvas.drawArc(RectF(x(0.08f), y(0.52f), x(0.64f), y(1.0f)), 180f, 180f, false, paint)
                    line(0.72f, 0.3f, 0.9f, 0.3f); line(0.72f, 0.5f, 0.9f, 0.5f); line(0.72f, 0.7f, 0.86f, 0.7f)
                }
                "akun" -> {
                    circle(0.5f, 0.34f, 0.17f)
                    canvas.drawArc(RectF(x(0.2f), y(0.52f), x(0.8f), y(1.02f)), 180f, 180f, false, paint)
                }
                "pricelist" -> {
                    val path = Path()
                    path.moveTo(x(0.18f), y(0.18f)); path.lineTo(x(0.52f), y(0.18f))
                    path.lineTo(x(0.84f), y(0.5f)); path.lineTo(x(0.5f), y(0.84f)); path.lineTo(x(0.18f), y(0.52f)); path.close()
                    canvas.drawPath(path, paint); circle(0.34f, 0.34f, 0.05f)
                }
                "setting" -> {
                    line(0.18f, 0.3f, 0.82f, 0.3f); line(0.18f, 0.52f, 0.82f, 0.52f); line(0.18f, 0.74f, 0.82f, 0.74f)
                    circle(0.66f, 0.3f, 0.09f); circle(0.36f, 0.52f, 0.09f); circle(0.58f, 0.74f, 0.09f)
                }
                "terang" -> {
                    circle(0.5f, 0.5f, 0.19f)
                    for (a in 0 until 8) {
                        val rad = Math.toRadians(a * 45.0)
                        line(0.5f + (0.3 * Math.cos(rad)).toFloat(), 0.5f + (0.3 * Math.sin(rad)).toFloat(),
                             0.5f + (0.42 * Math.cos(rad)).toFloat(), 0.5f + (0.42 * Math.sin(rad)).toFloat())
                    }
                }
                "gelap" -> {
                    val path = Path()
                    path.addArc(RectF(x(0.16f), y(0.12f), x(0.88f), y(0.88f)), 110f, 300f)
                    path.arcTo(RectF(x(0.36f), y(0.1f), x(0.96f), y(0.82f)), 75f, -255f)
                    path.close(); canvas.drawPath(path, paint)
                }
                "sistem" -> { rrect(0.3f, 0.12f, 0.7f, 0.88f, 0.09f); line(0.44f, 0.76f, 0.56f, 0.76f) }
                else -> circle(0.5f, 0.5f, 0.34f)
            }
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
        @Deprecated("Deprecated in Java") override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
    }
    fun iconView(kind: String, color: Int, sizeDp: Int = 24): Pair<ImageView, LineIcon> {
        val icon = LineIcon(kind, color)
        val iv = ImageView(this); iv.setImageDrawable(icon)
        iv.layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        return iv to icon
    }
    // Loading jelas: spinner + teks + skeleton berdenyut. Bukan halaman kosong.
    fun loadingView(msg: String): LinearLayout {
        val box = LinearLayout(this); box.orientation = LinearLayout.VERTICAL
        box.background = bg(SURFACE, 20, BORDER); box.elevation = dp(2).toFloat()
        box.setPadding(dp(18), dp(18), dp(18), dp(18))
        box.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val spin = ProgressBar(this)
        spin.indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#1565c0"))
        spin.layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { rightMargin = dp(12) }
        row.addView(spin); row.addView(tv(msg, 16f, INK, true))
        box.addView(row)
        val skeleton = LinearLayout(this); skeleton.orientation = LinearLayout.VERTICAL
        skeleton.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) }
        for (wFrac in listOf(1f, 0.82f, 0.64f)) {
            val bar = View(this); bar.background = bg(SOFT, 99)
            bar.layoutParams = LinearLayout.LayoutParams(0, dp(14), wFrac).apply { bottomMargin = dp(10) }
            val wrap = LinearLayout(this); wrap.orientation = LinearLayout.HORIZONTAL
            wrap.addView(bar)
            wrap.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, dp(14), 1f - wFrac) })
            skeleton.addView(wrap)
        }
        box.addView(skeleton)
        if (!reducedMotion()) {
            val pulse = AlphaAnimation(1f, 0.55f).apply {
                duration = 900; interpolator = android.view.animation.AccelerateDecelerateInterpolator(); repeatMode = Animation.REVERSE; repeatCount = Animation.INFINITE
            }
            skeleton.startAnimation(pulse)
            box.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {}
                override fun onViewDetachedFromWindow(v: View) { skeleton.clearAnimation() }
            })
        }
        return box
    }

    // ---------- BOTTOM SHEET: seret ke bawah buat nutup ----------
    // Buka meluncur naik dari bawah, nutup meluncur turun ngumpet, drag ikut jari,
    // lepas di tengah: nutup kalau jarak/kecepatan cukup, selain itu balik naik.
    // Backdrop fade mengikuti posisi sheet. Reduced-motion: tanpa animasi.
    inner class SheetDialog : Dialog(this@MainActivity) {
        var sheetView: View? = null
        var backdropView: View? = null
        var menutup = false
        override fun show() {
            super.show()
            val sheet = sheetView ?: return
            if (reducedMotion()) { sheet.translationY = 0f; backdropView?.alpha = 1f; return }
            sheet.post {
                if (!isShowing || menutup) return@post
                val h = if (sheet.height > 0) sheet.height.toFloat() else dp(320).toFloat()
                sheet.translationY = h
                backdropView?.alpha = 0f
                sheet.animate().translationY(0f).setDuration(340)
                    .setInterpolator(PathInterpolator(0.22f, 1f, 0.36f, 1f)).start()
                backdropView?.animate()?.alpha(1f)?.setDuration(300)?.start()
            }
        }
        override fun dismiss() {
            val sheet = sheetView
            if (menutup || sheet == null || reducedMotion() || !isShowing) { super.dismiss(); return }
            menutup = true
            val h = maxOf(sheet.height, dp(200)).toFloat()
            val sisa = (h - sheet.translationY).coerceAtLeast(0f)
            val dur = (280f * sisa / h).toLong().coerceIn(110L, 280L)
            sheet.animate().cancel(); backdropView?.animate()?.cancel()
            sheet.animate().translationY(h).setDuration(dur)
                .setInterpolator(PathInterpolator(0.32f, 0f, 0.67f, 0f))
                .withEndAction { super.dismiss() }.start()
            backdropView?.animate()?.alpha(0f)?.setDuration(dur)?.start()
            // Jaring pengaman kalau animasi terputus (view lepas), dialog tetap tertutup.
            ui.postDelayed({ if (isShowing) super.dismiss() }, dur + 120)
        }
    }
    inner class SheetDrag(val dialog: SheetDialog, val sheet: View, val backdrop: View) {
        private var downY = 0f
        private var startTranslation = 0f
        private var tracker: VelocityTracker? = null
        var aktif = false
        fun mulai(ev: MotionEvent) {
            downY = ev.rawY; startTranslation = sheet.translationY; aktif = false
            tracker?.recycle(); tracker = VelocityTracker.obtain(); tracker?.addMovement(ev)
            sheet.animate().cancel(); backdrop.animate().cancel()
        }
        fun catat(ev: MotionEvent) { tracker?.addMovement(ev) }
        fun gerak(ev: MotionEvent) {
            tracker?.addMovement(ev)
            aktif = true
            val dy = ev.rawY - downY
            val target = startTranslation + dy
            // Ke bawah ikut jari persis; ke atas ada tahanan karet, tidak kabur ke atas.
            sheet.translationY = if (target >= 0f) target else -minOf(dp(18).toFloat(), -target * 0.25f)
            val h = maxOf(sheet.height, 1).toFloat()
            backdrop.alpha = (1f - sheet.translationY / h).coerceIn(0f, 1f)
        }
        fun lepas(ev: MotionEvent, batal: Boolean) {
            tracker?.addMovement(ev)
            tracker?.computeCurrentVelocity(1000)
            val kecepatan = tracker?.yVelocity ?: 0f // px/detik, positif = ke bawah
            tracker?.recycle(); tracker = null
            val h = maxOf(sheet.height, dp(200)).toFloat()
            val ambangJarak = minOf(h * 0.35f, dp(170).toFloat())
            val flingTurun = !batal && kecepatan > dp(650).toFloat() && sheet.translationY > dp(24)
            aktif = false
            if (sheet.translationY > ambangJarak || flingTurun) {
                dialog.dismiss() // meluncur turun dari posisi jari sekarang
            } else if (reducedMotion()) {
                sheet.translationY = 0f; backdrop.alpha = 1f
            } else {
                sheet.animate().translationY(0f).setDuration(260)
                    .setInterpolator(PathInterpolator(0.22f, 1f, 0.36f, 1f)).start()
                backdrop.animate().alpha(1f).setDuration(260).start()
            }
        }
    }
    inner class SheetScrollView : ScrollView(this@MainActivity) {
        var drag: SheetDrag? = null
        var maxTinggi = 0
        private var downX = 0f; private var downY = 0f; private var downLocalY = 0f
        private var menyeret = false
        private val slop = ViewConfiguration.get(this@MainActivity).scaledTouchSlop
        override fun onMeasure(wSpec: Int, hSpec: Int) {
            val cap = if (maxTinggi > 0) MeasureSpec.makeMeasureSpec(maxTinggi, MeasureSpec.AT_MOST) else hSpec
            super.onMeasure(wSpec, cap)
        }
        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
            val d = drag ?: return super.onInterceptTouchEvent(ev)
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX; downY = ev.rawY; downLocalY = ev.y; menyeret = false
                    d.mulai(ev)
                }
                MotionEvent.ACTION_MOVE -> {
                    d.catat(ev)
                    val dy = ev.rawY - downY; val dx = ev.rawX - downX
                    val dariGagang = scrollY <= 0 && downLocalY < dp(72) // area gagang/header: seret dua arah
                    val dariAtas = scrollY <= 0 && dy > 0 // konten mentok atas: seret turun
                    if (!menyeret && (dariGagang || dariAtas) &&
                        kotlin.math.abs(dy) > slop && kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.15f) {
                        menyeret = true
                        parent?.requestDisallowInterceptTouchEvent(true)
                        d.gerak(ev)
                        return true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> menyeret = false
            }
            return super.onInterceptTouchEvent(ev)
        }
        override fun onTouchEvent(ev: MotionEvent): Boolean {
            val d = drag
            if (d != null && menyeret) {
                when (ev.actionMasked) {
                    MotionEvent.ACTION_MOVE -> d.gerak(ev)
                    MotionEvent.ACTION_UP -> { menyeret = false; d.lepas(ev, false) }
                    MotionEvent.ACTION_CANCEL -> { menyeret = false; d.lepas(ev, true) }
                }
                return true
            }
            return super.onTouchEvent(ev)
        }
    }
    fun gagangSheet(): View {
        val handle = View(this); handle.background = bg(BORDER, 99)
        handle.layoutParams = LinearLayout.LayoutParams(dp(44), dp(5)).apply {
            gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(14)
        }
        return handle
    }
    // Bungkus konten jadi bottom sheet: backdrop tap = nutup, sheet diseret = nutup.
    fun pasangSheet(dialog: SheetDialog, content: View, melayang: Boolean = false, maxFrac: Float = 0.92f) {
        val rootSheet = FrameLayout(this)
        val backdrop = View(this); backdrop.setBackgroundColor(Color.parseColor("#66000000"))
        backdrop.layoutParams = FrameLayout.LayoutParams(-1, -1)
        backdrop.setOnClickListener { dialog.dismiss() }
        rootSheet.addView(backdrop)
        val scroll = SheetScrollView()
        scroll.isFillViewport = false
        scroll.maxTinggi = (resources.displayMetrics.heightPixels * maxFrac).toInt()
        scroll.addView(content)
        scroll.layoutParams = FrameLayout.LayoutParams(-1, -2).apply {
            gravity = Gravity.BOTTOM
            if (melayang) { leftMargin = dp(10); rightMargin = dp(10); bottomMargin = dp(10) }
        }
        scroll.drag = SheetDrag(dialog, scroll, backdrop)
        rootSheet.addView(scroll)
        dialog.sheetView = scroll; dialog.backdropView = backdrop
        dialog.setContentView(rootSheet)
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setDimAmount(0f)
            setWindowAnimations(0)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
    }

    // Dialog custom semua rounded 24, tidak ada kotak sudut tajam dari AlertDialog bawaan.
    fun roundedDialog(title: String, content: View, positive: String? = null,
                      onPositive: (() -> Unit)? = null, negative: String? = "Batal"): Dialog {
        val dialog = SheetDialog()
        val sheet = LinearLayout(this); sheet.orientation = LinearLayout.VERTICAL
        sheet.background = bg(SURFACE, 24, BORDER); sheet.elevation = dp(8).toFloat()
        sheet.setPadding(dp(20), dp(14), dp(20), dp(20))
        sheet.addView(gagangSheet())
        if (title.isNotEmpty()) {
            sheet.addView(tv(title, 18f, INK, true))
            sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(12)) })
        }
        sheet.addView(content)
        if (positive != null || negative != null) {
            sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(14)) })
            val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
            if (negative != null) {
                val neg = btn(negative, SOFT, BLUE)
                neg.layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { if (positive != null) rightMargin = dp(10) }
                neg.setOnClickListener { dialog.dismiss() }
                row.addView(neg)
            }
            if (positive != null) {
                val pos = btn(positive, BLUE)
                pos.layoutParams = LinearLayout.LayoutParams(0, dp(52), 1.2f)
                pos.setOnClickListener { dialog.dismiss(); onPositive?.invoke() }
                row.addView(pos)
            }
            sheet.addView(row)
        }
        pasangSheet(dialog, sheet, melayang = true)
        dialog.show()
        return dialog
    }

    // ---------- HTTP ----------
    fun http(method: String, action: String, body: JSONObject? = null): Pair<Int, ByteArray> {
        val c = URL("$BASE?action=$action").openConnection() as HttpURLConnection
        c.requestMethod = method; c.connectTimeout = 20000; c.readTimeout = 30000
        // UA eksplisit biar server yakin ini aplikasi (Log Aplikasi), bukan browser.
        c.setRequestProperty("User-Agent", "AtharCleanInvoice/$VERSION_CODE (Android ${Build.VERSION.RELEASE}; ${Build.MODEL})")
        if (cookies.isNotEmpty()) c.setRequestProperty("Cookie", cookies)
        if (body != null) {
            c.doOutput = true; c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.write(body.toString().toByteArray())
        }
        val code = c.responseCode
        c.headerFields["Set-Cookie"]?.forEach { sc ->
            val kv = sc.substringBefore(";")
            val name = kv.substringBefore("=")
            val parts = cookies.split("; ").filter { it.isNotEmpty() && !it.startsWith("$name=") }.toMutableList()
            if (!kv.endsWith("=")) parts.add(kv)
            cookies = parts.joinToString("; ")
        }
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val bytes = stream?.readBytes() ?: ByteArray(0)
        return code to bytes
    }
    // Error jaringan tidak boleh hilang: antre di HP, kirim ke Log Aplikasi
    // begitu ada koneksi lagi (flush sesudah request lain berhasil / app dibuka).
    @Synchronized fun antreError(aksi: String, e: Exception) {
        try {
            val arr = JSONArray(prefs().getString("antre_error", "[]"))
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            arr.put(JSONObject().put("aksi", aksi)
                .put("pesan", e.javaClass.simpleName + ": " + (e.message ?: ""))
                .put("versi", VERSION_NAME)
                .put("user", me?.optString("username") ?: "")
                .put("waktu", sdf.format(java.util.Date())))
            while (arr.length() > 20) arr.remove(0)
            prefs().edit().putString("antre_error", arr.toString()).apply()
        } catch (x: Exception) {}
    }
    @Volatile var flushErrorRunning = false
    fun flushError() {
        if (flushErrorRunning) return
        val raw = prefs().getString("antre_error", "[]") ?: "[]"
        if (raw == "[]") return
        flushErrorRunning = true
        thread {
            try {
                val arr = JSONArray(raw); val sisa = JSONArray()
                for (i in 0 until arr.length()) {
                    try {
                        val (code, _) = http("POST", "client_error", arr.getJSONObject(i))
                        if (code != 200) sisa.put(arr.getJSONObject(i))
                    } catch (e: Exception) { sisa.put(arr.getJSONObject(i)) }
                }
                prefs().edit().putString("antre_error", sisa.toString()).apply()
            } catch (e: Exception) {} finally { flushErrorRunning = false }
        }
    }
    fun api(method: String, action: String, body: JSONObject? = null, cb: (Int, JSONObject) -> Unit) {
        thread {
            try {
                val (code, bytes) = http(method, action, body)
                val json = try { JSONObject(String(bytes)) } catch (e: Exception) { JSONObject() }
                if (code in 200..499) flushError()
                ui.post { cb(code, json) }
            } catch (e: Exception) {
                antreError(action, e)
                ui.post { cb(0, JSONObject().put("error", "Gagal memuat, coba lagi.")) }
            }
        }
    }
    fun errOf(j: JSONObject, fallback: String): String {
        val e = j.optString("error", fallback)
        // Jangan pernah tampilkan error teknis/SQL/URL ke user.
        val teknis = listOf("SQLSTATE", "SQL", "PDO", "MariaDB", "MySQL", "SQLite", "Exception", "syntax", "://", "Koneksi gagal")
        return tr(if (e.isBlank() || e.length > 140 || teknis.any { e.contains(it, true) }) fallback else e)
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        lang = prefs().getString("bahasa", "id") ?: "id"
        resolveDark()
        cookies = prefs().getString("cookies", "") ?: ""
        root = FrameLayout(this); root.setBackgroundColor(BG); setContentView(root)
        // Sudah pernah ketahuan wajib update: kunci SEBELUM menu apa pun tampil,
        // render login/Buat di bawahnya tidak bisa menimpa overlay (clearRoot).
        if (prefs().getInt("min_version_code", 0) > VERSION_CODE)
            tampilForceUpdate("", "", "")
        if (cookies.isNotEmpty()) {
            showLoading("Memuat aplikasi…")
            api("GET", "me") { code, j ->
                if (code == 200) { me = j.getJSONObject("user"); daftarPush(); if (can("buat") || can("pricelist")) loadServices { showShell() } else showShell() }
                else { cookies = ""; prefs().edit().remove("cookies").apply(); showLogin() }
            }
        } else showLogin()
        bersihStorageOtomatis()
        cekUpdateOtomatis()
        flushError()
    }
    // Back Android: popup terbuka ditutup dialog sendiri (animasi turun).
    // Di menu selain Buat: balik ke Buat. Di Buat: konfirmasi keluar dulu.
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (forceLocked) { toast("Update wajib"); return }
        if (me != null && tab == "report" && reportPeriode.isNotEmpty()) {
            reportPeriode = ""; switchTab("report"); return
        }
        if (me != null && tab != "buat" && can("buat")) { switchTab("buat"); return }
        if (me == null) { super.onBackPressed(); return }
        val msg = tv("Anda ingin keluar aplikasi?", 16f, INK)
        roundedDialog("", msg, "Keluar aplikasi", {
            if (reducedMotion()) finish()
            else ui.postDelayed({ finish() }, 260)
        }, "Batal")
    }
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Pakai newConfig langsung: resources.configuration bisa belum ke-update
        // saat callback ini jalan, itu yang bikin Ikut HP terasa tidak bereaksi.
        if (temaPilihan() == "sistem") {
            val was = dark; resolveDark(newConfig)
            if (was != dark && ::root.isInitialized) {
                root.setBackgroundColor(BG)
                if (me != null) showShell(tab) else showLogin()
            }
        }
    }
    override fun onResume() {
        super.onResume()
        if (::root.isInitialized) cekUpdateOtomatis()
        // Tema HP diganti saat aplikasi di background: samakan lagi tanpa restart.
        if (temaPilihan() == "sistem" && ::root.isInitialized) {
            val was = dark; resolveDark()
            if (was != dark) {
                root.setBackgroundColor(BG)
                if (me != null) showShell(tab) else showLogin()
            }
        }
    }
    // Bersihkan root TANPA menghapus overlay force update / banner.
    // Bug v1.0.0: showShell pakai root.removeAllViews(), overlay wajib yang
    // baru tampil ikut terhapus render Buat, layar wajib cuma muncul sebentar.
    fun clearRoot() {
        val keep = listOfNotNull(softBanner, forceOverlay)
        keep.forEach { root.removeView(it) }
        root.removeAllViews()
        keep.forEach { root.addView(it) }
        // Render sesudah ini menambah view baru; overlay wajib harus tetap
        // paling atas. Elevation di tampilForceUpdate + bringToFront sesudah
        // render sinkron selesai (post) menjaga urutannya.
        if (forceLocked) root.post { forceOverlay?.bringToFront() }
    }
    fun showLoading(msg: String) {
        clearRoot()
        val wrap = LinearLayout(this); wrap.orientation = LinearLayout.VERTICAL
        wrap.gravity = Gravity.CENTER; wrap.setPadding(dp(24), dp(24), dp(24), dp(24))
        wrap.addView(tv("AtharClean", 30f, DARK, true).apply { gravity = Gravity.CENTER })
        wrap.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(16)) })
        wrap.addView(loadingView(msg))
        root.addView(wrap, FrameLayout.LayoutParams(-1, -1))
    }
    fun loadServices(done: () -> Unit) {
        api("GET", "services") { code, j ->
            if (code == 200) {
                services = j.optJSONArray("services") ?: JSONArray()
                val cats = j.optJSONArray("categories")
                if (cats != null) kategoriList = (0 until cats.length()).map { cats.optString(it) }
            }
            else toast(errOf(j, "Gagal muat pricelist"))
            done()
        }
    }

    // ---------- LOGIN ----------
    fun showLogin() {
        clearRoot()
        val scroll = ScrollView(this)
        val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(24), dp(56), dp(24), dp(24))
        val logo = tv("AtharClean", 34f, DARK, true); col.addView(logo)
        col.addView(tv("Invoice cleaner — masuk dulu ya", 16f, MUTED))
        col.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(28)) })
        val c = card()
        c.addView(tv("Masuk", 20f, INK, true))
        c.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(12)) })
        val user = input("Email")
        val pin = input("Password", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        val remember = CheckBox(this); remember.text = tr("Ingat saya di HP ini"); remember.textSize = 15f; remember.setTextColor(INK); remember.isChecked = true
        val err = tv("", 14f, ERR)
        val masuk = btn("Masuk", BLUE)
        masuk.setOnClickListener {
            masuk.isEnabled = false; masuk.text = tr("Memproses…"); err.text = tr("")
            val b = JSONObject().put("user", user.text.toString().trim())
                .put("pin", pin.text.toString()).put("remember", remember.isChecked)
            api("POST", "login", b) { code, j ->
masuk.isEnabled = true; masuk.text = tr("Masuk")
                if (code == 200) {
                    me = j.getJSONObject("user")
                    if (remember.isChecked) prefs().edit().putString("cookies", cookies).apply()
                    daftarPush()
                    if (can("buat") || can("pricelist")) loadServices { showShell() } else showShell()
                } else err.text = errOf(j, "Login gagal")
            }
        }
        c.addView(user); c.addView(pin); c.addView(remember); c.addView(err)
        c.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
        c.addView(masuk); col.addView(c)
        scroll.addView(col); root.addView(scroll, FrameLayout.LayoutParams(-1, -1))
    }


    // ---------- SWIPE HORIZONTAL ANTAR MENU ----------
    inner class SwipeContent : FrameLayout(this@MainActivity) {
        private var downX = 0f; private var downY = 0f
        private var menyeret = false; private var dariInput = false
        private var tracker: VelocityTracker? = null
        private val slop = ViewConfiguration.get(this@MainActivity).scaledTouchSlop
        private fun adaInputDi(v: View, x: Float, y: Float): Boolean {
            if (!v.isShown) return false
            val loc = IntArray(2); v.getLocationOnScreen(loc)
            val diDalam = x >= loc[0] && x <= loc[0] + v.width && y >= loc[1] && y <= loc[1] + v.height
            if (!diDalam) return false
            if (v is EditText) return true
            if (v is ViewGroup) for (i in 0 until v.childCount) if (adaInputDi(v.getChildAt(i), x, y)) return true
            return false
        }
        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
            if (swipeAnimating || tabOrder.size < 2) return super.onInterceptTouchEvent(ev)
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX; downY = ev.rawY; menyeret = false
                    dariInput = adaInputDi(this, ev.rawX, ev.rawY)
                    tracker?.recycle(); tracker = VelocityTracker.obtain(); tracker?.addMovement(ev)
                }
                MotionEvent.ACTION_MOVE -> {
                    tracker?.addMovement(ev)
                    val dx = ev.rawX - downX; val dy = ev.rawY - downY
                    // Horizontal jelas saja yang diambil; vertikal tetap scroll, search tidak diganggu.
                    if (!menyeret && !dariInput && kotlin.math.abs(dx) > slop &&
                        kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.25f) {
                        menyeret = true
                        parent?.requestDisallowInterceptTouchEvent(true)
                        swipeGerak(dx - kotlin.math.sign(dx) * slop)
                        return true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> menyeret = false
            }
            return super.onInterceptTouchEvent(ev)
        }
        override fun onTouchEvent(ev: MotionEvent): Boolean {
            if (!menyeret) return super.onTouchEvent(ev)
            tracker?.addMovement(ev)
            when (ev.actionMasked) {
                MotionEvent.ACTION_MOVE -> swipeGerak(ev.rawX - downX - kotlin.math.sign(ev.rawX - downX) * slop)
                MotionEvent.ACTION_UP -> {
                    tracker?.computeCurrentVelocity(1000)
                    val vel = tracker?.xVelocity ?: 0f
                    tracker?.recycle(); tracker = null; menyeret = false
                    swipeLepas(ev.rawX - downX - kotlin.math.sign(ev.rawX - downX) * slop, vel, false)
                }
                MotionEvent.ACTION_CANCEL -> {
                    tracker?.recycle(); tracker = null; menyeret = false
                    swipeLepas(ev.rawX - downX, 0f, true)
                }
            }
            return true
        }
    }
    fun tetanggaTab(arah: Int): String? {
        val i = tabOrder.indexOf(tab)
        return tabOrder.getOrNull(i + arah)
    }
    fun pillKe(key: String, animasi: Boolean) {
        val pill = pillView ?: return
        val cell = tabViews[key] ?: return
        cell.post {
            if (cell.width == 0) return@post
            val lp = pill.layoutParams as FrameLayout.LayoutParams
            if (lp.width != cell.width) { lp.width = cell.width; pill.layoutParams = lp }
            val target = cell.left.toFloat()
            if (animasi && !reducedMotion() && pill.translationX != 0f)
                pill.animate().translationX(target).setDuration(340).setInterpolator(EASE_OUT).start()
            else { pill.animate().cancel(); pill.translationX = target }
        }
    }
    fun pageView(key: String): View {
        pageCache[key]?.let {
            // Halaman kosong di cache (mis. render gagal saat prewarm) jangan
            // dipakai lagi: buang dan bangun ulang, biar tidak blank permanen.
            val isi = (it as? ScrollView)?.getChildAt(0) as? ViewGroup
            if (isi != null && isi.childCount == 0) pageCache.remove(key)
            else { (it.parent as? ViewGroup)?.removeView(it); return it }
        }
        val v = when (key) {
            "buat" -> viewBuat(); "report" -> viewReport(); "customer" -> viewCustomer()
            "pricelist" -> viewPricelist(); "akun" -> viewAkun(); else -> viewSetting()
        }
        pageCache[key] = v; return v
    }
    // Siapkan halaman tetangga saat idle, biar swipe pertama pun tidak
    // membangun view berat di tengah gerakan jari.
    fun prewarmTetangga() {
        if (reducedMotion()) return
        content.postDelayed({
            if (swipeAnimating || swipeNeighbor != null) return@postDelayed
            for (arah in intArrayOf(-1, 1)) {
                val k = tetanggaTab(arah) ?: continue
                if (!pageCache.containsKey(k)) pageView(k)
            }
        }, 700)
    }
    fun lepasNeighbor() {
        swipeNeighbor?.let { it.animate().cancel(); it.translationX = 0f
            it.setLayerType(View.LAYER_TYPE_NONE, null); content.removeView(it) }
        swipeNeighbor = null; swipeNeighborKey = null; swipeArah = 0
    }
    // Dua halaman berdampingan ngikut jari real-time (gaya ViewPager):
    // halaman sekarang + tetangga geser bareng, tidak ada fade/teleport.
    fun swipeGerak(dx: Float) {
        if (reducedMotion()) return
        val w = maxOf(content.width, 1).toFloat()
        val arah = if (dx < 0) 1 else -1 // geser kiri = menu berikutnya
        val tujuanKey = tetanggaTab(arah)
        if (tujuanKey == null) {
            // Ujung menu: rubber-band halus, makin jauh makin berat.
            lepasNeighbor()
            val resist = kotlin.math.sign(dx) * w * 0.18f *
                (1f - kotlin.math.exp(-kotlin.math.abs(dx) / (w * 0.35f)))
            currentPage?.translationX = resist
            return
        }
        if (swipeNeighborKey != tujuanKey) {
            lepasNeighbor()
            val nb = pageView(tujuanKey)
            nb.translationX = arah * w
            nb.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            content.addView(nb, FrameLayout.LayoutParams(-1, -1))
            swipeNeighbor = nb; swipeNeighborKey = tujuanKey; swipeArah = arah
            currentPage?.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
        val geser = dx.coerceIn(-w, w)
        currentPage?.translationX = geser
        swipeNeighbor?.translationX = geser + arah * w
        // Pill toolbar ikut proporsional persis fraksi geser halaman.
        val pill = pillView; val sekarang = tabViews[tab]; val tujuan = tabViews[tujuanKey]
        if (pill != null && sekarang != null && tujuan != null && sekarang.width > 0) {
            val frac = (kotlin.math.abs(geser) / w).coerceIn(0f, 1f)
            pill.animate().cancel()
            pill.translationX = sekarang.left + (tujuan.left - sekarang.left) * frac
        }
    }
    fun swipeLepas(dx: Float, kecepatan: Float, batal: Boolean) {
        val w = maxOf(content.width, dp(320)).toFloat()
        val target = swipeNeighborKey
        val arah = swipeArah
        val cukup = !batal && target != null &&
            (kotlin.math.abs(dx) > w * 0.25f || kotlin.math.abs(kecepatan) > dp(550))
        val kini = currentPage
        if (reducedMotion()) {
            lepasNeighbor(); kini?.translationX = 0f
            if (cukup && target != null) switchTab(target)
            return
        }
        swipeAnimating = true
        // Durasi ikut sisa jarak + kecepatan lepas: terasa spring, bukan snap.
        val sisa = if (cukup) w - kotlin.math.abs(dx) else kotlin.math.abs(dx)
        val dur = (sisa / maxOf(kotlin.math.abs(kecepatan), w * 1.6f) * 1000f)
            .toLong().coerceIn(170, 380)
        val nb = swipeNeighbor
        kini?.animate()?.translationX(if (cukup) -arah * w else 0f)
            ?.setDuration(dur)?.setInterpolator(EASE_OUT)?.start()
        if (nb != null) {
            nb.animate().translationX(if (cukup) 0f else arah * w)
                .setDuration(dur).setInterpolator(EASE_OUT)
                .withEndAction {
                    swipeAnimating = false
                    kini?.translationX = 0f; kini?.setLayerType(View.LAYER_TYPE_NONE, null)
                    if (cukup && target != null) {
                        // Halaman tujuan sudah tampil penuh: tinggal kunci state,
                        // tanpa rebuild / animasi masuk dobel.
                        swipeNeighbor = null; swipeNeighborKey = null; swipeArah = 0
                        nb.translationX = 0f; nb.setLayerType(View.LAYER_TYPE_NONE, null)
                        switchTab(target, nb)
                    } else { lepasNeighbor(); pillKe(tab, true) }
                }.start()
        } else {
            // Rubber-band di ujung: balik halus.
            kini?.animate()?.translationX(0f)?.setDuration(260)?.setInterpolator(EASE_OUT)
                ?.withEndAction { swipeAnimating = false; kini.translationX = 0f }?.start()
            pillKe(tab, true)
        }
    }

    // ---------- SHELL + TOOLBAR BAWAH ----------
    fun isAdmin() = me?.optString("role") == "admin"
    fun showShell(initial: String? = null) {
        clearRoot(); tabViews.clear(); pageCache.clear(); currentPage = null; swipeNeighbor = null; swipeNeighborKey = null
        val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
        // header terang
        val head = LinearLayout(this); head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL; head.setPadding(dp(20), dp(18), dp(16), dp(10))
        val titleCol = LinearLayout(this); titleCol.orientation = LinearLayout.VERTICAL
        titleCol.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        titleCol.addView(tv("AtharClean Invoice", 20f, DARK, true))
        titleCol.addView(tv("${me?.optString("nama")} • ${if (isAdmin()) "Admin" else "Cleaner"}", 13f, MUTED))
        head.addView(titleCol)
        val keluar = tv("Keluar", 15f, BLUE, true); keluar.setPadding(dp(12), dp(10), dp(12), dp(10))
        keluar.background = bg(SOFT, 16)
        keluar.setOnClickListener {
            api("POST", "logout") { _, _ -> }
            cookies = ""; me = null; cart.clear(); cartDiskon.clear(); customItems.clear(); cacheData.clear(); dDiskonPersen = ""; prefs().edit().remove("cookies").apply(); showLogin()
        }
        head.addView(keluar); col.addView(head)
        content = SwipeContent()
        content.layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        col.addView(content)
        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        // total bar melayang (tab buat)
        totalBar = LinearLayout(this); totalBar.orientation = LinearLayout.HORIZONTAL
        totalBar.gravity = Gravity.CENTER_VERTICAL
        totalBar.background = bg(SURFACE, 20, BORDER); totalBar.elevation = dp(8).toFloat()
        totalBar.setPadding(dp(16), dp(10), dp(10), dp(10))
        totalLabel = tv("0 item • Rp0", 16f, INK, true)
        totalLabel.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        totalBar.addView(totalLabel)
        val kirim = btn("Buat Invoice", WA)
        kirim.layoutParams = LinearLayout.LayoutParams(dp(170), dp(52))
        kirim.setOnClickListener { openKirimFlow() }
        totalBar.addView(kirim)
        val tbLp = FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)
        tbLp.setMargins(dp(16), 0, dp(16), dp(96)); root.addView(totalBar, tbLp)
        totalBar.visibility = View.GONE; totalBar.alpha = 0f; totalBarTampil = false
        // toolbar bawah kaca melayang gaya Lorikeet Flow, pill aktif meluncur antar menu
        val barWrap = FrameLayout(this)
        barWrap.background = bg(if (dark) Color.argb(242, 30, 30, 30) else Color.argb(242, 255, 255, 255), 28, BORDER)
        barWrap.elevation = dp(10).toFloat()
        val pill = View(this); pill.background = bg(SOFT, 20)
        // JANGAN MATCH_PARENT: barWrap wrap_content, pill -1 bikin FrameLayout
        // mengukur pill setinggi layar -> toolbar full-screen menutupi halaman.
        pill.layoutParams = FrameLayout.LayoutParams(0, dp(56), Gravity.CENTER_VERTICAL)
        barWrap.addView(pill); pillView = pill
        val bar = LinearLayout(this); bar.orientation = LinearLayout.HORIZONTAL
        bar.setPadding(dp(5), dp(8), dp(5), dp(8)); bar.gravity = Gravity.CENTER_VERTICAL
        barWrap.addView(bar, FrameLayout.LayoutParams(-1, -1))
        val allTabs = listOf("buat" to "Buat", "report" to "Report",
            "customer" to "Customer", "pricelist" to "Pricelist",
            "akun" to "Akun", "setting" to "Setting")
        val tabs = allTabs.filter { can(it.first) }
        tabOrder = tabs.map { it.first }
        tabIcons.clear(); tabLabels.clear()
        for ((key, label) in tabs) {
            val cell = LinearLayout(this); cell.orientation = LinearLayout.VERTICAL
            cell.gravity = Gravity.CENTER_HORIZONTAL
            cell.setPadding(0, dp(7), 0, dp(7))
            cell.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            cell.isClickable = true; pasangTekan(cell)
            val (iv, icon) = iconView(key, MUTED, 22)
            val t = tv(label, if (tabs.size >= 6) 9f else 10f, MUTED, true); t.gravity = Gravity.CENTER; t.isSingleLine = true
            t.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) }
            cell.addView(iv); cell.addView(t)
            cell.setOnClickListener { switchTab(key) }
            tabViews[key] = cell; tabIcons[key] = icon; tabLabels[key] = t; bar.addView(cell)
        }
        val barLp = FrameLayout.LayoutParams(-1, dp(72), Gravity.BOTTOM)
        barLp.setMargins(dp(10), 0, dp(10), dp(16)); root.addView(barWrap, barLp)
        if (tabs.isEmpty()) {
            val t = tv("Akun kamu belum diberi hak akses menu apa pun. Hubungi admin ya.", 16f, MUTED, true)
            t.gravity = Gravity.CENTER; t.setPadding(dp(24), dp(24), dp(24), dp(24))
            content.addView(t)
        } else {
            val awal = when (initial) { "riwayat", "rekap" -> "report"; else -> initial }
            switchTab(if (awal != null && tabs.any { it.first == awal }) awal else tabs.first().first)
        }
    }
    fun switchTab(key: String, sudahTampil: View? = null) {
        if (!can(key)) { toast("Tidak ada hak akses ke menu ini"); return }
        tab = key
        for ((k, v) in tabViews) {
            val active = k == key
            val col = if (active) BLUE else MUTED
            v.background = null
            tabLabels[k]?.setTextColor(col)
            tabIcons[k]?.let { it.color = col; it.invalidateSelf() }
            v.animate().scaleX(if (active) 1.06f else 1f).scaleY(if (active) 1.06f else 1f).setDuration(240).setInterpolator(EASE_OUT).start()
        }
        pillKe(key, sudahTampil == null)
        if (sudahTampil != null) {
            // Hasil swipe: halaman sudah di content, buang halaman lama saja.
            for (i in content.childCount - 1 downTo 0) {
                val ch = content.getChildAt(i)
                if (ch !== sudahTampil) content.removeView(ch)
            }
            currentPage = sudahTampil
        } else {
            content.removeAllViews()
            val page = pageView(key)
            page.translationX = 0f; page.alpha = 1f
            content.addView(page, FrameLayout.LayoutParams(-1, -1))
            currentPage = page
            animasiMasuk(content)
        }
        refreshTotal()
        prewarmTetangga()
    }
    // Scroll dengan pull-to-refresh manual: tarik dari atas >90dp = refresh paksa.
    inner class PullScrollView : ScrollView(this@MainActivity) {
        var onPullRefresh: (() -> Unit)? = null
        var startY = 0f; var startX = 0f; var menarik = false
        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
            if (onPullRefresh == null || scrollY > 0) return super.onInterceptTouchEvent(ev)
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { startY = ev.y; startX = ev.x; menarik = false }
                MotionEvent.ACTION_MOVE -> {
                    val dy = ev.y - startY; val dx = ev.x - startX
                    if (dy > ViewConfiguration.get(context).scaledTouchSlop && dy > kotlin.math.abs(dx) * 1.5f) {
                        menarik = true; return true
                    }
                }
            }
            return super.onInterceptTouchEvent(ev)
        }
        override fun onTouchEvent(ev: MotionEvent): Boolean {
            if (menarik && onPullRefresh != null) {
                val anak = getChildAt(0)
                when (ev.actionMasked) {
                    MotionEvent.ACTION_MOVE -> {
                        val dy = (ev.y - startY).coerceAtLeast(0f)
                        anak?.translationY = minOf(dy * 0.4f, dp(56).toFloat())
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        val dy = ev.y - startY; menarik = false
                        anak?.animate()?.translationY(0f)?.setDuration(if (reducedMotion()) 0 else 260)
                            ?.setInterpolator(EASE_OUT)?.start()
                        if (ev.actionMasked == MotionEvent.ACTION_UP && dy > dp(90)) {
                            toast("Memperbarui…"); onPullRefresh?.invoke()
                        }
                        return true
                    }
                }
            }
            return super.onTouchEvent(ev)
        }
    }
    fun pageScroll(bottomPad: Int = 110, onRefresh: (() -> Unit)? = null): Pair<ScrollView, LinearLayout> {
        val s = PullScrollView(); s.onPullRefresh = onRefresh
        val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(6), dp(16), dp(bottomPad))
        s.addView(col); return s to col
    }

    // ---------- BUAT INVOICE ----------
    // [jumlah item, gross, total diskon item, net sesudah diskon item]
    fun cartHitung(): LongArray {
        var gross = 0L; var disc = 0L
        for ((idx, qty) in cart) {
            val g = Math.round(qty * services.getJSONObject(idx).optLong("harga"))
            val pct = (cartDiskon[idx] ?: 0).coerceIn(0, 100)
            gross += g; disc += Math.round(g * pct / 100.0)
        }
        for (ci in customItems) {
            val g = Math.round(ci.qty * ci.harga)
            val pct = ci.diskonPersen.coerceIn(0, 100)
            gross += g; disc += Math.round(g * pct / 100.0)
        }
        // n = jumlah baris item (qty desimal tidak dihitung satuan).
        return longArrayOf((cart.size + customItems.size).toLong(), gross, disc, gross - disc)
    }
    fun cartTotal(): Pair<Int, Long> { val h = cartHitung(); return h[0].toInt() to h[3] }
    fun diskonInvoiceNominal(net: Long): Long {
        val pct = (dDiskonPersen.toIntOrNull() ?: 0).coerceIn(0, 100)
        return Math.round(net * pct / 100.0)
    }
    var totalBarTampil = false
    // Bar bawah sembunyi saat keranjang kosong; item pertama: muncul twing naik.
    // Kosong lagi / pindah menu: turun ngumpet. Reduced-motion: instan.
    fun refreshTotalBar() {
        if (!::totalBar.isInitialized) return
        val tampil = tab == "buat" && !cartKosong()
        if (tampil == totalBarTampil && (tampil || totalBar.visibility == View.GONE)) return
        totalBarTampil = tampil
        totalBar.animate().cancel()
        if (reducedMotion()) {
            totalBar.visibility = if (tampil) View.VISIBLE else View.GONE
            totalBar.alpha = if (tampil) 1f else 0f; totalBar.translationY = 0f; return
        }
        if (tampil) {
            totalBar.visibility = View.VISIBLE
            totalBar.translationY = dp(90).toFloat(); totalBar.alpha = 0f
            totalBar.animate().translationY(0f).alpha(1f).setDuration(420)
                .setInterpolator(android.view.animation.OvershootInterpolator(1.35f))
                .withEndAction { if (totalBarTampil) { totalBar.translationY = 0f; totalBar.alpha = 1f } }.start()
        } else {
            totalBar.animate().translationY(dp(90).toFloat()).alpha(0f).setDuration(280)
                .setInterpolator(PathInterpolator(0.32f, 0f, 0.67f, 0f))
                .withEndAction { if (!totalBarTampil) { totalBar.visibility = View.GONE; totalBar.translationY = 0f; totalBar.alpha = 0f } }.start()
        }
    }
    // Dialog diskon persen: preset 5/10/15/20 + input bebas 0-100, preview nominal live.
    fun dialogDiskon(judul: String, pctNow: Int, gross: Long, onSave: (Int) -> Unit) {
        val form = LinearLayout(this); form.orientation = LinearLayout.VERTICAL
        val presetRow = LinearLayout(this); presetRow.orientation = LinearLayout.HORIZONTAL
        val inputPct = input("Persen diskon (0-100)", InputType.TYPE_CLASS_NUMBER)
        if (pctNow > 0) inputPct.setText(pctNow.toString())
        val preview = tv("", 15f, BLUE, true)
        fun updPreview() {
            val pct = inputPct.text.toString().toIntOrNull() ?: 0
            preview.text = if (pct in 1..100) tr("Diskon $pct% • −${rp(Math.round(gross * pct / 100.0))} • jadi ${rp(gross - Math.round(gross * pct / 100.0))}")
                else tr("Tanpa diskon")
        }
        for (preset in listOf(0, 5, 10, 15, 20)) {
            val b = btn(if (preset == 0) "0%" else "$preset%", SOFT, BLUE)
            b.textSize = 14f
            b.layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { if (preset != 20) rightMargin = dp(8) }
            b.setOnClickListener { inputPct.setText(if (preset == 0) "" else preset.toString()); updPreview() }
            presetRow.addView(b)
        }
        form.addView(presetRow)
        form.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(12)) })
        form.addView(inputPct); form.addView(preview)
        inputPct.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(e: android.text.Editable?) { updPreview() }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        updPreview()
        roundedDialog(judul, form, "Simpan", {
            val pct = inputPct.text.toString().toIntOrNull() ?: 0
            if (pct !in 0..100) toast("Diskon harus 0 sampai 100 persen.")
            else onSave(pct)
        })
    }
    var totalTampil = 0L; var totalAnim: android.animation.ValueAnimator? = null
    fun refreshTotal() {
        if (!::totalLabel.isInitialized) return
        val (n, total) = cartTotal()
        val target = maxOf(0, total - diskonInvoiceNominal(total))
        refreshTotalBar()
        totalAnim?.cancel()
        if (reducedMotion() || totalTampil == target) {
            totalTampil = target; totalLabel.text = "$n item • ${rp(target)}"; return
        }
        val dari = totalTampil
        totalAnim = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320; interpolator = EASE_OUT
            addUpdateListener {
                val f = it.animatedValue as Float
                totalTampil = dari + ((target - dari) * f).toLong()
                totalLabel.text = "$n item • ${rp(totalTampil)}"
            }
            start()
        }
    }
    fun flyToCart(from: View) {
        if (reducedMotion()) return
        val dot = View(this); dot.background = bg(Color.parseColor("#1565c0"), 99)
        dot.elevation = dp(12).toFloat()
        val size = dp(18)
        // Koordinat tombol yang ditap, relatif ke root. Margin tidak dipakai:
        // animator membaca posisi awal sebelum layout, itu yang bikin mulai dari kiri atas.
        val loc = IntArray(2); from.getLocationInWindow(loc)
        val rootLoc = IntArray(2); root.getLocationInWindow(rootLoc)
        val startX = (loc[0] - rootLoc[0] + from.width / 2 - size / 2).toFloat()
        val startY = (loc[1] - rootLoc[1] + from.height / 2 - size / 2).toFloat()
        root.addView(dot, FrameLayout.LayoutParams(size, size))
        dot.x = startX; dot.y = startY
        val target = IntArray(2); totalBar.getLocationInWindow(target)
        val endX = (target[0] - rootLoc[0] + dp(36)).toFloat()
        val endY = (target[1] - rootLoc[1] + totalBar.height / 2 - size / 2).toFloat()
        dot.animate().x(endX).y(endY).scaleX(0.4f).scaleY(0.4f)
            .setDuration(480).setInterpolator(EASE_IN_OUT).withEndAction {
                root.removeView(dot)
                if (!reducedMotion()) totalBar.animate().scaleX(1.02f).scaleY(1.02f).setDuration(170).setInterpolator(EASE_OUT)
                    .withEndAction { totalBar.animate().scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(EASE_OUT).start() }.start()
            }.start()
    }
    // Label tombol kategori: nama kategori LENGKAP, tidak disingkat.
    // Singkatan bikin bingung (v1.0.3): tombol wrap 2-3 baris saja.

    // Baris tombol Batal + Simpan buat dialog form (validasi dulu, dialog
    // tetap terbuka kalau input belum valid).
    fun formButtons(onBatal: () -> Unit, onSimpan: () -> Unit): LinearLayout {
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
        row.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }
        val batal = btn("Batal", SOFT, BLUE)
        batal.layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(10) }
        batal.setOnClickListener { onBatal() }
        val simpan = btn("Simpan", BLUE)
        simpan.layoutParams = LinearLayout.LayoutParams(0, dp(52), 1.2f)
        simpan.setOnClickListener { onSimpan() }
        row.addView(batal); row.addView(simpan); return row
    }
    fun pantauInput(e: EditText, aksi: () -> Unit) {
        e.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(x: android.text.Editable?) { aksi() }
            override fun beforeTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
        })
    }
    // Item per m² (gorden/karpet): input ukuran desimal, koma Indonesia
    // "13,2" diterima, harga otomatis ukuran x harga per m².
    fun dialogUkuran(idx: Int, s: JSONObject, onDone: () -> Unit) {
        val harga = s.optLong("harga")
        val form = LinearLayout(this); form.orientation = LinearLayout.VERTICAL
        form.addView(tv(s.optString("nama"), 15f, INK, true))
        form.addView(tv("${rp(harga)} per m²", 14f, MUTED).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
        })
        val inputUkuran = input("Ukuran (m²)",
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        cart[idx]?.let { inputUkuran.setText(fmtQty(it)) }
        form.addView(inputUkuran)
        val preview = tv("", 15f, BLUE, true)
        val err = tv("", 14f, ERR, true)
        fun upd() {
            val q = parseQty(inputUkuran.text.toString())
            preview.text = if (q != null) tr("${fmtQty(q, "m²")} × ${rp(harga)} = ${rp(Math.round(q * harga))}") else ""
            if (q != null) err.text = ""
        }
        pantauInput(inputUkuran) { upd() }
        form.addView(preview); form.addView(err)
        lateinit var dialog: Dialog
        form.addView(formButtons({ dialog.dismiss() }) {
            val q = parseQty(inputUkuran.text.toString())
            if (q == null) {
                err.text = tr("Ukuran harus angka lebih dari 0, mis. 13,2.")
                inputUkuran.error = tr("Belum valid"); inputUkuran.requestFocus()
            } else { cart[idx] = q; dialog.dismiss(); onDone() }
        })
        dialog = roundedDialog("Ukuran (m²)", form, null, null, null)
        upd()
    }
    // Item custom bebas di luar pricelist. editIdx -1 = tambah baru.
    fun dialogCustom(editIdx: Int, onDone: () -> Unit) {
        val lama = customItems.getOrNull(editIdx)
        val form = LinearLayout(this); form.orientation = LinearLayout.VERTICAL
        val inputNama = input("Nama item (mis. Cuci karpet masjid)")
        lama?.let { inputNama.setText(it.nama) }
        val inputHarga = input("Harga satuan (Rp)", InputType.TYPE_CLASS_NUMBER)
        lama?.let { inputHarga.setText(it.harga.toString()) }
        val inputQty = input("Qty (boleh desimal, mis. 13,2)",
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        inputQty.setText(lama?.let { fmtQty(it.qty) } ?: "1")
        var satuan = lama?.satuan ?: "pcs"
        val satuanRow = LinearLayout(this); satuanRow.orientation = LinearLayout.HORIZONTAL
        satuanRow.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
        lateinit var updPreview: () -> Unit
        fun renderSatuan() {
            satuanRow.removeAllViews()
            for (opt in listOf("pcs", "m²")) {
                val b = btn(opt, if (opt == satuan) BLUE else SOFT, if (opt == satuan) Color.WHITE else BLUE)
                b.layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f)
                    .apply { if (opt == "pcs") rightMargin = dp(8) }
                b.setOnClickListener { satuan = opt; renderSatuan(); updPreview() }
                satuanRow.addView(b)
            }
        }
        val preview = tv("", 15f, BLUE, true)
        val err = tv("", 14f, ERR, true)
        fun hargaParsed() = inputHarga.text.toString().filter { it.isDigit() }.toLongOrNull()
        updPreview = {
            val h = hargaParsed(); val q = parseQty(inputQty.text.toString())
            preview.text = if (h != null && h > 0 && q != null)
                tr("${fmtQty(q, satuan)} × ${rp(h)} = ${rp(Math.round(q * h))}") else ""
        }
        form.addView(inputNama); form.addView(inputHarga); form.addView(inputQty)
        form.addView(satuanRow); form.addView(preview); form.addView(err)
        pantauInput(inputHarga) { updPreview() }
        pantauInput(inputQty) { updPreview() }
        lateinit var dialog: Dialog
        form.addView(formButtons({ dialog.dismiss() }) {
            val nama = inputNama.text.toString().trim()
            val h = hargaParsed(); val q = parseQty(inputQty.text.toString())
            when {
                nama.length < 2 -> { err.text = tr("Nama item wajib diisi."); inputNama.error = tr("Wajib diisi"); inputNama.requestFocus() }
                h == null || h <= 0 || h > 100_000_000 -> { err.text = tr("Harga satuan harus angka lebih dari 0."); inputHarga.error = tr("Belum valid"); inputHarga.requestFocus() }
                q == null -> { err.text = tr("Qty harus angka lebih dari 0, mis. 13,2."); inputQty.error = tr("Belum valid"); inputQty.requestFocus() }
                else -> {
                    if (lama != null) { lama.nama = nama; lama.harga = h; lama.qty = q; lama.satuan = satuan }
                    else customItems.add(CustomItem(nama, h, q, satuan))
                    dialog.dismiss(); onDone()
                }
            }
        })
        dialog = roundedDialog(if (lama != null) "Ubah item custom" else "Tambah item custom", form, null, null, null)
        renderSatuan(); updPreview()
    }
    fun katLabel(kat: String): String = if (kat == "Semua") "Kategori" else kat
    fun viewBuat(): View {
        // Sticky: judul + Cari layanan + Kategori nempel di atas, daftar layanan scroll di bawahnya.
        val outer = LinearLayout(this); outer.orientation = LinearLayout.VERTICAL
        val head = LinearLayout(this); head.orientation = LinearLayout.VERTICAL
        head.background = bgCorners(BG, 0, 0, 20, 20); head.elevation = dp(4).toFloat()
        head.setPadding(dp(16), dp(6), dp(16), dp(14))
        head.addView(tv("1. Pilih layanan", 18f, INK, true))
        head.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
        val search = input("Cari layanan…")
        search.layoutParams = LinearLayout.LayoutParams(0, dp(64), 1.05f).apply { rightMargin = dp(10); bottomMargin = 0 }
        search.setText(query)
        val katBtn = btn(katLabel(filterKat) + "  ▾", DARK)
        katBtn.textSize = 13.5f; katBtn.isSingleLine = false; katBtn.maxLines = 3
        katBtn.setLineSpacing(0f, 1.1f)
        katBtn.gravity = Gravity.CENTER; katBtn.setPadding(dp(10), dp(4), dp(10), dp(4))
        katBtn.layoutParams = LinearLayout.LayoutParams(0, dp(64), 1f)
        row.addView(search); row.addView(katBtn); head.addView(row)
        outer.addView(head)
        val (scroll, col) = pageScroll(190)
        col.setPadding(dp(16), dp(14), dp(16), dp(190))
        scroll.layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        outer.addView(scroll)
        val listCol = LinearLayout(this); listCol.orientation = LinearLayout.VERTICAL
        col.addView(listCol)
        var triedLoad = false; var qtyBerubah = -1
        fun renderList() {
            listCol.removeAllViews()
            // Item custom bebas: tombol tambah + kartu item custom di keranjang.
            val customBtn = btn("+ Item custom", SURFACE, BLUE)
            customBtn.background = bg(SURFACE, 16, BLUE)
            customBtn.layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(12) }
            customBtn.setOnClickListener { dialogCustom(-1) { renderList(); refreshTotal() } }
            listCol.addView(customBtn)
            for ((ciIdx, ci) in customItems.withIndex()) {
                val grossCi = Math.round(ci.qty * ci.harga)
                val discCi = Math.round(grossCi * ci.diskonPersen / 100.0)
                val cc = card(); cc.background = bg(SOFT, 20, BLUE)
                cc.addView(tv(ci.nama, 16f, INK, true))
                val pillCi = tv("Item custom", 12.5f, BLUE, true)
                pillCi.background = bg(SOFT, 99); pillCi.setPadding(dp(10), dp(5), dp(10), dp(5))
                pillCi.layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) }
                cc.addView(pillCi)
                cc.addView(tv("Di keranjang: ${fmtQty(ci.qty, ci.satuan)} × ${rp(ci.harga)} = ${rp(grossCi - discCi)}", 14f, BLUE, true).apply {
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
                })
                if (ci.diskonPersen > 0)
                    cc.addView(tv("Diskon ${ci.diskonPersen}% • −${rp(discCi)}", 13f, BLUE, true))
                val rowCi = LinearLayout(this); rowCi.orientation = LinearLayout.HORIZONTAL
                rowCi.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
                val ubahCi = btn("Ubah", BLUE)
                ubahCi.layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { rightMargin = dp(8) }
                ubahCi.setOnClickListener { dialogCustom(ciIdx) { renderList(); refreshTotal() } }
                val diskonCi = btn(if (ci.diskonPersen > 0) "Diskon ${ci.diskonPersen}%" else "Diskon %", SURFACE, BLUE)
                diskonCi.background = bg(SURFACE, 14, BLUE)
                diskonCi.layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { rightMargin = dp(8) }
                diskonCi.setOnClickListener {
                    dialogDiskon("Diskon item", ci.diskonPersen, grossCi) { pct ->
                        ci.diskonPersen = pct; renderList(); refreshTotal()
                    }
                }
                val hapusCi = btn("Hapus", SURFACE, Color.parseColor("#c62828"))
                hapusCi.background = bg(SURFACE, 14, Color.parseColor("#c62828"))
                hapusCi.layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f)
                hapusCi.setOnClickListener { customItems.removeAt(ciIdx); renderList(); refreshTotal() }
                rowCi.addView(ubahCi); rowCi.addView(diskonCi); rowCi.addView(hapusCi)
                cc.addView(rowCi)
                listCol.addView(cc)
            }
            if (services.length() == 0) {
                if (!triedLoad) {
                    triedLoad = true
                    listCol.addView(loadingView("Memuat layanan…"))
                    loadServices { renderList() }
                } else {
                    listCol.addView(tv("Layanan belum termuat. Cek koneksi ya.", 15f, MUTED))
                    val retry = btn("Muat ulang layanan", BLUE)
                    retry.setOnClickListener { triedLoad = false; renderList() }
                    listCol.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
                    listCol.addView(retry)
                }
                return
            }
            var shown = 0
            for (i in 0 until services.length()) {
                val s = services.getJSONObject(i)
                if (filterKat != "Semua" && s.optString("kategori") != filterKat) continue
                val nama = s.optString("nama")
                if (query.isNotEmpty() && !nama.lowercase().contains(query.lowercase())) continue
                shown++
                val qty = cart[i] ?: 0.0
                val pctItem = cartDiskon[i] ?: 0
                val hargaItem = s.optLong("harga")
                val c = card()
                if (qty > 0) c.background = bg(SOFT, 20, BLUE)
                // Kartu full-width vertikal: nama -> kategori -> pill treatment
                // -> baris harga + tombol. JANGAN taruh pill+harga sebaris di
                // kolom sempit sebelah tombol: treatment panjang
                // ("Antibakterial Service / Baby Spray") mendorong harga
                // keluar kartu sampai tidak kelihatan (bug v1.3.0).
                val namaTv = tv(nama, 16f, INK, true)
                namaTv.setLineSpacing(0f, 1.18f)
                c.addView(namaTv)
                val detailTv = tv("Kategori: " + s.optString("kategori"), 13f, MUTED)
                detailTv.setLineSpacing(0f, 1.15f)
                detailTv.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) }
                c.addView(detailTv)
                // Pill treatment sendiri, wrap di dalam pill, tanpa ellipsis.
                val pill = tv(s.optString("treatment"), 12.5f, BLUE, true)
                pill.background = bg(SOFT, 99); pill.setPadding(dp(10), dp(5), dp(10), dp(5))
                pill.setLineSpacing(0f, 1.15f)
                pill.layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) }
                c.addView(pill)
                if (qty > 0) {
                    val badgeQty = tv(
                        if (isPerM2(s)) "Di keranjang: ${fmtQty(qty, "m²")} × ${rp(hargaItem)} = ${rp(Math.round(qty * hargaItem))}"
                        else "Di keranjang ×${fmtQty(qty)}", 13f, BLUE, true)
                    badgeQty.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }
                    c.addView(badgeQty)
                    if (i == qtyBerubah) { popHalus(badgeQty); qtyBerubah = -1 }
                }
                // Baris bawah: harga kiri (selalu kelihatan), tombol kanan sejajar.
                val bottom = LinearLayout(this); bottom.orientation = LinearLayout.HORIZONTAL
                bottom.gravity = Gravity.CENTER_VERTICAL
                bottom.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
                val hargaCol = LinearLayout(this); hargaCol.orientation = LinearLayout.VERTICAL
                hargaCol.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(12) }
                if (qty > 0 && pctItem > 0) {
                    val coret = tv(rp(hargaItem), 13.5f, MUTED)
                    coret.paintFlags = coret.paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                    hargaCol.addView(coret)
                    val netUnit = hargaItem - Math.round(hargaItem * pctItem / 100.0)
                    hargaCol.addView(tv(rp(netUnit), 18f, BLUE, true))
                } else {
                    hargaCol.addView(tv(rp(hargaItem), 18f, BLUE, true))
                }
                if (isPerM2(s)) hargaCol.addView(tv("per m²", 12.5f, MUTED))
                bottom.addView(hargaCol)
                if (qty == 0.0) {
                    val plus = btn("+ Tambah", BLUE)
                    plus.layoutParams = LinearLayout.LayoutParams(dp(112), dp(48))
                    plus.setOnClickListener {
                        if (isPerM2(s)) dialogUkuran(i, s) { qtyBerubah = i; renderList(); refreshTotal() }
                        else { cart[i] = 1.0; qtyBerubah = i; refreshTotal(); flyToCart(plus); renderList() }
                    }
                    bottom.addView(plus)
                } else if (isPerM2(s)) {
                    val ubah = btn("Ubah ukuran", BLUE)
                    ubah.layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(8) }
                    ubah.setOnClickListener { dialogUkuran(i, s) { qtyBerubah = i; renderList(); refreshTotal() } }
                    val hapus = btn("Hapus", SURFACE, Color.parseColor("#c62828"))
                    hapus.background = bg(SURFACE, 16, Color.parseColor("#c62828"))
                    hapus.layoutParams = LinearLayout.LayoutParams(dp(96), dp(48))
                    hapus.setOnClickListener {
                        cart.remove(i); cartDiskon.remove(i); qtyBerubah = i; renderList(); refreshTotal()
                    }
                    bottom.addView(ubah); bottom.addView(hapus)
                } else {
                    val minus = btn("−", SURFACE, BLUE)
                    minus.background = bg(SURFACE, 16, BLUE)
                    minus.layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
                    minus.setOnClickListener {
                        val q = (cart[i] ?: 1.0) - 1
                        if (q <= 0) { cart.remove(i); cartDiskon.remove(i) } else cart[i] = q
                        qtyBerubah = i; renderList(); refreshTotal()
                    }
                    val qLabel = tv(fmtQty(qty), 18f, INK, true); qLabel.gravity = Gravity.CENTER
                    qLabel.layoutParams = LinearLayout.LayoutParams(dp(40), -2)
                    val plus = btn("+", BLUE)
                    plus.layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
                    plus.setOnClickListener { cart[i] = (cart[i] ?: 0.0) + 1; qtyBerubah = i; refreshTotal(); flyToCart(plus); renderList() }
                    bottom.addView(minus); bottom.addView(qLabel); bottom.addView(plus)
                }
                c.addView(bottom)
                if (qty > 0) {
                    val grossItem = Math.round(qty * hargaItem)
                    val discItem = Math.round(grossItem * pctItem / 100.0)
                    val diskonBtn = btn(
                        if (pctItem > 0) "Diskon $pctItem% • −${rp(discItem)}" else "Diskon %",
                        SURFACE, BLUE)
                    diskonBtn.background = bg(SURFACE, 14, BLUE)
                    diskonBtn.textSize = 14f
                    diskonBtn.layoutParams = LinearLayout.LayoutParams(-1, dp(44)).apply { topMargin = dp(10) }
                    diskonBtn.setOnClickListener {
                        dialogDiskon("Diskon item", pctItem, grossItem) { pct ->
                            if (pct > 0) cartDiskon[i] = pct else cartDiskon.remove(i)
                            renderList(); refreshTotal()
                        }
                    }
                    c.addView(diskonBtn)
                }
                listCol.addView(c)
            }
            if (shown == 0) listCol.addView(tv("Tidak ada layanan cocok.", 15f, MUTED))
        }
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(e: android.text.Editable?) { query = e.toString(); renderList() }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        katBtn.setOnClickListener {
            val kats = sortedSetOf("Semua")
            kats.addAll(kategoriList)
            for (i in 0 until services.length()) kats.add(services.getJSONObject(i).optString("kategori"))
            val list = LinearLayout(this); list.orientation = LinearLayout.VERTICAL
            lateinit var dialog: Dialog
            for (kat in kats) {
                val selected = kat == filterKat
                val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
                row.gravity = Gravity.CENTER_VERTICAL; row.isClickable = true; pasangTekan(row)
                row.background = bg(if (selected) SOFT else SURFACE, 16, if (selected) BLUE else BORDER)
                row.setPadding(dp(14), dp(13), dp(14), dp(13))
                row.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
                val name = tv(if (kat == "Semua") "Semua kategori" else kat, 15f, if (selected) BLUE else INK, selected)
                name.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                row.addView(name)
                if (selected) row.addView(tv("✓", 17f, BLUE, true))
                row.setOnClickListener {
                    filterKat = kat; katBtn.text = katLabel(kat) + "  ▾"
                    dialog.dismiss(); renderList()
                }
                list.addView(row)
            }
            dialog = roundedDialog("Pilih kategori", list, null, null, "Tutup")
        }
        renderList()
        val hint = card()
        hint.addView(tv("Selanjutnya: data customer & pembayaran", 16f, INK, true))
        hint.addView(tv("Klik Buat Invoice di bawah, nanti muncul popup step by step: 1 Data Customer, 2 Pembayaran, 3 Kirim.", 14f, MUTED))
        col.addView(hint)
        refreshTotal()
        return outer
    }
    fun spinner(items: List<String>): Spinner {
        val sp = Spinner(this)
        sp.adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, items) {
            override fun getView(pos: Int, convert: View?, parent: ViewGroup): View {
                val v = super.getView(pos, convert, parent) as TextView; v.setTextColor(INK); v.text = tr(items[pos]); return v
            }
            override fun getDropDownView(pos: Int, convert: View?, parent: ViewGroup): View {
                val v = super.getDropDownView(pos, convert, parent) as TextView; v.text = tr(items[pos]); return v
            }
        }
        sp.background = bg(SURFACE, 16, BORDER)
        val lp = LinearLayout.LayoutParams(-1, dp(52)); lp.bottomMargin = dp(10); sp.layoutParams = lp
        return sp
    }
    fun simpanKontak(namaRaw: String, waRaw: String) {
        val nama = namaRaw.trim()
        var wa = waRaw.filter { it.isDigit() }
        if (nama.isEmpty() || wa.length < 10) { toast("Isi nama dan nomor WA dulu ya"); return }
        if (wa.startsWith("0")) wa = "62" + wa.substring(1)
        // Intent insert kontak: tanpa izin baca kontak, user konfirmasi di aplikasi kontak.
        val intent = Intent(Intent.ACTION_INSERT).apply {
            type = ContactsContract.Contacts.CONTENT_TYPE
            putExtra(ContactsContract.Intents.Insert.NAME, nama)
            putExtra(ContactsContract.Intents.Insert.PHONE, "+$wa")
            putExtra(ContactsContract.Intents.Insert.PHONE_TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
        }
        try { startActivity(intent) } catch (e: Exception) { toast("Aplikasi kontak tidak ditemukan") }
    }
    // ---------- FLOW KIRIM: POPUP STEP BY STEP ----------
    fun normWa(raw: String): String {
        var d = raw.filter { it.isDigit() }
        if (d.startsWith("0")) d = "62" + d.substring(1)
        else if (d.startsWith("8")) d = "62$d"
        return d
    }
    // Tampilan nomor enak dibaca: 6282121046474 -> +62-821-2104-6474 (grup 3-4-4).
    // Data tersimpan tetap digit normal, ini cuma tampilan.
    fun fmtWa(raw: String): String {
        val d = normWa(raw)
        if (!d.startsWith("62") || d.length < 11) return raw
        val rest = d.substring(2)
        val grup = mutableListOf<String>()
        grup.add(rest.substring(0, 3))
        var i = 3
        while (i < rest.length) { grup.add(rest.substring(i, minOf(i + 4, rest.length))); i += 4 }
        return "+62-" + grup.joinToString("-")
    }
    // Tersensor tapi terformat: +62-812-••••-3456 (pembeda tanpa membuka nomor penuh)
    fun maskWa(raw: String): String {
        val d = normWa(raw)
        if (!d.startsWith("62") || d.length < 11) return raw
        return "+62-" + d.substring(2, 5) + "-••••-" + d.takeLast(4)
    }
    fun fmtTgl(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null" || raw.length < 10) return tr("belum pernah order")
        val bulan = if (en()) listOf("Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec") else listOf("Jan","Feb","Mar","Apr","Mei","Jun","Jul","Agu","Sep","Okt","Nov","Des")
        val p = raw.substring(0, 10).split("-")
        if (p.size != 3) return raw.substring(0, 10)
        val m = p[1].toIntOrNull() ?: return raw.substring(0, 10)
        return "${p[2].trimStart('0')} ${bulan.getOrElse(m - 1) { "" }} ${p[0]}"
    }
    fun validWa(raw: String): Boolean {
        val d = raw.filter { it.isDigit() }
        val local = when {
            d.startsWith("62") -> "0" + d.substring(2)
            d.startsWith("8") -> "0$d"
            else -> d
        }
        return local.matches(Regex("^08\\d{8,13}$"))
    }
    fun stepIndicator(step: Int): LinearLayout {
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val labels = listOf("1\nData Customer", "2\nPembayaran", "3\nKirim")
        for ((i, label) in labels.withIndex()) {
            val n = i + 1
            val t = tv(if (n < step) "✓\n${label.substringAfter("\n")}" else label, 12f,
                if (n == step) Color.WHITE else if (n < step) BLUE else MUTED, true)
            t.gravity = Gravity.CENTER; t.setPadding(dp(4), dp(8), dp(4), dp(8))
            t.background = bg(if (n == step) Color.parseColor("#1565c0") else SOFT, 14)
            t.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                if (i < 2) rightMargin = dp(8)
            }
            row.addView(t)
        }
        return row
    }

    // ---------- PEMBAYARAN: Transfer + rekening + maksimal H+1 ----------
    fun tglId(t: java.util.Calendar): String =
        java.text.SimpleDateFormat("d MMMM yyyy", if (en()) Locale.US else Locale("id", "ID")).format(t.time)
    fun tglBesok(): String = tglId(java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, 1) })
    fun tglH1(createdAt: String): String {
        val t = java.util.Calendar.getInstance()
        try {
            val f = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
            t.time = f.parse(createdAt.take(10)) ?: t.time
        } catch (e: Exception) {}
        t.add(java.util.Calendar.DAY_OF_YEAR, 1)
        return tglId(t)
    }
    fun teksRekening(bank: String, nomor: String, nama: String): String =
        if (nomor.isNotBlank() && nama.isNotBlank())
            tr("Transfer ke ${listOf(bank, nomor).filter { it.isNotBlank() }.joinToString(" ")}") + "\na.n. $nama"
        else tr("Info rekening belum diisi admin. Admin isi di Setting, Rekening pembayaran.")
    fun teksRekeningDari(j: JSONObject?): String = teksRekening(
        j?.optString("bank") ?: "", j?.optString("nomor") ?: "", j?.optString("nama") ?: "")
    fun muatPembayaranInfo(selesai: () -> Unit = {}) {
        apiCache("pay:info", "pembayaran_info") { code, j, _ ->
            if (code == 200) pembayaranInfo = j.optJSONObject("pembayaran")
            selesai()
        }
    }
    fun notePembayaran(metode: String, status: String, rekeningTeks: String, batas: String): String {
        val lines = mutableListOf<String>()
        if (metode == "Transfer") { lines.add(tr("Pembayaran via Transfer")); lines.add(rekeningTeks) }
        if (!status.equals("Lunas", true)) lines.add(tr("Maksimal pembayaran H+1, paling lambat $batas."))
        return lines.joinToString("\n")
    }

    fun openKirimFlow() {
        if (cartKosong()) { toast("Pilih minimal 1 layanan dulu ya"); return }
        val dialog = SheetDialog()
        val sheet = LinearLayout(this); sheet.orientation = LinearLayout.VERTICAL
        sheet.background = bgCorners(SURFACE, 28, 28, 0, 0)
        sheet.setPadding(dp(20), dp(14), dp(20), dp(20))
        pasangSheet(dialog, sheet)
        var refreshInfoBayar: (() -> Unit)? = null
        muatPembayaranInfo { refreshInfoBayar?.invoke() }
        var customerMode = when {
            dClientId > 0 && dRepeatWa.isNotEmpty() && normWa(dWa) == dRepeatWa -> "lama"
            dNama.isNotBlank() || dWa.isNotBlank() -> "baru"
            else -> ""
        }
        var stepSebelumnya = 0
        fun render(step: Int) {
            val arah = if (stepSebelumnya == 0) 0 else if (step > stepSebelumnya) 1 else -1
            stepSebelumnya = step
            sheet.removeAllViews()
            // gagang bottom sheet: seret ke bawah buat nutup
            sheet.addView(gagangSheet())
            sheet.addView(tv("Kirim invoice", 20f, INK, true))
            sheet.addView(tv("Langkah $step dari 3", 13f, MUTED))
            sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
            sheet.addView(stepIndicator(step))
            sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(16)) })
            val err = tv("", 14f, ERR, true)
            fun navRow(backLabel: String?, nextLabel: String, nextColor: Int, onBack: (() -> Unit)?, onNext: () -> Unit): LinearLayout {
                val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
                if (backLabel != null) {
                    val back = btn(backLabel, SOFT, BLUE)
                    back.layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(10) }
                    back.setOnClickListener { onBack?.invoke() }
                    row.addView(back)
                }
                val next = btn(nextLabel, nextColor)
                next.layoutParams = LinearLayout.LayoutParams(0, dp(52), 1.4f)
                next.setOnClickListener { onNext() }
                row.addView(next)
                return row
            }
            when (step) {
                1 -> {
                    // Pilihan dulu: Customer Baru atau Customer Lama. Tidak dicampur autocomplete di form.
                    sheet.addView(tv("Data customer", 17f, INK, true))
                    sheet.addView(tv("Customer-nya baru, atau sudah pernah order?", 13f, MUTED))
                    sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(12)) })
                    fun clearCustomerDraft() {
                        dNama = ""; dAlamat = ""; dWa = ""
                        dClientId = 0; dRepeatCount = 0; dRepeatWa = ""
                    }
                    val pilihanRow = LinearLayout(this); pilihanRow.orientation = LinearLayout.HORIZONTAL
                    fun pilihanCard(mode: String, judul: String, desc: String): LinearLayout {
                        val aktif = customerMode == mode
                        val c = LinearLayout(this); c.orientation = LinearLayout.VERTICAL
                        c.background = bg(if (aktif) SOFT else SURFACE, 20, if (aktif) BLUE else BORDER)
                        c.elevation = dp(2).toFloat(); c.isClickable = true; pasangTekan(c)
                        c.setPadding(dp(14), dp(14), dp(14), dp(14))
                        c.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                            if (mode == "baru") rightMargin = dp(10)
                        }
                        c.addView(tv(if (aktif) "✓ $judul" else judul, 16f, if (aktif) BLUE else INK, true))
                        c.addView(tv(desc, 13f, MUTED))
                        c.setOnClickListener {
                            if (customerMode != mode) { customerMode = mode; clearCustomerDraft(); render(1) }
                        }
                        return c
                    }
                    pilihanRow.addView(pilihanCard("baru", "Customer Baru", "Belum pernah order. Isi nama, alamat, nomor WA."))
                    pilihanRow.addView(pilihanCard("lama", "Customer Lama", "Sudah pernah order. Cari nama atau nomornya."))
                    sheet.addView(pilihanRow)
                    sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(16)) })
                    when (customerMode) {
                        "lama" -> {
                            val terpilih = dClientId > 0 && dRepeatWa.isNotEmpty() && normWa(dWa) == dRepeatWa
                            if (terpilih) {
                                val c = LinearLayout(this); c.orientation = LinearLayout.VERTICAL
                                c.background = bg(SOFT, 20, BLUE); c.setPadding(dp(16), dp(14), dp(16), dp(14))
                                c.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
                                c.addView(tv(dNama, 17f, INK, true))
                                c.addView(tv(maskWa(dWa), 14f, BLUE, true))
                                c.addView(tv("✓ Customer repeat • sudah ${dRepeatCount}x order, ini order ke-${dRepeatCount + 1}", 14f, BLUE, true))
                                sheet.addView(c)
                                sheet.addView(tv("Alamat (boleh diubah kalau pindah)", 13f, MUTED))
                                val alamat = input("Alamat customer"); alamat.setText(dAlamat)
                                sheet.addView(alamat)
                                val ganti = btn("Ganti customer", SOFT, BLUE)
                                ganti.setOnClickListener { clearCustomerDraft(); render(1) }
                                sheet.addView(ganti)
                                sheet.addView(err)
                                sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
                                sheet.addView(navRow("Tutup", "Lanjut ke Pembayaran", BLUE, {
                                    dAlamat = alamat.text.toString(); dialog.dismiss()
                                }) {
                                    dAlamat = alamat.text.toString(); render(2)
                                })
                            } else {
                                sheet.addView(tv("Cari customer lama", 15f, INK, true))
                                sheet.addView(tv("Ketik nama atau nomor WhatsApp-nya, lalu tap customer yang benar. Nama sama dibedakan nomor, alamat, dan order terakhir.", 13f, MUTED))
                                sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
                                val search = input("Cari nama atau nomor customer…")
                                search.layoutParams = LinearLayout.LayoutParams(-1, dp(56)).apply { bottomMargin = dp(10) }
                                sheet.addView(search)
                                val hasil = LinearLayout(this); hasil.orientation = LinearLayout.VERTICAL
                                hasil.addView(tv("Ketik minimal 2 huruf nama atau 3 digit nomor.", 13f, MUTED))
                                sheet.addView(hasil)
                                var cariSeq = 0
                                fun cari(q: String) {
                                    val seq = ++cariSeq
                                    hasil.removeAllViews()
                                    hasil.addView(tv("Mencari customer…", 14f, MUTED, true))
                                    api("GET", "cari_customer&q=" + URLEncoder.encode(q, "UTF-8")) { code, j ->
                                        if (seq != cariSeq) return@api
                                        hasil.removeAllViews()
                                        if (code != 200) {
                                            hasil.addView(tv(errOf(j, "Gagal mencari customer, coba lagi ya."), 14f, ERR, true))
                                            return@api
                                        }
                                        val customers = j.optJSONArray("customers") ?: JSONArray()
                                        if (customers.length() == 0) {
                                            hasil.addView(tv("Customer tidak ketemu. Cek nama/nomornya, atau kalau memang belum pernah order pilih Customer Baru di atas.", 14f, MUTED))
                                            val keBaru = btn("Ini Customer Baru", SOFT, BLUE)
                                            keBaru.layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(10) }
                                            keBaru.setOnClickListener { customerMode = "baru"; clearCustomerDraft(); render(1) }
                                            hasil.addView(keBaru)
                                            return@api
                                        }
                                        hasil.addView(tv("${customers.length()} customer ketemu, tap yang benar ya:", 13f, MUTED, true))
                                        for (i in 0 until customers.length()) {
                                            val cust = customers.getJSONObject(i)
                                            val row = LinearLayout(this); row.orientation = LinearLayout.VERTICAL
                                            row.background = bg(SURFACE, 20, BORDER); row.elevation = dp(2).toFloat()
                                            row.isClickable = true; pasangTekan(row); row.setPadding(dp(16), dp(12), dp(16), dp(12))
                                            row.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
                                            row.addView(tv(cust.optString("nama"), 16f, INK, true))
                                            val alamatPendek = cust.optString("alamat").let {
                                                if (it.length > 46) it.substring(0, 46) + "…" else it
                                            }
                                            row.addView(tv("${maskWa(cust.optString("wa"))}${if (alamatPendek.isNotBlank() && alamatPendek != "null") " — $alamatPendek" else ""}", 13f, MUTED))
                                            val jml = cust.optInt("jumlah_order")
                                            row.addView(tv("Order terakhir ${fmtTgl(cust.optString("terakhir_order"))} • ${jml}x order", 13f, BLUE, true))
                                            row.setOnClickListener {
                                                dNama = cust.optString("nama")
                                                dAlamat = if (cust.optString("alamat") == "null") "" else cust.optString("alamat")
                                                dWa = cust.optString("wa")
                                                dClientId = cust.optInt("id"); dRepeatCount = jml
                                                dRepeatWa = normWa(cust.optString("wa"))
                                                render(1)
                                            }
                                            hasil.addView(row)
                                        }
                                    }
                                }
                                val debounce = Handler(Looper.getMainLooper()); var pending: Runnable? = null
                                search.addTextChangedListener(object : android.text.TextWatcher {
                                    override fun afterTextChanged(e: android.text.Editable?) {
                                        pending?.let { debounce.removeCallbacks(it) }
                                        val q = e?.toString()?.trim() ?: ""; custQ = q
                                        val cukup = q.length >= 2 && (q.any { it.isLetter() } || q.filter { it.isDigit() }.length >= 3)
                                        if (!cukup) {
                                            cariSeq++; hasil.removeAllViews()
                                            hasil.addView(tv("Ketik minimal 2 huruf nama atau 3 digit nomor.", 13f, MUTED))
                                            return
                                        }
                                        pending = Runnable { cari(q) }
                                        debounce.postDelayed(pending!!, 350)
                                    }
                                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                                })
                                sheet.addView(err)
                                sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
                                sheet.addView(navRow("Tutup", "Lanjut ke Pembayaran", BLUE, { dialog.dismiss() }) {
                                    err.text = tr("Pilih customer lama dulu dari hasil pencarian ya.")
                                    search.requestFocus()
                                })
                            }
                        }
                        "baru" -> {
                            sheet.addView(tv("Customer baru: isi nomor WhatsApp dulu, kami cek terdaftar atau belum.", 13f, MUTED))
                            sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
                            // Urutan: Nomor WA -> Nama -> Alamat -> simpan kontak.
                            val wa = input("Nomor WhatsApp * (08…)", InputType.TYPE_CLASS_PHONE); wa.setText(dWa)
                            val nama = input("Nama customer *"); nama.setText(dNama)
                            val alamat = input("Alamat (boleh kosong)"); alamat.setText(dAlamat)
                            val statusNomor = tv("", 13f, BLUE, true)
                            statusNomor.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
                            statusNomor.visibility = View.GONE
                            val notice = LinearLayout(this); notice.orientation = LinearLayout.VERTICAL
                            notice.background = bg(SOFT, 20, BLUE); notice.setPadding(dp(14), dp(12), dp(14), dp(12))
                            notice.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
                            notice.visibility = View.GONE
                            val kontak = btn("Simpan sebagai kontak HP", SOFT, BLUE)
                            kontak.setOnClickListener { simpanKontak(nama.text.toString(), wa.text.toString()) }
                            var cekSeq = 0
                            fun cekNomorTerdaftar() {
                                val typed = wa.text.toString()
                                if (!validWa(typed)) {
                                    notice.visibility = View.GONE; statusNomor.visibility = View.GONE
                                    kontak.text = tr("Simpan sebagai kontak HP"); kontak.isEnabled = true; kontak.alpha = 1f
                                    if (dRepeatWa.isNotEmpty() && normWa(typed) != dRepeatWa) {
                                        dClientId = 0; dRepeatCount = 0; dRepeatWa = ""
                                    }
                                    return
                                }
                                val seq = ++cekSeq
                                statusNomor.text = tr("Mengecek nomor…"); statusNomor.visibility = View.VISIBLE
                                api("GET", "cari_customer&q=" + URLEncoder.encode(typed, "UTF-8")) { code, j ->
                                    if (seq != cekSeq || code != 200) return@api
                                    val customers = j.optJSONArray("customers") ?: JSONArray()
                                    var found: JSONObject? = null
                                    for (i in 0 until customers.length()) {
                                        val cust = customers.getJSONObject(i)
                                        if (normWa(cust.optString("wa")) == normWa(typed)) { found = cust; break }
                                    }
                                    if (found == null) {
                                        notice.visibility = View.GONE
                                        statusNomor.text = tr("Nomor belum terdaftar. Lanjut isi nama dan alamat ya.")
                                        statusNomor.visibility = View.VISIBLE
                                        kontak.text = tr("Simpan sebagai kontak HP"); kontak.isEnabled = true; kontak.alpha = 1f
                                        dClientId = 0; dRepeatCount = 0; dRepeatWa = ""
                                    } else {
                                        val cust = found
                                        dClientId = cust.optInt("id"); dRepeatCount = cust.optInt("jumlah_order")
                                        dRepeatWa = normWa(cust.optString("wa"))
                                        statusNomor.visibility = View.GONE
                                        notice.removeAllViews(); notice.visibility = View.VISIBLE
                                        notice.addView(tv("Nomor ini sudah terdaftar: ${cust.optString("nama")} (${maskWa(cust.optString("wa"))}) • ${cust.optInt("jumlah_order")}x order. Ini customer lama ya.", 14f, INK, true))
                                        val alamatCust = cust.optString("alamat")
                                        if (alamatCust.isNotBlank() && alamatCust != "null")
                                            notice.addView(tv(alamatCust, 13f, MUTED))
                                        notice.addView(tv("Order terakhir ${fmtTgl(cust.optString("terakhir_order"))}", 13f, MUTED))
                                        val pindah = btn("Pakai Customer Lama", BLUE)
                                        pindah.layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(10) }
                                        pindah.setOnClickListener {
                                            dNama = cust.optString("nama")
                                            dAlamat = if (cust.optString("alamat") == "null") "" else cust.optString("alamat")
                                            dWa = cust.optString("wa"); customerMode = "lama"; render(1)
                                        }
                                        notice.addView(pindah)
                                        kontak.text = tr("✓ Sudah tersimpan • Customer repeat")
                                        kontak.isEnabled = false; kontak.alpha = 0.65f
                                    }
                                }
                            }
                            val debounce = Handler(Looper.getMainLooper()); var pending: Runnable? = null
                            wa.addTextChangedListener(object : android.text.TextWatcher {
                                override fun afterTextChanged(e: android.text.Editable?) {
                                    pending?.let { debounce.removeCallbacks(it) }
                                    pending = Runnable { cekNomorTerdaftar() }
                                    debounce.postDelayed(pending!!, 600)
                                }
                                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                            })
                            sheet.addView(wa); sheet.addView(statusNomor); sheet.addView(notice)
                            sheet.addView(nama); sheet.addView(alamat); sheet.addView(kontak)
                            sheet.addView(tv("Biar pas kirim PDF ke WhatsApp tinggal pilih nama kontaknya.", 13f, MUTED))
                            if (validWa(dWa)) cekNomorTerdaftar()
                            sheet.addView(err)
                            sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
                            fun saveBaru() {
                                dNama = nama.text.toString(); dAlamat = alamat.text.toString(); dWa = wa.text.toString()
                                if (dRepeatWa.isNotEmpty() && normWa(dWa) != dRepeatWa) {
                                    dClientId = 0; dRepeatCount = 0; dRepeatWa = ""
                                }
                            }
                            sheet.addView(navRow("Tutup", "Lanjut ke Pembayaran", BLUE, {
                                saveBaru(); dialog.dismiss()
                            }) {
                                saveBaru()
                                when {
                                    !validWa(dWa) -> { err.text = tr("Nomor WhatsApp belum valid. Contoh: 081234567890"); wa.error = tr("Nomor belum valid"); wa.requestFocus() }
                                    dNama.trim().isEmpty() -> { err.text = tr("Nama customer wajib diisi."); nama.error = tr("Wajib diisi"); nama.requestFocus() }
                                    else -> render(2)
                                }
                            })
                        }
                        else -> {
                            sheet.addView(tv("Pilih Customer Baru atau Customer Lama dulu ya, biar datanya tidak dobel.", 14f, MUTED))
                            sheet.addView(err)
                            sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
                            sheet.addView(navRow("Tutup", "Lanjut ke Pembayaran", BLUE, { dialog.dismiss() }) {
                                err.text = tr("Pilih Customer Baru atau Customer Lama dulu ya.")
                            })
                        }
                    }
                }
                2 -> {
                    sheet.addView(tv("Pembayaran", 17f, INK, true))
                    sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
                    // Diskon per item: tiap item tombol Diskon % sendiri.
                    val itemsBox = LinearLayout(this); itemsBox.orientation = LinearLayout.VERTICAL
                    sheet.addView(itemsBox)
                    val ringkasBox = LinearLayout(this); ringkasBox.orientation = LinearLayout.VERTICAL
                    val diskon = input("Diskon invoice (%)", InputType.TYPE_CLASS_NUMBER); diskon.setText(dDiskonPersen)
                    val status = spinner(listOf("Lunas", "DP", "Belum Bayar"))
                    status.setSelection(listOf("Lunas", "DP", "Belum Bayar").indexOf(dStatus).coerceAtLeast(0))
                    val metode = spinner(listOf("Transfer", "Tunai", "QRIS", "Lainnya"))
                    metode.setSelection(listOf("Transfer", "Tunai", "QRIS", "Lainnya").indexOf(dMetode).coerceAtLeast(0))
                    val catatan = input("Catatan (boleh kosong)"); catatan.setText(dCatatan)
                    val infoBayar = tv("", 14f, INK)
                    infoBayar.background = bg(SOFT, 16); infoBayar.setPadding(dp(14), dp(12), dp(14), dp(12))
                    infoBayar.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
                    fun updInfoBayar() {
                        val teks = notePembayaran(metode.selectedItem.toString(), status.selectedItem.toString(),
                            teksRekeningDari(pembayaranInfo), tglBesok())
                        infoBayar.text = teks
                        infoBayar.visibility = if (teks.isBlank()) View.GONE else View.VISIBLE
                    }
                    refreshInfoBayar = { updInfoBayar() }
                    val pilihListener = object : AdapterView.OnItemSelectedListener {
                        override fun onItemSelected(parent: AdapterView<*>?, v: View?, pos: Int, id: Long) { updInfoBayar() }
                        override fun onNothingSelected(parent: AdapterView<*>?) {}
                    }
                    metode.onItemSelectedListener = pilihListener
                    status.onItemSelectedListener = pilihListener
                    updInfoBayar()
                    lateinit var updRingkas: () -> Unit
                    fun renderItems() {
                        itemsBox.removeAllViews()
                        for ((idx, qty) in cart) {
                            val sv = services.getJSONObject(idx)
                            val gross = Math.round(qty * sv.optLong("harga"))
                            val pct = cartDiskon[idx] ?: 0
                            val disc = Math.round(gross * pct / 100.0)
                            val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
                            row.gravity = Gravity.CENTER_VERTICAL
                            row.background = bg(SURFACE, 16, BORDER); row.setPadding(dp(12), dp(10), dp(12), dp(10))
                            row.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
                            val texts = LinearLayout(this); texts.orientation = LinearLayout.VERTICAL
                            texts.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(10) }
                            val nm = tv("${fmtQty(qty, satuanService(sv))} × ${sv.optString("nama")}", 14f, INK, true)
                            nm.setLineSpacing(0f, 1.15f)
                            texts.addView(nm)
                            texts.addView(tv(sv.optString("treatment"), 12.5f, MUTED))
                            if (pct > 0) {
                                val coret = tv(rp(gross), 13f, MUTED)
                                coret.paintFlags = coret.paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                                texts.addView(coret)
                                texts.addView(tv("Diskon $pct% • −${rp(disc)} • jadi ${rp(gross - disc)}", 13f, BLUE, true))
                            } else texts.addView(tv(rp(gross), 14f, BLUE, true))
                            row.addView(texts)
                            val db = btn(if (pct > 0) "$pct%" else "Diskon %", SOFT, BLUE)
                            db.textSize = 14f
                            db.layoutParams = LinearLayout.LayoutParams(dp(96), dp(44))
                            db.setOnClickListener {
                                dialogDiskon("Diskon item", pct, gross) { p2 ->
                                    if (p2 > 0) cartDiskon[idx] = p2 else cartDiskon.remove(idx)
                                    renderItems(); updRingkas(); refreshTotal()
                                }
                            }
                            row.addView(db)
                            itemsBox.addView(row)
                        }
                        for (ci in customItems) {
                            val gross = Math.round(ci.qty * ci.harga)
                            val pct = ci.diskonPersen
                            val disc = Math.round(gross * pct / 100.0)
                            val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
                            row.gravity = Gravity.CENTER_VERTICAL
                            row.background = bg(SURFACE, 16, BORDER); row.setPadding(dp(12), dp(10), dp(12), dp(10))
                            row.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
                            val texts = LinearLayout(this); texts.orientation = LinearLayout.VERTICAL
                            texts.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(10) }
                            texts.addView(tv("${fmtQty(ci.qty, ci.satuan)} × ${ci.nama}", 14f, INK, true))
                            texts.addView(tv("Item custom", 12.5f, MUTED))
                            if (pct > 0) {
                                val coret = tv(rp(gross), 13f, MUTED)
                                coret.paintFlags = coret.paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                                texts.addView(coret)
                                texts.addView(tv("Diskon $pct% • −${rp(disc)} • jadi ${rp(gross - disc)}", 13f, BLUE, true))
                            } else texts.addView(tv(rp(gross), 14f, BLUE, true))
                            row.addView(texts)
                            val db = btn(if (pct > 0) "$pct%" else "Diskon %", SOFT, BLUE)
                            db.textSize = 14f
                            db.layoutParams = LinearLayout.LayoutParams(dp(96), dp(44))
                            db.setOnClickListener {
                                dialogDiskon("Diskon item", pct, gross) { p2 ->
                                    ci.diskonPersen = p2; renderItems(); updRingkas(); refreshTotal()
                                }
                            }
                            row.addView(db)
                            itemsBox.addView(row)
                        }
                    }
                    updRingkas = {
                        val h = cartHitung(); val net = h[3]
                        val pctInv = (diskon.text.toString().toIntOrNull() ?: 0).coerceIn(0, 100)
                        val discInv = Math.round(net * pctInv / 100.0)
                        ringkasBox.removeAllViews()
                        if (h[2] > 0) ringkasBox.addView(tv("Total diskon item: −${rp(h[2])}", 14f, MUTED))
                        ringkasBox.addView(tv("Subtotal sesudah diskon item: ${rp(net)}", 14f, MUTED))
                        if (discInv > 0) ringkasBox.addView(tv("Diskon invoice ($pctInv%): −${rp(discInv)}", 14f, MUTED))
                        ringkasBox.addView(tv("Total bayar: ${rp(maxOf(0, net - discInv))}", 17f, DARK, true))
                    }
                    // Preset diskon invoice keseluruhan, persen juga.
                    val presetRow = LinearLayout(this); presetRow.orientation = LinearLayout.HORIZONTAL
                    presetRow.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
                    for (preset in listOf(0, 5, 10, 15, 20)) {
                        val b = btn(if (preset == 0) "0%" else "$preset%", SOFT, BLUE)
                        b.textSize = 14f
                        b.layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { if (preset != 20) rightMargin = dp(8) }
                        b.setOnClickListener { diskon.setText(if (preset == 0) "" else preset.toString()) }
                        presetRow.addView(b)
                    }
                    diskon.addTextChangedListener(object : android.text.TextWatcher {
                        override fun afterTextChanged(e: android.text.Editable?) { updRingkas() }
                        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    })
                    renderItems(); updRingkas()
                    sheet.addView(tv("Diskon invoice (%)", 13f, MUTED))
                    sheet.addView(diskon); sheet.addView(presetRow)
                    sheet.addView(tv("Status bayar", 13f, MUTED)); sheet.addView(status)
                    sheet.addView(tv("Metode bayar", 13f, MUTED)); sheet.addView(metode)
                    sheet.addView(infoBayar)
                    sheet.addView(catatan); sheet.addView(ringkasBox); sheet.addView(err)
                    sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
                    fun save() {
                        dDiskonPersen = diskon.text.toString(); dCatatan = catatan.text.toString()
                        dStatus = status.selectedItem.toString(); dMetode = metode.selectedItem.toString()
                        refreshTotal()
                    }
                    sheet.addView(navRow("Kembali", "Lanjut ke Ringkasan", BLUE, { save(); render(1) }) {
                        save()
                        val d = dDiskonPersen.toIntOrNull()
                        when {
                            dDiskonPersen.isNotBlank() && d == null -> { err.text = tr("Diskon harus angka."); diskon.error = tr("Harus angka"); diskon.requestFocus() }
                            (d ?: 0) !in 0..100 -> { err.text = tr("Diskon harus 0 sampai 100 persen."); diskon.error = tr("Terlalu besar"); diskon.requestFocus() }
                            else -> render(3)
                        }
                    })
                }
                else -> {
                    val h = cartHitung(); val n = h[0].toInt(); val subtotal = h[3]
                    val diskon = diskonInvoiceNominal(subtotal)
                    val total = maxOf(0, subtotal - diskon)
                    sheet.addView(tv("Ringkasan, cek dulu ya", 17f, INK, true))
                    sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
                    sheet.addView(tv(dNama.trim(), 16f, INK, true))
                    if (dRepeatCount > 0 && normWa(dWa) == dRepeatWa) {
                        val badge = tv("✓ Customer repeat, order ke-${dRepeatCount + 1}", 14f, BLUE, true)
                        badge.background = bg(SOFT, 16); badge.setPadding(dp(12), dp(10), dp(12), dp(10))
                        badge.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8); bottomMargin = dp(4) }
                        sheet.addView(badge)
                    }
                    sheet.addView(tv("WA: ${fmtWa(dWa.trim())}", 14f, MUTED))
                    if (dAlamat.isNotBlank()) sheet.addView(tv(dAlamat.trim(), 14f, MUTED))
                    sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
                    for ((idx, qty) in cart) {
                        val s = services.getJSONObject(idx)
                        val gross = Math.round(qty * s.optLong("harga"))
                        val pct = cartDiskon[idx] ?: 0
                        val disc = Math.round(gross * pct / 100.0)
                        sheet.addView(tv("${fmtQty(qty, satuanService(s))} × ${s.optString("nama")} (${s.optString("treatment")}) — ${rp(gross - disc)}", 14f, INK))
                        if (pct > 0) sheet.addView(tv("Diskon $pct% • −${rp(disc)}", 13f, BLUE, true))
                    }
                    for (ci in customItems) {
                        val gross = Math.round(ci.qty * ci.harga)
                        val disc = Math.round(gross * ci.diskonPersen / 100.0)
                        sheet.addView(tv("${fmtQty(ci.qty, ci.satuan)} × ${ci.nama} (Item custom) — ${rp(gross - disc)}", 14f, INK))
                        if (ci.diskonPersen > 0) sheet.addView(tv("Diskon ${ci.diskonPersen}% • −${rp(disc)}", 13f, BLUE, true))
                    }
                    sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
                    if (h[2] > 0) sheet.addView(tv("Total diskon item: −${rp(h[2])}", 14f, MUTED))
                    if (diskon > 0) sheet.addView(tv("Diskon invoice (${dDiskonPersen.toIntOrNull() ?: 0}%): −${rp(diskon)}", 14f, MUTED))
                    sheet.addView(tv("Total: ${rp(total)}", 19f, DARK, true))
                    sheet.addView(tv("$n item • $dStatus • $dMetode", 14f, MUTED))
                    val noteBayar = notePembayaran(dMetode, dStatus, teksRekeningDari(pembayaranInfo), tglBesok())
                    if (noteBayar.isNotBlank()) {
                        val nb = tv(noteBayar, 14f, INK)
                        nb.background = bg(SOFT, 16); nb.setPadding(dp(14), dp(12), dp(14), dp(12))
                        nb.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
                        sheet.addView(nb)
                    }
                    if (dCatatan.isNotBlank()) sheet.addView(tv("Catatan: ${dCatatan.trim()}", 14f, MUTED))
                    sheet.addView(err)
                    sheet.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
                    lateinit var row: LinearLayout
                    row = navRow("Kembali", "Kirim ke WhatsApp", WA, { render(2) }) {
                        val kirimBtn = row.getChildAt(1) as Button
                        kirimBtn.isEnabled = false; kirimBtn.text = tr("Mengirim…"); err.text = tr("")
                        submitInvoice(total) { ok, msg ->
                            if (ok) dialog.dismiss()
                            else { kirimBtn.isEnabled = true; kirimBtn.text = tr("Kirim ke WhatsApp"); err.text = msg }
                        }
                    }
                    sheet.addView(row)
                }
            }
            if (arah != 0 && !reducedMotion()) {
                sheet.alpha = 0.35f; sheet.translationX = (arah * dp(16)).toFloat()
                sheet.animate().alpha(1f).translationX(0f).setDuration(280).setInterpolator(EASE_OUT).start()
            }
        }
        render(1)
        dialog.show()
    }
    fun submitInvoice(total: Long, done: (Boolean, String) -> Unit) {
        val items = JSONArray()
        for ((idx, qty) in cart) {
            val s = services.getJSONObject(idx)
            items.put(JSONObject().put("service_id", s.optInt("id")).put("nama", s.optString("nama"))
                .put("treatment", s.optString("treatment")).put("qty", qty).put("satuan", satuanService(s))
                .put("harga", s.optLong("harga"))
                .put("diskon_persen", cartDiskon[idx] ?: 0))
        }
        for (ci in customItems) {
            items.put(JSONObject().put("service_id", JSONObject.NULL).put("nama", ci.nama)
                .put("treatment", "Custom").put("qty", ci.qty).put("satuan", ci.satuan)
                .put("harga", ci.harga).put("diskon_persen", ci.diskonPersen))
        }
        val body = JSONObject()
            .put("client", JSONObject().put("id", if (normWa(dWa) == dRepeatWa) dClientId else 0)
                .put("nama", dNama.trim()).put("alamat", dAlamat.trim()).put("wa", dWa.trim()))
            .put("items", items)
            .put("diskon_persen", (dDiskonPersen.toIntOrNull() ?: 0).coerceIn(0, 100))
            .put("status_bayar", dStatus)
            .put("metode_bayar", dMetode)
            .put("catatan", dCatatan.trim())
        api("POST", "create_invoice", body) { code, j ->
            if (code != 200 || j.has("error")) { done(false, errOf(j, "Gagal simpan invoice, coba lagi ya")); return@api }
            val nomor = j.optString("nomor"); val serverTotal = j.optLong("total")
            val nama = dNama.trim()
            val pay = j.optJSONObject("pembayaran")
            val waNote = if (dMetode == "Transfer" && pay?.optBoolean("terisi") == true)
                "\n" + notePembayaran(dMetode, dStatus, teksRekeningDari(pay), tglBesok()) else ""
            sharePdf(nomor, nama, if (en()) "Hello $nama,\nAtharClean invoice $nomor, total ${rp(serverTotal)}.\nInvoice PDF attached.$waNote\nThank you 🙏" else "Halo Kak $nama,\nInvoice $nomor AtharClean total ${rp(serverTotal)}.\nInvoice PDF terlampir.$waNote\nTerima kasih 🙏") {
                cart.clear(); cartDiskon.clear(); customItems.clear(); dNama = ""; dAlamat = ""; dWa = ""; dDiskonPersen = ""; dCatatan = ""
                invalidateCache("report", "customer"); pageCache.remove("buat")
                dClientId = 0; dRepeatCount = 0; dRepeatWa = ""
                dStatus = "Lunas"; dMetode = "Transfer"
                switchTab("buat")
            }
            done(true, "")
        }
    }
    fun invoiceFilename(nomor: String, namaCustomer: String): String {
        var nama = namaCustomer.replace(Regex("[^A-Za-z0-9]+"), "-")
            .replace(Regex("-+"), "-").trim('-')
        if (nama.isBlank()) nama = "Customer"
        if (nama.length > 40) nama = nama.take(40).trimEnd('-')
        return "Invoice-AtharClean-$nomor-$nama.pdf"
    }
    fun sharePdf(nomor: String, namaCustomer: String, text: String, done: () -> Unit = {}) {
        thread {
            try {
                val (code, bytes) = http("GET", "invoice_pdf&nomor=$nomor")
                if (code != 200) { toast("PDF gagal dibuat"); ui.post { done() }; return@thread }
                val dir = File(cacheDir, "shared"); dir.mkdirs()
                val filename = invoiceFilename(nomor, namaCustomer)
                val f = File(dir, filename); f.writeBytes(bytes)
                val uri = Uri.parse("content://id.atharclean.invoice.share/" + Uri.encode(filename))
                ui.post {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT, text)
                        putExtra(Intent.EXTRA_TITLE, filename)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val pm = packageManager
                    val target = listOf("com.whatsapp", "com.whatsapp.w4b")
                        .firstOrNull { pm.getLaunchIntentForPackage(it) != null }
                    try {
                        if (target != null) { intent.setPackage(target); startActivity(intent) }
                        else startActivity(Intent.createChooser(intent, "Kirim invoice"))
                    } catch (e: Exception) {
                        intent.setPackage(null)
                        startActivity(Intent.createChooser(intent, "Kirim invoice"))
                    }
                    done()
                }
            } catch (e: Exception) { toast("Gagal memuat, coba lagi."); ui.post { done() } }
        }
    }

    // ---------- RIWAYAT / REKAP ----------
    fun invoiceCard(inv: JSONObject): LinearLayout {
        val c = card()
        c.addView(tv("${inv.optString("nomor")} • ${rp(inv.optLong("total"))}", 16f, INK, true))
        c.addView(tv("${inv.optString("client_nama")} • ${inv.optString("status_bayar")} • ${inv.optString("created_at")}", 13f, MUTED))
        c.addView(tv("Cleaner: ${inv.optString("cleaner_nama")}", 13f, MUTED))
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
        val lihat = btn("Lihat Invoice", BLUE)
        lihat.layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { rightMargin = dp(8) }
        lihat.setOnClickListener { lihatInvoice(inv) }
        val b = btn("Kirim ulang PDF", SOFT, BLUE)
        b.layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f)
        b.setOnClickListener { kirimUlangPdf(inv) }
        row.addView(lihat); row.addView(b)
        c.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
        c.addView(row)
        c.isClickable = true
        c.setOnClickListener { invoiceDetail(inv) }
        return c
    }
    // Lihat Invoice: halaman invoice native persis tampilan PDF, langsung dari data.
    // Tidak download/render PDF. PDF beneran hanya buat Kirim ulang ke WhatsApp.
    fun lihatInvoice(inv: JSONObject) {
        val nomor = inv.optString("nomor")
        val dialog = SheetDialog()
        val outer = LinearLayout(this); outer.orientation = LinearLayout.VERTICAL
        outer.setPadding(dp(14), dp(10), dp(14), dp(14))
        outer.addView(gagangSheet())
        // Kertas invoice: semua sudut rounded elegan.
        val page = LinearLayout(this); page.orientation = LinearLayout.VERTICAL
        page.background = bg(SURFACE, 24, BORDER); page.elevation = dp(6).toFloat()
        page.clipToOutline = true
        page.outlineProvider = object : android.view.ViewOutlineProvider() {
            override fun getOutline(v: View, outline: android.graphics.Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, dp(24).toFloat())
            }
        }
        // Header biru tua kayak PDF, sudut atas mengikuti kertas.
        val head = LinearLayout(this); head.orientation = LinearLayout.HORIZONTAL
        head.background = bgCorners(Color.parseColor("#0d3f7d"), 24, 24, 0, 0)
        head.setPadding(dp(18), dp(16), dp(18), dp(16))
        val headLeft = LinearLayout(this); headLeft.orientation = LinearLayout.VERTICAL
        headLeft.layoutParams = LinearLayout.LayoutParams(0, -2, 1.25f)
        headLeft.addView(tv("AtharClean", 22f, Color.WHITE, true))
        headLeft.addView(tv("Clean It Like You Mean It", 12f, Color.parseColor("#bcd8f5")))
        headLeft.addView(tv("WA Admin: 0853-5124-2936", 12f, Color.parseColor("#bcd8f5")))
        headLeft.addView(tv("atharclean.id", 12f, Color.parseColor("#bcd8f5")))
        val headRight = LinearLayout(this); headRight.orientation = LinearLayout.VERTICAL
        headRight.gravity = Gravity.END
        headRight.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        headRight.addView(tv("INVOICE", 19f, Color.WHITE, true).apply { gravity = Gravity.END })
        headRight.addView(tv(nomor, 12f, Color.WHITE, true).apply { gravity = Gravity.END })
        headRight.addView(tv(fmtTgl(inv.optString("created_at")), 12f, Color.parseColor("#bcd8f5")).apply { gravity = Gravity.END })
        head.addView(headLeft); head.addView(headRight)
        page.addView(head)
        val body = LinearLayout(this); body.orientation = LinearLayout.VERTICAL
        body.setPadding(dp(18), dp(16), dp(18), dp(18))
        body.addView(tv("Ditagihkan kepada:", 13f, MUTED, true))
        body.addView(tv(inv.optString("client_nama"), 18f, INK, true))
        val alamat = inv.optString("client_alamat")
        if (alamat.isNotBlank() && alamat != "null") body.addView(tv(alamat, 14f, MUTED))
        body.addView(tv("WA: ${fmtWa(inv.optString("client_wa"))}", 14f, MUTED))
        body.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(14)) })
        val meta = LinearLayout(this); meta.orientation = LinearLayout.HORIZONTAL
        val cleanerCol = LinearLayout(this); cleanerCol.orientation = LinearLayout.VERTICAL
        cleanerCol.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        cleanerCol.addView(tv("Cleaner:", 13f, MUTED, true))
        cleanerCol.addView(tv(inv.optString("cleaner_nama").ifBlank { inv.optString("cleaner") }.ifBlank { "-" }, 15f, INK, true))
        val statusCol = LinearLayout(this); statusCol.orientation = LinearLayout.VERTICAL
        statusCol.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        statusCol.addView(tv("Status bayar:", 13f, MUTED, true))
        val statusText = inv.optString("status_bayar") +
            if (inv.optString("metode_bayar").isNotBlank()) " (${inv.optString("metode_bayar")})" else ""
        statusCol.addView(tv(statusText, 15f,
            if (inv.optString("status_bayar").equals("Lunas", true)) Color.parseColor("#0b6b34")
            else Color.parseColor("#e65100"), true))
        meta.addView(cleanerCol); meta.addView(statusCol)
        body.addView(meta)
        body.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(16)) })
        // Tabel layanan kayak PDF: header biru rounded.
        val tableHead = LinearLayout(this); tableHead.orientation = LinearLayout.HORIZONTAL
        tableHead.background = bg(Color.parseColor("#1565c0"), 16)
        tableHead.setPadding(dp(12), dp(10), dp(12), dp(10))
        fun th(text: String, weight: Float, end: Boolean = false): TextView {
            val t = tv(text, 13f, Color.WHITE, true)
            if (end) t.gravity = Gravity.END
            t.layoutParams = LinearLayout.LayoutParams(0, -2, weight)
            return t
        }
        tableHead.addView(th("Layanan", 2.4f)); tableHead.addView(th("Qty", 0.75f))
        tableHead.addView(th("Harga", 1.15f)); tableHead.addView(th("Subtotal", 1.25f, true))
        body.addView(tableHead)
        val itemsBox = LinearLayout(this); itemsBox.orientation = LinearLayout.VERTICAL
        itemsBox.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
        itemsBox.addView(loadingView("Memuat item invoice…"))
        body.addView(itemsBox)
        fun barisDiskon(label: String, nominal: Long) {
            val dRow = LinearLayout(this); dRow.orientation = LinearLayout.HORIZONTAL
            dRow.setPadding(dp(12), dp(10), dp(12), 0)
            dRow.addView(tv(label, 14f, MUTED).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
            dRow.addView(tv("-${rp(nominal)}", 14f, INK))
            body.addView(dRow)
        }
        if (inv.optLong("diskon_item_total") > 0)
            barisDiskon("Total diskon item", inv.optLong("diskon_item_total"))
        val diskon = inv.optLong("diskon")
        if (diskon > 0) {
            val dpct = inv.optInt("diskon_persen")
            barisDiskon(if (dpct > 0) "Diskon invoice ($dpct%)" else "Diskon invoice", diskon)
        }
        val totalBox = LinearLayout(this); totalBox.orientation = LinearLayout.HORIZONTAL
        totalBox.background = bg(SOFT, 16); totalBox.setPadding(dp(14), dp(13), dp(14), dp(13))
        totalBox.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
        totalBox.addView(tv("TOTAL", 16f, DARK, true).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        totalBox.addView(tv(rp(inv.optLong("total")), 17f, DARK, true))
        body.addView(totalBox)
        val catatan = inv.optString("catatan")
        if (catatan.isNotBlank() && catatan != "null") {
            body.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(12)) })
            body.addView(tv("Catatan: $catatan", 14f, MUTED))
        }
        val payBox = tv("", 14f, INK)
        payBox.background = bg(SOFT, 16); payBox.setPadding(dp(14), dp(12), dp(14), dp(12))
        payBox.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
        fun updPayBox(rekTeks: String) {
            val teks = notePembayaran(inv.optString("metode_bayar"), inv.optString("status_bayar"),
                rekTeks, tglH1(inv.optString("created_at")))
            payBox.text = teks
            payBox.visibility = if (teks.isBlank()) View.GONE else View.VISIBLE
        }
        updPayBox(teksRekening(inv.optString("rekening_bank"), inv.optString("rekening_nomor"), inv.optString("rekening_nama")))
        body.addView(payBox)
        body.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(16)) })
        // Footer line-center: garis kiri-kanan, teks terima kasih di tengah.
        val footRow = LinearLayout(this); footRow.orientation = LinearLayout.HORIZONTAL
        footRow.gravity = Gravity.CENTER_VERTICAL
        fun footLine() = View(this).apply {
            background = bg(BORDER, 99)
            layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f)
        }
        footRow.addView(footLine())
        footRow.addView(tv("Terima kasih sudah mempercayakan kebersihan rumah Anda ke AtharClean.", 12.5f, MUTED).apply {
            gravity = Gravity.CENTER; setPadding(dp(12), 0, dp(12), 0)
            layoutParams = LinearLayout.LayoutParams(0, -2, 5f)
        })
        footRow.addView(footLine())
        body.addView(footRow)
        body.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
        body.addView(tv("Rating Google 4,9 dari 216 review. Tanpa biaya transport, bayar setelah selesai.", 12f, MUTED).apply {
            gravity = Gravity.CENTER
        })
        page.addView(body)
        outer.addView(page)
        outer.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(12)) })
        if (!inv.optString("status_bayar").equals("Lunas", true)) {
            val lunasBtn = btn("Tandai Lunas", WA)
            lunasBtn.layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(10) }
            lunasBtn.setOnClickListener { tandaiLunas(inv) { dialog.dismiss(); switchTab(tab) } }
            outer.addView(lunasBtn)
        }
        val actions = LinearLayout(this); actions.orientation = LinearLayout.HORIZONTAL
        val kirim = btn("Kirim ulang PDF", WA)
        kirim.layoutParams = LinearLayout.LayoutParams(0, dp(52), 1.3f).apply { rightMargin = dp(10) }
        kirim.setOnClickListener { dialog.dismiss(); kirimUlangPdf(inv) }
        val tutup = btn("Tutup", SURFACE, BLUE)
        tutup.background = bg(SURFACE, 16, BORDER)
        tutup.layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
        tutup.setOnClickListener { dialog.dismiss() }
        actions.addView(kirim); actions.addView(tutup)
        outer.addView(actions)
        pasangSheet(dialog, outer, maxFrac = 0.96f)
        dialog.show()
        // Item dari data invoice (bukan PDF), halaman di atas sudah langsung tampil.
        api("GET", "invoice_detail&id=" + inv.optInt("id")) { code, j ->
            itemsBox.removeAllViews()
            if (code != 200) {
                itemsBox.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
                itemsBox.addView(tv(errOf(j, "Item invoice gagal dimuat. Coba tutup lalu buka lagi ya."), 14f, ERR))
                return@api
            }
            j.optJSONObject("pembayaran")?.let { updPayBox(teksRekeningDari(it)) }
            val hist = j.optJSONArray("history")
            if (hist != null && hist.length() > 0) {
                val lines = (0 until hist.length()).map { hi ->
                    val h = hist.getJSONObject(hi)
                    "${h.optString("status_dari")} → ${h.optString("status_ke")} • ${h.optString("user_nama")} • ${fmtTgl(h.optString("created_at"))}"
                }
                body.addView(tv("History status pembayaran:\n" + lines.joinToString("\n"), 13f, MUTED).apply {
                    background = bg(SOFT, 16); setPadding(dp(14), dp(12), dp(14), dp(12))
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
                })
            }
            val items = j.optJSONArray("items") ?: JSONArray()
            if (items.length() == 0) {
                itemsBox.addView(tv("Tidak ada item.", 14f, MUTED).apply { setPadding(dp(12), dp(10), dp(12), dp(4)) })
            }
            for (i in 0 until items.length()) {
                val it = items.getJSONObject(i)
                val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
                row.setPadding(dp(12), dp(10), dp(12), dp(10))
                val nameCol = LinearLayout(this); nameCol.orientation = LinearLayout.VERTICAL
                nameCol.layoutParams = LinearLayout.LayoutParams(0, -2, 2.4f)
                nameCol.addView(tv(it.optString("nama"), 14f, INK))
                nameCol.addView(tv(it.optString("treatment"), 12f, MUTED))
                val pctIt = it.optInt("diskon_persen"); val discIt = it.optLong("diskon_nominal")
                if (pctIt > 0 && discIt > 0)
                    nameCol.addView(tv("Diskon $pctIt% • −${rp(discIt)}", 12f, BLUE, true))
                row.addView(nameCol)
                row.addView(tv(fmtQty(it.optDouble("qty"), it.optString("satuan")), 14f, INK).apply {
                    layoutParams = LinearLayout.LayoutParams(0, -2, 0.75f)
                })
                val hargaCol = LinearLayout(this); hargaCol.orientation = LinearLayout.VERTICAL
                hargaCol.layoutParams = LinearLayout.LayoutParams(0, -2, 1.15f)
                if (pctIt > 0 && discIt > 0) {
                    val coret = tv(rp(it.optLong("harga")), 13f, MUTED)
                    coret.paintFlags = coret.paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                    hargaCol.addView(coret)
                    val netUnit = if (it.optDouble("qty") > 0) Math.round(it.optLong("subtotal").toDouble() / it.optDouble("qty")) else it.optLong("subtotal")
                    hargaCol.addView(tv(rp(netUnit), 13f, INK, true))
                } else hargaCol.addView(tv(rp(it.optLong("harga")), 13f, INK))
                row.addView(hargaCol)
                row.addView(tv(rp(it.optLong("subtotal")), 13f, INK, true).apply {
                    gravity = Gravity.END
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1.25f)
                })
                itemsBox.addView(row)
                if (i < items.length() - 1) itemsBox.addView(View(this).apply {
                    background = bg(BORDER, 99)
                    layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply { leftMargin = dp(12); rightMargin = dp(12) }
                })
            }
        }
    }
    // Tandai lunas invoice yang sama (bukan invoice baru). Cleaner hanya invoice
    // sendiri, admin semua — server yang enforce. History tercatat di server,
    // bukti TF tidak disimpan. Selesai -> tawarin kirim ulang PDF.
    fun tandaiLunas(inv: JSONObject, sesudah: () -> Unit = {}) {
        val msg = tv("${inv.optString("nomor")} • ${inv.optString("client_nama")} • Total ${rp(inv.optLong("total"))}", 15f, INK)
        roundedDialog("Invoice ini ditandai lunas?", msg, "Ya, tandai lunas", {
            api("POST", "update_invoice_status",
                JSONObject().put("id", inv.optInt("id")).put("status_bayar", "Lunas")) { code, j ->
                if (code == 200 && !j.has("error")) {
                    inv.put("status_bayar", "Lunas")
                    toast("Invoice ditandai lunas")
                    invalidateCache("report", "customer")
                    sesudah()
                    val m2 = tv(tr("Status pembayaran diubah jadi Lunas. Kirim ulang PDF ke customer?"), 15f, INK)
                    roundedDialog(tr("Tandai Lunas"), m2, "Kirim ulang PDF", { kirimUlangPdf(inv) })
                } else toast(errOf(j, "Gagal ubah status, coba lagi"))
            }
        })
    }
    fun kirimUlangPdf(inv: JSONObject) {
        val terisi = inv.optString("rekening_nomor").isNotBlank() && inv.optString("rekening_nama").isNotBlank()
        val waNote = if (inv.optString("metode_bayar") == "Transfer" && terisi)
            "\n" + notePembayaran("Transfer", inv.optString("status_bayar"),
                teksRekening(inv.optString("rekening_bank"), inv.optString("rekening_nomor"), inv.optString("rekening_nama")),
                tglH1(inv.optString("created_at"))) else ""
        sharePdf(inv.optString("nomor"), inv.optString("client_nama"),
            if (en()) "Hello ${inv.optString("client_nama")},\nAtharClean invoice ${inv.optString("nomor")}, total ${rp(inv.optLong("total"))}.\nInvoice PDF attached.$waNote\nThank you 🙏" else "Halo Kak ${inv.optString("client_nama")},\nInvoice ${inv.optString("nomor")} AtharClean total ${rp(inv.optLong("total"))}.\nInvoice PDF terlampir.$waNote\nTerima kasih 🙏")
    }
    fun invoiceDetail(inv: JSONObject) {
        val lines = mutableListOf(
            "Customer: ${inv.optString("client_nama")}",
            "WhatsApp: ${fmtWa(inv.optString("client_wa"))}")
        if (inv.optString("client_alamat").isNotBlank() && inv.optString("client_alamat") != "null")
            lines.add("Alamat: ${inv.optString("client_alamat")}")
        lines.add("Cleaner: ${inv.optString("cleaner_nama")}")
        lines.add("Tanggal: ${inv.optString("created_at")}")
        if (inv.optLong("diskon_item_total") > 0) lines.add("Total diskon item: -${rp(inv.optLong("diskon_item_total"))}")
        if (inv.optLong("diskon") > 0) {
            val dpct = inv.optInt("diskon_persen")
            lines.add(if (dpct > 0) "Diskon invoice ($dpct%): -${rp(inv.optLong("diskon"))}" else "Diskon invoice: -${rp(inv.optLong("diskon"))}")
        }
        lines.add("Total: ${rp(inv.optLong("total"))}")
        lines.add("Status: ${inv.optString("status_bayar")}")
        if (inv.optString("metode_bayar").isNotBlank()) lines.add("Metode: ${inv.optString("metode_bayar")}")
        val noteDetail = notePembayaran(inv.optString("metode_bayar"), inv.optString("status_bayar"),
            teksRekening(inv.optString("rekening_bank"), inv.optString("rekening_nomor"), inv.optString("rekening_nama")),
            tglH1(inv.optString("created_at")))
        if (noteDetail.isNotBlank()) lines.add(noteDetail)
        if (inv.optString("catatan").isNotBlank() && inv.optString("catatan") != "null")
            lines.add("Catatan: ${inv.optString("catatan")}")
        val form = LinearLayout(this); form.orientation = LinearLayout.VERTICAL
        val info = LinearLayout(this); info.orientation = LinearLayout.VERTICAL
        info.background = bg(SOFT, 16); info.setPadding(dp(14), dp(12), dp(14), dp(12))
        info.addView(tv(lines.joinToString("\n"), 15f, INK))
        form.addView(info)
        form.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(14)) })
        lateinit var dialog: Dialog
        val lihat = btn("Lihat Invoice", BLUE)
        lihat.setOnClickListener { dialog.dismiss(); lihatInvoice(inv) }
        form.addView(lihat)
        form.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
        if (!inv.optString("status_bayar").equals("Lunas", true)) {
            val lunas = btn("Tandai Lunas", WA)
            lunas.setOnClickListener { tandaiLunas(inv) { dialog.dismiss(); switchTab(tab) } }
            form.addView(lunas)
            form.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
        }
        val kirim = btn("Kirim ulang PDF", SOFT, BLUE)
        kirim.setOnClickListener { dialog.dismiss(); kirimUlangPdf(inv) }
        form.addView(kirim)
        if (isAdmin()) {
            form.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
            val hapus = btn("Hapus Invoice", Color.parseColor("#c62828"))
            hapus.setOnClickListener {
                val msg = tv("${inv.optString("nomor")} • ${inv.optString("client_nama")} • Total ${rp(inv.optLong("total"))}\n\nInvoice dan itemnya dihapus permanen, tidak masuk rekap lagi. Data customer tetap tersimpan. Tidak bisa dibatalkan.", 15f, INK)
                roundedDialog("Hapus invoice ini?", msg, "Ya, hapus permanen", {
                    api("POST", "delete_invoice", JSONObject().put("id", inv.optInt("id"))) { code, j ->
                        if (code == 200 && !j.has("error")) {
                            toast("Invoice ${inv.optString("nomor")} dihapus")
                            invalidateCache("report", "customer")
                            dialog.dismiss(); switchTab(tab)
                        } else toast(errOf(j, "Gagal hapus invoice"))
                    }
                })
            }
            form.addView(hapus)
        }
        dialog = roundedDialog(inv.optString("nomor"), form, null, null, "Tutup")
    }
    val PERIODES = listOf("Hari ini" to "hari_ini", "Minggu ini" to "minggu_ini",
        "Bulan ini" to "bulan_ini", "Tahun ini" to "tahun_ini")
    // Report: ringkasan periode (klik = filter) + daftar invoice, satu halaman.
    // Cache instan; refresh background hanya bila basi; pull-to-refresh = paksa.
    fun viewReport(): View {
        val (scroll, col) = pageScroll(110) {
            invalidateCache("report"); switchTab("report")
        }
        var rekapData: JSONObject? = null
        var listData: JSONObject? = null
        var rekapErr = ""
        var listErr = ""
        lateinit var muatList: (Boolean) -> Unit
        lateinit var muatRekap: (Boolean) -> Unit
        lateinit var doRender: () -> Unit
        fun tombolCobaLagi(): View {
            val b = btn("Coba lagi", SOFT, BLUE)
            b.layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(10); bottomMargin = dp(10) }
            b.setOnClickListener {
                rekapErr = ""; listErr = ""; doRender()
                muatRekap(true); muatList(true)
            }
            return b
        }
        fun render() {
            // JANGAN guard tab aktif: halaman ini bisa dibangun saat prewarm/
            // swipe tetangga ketika tab masih menu lain. Guard lama bikin
            // Report kosong permanen di cache (bug v1.0.3).
            col.removeAllViews()
            col.addView(tv("Report", 18f, INK, true))
            col.addView(tv("Ringkasan periode + semua invoice. Tap kartu periode buat filter daftarnya.", 13f, MUTED))
            col.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(12)) })
            if (rekapData == null && rekapErr.isNotEmpty()) {
                col.addView(tv(rekapErr, 15f, MUTED)); col.addView(tombolCobaLagi())
            }
            else if (rekapData == null) col.addView(loadingView("Memuat report…"))
            else {
                // Grid 2x2 kartu periode
                for (r in 0 until 2) {
                    val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
                    for (cIdx in 0 until 2) {
                        val (label, key) = PERIODES[r * 2 + cIdx]
                        val d = rekapData!!.optJSONObject(key) ?: JSONObject()
                        val aktif = reportPeriode == key
                        val c = card()
                        c.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                            if (cIdx == 0) rightMargin = dp(10); bottomMargin = dp(10)
                        }
                        if (aktif) c.background = bg(SOFT, 20, BLUE)
                        val head = LinearLayout(this); head.orientation = LinearLayout.HORIZONTAL
                        head.gravity = Gravity.CENTER_VERTICAL
                        val lab = tv(label, 13f, if (aktif) BLUE else MUTED, true)
                        lab.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                        head.addView(lab)
                        if (aktif) head.addView(tv("✓", 16f, BLUE, true))
                        c.addView(head)
                        c.addView(tv(rp(d.optLong("total")), 20f, DARK, true))
                        c.addView(tv("${d.optInt("n")} invoice", 13f, MUTED))
                        c.isClickable = true
                        c.setOnClickListener {
                            reportPeriode = if (aktif) "" else key
                            listData = null; listErr = ""
                            render(); muatList(false)
                        }
                        row.addView(c)
                    }
                    col.addView(row)
                }
                if (!isAdmin()) col.addView(tv("Report ini hanya invoice kamu sendiri.", 13f, MUTED))
            }
            col.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
            val labelPeriode = PERIODES.firstOrNull { it.second == reportPeriode }?.first
            col.addView(tv(if (labelPeriode == null) "Semua invoice" else "Invoice $labelPeriode", 17f, INK, true))
            col.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
            if (listErr.isNotEmpty()) { col.addView(tv(listErr, 15f, MUTED)); col.addView(tombolCobaLagi()) }
            else if (listData == null) col.addView(loadingView("Memuat daftar invoice…"))
            else {
                val arr = listData!!.optJSONArray("invoices") ?: JSONArray()
                var total = 0L
                for (i in 0 until arr.length()) total += arr.getJSONObject(i).optLong("total")
                col.addView(tv("${arr.length()} invoice • ${rp(total)}", 15f, DARK, true))
                col.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
                if (arr.length() == 0) col.addView(tv(
                    if (reportPeriode.isEmpty()) "Belum ada invoice." else "Belum ada invoice di periode ini.", 15f, MUTED))
                for (i in 0 until arr.length()) col.addView(invoiceCard(arr.getJSONObject(i)))
            }
        }
        muatList = { force ->
            val key = "report:list:" + reportPeriode.ifEmpty { "semua" }
            val action = if (reportPeriode.isEmpty()) "list" else "list&periode=$reportPeriode"
            apiCache(key, action, force) { code, j, _ ->
                if (code == 200) { listData = j; listErr = "" }
                else if (listData == null) listErr = errOf(j, "Gagal memuat report, coba lagi ya.")
                render()
            }
        }
        muatRekap = { force ->
            apiCache("report:rekap", "rekap", force) { code, j, _ ->
                if (code == 200) { rekapData = j; rekapErr = "" }
                else if (rekapData == null) rekapErr = errOf(j, "Gagal memuat report, coba lagi ya.")
                render()
            }
        }
        doRender = { render() }
        render()
        muatRekap(false)
        muatList(false)
        return scroll
    }

    // ---------- CUSTOMER: daftar pernah diinput + detail riwayat invoice ----------
    fun customerCard(c: JSONObject, onClick: () -> Unit): LinearLayout {
        val card = card()
        card.addView(tv(c.optString("nama"), 16f, INK, true))
        card.addView(tv(fmtWa(c.optString("wa")), 14f, BLUE, true))
        val alamat = c.optString("alamat")
        if (alamat.isNotBlank() && alamat != "null") card.addView(tv(alamat, 13f, MUTED))
        card.addView(tv("${c.optInt("jumlah_order")}x order • Terakhir ${fmtTgl(c.optString("terakhir_order"))}", 13f, MUTED))
        card.addView(tv("Total belanja ${rp(c.optLong("total_belanja"))}", 14f, DARK, true))
        card.isClickable = true
        card.setOnClickListener { onClick() }
        return card
    }
    fun viewCustomer(): View {
        val (scroll, col) = pageScroll(110) {
            invalidateCache("customer"); switchTab("customer")
        }
        col.addView(tv("Customer", 18f, INK, true))
        col.addView(tv(if (isAdmin()) "Semua customer yang pernah diinput. Tap buat lihat riwayat invoicenya."
            else "Customer yang pernah kamu invoice. Tap buat lihat riwayat invoicenya.", 13f, MUTED))
        col.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
        val search = input("Cari nama atau nomor customer…")
        search.setText(custQ)
        search.layoutParams = LinearLayout.LayoutParams(-1, dp(56)).apply { bottomMargin = dp(12) }
        col.addView(search)
        // Filter tanggal + urutan pembayaran (permintaan Fahmi 26 Des 2026), chip tap.
        fun chipRow(opsi: List<Pair<String, String>>, aktif: () -> String, pilih: (String) -> Unit): LinearLayout {
            val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
            row.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
            for ((nilai, label) in opsi) {
                val c = tv(label, 13f, if (aktif() == nilai) Color.WHITE else BLUE, true)
                c.background = bg(if (aktif() == nilai) BLUE else SOFT, 99)
                c.setPadding(dp(12), dp(8), dp(12), dp(8)); c.isClickable = true; pasangTekan(c)
                c.layoutParams = LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(8) }
                c.setOnClickListener { pilih(nilai) }
                row.addView(c)
            }
            return row
        }
        val chipPeriode = chipRow(
            listOf("" to "Semua tanggal", "hari" to "Hari ini", "bulan" to "Bulan ini"),
            { custPeriode }) { v -> custPeriode = v; pageCache.remove("customer"); switchTab("customer") }
        col.addView(chipPeriode)
        val chipSort = chipRow(
            listOf("terakhir" to "Order terakhir", "bayar_desc" to "Bayar terbesar", "bayar_asc" to "Bayar terkecil"),
            { custSort }) { v -> custSort = v; pageCache.remove("customer"); switchTab("customer") }
        col.addView(chipSort)
        val hasil = LinearLayout(this); hasil.orientation = LinearLayout.VERTICAL
        col.addView(hasil)
        var seq = 0
        fun muat(q: String) {
            val mySeq = ++seq
            val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            val now = java.util.Date()
            var from = ""; var to = ""
            if (custPeriode == "hari") { from = fmt.format(now); to = from }
            else if (custPeriode == "bulan") {
                val cal = java.util.Calendar.getInstance(); cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
                from = fmt.format(cal.time); to = fmt.format(now)
            }
            var qs = "customers&q=" + URLEncoder.encode(q, "UTF-8") + "&sort=" + custSort
            if (from.isNotEmpty()) qs += "&from=$from&to=$to"
            val cacheKey = "customer:list:$q|$custPeriode|$custSort"
            // Loading hanya bila cache kosong; cache ada = tampil instan.
            if (!cacheData.containsKey(cacheKey)) {
                hasil.removeAllViews(); hasil.addView(loadingView("Memuat customer…"))
            }
            apiCache(cacheKey, qs) { code, j, _ ->
                if (mySeq != seq) return@apiCache
                hasil.removeAllViews()
                if (code != 200) { hasil.addView(tv(errOf(j, "Gagal muat customer"), 15f, MUTED)); return@apiCache }
                val arr = j.optJSONArray("customers") ?: JSONArray()
                hasil.addView(tv("${arr.length()} customer", 14f, DARK, true))
                hasil.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
                if (arr.length() == 0) hasil.addView(tv(
                    if (q.isBlank()) "Belum ada customer. Customer muncul setelah invoice pertama dibuat."
                    else "Customer tidak ketemu. Cek nama atau nomornya ya.", 15f, MUTED))
                for (i in 0 until arr.length()) {
                    val c = arr.getJSONObject(i)
                    hasil.addView(customerCard(c) { showCustomerDetail(c.optInt("id")) })
                }
            }
        }
        val debounce = Handler(Looper.getMainLooper()); var pending: Runnable? = null
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(e: android.text.Editable?) {
                pending?.let { debounce.removeCallbacks(it) }
                val q = e?.toString()?.trim() ?: ""
                pending = Runnable { muat(q) }; debounce.postDelayed(pending!!, 350)
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        muat(custQ.trim())
        return scroll
    }
    fun showCustomerDetail(id: Int) {
        content.removeAllViews()
        val detail = viewCustomerDetail(id); currentPage = detail
        content.addView(detail, FrameLayout.LayoutParams(-1, -1))
        animasiMasuk(content)
    }
    fun viewCustomerDetail(id: Int): View {
        val (scroll, col) = pageScroll()
        val back = tv("‹ Kembali ke Customer", 15f, BLUE, true)
        back.setPadding(0, dp(6), 0, dp(6)); back.isClickable = true; pasangTekan(back)
        back.setOnClickListener { switchTab("customer") }
        col.addView(back)
        if (!cacheData.containsKey("customer:detail:$id"))
            col.addView(loadingView("Memuat detail customer…"))
        apiCache("customer:detail:$id", "customer_detail&id=$id") { code, j, _ ->
            col.removeAllViews(); col.addView(back)
            if (code != 200) { col.addView(tv(errOf(j, "Gagal muat customer"), 15f, MUTED)); return@apiCache }
            val c = j.optJSONObject("customer") ?: JSONObject()
            col.addView(tv(c.optString("nama"), 20f, INK, true))
            col.addView(tv(fmtWa(c.optString("wa")), 15f, BLUE, true))
            val alamat = c.optString("alamat")
            if (alamat.isNotBlank() && alamat != "null") col.addView(tv(alamat, 14f, MUTED))
            col.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
            val ringkas = card()
            ringkas.addView(tv("${c.optInt("jumlah_order")}x order • Terakhir ${fmtTgl(c.optString("terakhir_order"))}", 14f, MUTED))
            ringkas.addView(tv("Total belanja ${rp(c.optLong("total_belanja"))}", 18f, DARK, true))
            col.addView(ringkas)
            col.addView(tv("Riwayat invoice", 17f, INK, true))
            col.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
            val arr = j.optJSONArray("invoices") ?: JSONArray()
            if (arr.length() == 0) col.addView(tv("Belum ada invoice customer ini.", 15f, MUTED))
            for (i in 0 until arr.length()) col.addView(invoiceCard(arr.getJSONObject(i)))
        }
        return scroll
    }

    // ---------- AKUN + HAK AKSES PER GROUP ----------
    val MENU_LABELS = listOf("buat" to "Buat", "report" to "Report",
        "customer" to "Customer", "pricelist" to "Pricelist", "akun" to "Akun", "setting" to "Setting")
    // Menu Akun sendiri: kelola akun user + grup permission akses.
    // Hak akun tetap di-enforce server.
    fun viewAkun(): View {
        val (scroll, col) = pageScroll(110) {
            invalidateCache("akun"); switchTab("akun")
        }
        col.addView(tv("Akun", 18f, INK, true))
        col.addView(tv("Kelola akun user dan hak akses menu per group.", 13f, MUTED))
        col.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
        akunSection(col)
        return scroll
    }
    fun akunSection(col: LinearLayout) {
        val wrap = LinearLayout(this); wrap.orientation = LinearLayout.VERTICAL
        col.addView(wrap)
        fun render() {
            wrap.removeAllViews()
            wrap.addView(tv("Kelola akun", 16f, INK, true))
            wrap.addView(tv("Tambah cleaner atau admin, ubah role, nonaktifkan, reset password.", 13f, MUTED))
            wrap.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
            val tambah = btn("+ Tambah akun", BLUE)
            tambah.setOnClickListener {
                val form = LinearLayout(this); form.orientation = LinearLayout.VERTICAL
                val nama = input("Nama"); val user = input("User (username)")
                val pin = input("Password (min. 4 karakter)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
                val role = spinner(listOf("Cleaner", "Admin"))
                form.addView(nama); form.addView(user); form.addView(pin)
                form.addView(tv("Role", 13f, MUTED)); form.addView(role)
                roundedDialog("Tambah akun", form, "Simpan", {
                    val b = JSONObject().put("nama", nama.text.toString().trim())
                        .put("user", user.text.toString().trim()).put("pin", pin.text.toString())
                        .put("role", if (role.selectedItem.toString() == "Admin") "admin" else "cleaner")
                    api("POST", "create_user", b) { _, j ->
                        if (j.has("error")) toast(errOf(j, "Gagal")) else { toast("Akun ditambah"); invalidateCache("akun"); render() }
                    }
                })
            }
            wrap.addView(tambah)
            wrap.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(12)) })
            val loadingAkun = loadingView("Memuat daftar akun…")
            if (!cacheData.containsKey("akun:users")) wrap.addView(loadingAkun)
            var usersRendered = false
            apiCache("akun:users", "users") { code, j, _ ->
                if (usersRendered) { render(); return@apiCache }
                usersRendered = true
                wrap.removeView(loadingAkun)
                if (code != 200) { wrap.addView(tv(errOf(j, "Gagal muat"), 15f, MUTED)); return@apiCache }
                val arr = j.optJSONArray("users") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val u = arr.getJSONObject(i); val c = card()
                    val aktif = u.optInt("aktif") == 1
                    val isSelf = u.optInt("id") == me?.optInt("id")
                    c.addView(tv("${u.optString("nama")}${if (isSelf) " (kamu)" else ""}${if (aktif) "" else " (nonaktif)"}", 16f, INK, true))
                    c.addView(tv("${u.optString("username")} • ${if (u.optString("role") == "admin") "Admin" else "Cleaner"}", 13f, MUTED))
                    // grid 2 kolom: teks utuh di layar sempit, target sentuh 52dp
                    val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
                    if (!isSelf) {
                        val roleBtn = btn(if (u.optString("role") == "admin") "Jadikan Cleaner" else "Jadikan Admin", SOFT, BLUE)
                        roleBtn.textSize = 14f; roleBtn.layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(8) }
                        roleBtn.setOnClickListener {
                            val newRole = if (u.optString("role") == "admin") "cleaner" else "admin"
                            api("POST", "update_user", JSONObject().put("id", u.optInt("id")).put("role", newRole)) { _, jj ->
                                if (jj.has("error")) toast(errOf(jj, "Gagal")) else { toast("Role diganti"); invalidateCache("akun"); render() }
                            }
                        }
                        row.addView(roleBtn)
                        val toggle = btn(if (aktif) "Nonaktifkan" else "Aktifkan", SOFT, BLUE)
                        toggle.textSize = 14f; toggle.layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
                        toggle.setOnClickListener {
                            api("POST", "update_user", JSONObject().put("id", u.optInt("id")).put("aktif", if (aktif) 0 else 1)) { _, jj ->
                                if (jj.has("error")) toast(errOf(jj, "Gagal")) else { invalidateCache("akun"); render() }
                            }
                        }
                        row.addView(toggle)
                    }
                    val reset = btn("Reset Password", SOFT, BLUE)
                    reset.textSize = 14f; reset.layoutParams = LinearLayout.LayoutParams(-1, dp(52))
                    reset.setOnClickListener {
                        val pin = input("Password baru (min. 4 karakter)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
                        val wrap = LinearLayout(this); wrap.orientation = LinearLayout.VERTICAL; wrap.addView(pin)
                        roundedDialog("Reset Password ${u.optString("nama")}", wrap, "Simpan", {
                            api("POST", "update_user", JSONObject().put("id", u.optInt("id")).put("pin", pin.text.toString())) { _, jj ->
                                toast(if (jj.has("error")) errOf(jj, "Gagal") else "Password diganti")
                            }
                        })
                    }
                    c.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
                    if (!isSelf) { c.addView(row); c.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) }) }
                    c.addView(reset)
                    wrap.addView(c)
                }
                // ---- Hak akses per user group ----
                wrap.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
                wrap.addView(tv("Hak akses per group", 16f, INK, true))
                wrap.addView(tv("Atur menu mana yang boleh dibuka group Admin dan Cleaner. Menu yang dimatikan tidak muncul di aplikasi mereka. Berlaku saat mereka login berikutnya.", 13f, MUTED))
                wrap.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
                val loadingPerm = loadingView("Memuat hak akses…")
                if (!cacheData.containsKey("akun:permissions")) wrap.addView(loadingPerm)
                var permRendered = false
                apiCache("akun:permissions", "permissions") { pcode, pj, _ ->
                    if (permRendered) { render(); return@apiCache }
                    permRendered = true
                    wrap.removeView(loadingPerm)
                    if (pcode != 200) { wrap.addView(tv(errOf(pj, "Gagal muat hak akses"), 15f, MUTED)); return@apiCache }
                    val all = pj.optJSONObject("permissions") ?: JSONObject()
                    for ((group, groupLabel) in listOf("admin" to "Group Admin", "cleaner" to "Group Cleaner")) {
                        val c = card()
                        c.addView(tv(groupLabel, 16f, DARK, true))
                        val gp = all.optJSONObject(group) ?: JSONObject()
                        for ((menu, label) in MENU_LABELS) {
                            val sw = Switch(this)
                            sw.text = tr(label); sw.textSize = 15f; sw.setTextColor(INK)
                            sw.isChecked = gp.optBoolean(menu, false)
                            sw.setPadding(0, dp(6), 0, dp(6))
                            if (group == "admin" && menu == "akun") {
                                sw.isChecked = true; sw.isEnabled = false
                                sw.text = tr("$label (selalu aktif, biar admin tidak terkunci)")
                            } else {
                                sw.setOnCheckedChangeListener { _, checked ->
                                    val b = JSONObject().put("role", group).put("menu", menu).put("allowed", checked)
                                    api("POST", "update_permissions", b) { _, jj ->
                                        if (jj.has("error")) {
                                            toast(errOf(jj, "Gagal simpan hak akses"))
                                            sw.setOnCheckedChangeListener(null); sw.isChecked = !checked
                                            invalidateCache("akun:permissions"); render()
                                        } else {
                                            invalidateCache("akun:permissions")
                                            toast("Hak akses $groupLabel • $label ${if (checked) "dinyalakan" else "dimatikan"}")
                                        }
                                    }
                                }
                            }
                            c.addView(sw)
                        }
                        wrap.addView(c)
                    }
                }
            }
        }
        render()
    }

    // ---------- ADMIN: PRICELIST DINAMIS ----------
    fun viewPricelist(): View {
        val (scroll, col) = pageScroll(110) {
            invalidateCache("pricelist"); switchTab("pricelist")
        }
        fun serviceDialog(existing: JSONObject?, after: () -> Unit) {
            val form = LinearLayout(this); form.orientation = LinearLayout.VERTICAL
            val kat = input("Kategori"); val nama = input("Nama layanan")
            val tr = input("Treatment (Hydrovakum/Ultimate Wash/…)")
            val harga = input("Harga (Rp)", InputType.TYPE_CLASS_NUMBER)
            if (existing != null) {
                kat.setText(existing.optString("kategori")); nama.setText(existing.optString("nama"))
                tr.setText(existing.optString("treatment")); harga.setText(existing.optLong("harga").toString())
            }
            form.addView(kat)
            if (kategoriList.isNotEmpty()) {
                val chipRow = LinearLayout(this); chipRow.orientation = LinearLayout.HORIZONTAL
                val chipScroll = HorizontalScrollView(this); chipScroll.isHorizontalScrollBarEnabled = false
                chipScroll.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
                for (k in kategoriList) {
                    val chip = tv(k, 13f, BLUE, true)
                    chip.background = bg(SOFT, 99); chip.setPadding(dp(12), dp(7), dp(12), dp(7))
                    chip.isClickable = true; pasangTekan(chip)
                    chip.layoutParams = LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(8) }
                    chip.setOnClickListener { kat.setText(k) }
                    chipRow.addView(chip)
                }
                chipScroll.addView(chipRow); form.addView(chipScroll)
            }
            form.addView(nama); form.addView(tr); form.addView(harga)
            roundedDialog(if (existing == null) "Tambah layanan" else "Ubah layanan", form, "Simpan", {
                val b = JSONObject().put("kategori", kat.text.toString().trim())
                    .put("nama", nama.text.toString().trim()).put("treatment", tr.text.toString().trim())
                    .put("harga", harga.text.toString().toLongOrNull() ?: 0)
                if (existing != null) b.put("id", existing.optInt("id"))
                api("POST", if (existing == null) "create_service" else "update_service", b) { _, j ->
                    if (j.has("error")) toast(errOf(j, "Gagal simpan"))
                    else { toast("Pricelist tersimpan"); invalidateCache("pricelist"); loadServices { }; after() }
                }
            })
        }
        // Tab Item: daftar layanan saja (search + filter kategori + tambah/edit/nonaktif).
        fun renderItem(box: LinearLayout, after: () -> Unit) {
            box.addView(tv("Item pricelist: layanan dan harganya.", 13f, MUTED))
            box.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
            val tambah = btn("+ Tambah layanan", BLUE)
            tambah.setOnClickListener { serviceDialog(null) { after() } }
            box.addView(tambah)
            box.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(12)) })
            val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
            val search = input("Cari layanan…")
            search.layoutParams = LinearLayout.LayoutParams(0, dp(64), 1.05f).apply { rightMargin = dp(10); bottomMargin = 0 }
            search.setText(priceQ)
            val katBtn = btn("Semua kategori", DARK)
            katBtn.text = tr(if (priceKat == "Semua") "Semua kategori" else priceKat) + "  ▾"
            katBtn.textSize = 13.5f; katBtn.isSingleLine = false; katBtn.maxLines = 3
            katBtn.setLineSpacing(0f, 1.1f)
            katBtn.gravity = Gravity.CENTER; katBtn.setPadding(dp(10), dp(4), dp(10), dp(4))
            katBtn.layoutParams = LinearLayout.LayoutParams(0, dp(64), 1f)
            row.addView(search); row.addView(katBtn); box.addView(row)
            box.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(12)) })
            val listBox = LinearLayout(this); listBox.orientation = LinearLayout.VERTICAL
            box.addView(listBox)
            var data: JSONArray? = null
            fun draw() {
                val arr = data ?: return
                listBox.removeAllViews()
                var shown = 0
                for (i in 0 until arr.length()) {
                    val sv = arr.getJSONObject(i)
                    if (priceKat != "Semua" && sv.optString("kategori") != priceKat) continue
                    val hay = (sv.optString("nama") + " " + sv.optString("kategori") + " " + sv.optString("treatment")).lowercase()
                    if (priceQ.isNotEmpty() && !hay.contains(priceQ.lowercase())) continue
                    shown++
                    val c = card(); val aktif = sv.optInt("aktif") == 1
                    val namaSv = tv("${sv.optString("nama")} ${if (aktif) "" else "(nonaktif)"}", 15f, INK, true)
                    namaSv.setLineSpacing(0f, 1.18f); c.addView(namaSv)
                    val katSv = tv("Kategori: " + sv.optString("kategori"), 13f, MUTED)
                    katSv.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) }
                    c.addView(katSv)
                    val pillSv = tv(sv.optString("treatment"), 12.5f, BLUE, true)
                    pillSv.background = bg(SOFT, 99); pillSv.setPadding(dp(10), dp(5), dp(10), dp(5))
                    pillSv.setLineSpacing(0f, 1.15f)
                    pillSv.layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) }
                    c.addView(pillSv)
                    val hargaSv = tv(rp(sv.optLong("harga")), 18f, BLUE, true)
                    hargaSv.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
                    c.addView(hargaSv)
                    val rowBtn = LinearLayout(this); rowBtn.orientation = LinearLayout.HORIZONTAL
                    val ubah = btn("Ubah", SOFT, BLUE)
                    ubah.layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { rightMargin = dp(8) }
                    ubah.setOnClickListener { serviceDialog(sv) { after() } }
                    val toggle = btn(if (aktif) "Nonaktifkan" else "Aktifkan", SOFT, BLUE)
                    toggle.layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f)
                    toggle.setOnClickListener {
                        api("POST", "update_service", JSONObject().put("id", sv.optInt("id")).put("aktif", if (aktif) 0 else 1)) { _, _ ->
                            invalidateCache("pricelist"); loadServices { }; after()
                        }
                    }
                    rowBtn.addView(ubah); rowBtn.addView(toggle)
                    c.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
                    c.addView(rowBtn); listBox.addView(c)
                }
                if (shown == 0) listBox.addView(tv("Item tidak ditemukan.", 15f, MUTED))
            }
            search.addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(e: android.text.Editable?) { priceQ = e.toString(); draw() }
                override fun beforeTextChanged(s2: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s2: CharSequence?, a: Int, b: Int, c: Int) {}
            })
            katBtn.setOnClickListener {
                val kats = sortedSetOf("Semua")
                kats.addAll(kategoriList)
                val arr = data
                if (arr != null) for (i in 0 until arr.length()) kats.add(arr.getJSONObject(i).optString("kategori"))
                val list = LinearLayout(this); list.orientation = LinearLayout.VERTICAL
                lateinit var dialog: Dialog
                for (kat in kats) {
                    val selected = kat == priceKat
                    val r = LinearLayout(this); r.orientation = LinearLayout.HORIZONTAL
                    r.gravity = Gravity.CENTER_VERTICAL; r.isClickable = true; pasangTekan(r)
                    r.background = bg(if (selected) SOFT else SURFACE, 16, if (selected) BLUE else BORDER)
                    r.setPadding(dp(14), dp(13), dp(14), dp(13))
                    r.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
                    val name = tv(if (kat == "Semua") "Semua kategori" else kat, 15f, if (selected) BLUE else INK, selected)
                    name.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    r.addView(name)
                    if (selected) r.addView(tv("✓", 17f, BLUE, true))
                    r.setOnClickListener {
                        priceKat = kat
                        katBtn.text = tr(if (kat == "Semua") "Semua kategori" else kat) + "  ▾"
                        dialog.dismiss(); draw()
                    }
                    list.addView(r)
                }
                dialog = roundedDialog("Pilih kategori", list, null, null, "Tutup")
            }
            if (!cacheData.containsKey("pricelist:all")) listBox.addView(loadingView("Memuat pricelist…"))
            apiCache("pricelist:all", "services_all") { code, j, _ ->
                if (pricelistSeg != "item") return@apiCache
                if (code != 200) {
                    listBox.removeAllViews()
                    listBox.addView(tv(errOf(j, "Gagal muat"), 15f, MUTED)); return@apiCache
                }
                allServices = j.optJSONArray("services") ?: JSONArray()
                data = allServices; draw()
            }
        }
        // Tab Kategori: daftar kategori saja (tambah / ubah nama / nonaktifkan).
        fun renderKategori(box: LinearLayout, after: () -> Unit) {
            box.addView(tv("Kategori pricelist: kelompok layanannya.", 13f, MUTED))
            box.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
            val tambahKat = btn("+ Tambah kategori", BLUE)
            tambahKat.setOnClickListener {
                val form = LinearLayout(this); form.orientation = LinearLayout.VERTICAL
                val namaKat = input("Nama kategori")
                form.addView(namaKat)
                roundedDialog("Tambah kategori", form, "Simpan", {
                    api("POST", "create_category", JSONObject().put("nama", namaKat.text.toString().trim())) { _, j ->
                        if (j.has("error")) toast(errOf(j, "Gagal simpan"))
                        else { toast("Kategori tersimpan"); invalidateCache("pricelist"); loadServices { }; after() }
                    }
                })
            }
            box.addView(tambahKat)
            box.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(12)) })
            val katBox = LinearLayout(this); katBox.orientation = LinearLayout.VERTICAL
            box.addView(katBox)
            if (!cacheData.containsKey("pricelist:categories")) katBox.addView(loadingView("Memuat pricelist…"))
            apiCache("pricelist:categories", "categories&all=1") { code, j, _ ->
                if (pricelistSeg != "kategori") return@apiCache
                katBox.removeAllViews()
                if (code != 200) { katBox.addView(tv(errOf(j, "Gagal muat"), 15f, MUTED)); return@apiCache }
                val cats = j.optJSONArray("categories") ?: JSONArray()
                if (cats.length() == 0) katBox.addView(tv("Belum ada kategori. Tap + Tambah kategori.", 15f, MUTED))
                for (ci in 0 until cats.length()) {
                    val cat = cats.getJSONObject(ci); val aktifKat = cat.optInt("aktif") == 1
                    val cc = card()
                    cc.addView(tv("${cat.optString("nama")}${if (aktifKat) "" else " (nonaktif)"}", 15f, INK, true))
                    cc.addView(tv("${cat.optInt("jumlah_layanan")} layanan", 13f, MUTED))
                    val rowKat = LinearLayout(this); rowKat.orientation = LinearLayout.HORIZONTAL
                    val ubahKat = btn("Ubah", SOFT, BLUE)
                    ubahKat.layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { rightMargin = dp(8) }
                    ubahKat.setOnClickListener {
                        val form = LinearLayout(this); form.orientation = LinearLayout.VERTICAL
                        val namaKat = input("Nama kategori"); namaKat.setText(cat.optString("nama"))
                        form.addView(namaKat)
                        roundedDialog("Ubah nama kategori", form, "Simpan", {
                            val b = JSONObject().put("id", cat.optInt("id")).put("nama", namaKat.text.toString().trim())
                            api("POST", "update_category", b) { _, jj ->
                                if (jj.has("error")) toast(errOf(jj, "Gagal simpan"))
                                else { toast("Kategori tersimpan"); invalidateCache("pricelist"); loadServices { }; after() }
                            }
                        })
                    }
                    val toggleKat = btn(if (aktifKat) "Nonaktifkan" else "Aktifkan", SOFT, BLUE)
                    toggleKat.layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f)
                    toggleKat.setOnClickListener {
                        val b = JSONObject().put("id", cat.optInt("id")).put("aktif", if (aktifKat) 0 else 1)
                        api("POST", "update_category", b) { _, jj ->
                            if (jj.has("error")) toast(errOf(jj, "Gagal simpan"))
                            else { invalidateCache("pricelist"); loadServices { }; after() }
                        }
                    }
                    rowKat.addView(ubahKat); rowKat.addView(toggleKat)
                    cc.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
                    cc.addView(rowKat); katBox.addView(cc)
                }
            }
        }
        fun render() {
            col.removeAllViews()
            col.addView(tv("Pricelist", 18f, INK, true))
            col.addView(tv("Kategori dan item pricelist dipisah biar jelas. Ubah di sini, cleaner langsung lihat harga baru.", 13f, MUTED))
            col.addView(tv("*Matras divakum sisi atas + 4 sisi samping. Vakum bolak balik tambah setengah harga normal.", 12f, MUTED))
            col.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(12)) })
            // Segment: Item Pricelist | Kategori, dua daftar terpisah, tidak nyatu lagi.
            val segRow = LinearLayout(this); segRow.orientation = LinearLayout.HORIZONTAL
            segRow.background = bg(SOFT, 99, BORDER); segRow.setPadding(dp(4), dp(4), dp(4), dp(4))
            for ((key, label) in listOf("item" to "Item Pricelist", "kategori" to "Kategori")) {
                val active = pricelistSeg == key
                val cell = tv(label, 15f, if (active) Color.WHITE else MUTED, true)
                cell.gravity = Gravity.CENTER
                cell.setPadding(dp(10), dp(12), dp(10), dp(12))
                if (active) cell.background = bg(Color.parseColor("#1565c0"), 99)
                cell.isClickable = true; cell.isFocusable = true; cell.isSelected = active
                cell.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                pasangTekan(cell)
                cell.setOnClickListener { if (pricelistSeg != key) { pricelistSeg = key; render() } }
                segRow.addView(cell)
            }
            col.addView(segRow)
            col.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(14)) })
            val box = LinearLayout(this); box.orientation = LinearLayout.VERTICAL
            col.addView(box)
            if (pricelistSeg == "kategori") renderKategori(box) { render() } else renderItem(box) { render() }
        }
        render(); return scroll
    }

    // ---------- SETTING + CEK UPDATE ----------
    // Versi DIBACA dari APK terpasang (PackageManager), bukan hardcode.
    // Hardcode lama (37/v1.4.2) tidak ikut naik saat build v1.5.0 (code 38),
    // jadi aplikasi selalu merasa ada update -> loop download.
    val VERSION_CODE: Int get() = try {
        val pi = packageManager.getPackageInfo(packageName, 0)
        if (android.os.Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toInt() else @Suppress("DEPRECATION") pi.versionCode
    } catch (e: Exception) { 0 }
    val VERSION_NAME: String get() = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: ""
    } catch (e: Exception) { "" }
    // Daftar token FCM ke server sesudah login, biar admin bisa kirim push
    // ke HP ini. Izin notifikasi diminta sekali buat semua role.
    fun daftarPush() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 78)
        }
        try {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrEmpty()) {
                    prefs().edit().putString("fcm_token", token).apply()
                    // cookies sesi saat ini (remember-me) dipakai FcmService.
                    if (cookies.isNotEmpty()) prefs().edit().putString("cookies", cookies).apply()
                    FcmService.registerToken(this, token)
                }
            }
        } catch (e: Exception) { /* Firebase belum siap, dicoba login berikutnya */ }
    }
    // Test push notification lokal (admin): channel + izin Android 13+.
    fun testPushNotification() {
        if (!isAdmin()) return
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 77)
            toast("Izinkan notifikasi dulu ya, biar test-nya muncul.")
            return
        }
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel("atharclean_test", "AtharClean", NotificationManager.IMPORTANCE_HIGH))
        }
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "atharclean_test") else Notification.Builder(this)
        val notif = builder.setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(tr("AtharClean Test"))
            .setContentText(tr("Push notification jalan. Ini notifikasi test dari AtharClean."))
            .setContentIntent(open).setAutoCancel(true).build()
        nm.notify(1001, notif)
        toast("Notifikasi test terkirim. Cek panel notifikasi HP ya.")
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 77 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) testPushNotification()
    }
    fun viewSetting(): View {
        val (scroll, col) = pageScroll(110) {
            invalidateCache("pay"); switchTab("setting")
        }
        col.addView(tv("Setting", 18f, INK, true))
        col.addView(tv("Pengaturan saja: rekening, bahasa, tema, penyimpanan, dan update.", 13f, MUTED))
        col.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
        if (canRaw("setting")) {
        // ---- Bahasa Indonesia / English ----
        val bahasaCard = card()
        bahasaCard.addView(tv("Bahasa", 16f, INK, true))
        bahasaCard.addView(tv("Pilih bahasa aplikasi. Tersimpan di HP ini.", 13f, MUTED))
        bahasaCard.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
        val bahasaRow = LinearLayout(this); bahasaRow.orientation = LinearLayout.HORIZONTAL
        for ((key, label) in listOf("id" to "Indonesia", "en" to "English")) {
            val active = lang == key
            val cell = LinearLayout(this); cell.orientation = LinearLayout.VERTICAL
            cell.gravity = Gravity.CENTER_HORIZONTAL
            cell.setPadding(dp(6), dp(12), dp(6), dp(12))
            cell.background = if (active) bg(Color.parseColor("#1565c0"), 16) else bg(SOFT, 16, BORDER)
            cell.isClickable = true; cell.isFocusable = true; cell.isSelected = active
            cell.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { if (key == "id") rightMargin = dp(8) }
            val t = tv(label, 15f, if (active) Color.WHITE else BLUE, true); t.gravity = Gravity.CENTER
            cell.addView(t)
            val cekB = tv(if (active) "✓ Terpilih" else " ", 11f, if (active) Color.WHITE else MUTED, true)
            cekB.gravity = Gravity.CENTER
            cekB.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) }
            cell.addView(cekB)
            cell.setOnClickListener {
                if (lang != key) {
                    lang = key
                    prefs().edit().putString("bahasa", key).commit()
                    tab = "setting"
                    showShell(tab)
                    toast(if (en()) "Language: English" else "Bahasa: Indonesia")
                }
            }
            bahasaRow.addView(cell)
        }
        bahasaCard.addView(bahasaRow); col.addView(bahasaCard)
        // ---- Tampilan / dark mode ----
        val temaCard = card()
        temaCard.addView(tv("Tampilan", 16f, INK, true))
        temaCard.addView(tv("Pilih terang, gelap, atau ikut setting HP. Tersimpan di HP ini.", 13f, MUTED))
        temaCard.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
        val temaRow = LinearLayout(this); temaRow.orientation = LinearLayout.HORIZONTAL
        val temaNow = temaPilihan()
        for ((key, label) in listOf("terang" to "Terang", "gelap" to "Gelap", "sistem" to "Ikut HP")) {
            val active = temaNow == key
            // Ikon di atas, label di bawah: "Ikut HP" tidak kepotong di layar sempit
            // (dulu ikon+teks sebaris di tombol 1/3 lebar, teksnya pecah/kepotong).
            val cell = LinearLayout(this); cell.orientation = LinearLayout.VERTICAL
            cell.gravity = Gravity.CENTER_HORIZONTAL
            cell.setPadding(dp(6), dp(12), dp(6), dp(12))
            cell.background = if (active) bg(Color.parseColor("#1565c0"), 16)
                              else bg(SOFT, 16, BORDER)
            cell.isClickable = true; cell.isFocusable = true; cell.isSelected = active
            cell.contentDescription = tr("Tampilan $label" + if (active) ", terpilih" else "")
            cell.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { if (key != "sistem") rightMargin = dp(8) }
            val (iv, _) = iconView(key, if (active) Color.WHITE else BLUE, 24)
            cell.addView(iv)
            val t = tv(label, 14f, if (active) Color.WHITE else BLUE, true)
            t.gravity = Gravity.CENTER; t.maxLines = 1
            t.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }
            cell.addView(t)
            val cek = tv(if (active) "✓ Terpilih" else " ", 11f, if (active) Color.WHITE else MUTED, true)
            cek.gravity = Gravity.CENTER
            cek.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) }
            cell.addView(cek)
            cell.setOnClickListener {
                // commit() biar pilihan pasti tersimpan walau aplikasi langsung ditutup.
                prefs().edit().putString("tema", key).commit()
                tab = "setting"
                terapkanTema()
                toast(when (key) {
                    "sistem" -> "Tampilan: Ikut HP (sekarang ${if (dark) "gelap" else "terang"})"
                    else -> "Tampilan: $label"
                })
            }
            temaRow.addView(cell)
        }
        temaCard.addView(temaRow)
        val statusTema = tv(when (temaNow) {
            "gelap" -> "Aktif sekarang: Gelap (pilihan manual)."
            "terang" -> "Aktif sekarang: Terang (pilihan manual)."
            else -> "Aktif sekarang: ${if (dark) "Gelap" else "Terang"}, mengikuti setting HP. Ganti tema HP, aplikasi langsung ikut."
        }, 13f, MUTED)
        statusTema.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
        temaCard.addView(statusTema); col.addView(temaCard)
        }
        // ---- Rekening pembayaran (admin): tampil di invoice metode Transfer ----
        if (isAdmin()) {
            val rekCard = card()
            rekCard.addView(tv("Rekening pembayaran", 16f, INK, true))
            rekCard.addView(tv("Tampil di invoice kalau metode bayarnya Transfer, plus catatan maksimal pembayaran H+1. Kosongkan semua kalau belum mau ditampilkan.", 13f, MUTED))
            rekCard.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
            val inBank = input("Nama bank (mis. BCA)")
            val inNomor = input("Nomor rekening", InputType.TYPE_CLASS_TEXT)
            val inNama = input("Nama rekening (a.n.)")
            val rekStatus = tv("Memuat info rekening…", 13f, MUTED)
            rekCard.addView(inBank); rekCard.addView(inNomor); rekCard.addView(inNama)
            val simpanRek = btn("Simpan Rekening", BLUE)
            simpanRek.setOnClickListener {
                simpanRek.isEnabled = false; simpanRek.text = tr("Menyimpan…")
                val body = JSONObject().put("bank", inBank.text.toString().trim())
                    .put("nomor", inNomor.text.toString().trim()).put("nama", inNama.text.toString().trim())
                api("POST", "update_pembayaran", body) { code, j ->
                    simpanRek.isEnabled = true; simpanRek.text = tr("Simpan Rekening")
                    if (code == 200 && !j.has("error")) {
                        pembayaranInfo = j.optJSONObject("pembayaran")
                        cacheData["pay:info"] = JSONObject().put("pembayaran", pembayaranInfo) to System.currentTimeMillis()
                        rekStatus.text = tr(if (pembayaranInfo?.optBoolean("terisi") == true)
                            "Tersimpan. Info ini tampil di invoice Transfer berikutnya."
                        else "Rekening kosong. Invoice Transfer menampilkan placeholder buat admin isi.")
                        toast("Rekening pembayaran tersimpan")
                    } else rekStatus.text = errOf(j, "Gagal simpan rekening, coba lagi.")
                }
            }
            rekCard.addView(simpanRek)
            rekStatus.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
            rekCard.addView(rekStatus)
            col.addView(rekCard)
            muatPembayaranInfo {
                val pay = pembayaranInfo
                inBank.setText(pay?.optString("bank") ?: "")
                inNomor.setText(pay?.optString("nomor") ?: "")
                inNama.setText(pay?.optString("nama") ?: "")
                rekStatus.text = tr(if (pay?.optBoolean("terisi") == true)
                    "Info rekening aktif, tampil di invoice Transfer."
                else "Belum diisi. Invoice Transfer menampilkan placeholder, bukan nomor karangan.")
            }
        }
        // ---- Test Push Notification (admin only) ----
        if (isAdmin()) {
            val pushCard = card()
            pushCard.addView(tv("Test Push Notification", 16f, INK, true))
            pushCard.addView(tv("Kirim notifikasi test ke HP ini. Khusus admin.", 13f, MUTED))
            val pushBtn = btn("Test Push Notification", BLUE)
            pushBtn.layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(12) }
            pushBtn.setOnClickListener { testPushNotification() }
            pushCard.addView(pushBtn); col.addView(pushCard)
        }
        // ---- Penyimpanan: cleaner file update lama + cache PDF ----
        if (canRaw("setting")) {
            val stCard = card()
            stCard.addView(tv("Penyimpanan", 16f, INK, true))
            stCard.addView(tv("Bersihkan file update lama dan cache PDF biar HP tidak penuh. Login dan draft invoice tidak dihapus.", 13f, MUTED))
            val stInfo = tv("", 14f, MUTED)
            stInfo.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
            fun segarkanInfo() {
                val (apkBytes, pdfBytes, pdfCount) = ukuranStorage()
                stInfo.text = tr("File update lama: ${formatUkuran(apkBytes)}\n" +
                    "Cache PDF invoice: ${formatUkuran(pdfBytes)} ($pdfCount file)\n" +
                    "Cache halaman/data: ${cacheData.size + pageCache.size} di memori\n" +
                    "Total bisa dibersihkan: ${formatUkuran(apkBytes + pdfBytes)}")
            }
            segarkanInfo()
            val bersihBtn = btn("Bersihkan sekarang", BLUE)
            bersihBtn.layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(12) }
            bersihBtn.setOnClickListener {
                val msg = tv("File update dan cache PDF dihapus. Login, draft invoice, dan data server tetap aman. Update yang belum terinstall harus diunduh ulang.", 15f, INK)
                roundedDialog("Bersihkan penyimpanan?", msg, "Ya, bersihkan", {
                    val bebas = bersihkanStorageManual()
                    segarkanInfo()
                    toast(if (bebas > 0) "Bersih! ${formatUkuran(bebas)} dibebaskan."
                          else "Sudah bersih, tidak ada file sisa.")
                }, "Batal")
            }
            stCard.addView(stInfo); stCard.addView(bersihBtn)
            col.addView(stCard)
        }
        // ---- Update aplikasi: tombol dinamis step by step ----
        if (!canRaw("setting")) return scroll
        val c = card()
        c.addView(tv("AtharClean Invoice native", 16f, INK, true))
        c.addView(tv("Versi terpasang: $VERSION_NAME (code $VERSION_CODE)", 14f, MUTED))
        c.addView(tv("Masuk sebagai ${me?.optString("nama")} (${me?.optString("username")})", 14f, MUTED))
        val status = tv("", 14f, MUTED)
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        progress.max = 100; progress.visibility = View.GONE
        progress.progressTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#1565c0"))
        progress.layoutParams = LinearLayout.LayoutParams(-1, dp(10)).apply { topMargin = dp(10) }
        val cek = btn("Cek Update aplikasi", BLUE)
        var pulse: android.animation.ObjectAnimator? = null
        fun stopPulse() { pulse?.cancel(); pulse = null; cek.alpha = 1f }
        fun startPulse() {
            if (reducedMotion()) return
            stopPulse()
            pulse = android.animation.ObjectAnimator.ofFloat(cek, "alpha", 1f, 0.72f).apply {
                duration = 750; interpolator = android.view.animation.AccelerateDecelerateInterpolator(); repeatMode = android.animation.ValueAnimator.REVERSE
                repeatCount = android.animation.ValueAnimator.INFINITE; start()
            }
        }
        fun setState(label: String, enabled: Boolean, color: Int, statusText: String) {
            stopPulse()
            cek.text = tr(label); cek.isEnabled = enabled
            cek.background = bg(color, 16); cek.setTextColor(Color.WHITE)
            status.text = tr(statusText)
            cek.animate().scaleX(1.02f).scaleY(1.02f).setDuration(if (reducedMotion()) 0 else 190).setInterpolator(EASE_OUT)
                .withEndAction { cek.animate().scaleX(1f).scaleY(1f).setDuration(if (reducedMotion()) 0 else 220).setInterpolator(EASE_OUT).start() }.start()
        }
        lateinit var doCheck: () -> Unit
        lateinit var doDownload: (String, String) -> Unit
        var downloaded: File? = null
        fun openInstaller() {
            val f = downloaded ?: return
            if (bukaInstaller(f)) {
                setState("Install Update", true, WA,
                    "Langkah 3 dari 3 • Installer dibuka. Tap Install di layar berikutnya, aplikasi restart jadi versi baru.")
            } else {
                setState("Install Update", true, WA,
                    "Installer tidak bisa dibuka. Izinkan install dari aplikasi ini di Setting HP, lalu tap Install Update lagi.")
            }
            cek.setOnClickListener { openInstaller() }
        }
        doDownload = { apkUrl, verName ->
            progress.visibility = View.VISIBLE; progress.isIndeterminate = true; progress.progress = 0
            setState("Mengunduh update…", false, BLUE,
                "Langkah 2 dari 3 • Mengunduh versi $verName, tunggu sebentar…")
            startPulse()
            unduhApk(apkUrl,
                onProgress = { pct, kb ->
                    if (pct >= 0) {
                        progress.isIndeterminate = false; progress.setProgress(pct, !reducedMotion())
                        cek.text = tr("Mengunduh… $pct%")
                        status.text = tr("Langkah 2 dari 3 • Mengunduh versi $verName… $pct%")
                    } else cek.text = "Mengunduh… $kb KB"
                },
                onDone = { f ->
                    downloaded = f
                    progress.isIndeterminate = false; progress.setProgress(100, !reducedMotion())
                    setState("Install Update", true, WA,
                        "Langkah 3 dari 3 • Unduhan selesai, versi $verName siap. Tap Install Update.")
                    cek.setOnClickListener { openInstaller() }
                },
                onError = {
                    progress.visibility = View.GONE
                    setState("Coba lagi", true, BLUE, "Gagal unduh update, coba lagi nanti.")
                    cek.setOnClickListener { doDownload(apkUrl, verName) }
                })
        }
        doCheck = {
            progress.visibility = View.VISIBLE; progress.isIndeterminate = true
            setState("Mengecek update…", false, BLUE,
                "Langkah 1 dari 3 • Mengecek versi terbaru di server…")
            startPulse()
            thread {
                try {
                    val j = fetchVersion()
                    val serverCode = j.optInt("versionCode"); val apkUrl = j.optString("apk_url")
                    val verName = j.optString("versionName")
                    ui.post {
                        if (serverCode <= VERSION_CODE) {
                            progress.visibility = View.GONE
                            setState("✓ Sudah versi terbaru", true, WA,
                                "Aplikasi kamu sudah paling baru ($VERSION_NAME). Tap tombol buat cek lagi kapan pun.")
                            cek.setOnClickListener { doCheck() }
                        } else {
                            status.text = "Ada versi baru $verName. ${j.optString("catatan")}"
                            doDownload(apkUrl, verName)
                        }
                    }
                } catch (e: Exception) {
                    ui.post {
                        progress.visibility = View.GONE
                        setState("Coba lagi", true, BLUE, "Gagal cek update, coba lagi nanti.")
                        cek.setOnClickListener { doCheck() }
                    }
                }
            }
        }
        cek.setOnClickListener { doCheck() }
        c.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(10)) })
        c.addView(cek); c.addView(progress); c.addView(status)
        col.addView(c)
        // ---- Keluar ----
        val keluarBtn = btn("Keluar", SOFT, BLUE)
        keluarBtn.layoutParams = LinearLayout.LayoutParams(-1, dp(52))
        keluarBtn.setOnClickListener {
            api("POST", "logout") { _, _ -> }
            cookies = ""; me = null; cart.clear(); cartDiskon.clear(); customItems.clear(); cacheData.clear(); dDiskonPersen = ""; prefs().edit().remove("cookies").apply(); showLogin()
        }
        col.addView(keluarBtn)
        return scroll
    }
    // ---------- PENYIMPANAN / CLEANER ----------
    // Audit: unduhan update tersimpan cacheDir/shared/cleaner_atharclean.apk
    // (nama sama, ditimpa tiap unduh, ~853 KB) dan TIDAK pernah dihapus
    // sesudah install. PDF share juga di folder sama, nama beda per invoice,
    // numpuk terus. Cache halaman/data cuma di RAM. Login/draft di prefs+
    // memori, tidak disentuh cleaner.
    fun dirShared(): File = File(cacheDir, "shared").apply { mkdirs() }
    fun formatUkuran(bytes: Long): String = when {
        bytes <= 0 -> "0 KB"
        bytes < 1024 * 1024 -> "${(bytes + 1023) / 1024} KB"
        else -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0)
    }
    // Triple(apkBytes, pdfBytes, pdfCount)
    fun ukuranStorage(): Triple<Long, Long, Int> {
        var apk = 0L; var pdf = 0L; var n = 0
        dirShared().listFiles()?.forEach { f ->
            when {
                f.name.endsWith(".apk", true) -> apk += f.length()
                f.name.endsWith(".pdf", true) -> { pdf += f.length(); n++ }
            }
        }
        return Triple(apk, pdf, n)
    }
    // Otomatis tiap aplikasi dibuka: APK update yang versinya sudah
    // terpasang/lebih lama dihapus (install berhasil = versi baru jalan,
    // file unduhannya sisa). APK lebih baru dari terpasang = belum
    // terinstall, jangan dihapus. PDF share lebih dari 1 hari dihapus
    // (WhatsApp sudah selesai baca; PDF bisa dibuat ulang dari server).
    fun bersihStorageOtomatis() {
        thread {
            try {
                val batasPdf = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
                dirShared().listFiles()?.forEach { f ->
                    when {
                        f.name.endsWith(".apk", true) -> {
                            @Suppress("DEPRECATION")
                            val info = packageManager.getPackageArchiveInfo(f.absolutePath, 0)
                            val code = info?.versionCode ?: 0
                            if (code in 1..VERSION_CODE) f.delete()
                        }
                        f.name.endsWith(".pdf", true) && f.lastModified() < batasPdf -> f.delete()
                    }
                }
            } catch (e: Exception) { /* cleaner tidak boleh bikin crash */ }
        }
    }
    // Manual dari Setting, sesudah konfirmasi user. Kembalikan byte bebas.
    fun bersihkanStorageManual(): Long {
        var bebas = 0L
        dirShared().listFiles()?.forEach { f ->
            if (f.name.endsWith(".apk", true) || f.name.endsWith(".pdf", true)) {
                val len = f.length()
                if (f.delete()) bebas += len
            }
        }
        cacheData.clear()
        pageCache.keys.removeAll { it != "setting" }
        swipeNeighbor = null; swipeNeighborKey = null
        return bebas
    }
    // ---------- FORCE UPDATE ----------
    // Server version.json: versionCode, versionName, apk_url, catatan,
    // min_version_code, force, catatan_force. Admin naikkan min_version_code
    // saat rilis besar; HP di bawahnya wajib update, tidak bisa dilewati.
    // Update biasa (di atas min) cuma banner lembut, bisa ditunda.
    fun unduhApk(apkUrl: String, onProgress: (Int, Long) -> Unit,
                 onDone: (File) -> Unit, onError: () -> Unit) {
        thread {
            try {
                if (!apkUrl.startsWith("https://")) throw Exception("bad url")
                val conn = URL(apkUrl).openConnection() as HttpURLConnection
                conn.connectTimeout = 20000; conn.readTimeout = 60000
                conn.instanceFollowRedirects = true
                conn.setRequestProperty("User-Agent", "AtharCleanInvoice/$VERSION_CODE (Android)")
                conn.setRequestProperty("Cache-Control", "no-cache")
                if (conn.responseCode != 200) throw Exception("http")
                val totalBytes = conn.contentLengthLong
                val dir = File(cacheDir, "shared"); dir.mkdirs()
                val f = File(dir, "cleaner_atharclean.apk")
                var read = 0L; var lastPct = -1
                conn.inputStream.use { input ->
                    f.outputStream().use { out ->
                        val buf = ByteArray(16384)
                        while (true) {
                            val n = input.read(buf); if (n < 0) break
                            out.write(buf, 0, n); read += n
                            if (totalBytes > 0) {
                                val pct = (read * 100 / totalBytes).toInt()
                                if (pct != lastPct) { lastPct = pct; ui.post { onProgress(pct, read / 1024) } }
                            } else ui.post { onProgress(-1, read / 1024) }
                        }
                    }
                }
                val head = ByteArray(2); f.inputStream().use { it.read(head) }
                if (f.length() < 100000 || head[0] != 'P'.code.toByte() || head[1] != 'K'.code.toByte())
                    throw Exception("bad apk")
                ui.post { onDone(f) }
            } catch (e: Exception) { ui.post { onError() } }
        }
    }
    fun bukaInstaller(f: File): Boolean {
        val uri = Uri.parse("content://id.atharclean.invoice.share/cleaner_atharclean.apk")
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try { startActivity(intent); true } catch (e: Exception) { false }
    }
    fun cekUpdateOtomatis(paksa: Boolean = false) {
        if (!::root.isInitialized || updateCheckRunning) return
        // Terkunci: pastikan overlay benar-benar nempel paling atas, apa pun
        // render yang baru jalan. Cek server tetap boleh jalan (throttle)
        // buat melengkapi info unduhan, tapi tidak bisa membuka kunci.
        if (forceLocked) {
            val ov = forceOverlay
            if (ov == null) tampilForceUpdate(forceVerName, forceCatatan, forceApkUrl)
            else { if (ov.parent == null) root.addView(ov); ov.bringToFront() }
        }
        val now = System.currentTimeMillis()
        if (!paksa && now - lastUpdateCheckAt < 60_000) return
        lastUpdateCheckAt = now; updateCheckRunning = true
        // Sudah pernah ketahuan wajib update: kunci langsung walau lagi offline.
        if (!forceLocked && prefs().getInt("min_version_code", 0) > VERSION_CODE)
            tampilForceUpdate("", "", "")
        thread {
            try {
                val j = fetchVersion()
                val serverCode = j.optInt("versionCode")
                val minCode = j.optInt("min_version_code", 0)
                val forceFlag = j.optBoolean("force", false)
                val apkUrl = j.optString("apk_url")
                val verName = j.optString("versionName")
                val catatan = j.optString("catatan_force").ifBlank { j.optString("catatan") }
                val wajib = VERSION_CODE < minCode || (forceFlag && serverCode > VERSION_CODE)
                ui.post {
                    updateCheckRunning = false
                    when {
                        wajib -> {
                            prefs().edit().putInt("min_version_code", minCode).apply()
                            tampilForceUpdate(verName, catatan, apkUrl)
                        }
                        // Sekali wajib, kunci permanen sampai update. Admin
                        // mematikan flag pun tidak membuka kunci selama masih
                        // ada versi lebih baru buat diunduh.
                        forceLocked && serverCode > VERSION_CODE ->
                            tampilForceUpdate(verName, catatan, apkUrl)
                        // Satu-satunya jalan buka kunci tanpa update: admin
                        // mencabut wajib DAN tidak ada versi lebih baru.
                        forceLocked -> {
                            forceLocked = false
                            prefs().edit().putInt("min_version_code", minCode).apply()
                            forceOverlay?.let { root.removeView(it); forceOverlay = null }
                        }
                        else -> {
                            prefs().edit().putInt("min_version_code", minCode).apply()
                            if (serverCode > VERSION_CODE &&
                                prefs().getInt("update_ditolak_code", 0) != serverCode)
                                tampilBannerUpdate(serverCode, verName, catatan, apkUrl)
                            else hapusBannerUpdate()
                        }
                    }
                }
            } catch (e: Exception) {
                // Gagal cek (offline/hosting lambat): yang belum terkunci
                // jangan dikunci; yang sudah terkunci tetap terkunci.
                ui.post { updateCheckRunning = false }
            }
        }
    }
    fun tampilForceUpdate(verName: String, catatan: String, apkUrl: String) {
        hapusBannerUpdate()
        // Overlay sama sudah tampil lengkap: jangan rebuild, unduhan yang
        // lagi jalan tidak boleh kereset gara-gara cek ulang/resume.
        if (forceLocked && forceOverlay?.parent != null &&
            (apkUrl.isBlank() || apkUrl == forceApkUrl)) {
            forceOverlay?.bringToFront(); return
        }
        forceLocked = true
        if (verName.isNotBlank()) forceVerName = verName
        if (catatan.isNotBlank()) forceCatatan = catatan
        if (apkUrl.isNotBlank()) forceApkUrl = apkUrl
        forceOverlay?.let { root.removeView(it) }
        val wrap = FrameLayout(this); wrap.setBackgroundColor(BG)
        wrap.isClickable = true; wrap.isFocusable = true
        // Paling atas selamanya, view apa pun yang render sesudahnya.
        wrap.elevation = dp(32).toFloat()
        val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER
        col.setPadding(dp(24), dp(24), dp(24), dp(24))
        val c = card()
        c.addView(tv("AtharClean", 26f, DARK, true))
        c.addView(tv("Update wajib", 20f, INK, true))
        c.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
        c.addView(tv("Versi aplikasi ini sudah tidak didukung. Update dulu ya, baru bisa lanjut pakai aplikasi.", 15f, MUTED))
        if (verName.isNotBlank())
            c.addView(tv("Versi baru: $verName", 14f, MUTED))
        if (catatan.isNotBlank())
            c.addView(tv(catatan, 14f, MUTED))
        val status = tv("", 14f, MUTED)
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        progress.max = 100; progress.visibility = View.GONE
        progress.progressTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#1565c0"))
        progress.layoutParams = LinearLayout.LayoutParams(-1, dp(10)).apply { topMargin = dp(10) }
        val tombol = btn(if (apkUrl.isBlank()) "Coba lagi" else "Update Sekarang", BLUE)
        var unduhan: File? = null
        fun mulaiUnduh() {
            tombol.isEnabled = false; tombol.text = tr("Mengunduh update…")
            tombol.background = bg(Color.parseColor("#1565c0"), 16); tombol.setTextColor(Color.WHITE)
            status.text = tr("Mengunduh versi $verName, tunggu sebentar…")
            progress.visibility = View.VISIBLE; progress.isIndeterminate = true; progress.progress = 0
            unduhApk(apkUrl,
                onProgress = { pct, kb ->
                    if (pct >= 0) {
                        progress.isIndeterminate = false; progress.setProgress(pct, !reducedMotion())
                        tombol.text = tr("Mengunduh… $pct%")
                        status.text = tr("Mengunduh versi $verName… $pct%")
                    } else tombol.text = "Mengunduh… $kb KB"
                },
                onDone = { f ->
                    unduhan = f
                    progress.isIndeterminate = false; progress.setProgress(100, !reducedMotion())
                    tombol.isEnabled = true; tombol.text = tr("Install Update")
                    tombol.background = bg(WA, 16); tombol.setTextColor(Color.WHITE)
                    status.text = tr("Unduhan selesai, versi $verName siap. Tap Install Update.")
                    tombol.setOnClickListener {
                        if (!bukaInstaller(f))
                            status.text = tr("Installer tidak bisa dibuka. Izinkan install dari aplikasi ini di Setting HP, lalu tap Install Update lagi.")
                    }
                },
                onError = {
                    progress.visibility = View.GONE
                    tombol.isEnabled = true; tombol.text = tr("Coba lagi")
                    status.text = tr("Gagal unduh update, coba lagi nanti.")
                    tombol.setOnClickListener { mulaiUnduh() }
                })
        }
        tombol.setOnClickListener {
            if (apkUrl.isBlank()) cekUpdateOtomatis(paksa = true) else mulaiUnduh()
        }
        c.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(14)) })
        c.addView(tombol); c.addView(progress)
        status.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
        c.addView(status)
        col.addView(c)
        wrap.addView(col, FrameLayout.LayoutParams(-1, -1))
        root.addView(wrap, FrameLayout.LayoutParams(-1, -1))
        forceOverlay = wrap
        if (!reducedMotion()) {
            c.alpha = 0f; c.translationY = dp(16).toFloat()
            c.animate().alpha(1f).translationY(0f).setDuration(320).setInterpolator(EASE_OUT)
                .withEndAction { c.alpha = 1f; c.translationY = 0f }.start()
        }
    }
    fun hapusBannerUpdate() {
        softBanner?.let { root.removeView(it); softBanner = null }
    }
    fun tampilBannerUpdate(serverCode: Int, verName: String, catatan: String, apkUrl: String) {
        if (forceLocked || apkUrl.isBlank()) return
        hapusBannerUpdate()
        val c = card(); c.elevation = dp(8).toFloat()
        c.addView(tv("Ada versi baru $verName", 16f, INK, true))
        c.addView(tv(catatan.ifBlank { "Update sekarang biar dapat fitur dan perbaikan terbaru." }, 13f, MUTED))
        val status = tv("", 13f, MUTED)
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
        row.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
        val nanti = btn("Nanti", SOFT, BLUE)
        nanti.layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(10) }
        val update = btn("Update Sekarang", BLUE)
        update.layoutParams = LinearLayout.LayoutParams(0, dp(48), 1.4f)
        nanti.setOnClickListener {
            prefs().edit().putInt("update_ditolak_code", serverCode).apply()
            hapusBannerUpdate()
        }
        fun mulaiUnduh() {
            nanti.visibility = View.GONE
            update.isEnabled = false; update.text = tr("Mengunduh update…")
            status.text = tr("Mengunduh versi $verName, tunggu sebentar…")
            unduhApk(apkUrl,
                onProgress = { pct, kb ->
                    update.text = if (pct >= 0) tr("Mengunduh… $pct%") else "Mengunduh… $kb KB"
                    if (pct >= 0) status.text = tr("Mengunduh versi $verName… $pct%")
                },
                onDone = { f ->
                    update.isEnabled = true; update.text = tr("Install Update")
                    update.background = bg(WA, 16); update.setTextColor(Color.WHITE)
                    status.text = tr("Unduhan selesai, versi $verName siap. Tap Install Update.")
                    update.setOnClickListener {
                        if (!bukaInstaller(f))
                            status.text = tr("Installer tidak bisa dibuka. Izinkan install dari aplikasi ini di Setting HP, lalu tap Install Update lagi.")
                    }
                },
                onError = {
                    update.isEnabled = true; update.text = tr("Coba lagi")
                    status.text = tr("Gagal unduh update, coba lagi nanti.")
                    update.setOnClickListener { mulaiUnduh() }
                })
        }
        update.setOnClickListener { mulaiUnduh() }
        row.addView(nanti); row.addView(update)
        c.addView(row)
        status.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
        c.addView(status)
        val lp = FrameLayout.LayoutParams(-1, -2, Gravity.TOP)
        lp.setMargins(dp(16), dp(48), dp(16), 0)
        root.addView(c, lp)
        softBanner = c
        if (!reducedMotion()) {
            c.alpha = 0f; c.translationY = -dp(16).toFloat()
            c.animate().alpha(1f).translationY(0f).setDuration(320).setInterpolator(EASE_OUT)
                .withEndAction { c.alpha = 1f; c.translationY = 0f }.start()
        }
    }
    // Cek update tahan banting: retry 3x, cache-bust, UA aplikasi, timeout longgar (hosting lambat).
    // Error ke user generik, URL/teknis tidak ditampilkan.
    fun fetchVersion(): JSONObject {
        var last: Exception? = null
        for (attempt in 1..3) {
            try {
                val url = "https://app.atharclean.id/public/version.json?t=" + System.currentTimeMillis()
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 20000; conn.readTimeout = 30000
                conn.instanceFollowRedirects = true
                conn.useCaches = false
                conn.setRequestProperty("User-Agent", "AtharCleanInvoice/$VERSION_CODE (Android)")
                conn.setRequestProperty("Accept", "application/json")
                conn.setRequestProperty("Cache-Control", "no-cache")
                conn.setRequestProperty("Pragma", "no-cache")
                if (conn.responseCode != 200) throw Exception("http")
                val j = JSONObject(String(conn.inputStream.readBytes(), Charsets.UTF_8))
                if (j.optInt("versionCode") <= 0) throw Exception("bad json")
                return j
            } catch (e: Exception) {
                last = e
                if (attempt < 3) Thread.sleep(attempt * 1000L)
            }
        }
        throw last ?: Exception("gagal")
    }
}
