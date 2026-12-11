// Remote access (owner): open the system on a phone in the shop (Wi-Fi
// address + QR code) and from anywhere (the shop's internet address). Away
// from the shop it works through a free Cloudflare Tunnel on the shop PC:
// a fixed https address, nothing to open on the router, and it starts with the
// PC. The same address lets M-Pesa, SMS, Facebook and TikTok call back.
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { Button } from '../../components/Button'
import { TextField } from '../../components/Field'
import { ListError, ListSkeleton } from '../../components/ListStates'
import { QrCode } from '../../components/QrCode'
import { CopyField, OutLink, SetupStep, StatusPill } from '../../components/SetupParts'
import { ApiError } from '../../services/api'
import { checkRemoteAccess, getRemoteAccess, saveRemoteAccess, type RemoteAccess } from '../../services/remoteAccess'
import { toast } from '../../utils/toast'

export default function RemoteAccessPage() {
  const access = useQuery({ queryKey: ['settings', 'remote-access'], queryFn: getRemoteAccess })
  return (
    <div className="mx-auto max-w-3xl space-y-5">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight">Remote access</h1>
        <p className="text-sm text-muted">Use the system on your phone - in the shop and away from it.</p>
      </div>
      {access.isPending ? (
        <ListSkeleton label="Loading" rows={3} />
      ) : access.isError ? (
        <ListError what="remote access" error={access.error} onRetry={() => void access.refetch()} />
      ) : (
        <>
          <Anywhere access={access.data} />
          <InTheShop urls={access.data.shopUrls} />
        </>
      )}
    </div>
  )
}

function Anywhere({ access: a }: { access: RemoteAccess }) {
  const [open, setOpen] = useState(!a.publicUrl)
  return (
    <section className="space-y-4 rounded-2xl border border-border bg-card p-5 shadow-sm">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="font-semibold">Away from the shop</h2>
          <p className="text-sm text-muted">
            {a.publicUrl
              ? 'Open this address on your phone from anywhere, then add it to the home screen.'
              : 'Not set up yet. It takes about 20 minutes, once.'}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <StatusPill ok={!!a.publicUrl}>{a.publicUrl ? 'Set up' : 'Not set up'}</StatusPill>
          {a.publicUrl && (
            <Button variant="secondary" onClick={() => setOpen((v) => !v)} aria-expanded={open}>
              {open ? 'Close steps' : 'Show steps'}
            </Button>
          )}
        </div>
      </div>
      {a.publicUrl && (
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center">
          <QrCode value={a.publicUrl} label={`QR code for ${a.publicUrl}`} size={132} />
          <div className="w-full min-w-0 flex-1 space-y-2">
            <CopyField label="The shop's address" value={a.publicUrl} />
            <CheckButton />
          </div>
        </div>
      )}
      {open && <Steps access={a} />}
    </section>
  )
}

function Steps({ access: a }: { access: RemoteAccess }) {
  return (
    <ol className="animate-fade-in space-y-5 border-t border-border pt-4">
      <SetupStep n={1} title="A name for the shop on the internet" done={!!a.publicUrl}>
        <p>
          Buy a domain, e.g. <span className="font-medium text-foreground">tavuzi.co.ke</span> (from a .co.ke registrar,
          about KES 1,000 a year). Then make a free{' '}
          <OutLink href="https://dash.cloudflare.com/sign-up">Cloudflare</OutLink> account, press{' '}
          <span className="font-medium text-foreground">Add a domain</span> and change the domain's nameservers at the
          registrar to the two Cloudflare shows.
        </p>
      </SetupStep>
      <SetupStep n={2} title="Make a tunnel in Cloudflare" done={!!a.publicUrl}>
        <p>
          In Cloudflare open <span className="font-medium text-foreground">Zero Trust → Networks → Tunnels</span>, press
          Create a tunnel, choose <span className="font-medium text-foreground">Cloudflared</span> and name it (e.g.
          tavuzi-pos). Copy the long <span className="font-medium text-foreground">token</span> from the install command
          shown (the text after “install”). Then add a public hostname, e.g. <span className="font-medium">pos</span> .
          tavuzi.co.ke, with service type HTTP and this address:
        </p>
        <CopyField label="Service URL" value={a.localService.replace(/^http:\/\//, '')} />
      </SetupStep>
      <SetupStep n={3} title="Start the tunnel on this PC" done={!!a.publicUrl}>
        <p>
          On the shop PC open the Start menu →{' '}
          <span className="font-medium text-foreground">Set up remote access (POS System for Tavuzi Gadgets)</span>,
          paste the token and press Enter. The tunnel then runs as a Windows service and starts with the PC.
        </p>
      </SetupStep>
      <SetupStep n={4} title="Save the address here" done={!!a.publicUrl}>
        <AddressForm access={a} />
      </SetupStep>
      <SetupStep n={5} title="Put it on your phone">
        <p>
          Scan the QR code above with the phone, sign in, then in Chrome's menu choose{' '}
          <span className="font-medium text-foreground">Add to Home screen</span>. The shop PC must be on and online for
          it to work.
        </p>
      </SetupStep>
    </ol>
  )
}

function AddressForm({ access: a }: { access: RemoteAccess }) {
  const queryClient = useQueryClient()
  const [url, setUrl] = useState(a.publicUrl ?? '')
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)
  useEffect(() => setUrl(a.publicUrl ?? ''), [a.publicUrl])

  const save = async () => {
    setBusy(true)
    setError(undefined)
    try {
      queryClient.setQueryData(['settings', 'remote-access'], await saveRemoteAccess(url.trim()))
      // SMS callbacks and social media redirects are made from this address.
      await queryClient.invalidateQueries({ queryKey: ['messages', 'setup'] })
      await queryClient.invalidateQueries({ queryKey: ['social'] })
      if (url.trim()) {
        const check = await checkRemoteAccess()
        if (check.ok) toast.success(check.message)
        else toast.error(check.message)
      } else toast.success('Address removed.')
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Could not save.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <form
      className="space-y-2 text-foreground"
      onSubmit={(e) => {
        e.preventDefault()
        void save()
      }}
    >
      <TextField
        label="The shop's address"
        type="url"
        inputMode="url"
        placeholder="https://pos.tavuzi.co.ke"
        value={url}
        error={error}
        onChange={(e) => setUrl(e.target.value)}
      />
      <Button type="submit" busy={busy}>
        Save and check
      </Button>
    </form>
  )
}

function CheckButton() {
  const [busy, setBusy] = useState(false)
  const check = async () => {
    setBusy(true)
    try {
      const r = await checkRemoteAccess()
      if (r.ok) toast.success(r.message)
      else toast.error(r.message)
    } catch (e) {
      toast.error(e instanceof ApiError ? e.message : 'Could not check.')
    } finally {
      setBusy(false)
    }
  }
  return (
    <Button variant="secondary" busy={busy} onClick={() => void check()}>
      Check it works
    </Button>
  )
}

function InTheShop({ urls }: { urls: string[] }) {
  return (
    <section className="space-y-3 rounded-2xl border border-border bg-card p-5 shadow-sm">
      <h2 className="font-semibold">In the shop</h2>
      {urls.length === 0 ? (
        <p className="text-sm text-muted">This PC is not on a network right now.</p>
      ) : (
        <>
          <p className="text-sm text-muted">Phones and tablets on the shop's Wi-Fi can open:</p>
          <ul className="flex flex-wrap gap-6">
            {urls.map((u) => (
              <li key={u} className="space-y-2 text-center">
                <QrCode value={u} label={`QR code for ${u}`} size={120} />
                <p className="text-sm font-medium tabular-nums">{u}</p>
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  )
}
