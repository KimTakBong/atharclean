import I18N from './i18n.json'

// Pola sama persis index.html vanilla: API relatif 'api/api.php', session cookie same-origin, tanpa token.
export const API = (import.meta.env.VITE_API_URL as string | undefined) || 'api/api.php'

export type Lang = 'id' | 'en'
export type User = { id: number; nama: string; username?: string; role: string; permissions?: Record<string, boolean> }
export type Invoice = {
  id: number; nomor: string; created_at: string; client_id?: number; client_nama: string; client_wa: string
  cleaner?: string; cleaner_nama?: string; status_bayar: string; total: number
}
export type Customer = { id: number; nama: string; wa: string; alamat?: string; jumlah_order: number; terakhir_order?: string; total_belanja: number }
export type Service = { id: number; kategori: string; nama: string; treatment: string; harga: number; aktif: number }
export type Category = { id: number; nama: string; jumlah_layanan: number; aktif: number }
export type Account = { id: number; nama: string; username: string; role: string; aktif: number }
export type Chart = {
  dari: string; sampai: string; income: number; invoice_n: number; tren_bulanan?: boolean
  tren: { tanggal: string; total: number; n: number }[]
  status: { status: string; total: number; n: number }[]
  belum_lunas: (Invoice & { cleaner_nama?: string })[]
  top_layanan: TopLayanan[]; top_layanan_semua: TopLayanan[]
  cleaner_top: { nama: string; total: number; n: number }[]
}
export type TopLayanan = { nama: string; treatment: string; satuan?: string; qty: number; orders: number; total: number; invoice_ids?: number[] }
export type Rekap = Record<string, { total: number; n: number } | undefined>
export type PayInfo = { bank?: string; nomor?: string; nama?: string; wa?: string; terisi?: boolean }

const EN = I18N as Record<string, string>
let lang: Lang = localStorage.getItem('ac-lang') === 'en' ? 'en' : 'id'
export const getLang = () => lang
export function setLangStore(l: Lang) { lang = l; localStorage.setItem('ac-lang', l); document.documentElement.lang = l }
/** Terjemah string UI ID -> EN pakai kamus vanilla; Camel Case diterapkan di tc() terpisah. */
export function tr(s: string): string {
  if (lang !== 'en' || !s) return s
  if (EN[s]) return EN[s]
  // Pola dinamis umum dari vanilla (angka/nama di tengah) — best effort, sama semangatnya.
  return s
    .replace(/^(\d+) customer pernah diinput/, '$1 customers entered')
    .replace(/^(\d+) cleaner · dari (\d+) invoice terakhir/, '$1 cleaners · from the last $2 invoices')
    .replace(/^(\d+) layanan · (\d+) aktif/, '$1 services · $2 active')
    .replace(/^(\d+) kategori · (\d+) aktif/, '$1 categories · $2 active')
    .replace(/^(\d+) HP terdaftar dari (\d+) cleaner/, '$1 phones registered from $2 cleaners')
    .replace(/^Belum lunas \((\d+)\)$/, 'Unpaid ($1)')
    .replace(/^Invoice (.+)$/, 'Invoices $1')
    .replace(/^Halo, (.+)$/, 'Hello, $1')
}
/** Camel Case (Title Case) sama seperti tc() vanilla: kapital tiap awal kata. */
export const tc = (s: unknown) => String(s ?? '').replace(/(^|[^\p{L}\p{N}])(\p{L})/gu, (_m, a, b) => a + b.toUpperCase())
export const t = (s: string) => tc(tr(s))

export const rp = (n: unknown) => 'Rp' + Number(n || 0).toLocaleString('id-ID')
export const rpShort = (n: unknown) => {
  const v = Number(n || 0)
  if (v >= 1e9) return 'Rp' + (v / 1e9).toFixed(1).replace('.', ',') + ' M'
  if (v >= 1e6) return 'Rp' + (v / 1e6).toFixed(1).replace('.', ',') + ' jt'
  if (v >= 1e3) return 'Rp' + Math.round(v / 1e3) + ' rb'
  return rp(v)
}
export const fmtQty = (q: unknown, satuan?: string) => {
  const n = Number(q || 0)
  const s = Number.isInteger(n) ? String(n) : n.toFixed(2).replace(/0+$/, '').replace(/\.$/, '').replace('.', ',')
  return satuan ? s + ' ' + satuan : s
}
export const MON = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec']
export const fmtTgl = (iso?: string) => {
  if (!iso) return t('Pilih tanggal')
  const d = new Date(String(iso).slice(0, 10) + 'T00:00:00')
  return isNaN(d.getTime()) ? String(iso) : d.getDate() + ' ' + MON[d.getMonth()] + ' ' + d.getFullYear()
}
export const fmtTglShort = (iso: string) => {
  const d = new Date(String(iso).slice(0, 10) + 'T00:00:00')
  return isNaN(d.getTime()) ? String(iso) : d.getDate() + ' ' + MON[d.getMonth()]
}
export const rng = (a: string, b: string) => (a === b ? fmtTgl(a) : fmtTgl(a) + ' ' + (lang === 'en' ? 'to' : 's/d') + ' ' + fmtTgl(b))
export const tgl = (s?: string) => {
  if (!s) return '-'
  const d = new Date(String(s).replace(' ', 'T'))
  return isNaN(d.getTime()) ? String(s) : fmtTgl(String(s).slice(0, 10)) + ' ' + d.toLocaleTimeString('id-ID', { hour: '2-digit', minute: '2-digit' })
}
export const isoOf = (d: Date) => d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0')
export const invDate = (x: Invoice) => String(x.created_at).slice(0, 10)
export const inRange = (x: Invoice, dari: string, sampai: string) => invDate(x) >= dari && invDate(x) <= sampai
export function periodeRange(p: string): [string, string] {
  const now = new Date()
  if (p === 'hari_ini') return [isoOf(now), isoOf(now)]
  if (p === 'minggu_ini') {
    const mon = new Date(now); mon.setDate(now.getDate() - ((now.getDay() + 6) % 7))
    const sun = new Date(mon); sun.setDate(mon.getDate() + 6)
    return [isoOf(mon), isoOf(sun)]
  }
  if (p === 'bulan_ini') return [isoOf(new Date(now.getFullYear(), now.getMonth(), 1)), isoOf(new Date(now.getFullYear(), now.getMonth() + 1, 0))]
  return [now.getFullYear() + '-01-01', now.getFullYear() + '-12-31']
}
export function fmtWa(raw?: string) {
  let d = String(raw || '').replace(/\D/g, '')
  if (d.startsWith('0')) d = '62' + d.slice(1); else if (d.startsWith('8')) d = '62' + d
  if (!d.startsWith('62') || d.length < 11) return String(raw || '')
  const rest = d.slice(2), grup = [rest.slice(0, 3)]
  for (let i = 3; i < rest.length; i += 4) grup.push(rest.slice(i, i + 4))
  return '+62-' + grup.join('-')
}
export function waHref(raw?: string): string | null {
  let d = String(raw || '').replace(/\D/g, '')
  if (d.startsWith('0')) d = '62' + d.slice(1); else if (d.startsWith('8')) d = '62' + d
  return d.startsWith('62') && d.length >= 11 ? 'https://wa.me/' + d : null
}

function safeErr(m: unknown): string {
  const s = String(m || '')
  return (!s || s.length > 140 || /SQLSTATE|\bSQL\b|PDO|MariaDB|MySQL|SQLite|Exception|syntax|:\/\//i.test(s)) ? tr('Gagal memuat, coba lagi.') : s
}
const sleep = (ms: number) => new Promise(r => setTimeout(r, ms))
// Error jaringan dashboard juga dilaporkan ke Log (source=dashboard), sama APK.
function laporError(action: string, pesan: string) {
  if (action === 'client_error') return
  fetch(API + '?action=client_error', {
    method: 'POST', credentials: 'same-origin', keepalive: true,
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ aksi: action, pesan, versi: 'dashboard', waktu: new Date().toISOString() }),
  }).catch(() => {})
}
// eslint-disable-next-line @typescript-eslint/no-explicit-any
export async function api(action: string, opts: RequestInit = {}): Promise<any> {
  // Server hosting lambat/putus sesaat: ulangi request yang aman diulang
  // (GET + login/logout). Mutasi (buat invoice dll) TIDAK diulang, bisa dobel.
  const amanDiulang = !opts.method || opts.method === 'GET' || ['login', 'logout', 'client_error'].includes(action)
  const maks = amanDiulang ? 3 : 1
  for (let coba = 1; ; coba++) {
    let r: Response
    try { r = await fetch(API + '?action=' + action, { credentials: 'same-origin', headers: { 'Content-Type': 'application/json' }, ...opts }) }
    catch {
      if (coba < maks) { await sleep(800 * coba); continue }
      laporError(action, 'jaringan gagal setelah ' + maks + 'x coba')
      throw new Error(tr('Gagal memuat, coba lagi.'))
    }
    const txt = await r.text()
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    let d: any
    try { d = JSON.parse(txt) } catch {
      if (coba < maks) { await sleep(800 * coba); continue }
      laporError(action, 'respon bukan JSON, HTTP ' + r.status)
      throw new Error(tr('Gagal memuat, coba lagi.'))
    }
    if (r.status >= 500 && coba < maks) { await sleep(800 * coba); continue }
    if (!r.ok || d.error) throw new Error(safeErr(d.error))
    return d
  }
}
// eslint-disable-next-line @typescript-eslint/no-explicit-any
export const post = (a: string, b: unknown): Promise<any> => api(a, { method: 'POST', body: JSON.stringify(b) })

/* Cache TTL sama vanilla: pricelist/akun 5 menit, sisanya 2 menit. Mutasi invalidate key terkait. */
const cache = new Map<string, { at: number; data: unknown }>()
const TTL = (k: string) => (['services', 'users', 'perms', 'categories', 'pay'].includes(k) ? 300000 : 120000)
export function invCache(...keys: string[]) {
  if (!keys.length) { cache.clear(); return }
  keys.forEach(k => { cache.delete(k); [...cache.keys()].filter(x => x.startsWith(k + '_')).forEach(x => cache.delete(x)) })
}
export async function cached<T>(key: string, loader: () => Promise<T>): Promise<T> {
  const hit = cache.get(key)
  if (hit) {
    if (Date.now() - hit.at >= TTL(key)) loader().then(d => cache.set(key, { at: Date.now(), data: d })).catch(() => {})
    return hit.data as T
  }
  const d = await loader(); cache.set(key, { at: Date.now(), data: d }); return d
}
export function setCache(key: string, data: unknown) { cache.set(key, { at: Date.now(), data }) }

export const MENUS = [
  { id: 'report', label: 'Dashboard', perm: 'report' },
  { id: 'invoice', label: 'Invoice', perm: 'report' },
  { id: 'customer', label: 'Customer', perm: 'customer' },
  { id: 'cleaner', label: 'Cleaner', perm: 'cleaner' },
  { id: 'pricelist', label: 'Pricelist', perm: 'pricelist' },
  { id: 'akun', label: 'Akun', perm: 'akun' },
  { id: 'log', label: 'Log', perm: 'log' },
  { id: 'notifikasi', label: 'Notifikasi', perm: 'notifikasi' },
  { id: 'setting', label: 'Setting', perm: 'setting' },
] as const
export type ViewId = typeof MENUS[number]['id']
export const PERIODE: [string, string][] = [['hari_ini', 'Hari ini'], ['minggu_ini', 'Minggu ini'], ['bulan_ini', 'Bulan ini'], ['tahun_ini', 'Tahun ini']]
export const PERM_LABEL: Record<string, string> = { buat: 'Buat Invoice', report: 'Report', customer: 'Customer', cleaner: 'Cleaner', akun: 'Akun', pricelist: 'Pricelist', hapus_kategori: 'Hapus Kategori', log: 'Log', notifikasi: 'Notifikasi', setting: 'Setting' }

export function allowedMenus(me: User) {
  const p = me.permissions
  return MENUS.filter(m => {
    if (!p) return me.role === 'admin' || m.perm === 'report' || m.perm === 'setting'
    if (m.perm === 'log' || m.perm === 'notifikasi') return me.role === 'admin' && !!p[m.perm]
    if (m.perm === 'cleaner' && p.cleaner === undefined) return me.role === 'admin'
    if (m.perm === 'report') return !!(p.report ?? (p.riwayat || p.rekap))
    return !!p[m.perm]
  })
}
export function cleanerAgg(rows: Invoice[]) {
  const map: Record<string, { nama: string; n: number; total: number; belum: number }> = {}
  rows.forEach(x => {
    const n = x.cleaner_nama || x.cleaner || '-'
    map[n] ??= { nama: n, n: 0, total: 0, belum: 0 }
    map[n].n++; map[n].total += Number(x.total || 0)
    if (String(x.status_bayar).toLowerCase() !== 'lunas') map[n].belum++
  })
  return Object.values(map).sort((a, b) => b.total - a.total)
}
