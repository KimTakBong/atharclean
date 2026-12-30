import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from 'react'
import { createPortal } from 'react-dom'
import { fmtWa, t, tc, tr, waHref } from './lib'

/* Icon SVG sama persis ICONS vanilla */
const PATHS: Record<string, ReactNode> = {
  report: <><rect x="3" y="3" width="7" height="9" rx="1.5" /><rect x="14" y="3" width="7" height="5" rx="1.5" /><rect x="14" y="12" width="7" height="9" rx="1.5" /><rect x="3" y="16" width="7" height="5" rx="1.5" /></>,
  invoice: <><path d="M6 2h9l5 5v15H6z" /><path d="M14 2v6h6M9 13h6M9 17h6" /></>,
  pricelist: <><path d="M20.6 13.4 11 3H4v7l9.6 10.4a2 2 0 0 0 2.8 0l4.2-4.2a2 2 0 0 0 0-2.8Z" /><circle cx="8" cy="7" r="1.4" fill="currentColor" /></>,
  customer: <><circle cx="9" cy="8" r="3.5" /><path d="M2.5 20c.8-3.4 3.4-5 6.5-5s5.7 1.6 6.5 5M17 5h5M17 10h5M17 15h3" /></>,
  cleaner: <><circle cx="12" cy="7" r="3.5" /><path d="M5 21c.9-3.8 3.7-5.5 7-5.5s6.1 1.7 7 5.5" /></>,
  setting: <><path d="M4 7h10M18 7h2M4 12h4M12 12h8M4 17h13M20 17h0" /><circle cx="16" cy="7" r="2" /><circle cx="10" cy="12" r="2" /><circle cx="18" cy="17" r="2" /></>,
  akun: <><circle cx="9" cy="8" r="3.5" /><path d="M2.5 20c.8-3.4 3.4-5 6.5-5s5.7 1.6 6.5 5M16 4.6a3.5 3.5 0 0 1 0 6.8M18.5 15.3c1.7.7 2.7 2.2 3.1 4.7" /></>,
  sun: <><circle cx="12" cy="12" r="4" /><path d="M12 2v2m0 16v2M4.9 4.9l1.4 1.4m11.4 11.4 1.4 1.4M2 12h2m16 0h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" /></>,
  moon: <path d="M21 12.8A9 9 0 1 1 11.2 3 7 7 0 0 0 21 12.8Z" />,
  notifikasi: <><path d="M18 8a6 6 0 1 0-12 0c0 7-3 8-3 8h18s-3-1-3-8" /><path d="M13.7 20a2 2 0 0 1-3.4 0" /></>,
  log: <><path d="M6 3h12v18H6z" /><path d="M9 8h6M9 12h6M9 16h4" /></>,
  download: <><path d="M12 3v11m0 0 4.5-4.5M12 14 7.5 9.5" /><path d="M4 17v2a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-2" /></>,
  logout: <><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" /><path d="m16 17 5-5-5-5M21 12H9" /></>,
  pencil: <path d="M17 3a2.8 2.8 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z" />,
  plus: <path d="M12 5v14M5 12h14" />,
  power: <><path d="M12 2v10" /><path d="M18.4 6.6a9 9 0 1 1-12.8 0" /></>,
  admin: <><path d="M5 10a7 7 0 0 1 14 0Z" /><path d="M3 10h18" /><circle cx="12" cy="14" r="2.6" /><path d="M5 21c1.4-2.4 4-3.6 7-3.6s5.6 1.2 7 3.6" /></>,
  broom: <><path d="m14 3 7 7-4.5 1.5L15 7Z" /><path d="m15 7-6.5 6.5" /><path d="M8.5 13.5 3 19l2 2 5.5-5.5" /><path d="m5 17 2 2M7.5 14.5l2 2" /></>,
  key: <><circle cx="8" cy="15" r="4.5" /><path d="m11.2 11.8 8.3-8.3M17 6l3 3M14 9l2.5 2.5" /></>,
  trash: <><path d="M3 6h18M8 6V4h8v2M6 6l1 15h10l1-15M10 11v6M14 11v6" /></>,
  search: <><circle cx="11" cy="11" r="7" /><path d="m20 20-3.5-3.5" /></>,
  refresh: <><path d="M21 12a9 9 0 1 1-2.6-6.4M21 3v6h-6" /></>,
  menu: <path d="M4 6h16M4 12h16M4 18h16" />,
  x: <path d="M6 6l12 12M18 6L6 18" />,
  calendar: <><rect x="3" y="5" width="18" height="16" rx="3" /><path d="M3 10h18M8 3v4M16 3v4" /></>,
  eye: <><path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7Z" /><circle cx="12" cy="12" r="3" /></>,
}
export function Icon({ name, size = 22 }: { name: string; size?: number }) {
  return <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{PATHS[name]}</svg>
}

/* ---------- Toast ---------- */
const ToastCtx = createContext<(msg: string, bad?: boolean) => void>(() => {})
export const useToast = () => useContext(ToastCtx)
export function ToastProvider({ children }: { children: ReactNode }) {
  const [toast, setToast] = useState<{ msg: string; bad?: boolean; id: number } | null>(null)
  const show = useCallback((msg: string, bad?: boolean) => {
    const id = Date.now(); setToast({ msg: tr(msg), bad, id })
    setTimeout(() => setToast(cur => (cur && cur.id === id ? null : cur)), 3400)
  }, [])
  return <ToastCtx.Provider value={show}>{children}
    <div className={'toast' + (toast ? ' show' + (toast.bad ? ' bad' : '') : '')} role="status" aria-live="polite">{toast?.msg}</div>
  </ToastCtx.Provider>
}

/* ---------- Modal stack (history + detail bertumpuk seperti vanilla) ---------- */
type ModalEntry = { id: number; node: ReactNode; wide?: boolean }
const ModalCtx = createContext<{ open: (node: ReactNode, opts?: { wide?: boolean; stack?: boolean }) => void; close: () => void; closeAll: () => void; depth: number }>(
  { open: () => {}, close: () => {}, closeAll: () => {}, depth: 0 })
export const useModal = () => useContext(ModalCtx)
export function ModalProvider({ children }: { children: ReactNode }) {
  const [stack, setStack] = useState<ModalEntry[]>([])
  const seq = useRef(0)
  const open = useCallback((node: ReactNode, opts?: { wide?: boolean; stack?: boolean }) => {
    setStack(cur => {
      const entry = { id: ++seq.current, node, wide: opts?.wide }
      // stack dari modal kiri saat panel kanan sudah ada = ganti panel kanan saja,
      // modal kiri tetap di tempat (ganti invoice tidak broken)
      if (opts?.stack && cur.length < 2) return [...cur, entry]
      if (!cur.length) return [entry]
      return [...cur.slice(0, -1), entry]
    })
  }, [])
  const close = useCallback(() => setStack(cur => cur.slice(0, -1)), [])
  const closeAll = useCallback(() => setStack([]), [])
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') close() }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [close])
  return <ModalCtx.Provider value={{ open, close, closeAll, depth: stack.length }}>
    {children}
    {stack.length > 0 && (
      <div className="overlay" id="modalRoot" onClick={e => { if (e.target === e.currentTarget) close() }}>
        {stack.map((m, i) => {
          const top = i === stack.length - 1
          const paired = stack.length > 1
          return <section key={m.id} role="dialog" aria-modal={top}
            style={{ zIndex: i + 1 }}
            className={'modal' + (m.wide ? ' wide' : '') + (paired ? ' stacked ' + (top ? 'top-right' : 'under-left') : '')}>
            {m.node}
          </section>
        })}
      </div>
    )}
  </ModalCtx.Provider>
}

/* ---------- Burger menu aksi ---------- */
export type BurgerItem = { label: string; icon: string; onClick: () => void }
export function Burger({ items }: { items: BurgerItem[] }) {
  const [open, setOpen] = useState(false)
  const ref = useRef<HTMLSpanElement>(null)
  useEffect(() => {
    if (!open) return
    const off = (e: MouseEvent) => { if (!ref.current?.contains(e.target as Node)) setOpen(false) }
    document.addEventListener('click', off)
    return () => document.removeEventListener('click', off)
  }, [open])
  return <span className="burger-wrap" ref={ref}>
    <button type="button" className="burger-btn" aria-label={t('Aksi')} aria-haspopup="menu" aria-expanded={open}
      onClick={e => { e.stopPropagation(); setOpen(o => !o) }}><Icon name="menu" size={18} /></button>
    {open && <span className="burger-menu" role="menu">
      {items.map((it, i) => <button key={i} type="button" onClick={e => { e.stopPropagation(); setOpen(false); it.onClick() }}>
        <Icon name={it.icon} size={18} />{t(it.label)}</button>)}
    </span>}
  </span>
}

/* ---------- Select searchable: klik/fokus lagi = semua opsi muncul lagi ---------- */
export type Opt = { value: string; label: string }
export function ComboSelect({ value, options, onChange, ariaLabel, placeholder }: {
  value: string; options: Opt[]; onChange: (v: string) => void; ariaLabel: string; placeholder?: string
}) {
  const [open, setOpen] = useState(false)
  const [query, setQuery] = useState<string | null>(null) // null = tampilkan semua
  const [pos, setPos] = useState<React.CSSProperties>({})
  const inputRef = useRef<HTMLInputElement>(null)
  const uniq = [...new Map(options.map(o => [o.value, o])).values()]
  const sel = uniq.find(o => o.value === value)
  const label = sel ? tc(tr(sel.label)) : (value ? tc(value) : '')
  const place = () => {
    const el = inputRef.current; if (!el) return
    const r = el.getBoundingClientRect()
    const below = innerHeight - r.bottom - 12, above = r.top - 12
    const left = Math.min(Math.max(8, r.left), Math.max(8, innerWidth - r.width - 8))
    if (below >= 180 || below >= above) setPos({ left, width: r.width, top: r.bottom + 8, bottom: 'auto', maxHeight: Math.min(320, Math.max(120, below)) })
    else setPos({ left, width: r.width, top: 'auto', bottom: innerHeight - r.top + 8, maxHeight: Math.min(320, Math.max(120, above)) })
  }
  const openAll = () => { setQuery(null); setOpen(true); place(); inputRef.current?.select() }
  const q = (query ?? '').trim().toLowerCase()
  const opts = uniq.filter(o => !q || tc(tr(o.label)).toLowerCase().includes(q) || o.label.toLowerCase().includes(q))
  const pick = (v: string) => { onChange(v); setOpen(false); setQuery(null) }
  useEffect(() => {
    if (!open) return
    const re = () => place()
    addEventListener('resize', re); document.addEventListener('scroll', re, true)
    return () => { removeEventListener('resize', re); document.removeEventListener('scroll', re, true) }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open])
  return <div className="combo combo-select">
    <input ref={inputRef} type="search" autoComplete="off" aria-label={t(ariaLabel)} aria-haspopup="listbox" aria-expanded={open}
      placeholder={placeholder ? t(placeholder) : undefined}
      value={query ?? label}
      onFocus={openAll} onClick={openAll}
      onChange={e => { setQuery(e.target.value); setOpen(true); place() }}
      onBlur={() => setTimeout(() => { setOpen(false); setQuery(null) }, 140)}
      onKeyDown={e => {
        if (e.key === 'Escape') { setOpen(false); setQuery(null); inputRef.current?.blur() }
        if (e.key === 'Enter') { e.preventDefault(); if (opts[0]) pick(opts[0].value) }
      }} />
    <span className="combo-chev" aria-hidden="true">▾</span>
    {open && createPortal(<div className="combo-list portal" role="listbox" style={pos}>
      {opts.length ? opts.map(o => (
        <button key={o.value} type="button" role="option" aria-selected={o.value === value}
          className={'combo-opt' + (o.value === value ? ' sel' : '')}
          onMouseDown={e => { e.preventDefault(); pick(o.value) }}>
          {tc(tr(o.label))}{o.value === value ? ' ✓' : ''}
        </button>
      )) : <div className="combo-empty">{t('Tidak ketemu.')}</div>}
    </div>, document.body)}
  </div>
}

export function SearchBox({ value, onChange, placeholder, ariaLabel }: { value: string; onChange: (v: string) => void; placeholder: string; ariaLabel: string }) {
  const ref = useRef<HTMLInputElement>(null)
  useEffect(() => {
    // load halaman/tab: langsung bisa ngetik, desktop saja (pointer fine), jangan rebut fokus modal
    if (matchMedia('(pointer:fine)').matches && !document.querySelector('.overlay'))
      ref.current?.focus({ preventScroll: true })
  }, [])
  return <div className="searchbox"><Icon name="search" size={18} />
    <input ref={ref} type="search" value={value} placeholder={t(placeholder)} aria-label={t(ariaLabel)} onChange={e => onChange(e.target.value)} /></div>
}

export function SortHead({ k, label, cur, onSort, num }: { k: string; label: string; cur: { key: string; dir: number }; onSort: (k: string) => void; num?: boolean }) {
  const on = cur.key === k
  return <th className={(num ? 'num ' : '') + 'nowrap'} aria-sort={on ? (cur.dir < 0 ? 'descending' : 'ascending') : 'none'}>
    <button className="sortbtn" onClick={() => onSort(k)} title={t('Urutkan berdasarkan') + ' ' + t(label).toLowerCase()}>{t(label)}{on ? (cur.dir < 0 ? ' ▼' : ' ▲') : ' ↕'}</button></th>
}

export function StatusBadge({ s }: { s?: string }) {
  const k = String(s || '').toLowerCase()
  return <span className={'badge ' + (k.includes('lunas') ? 'ok' : k.includes('dp') ? 'warn' : 'off')}>{tc(tr(s || '-'))}</span>
}

export function WaBadge({ raw }: { raw?: string }) {
  const href = waHref(raw)
  if (!href) return <span className="wa-badge"><b>WA</b>{fmtWa(raw)}</span>
  return <a className="wa-badge wa-btn" href={href} target="_blank" rel="noopener" onClick={e => e.stopPropagation()}
    title={t('Klik buat chat WhatsApp') + ' ' + fmtWa(raw)} aria-label={t('Chat WhatsApp') + ' ' + fmtWa(raw)}><b>WA</b>{fmtWa(raw)}</a>
}

export function Empty({ children }: { children: ReactNode }) { return <div className="empty">{children}</div> }
export function Loading() { return <div className="skel">{t('Memuat data…')}</div> }
export function ErrBox({ msg, onRetry }: { msg: string; onRetry?: () => void }) {
  return <div className="card"><div className="err" role="alert">{msg}</div>
    {onRetry && <button className="btn" onClick={onRetry}>{t('Coba lagi')}</button>}</div>
}

/** Tooltip chart hover (pengganti .chart-tip vanilla) */
export function ChartTip({ children, tip, className, style }: { children: ReactNode; tip?: string; className?: string; style?: React.CSSProperties }) {
  const [show, setShow] = useState(false)
  const [pos, setPos] = useState({ left: 0, top: 0 })
  const ref = useRef<HTMLDivElement>(null)
  const move = (e: React.PointerEvent) => {
    const wrap = ref.current?.closest('.chart-wrap') as HTMLElement | null
    if (!wrap) return
    const wr = wrap.getBoundingClientRect(), r = (e.currentTarget as HTMLElement).getBoundingClientRect()
    const px = (e.clientX || r.left + r.width / 2) - wr.left
    const half = Math.min(128, wr.width * .44); setPos({ left: Math.min(Math.max(px, half + 4), Math.max(half + 4, wr.width - half - 4)), top: Math.max(r.top - wr.top, 34) })
    setShow(true)
  }
  return <div ref={ref} className={className} style={style} onPointerEnter={move} onPointerMove={move} onPointerLeave={() => setShow(false)}>
    {children}
    {tip && show && <div className="chart-tip show" role="status" style={{ left: pos.left, top: pos.top }}>{tip}</div>}
  </div>
}
