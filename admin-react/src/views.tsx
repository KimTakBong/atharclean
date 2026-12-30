import { useEffect, useMemo, useState, type FormEvent } from 'react'
import {
  api, cached, cleanerAgg, invCache, PERIODE, PERM_LABEL, periodeRange, inRange, post, rp, setCache, t, tc, tgl,
  type Account, type Category, type Customer, type Invoice, type Lang, type PayInfo, type Service, type User,
} from './lib'
import { Burger, ComboSelect, Empty, ErrBox, Icon, Loading, SearchBox, SortHead, useModal, useToast, WaBadge } from './ui'
import { InvoiceTable, useInvoiceActions } from './invoice'

type P = { me: User; refreshKey: number; onChanged: () => void }
function useLoad<T>(deps: unknown[], loader: () => Promise<T>) {
  const [data, setData] = useState<T | null>(null)
  const [err, setErr] = useState('')
  useEffect(() => {
    let live = true
    loader().then(d => { if (live) { setData(d); setErr('') } }).catch(e => { if (live) setErr(e.message) })
    return () => { live = false }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps)
  return { data, err, setData }
}

/* ---------------- Invoice ---------------- */
export function InvoiceView({ me, refreshKey, onChanged }: P) {
  const { openInvoice } = useInvoiceActions(me, onChanged)
  const [q, setQ] = useState(''); const [periode, setPeriode] = useState('')
  const [status, setStatus] = useState(''); const [cleaner, setCleaner] = useState('')
  const { data: rows, err } = useLoad<Invoice[]>([refreshKey],
    () => cached('invoices', async () => (await api('list')).invoices))
  if (err) return <ErrBox msg={err} onRetry={onChanged} />
  if (!rows) return <Loading />
  const cleaners = [...new Set(rows.map(x => x.cleaner_nama || x.cleaner).filter(Boolean) as string[])].sort()
  const statuses = [...new Set(rows.map(x => x.status_bayar).filter(Boolean))].sort()
  let list = rows.filter(x => {
    const hay = (x.nomor + ' ' + x.client_nama + ' ' + x.client_wa + ' ' + (x.cleaner_nama || x.cleaner)).toLowerCase()
    return (!q || hay.includes(q.toLowerCase())) && (!status || x.status_bayar === status)
      && (!cleaner || (x.cleaner_nama || x.cleaner) === cleaner)
  })
  if (periode) { const [a, b] = periodeRange(periode); list = list.filter(x => inRange(x, a, b)) }
  const total = list.reduce((a, x) => a + Number(x.total || 0), 0)
  return <section className="card">
    <div className="card-head"><h2>{t('Daftar invoice')}</h2></div>
    <div className="filters">
      <SearchBox value={q} onChange={setQ} placeholder="Cari nomor, customer, WA, cleaner…" ariaLabel="Cari invoice" />
      <ComboSelect value={periode} onChange={setPeriode} ariaLabel="Filter periode"
        options={[{ value: '', label: 'Semua periode' }, ...PERIODE.map(([k, l]) => ({ value: k, label: l }))]} />
      <ComboSelect value={status} onChange={setStatus} ariaLabel="Filter status"
        options={[{ value: '', label: 'Semua status' }, ...statuses.map(x => ({ value: x, label: x }))]} />
      <ComboSelect value={cleaner} onChange={setCleaner} ariaLabel="Filter cleaner"
        options={[{ value: '', label: 'Semua cleaner' }, ...cleaners.map(x => ({ value: x, label: x }))]} />
    </div>
    <p className="muted">{list.length} invoice · {t('total')} <b>{rp(total)}</b></p>
    <InvoiceTable rows={list} onOpen={id => openInvoice(id)} />
  </section>
}

/* ---------------- Customer ---------------- */
export function CustomerView({ me, refreshKey, onChanged }: P) {
  const modal = useModal(); const toast = useToast()
  const { openInvoice } = useInvoiceActions(me, onChanged)
  const [q, setQ] = useState(''); const [sortMode, setSortMode] = useState('terakhir')
  const [sort, setSort] = useState({ key: 'terakhir_order', dir: -1 })
  const { data: rows, err } = useLoad<Customer[]>([refreshKey, sortMode], async () =>
    sortMode === 'terakhir'
      ? cached('customers', async () => (await api('customers')).customers)
      : (await api('customers&sort=' + sortMode)).customers)
  const onSort = (k: string) => setSort(s => s.key === k ? { key: k, dir: -s.dir } : { key: k, dir: -1 })

  const formCustomer = (c?: Customer) => modal.open(<CustomerForm c={c} onDone={() => {
    invCache('customers', 'invoices'); modal.close(); onChanged(); toast(c ? 'Customer diperbarui.' : 'Customer tersimpan.')
  }} />)
  const hardDelete = (id: number, nama: string, n: number) => modal.open(<Confirm
    title="Hapus customer ini?"
    body={<><b>{tc(nama)}</b> {t('dan')} <b>{n} invoice</b> {t('terkait akan dihapus permanen dari customer, riwayat, dashboard, dan rekap. Tidak bisa dibatalkan. Pakai ini buat hapus data demo saja.')}</>}
    confirmLabel="Ya, Hapus Permanen"
    onConfirm={async () => {
      await post('delete_customer', { id }); invCache('customers', 'invoices', 'rekap', 'chart')
      modal.closeAll(); onChanged(); toast('Customer dan invoice terkait terhapus permanen.')
    }} />)
  const openCustomer = (id: number) => modal.open(
    <CustomerDetail id={id} me={me} onDelete={hardDelete} onInvoice={iid => openInvoice(iid, true)} />,
    { wide: true, stack: modal.depth > 0 })

  if (err) return <ErrBox msg={err} onRetry={onChanged} />
  if (!rows) return <Loading />
  const digits = q.replace(/\D/g, '')
  const list = rows.filter(r => {
    if (!q.trim()) return true
    const hay = [r.nama, r.alamat, r.wa, r.terakhir_order, r.terakhir_order ? tgl(r.terakhir_order) : '', r.total_belanja, rp(r.total_belanja), r.jumlah_order].join(' ').toLowerCase()
    return hay.includes(q.trim().toLowerCase()) || (digits.length > 0 && hay.replace(/[^0-9]/g, '').includes(digits))
      || (digits.length >= 3 && String(r.wa).replace(/\D/g, '').includes(digits.replace(/^0/, '62')))
  }).slice().sort((a, b) => {
    const k = sort.key as keyof Customer
    const va = k === 'terakhir_order' ? (Date.parse(String(a[k] || '').replace(' ', 'T')) || 0) : Number(a[k] || 0)
    const vb = k === 'terakhir_order' ? (Date.parse(String(b[k] || '').replace(' ', 'T')) || 0) : Number(b[k] || 0)
    return (va - vb) * sort.dir
  })
  return <section className="card">
    <div className="card-head"><h2>{t('Daftar customer')}</h2>
      <button type="button" className="btn sm" onClick={() => formCustomer()}><Icon name="plus" size={18} />{t('Tambah Customer')}</button></div>
    <p className="hint">{rows.length} {t('customer pernah diinput. Klik baris buat lihat riwayat invoice customer itu.')}</p>
    <div className="filters cust-filters">
      <SearchBox value={q} onChange={setQ} placeholder="Cari nama, nomor, alamat, tanggal, total belanja…" ariaLabel="Cari customer" />
      <ComboSelect value={sortMode} onChange={setSortMode} ariaLabel="Urutan customer" options={[
        { value: 'terakhir', label: 'Order terakhir' },
        { value: 'bayar_desc', label: 'Pembayaran terbesar' },
        { value: 'bayar_asc', label: 'Pembayaran terkecil' },
      ]} />
    </div>
    {!list.length ? <Empty>{t('Customer tidak ketemu.')}</Empty> : <>
      <p className="muted">{list.length} customer</p>
      <div className="tblwrap"><table>
        <thead><tr><th className="nowrap">Customer</th><th>{t('Alamat')}</th>
          <SortHead k="jumlah_order" label="Order" cur={sort} onSort={onSort} num />
          <SortHead k="terakhir_order" label="Order terakhir" cur={sort} onSort={onSort} />
          <SortHead k="total_belanja" label="Total belanja" cur={sort} onSort={onSort} num />
          {me.role === 'admin' && <th>{t('Aksi')}</th>}</tr></thead>
        <tbody>{list.map(r => (
          <tr key={r.id} className="clickable" tabIndex={0} onClick={() => openCustomer(r.id)}
            onKeyDown={e => { if (e.key === 'Enter') openCustomer(r.id) }}>
            <td className="nowrap"><span className="cust-name">{tc(r.nama)}</span><br /><WaBadge raw={r.wa} /></td>
            <td className="addr" title={tc(r.alamat || '-')}><span>{tc(r.alamat || '-')}</span></td>
            <td className="num">{r.jumlah_order}x</td>
            <td className="nowrap">{r.terakhir_order ? tgl(r.terakhir_order) : '-'}</td>
            <td className="num"><b>{rp(r.total_belanja)}</b></td>
            {me.role === 'admin' && <td className="action-cell"><Burger items={[
              { label: 'Edit', icon: 'pencil', onClick: () => formCustomer(r) },
              { label: 'Delete', icon: 'trash', onClick: () => hardDelete(r.id, r.nama, r.jumlah_order) },
            ]} /></td>}
          </tr>))}
        </tbody></table></div>
    </>}
  </section>
}

function CustomerForm({ c, onDone }: { c?: Customer; onDone: () => void }) {
  const modal = useModal(); const toast = useToast()
  const [nama, setNama] = useState(c?.nama || ''); const [wa, setWa] = useState(c?.wa || ''); const [alamat, setAlamat] = useState(c?.alamat || '')
  const submit = async (e: FormEvent) => {
    e.preventDefault()
    try { await post(c ? 'update_customer' : 'create_customer', { id: c?.id, nama, wa, alamat }); onDone() }
    catch (err) { toast((err as Error).message, true) }
  }
  return <>
    <h2>{c ? t('Edit Customer') : t('Tambah Customer')}</h2>
    <form onSubmit={submit}><div className="formgrid">
      <div className="field"><label>{t('Nama customer')}</label>
        <input required autoComplete="name" value={nama} onChange={e => setNama(e.target.value)} /></div>
      <div className="field"><label>{t('Nomor WhatsApp')}</label>
        <input required inputMode="tel" autoComplete="tel" placeholder="08…" value={wa} onChange={e => setWa(e.target.value)} /></div>
      <div className="field" style={{ gridColumn: '1/-1' }}><label>{t('Alamat')}</label>
        <textarea rows={2} value={alamat} onChange={e => setAlamat(e.target.value)} /></div>
    </div>
      <div className="modal-actions">
        <button type="button" className="btn ghost" onClick={modal.close}>{t('Batal')}</button>
        <button className="btn" type="submit"><Icon name={c ? 'pencil' : 'plus'} size={18} />{c ? t('Simpan') : t('Tambah Customer')}</button>
      </div></form>
  </>
}

function CustomerDetail({ id, me, onDelete, onInvoice }: {
  id: number; me: User; onDelete: (id: number, nama: string, n: number) => void; onInvoice: (id: number) => void
}) {
  const modal = useModal()
  const { data, err } = useLoad([id], () => api('customer_detail&id=' + id))
  if (err) return <div className="err" role="alert">{err}</div>
  if (!data) return <Loading />
  const c = data.customer as Customer, rows = (data.invoices || []) as Invoice[]
  return <>
    <h2>{tc(c.nama)}</h2>
    <p className="muted"><WaBadge raw={c.wa} />{c.alamat ? ' · ' + tc(c.alamat) : ''}</p>
    <div className="modal-scroll">
      <dl className="kv">
        <dt>{t('Jumlah order')}</dt><dd>{c.jumlah_order}x</dd>
        <dt>{t('Order terakhir')}</dt><dd>{c.terakhir_order ? tgl(c.terakhir_order) : '-'}</dd>
        <dt>{t('Total belanja')}</dt><dd>{rp(c.total_belanja)}</dd>
      </dl>
      <h3>{t('Riwayat invoice')}</h3>
      {rows.length ? <InvoiceTable rows={rows} onOpen={onInvoice} /> : <Empty>{t('Belum ada invoice customer ini.')}</Empty>}
    </div>
    <div className="modal-actions">
      {me.role === 'admin' && <button type="button" className="btn danger" onClick={() => onDelete(c.id, c.nama, c.jumlah_order)}>
        <Icon name="trash" size={18} />{t('Delete Customer')}</button>}
      <button type="button" className="btn ghost" onClick={modal.close}>{t('Tutup')}</button>
    </div>
  </>
}

export function Confirm({ title, body, confirmLabel, onConfirm }: {
  title: string; body: React.ReactNode; confirmLabel: string; onConfirm: () => Promise<void>
}) {
  const modal = useModal(); const toast = useToast()
  const [busy, setBusy] = useState(false)
  return <>
    <h2>{t(title)}</h2><p>{body}</p>
    <div className="modal-actions">
      <button type="button" className="btn ghost" onClick={modal.close}>{t('Batal')}</button>
      <button type="button" className="btn danger" disabled={busy} onClick={async () => {
        setBusy(true)
        try { await onConfirm() } catch (e) { toast((e as Error).message, true); setBusy(false) }
      }}><Icon name="trash" size={18} />{busy ? t('Menghapus…') : t(confirmLabel)}</button>
    </div>
  </>
}

/* ---------------- Cleaner ---------------- */
export function CleanerView({ me, refreshKey, onChanged }: P) {
  const { openList } = useInvoiceActions(me, onChanged)
  const [q, setQ] = useState(''); const [sortMode, setSortMode] = useState('order_desc')
  const { data: rows, err } = useLoad<Invoice[]>([refreshKey],
    () => cached('invoices', async () => (await api('list')).invoices))
  if (err) return <ErrBox msg={err} onRetry={onChanged} />
  if (!rows) return <Loading />
  const agg = cleanerAgg(rows)
  const list = agg.filter(c => !q.trim() || c.nama.toLowerCase().includes(q.trim().toLowerCase())).slice().sort((a, b) => {
    if (sortMode === 'nama_asc') return a.nama.localeCompare(b.nama)
    if (sortMode === 'nama_desc') return b.nama.localeCompare(a.nama)
    if (sortMode === 'income_desc') return b.total - a.total
    if (sortMode === 'belum_desc') return b.belum - a.belum
    return b.n - a.n
  })
  const maxN = Math.max(...agg.map(c => c.n), 1)
  const open = (nama: string) => openList(t('Invoice') + ' ' + tc(nama), t('Semua invoice'),
    rows.filter(x => (x.cleaner_nama || x.cleaner) === nama))
  return <section className="card">
    <div className="card-head"><h2>{t('Daftar cleaner')}</h2></div>
    <p className="hint">{agg.length} cleaner · {t('dari')} {rows.length} {t('invoice terakhir. Klik cleaner buat daftar invoicenya, buat seimbangkan load kerja.')}</p>
    <div className="filters" style={{ gridTemplateColumns: '2fr 1fr' }}>
      <SearchBox value={q} onChange={setQ} placeholder="Cari cleaner…" ariaLabel="Cari cleaner" />
      <ComboSelect value={sortMode} onChange={setSortMode} ariaLabel="Urutan cleaner" options={[
        { value: 'order_desc', label: 'Order terbanyak' },
        { value: 'income_desc', label: 'Income terbesar' },
        { value: 'belum_desc', label: 'Belum lunas terbanyak' },
        { value: 'nama_asc', label: 'Nama A-Z' },
        { value: 'nama_desc', label: 'Nama Z-A' },
      ]} />
    </div>
    {!list.length ? <Empty>{t('Cleaner tidak ketemu.')}</Empty> : <>
      <p className="muted">{list.length} cleaner</p>
      <div className="tblwrap"><table>
        <thead><tr><th>Cleaner</th><th className="num">{t('Order')}</th><th>Load</th><th className="num">{t('Belum lunas')}</th><th className="num">Income</th></tr></thead>
        <tbody>{list.map(c => (
          <tr key={c.nama} className="clickable" tabIndex={0} onClick={() => open(c.nama)}
            onKeyDown={e => { if (e.key === 'Enter') open(c.nama) }}>
            <td className="nowrap"><b>{tc(c.nama)}</b></td><td className="num">{c.n} invoice</td>
            <td style={{ minWidth: 140 }}><span className="track" style={{ display: 'block', height: 12, background: 'var(--surface2)', borderRadius: 99, overflow: 'hidden' }}>
              <span className="fill" style={{ display: 'block', height: '100%', width: Math.max(3, Math.round(c.n * 100 / maxN)) + '%', background: 'var(--blue)', borderRadius: 99 }} /></span></td>
            <td className="num">{c.belum}</td><td className="num"><b>{rp(c.total)}</b></td>
          </tr>))}
        </tbody></table></div>
    </>}
  </section>
}

/* ---------------- Pricelist ---------------- */
export function PricelistView({ me, refreshKey, onChanged }: P) {
  const modal = useModal(); const toast = useToast()
  const [tab, setTab] = useState<'item' | 'kategori'>('item')
  const [q, setQ] = useState(''); const [kat, setKat] = useState('')
  const [sort, setSort] = useState({ key: 'kategori', dir: 1 })
  const [katQ, setKatQ] = useState(''); const [katFilter, setKatFilter] = useState('')
  const [katSort, setKatSort] = useState({ key: 'nama', dir: 1 })
  const { data, err } = useLoad<[Service[], Category[]]>([refreshKey], async () => Promise.all([
    cached('services', async () => (await api('services_all')).services),
    cached('categories', async () => (await api('categories&all=1')).categories),
  ]))
  if (err) return <ErrBox msg={err} onRetry={onChanged} />
  if (!data) return <Loading />
  const [rows, cats] = data
  const done = (msg: string) => { invCache('services', 'categories'); modal.close(); onChanged(); toast(msg) }
  const toggleService = async (id: number, aktif: boolean) => {
    try {
      await post('update_service', { id, aktif: aktif ? 1 : 0 }); invCache('services', 'categories'); onChanged()
      toast(aktif ? 'Layanan diaktifkan.' : 'Layanan dinonaktifkan, hilang dari daftar cleaner.')
    } catch (e) { toast((e as Error).message, true); onChanged() }
  }
  const toggleCategory = async (id: number, aktif: number) => {
    try {
      await post('update_category', { id, aktif }); invCache('categories', 'services'); onChanged()
      toast(aktif ? 'Kategori diaktifkan.' : 'Kategori dinonaktifkan, hilang dari filter Buat.')
    } catch (e) { toast((e as Error).message, true) }
  }
  const formService = (r?: Service) => modal.open(<ServiceForm r={r} cats={cats} rows={rows} onDone={() => done('Pricelist tersimpan.')} />)
  const formCategory = (c?: Category) => modal.open(<CategoryForm c={c} onDone={() => done('Kategori tersimpan.')} />)
  const deleteCategory = (c: Category) => modal.open(c.jumlah_layanan ? <>
    <h2>{t('Hapus kategori ini?')}</h2>
    <p>{t('Kategori')} <b>{tc(c.nama)}</b> {t('masih dipakai')} <b>{c.jumlah_layanan} {t('layanan')}</b>, {t('jadi belum bisa dihapus. Pindahkan atau hapus layanannya dulu.')}</p>
    <div className="modal-actions"><button type="button" className="btn ghost" onClick={modal.close}>{t('Batal')}</button></div>
  </> : <Confirm title="Hapus kategori ini?"
    body={<>{t('Kategori')} <b>{tc(c.nama)}</b> {t('akan dihapus permanen. Kategori kosong saja yang bisa dihapus.')}</>}
    confirmLabel="Ya, Hapus Kategori"
    onConfirm={async () => { await post('delete_category', { id: c.id }); done('Kategori terhapus.') }} />)

  const katOpts = [...new Set([...cats.map(c => c.nama), ...rows.map(r => r.kategori)])].sort()
  const svcList = rows.filter(r => (!kat || r.kategori === kat)
    && (!q || (r.kategori + ' ' + r.nama + ' ' + r.treatment).toLowerCase().includes(q.toLowerCase())))
    .slice().sort((a, b) => {
      const k = sort.key as keyof Service
      const va = k === 'harga' || k === 'aktif' ? Number(a[k] || 0) : String(a[k] || '').toLowerCase()
      const vb = k === 'harga' || k === 'aktif' ? Number(b[k] || 0) : String(b[k] || '').toLowerCase()
      return (va < vb ? -1 : va > vb ? 1 : 0) * sort.dir
    })
  const katList = cats.filter(c => (!katQ.trim() || c.nama.toLowerCase().includes(katQ.trim().toLowerCase()))
    && (katFilter === '' || String(Number(c.aktif)) === katFilter))
    .slice().sort((a, b) => {
      const k = katSort.key as keyof Category
      const va = k === 'nama' ? a.nama.toLowerCase() : Number(a[k] || 0)
      const vb = k === 'nama' ? b.nama.toLowerCase() : Number(b[k] || 0)
      return (va < vb ? -1 : va > vb ? 1 : 0) * katSort.dir
    })
  const canDelete = me.role === 'admin' && !!me.permissions?.hapus_kategori
  const onSvcSort = (k: string) => setSort(s => s.key === k ? { key: k, dir: -s.dir } : { key: k, dir: 1 })
  const onKatSort = (k: string) => setKatSort(s => s.key === k ? { key: k, dir: -s.dir } : { key: k, dir: 1 })

  return <section className="card">
    <div className="card-head"><h2>Pricelist</h2></div>
    <p className="hint">{tab === 'kategori'
      ? t('Kategori dan item pricelist dipisah biar jelas. Ini daftar kategorinya saja.')
      : <>{t('Kategori dan item pricelist dipisah biar jelas. Ini daftar item layanannya saja.')}<br />
        *{t('Matras divakum sisi atas + 4 sisi samping. Vakum bolak balik tambah setengah harga normal.')}</>}</p>
    <div className="seg" role="group" aria-label={t('Tab pricelist')} style={{ marginBottom: 16 }}>
      <button type="button" className={tab === 'item' ? 'active' : ''} onClick={() => setTab('item')}>{t('Item Pricelist')}</button>
      <button type="button" className={tab === 'kategori' ? 'active' : ''} onClick={() => setTab('kategori')}>{t('Kategori')}</button>
    </div>

    {tab === 'kategori' ? <>
      <div className="card-head"><h2>{t('Kategori')}</h2>
        <button type="button" className="btn sm" onClick={() => formCategory()}><Icon name="plus" size={18} />{t('Tambah Kategori')}</button></div>
      <p className="hint">{katList.length} {t('kategori')} · {cats.filter(c => Number(c.aktif)).length} {t('aktif. Kategori nonaktif hilang dari filter Buat.')}</p>
      <div className="filters" style={{ gridTemplateColumns: '2fr 1fr 1fr' }}>
        <SearchBox value={katQ} onChange={setKatQ} placeholder="Cari kategori…" ariaLabel="Cari kategori" />
        <ComboSelect value={katFilter} onChange={setKatFilter} ariaLabel="Filter status kategori" options={[
          { value: '', label: 'Semua status kategori' }, { value: '1', label: 'Aktif' }, { value: '0', label: 'Nonaktif' }]} />
        <ComboSelect ariaLabel="Urutan kategori"
          value={katSort.key === 'nama' ? (katSort.dir < 0 ? 'nama_desc' : 'nama_asc') : (katSort.dir < 0 ? 'layanan_desc' : 'layanan_asc')}
          onChange={v => setKatSort(v.startsWith('nama') ? { key: 'nama', dir: v.endsWith('desc') ? -1 : 1 } : { key: 'jumlah_layanan', dir: v.endsWith('desc') ? -1 : 1 })}
          options={[
            { value: 'nama_asc', label: 'Nama A-Z' }, { value: 'nama_desc', label: 'Nama Z-A' },
            { value: 'layanan_desc', label: 'Layanan terbanyak' }, { value: 'layanan_asc', label: 'Layanan tersedikit' }]} />
      </div>
      {!katList.length ? <Empty>{t('Kategori tidak ketemu.')}</Empty> :
        <div className="tblwrap"><table style={{ minWidth: 560 }}>
          <thead><tr>
            <SortHead k="nama" label="Kategori" cur={katSort} onSort={onKatSort} />
            <SortHead k="jumlah_layanan" label="Layanan" cur={katSort} onSort={onKatSort} num />
            <SortHead k="aktif" label="Status" cur={katSort} onSort={onKatSort} /><th /></tr></thead>
          <tbody>{katList.map(c => <tr key={c.id}>
            <td><b>{tc(c.nama)}</b></td><td className="num">{c.jumlah_layanan}</td>
            <td>{Number(c.aktif) ? <span className="badge ok">{t('Aktif')}</span> : <span className="badge off">{t('Nonaktif')}</span>}</td>
            <td className="action-cell"><Burger items={[
              { label: 'Ubah Nama', icon: 'pencil', onClick: () => formCategory(c) },
              { label: Number(c.aktif) ? 'Nonaktifkan' : 'Aktifkan', icon: 'power', onClick: () => toggleCategory(c.id, Number(c.aktif) ? 0 : 1) },
              ...(canDelete ? [{ label: 'Delete', icon: 'trash', onClick: () => deleteCategory(c) }] : []),
            ]} /></td></tr>)}</tbody>
        </table></div>}
    </> : <>
      <div className="card-head"><h2>{t('Item Pricelist')}</h2>
        <button type="button" className="btn sm" onClick={() => formService()}><Icon name="plus" size={18} />{t('Tambah Layanan')}</button></div>
      <p className="hint">{svcList.length} {t('layanan')} · {rows.filter(r => Number(r.aktif)).length} {t('aktif. Perubahan langsung dilihat cleaner.')}</p>
      <div className="filters" style={{ gridTemplateColumns: '2fr 1fr' }}>
        <SearchBox value={q} onChange={setQ} placeholder="Cari nama, kategori, treatment…" ariaLabel="Cari item pricelist" />
        <ComboSelect value={kat} onChange={setKat} ariaLabel="Filter kategori" placeholder="Pilih kategori"
          options={[{ value: '', label: 'Semua kategori' }, ...katOpts.map(k => ({ value: k, label: k }))]} />
      </div>
      {!svcList.length ? <Empty>{t('Item tidak ditemukan.')}</Empty> :
        <div className="tblwrap"><table>
          <thead><tr>
            <SortHead k="kategori" label="Kategori" cur={sort} onSort={onSvcSort} />
            <SortHead k="nama" label="Layanan" cur={sort} onSort={onSvcSort} />
            <SortHead k="treatment" label="Treatment" cur={sort} onSort={onSvcSort} />
            <SortHead k="harga" label="Harga" cur={sort} onSort={onSvcSort} num />
            <SortHead k="aktif" label="Aktif" cur={sort} onSort={onSvcSort} /><th /></tr></thead>
          <tbody>{svcList.map(r => <tr key={r.id}>
            <td><span className="badge">{tc(r.kategori)}</span></td>
            <td><b>{tc(r.nama)}</b></td><td>{tc(r.treatment)}</td>
            <td className="num"><b>{rp(r.harga)}</b></td>
            <td><label className="switch">
              <input type="checkbox" checked={!!Number(r.aktif)} aria-label={t('Aktifkan') + ' ' + tc(r.nama)}
                onChange={e => toggleService(r.id, e.target.checked)} /><i /></label></td>
            <td className="action-cell"><Burger items={[
              { label: 'Edit', icon: 'pencil', onClick: () => formService(r) },
              { label: Number(r.aktif) ? 'Nonaktifkan' : 'Aktifkan', icon: 'power', onClick: () => toggleService(r.id, !Number(r.aktif)) },
            ]} /></td></tr>)}</tbody>
        </table></div>}
    </>}
  </section>
}

function ServiceForm({ r, cats, rows, onDone }: { r?: Service; cats: Category[]; rows: Service[]; onDone: () => void }) {
  const modal = useModal(); const toast = useToast()
  const kats = cats.length ? cats.filter(c => Number(c.aktif)).map(c => c.nama) : [...new Set(rows.map(x => x.kategori))]
  const [kategori, setKategori] = useState(r?.kategori || '')
  const [nama, setNama] = useState(r?.nama || '')
  const [treatment, setTreatment] = useState(r?.treatment || 'Hydrovakum')
  const [harga, setHarga] = useState(r?.harga ? Number(r.harga).toLocaleString('id-ID') : '')
  const submit = async (e: FormEvent) => {
    e.preventDefault()
    const b = { kategori: kategori.trim(), nama: nama.trim(), treatment: treatment.trim(), harga: Number(harga.replace(/\D/g, '')) }
    try { if (r) await post('update_service', { id: r.id, ...b }); else await post('create_service', b); onDone() }
    catch (err) { toast((err as Error).message, true) }
  }
  return <>
    <h2>{r ? t('Ubah') : t('Tambah')} {t('Layanan')}</h2>
    <p className="muted">{t('Harga langsung berlaku buat cleaner.')}</p>
    <form onSubmit={submit}><div className="formgrid">
      <div className="field"><label>{t('Kategori')}</label>
        <ComboSelect value={kategori} onChange={setKategori} ariaLabel="Kategori" placeholder="Pilih kategori"
          options={[{ value: '', label: 'Pilih kategori' }, ...kats.map(k => ({ value: k, label: k }))]} /></div>
      <div className="field"><label>{t('Nama layanan')}</label>
        <input required value={nama} onChange={e => setNama(e.target.value)} /></div>
      <div className="field"><label>Treatment</label>
        <input required value={treatment} onChange={e => setTreatment(e.target.value)} /></div>
      <div className="field"><label>{t('Harga')} (Rp)</label>
        <input type="text" inputMode="numeric" autoComplete="off" required value={harga}
          onChange={e => { const d = e.target.value.replace(/\D/g, ''); setHarga(d ? Number(d).toLocaleString('id-ID') : '') }} /></div>
    </div>
      <div className="modal-actions">
        <button type="button" className="btn ghost" onClick={modal.close}>{t('Batal')}</button>
        <button className="btn" type="submit">{t('Simpan')}</button>
      </div></form>
  </>
}

function CategoryForm({ c, onDone }: { c?: Category; onDone: () => void }) {
  const modal = useModal(); const toast = useToast()
  const [nama, setNama] = useState(c?.nama || '')
  const submit = async (e: FormEvent) => {
    e.preventDefault()
    try {
      if (c) await post('update_category', { id: c.id, nama: nama.trim() })
      else await post('create_category', { nama: nama.trim() })
      onDone()
    } catch (err) { toast((err as Error).message, true) }
  }
  return <>
    <h2>{c ? t('Ubah Nama') : t('Tambah')} {t('Kategori')}</h2>
    <p className="muted">{t('Kategori baru langsung muncul di filter menu Buat dan pilihan tambah layanan.')}</p>
    <form onSubmit={submit}>
      <div className="field"><label>{t('Nama kategori')}</label>
        <input required value={nama} onChange={e => setNama(e.target.value)} /></div>
      <div className="modal-actions">
        <button type="button" className="btn ghost" onClick={modal.close}>{t('Batal')}</button>
        <button className="btn" type="submit">{t('Simpan')}</button>
      </div></form>
  </>
}

/* ---------------- Akun + UACL ---------------- */
type Perms = { menus: string[]; permissions: Record<string, Record<string, boolean>> }
export function AkunView({ me, refreshKey, onChanged }: P) {
  const modal = useModal(); const toast = useToast()
  const [tab, setTab] = useState<'list' | 'access'>('list')
  const [q, setQ] = useState(''); const [sortMode, setSortMode] = useState('nama_asc')
  const { data, err, setData } = useLoad<[Account[], Perms]>([refreshKey], async () => Promise.all([
    cached('users', async () => (await api('users')).users),
    cached('perms', () => api('permissions')),
  ]))
  if (err) return <ErrBox msg={err} onRetry={onChanged} />
  if (!data) return <Loading />
  const [users, p] = data
  const reload = () => { invCache('users'); onChanged() }
  const ubahRole = async (u: Account) => {
    const role = u.role === 'admin' ? 'cleaner' : 'admin'
    try { await post('update_user', { id: u.id, role }); reload(); toast('Role diubah jadi ' + role + '.') }
    catch (e) { toast((e as Error).message, true) }
  }
  const toggleUser = async (u: Account) => {
    const aktif = Number(u.aktif) ? 0 : 1
    try { await post('update_user', { id: u.id, aktif }); reload(); toast(aktif ? 'Akun diaktifkan.' : 'Akun dinonaktifkan.') }
    catch (e) { toast((e as Error).message, true) }
  }
  const resetPin = (u: Account) => modal.open(<ResetPinForm u={u} onDone={() => { modal.close(); toast('Password direset.') }} />)
  const hardDelete = (u: Account) => modal.open(<Confirm title="Hard delete akun ini?"
    body={<>{t('Akun')} <b>{tc(u.nama)}</b> {t('dihapus permanen dan tidak bisa login lagi. Invoice yang pernah dibuat tetap ada di riwayat/rekap dengan nama cleaner-nya. Tidak bisa dibatalkan.')}</>}
    confirmLabel="Ya, Hapus Permanen"
    onConfirm={async () => { await post('delete_user', { id: u.id }); modal.close(); reload(); toast('Akun terhapus permanen.') }} />)
  const setPerm = async (role: string, menu: string, allowed: boolean) => {
    try {
      const d = await post('update_permissions', { role, menu, allowed })
      const next: [Account[], Perms] = [users, { ...p, permissions: d.permissions }]
      setData(next); setCache('perms', next[1])
      toast(`Hak ${PERM_LABEL[menu] || menu} ${role} ${allowed ? 'dinyalakan' : 'dimatikan'}.`)
    } catch (e) { toast((e as Error).message, true); invCache('perms'); onChanged() }
  }
  const list = users.filter(u => !q.trim() || (u.nama + ' ' + u.username + ' ' + u.role).toLowerCase().includes(q.trim().toLowerCase()))
    .slice().sort((a, b) => {
      if (sortMode === 'nama_desc') return b.nama.localeCompare(a.nama)
      if (sortMode === 'role_asc') return a.role.localeCompare(b.role) || a.nama.localeCompare(b.nama)
      if (sortMode === 'aktif_desc') return Number(b.aktif) - Number(a.aktif) || a.nama.localeCompare(b.nama)
      return a.nama.localeCompare(b.nama)
    })
  return <section className="card">
    <div className="tabs" role="tablist" aria-label={t('Tab akun')}>
      <button type="button" role="tab" aria-selected={tab === 'list'} className={tab === 'list' ? 'active' : ''} onClick={() => setTab('list')}>{t('Daftar Akun')}</button>
      <button type="button" role="tab" aria-selected={tab === 'access'} className={tab === 'access' ? 'active' : ''} onClick={() => setTab('access')}>{t('Hak Akses')}</button>
    </div>
    {tab === 'access' ? <>
      <h2>{t('Hak akses per group')}</h2>
      <p className="hint">{t('Menu yang dimatikan hilang dari aplikasi dan dashboard group itu. Berlaku langsung di server.')}</p>
      <div className="tblwrap"><table style={{ minWidth: 480 }}>
        <thead><tr><th>Menu</th><th>Admin</th><th>Cleaner</th></tr></thead>
        <tbody>{p.menus.map(m => <tr key={m}>
          <td><b>{t(PERM_LABEL[m] || m)}</b></td>
          {['admin', 'cleaner'].map(role => {
            const locked = role === 'admin' && m === 'akun'
            return <td key={role}><label className="switch">
              <input type="checkbox" checked={!!p.permissions[role]?.[m]} disabled={locked}
                aria-label={t('Hak') + ' ' + t(PERM_LABEL[m] || m) + ' ' + t('untuk') + ' ' + role}
                onChange={e => setPerm(role, m, e.target.checked)} /><i /></label>
              {locked && <span className="muted"> {t('selalu aktif')}</span>}</td>
          })}
        </tr>)}</tbody>
      </table></div>
    </> : <>
      <div className="card-head"><h2>{t('Daftar akun')}</h2>
        <button type="button" className="btn sm" onClick={() => modal.open(<UserForm onDone={() => { modal.close(); reload(); toast('Akun dibuat.') }} />)}>
          <Icon name="plus" size={18} />{t('Tambah Akun')}</button></div>
      <p className="hint">{t('Admin lihat semua data. Cleaner cuma invoice dan rekap punya sendiri.')}</p>
      <div className="filters" style={{ gridTemplateColumns: '2fr 1fr' }}>
        <SearchBox value={q} onChange={setQ} placeholder="Cari nama, user, role…" ariaLabel="Cari akun" />
        <ComboSelect value={sortMode} onChange={setSortMode} ariaLabel="Urutan akun" options={[
          { value: 'nama_asc', label: 'Nama A-Z' }, { value: 'nama_desc', label: 'Nama Z-A' },
          { value: 'role_asc', label: 'Role A-Z' }, { value: 'aktif_desc', label: 'Status aktif dulu' }]} />
      </div>
      {!list.length ? <Empty>{t('Akun tidak ketemu.')}</Empty> : <>
        <p className="muted">{list.length} {t('akun')}</p>
        <div className="tblwrap"><table>
          <thead><tr><th>{t('Nama')}</th><th>User</th><th>Role</th><th>{t('Status')}</th><th>{t('Aksi')}</th></tr></thead>
          <tbody>{list.map(u => <tr key={u.id}>
            <td><b>{tc(u.nama)}</b>{u.id === me.id && <> <span className="badge">{t('Kamu')}</span></>}</td>
            <td className="no-cap">{u.username}</td>
            <td><span className={'badge' + (u.role === 'admin' ? ' ok' : '')}>{tc(u.role)}</span></td>
            <td>{Number(u.aktif) ? <span className="badge ok">{t('Aktif')}</span> : <span className="badge off">{t('Nonaktif')}</span>}</td>
            <td className="action-cell"><Burger items={[
              { label: 'Jadikan ' + (u.role === 'admin' ? 'Cleaner' : 'Admin'), icon: u.role === 'admin' ? 'broom' : 'admin', onClick: () => ubahRole(u) },
              { label: Number(u.aktif) ? 'Nonaktifkan' : 'Aktifkan', icon: 'power', onClick: () => toggleUser(u) },
              { label: 'Reset Password', icon: 'key', onClick: () => resetPin(u) },
              ...(me.role === 'admin' && u.id !== me.id ? [{ label: 'Delete', icon: 'trash', onClick: () => hardDelete(u) }] : []),
            ]} /></td></tr>)}</tbody>
        </table></div>
      </>}
    </>}
  </section>
}

function UserForm({ onDone }: { onDone: () => void }) {
  const modal = useModal(); const toast = useToast()
  const [nama, setNama] = useState(''); const [user, setUser] = useState('')
  const [pin, setPin] = useState(''); const [role, setRole] = useState('cleaner')
  const submit = async (e: FormEvent) => {
    e.preventDefault()
    try { await post('create_user', { nama: nama.trim(), user: user.trim(), pin, role }); onDone() }
    catch (err) { toast((err as Error).message, true) }
  }
  return <>
    <h2>{t('Tambah Akun')}</h2><p className="muted">{t('Cleaner login pakai email dan password ini di aplikasi.')}</p>
    <form onSubmit={submit}><div className="formgrid">
      <div className="field"><label>{t('Nama')}</label><input required value={nama} onChange={e => setNama(e.target.value)} /></div>
      <div className="field"><label>User</label>
        <input className="no-cap" placeholder="username atau email" required value={user} onChange={e => setUser(e.target.value)} /></div>
      <div className="field"><label>Password</label>
        <input className="no-cap" type="password" autoComplete="new-password" minLength={4} required value={pin} onChange={e => setPin(e.target.value)} /></div>
      <div className="field"><label>Role</label>
        <ComboSelect value={role} onChange={setRole} ariaLabel="Role" options={[
          { value: 'cleaner', label: 'Cleaner' }, { value: 'admin', label: 'Admin' }]} /></div>
    </div>
      <div className="modal-actions">
        <button type="button" className="btn ghost" onClick={modal.close}>{t('Batal')}</button>
        <button className="btn" type="submit">{t('Buat Akun')}</button>
      </div></form>
  </>
}

function ResetPinForm({ u, onDone }: { u: Account; onDone: () => void }) {
  const modal = useModal(); const toast = useToast()
  const [pin, setPin] = useState('')
  const submit = async (e: FormEvent) => {
    e.preventDefault()
    try { await post('update_user', { id: u.id, pin }); onDone() }
    catch (err) { toast((err as Error).message, true) }
  }
  return <>
    <h2>{t('Reset Password')} {tc(u.nama)}</h2><p className="muted">{t('Password lama langsung tidak berlaku.')}</p>
    <form onSubmit={submit}>
      <div className="field"><label>{t('Password baru')}</label>
        <input inputMode="numeric" minLength={4} required value={pin} onChange={e => setPin(e.target.value)} /></div>
      <div className="modal-actions">
        <button type="button" className="btn ghost" onClick={modal.close}>{t('Batal')}</button>
        <button className="btn" type="submit">{t('Reset Password')}</button>
      </div></form>
  </>
}

/* ---------------- Log ---------------- */
type LogRow = { id: number; user_nama?: string; user_role?: string; action: string; detail?: string; ip?: string; browser?: string; device?: string; location?: string; user_agent?: string; created_at: string }
export function LogView({ refreshKey, onChanged }: P) {
  const [tab, setTab] = useState<'dashboard' | 'app'>('dashboard')
  const [q, setQ] = useState('')
  const { data: rows, err } = useLoad<LogRow[]>([refreshKey, tab],
    async () => (await api('logs&source=' + tab)).logs || [])
  const list = useMemo(() => (rows || []).filter(r => !q.trim()
    || (r.user_nama + ' ' + r.user_role + ' ' + r.action + ' ' + r.detail + ' ' + (r.ip || '') + ' ' + (r.browser || '') + ' ' + (r.device || '') + ' ' + (r.location || ''))
      .toLowerCase().includes(q.trim().toLowerCase())), [rows, q])
  return <section className="card">
    <div className="tabs log-tabs" role="tablist" aria-label={t('Tab log')}>
      <button type="button" role="tab" aria-selected={tab === 'dashboard'} className={tab === 'dashboard' ? 'active' : ''} onClick={() => setTab('dashboard')}>{t('Log Dashboard')}</button>
      <button type="button" role="tab" aria-selected={tab === 'app'} className={tab === 'app' ? 'active' : ''} onClick={() => setTab('app')}>{t('Log Aplikasi')}</button>
    </div>
    <div className="filters" style={{ gridTemplateColumns: '1fr' }}>
      <SearchBox value={q} onChange={setQ} placeholder="Cari log…" ariaLabel="Cari log" />
    </div>
    {err ? <div className="err" role="alert">{err} <button type="button" className="btn sm ghost" onClick={onChanged}>{t('Coba lagi')}</button></div>
      : !rows ? <Loading />
        : !list.length ? <Empty>{t('Belum ada log.')}</Empty> : <>
          <p className="muted">{list.length} log</p>
          <div className="tblwrap"><table style={{ minWidth: 980 }}>
            <thead><tr><th>{t('Waktu')}</th><th>User</th><th>{t('Aktivitas')}</th><th>{t('Detail')}</th><th>{t('Lokasi')}</th><th>IP</th><th>Browser</th><th>Device</th></tr></thead>
            <tbody>{list.map(r => <tr key={r.id}>
              <td className="nowrap">{tgl(r.created_at)}</td>
              <td><b>{tc(r.user_nama || '-')}</b><br /><span className="muted">{tc(r.user_role || '')}</span></td>
              <td className="no-cap">{r.action}</td><td>{tc(r.detail || '')}</td>
              <td>{r.location
                ? <a href={'https://www.google.com/maps/search/?api=1&query=' + encodeURIComponent(r.location)}
                    target="_blank" rel="noopener" title={t('Lihat di Google Maps')}>{tc(r.location)} ↗</a>
                : '-'}</td>
              <td className="no-cap">{r.ip || '-'}</td><td>{tc(r.browser || '-')}</td>
              <td title={r.user_agent || ''}>{tc(r.device || '-')}</td>
            </tr>)}</tbody>
          </table></div>
        </>}
  </section>
}

/* ---------------- Notifikasi push cleaner ---------------- */
type PushData = {
  key_ready?: boolean
  targets: { id: number; nama: string; role: string; token_count?: number }[]
  history?: { id?: number; created_at: string; target_label?: string; title?: string; body?: string; status?: string; sent_count?: number; fail_count?: number }[]
}
export function NotifikasiView({ refreshKey, onChanged }: P) {
  const toast = useToast(); const modal = useModal()
  const [target, setTarget] = useState('0'); const [title, setTitle] = useState(''); const [body, setBody] = useState('')
  const [busy, setBusy] = useState(false)
  const { data, err } = useLoad<PushData>([refreshKey], () => api('push_targets'))
  if (err) return <ErrBox msg={err} onRetry={onChanged} />
  if (!data) return <Loading />
  const cleaners = (data.targets || []).filter(u => u.role === 'cleaner')
  const totalHp = cleaners.reduce((a, u) => a + Number(u.token_count || 0), 0)
  const submit = async (e: FormEvent) => {
    e.preventDefault(); setBusy(true)
    try {
      const r = await post('send_push', { target_user_id: Number(target), title: title.trim(), body: body.trim() })
      toast(`Notifikasi terkirim ke ${r.sent} HP.`); setTitle(''); setBody(''); onChanged()
    } catch (err2) { toast((err2 as Error).message, true) }
    setBusy(false)
  }
  return <div className="notif-grid">
    <section className="card notif-send"><h2>{t('Kirim Notifikasi')}</h2>
      {!data.key_ready && <div className="err" role="alert">{t('Service account Firebase belum dipasang di server, notifikasi belum bisa terkirim.')}</div>}
      <p className="hint">{totalHp} {t('HP terdaftar dari')} {cleaners.length} cleaner.</p>
      <form onSubmit={submit}>
        <div className="field"><label>{t('Tujuan')}</label>
          <ComboSelect value={target} onChange={setTarget} ariaLabel="Tujuan notifikasi" options={[
            { value: '0', label: `Semua cleaner (${totalHp} HP)` },
            ...cleaners.map(u => ({ value: String(u.id), label: `${u.nama} (${Number(u.token_count || 0)} HP)` })),
          ]} /></div>
        <div className="field"><label>{t('Judul notifikasi')}</label>
          <input maxLength={120} required placeholder={t('mis. Ada order baru')} value={title} onChange={e => setTitle(e.target.value)} /></div>
        <div className="field"><label>{t('Isi notifikasi')}</label>
          <textarea maxLength={500} rows={3} required placeholder={t('Tulis pesan buat cleaner…')} value={body} onChange={e => setBody(e.target.value)} /></div>
        <div className="modal-actions" style={{ justifyContent: 'flex-start' }}>
          <button className="btn" type="submit" disabled={busy}><Icon name="notifikasi" size={18} />{busy ? t('Mengirim…') : t('Kirim Notifikasi')}</button>
        </div>
      </form></section>
    <section className="card notif-history"><h2>{t('Riwayat notifikasi')}</h2>
      {!(data.history || []).length ? <Empty>{t('Belum ada notifikasi terkirim.')}</Empty> :
        <div className="tblwrap"><table>
          <thead><tr><th>{t('Waktu')}</th><th>{t('Tujuan')}</th><th>{t('Judul')}</th><th>{t('Status')}</th><th>{t('Aksi')}</th></tr></thead>
          <tbody>{(data.history || []).map((h, i) => <tr key={i}>
            <td className="nowrap">{tgl(h.created_at)}</td><td>{tc(h.target_label || '-')}</td>
            <td><b>{tc(h.title || '')}</b><br /><span className="muted">{tc(h.body || '')}</span></td>
            <td>{tc(h.status || '')} ({Number(h.sent_count || 0)} {t('terkirim')}, {Number(h.fail_count || 0)} {t('gagal')})</td>
            <td><button type="button" className="burger-btn" aria-label={t('Hapus riwayat')} title={t('Hapus riwayat')}
              onClick={() => modal.open(<Confirm title="Hapus riwayat ini?"
                body={<>{tc(h.title || '')} · {tgl(h.created_at)}</>}
                confirmLabel="Hapus"
                onConfirm={async () => { await post('delete_push_history', { id: h.id }); modal.close(); onChanged(); toast('Riwayat notifikasi terhapus.') }} />)}>
              <Icon name="trash" size={17} /></button></td>
          </tr>)}</tbody>
        </table></div>}
    </section>
  </div>
}

/* ---------------- Setting ---------------- */
export function SettingView({ me, refreshKey, onChanged, lang, setLang }: P & { lang: Lang; setLang: (l: Lang) => void }) {
  const toast = useToast()
  const { data: pay, err } = useLoad<PayInfo | null>([refreshKey, me.role], async () =>
    me.role === 'admin' ? cached('pay', async () => (await api('pembayaran_info')).pembayaran) : null)
  const [bank, setBank] = useState(''); const [nomor, setNomor] = useState(''); const [nama, setNama] = useState(''); const [wa, setWa] = useState('')
  useEffect(() => { if (pay) { setBank(pay.bank || ''); setNomor(pay.nomor || ''); setNama(pay.nama || ''); setWa(pay.wa || '') } }, [pay])
  if (err) return <ErrBox msg={err} onRetry={onChanged} />
  if (me.role === 'admin' && !pay) return <Loading />
  const saveRek = async (e: FormEvent) => {
    e.preventDefault()
    try {
      const d = await post('update_pembayaran', { bank: bank.trim(), nomor: nomor.trim(), nama: nama.trim() })
      setCache('pay', d.pembayaran); onChanged(); toast('Rekening pembayaran tersimpan.')
    } catch (err2) { toast((err2 as Error).message, true) }
  }
  const saveWa = async (e: FormEvent) => {
    e.preventDefault()
    try {
      const d = await post('update_whatsapp', { wa: wa.trim() })
      setCache('pay', d.pembayaran); onChanged(); toast('Nomor WhatsApp tersimpan, halaman depan ikut berubah.')
    } catch (err2) { toast((err2 as Error).message, true) }
  }
  return <div className="setting-grid">
    {me.role === 'admin' ? <section className="card"><h2>{t('Rekening pembayaran')}</h2>
      <p className="hint">{t('Hanya admin yang bisa mengedit rekening ini. Tampil di invoice kalau metode bayarnya Transfer, plus catatan maksimal pembayaran H+1. Kosongkan semua kalau belum mau ditampilkan, invoice menampilkan placeholder, bukan nomor karangan.')}</p>
      <form onSubmit={saveRek}><div className="formgrid">
        <div className="field"><label>{t('Nama bank')}</label>
          <input placeholder={t('mis. BCA')} value={bank} onChange={e => setBank(e.target.value)} /></div>
        <div className="field"><label>{t('Nomor rekening')}</label>
          <input inputMode="numeric" value={nomor} onChange={e => setNomor(e.target.value)} /></div>
        <div className="field"><label>{t('Nama rekening (a.n.)')}</label>
          <input value={nama} onChange={e => setNama(e.target.value)} /></div>
      </div>
        <div className="modal-actions" style={{ justifyContent: 'flex-start' }}>
          <button className="btn" type="submit">{t('Simpan Rekening')}</button>
          <span className="muted">{pay?.terisi ? t('Info rekening aktif, tampil di invoice Transfer.') : t('Belum diisi.')}</span>
        </div></form></section>
      : <section className="card"><h2>{t('Rekening pembayaran')}</h2>
        <p className="hint">{t('Rekening pembayaran hanya bisa diedit admin.')}</p></section>}
    {me.role === 'admin' && <section className="card"><h2>{t('Nomor WhatsApp Website')}</h2>
      <p className="hint">{t('Nomor ini dipakai semua tombol WhatsApp di halaman depan atharclean.id.')}</p>
      <form onSubmit={saveWa}>
        <div className="field"><label>{t('Nomor WhatsApp')}</label>
          <input inputMode="tel" autoComplete="tel" placeholder="08…" value={wa} onChange={e => setWa(e.target.value)} /></div>
        <div className="modal-actions" style={{ justifyContent: 'flex-start' }}>
          <button className="btn" type="submit">{t('Simpan WhatsApp')}</button></div>
      </form></section>}
    <section className="card"><h2>{t('Bahasa')}</h2>
      <p className="hint">{t('Pilih bahasa dashboard. Pilihan tersimpan di perangkat ini dan berlaku buat semua halaman, modal, dan tooltip.')}</p>
      <div className="seg" role="group" aria-label={t('Bahasa')}>
        <button type="button" className={lang === 'id' ? 'active' : ''} onClick={() => setLang('id')}>Bahasa Indonesia</button>
        <button type="button" className={lang === 'en' ? 'active' : ''} onClick={() => setLang('en')}>English</button>
      </div></section>
  </div>
}
