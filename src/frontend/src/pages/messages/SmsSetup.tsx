// The SMS account card on the SMS screen. Shows whether SMS really go out, and
// walks the owner through setting up Africa's Talking (Kenya's usual SMS
// gateway): make an account, paste the username and API key, "Save and check"
// (we ask Africa's Talking straight away and show the balance), send a test SMS,
// and paste the ready-made callback addresses for delivery reports and STOP replies.
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { Button } from '../../components/Button'
import { inputClass, TextField } from '../../components/Field'
import { ListError, ListSkeleton } from '../../components/ListStates'
import { CopyField, OutLink, SetupStep, StatusPill } from '../../components/SetupParts'
import { ApiError } from '../../services/api'
import {
  getSmsSetup,
  removeSmsAccount,
  saveSmsSetup,
  sendTestSms,
  type SmsSetup as Setup,
  type SmsSetupInput,
} from '../../services/messages'
import { toast } from '../../utils/toast'

export function SmsSetup({ canManage }: { canManage: boolean }) {
  const setup = useQuery({ queryKey: ['messages', 'setup'], queryFn: getSmsSetup })
  const [open, setOpen] = useState(false)
  // Not set up yet: the owner sees the guide straight away, and it stays open
  // after "Save and check" so the result and the next steps stay in view.
  const notLive = setup.data?.live === false
  useEffect(() => {
    if (notLive) setOpen(true)
  }, [notLive])

  if (setup.isPending) return <ListSkeleton label="Loading the SMS account" rows={1} />
  if (setup.isError)
    return <ListError what="the SMS account" error={setup.error} onRetry={() => void setup.refetch()} />

  const s = setup.data
  const showGuide = canManage && (open || !s.live)
  return (
    <section className="space-y-4 rounded-2xl border border-border bg-card p-5 shadow-sm">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="font-semibold">SMS account</h2>
          <p className="text-sm text-muted">
            {s.live
              ? s.testMode
                ? `Test mode: SMS go to the Africa's Talking simulator, not to phones (account ${s.username}).`
                : `SMS go out through Africa's Talking (account ${s.username}${s.senderId ? `, sender ${s.senderId}` : ''}).`
              : 'Not set up yet: receipts and promotions are only written to the log, no SMS leaves the shop.'}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <StatusPill ok={s.live && !s.testMode}>
            {s.live ? (s.testMode ? 'Test mode' : 'Working') : 'Not set up'}
          </StatusPill>
          {canManage && s.live && (
            <Button variant="secondary" onClick={() => setOpen((v) => !v)}>
              {open ? 'Close' : 'Change'}
            </Button>
          )}
        </div>
      </div>
      {!canManage && !s.live && <p className="text-sm text-muted">Ask the owner to set up the SMS account.</p>}
      {showGuide && <Guide setup={s} />}
    </section>
  )
}

function Guide({ setup: s }: { setup: Setup }) {
  return (
    <ol className="animate-fade-in space-y-5 border-t border-border pt-4">
      <SetupStep n={1} title="Open an Africa's Talking account" done={s.apiKeySaved}>
        <p>
          Sign up at <OutLink href="https://account.africastalking.com/auth/register">africastalking.com</OutLink>,
          create a team, then an app (e.g. “Tavuzi POS”). Top up the app with M-Pesa - each SMS uses a little credit.
        </p>
      </SetupStep>
      <SetupStep n={2} title="Copy the app's username and API key" done={s.apiKeySaved}>
        <p>
          Open the app → <span className="font-medium text-foreground">Settings → API Key</span>, type your password and
          press Generate. The <span className="font-medium text-foreground">username</span> is the app's username shown
          at the top of the app (not your email).
        </p>
      </SetupStep>
      <SetupStep n={3} title="Paste them here and check" done={s.live}>
        <AccountForm setup={s} />
      </SetupStep>
      <SetupStep n={4} title="Send yourself a test SMS">
        <TestSms disabled={!s.live} />
      </SetupStep>
      <SetupStep n={5} title="Delivery reports and STOP replies (optional)" done={false}>
        {s.callbacks ? (
          <>
            <p>
              In the Africa's Talking app open{' '}
              <span className="font-medium text-foreground">SMS → SMS Callback URLs</span> and paste each address. Then
              the SMS list shows which messages reached the phone, and customers who reply STOP stop getting promotions.
            </p>
            <CopyField label="Delivery Reports" value={s.callbacks.delivery} />
            <CopyField label="Incoming Messages (needs a shortcode or two-way number)" value={s.callbacks.inbound} />
            <CopyField label="Bulk SMS Opt Out" value={s.callbacks.optOut} />
          </>
        ) : (
          <p>
            Africa's Talking needs the shop's internet address to send reports back. Set it up under{' '}
            <Link to="/settings/remote-access" className="font-medium text-brand hover:underline">
              Remote access
            </Link>
            {s.live ? ', then come back here.' : ' (after steps 1-3).'}
          </p>
        )}
      </SetupStep>
    </ol>
  )
}

function AccountForm({ setup: s }: { setup: Setup }) {
  const queryClient = useQueryClient()
  const initial = (): SmsSetupInput => ({
    username: s.username ?? '',
    apiKey: '',
    senderId: s.senderId ?? '',
    testMode: s.testMode,
    promoFooter: s.promoFooter ?? 'Reply STOP to opt out.',
    quietStart: s.quietStart,
    quietEnd: s.quietEnd,
  })
  const [form, setForm] = useState<SmsSetupInput>(initial)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [busy, setBusy] = useState(false)
  const [result, setResult] = useState<{ ok: boolean; text: string } | null>(null)
  // A fresh copy from the server (after saving) refills the form.
  useEffect(() => setForm(initial()), [s])
  const set = (changes: Partial<SmsSetupInput>) => setForm({ ...form, ...changes })

  const save = async () => {
    setBusy(true)
    setErrors({})
    setResult(null)
    try {
      const r = await saveSmsSetup(form)
      queryClient.setQueryData(['messages', 'setup'], r.setup)
      await queryClient.invalidateQueries({ queryKey: ['messages', 'account'] })
      setResult(
        r.ok
          ? { ok: true, text: `Africa's Talking accepted the account. Balance: ${r.balance ?? 'unknown'}.` }
          : { ok: false, text: `Saved, but it doesn't work yet: ${r.problem}` },
      )
    } catch (e) {
      if (e instanceof ApiError) {
        setErrors(e.fieldErrors)
        if (Object.keys(e.fieldErrors).length === 0) toast.error(e.message)
      } else toast.error('Could not save.')
    } finally {
      setBusy(false)
    }
  }

  const remove = async () => {
    if (!window.confirm('Remove the SMS account? SMS will only be logged, not sent.')) return
    try {
      queryClient.setQueryData(['messages', 'setup'], await removeSmsAccount())
      await queryClient.invalidateQueries({ queryKey: ['messages', 'account'] })
      toast.success('SMS account removed.')
    } catch (e) {
      toast.error(e instanceof ApiError ? e.message : 'Could not remove it.')
    }
  }

  return (
    <div className="space-y-4 text-foreground">
      <div className="grid gap-4 sm:grid-cols-2">
        <TextField
          label="Username"
          autoComplete="off"
          placeholder={form.testMode ? 'sandbox' : "the app's username"}
          value={form.username}
          error={errors.username}
          onChange={(e) => set({ username: e.target.value })}
        />
        <TextField
          label="API key"
          type="password"
          autoComplete="new-password"
          placeholder={s.apiKeySaved ? `Saved (${s.apiKeyEnding ?? '…'}) - leave empty to keep` : 'atsk_…'}
          value={form.apiKey}
          error={errors.apiKey}
          onChange={(e) => set({ apiKey: e.target.value })}
        />
        <TextField
          label="Sender ID (optional)"
          placeholder="e.g. TAVUZI"
          maxLength={11}
          value={form.senderId}
          error={errors.senderId}
          hint="The shop's name on the SMS. Request one in Africa's Talking (SMS → Sender IDs); until it is approved leave this empty."
          onChange={(e) => set({ senderId: e.target.value })}
        />
        <TextField
          label="Opt-out line added to promotions"
          value={form.promoFooter}
          error={errors.promoFooter}
          onChange={(e) => set({ promoFooter: e.target.value })}
        />
        <TextField
          label="No promotions from"
          type="time"
          value={form.quietStart}
          error={errors.quietStart}
          onChange={(e) => set({ quietStart: e.target.value })}
        />
        <TextField
          label="until"
          type="time"
          value={form.quietEnd}
          error={errors.quietEnd}
          hint="Receipts still go at any time - the customer is at the counter."
          onChange={(e) => set({ quietEnd: e.target.value })}
        />
      </div>
      <label className="flex min-h-11 items-center gap-3 text-sm">
        <input
          type="checkbox"
          className="size-5 accent-brand"
          checked={form.testMode}
          onChange={(e) => set({ testMode: e.target.checked, username: e.target.checked ? 'sandbox' : form.username })}
        />
        Test mode (Africa's Talking sandbox: SMS only show in their simulator, nothing is charged)
      </label>
      {result && (
        <p
          role="status"
          className={`rounded-xl px-3 py-2 text-sm ${result.ok ? 'bg-brand-soft' : 'bg-danger-soft text-danger'}`}
        >
          {result.text}
        </p>
      )}
      <div className="flex flex-wrap gap-2">
        <Button busy={busy} onClick={() => void save()}>
          Save and check
        </Button>
        {s.savedOnScreen && (
          <Button variant="ghost" onClick={() => void remove()}>
            Remove account
          </Button>
        )}
      </div>
    </div>
  )
}

function TestSms({ disabled }: { disabled: boolean }) {
  const [phone, setPhone] = useState('')
  const [busy, setBusy] = useState(false)
  const send = async () => {
    setBusy(true)
    try {
      const r = await sendTestSms(phone)
      if (!r.live) toast.error('No SMS account yet - the test was only written to the log.')
      else if (r.sent) toast.success('Test SMS sent. It should arrive within a minute.')
      else toast.error(`Not sent: ${r.error ?? 'unknown reason'}`)
    } catch (e) {
      toast.error(e instanceof ApiError ? e.message : 'Could not send.')
    } finally {
      setBusy(false)
    }
  }
  return (
    <form
      className="flex max-w-md gap-2"
      onSubmit={(e) => {
        e.preventDefault()
        void send()
      }}
    >
      <input
        aria-label="Phone number for the test SMS"
        inputMode="tel"
        placeholder="07XX XXX XXX"
        value={phone}
        onChange={(e) => setPhone(e.target.value)}
        className={`${inputClass} text-foreground`}
      />
      <Button type="submit" variant="secondary" busy={busy} disabled={disabled || !phone.trim()}>
        Send test
      </Button>
    </form>
  )
}
