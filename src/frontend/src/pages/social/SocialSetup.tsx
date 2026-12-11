// One-time social media setup (owner). Facebook and TikTok only let a
// registered "app" log people in, so the shop registers one app with each
// (about 15 minutes, once) and pastes its two keys here. After that, linking is
// one click on "Log in with Facebook/TikTok" and the account tokens are fetched
// automatically - nobody copies tokens by hand.
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { Button } from '../../components/Button'
import { TextField } from '../../components/Field'
import { ListError, ListSkeleton } from '../../components/ListStates'
import { CopyField, OutLink, SetupStep, StatusPill } from '../../components/SetupParts'
import { ApiError } from '../../services/api'
import {
  getSocialSetup,
  saveSocialSetup,
  type SocialSetup as Setup,
  type SocialSetupInput,
} from '../../services/social'
import { toast } from '../../utils/toast'

export function SocialSetup() {
  const setup = useQuery({ queryKey: ['social', 'setup'], queryFn: getSocialSetup })
  const [open, setOpen] = useState(false)
  if (setup.isPending) return <ListSkeleton label="Loading the setup" rows={1} />
  if (setup.isError) return <ListError what="the setup" error={setup.error} onRetry={() => void setup.refetch()} />

  const s = setup.data
  const metaReady = !!s.metaAppId && s.metaSecretSaved
  const tiktokReady = !!s.tiktokClientKey && s.tiktokSecretSaved
  return (
    <section className="space-y-4 rounded-2xl border border-border bg-card p-5 shadow-sm">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="font-semibold">Set up (one time)</h2>
          <p className="text-sm text-muted">
            Facebook and TikTok only allow logins through an app registered with them. Register one app with each, paste
            its keys here, then link accounts below with one click.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <StatusPill ok={metaReady}>Facebook app {metaReady ? 'ready' : 'missing'}</StatusPill>
          <StatusPill ok={tiktokReady}>TikTok app {tiktokReady ? 'ready' : 'missing'}</StatusPill>
          <Button variant="secondary" onClick={() => setOpen((v) => !v)} aria-expanded={open}>
            {open ? 'Close' : 'Open'}
          </Button>
        </div>
      </div>
      {open && (s.publicUrl ? <Guide setup={s} /> : <NeedsAddress />)}
    </section>
  )
}

function NeedsAddress() {
  return (
    <p className="rounded-xl bg-danger-soft px-3 py-2 text-sm text-danger">
      First give the shop an internet address: Facebook and TikTok send you back to it after you log in. Set it up under{' '}
      <Link to="/settings/remote-access" className="font-medium underline">
        Remote access
      </Link>
      .
    </p>
  )
}

function Guide({ setup: s }: { setup: Setup }) {
  const queryClient = useQueryClient()
  const initial = (): SocialSetupInput => ({
    metaAppId: s.metaAppId ?? '',
    metaAppSecret: '',
    tiktokClientKey: s.tiktokClientKey ?? '',
    tiktokClientSecret: '',
  })
  const [form, setForm] = useState<SocialSetupInput>(initial)
  const [busy, setBusy] = useState(false)
  const [problems, setProblems] = useState<{ meta: string | null; tiktok: string | null } | null>(null)
  useEffect(() => setForm(initial()), [s])
  const set = (changes: Partial<SocialSetupInput>) => setForm({ ...form, ...changes })

  const save = async () => {
    setBusy(true)
    setProblems(null)
    try {
      const r = await saveSocialSetup(form)
      queryClient.setQueryData(['social', 'setup'], r.setup)
      await queryClient.invalidateQueries({ queryKey: ['social', 'accounts'] })
      setProblems({ meta: r.metaProblem, tiktok: r.tiktokProblem })
      if (!r.metaProblem && !r.tiktokProblem) toast.success('Saved. Now link the accounts below.')
    } catch (e) {
      toast.error(e instanceof ApiError ? e.message : 'Could not save.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="animate-fade-in grid gap-6 border-t border-border pt-4 lg:grid-cols-2">
      <div className="space-y-3">
        <h3 className="font-semibold">Facebook Page and Instagram</h3>
        <ol className="space-y-4">
          <SetupStep n={1} title="Create the app">
            <p>
              On <OutLink href="https://developers.facebook.com/apps">developers.facebook.com</OutLink> (log in with the
              Facebook account that manages the shop's Page) press Create app, choose{' '}
              <span className="font-medium text-foreground">Business</span>, and add{' '}
              <span className="font-medium text-foreground">Facebook Login for Business</span>.
            </p>
          </SetupStep>
          <SetupStep n={2} title="Tell Facebook the shop's address">
            <p>In Facebook Login → Settings, paste this under Valid OAuth Redirect URIs:</p>
            {s.metaRedirectUri && <CopyField label="Redirect URI" value={s.metaRedirectUri} />}
            <p>In App settings → Basic, paste this under App domains:</p>
            {s.domain && <CopyField label="App domain" value={s.domain} />}
          </SetupStep>
          <SetupStep n={3} title="Paste the app's keys" done={!!s.metaAppId && s.metaSecretSaved}>
            <p>From App settings → Basic:</p>
            <div className="grid gap-3 text-foreground sm:grid-cols-2">
              <TextField label="App ID" value={form.metaAppId} onChange={(e) => set({ metaAppId: e.target.value })} />
              <TextField
                label="App secret"
                type="password"
                autoComplete="new-password"
                placeholder={s.metaSecretSaved ? 'Saved - leave empty to keep' : ''}
                value={form.metaAppSecret}
                onChange={(e) => set({ metaAppSecret: e.target.value })}
              />
            </div>
            {problems?.meta && <p className="text-danger">{problems.meta}</p>}
          </SetupStep>
        </ol>
        <p className="text-xs text-muted">
          The app can stay in development mode: the Facebook account that created it can link the Page without Meta's
          App Review. The Instagram business account must be connected to the Page.
        </p>
      </div>
      <div className="space-y-3">
        <h3 className="font-semibold">TikTok</h3>
        <ol className="space-y-4">
          <SetupStep n={1} title="Create the app">
            <p>
              On <OutLink href="https://developers.tiktok.com/apps">developers.tiktok.com</OutLink> press Connect an
              app, add <span className="font-medium text-foreground">Login Kit</span> and the{' '}
              <span className="font-medium text-foreground">Content Posting API</span> (scopes user.info.basic,
              video.upload).
            </p>
          </SetupStep>
          <SetupStep n={2} title="Tell TikTok the shop's address">
            <p>Paste this as the Login Kit redirect URI, and verify the domain (TikTok shows how):</p>
            {s.tiktokRedirectUri && <CopyField label="Redirect URI" value={s.tiktokRedirectUri} />}
            {s.domain && <CopyField label="Domain to verify" value={s.domain} />}
          </SetupStep>
          <SetupStep n={3} title="Paste the app's keys" done={!!s.tiktokClientKey && s.tiktokSecretSaved}>
            <div className="grid gap-3 text-foreground sm:grid-cols-2">
              <TextField
                label="Client key"
                value={form.tiktokClientKey}
                onChange={(e) => set({ tiktokClientKey: e.target.value })}
              />
              <TextField
                label="Client secret"
                type="password"
                autoComplete="new-password"
                placeholder={s.tiktokSecretSaved ? 'Saved - leave empty to keep' : ''}
                value={form.tiktokClientSecret}
                onChange={(e) => set({ tiktokClientSecret: e.target.value })}
              />
            </div>
            {problems?.tiktok && <p className="text-danger">{problems.tiktok}</p>}
          </SetupStep>
        </ol>
        <p className="text-xs text-muted">
          Until TikTok has reviewed the app, add the shop's TikTok account as a target user in the app's Sandbox.
        </p>
      </div>
      <div className="flex flex-wrap items-center gap-3 lg:col-span-2">
        <Button busy={busy} onClick={() => void save()}>
          Save and check keys
        </Button>
        <p className="text-sm text-muted">Then press “Log in with …” on each account below.</p>
      </div>
    </div>
  )
}
