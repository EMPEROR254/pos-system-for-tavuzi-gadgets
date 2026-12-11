// Small pieces shared by the setup screens (SMS, social media, KRA eTIMS,
// remote access): a numbered step, a value with a Copy button, a status pill
// and an outside link that opens in a new tab.
import { useState, type ReactNode } from 'react'
import { Button } from './Button'

/** One numbered step of a setup guide; done steps get a tick. */
export function SetupStep({
  n,
  title,
  done,
  children,
}: {
  n: number
  title: string
  done?: boolean
  children: ReactNode
}) {
  return (
    <li className="flex gap-3">
      <span
        aria-hidden
        className={`flex size-7 shrink-0 items-center justify-center rounded-full text-sm font-semibold ${
          done ? 'bg-brand text-brand-foreground' : 'border border-border bg-background text-muted'
        }`}
      >
        {done ? '✓' : n}
      </span>
      <div className="min-w-0 flex-1 space-y-2 pb-1">
        <p className="font-medium">
          {title}
          {done && <span className="sr-only"> (done)</span>}
        </p>
        <div className="space-y-2 text-sm text-muted">{children}</div>
      </div>
    </li>
  )
}

/** A value to paste somewhere else (an address, a redirect URI) with a Copy button. */
export function CopyField({ label, value }: { label: string; value: string }) {
  const [copied, setCopied] = useState(false)
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(value)
      setCopied(true)
      setTimeout(() => setCopied(false), 1500)
    } catch {
      // No clipboard (plain-http page): the text can still be selected by hand.
    }
  }
  return (
    <div className="space-y-1">
      <p className="text-xs font-medium text-foreground">{label}</p>
      <div className="flex items-center gap-2">
        <code className="min-w-0 flex-1 select-all break-all rounded-lg border border-border bg-background px-2.5 py-2 text-xs text-foreground">
          {value}
        </code>
        <Button variant="secondary" className="shrink-0" onClick={() => void copy()} aria-label={`Copy ${label}`}>
          {copied ? 'Copied' : 'Copy'}
        </Button>
      </div>
    </div>
  )
}

export function StatusPill({ ok, children }: { ok: boolean; children: ReactNode }) {
  return (
    <span
      className={`inline-flex shrink-0 items-center rounded-full px-2.5 py-0.5 text-xs font-medium ${
        ok ? 'bg-brand-soft text-foreground' : 'bg-danger-soft text-danger'
      }`}
    >
      {children}
    </span>
  )
}

/** A link to another website (Africa's Talking, KRA, Facebook...), opened in a new tab. */
export function OutLink({ href, children }: { href: string; children: ReactNode }) {
  return (
    <a href={href} target="_blank" rel="noreferrer" className="font-medium text-brand hover:underline">
      {children} ↗
    </a>
  )
}
