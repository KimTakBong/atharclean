import { useEffect, useMemo, useRef, useState } from 'react'
import { animate, motion, useReducedMotion } from 'motion/react'
import {
  api, cached, cleanerAgg, fmtQty, fmtTgl, fmtTglShort, inRange, invDate, isoOf, MON, PERIODE,
  rng, rp, rpShort, t, tc, tgl, tr, type Chart, type Invoice, type Rekap, type Service, type User,
} from './lib'
import { ChartTip, Empty, ErrBox, Icon, Loading, SortHead, StatusBadge, useModal, useToast } from './ui'
import { useInvoiceActions } from './invoice'

const PIE = ['#1d7fd1', '#22a06b', '#e6a817', '#e05252', '#7c5cd6', '#0ea5b7', '#e06ba7', '#8a94a6']

export function CountUp({ value, format }: { value: number; format: (n:number)=>string }) {
  const [n,setN]=useState(0); const prev=useRef(0); const reduce=useReducedMotion()
  useEffect(()=>{ if(reduce){setN(value);prev.current=value;return}
    const c=animate(prev.current,value,{duration:.9,ease:[.22,1,.36,1],onUpdate:v=>setN(v)})
    prev.current=value; return ()=>c.stop() },[value,reduce])
  return <>{format(Math.round(n))}</>
}
function FloatTip({ tip }: { tip: { x: number; y: number; text: string } | null }) {
  if (!tip) return null
  const half = Math.min(128, innerWidth * .44); const left = Math.min(Math.max(tip.x, half + 8), Math.max(half + 8, innerWidth - half - 8))
  return <div className="float-tip" role="status" style={{ left, top: Math.max(tip.y, 52) }}>{tip.text}</div>
}
const tipAt = (e: { clientX: number; clientY: number }, text: string) => ({ x: e.clientX, y: e.clientY, text })
function HBar({ label, valTxt, pct, tip, onClick }: { label: string; valTxt: string; pct: number; tip?: string; onClick?: () => void }) {
  const [show, setShow] = useState<{ x: number; y: number; text: string } | null>(null)
  const text = tip || label
  return <><button type="button" className="hbar clickable" aria-label={text} onClick={onClick}
    onPointerEnter={e => setShow(tipAt(e, text))} onPointerMove={e => setShow(tipAt(e, text))} onPointerLeave={() => setShow(null)}
    onFocus={e => { const r = e.currentTarget.getBoundingClientRect(); setShow({ x: r.left + r.width / 2, y: r.top, text }) }} onBlur={() => setShow(null)}>
    <span className="hbar-top"><span className="lbl">{tc(label)}</span><b className="val">{valTxt}</b></span>
    <span className="track"><motion.span className="fill" initial={{width:0}} animate={{width:Math.max(2,pct)+'%'}} transition={{duration:.8,ease:[.22,1,.36,1]}} /></span>
  </button><FloatTip tip={show} /></>
}

type BarItem = { label: string; val: number; valTxt: string; tip: string; color?: string; onClick: () => void }
function VBars({ items, minH = 170 }: { items: BarItem[]; minH?: number }) {
  if (!items.length || !items.some(x => x.val > 0)) return <Empty>{t('Belum ada data periode ini.')}</Empty>
  const max = Math.max(...items.map(x => x.val), 1)
  return <div className="chart-wrap" style={{ flex: 1, display: 'flex' }}>
    <div className="vbars" style={{ minHeight: minH }}>
      {items.map((x, i) => (
        <ChartTip key={i} tip={x.tip} className="vbar">
          <div role="button" tabIndex={0} aria-label={x.tip} onClick={x.onClick}
            onKeyDown={e => { if (e.key === 'Enter') x.onClick() }}
            style={{ display: 'contents' }}>
            <span className="vval">{x.valTxt}</span>
            <span className="vplot"><motion.span className="vcol" initial={{height:0}} animate={{height:Math.max(3,Math.round(x.val*100/max))+'%'}} transition={{duration:.7,delay:i*.04,ease:[.22,1,.36,1]}} style={{background:x.color}} /></span>
            <span className="vlbl" title={x.label}>{tc(x.label)}</span>
          </div>
        </ChartTip>
      ))}
    </div>
  </div>
}

function DateRange({ from, to, setFrom, setTo, onApply }: {
  from: string; to: string; setFrom: (v: string) => void; setTo: (v: string) => void; onApply: () => void
}) {
  const [open, setOpen] = useState<'' | 'from' | 'to'>('')
  const [month, setMonth] = useState(isoOf(new Date()).slice(0, 7))
  const toggle = (which: 'from' | 'to') => {
    if (open === which) { setOpen(''); return }
    setOpen(which); setMonth(((which === 'from' ? from : to) || isoOf(new Date())).slice(0, 7))
  }
  const pick = (iso: string) => {
    if (open === 'from' || !from || (from && to)) { setFrom(iso); setTo(''); setOpen('to') }
    else {
      if (iso < from) { setTo(from); setFrom(iso) } else setTo(iso)
      setOpen('from')
    }
  }
  const [y, m] = month.split('-').map(Number)
  const start = new Date(y, m - 1, 1 - ((new Date(y, m - 1, 1).getDay() + 6) % 7))
  const cells = Array.from({ length: 42 }, (_, i) => { const d = new Date(start); d.setDate(start.getDate() + i); return d })
  return <div className="daterange">
    <button type="button" className="dateinput" onClick={() => toggle('from')} aria-label={t('Dari tanggal')}><Icon name="calendar" size={18} /><span>{fmtTgl(from)}</span></button>
    <span className="muted">{tr('s/d')}</span>
    <button type="button" className="dateinput" onClick={() => toggle('to')} aria-label={t('Sampai tanggal')}><Icon name="calendar" size={18} /><span>{fmtTgl(to)}</span></button>
    <button type="button" className="btn sm" onClick={() => { setOpen(''); onApply() }}>{t('Terapkan')}</button>
    {open && <div className="calpop" role="dialog" aria-label={t('Pilih rentang tanggal')}>
      <div className="cal-head">
        <button type="button" aria-label={t('Bulan sebelumnya')} onClick={() => setMonth(isoOf(new Date(y, m - 2, 1)).slice(0, 7))}>‹</button>
        <h3>{MON[m - 1]} {y}</h3>
        <button type="button" aria-label={t('Bulan berikutnya')} onClick={() => setMonth(isoOf(new Date(y, m, 1)).slice(0, 7))}>›</button>
      </div>
      <div className="cal-grid">
        {['Sen', 'Sel', 'Rab', 'Kam', 'Jum', 'Sab', 'Min'].map(d => <span key={d} className="dow">{t(d)}</span>)}
        {cells.map(d => {
          const iso = isoOf(d), dim = d.getMonth() !== m - 1
          const sel = iso === from || iso === to
          const inr = from && to && iso > from && iso < to
          return <button key={iso} type="button" className={'cal-day' + (dim ? ' dim' : '') + (sel ? ' sel' : '') + (inr ? ' inrange' : '')}
            onClick={() => pick(iso)}>{d.getDate()}</button>
        })}
      </div>
      <div className="cal-foot">
        <span className="muted">{from ? fmtTgl(from) : t('Pilih tanggal mulai')}{to ? ' ' + tr('s/d') + ' ' + fmtTgl(to) : ''}</span>
        <button type="button" className="btn ghost sm" onClick={() => setOpen('')}>{t('Tutup')}</button>
        <button type="button" className="btn sm" onClick={() => { setOpen(''); onApply() }}>{t('Terapkan')}</button>
      </div>
    </div>}
  </div>
}

export function Dashboard({ me, refreshKey, onChanged }: { me: User; refreshKey: number; onChanged: () => void }) {
  const modal = useModal()
  const toast = useToast()
  const { openInvoice, openList } = useInvoiceActions(me, onChanged)
  const [periode, setPeriode] = useState('bulan_ini')
  const [from, setFrom] = useState(''); const [to, setTo] = useState('')
  const [applied, setApplied] = useState<{ from: string; to: string } | null>(null)
  const [trendTab, setTrendTab] = useState<'income' | 'status'>('income')
  const [orderTab, setOrderTab] = useState<'hari' | 'jam'>('hari')
  const [topMode, setTopMode] = useState<'total' | 'qty' | 'orders'>('total')
  const [trenTip, setTrenTip] = useState<{ left: number; top: number; text: string } | null>(null)
  const [floatTip, setFloatTip] = useState<{ x: number; y: number; text: string } | null>(null)
  const [rekap, setRekap] = useState<Rekap | null>(null)
  const [rows, setRows] = useState<Invoice[]>([])
  const [services, setServices] = useState<Service[]>([])
  const [chart, setChart] = useState<Chart | null>(null)
  const [err, setErr] = useState('')

  useEffect(() => {
    let live = true
    const q = 'chart&periode=' + periode + (periode === 'custom' && applied ? '&from=' + applied.from + '&to=' + applied.to : '')
    Promise.all([
      cached('rekap', () => api('rekap')),
      cached('invoices', async () => (await api('list')).invoices as Invoice[]),
      cached('services', async () => (await api('services_all')).services as Service[]).catch(() => [] as Service[]),
      cached('chart_' + q, () => api(q)),
    ]).then(([r, inv, svc, ch]) => { if (live) { setRekap(r); setRows(inv); setServices(svc); setChart(ch); setErr('') } })
      .catch(e => { if (live) setErr(e.message) })
    return () => { live = false }
  }, [periode, applied, refreshKey])

  const extra = useMemo(() => {
    if (!chart) return null
    const inP = rows.filter(x => inRange(x, chart.dari, chart.sampai))
    const total = inP.reduce((a, x) => a + Number(x.total || 0), 0)
    const sorted = [...inP].sort((a, b) => Number(a.total) - Number(b.total))
    const median = sorted.length ? Number(sorted[Math.floor(sorted.length / 2)].total) : 0
    const avg = inP.length ? Math.round(total / inP.length) : 0
    const custKey = (x: Invoice) => x.client_id ? 'id:' + x.client_id
      : (String(x.client_wa || '').replace(/\D/g, '') ? 'wa:' + String(x.client_wa).replace(/\D/g, '') : 'nama:' + String(x.client_nama || '').trim().toLowerCase())
    const orderCount: Record<string, number> = {}
    rows.forEach(x => { if (invDate(x) <= chart.sampai) orderCount[custKey(x)] = (orderCount[custKey(x)] || 0) + 1 })
    const baru = inP.filter(x => (orderCount[custKey(x)] || 0) <= 1)
    const repeat = inP.filter(x => (orderCount[custKey(x)] || 0) > 1)
    const custMap: Record<string, { nama: string; n: number; total: number }> = {}
    inP.forEach(x => { const k = x.client_nama || '-'; custMap[k] ??= { nama: k, n: 0, total: 0 }; custMap[k].n++; custMap[k].total += Number(x.total || 0) })
    const custAll = Object.values(custMap).sort((a, b) => b.total - a.total)
    const katMap: Record<string, string> = {}
    services.forEach(s => { if (s.nama) katMap[s.nama] = s.kategori || '' })
    const katAgg: Record<string, { nama: string; total: number; orders: number; ids: Set<number> }> = {}
    ;(chart.top_layanan_semua || []).forEach(x => {
      const k = katMap[x.nama] || x.treatment || 'Lainnya'
      katAgg[k] ??= { nama: k, total: 0, orders: 0, ids: new Set() }
      katAgg[k].total += Number(x.total || 0); katAgg[k].orders += Number(x.orders || 0)
      ;(x.invoice_ids || []).forEach(id => katAgg[k].ids.add(id))
    })
    const katAll = Object.values(katAgg).sort((a, b) => b.total - a.total)
    const hariLbl = ['Sen', 'Sel', 'Rab', 'Kam', 'Jum', 'Sab', 'Min']
    const hari = hariLbl.map(label => ({ label, val: 0, rows: [] as Invoice[] }))
    inP.forEach(x => { const i = (new Date(invDate(x) + 'T00:00:00').getDay() + 6) % 7; hari[i].val++; hari[i].rows.push(x) })
    const jamLbl = ['00–05', '06–11', '12–16', '17–23']
    const jam = jamLbl.map(label => ({ label, val: 0, rows: [] as Invoice[] }))
    inP.forEach(x => { const h = Number(String(x.created_at).slice(11, 13)) || 0; const i = h < 6 ? 0 : h < 12 ? 1 : h < 17 ? 2 : 3; jam[i].val++; jam[i].rows.push(x) })
    const statusTren = (chart.tren || []).map(d => {
      const key = chart.tren_bulanan ? d.tanggal.slice(0, 7) : d.tanggal
      const inT = (x: Invoice) => chart.tren_bulanan ? invDate(x).slice(0, 7) === key : invDate(x) === key
      return {
        tanggal: d.tanggal,
        lunas: inP.filter(x => inT(x) && String(x.status_bayar).toLowerCase() === 'lunas'),
        belum: inP.filter(x => inT(x) && String(x.status_bayar).toLowerCase() !== 'lunas'),
      }
    })
    return { inP, avg, median, baru, repeat, custKey, custAll, katAll, hari, jam, statusTren, cleaner: cleanerAgg(inP) }
  }, [chart, rows, services])

  if (err) return <ErrBox msg={err} onRetry={onChanged} />
  if (!chart || !rekap || !extra) return <Loading />

  const periodeLabel = { hari_ini: 'Hari ini', minggu_ini: 'Minggu ini', bulan_ini: 'Bulan ini', tahun_ini: 'Tahun ini', custom: 'Rentang tanggal' }[periode] || periode
  const rentang = chart.dari === chart.sampai ? chart.dari : rng(chart.dari, chart.sampai)
  const setRep = (p: string) => { if (periode !== p) setPeriode(p) }
  const applyCustom = () => {
    if (!from || !to) { toast('Pilih tanggal dari dan sampai dulu ya.', true); return }
    const [a, b] = from > to ? [to, from] : [from, to]
    setFrom(a); setTo(b); setApplied({ from: a, to: b }); setPeriode('custom')
  }
  const openTren = (tanggal: string) => {
    if (chart.tren_bulanan) {
      const ym = tanggal.slice(0, 7)
      openList(t('Invoice') + ' ' + MON[Number(tanggal.slice(5, 7)) - 1] + ' ' + tanggal.slice(0, 4), fmtTgl(ym + '-01').slice(3),
        rows.filter(x => invDate(x).slice(0, 7) === ym))
    } else openList(t('Invoice') + ' ' + fmtTgl(tanggal), fmtTgl(tanggal), rows.filter(x => invDate(x) === tanggal))
  }
  const openStatus = (paid: boolean) => openList(paid ? t('Invoice sudah bayar') : t('Invoice belum lunas'), rng(chart.dari, chart.sampai),
    extra.inP.filter(x => (String(x.status_bayar).toLowerCase() === 'lunas') === paid))
  const openCleaner = (nama: string) => {
    if (nama === 'Lainnya') { openCleanerList(); return }
    openList(t('Invoice') + ' ' + tc(nama), rng(chart.dari, chart.sampai), extra.inP.filter(x => (x.cleaner_nama || x.cleaner) === nama))
  }
  const openCleanerList = () => modal.open(<>
    <h2>{t('Semua cleaner')}</h2><p className="muted">{rng(chart.dari, chart.sampai)} · {t('klik cleaner buat daftar invoicenya.')}</p>
    <div className="tblwrap"><table style={{ minWidth: 480 }}>
      <thead><tr><th>Cleaner</th><th className="num">{t('Order')}</th><th className="num">{t('Belum lunas')}</th><th className="num">Income</th></tr></thead>
      <tbody>{extra.cleaner.map(c => <tr key={c.nama} className="clickable" tabIndex={0} onClick={() => openCleaner(c.nama)}
        onKeyDown={e => { if (e.key === 'Enter') openCleaner(c.nama) }}>
        <td><b>{tc(c.nama)}</b></td><td className="num">{c.n} invoice</td><td className="num">{c.belum}</td><td className="num"><b>{rp(c.total)}</b></td></tr>)}</tbody>
    </table></div>
    <div className="modal-actions"><button className="btn ghost" onClick={modal.close}>{t('Tutup')}</button></div>
  </>, { wide: true, stack: modal.depth > 0 })

  /* Tren SVG */
  const tren = chart.tren || []
  const W = 720, H = 220, padL = 18, padR = 76, padT = 18, padB = 30
  const maxTren = Math.max(...tren.map(d => d.total), 1)
  const tx = (i: number) => padL + (W - padL - padR) * (tren.length === 1 ? 0.5 : i / (tren.length - 1))
  const ty = (v: number) => padT + (H - padT - padB) * (1 - v / maxTren)
  const pts = tren.map((d, i) => tx(i).toFixed(1) + ',' + ty(d.total).toFixed(1)).join(' ')
  const step = Math.ceil(tren.length / 7)

  /* Status pembayaran */
  const lunasRows = chart.status.filter(x => /lunas/i.test(x.status))
  const belumRows = chart.status.filter(x => !/lunas/i.test(x.status))
  const sum = (a: typeof chart.status) => a.reduce((s, x) => s + Number(x.total || 0), 0)
  const cnt = (a: typeof chart.status) => a.reduce((s, x) => s + Number(x.n || 0), 0)
  const paid = sum(lunasRows), unpaid = sum(belumRows), payTotal = paid + unpaid
  const pct = (v: number) => payTotal ? Math.round(v * 1000 / payTotal) / 10 : 0
  const pctTxt = (v: number) => String(pct(v)).replace('.', ',') + '%'

  /* Top layanan */
  const topAll = chart.top_layanan_semua || chart.top_layanan || []
  const topData = [...topAll].sort((a, b) => Number(b[topMode] || 0) - Number(a[topMode] || 0)).slice(0, 5)
  const topHint = { total: 'Berdasarkan income', qty: 'Berdasarkan qty dipesan', orders: 'Berdasarkan banyak invoice' }[topMode] + ' · klik batang buat daftar invoicenya.'

  /* Pie cleaner */
  let pieData = (chart.cleaner_top || []).slice(0, 5)
  if ((chart.cleaner_top || []).length > 5) {
    const rest = chart.cleaner_top.slice(5)
    pieData = [...pieData, { nama: 'Lainnya', total: rest.reduce((a, x) => a + Number(x.total || 0), 0), n: rest.reduce((a, x) => a + Number(x.n || 0), 0) }]
  }
  const pieSum = pieData.reduce((a, x) => a + Number(x.total || 0), 0) || 1
  let ang = -Math.PI / 2
  const slices = pieData.map((d, i) => {
    const frac = Number(d.total || 0) / pieSum
    const tip = tc(d.nama) + ' · ' + rp(d.total) + ' · ' + (frac * 100).toFixed(1).replace('.', ',') + '% · ' + d.n + ' invoice'
    if (pieData.length === 1) return { d, i, tip, path: null as string | null }
    const a2 = ang + frac * Math.PI * 2
    const p = `M100,100 L${(100 + 92 * Math.cos(ang)).toFixed(1)},${(100 + 92 * Math.sin(ang)).toFixed(1)} A92,92 0 ${frac > 0.5 ? 1 : 0} 1 ${(100 + 92 * Math.cos(a2)).toFixed(1)},${(100 + 92 * Math.sin(a2)).toFixed(1)} Z`
    ang = a2
    return { d, i, tip, path: p }
  })

  const custN = (a: Invoice[]) => new Set(a.map(extra.custKey)).size
  const maxCust = Math.max(...extra.custAll.slice(0, 5).map(c => c.total), 1)
  const maxKat = Math.max(...extra.katAll.slice(0, 6).map(c => c.total), 1)
  const maxLoad = Math.max(...extra.cleaner.map(c => c.n), 1)
  const stMax = Math.max(...extra.statusTren.map(s => s.lunas.length + s.belum.length), 1)
  const stStep = Math.ceil(extra.statusTren.length / 14)

  const topDetail = () => modal.open(<TopDetail rows={topAll} />, { wide: true, stack: modal.depth > 0 })
  const allCustomers = () => modal.open(<>
    <h2>{t('Semua customer')}</h2><p className="muted">{rng(chart.dari, chart.sampai)} · {extra.custAll.length} customer · {t('klik buat invoicenya.')}</p>
    {extra.custAll.length ? <div className="tblwrap"><table style={{ minWidth: 480 }}>
      <thead><tr><th>Customer</th><th className="num">{t('Order')}</th><th className="num">{t('Total belanja')}</th></tr></thead>
      <tbody>{extra.custAll.map(c => <tr key={c.nama} className="clickable" tabIndex={0}
        onClick={() => openList(t('Invoice') + ' ' + tc(c.nama), rng(chart.dari, chart.sampai), extra.inP.filter(x => x.client_nama === c.nama))}
        onKeyDown={e => { if (e.key === 'Enter') openList(t('Invoice') + ' ' + tc(c.nama), rng(chart.dari, chart.sampai), extra.inP.filter(x => x.client_nama === c.nama)) }}>
        <td><b>{tc(c.nama)}</b></td><td className="num">{c.n}x</td><td className="num"><b>{rp(c.total)}</b></td></tr>)}</tbody>
    </table></div> : <Empty>{t('Belum ada customer periode ini.')}</Empty>}
    <div className="modal-actions"><button className="btn ghost" onClick={modal.close}>{t('Tutup')}</button></div>
  </>, { wide: true, stack: modal.depth > 0 })
  const allKategori = () => modal.open(<>
    <h2>{t('Semua kategori layanan')}</h2><p className="muted">{rng(chart.dari, chart.sampai)} · {extra.katAll.length} {t('kategori')} · {t('klik buat invoicenya.')}</p>
    {extra.katAll.length ? <div className="tblwrap"><table style={{ minWidth: 480 }}>
      <thead><tr><th>{t('Kategori')}</th><th className="num">Invoice</th><th className="num">Income</th></tr></thead>
      <tbody>{extra.katAll.map(c => <tr key={c.nama} className="clickable" tabIndex={0}
        onClick={() => openList(t('Layanan') + ' ' + tc(c.nama), rng(chart.dari, chart.sampai), rows.filter(x => c.ids.has(Number(x.id))))}
        onKeyDown={e => { if (e.key === 'Enter') openList(t('Layanan') + ' ' + tc(c.nama), rng(chart.dari, chart.sampai), rows.filter(x => c.ids.has(Number(x.id)))) }}>
        <td><b>{tc(c.nama)}</b></td><td className="num">{c.orders}</td><td className="num"><b>{rp(c.total)}</b></td></tr>)}</tbody>
    </table></div> : <Empty>{t('Belum ada layanan terjual.')}</Empty>}
    <div className="modal-actions"><button className="btn ghost" onClick={modal.close}>{t('Tutup')}</button></div>
  </>, { wide: true, stack: modal.depth > 0 })

  return <>
    <section className="stats">
      {PERIODE.map(([k, l]) => k === 'hari_ini'
        ? <div key={k} className="stat static"><span className="lbl">{t(l)}</span><div className="val"><CountUp value={Number(rekap[k]?.total||0)} format={rp} /></div>
          <span className="cnt">{rekap[k]?.n || 0} invoice</span></div>
        : <button key={k} type="button" className="stat" onClick={() => setRep(k)} aria-label={t('Filter') + ' ' + t(l)}>
          <span className="lbl">{t(l)}</span><div className="val"><CountUp value={Number(rekap[k]?.total||0)} format={rp} /></div>
          <span className="cnt">{rekap[k]?.n || 0} invoice</span>
          <span className="go">{periode === k ? t('Filter aktif') + ' ✓' : t('Pakai filter ini') + ' ›'}</span></button>)}
    </section>

    <section className="card" style={{ marginBottom: 18 }}>
      <div className="card-head"><div>
        <h2>Income {t(periodeLabel)}</h2>
        <p className="hint">{rentang} · {chart.invoice_n} invoice · {t('semua chart & daftar di bawah ikut filter ini.')}</p>
      </div><span className="total-big">{rp(chart.income)}</span></div>
      <div className="periode-bar">
        <span className="seg periode-seg" role="group" aria-label={t('Periode income')}>
          {([['minggu_ini', 'Mingguan'], ['bulan_ini', 'Bulanan'], ['tahun_ini', 'Tahunan']] as const).map(([k, l]) => (
            <button key={k} type="button" className={periode === k ? 'active' : ''} onClick={() => setRep(k)}>{t(l)}</button>
          ))}
        </span><span className="spacer" />
        <DateRange from={from} to={to} setFrom={setFrom} setTo={setTo} onApply={applyCustom} />
      </div>
    </section>

    <div className="chart-grid">
      <section className="chart-card chart-wide">
        <div className="split-8-4"><div>
          <div className="seg sm card-tabs" role="group" aria-label={t('Tab tren')}>
            <button type="button" className={trendTab === 'income' ? 'active' : ''} onClick={() => setTrendTab('income')}>{t('Tren pendapatan')}</button>
            <button type="button" className={trendTab === 'status' ? 'active' : ''} onClick={() => setTrendTab('status')}>{t('Tren status pembayaran')}</button>
          </div>
          {trendTab === 'income' ? <>
            <p className="hint">{t('Pendapatan')} {chart.tren_bulanan ? t('bulanan') : t('harian')} · {t(periodeLabel)} ({rentang}){me.role === 'admin' ? ' · ' + t('semua cleaner') : ' · ' + t('kamu sendiri')}. {t('Hover titik buat angka pasti, klik buat daftar invoice tanggal itu.')}</p>
            {!tren.length ? <Empty>{t('Belum ada data penjualan.')}</Empty> : (
              <div className="chart-wrap">
                <svg className="tren-svg" viewBox={`0 0 ${W} ${H}`} role="img" aria-label={t('Grafik tren pendapatan')}>
                  {[0, .5, 1].map(f => <g key={f}>
                    <line x1={padL} x2={W - padR} y1={ty(maxTren * f)} y2={ty(maxTren * f)} stroke="var(--border)" strokeWidth="1" />
                    <text x={W - padR + 8} y={ty(maxTren * f) + 4} fontSize="11" fill="var(--muted)">{rpShort(maxTren * f)}</text>
                  </g>)}
                  <polygon points={`${padL},${H - padB} ${pts} ${W - padR},${H - padB}`} fill="var(--blue)" opacity="0.14" />
                  <polyline className="tren-line" points={pts} fill="none" stroke="var(--blue)" strokeWidth="3" strokeLinejoin="round" strokeLinecap="round" />
                  {tren.map((d, i) => (
                    <g key={d.tanggal + i} className="tren-pt" tabIndex={0} role="button" aria-label={fmtTgl(d.tanggal) + ' · ' + rp(d.total) + ' · ' + d.n + ' invoice'}
                      onPointerEnter={() => setTrenTip({ left: tx(i) * 100 / W, top: ty(d.total) * 100 / H, text: fmtTgl(d.tanggal) + ' · ' + rp(d.total) + ' · ' + d.n + ' invoice' })}
                      onPointerLeave={() => setTrenTip(null)}
                      onFocus={() => setTrenTip({ left: tx(i) * 100 / W, top: ty(d.total) * 100 / H, text: fmtTgl(d.tanggal) + ' · ' + rp(d.total) + ' · ' + d.n + ' invoice' })}
                      onBlur={() => setTrenTip(null)}
                      onClick={() => openTren(d.tanggal)} onKeyDown={e => { if (e.key === 'Enter') openTren(d.tanggal) }}>
                      <circle className="halo" cx={tx(i)} cy={ty(d.total)} r="11" fill="var(--blue)" />
                      <circle cx={tx(i)} cy={ty(d.total)} r="3.5" fill="var(--blue)" />
                      <circle cx={tx(i)} cy={ty(d.total)} r="16" fill="transparent" />
                    </g>
                  ))}
                  {tren.map((d, i) => (i % step === 0 || i === tren.length - 1)
                    ? <text key={'l' + i} x={tx(i)} y={H - 8} fontSize="11" fill="var(--muted)" textAnchor="middle">{fmtTglShort(d.tanggal)}</text> : null)}
                </svg>
                {trenTip && <div className="tren-tip" role="status" style={{ left: `clamp(112px, ${trenTip.left}%, calc(100% - 112px))`, top: trenTip.top + '%' }}>{trenTip.text}</div>}
              </div>)}
          </> : <>
            <p className="hint">{t('Hijau lunas, oranye belum, per titik tren. Klik buat invoicenya.')}</p>
            {extra.statusTren.some(s => s.lunas.length + s.belum.length) ? (
              <div className="chart-wrap" style={{ flex: 1, display: 'flex' }}>
                <div className="vbars" style={{ minHeight: 170 }}>
                  {extra.statusTren.map((s, i) => {
                    const n = s.lunas.length + s.belum.length
                    const lh = n ? Math.round(s.lunas.length * 100 / n) : 0
                    const lbl = fmtTglShort(s.tanggal)
                    const open = () => openList(t('Invoice') + ' ' + fmtTgl(s.tanggal),
                      s.lunas.length + ' ' + t('lunas') + ' · ' + s.belum.length + ' ' + t('belum lunas'), [...s.lunas, ...s.belum])
                    return <ChartTip key={i} className="vbar"
                      tip={`${lbl} · ${rp(s.lunas.reduce((a, x) => a + Number(x.total), 0))} · ${Math.round(lh)}% · ${s.lunas.length} invoice ${t('lunas')}, ${s.belum.length} ${t('belum')}`}>
                      <div role="button" tabIndex={0} onClick={open} onKeyDown={e => { if (e.key === 'Enter') open() }} style={{ display: 'contents' }}>
                        <span className="vval">{extra.statusTren.length <= 14 ? (n || '') : ''}</span>
                        <span className="vplot"><span style={{ width: 'min(40px,86%)', height: Math.max(3, Math.round(n * 100 / stMax)) + '%', display: 'flex', flexDirection: 'column', borderRadius: '8px 8px 3px 3px', overflow: 'hidden' }}>
                          <span style={{ background: '#d97706', height: (100 - lh) + '%' }} /><span style={{ background: 'var(--ok)', height: lh + '%' }} />
                        </span></span>
                        <span className="vlbl">{i % stStep === 0 || i === extra.statusTren.length - 1 ? lbl : ''}</span>
                      </div>
                    </ChartTip>
                  })}
                </div>
              </div>) : <Empty>{t('Belum ada invoice periode ini.')}</Empty>}
          </>}
        </div>
          <div className="split-side">
            <h2>{t('Status pembayaran')}</h2>
            <p className="hint">{t(periodeLabel)} · {rentang}. {t('Kiri sudah bayar, kanan belum lunas. Klik buat daftar invoicenya.')}</p>
            {payTotal ? <>
              <div className="chart-wrap paybar-wrap">
                <div className="paybar" role="img" aria-label={`${t('Status pembayaran')}: ${rp(paid)} (${pctTxt(paid)}), ${rp(unpaid)} (${pctTxt(unpaid)})`}>
                  {paid > 0 && <div className="payseg paid" style={{ width: pct(paid) + '%' }} tabIndex={0} role="button"
                    aria-label={`${rp(paid)} · ${pctTxt(paid)} · ${cnt(lunasRows)} invoice`}
                    onPointerEnter={e => setFloatTip(tipAt(e, `${rp(paid)} · ${pctTxt(paid)} · ${cnt(lunasRows)} invoice`))} onPointerMove={e => setFloatTip(tipAt(e, `${rp(paid)} · ${pctTxt(paid)} · ${cnt(lunasRows)} invoice`))} onPointerLeave={() => setFloatTip(null)}
                    onClick={() => openStatus(true)} onKeyDown={e => { if (e.key === 'Enter') openStatus(true) }}>{pct(paid) >= 18 ? pctTxt(paid) : ''}</div>}
                  {unpaid > 0 && <div className="payseg unpaid" style={{ width: pct(unpaid) + '%' }} tabIndex={0} role="button"
                    aria-label={`${rp(unpaid)} · ${pctTxt(unpaid)} · ${cnt(belumRows)} invoice`}
                    onPointerEnter={e => setFloatTip(tipAt(e, `${rp(unpaid)} · ${pctTxt(unpaid)} · ${cnt(belumRows)} invoice`))} onPointerMove={e => setFloatTip(tipAt(e, `${rp(unpaid)} · ${pctTxt(unpaid)} · ${cnt(belumRows)} invoice`))} onPointerLeave={() => setFloatTip(null)}
                    onClick={() => openStatus(false)} onKeyDown={e => { if (e.key === 'Enter') openStatus(false) }}>{pct(unpaid) >= 18 ? pctTxt(unpaid) : ''}</div>}
                </div>
                <div className="pay-legend">
                  <div className="side"><span><i className="dot" style={{ background: 'var(--ok)' }} />{t('Sudah bayar')}</span><b>{rp(paid)} · {pctTxt(paid)}</b><span>{cnt(lunasRows)} invoice {t('lunas')}</span></div>
                  <div className="side right"><span>{t('Belum lunas')}<i className="dot" style={{ background: '#d97706', margin: '0 0 0 6px' }} /></span><b>{rp(unpaid)} · {pctTxt(unpaid)}</b>
                    <span>{cnt(belumRows)} invoice{belumRows.length ? ' (' + belumRows.map(x => tc(x.status) + ' ' + x.n).join(', ') + ')' : ''}</span></div>
                </div>
              </div>
            </> : <Empty>{t('Belum ada invoice.')}</Empty>}
            <div className="unpaid-head">{t('Belum lunas')} ({chart.belum_lunas.length})</div>
            <p className="hint" style={{ marginBottom: 6 }}>{t('Klik invoice buat detail & tandai lunas.')}</p>
            <div className="unpaid-list">
              {chart.belum_lunas.length ? chart.belum_lunas.map(x => (
                <button key={x.id} type="button" className="unpaid-row" onClick={() => openInvoice(x.id)} title={t('Lihat detail') + ' ' + x.nomor}>
                  <span className="hbar-top"><span className="lbl"><b>{x.nomor}</b> · {tc(x.client_nama)}</span><b className="val">{rp(x.total)}</b></span>
                  <span className="muted"><StatusBadge s={x.status_bayar} /> {tc(x.cleaner_nama || '')} · {tgl(x.created_at)}</span>
                </button>
              )) : <Empty>{t('Semua invoice periode ini sudah lunas.')}</Empty>}
            </div>
          </div>
        </div>
      </section>

      <section className="chart-card chart-wide">
        <div className="split-6-6">
          <div className="split-col split-body">
            <h2>Income {t('per kategori')}</h2><p className="hint">{t('Income per kategori layanan. Klik buat invoicenya.')}</p>
            {extra.katAll.length ? extra.katAll.slice(0, 6).map(c => (
              <HBar key={c.nama} label={c.nama} valTxt={rpShort(c.total)} pct={Math.round(c.total * 100 / maxKat)}
                tip={`${tc(c.nama)} · ${rp(c.total)} · ${c.orders} invoice`}
                onClick={() => openList(t('Layanan') + ' ' + tc(c.nama), rng(chart.dari, chart.sampai), rows.filter(x => c.ids.has(Number(x.id))))} />
            )) : <Empty>{t('Belum ada layanan terjual.')}</Empty>}
            <button type="button" className="chart-more" onClick={allKategori}>{t('Lihat semua kategori')} ›</button>
          </div>
          <div className="split-col split-body">
            <h2>Income {t('per layanan')}</h2><p className="hint">{t(topHint)}</p>
            <span className="seg sm card-tabs" role="group" aria-label={t('Filter top layanan')}>
              {([['total', 'Income'], ['qty', 'Qty'], ['orders', 'Invoice']] as const).map(([k, l]) => (
                <button key={k} type="button" className={topMode === k ? 'active' : ''} onClick={() => setTopMode(k)}>{l}</button>
              ))}
            </span>
            <VBars items={topData.map(x => ({
              label: x.nama, val: Number(x[topMode] || 0),
              valTxt: topMode === 'total' ? rpShort(x.total) : topMode === 'qty' ? fmtQty(x.qty, x.satuan) : x.orders + ' invoice',
              tip: `${tc(x.nama)} (${tc(x.treatment)}) · ${t('dipesan')} ${x.orders} invoice · qty ${fmtQty(x.qty, x.satuan)} · ${t('total')} ${rp(x.total)}`,
              onClick: () => openList(tc(x.nama), tc(x.treatment) + ' · ' + rng(chart.dari, chart.sampai),
                rows.filter(r => new Set((x.invoice_ids || []).map(Number)).has(Number(r.id)))),
            }))} />
            <button type="button" className="chart-more" onClick={topDetail}>{t('Lihat detail semua layanan')} ›</button>
          </div>
        </div>
      </section>

      <section className="chart-card chart-half">
        <div className="split-main-side">
          <div className="split-body">
            <h2>{t('Top Customer')}</h2><p className="hint">{t('Belanja terbesar periode ini. Klik buat invoicenya.')}</p>
            {extra.custAll.length ? extra.custAll.slice(0, 5).map(c => (
              <HBar key={c.nama} label={c.nama} valTxt={rpShort(c.total) + ' · ' + c.n + 'x'} pct={Math.round(c.total * 100 / maxCust)}
                tip={`${tc(c.nama)} · ${rp(c.total)} · ${c.n} invoice`}
                onClick={() => openList(t('Invoice') + ' ' + tc(c.nama), rng(chart.dari, chart.sampai), extra.inP.filter(x => x.client_nama === c.nama))} />
            )) : <Empty>{t('Belum ada customer periode ini.')}</Empty>}
            <button type="button" className="chart-more" onClick={allCustomers}>{t('Lihat semua customer')} ›</button>
          </div>
          <div className="split-side">
            <h2>{t('Customer baru vs repeat')}</h2>
            <p className="hint">{t('Repeat = order lebih dari sekali. Baru = pertama kali, baru sekali.')}</p>
            <VBars items={[
              { label: 'Baru', val: extra.baru.length, valTxt: custN(extra.baru) + ' cust · ' + extra.baru.length + ' inv', color: '#22a06b',
                tip: `${t('Customer baru')} · ${custN(extra.baru)} customer · ${extra.baru.length} invoice · ${rp(extra.baru.reduce((a, x) => a + Number(x.total), 0))}`,
                onClick: () => openList(t('Invoice customer baru'), rng(chart.dari, chart.sampai), extra.baru) },
              { label: 'Repeat', val: extra.repeat.length, valTxt: custN(extra.repeat) + ' cust · ' + extra.repeat.length + ' inv',
                tip: `${t('Customer repeat')} · ${custN(extra.repeat)} customer · ${extra.repeat.length} invoice · ${rp(extra.repeat.reduce((a, x) => a + Number(x.total), 0))}`,
                onClick: () => openList(t('Invoice customer repeat'), rng(chart.dari, chart.sampai), extra.repeat) },
            ]} />
          </div>
        </div>
      </section>

      <section className="chart-card chart-half avg-order">
        <div className="split-6-6">
          <div className="split-col">
            <h2>{t('Rata-rata nilai invoice')}</h2>
            <p className="hint">{rng(chart.dari, chart.sampai)} · {t('klik buat semua invoice periode ini.')}</p>
            {extra.inP.length ? <button type="button" className="unpaid-row" title={t('Lihat semua invoice periode ini')}
              onClick={() => openList(t('Invoice periode ini'), rng(chart.dari, chart.sampai), extra.inP)}>
              <span className="total-big">{rp(extra.avg)}</span>
              <span className="muted" style={{ display: 'block' }}>{t('rata-rata per invoice')} · median {rp(extra.median)} · {extra.inP.length} invoice</span>
              <span style={{ display: 'block', marginTop: 8 }}>{t('Invoice tertinggi')} <b>{rp(Math.max(...extra.inP.map(x => Number(x.total))))}</b></span>
              <span style={{ display: 'block' }}>{t('Invoice terendah')} <b>{rp(Math.min(...extra.inP.map(x => Number(x.total))))}</b></span>
            </button> : <Empty>{t('Belum ada invoice periode ini.')}</Empty>}
          </div>
          <div className="split-col">
            <div className="seg sm card-tabs" role="group" aria-label={t('Tab order')}>
              <button type="button" className={orderTab === 'hari' ? 'active' : ''} onClick={() => setOrderTab('hari')}>{t('Order per hari')}</button>
              <button type="button" className={orderTab === 'jam' ? 'active' : ''} onClick={() => setOrderTab('jam')}>{t('Jam order')}</button>
            </div>
            {orderTab === 'hari' ? <>
              <p className="hint">{t('Hari tersibuk periode ini. Klik batang buat invoicenya.')}</p>
              <VBars items={extra.hari.map(h => ({
                label: h.label, val: h.val, valTxt: h.val + ' inv',
                tip: `${t(h.label)} · ${h.val} invoice · ${rp(h.rows.reduce((a, x) => a + Number(x.total), 0))}`,
                onClick: () => openList(t('Order hari') + ' ' + t(h.label), rng(chart.dari, chart.sampai), h.rows),
              }))} />
            </> : <>
              <p className="hint">{t('Kapan customer order. Klik batang buat invoicenya.')}</p>
              <VBars items={extra.jam.map(j => ({
                label: j.label, val: j.val, valTxt: j.val + ' inv',
                tip: `${t('Jam')} ${j.label} · ${j.val} invoice · ${rp(j.rows.reduce((a, x) => a + Number(x.total), 0))}`,
                onClick: () => openList(t('Order jam') + ' ' + j.label, rng(chart.dari, chart.sampai), j.rows),
              }))} />
            </>}
          </div>
        </div>
      </section>

      {me.role === 'admin' && <section className="chart-card chart-wide">
        <div className="split-8-4">
          <div>
            <h2>{t('Load vs income cleaner')}</h2>
            <p className="hint">{t('Batang = jumlah order, angka = income. Klik buat invoicenya.')}</p>
            {extra.cleaner.length ? extra.cleaner.map(c => (
              <HBar key={c.nama} label={c.nama} valTxt={c.n + ' order · ' + rpShort(c.total)} pct={Math.round(c.n * 100 / maxLoad)}
                tip={`${tc(c.nama)} · ${c.n} order · ${rp(c.total)} · ${t('belum lunas')} ${c.belum}`}
                onClick={() => openCleaner(c.nama)} />
            )) : <Empty>{t('Belum ada data cleaner.')}</Empty>}
          </div>
          <div className="split-side">
            <h2>{t('Cleaner teratas')}</h2>
            <p className="hint">{t('Pendapatan + jumlah invoice')} {t(periodeLabel)}, {t('buat seimbangkan load kerja. Klik cleaner buat daftar invoicenya.')}</p>
            {!pieData.length ? <Empty>{t('Belum ada data cleaner.')}</Empty> : (
              <div className="chart-wrap pie-wrap">
                <svg className="pie-svg" viewBox="0 0 200 200" role="img" aria-label={t('Pie chart pendapatan cleaner')}>
                  {slices.map(s => s.path
                    ? <path key={s.i} className="pie-slice" d={s.path} fill={PIE[s.i % PIE.length]} stroke="var(--surface)" strokeWidth="2" tabIndex={0} role="button" aria-label={s.tip}
                        onPointerEnter={e => setFloatTip(tipAt(e, s.tip))} onPointerMove={e => setFloatTip(tipAt(e, s.tip))} onPointerLeave={() => setFloatTip(null)}
                        onFocus={e => { const r = e.currentTarget.getBoundingClientRect(); setFloatTip({ x: r.left + r.width / 2, y: r.top, text: s.tip }) }} onBlur={() => setFloatTip(null)}
                        onClick={() => openCleaner(s.d.nama)} onKeyDown={e => { if (e.key === 'Enter') openCleaner(s.d.nama) }} />
                    : <circle key={s.i} className="pie-slice" cx="100" cy="100" r="92" fill={PIE[s.i % PIE.length]} tabIndex={0} role="button" aria-label={s.tip}
                        onPointerEnter={e => setFloatTip(tipAt(e, s.tip))} onPointerMove={e => setFloatTip(tipAt(e, s.tip))} onPointerLeave={() => setFloatTip(null)}
                        onFocus={e => { const r = e.currentTarget.getBoundingClientRect(); setFloatTip({ x: r.left + r.width / 2, y: r.top, text: s.tip }) }} onBlur={() => setFloatTip(null)}
                        onClick={() => openCleaner(s.d.nama)} onKeyDown={e => { if (e.key === 'Enter') openCleaner(s.d.nama) }} />)}
                </svg>
                <div className="pie-legend">
                  {slices.map(s => {
                    const pctv = (Number(s.d.total || 0) * 100 / pieSum).toFixed(1).replace('.', ',')
                    return <div key={s.i} className="row" tabIndex={0} role="button" aria-label={s.tip}
                      onPointerEnter={e => setFloatTip(tipAt(e, s.tip))} onPointerMove={e => setFloatTip(tipAt(e, s.tip))} onPointerLeave={() => setFloatTip(null)}
                      onFocus={e => { const r = e.currentTarget.getBoundingClientRect(); setFloatTip({ x: r.left + r.width / 2, y: r.top, text: s.tip }) }} onBlur={() => setFloatTip(null)}
                      onClick={() => openCleaner(s.d.nama)} onKeyDown={e => { if (e.key === 'Enter') openCleaner(s.d.nama) }}>
                      <span className="dot" style={{ background: PIE[s.i % PIE.length] }} />
                      <span className="nm">{tc(s.d.nama)}</span>
                      <span className="vl">{pctv}% · {rpShort(s.d.total)} · {s.d.n} invoice</span>
                    </div>
                  })}
                </div>
              </div>)}
            {(chart.cleaner_top || []).length > 5 &&
              <button type="button" className="chart-more" onClick={openCleanerList}>{t('Lihat semua cleaner')} ›</button>}
          </div>
        </div>
      </section>}
    </div>
    <FloatTip tip={floatTip} />
  </>
}

function TopDetail({ rows }: { rows: Chart['top_layanan_semua'] }) {
  const modal = useModal()
  const [sort, setSort] = useState({ key: 'qty', dir: -1 })
  const onSort = (k: string) => setSort(s => s.key === k ? { key: k, dir: -s.dir } : { key: k, dir: -1 })
  const list = [...rows].sort((a, b) => (Number((a as unknown as Record<string, number>)[sort.key] || 0) - Number((b as unknown as Record<string, number>)[sort.key] || 0)) * sort.dir)
  return <>
    <h2>{t('Detail layanan')}</h2>
    <p className="muted">{t('Klik header Qty dipesan / Invoice / Total income buat urutkan naik-turun. Periode terpilih.')}</p>
    <div className="tblwrap"><table style={{ minWidth: 520 }}>
      <thead><tr><th>#</th><th>{t('Layanan')}</th>
        <SortHead k="qty" label="Qty dipesan" cur={sort} onSort={onSort} num />
        <SortHead k="orders" label="Invoice" cur={sort} onSort={onSort} num />
        <SortHead k="total" label="Total income" cur={sort} onSort={onSort} num /></tr></thead>
      <tbody>{list.length ? list.map((x, i) => <tr key={i}>
        <td>{i + 1}</td><td><b>{tc(x.nama)}</b><br /><span className="muted">{tc(x.treatment)}</span></td>
        <td className="num"><b>{fmtQty(x.qty, x.satuan)}</b></td><td className="num">{x.orders} invoice</td>
        <td className="num">{rp(x.total)}</td></tr>)
        : <tr><td colSpan={5}>{t('Belum ada layanan terjual di periode ini.')}</td></tr>}</tbody>
    </table></div>
    <div className="modal-actions"><button className="btn ghost" onClick={modal.close}>{t('Tutup')}</button></div>
  </>
}
