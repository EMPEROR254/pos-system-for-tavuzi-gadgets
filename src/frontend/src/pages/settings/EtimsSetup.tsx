// Connecting the shop to KRA eTIMS, step by step (owner; managers see where it
// stands). 1-2: register with KRA and type the device details KRA gave. 3: the
// "Activate" button asks KRA for the device's secret cmcKey - nobody types it.
// 4: make a test sale. 5: go live (test invoices are then sent to live KRA).
import { useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { Button } from '../../components/Button'
import { TextField } from '../../components/Field'
import { OutLink, SetupStep } from '../../components/SetupParts'
import { ApiError } from '../../services/api'
import {
  activateEtims,
  saveEtimsDevice,
  setEtimsMode,
  type EtimsDevice,
  type EtimsSetup as Setup,
} from '../../services/etims'
import { toast } from '../../utils/toast'

export function EtimsSetup({ setup: s, canManage }: { setup: Setup; canManage: boolean }) {
  const deviceSaved = !!s.tin && !!s.deviceSerial
  const live = s.activatedFor === 'PRODUCTION'
  return (
    <section className="space-y-4 rounded-2xl border border-border bg-card p-5 shadow-sm">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="font-semibold">Connect to KRA</h2>
          <p className="text-sm text-muted">
            {s.taxpayerName
              ? `KRA knows this device as ${s.taxpayerName}${s.branchName ? `, ${s.branchName}` : ''}.`
              : 'Five steps, done once. Sales are kept safely until the connection works.'}
          </p>
        </div>
        {canManage && s.activatedFor && <PauseButton setup={s} />}
      </div>
      <ol className="space-y-5">
        <SetupStep n={1} title="Register the shop for eTIMS with KRA" done={deviceSaved}>
          <p>
            On the <OutLink href="https://etims.kra.go.ke">KRA eTIMS portal</OutLink> sign up with the shop's KRA PIN
            and apply for an <span className="font-medium text-foreground">OSCU</span> (Online Sales Control Unit - the
            type for a system like this one). When KRA approves, it gives a{' '}
            <span className="font-medium text-foreground">device serial number</span>. KRA also checks the software on
            its test system - BS Codes helps with that.
          </p>
        </SetupStep>
        <SetupStep n={2} title="Type the details KRA gave" done={deviceSaved}>
          {canManage ? <DeviceForm setup={s} /> : <DeviceSummary setup={s} />}
        </SetupStep>
        <SetupStep n={3} title="Activate on KRA's test system" done={!!s.activatedFor}>
          <p>KRA checks the details and hands this system the device's secret key (cmcKey) - nothing to copy.</p>
          {canManage && <Activate setup={s} environment="SANDBOX" disabled={!deviceSaved || live} />}
        </SetupStep>
        <SetupStep n={4} title="Make a test sale" done={s.testInvoices > 0 || live}>
          <p>
            Sell something small, then look below: its invoice should show “At KRA” within a minute, and the receipt
            shows KRA's QR code.
            {s.testInvoices > 0 && ` ${s.testInvoices} invoices have reached the test system so far.`}
          </p>
        </SetupStep>
        <SetupStep n={5} title="Go live" done={live}>
          <p>
            When KRA approves the shop for the live system, activate there. If KRA gave a different device serial for
            live, change it in step 2 first.
            {s.testInvoices > 0 &&
              ` The ${s.testInvoices} invoices sent to the test system will then be sent again to the live system, so every real sale reaches KRA.`}
          </p>
          {canManage && <Activate setup={s} environment="PRODUCTION" disabled={!deviceSaved || live} />}
        </SetupStep>
      </ol>
    </section>
  )
}

function DeviceSummary({ setup: s }: { setup: Setup }) {
  return (
    <p>
      {s.tin ? `KRA PIN ${s.tin}, branch ${s.branchId}, device ${s.deviceSerial || '-'}.` : 'Not entered yet.'} Only the
      owner can change these.
    </p>
  )
}

function DeviceForm({ setup: s }: { setup: Setup }) {
  const queryClient = useQueryClient()
  const initial = (): EtimsDevice => ({
    tin: s.tin ?? '',
    branchId: s.branchId ?? '00',
    deviceSerial: s.deviceSerial ?? '',
    defaultItemClass: s.defaultItemClass ?? '',
  })
  const [form, setForm] = useState<EtimsDevice>(initial)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [busy, setBusy] = useState(false)
  useEffect(() => setForm(initial()), [s])
  const set = (changes: Partial<EtimsDevice>) => setForm({ ...form, ...changes })
  const otherDevice =
    s.cmcKeySaved && (form.tin !== s.tin || form.branchId !== s.branchId || form.deviceSerial !== s.deviceSerial)

  const save = async () => {
    setBusy(true)
    setErrors({})
    try {
      queryClient.setQueryData(['etims', 'setup'], await saveEtimsDevice({ ...form, tin: form.tin.toUpperCase() }))
      await queryClient.invalidateQueries({ queryKey: ['etims', 'summary'] })
      toast.success('Saved.')
    } catch (e) {
      if (e instanceof ApiError) {
        setErrors(e.fieldErrors)
        if (Object.keys(e.fieldErrors).length === 0) toast.error(e.message)
      } else toast.error('Could not save.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="space-y-3 text-foreground">
      <div className="grid gap-3 sm:grid-cols-2">
        <TextField
          label="Shop's KRA PIN"
          placeholder="P051234567X"
          autoCapitalize="characters"
          value={form.tin}
          error={errors.tin}
          onChange={(e) => set({ tin: e.target.value })}
        />
        <TextField
          label="Branch number"
          inputMode="numeric"
          maxLength={2}
          value={form.branchId}
          error={errors.branchId}
          hint="00 for the main (or only) shop."
          onChange={(e) => set({ branchId: e.target.value })}
        />
        <TextField
          label="Device serial number"
          value={form.deviceSerial}
          error={errors.deviceSerial}
          hint="From KRA's approval of the OSCU."
          onChange={(e) => set({ deviceSerial: e.target.value })}
        />
        <TextField
          label="Default item class code"
          inputMode="numeric"
          maxLength={10}
          value={form.defaultItemClass}
          error={errors.defaultItemClass}
          hint="KRA's 10-digit code for the kind of goods the shop sells (from KRA's item classification list)."
          onChange={(e) => set({ defaultItemClass: e.target.value })}
        />
      </div>
      {otherDevice && (
        <p role="alert" className="rounded-xl bg-danger-soft px-3 py-2 text-sm text-danger">
          A different PIN, branch or device means activating again (step 3). Sending pauses until then.
        </p>
      )}
      <Button busy={busy} onClick={() => void save()}>
        Save
      </Button>
    </div>
  )
}

function Activate({
  setup: s,
  environment,
  disabled,
}: {
  setup: Setup
  environment: 'SANDBOX' | 'PRODUCTION'
  disabled: boolean
}) {
  const queryClient = useQueryClient()
  const [busy, setBusy] = useState(false)
  const [manual, setManual] = useState(false)
  const [cmcKey, setCmcKey] = useState('')
  const live = environment === 'PRODUCTION'

  const activate = async () => {
    if (
      live &&
      !window.confirm(
        `Go live with KRA? Every sale will be sent to the real KRA system.${
          s.testInvoices > 0 ? ` The ${s.testInvoices} test invoices will be sent there too.` : ''
        }`,
      )
    )
      return
    setBusy(true)
    try {
      const r = await activateEtims(environment, manual ? cmcKey.trim() : undefined)
      queryClient.setQueryData(['etims', 'setup'], r.setup)
      await queryClient.invalidateQueries({ queryKey: ['etims'] })
      toast.success(r.message)
      setCmcKey('')
      setManual(false)
    } catch (e) {
      toast.error(e instanceof ApiError ? e.message : 'Could not reach the server.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="space-y-2 text-foreground">
      {manual && (
        <TextField
          label="cmcKey from KRA"
          type="password"
          autoComplete="off"
          value={cmcKey}
          hint="Only if this device was activated before and KRA gave you its cmcKey."
          onChange={(e) => setCmcKey(e.target.value)}
        />
      )}
      <div className="flex flex-wrap items-center gap-2">
        <Button
          variant={live ? 'primary' : 'secondary'}
          busy={busy}
          disabled={disabled || (manual && !cmcKey.trim())}
          onClick={() => void activate()}
        >
          {live ? 'Activate on live system' : 'Activate on test system'}
        </Button>
        {!disabled && (
          <button type="button" className="min-h-11 text-sm text-muted underline" onClick={() => setManual((m) => !m)}>
            {manual ? 'Ask KRA instead' : 'I already have a cmcKey'}
          </button>
        )}
      </div>
    </div>
  )
}

/** Pause sending (e.g. while KRA asks for a correction) and start again. */
function PauseButton({ setup: s }: { setup: Setup }) {
  const queryClient = useQueryClient()
  const [busy, setBusy] = useState(false)
  const paused = s.mode === 'OFF'
  const toggle = async () => {
    setBusy(true)
    try {
      queryClient.setQueryData(['etims', 'setup'], await setEtimsMode(paused ? s.activatedFor! : 'OFF'))
      await queryClient.invalidateQueries({ queryKey: ['etims', 'summary'] })
      toast.success(paused ? 'Sending to KRA again.' : 'Paused. Sales are kept and go when you resume.')
    } catch (e) {
      toast.error(e instanceof ApiError ? e.message : 'Could not do that.')
    } finally {
      setBusy(false)
    }
  }
  return (
    <Button variant="secondary" busy={busy} onClick={() => void toggle()}>
      {paused ? 'Resume sending' : 'Pause sending'}
    </Button>
  )
}
