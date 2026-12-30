import { useCallback, useEffect, useState, type FormEvent } from 'react'
import {
  allowedMenus, api, getLang, invCache, MENUS, post, setLangStore, t, tc,
  type Lang, type User, type ViewId,
} from './lib'
import { Icon, ModalProvider, ToastProvider, useToast } from './ui'
import { Dashboard } from './dashboard'
import { AkunView, CleanerView, CustomerView, InvoiceView, LogView, NotifikasiView, PricelistView, SettingView } from './views'

function ThemeBtn({ theme, toggle }: { theme: string; toggle: () => void }) {
  const dark = theme === 'dark'
  return <button type="button" className="iconbtn" onClick={toggle}
    aria-label={t(dark ? 'Ganti mode terang' : 'Ganti mode gelap')} title={t(dark ? 'Terang' : 'Gelap')}>
    <Icon name={dark ? 'sun' : 'moon'} size={20} /><span>{t(dark ? 'Terang' : 'Gelap')}</span>
  </button>
}

function Login({ theme, toggleTheme, onLogin }: { theme: string; toggleTheme: () => void; onLogin: (u: User) => void }) {
  const [user, setUser] = useState(''); const [pin, setPin] = useState('')
  const [show, setShow] = useState(false); const [remember, setRemember] = useState(true)
  const [busy, setBusy] = useState(false); const [msg, setMsg] = useState('')
  const submit = async (e: FormEvent) => {
    e.preventDefault(); setBusy(true); setMsg('')
    try {
      const d = await post('login', { user: user.trim(), pin, remember })
      invCache(); onLogin(d.user)
    } catch (err) { setMsg((err as Error).message); setBusy(false) }
  }
  return <main className="auth"><section className="auth-card">
    <div className="theme-row"><ThemeBtn theme={theme} toggle={toggleTheme} /></div>
    <img className="auth-logo" src="public/icons/logo-header.png" alt="AtharClean" />
    <h1>Dashboard AtharClean</h1>
    <p className="sub">{t('Login dulu ya. Admin lihat semua penjualan, cleaner lihat punya sendiri.')}</p>
    {msg && <div className="err" role="alert">{msg}</div>}
    <form onSubmit={submit}>
      <div className="field"><label htmlFor="user">Email</label>
        <input className="no-cap" id="user" autoComplete="username" placeholder="Email" required
          value={user} onChange={e => setUser(e.target.value)} /></div>
      <div className="field"><label htmlFor="pin">Password</label>
        <div className="pinwrap">
          <input id="pin" type={show ? 'text' : 'password'} autoComplete="current-password" placeholder="Password" required
            value={pin} onChange={e => setPin(e.target.value)} />
          <button type="button" onClick={() => setShow(s => !s)} aria-label={t(show ? 'Sembunyi' : 'Lihat')}>{t(show ? 'Sembunyi' : 'Lihat')}</button>
        </div></div>
      <label className="remember"><input type="checkbox" checked={remember} onChange={e => setRemember(e.target.checked)} />
        {t('Ingat saya di perangkat ini')}</label>
      <button className="btn full" type="submit" disabled={busy}>{busy ? t('Memeriksa…') : t('Masuk')}</button>
    </form>
    <p className="apk">{t('Belum punya aplikasi cleaner?')}<br />
      <a className="btn wa sm" style={{ marginTop: 10 }} href="public/cleaner_atharclean.apk" download>
        <Icon name="download" size={18} />{t('Unduh Aplikasi Cleaner')}</a></p>
  </section></main>
}

function Shell() {
  const toast = useToast()
  const [me, setMe] = useState<User | null | undefined>(undefined)
  const [view, setView] = useState<ViewId>('report')
  const [theme, setTheme] = useState(() => document.documentElement.dataset.theme || 'light')
  const [lang, setLangState] = useState<Lang>(getLang())
  const [collapsed, setCollapsed] = useState(() => localStorage.getItem('ac-sidebar') === 'collapsed')
  const [refreshKey, setRefreshKey] = useState(0)
  const onChanged = useCallback(() => setRefreshKey(k => k + 1), [])

  useEffect(() => {
    if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {})
    api('me').then(d => {
      setMe(d.user)
      setView(allowedMenus(d.user)[0]?.id || 'report')
    }).catch(() => setMe(null))
  }, [])

  const toggleTheme = () => {
    const next = theme === 'dark' ? 'light' : 'dark'
    const apply = () => { document.documentElement.dataset.theme = next; localStorage.setItem('ac-theme', next); setTheme(next) }
    const doc = document as Document & { startViewTransition?: (fn: () => void) => void }
    if (doc.startViewTransition && !matchMedia('(prefers-reduced-motion: reduce)').matches) doc.startViewTransition(apply)
    else apply()
  }
  const setLang = (l: Lang) => {
    setLangStore(l); setLangState(l)
    toast(l === 'en' ? 'Language saved.' : 'Bahasa tersimpan.')
  }
  const logout = async () => {
    try { await post('logout', {}) } catch { /* tetap keluar lokal */ }
    invCache(); setMe(null)
  }
  const refresh = () => { invCache(); onChanged(); toast('Data dimuat ulang.') }
  const go = (v: ViewId) => { setView(v); window.scrollTo({ top: 0 }) }
  const toggleSidebar = () => {
    setCollapsed(c => { localStorage.setItem('ac-sidebar', c ? 'open' : 'collapsed'); return !c })
  }

  if (me === undefined) return <main className="splash" role="status" aria-label={t('Memuat dashboard…')}>
    <section className="splash-card">
      <img src="public/icons/logo-header.png" alt="AtharClean" />
      <h1>Dashboard AtharClean</h1>
      <p>{t('Memuat dashboard…').replace('…', '')}<span className="dots"><i>.</i><i>.</i><i>.</i></span></p>
      <div className="splash-bar"><i /></div>
      <div className="splash-skel"><i /><i /><i /></div>
    </section>
  </main>
  if (!me) return <Login theme={theme} toggleTheme={toggleTheme} onLogin={u => {
    setMe(u); setView(allowedMenus(u)[0]?.id || 'report')
  }} />

  const menus = allowedMenus(me)
  if (!menus.length) return <main className="auth"><section className="auth-card">
    <div className="theme-row"><ThemeBtn theme={theme} toggle={toggleTheme} /></div>
    <img className="auth-logo" src="public/icons/logo-header.png" alt="AtharClean" />
    <h1>{t('Halo')}, {tc(me.nama)}</h1>
    <p className="sub">{t('Akun kamu belum dikasih hak akses menu apa pun. Minta admin menyalakan hak aksesnya ya.')}</p>
    <a className="btn wa full" href="public/cleaner_atharclean.apk" download>
      <Icon name="download" size={18} />{t('Unduh Aplikasi Cleaner')}</a>
    <button type="button" className="btn ghost full" style={{ marginTop: 10 }} onClick={logout}>{t('Keluar')}</button>
  </section></main>

  const cur = MENUS.find(m => m.id === view) || menus[0]
  const activeView = menus.some(m => m.id === view) ? view : menus[0].id
  const subs: Record<string, string> = {
    report: me.role === 'admin' ? 'Ringkasan periode, chart penjualan, dan semua invoice dalam satu halaman.' : 'Ringkasan, chart, dan invoice kamu sendiri dalam satu halaman.',
    invoice: 'Semua invoice dalam satu halaman. Cari, filter, klik buat detail & tandai lunas.',
    customer: me.role === 'admin' ? 'Semua customer yang pernah diinput, klik buat riwayat invoicenya.' : 'Customer yang pernah kamu invoice, klik buat riwayat invoicenya.',
    cleaner: 'Load kerja tiap cleaner: order, income, dan invoice-nya. Klik cleaner buat daftar invoicenya.',
    pricelist: 'Harga dan kategori dinamis, cleaner langsung lihat yang terbaru.',
    akun: 'Kelola akun user dan hak akses menu per group.',
    log: 'Semua aktivitas user tercatat di sini. Log hanya bisa dilihat, tidak bisa diedit atau dihapus.',
    notifikasi: 'Kirim push notification ke HP cleaner. Cleaner harus update aplikasi dan login dulu biar HP-nya terdaftar.',
    setting: 'Pengaturan saja: rekening pembayaran dan bahasa.',
  }
  const p = { me, refreshKey, onChanged }

  return <div className={'shell' + (collapsed ? ' collapsed' : '')} id="shell">
    <aside className="sidebar">
      <div className="brand">
        <img src="public/icons/logo-header.png" alt="" />
        <div><b>AtharClean</b><small>{t('Dashboard Penjualan')}</small></div>
        <button type="button" className="collapse-btn" onClick={toggleSidebar}
          aria-label={t('Collapse / buka sidebar')} title={t('Collapse / buka sidebar')}>{collapsed ? '⇥' : '⇤'}</button>
      </div>
      {menus.map(m => (
        <button key={m.id} type="button" className={'navitem' + (activeView === m.id ? ' active' : '')}
          data-tip={t(m.label)} aria-label={t(m.label)} onClick={() => go(m.id)}>
          <Icon name={m.id} /><span className="navlbl">{t(m.label)}</span>
        </button>
      ))}
      <div className="side-foot">
        <button type="button" className="navitem" data-tip={t('Keluar')} aria-label={t('Keluar')} onClick={logout}>
          <Icon name="logout" /><span className="navlbl">{t('Keluar')}</span>
        </button>
      </div>
    </aside>
    <main className="main">
      <div className="topbar">
        <h1>{t(cur.label)}</h1>
        <ThemeBtn theme={theme} toggle={toggleTheme} />
        <button type="button" className="iconbtn" onClick={refresh} aria-label={t('Muat ulang data')} title={t('Muat ulang data')}>
          <Icon name="refresh" size={20} /><span>{t('Muat ulang')}</span>
        </button>
        <p className="sub">{t(subs[activeView])}</p>
      </div>
      <div className="view" key={activeView + '-' + lang}>
        {activeView === 'report' && <Dashboard {...p} />}
        {activeView === 'invoice' && <InvoiceView {...p} />}
        {activeView === 'customer' && <CustomerView {...p} />}
        {activeView === 'cleaner' && <CleanerView {...p} />}
        {activeView === 'pricelist' && <PricelistView {...p} />}
        {activeView === 'akun' && <AkunView {...p} />}
        {activeView === 'log' && <LogView {...p} />}
        {activeView === 'notifikasi' && <NotifikasiView {...p} />}
        {activeView === 'setting' && <SettingView {...p} lang={lang} setLang={setLang} />}
      </div>
    </main>
    <nav className="bottomnav" aria-label={t('Menu utama')}>
      {menus.map(m => (
        <button key={m.id} type="button" className={activeView === m.id ? 'active' : ''} onClick={() => go(m.id)}>
          <Icon name={m.id} />{t(m.label)}
        </button>
      ))}
      <a className="dl" href="public/cleaner_atharclean.apk" download aria-label={t('Unduh aplikasi cleaner (APK)')}>
        <Icon name="download" /><span>{t('Unduh Aplikasi')}</span>
      </a>
    </nav>
  </div>
}

export default function App() {
  return <ToastProvider><ModalProvider><Shell /></ModalProvider></ToastProvider>
}
