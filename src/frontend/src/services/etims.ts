// KRA eTIMS invoices: what reached KRA, what is waiting, what KRA refused (/api/etims).
import { request } from './api'
import { toQuery } from './query'
import type { Page } from './users'

export type EtimsInvoice = {
  id: number
  invoiceNo: number
  kind: 'SALE' | 'REFUND'
  saleId: number
  receiptNo: string | null
  status: 'PENDING' | 'SENT' | 'REJECTED'
  attempts: number
  lastError: string | null
  createdAt: string
  sentAt: string | null
}

export type EtimsSummary = { mode: 'OFF' | 'SANDBOX' | 'PRODUCTION'; pending: number; sent: number; rejected: number }

export const etimsSummary = () => request<EtimsSummary>('/api/etims/summary')
export const listEtimsInvoices = (f: { status?: string; page?: number }) =>
  request<Page<EtimsInvoice>>(`/api/etims/invoices${toQuery(f)}`)
export const retryEtimsInvoice = (id: number) =>
  request<EtimsInvoice>(`/api/etims/invoices/${id}/retry`, { method: 'POST' })

// Connecting the shop's eTIMS device to KRA - /api/etims/setup.
export type EtimsMode = EtimsSummary['mode']

export type EtimsSetup = {
  mode: EtimsMode
  tin: string | null
  branchId: string | null
  deviceSerial: string | null
  cmcKeySaved: boolean
  /** The KRA system the device was activated on. */
  activatedFor: 'SANDBOX' | 'PRODUCTION' | null
  /** The business and branch names KRA has for the PIN (shown to confirm it is the right one). */
  taxpayerName: string | null
  branchName: string | null
  defaultItemClass: string | null
  /** Invoices that only reached KRA's test system (sent again when going live). */
  testInvoices: number
}

export type EtimsDevice = { tin: string; branchId: string; deviceSerial: string; defaultItemClass: string }

export const getEtimsSetup = () => request<EtimsSetup>('/api/etims/setup')
export const saveEtimsDevice = (body: EtimsDevice) =>
  request<EtimsSetup>('/api/etims/setup/device', { method: 'PUT', body })
/** cmcKey: only when KRA already gave it earlier; otherwise KRA is asked for it. */
export const activateEtims = (environment: 'SANDBOX' | 'PRODUCTION', cmcKey?: string) =>
  request<{ setup: EtimsSetup; message: string }>('/api/etims/setup/activate', {
    method: 'POST',
    body: { environment, cmcKey: cmcKey || null },
  })
export const setEtimsMode = (mode: EtimsMode) =>
  request<EtimsSetup>('/api/etims/setup/mode', { method: 'PUT', body: { mode } })
