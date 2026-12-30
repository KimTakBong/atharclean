import { useEffect, useState } from 'react'
import { API, api, fmtQty, fmtTgl, fmtWa, invCache, isoOf, post, rp, t, tgl, tc, tr, type Invoice, type PayInfo, type User } from './lib'
import { Empty, Icon, Loading, StatusBadge, useModal, useToast } from './ui'

export function InvoiceTable({ rows, onOpen }: { rows: Invoice[]; onOpen: (id: number) => void }) {
  if (!rows.length) return <Empty>{t('Belum ada invoice di sini.')}</Empty>
  return <div className="tblwrap"><table className="inv-table">
    <thead><tr><th>{t('Invoice')}</th><th>{t('Customer')}</th><th>{t('Cleaner')}</th><th>{t('Status')}</th><th className="num">{t('Total')}</th></tr></thead>
    <tbody>{rows.map(r => (
      <tr key={r.id} className="clickable" tabIndex={0} onClick={() => onOpen(r.id)}
        onKeyDown={e => { if (e.key === 'Enter') onOpen(r.id) }}>
        <td title={r.nomor}><b>{r.nomor}</b><span className="muted">{tgl(r.created_at)}</span></td>
        <td title={r.client_nama}><b style={{ fontWeight: 600 }}>{tc(r.client_nama)}</b><span className="muted">{fmtWa(r.client_wa)}</span></td>
        <td title={r.cleaner_nama || r.cleaner || '-'}><span className="cell-ellipsis">{tc(r.cleaner_nama || r.cleaner || '-')}</span></td>
        <td><StatusBadge s={r.status_bayar} /></td>
        <td className="num"><b>{rp(r.total)}</b></td>
      </tr>))}
    </tbody></table></div>
}

type Detail = {
  invoice: Invoice & { client_alamat?: string; metode_bayar?: string; catatan?: string; diskon?: number; diskon_persen?: number; diskon_item_total?: number }
  items: { nama: string; treatment: string; qty: number; satuan?: string; harga: number; subtotal: number; diskon_persen?: number; diskon_nominal?: number }[]
  pembayaran?: PayInfo
  history?: { status_dari: string; status_ke: string; user_nama?: string; user_role?: string; created_at: string }[]
}

async function fetchPdf(nomor: string): Promise<Blob> {
  const r = await fetch(API + '?action=invoice_pdf&nomor=' + encodeURIComponent(nomor), { credentials: 'same-origin' })
  if (!r.ok) throw new Error(tr('PDF gagal dibuat, coba lagi.'))
  const b = await r.blob()
  return b.type === 'application/pdf' ? b : new Blob([b], { type: 'application/pdf' })
}
function invoiceFilename(nomor: string, nama: string) {
  let n = String(nama || '').replace(/[^A-Za-z0-9]+/g, '-').replace(/-+/g, '-').replace(/^-|-$/g, '')
  if (!n) n = 'Customer'
  if (n.length > 40) n = n.slice(0, 40).replace(/-$/, '')
  return 'Invoice-AtharClean-' + nomor + '-' + n + '.pdf'
}

export function useInvoiceActions(me: User, onChanged: () => void) {
  const modal = useModal()
  const toast = useToast()

  const openList = (title: string, sub: string, rows: Invoice[]) => {
    const total = rows.reduce((a, x) => a + Number(x.total || 0), 0)
    modal.open(<>
      <h2>{tc(title)}</h2>
      <p className="muted">{sub} · {rows.length} invoice · {t('total')} <b>{rp(total)}</b>. {t('Klik invoice buat detail.')}</p>
      <InvoiceTable rows={rows} onOpen={id => openInvoice(id, true)} />
      <div className="modal-actions"><button className="btn ghost" onClick={modal.close}>{t('Tutup')}</button></div>
    </>, { wide: true, stack: modal.depth > 0 })
  }

  const openInvoice = (id: number, stack = false) => {
    modal.open(<InvoiceDetail id={id} me={me} onChanged={onChanged} openInvoice={openInvoice} />, { wide: true, stack })
  }
  return { openInvoice, openList, toast }
}

function InvoiceDetail({ id, me, onChanged, openInvoice }: { id: number; me: User; onChanged: () => void; openInvoice: (id: number, stack?: boolean) => void }) {
  const modal = useModal()
  const toast = useToast()
  const [d, setD] = useState<Detail | null>(null)
  const [err, setErr] = useState('')
  const [busy, setBusy] = useState('')
  useEffect(() => { api('invoice_detail&id=' + id).then(setD).catch(e => setErr(e.message)) }, [id])

  if (err) return <div className="err" role="alert">{err}</div>
  if (!d) return <Loading />
  const i = d.invoice, items = d.items || [], pay = d.pembayaran
  const lunas = String(i.status_bayar).toLowerCase() === 'lunas'
  const h1 = (() => { const dt = new Date(String(i.created_at).slice(0, 10) + 'T00:00:00'); dt.setDate(dt.getDate() + 1); return fmtTgl(isoOf(dt)) })()

  const invalidate = () => { invCache('invoices', 'rekap', 'customers', 'chart'); onChanged() }
  const tandaiLunas = () => modal.open(<>
    <h2>{t('Tandai lunas?')}</h2>
    <p>{t('Invoice')} <b>{i.nomor}</b> {t('yang sama diubah statusnya jadi')} <b>{t('Lunas')}</b>. {t('Bukan invoice baru. Perubahan tercatat di history. Bukti TF tidak disimpan.')}</p>
    <div className="modal-actions">
      <button className="btn ghost" onClick={() => openInvoice(id)}>{t('Batal')}</button>
      <button className="btn" disabled={!!busy} onClick={async () => {
        setBusy('lunas')
        try {
          await post('update_invoice_status', { id, status_bayar: 'Lunas' })
          invalidate(); toast('Invoice ditandai lunas. Kirim ulang PDF-nya ya.'); openInvoice(id)
        } catch (e) { toast((e as Error).message, true); setBusy('') }
      }}>{busy ? t('Menyimpan…') : t('Ya, Tandai Lunas')}</button>
    </div></>)
  const hapus = () => modal.open(<>
    <h2>{t('Hapus invoice ini?')}</h2>
    <p><b>{i.nomor}</b> {t('senilai')} <b>{rp(i.total)}</b> {t('akan dihapus permanen dari riwayat dan rekap. Data customer tidak ikut terhapus.')}</p>
    <div className="modal-actions">
      <button className="btn ghost" onClick={() => openInvoice(id)}>{t('Batal')}</button>
      <button className="btn danger" disabled={!!busy} onClick={async () => {
        setBusy('del')
        try {
          await post('delete_invoice', { id }); invalidate(); modal.closeAll(); toast('Invoice terhapus, rekap bersih.')
        } catch (e) { toast((e as Error).message, true); setBusy('') }
      }}><Icon name="trash" size={18} />{busy ? t('Menghapus…') : t('Ya, Hapus Permanen')}</button>
    </div></>)
  const unduh = async () => {
    try {
      const b = await fetchPdf(i.nomor)
      const a = document.createElement('a')
      a.href = URL.createObjectURL(b); a.download = invoiceFilename(i.nomor, i.client_nama || ''); a.click()
      setTimeout(() => URL.revokeObjectURL(a.href), 4000); toast('PDF diunduh.')
    } catch (e) { toast((e as Error).message, true) }
  }
  const lihat = async () => {
    modal.open(<><h2>{i.nomor}</h2><Loading /></>, { wide: true })
    try {
      const b = await fetchPdf(i.nomor); const url = URL.createObjectURL(b)
      modal.open(<>
        <h2>{i.nomor}</h2><p className="muted">{t('PDF dibuat langsung dari data invoice, tidak disimpan di server.')}</p>
        <iframe className="pdf-frame" src={url} title={'PDF invoice ' + i.nomor} />
        <div className="modal-actions">
          <button className="btn" onClick={unduh}>{t('Unduh PDF')}</button>
          <button className="btn ghost" onClick={() => openInvoice(id)}>{t('Kembali')}</button>
          <button className="btn ghost" onClick={modal.close}>{t('Tutup')}</button>
        </div></>, { wide: true })
    } catch (e) { toast((e as Error).message, true); openInvoice(id) }
  }

  return <>
    <h2>{i.nomor}</h2>
    <p className="muted">{tgl(i.created_at)} · Cleaner {tc(i.cleaner || '-')}</p>
    <div className="modal-scroll">
      <dl className="kv">
        <dt>{t('Customer')}</dt><dd>{tc(i.client_nama)}</dd>
        <dt>WhatsApp</dt><dd>{fmtWa(i.client_wa)}</dd>
        <dt>{t('Alamat')}</dt><dd>{tc(i.client_alamat || '-')}</dd>
        <dt>{t('Status')}</dt><dd><StatusBadge s={i.status_bayar} /> {tc(i.metode_bayar || '')}</dd>
        {(i.metode_bayar === 'Transfer' || !lunas) && <>
          <dt>{t('Pembayaran')}</dt><dd>
            {i.metode_bayar === 'Transfer' && <><b>{t('Pembayaran via Transfer')}</b><br />
              {pay?.terisi ? <>{[pay.bank, pay.nomor].filter(Boolean).join(' ')}<br />a.n. {tc(pay.nama || '')}</>
                : t('Info rekening belum diisi admin. Admin isi di menu Setting, Rekening pembayaran.')}</>}
            {!lunas && <>{i.metode_bayar === 'Transfer' && <br />}{t('Maksimal pembayaran H+1, paling lambat')} {h1}.</>}
          </dd></>}
        {i.catatan && <><dt>{t('Catatan')}</dt><dd>{tc(i.catatan)}</dd></>}
        {!!d.history?.length && <><dt>{t('History status')}</dt><dd>
          {d.history.map((h, k) => <span key={k}>{tc(h.status_dari)} → <b>{tc(h.status_ke)}</b> {t('oleh')} {tc(h.user_nama || '-')} ({tc(h.user_role || '')}) · {tgl(h.created_at)}<br /></span>)}
        </dd></>}
      </dl>
      <div className="tblwrap"><table style={{ minWidth: 420 }}>
        <thead><tr><th>{t('Layanan')}</th><th className="num">Qty</th><th className="num">{t('Harga')}</th><th className="num">{t('Subtotal')}</th></tr></thead>
        <tbody>{items.map((x, k) => {
          const pct = Number(x.diskon_persen || 0), disc = Number(x.diskon_nominal || 0)
          const netUnit = Number(x.qty) > 0 ? Math.round(Number(x.subtotal) / Number(x.qty)) : Number(x.subtotal)
          return <tr key={k}>
            <td><b>{tc(x.nama)}</b><br /><span className="muted">{tc(x.treatment)}</span>
              {pct > 0 && <><br /><span className="muted">{t('Diskon')} {pct}% · −{rp(disc)}</span></>}</td>
            <td className="num">{fmtQty(x.qty, x.satuan)}</td>
            <td className="num">{pct > 0 ? <><s className="muted">{rp(x.harga)}</s><br /><b>{rp(netUnit)}</b></> : rp(x.harga)}</td>
            <td className="num">{rp(x.subtotal)}</td>
          </tr>
        })}</tbody></table></div>
      {Number(i.diskon_item_total) > 0 && <p className="muted" style={{ textAlign: 'right' }}>{t('Total diskon item')} −{rp(i.diskon_item_total)}</p>}
      {Number(i.diskon) > 0 && <p className="muted" style={{ textAlign: 'right' }}>{t('Diskon invoice')}{Number(i.diskon_persen) > 0 ? ' (' + i.diskon_persen + '%)' : ''} −{rp(i.diskon)}</p>}
      <p style={{ textAlign: 'right' }}>{t('Total')}<br /><span className="total-big">{rp(i.total)}</span></p>
    </div>
    <div className="modal-actions">
      {!lunas && <button className="btn wa" onClick={tandaiLunas}>{t('Tandai Lunas')}</button>}
      <button className="btn" onClick={lihat}><Icon name="eye" size={18} />{t('Lihat / Kirim Ulang PDF')}</button>
      <button className="btn ghost" onClick={unduh}><Icon name="download" size={18} />{t('Unduh PDF')}</button>
      {me.role === 'admin' && <button className="btn danger" onClick={hapus}><Icon name="trash" size={18} />{t('Hapus Invoice')}</button>}
    </div>
  </>
}
