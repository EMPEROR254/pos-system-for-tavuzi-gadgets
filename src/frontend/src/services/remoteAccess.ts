// Remote access (owner): the shop's internet address, so the system opens on a
// phone anywhere (/api/settings/remote-access).
import { request } from './api'

export type RemoteAccess = {
  /** e.g. https://pos.tavuzi.co.ke - null until remote access is set up. */
  publicUrl: string | null
  savedOnScreen: boolean
  /** http://192.168.x.x:port/ addresses for phones on the shop Wi-Fi. */
  shopUrls: string[]
  /** What the tunnel forwards to, e.g. http://localhost:8080 (typed into Cloudflare). */
  localService: string
}

export const getRemoteAccess = () => request<RemoteAccess>('/api/settings/remote-access')
export const saveRemoteAccess = (publicUrl: string) =>
  request<RemoteAccess>('/api/settings/remote-access', { method: 'PUT', body: { publicUrl } })
export const checkRemoteAccess = () =>
  request<{ ok: boolean; message: string }>('/api/settings/remote-access/check', { method: 'POST' })
