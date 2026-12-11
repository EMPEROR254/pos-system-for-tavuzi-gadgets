// SMS (owner and manager): set up the SMS account (owner), send or schedule a
// promotion to customers who agreed to receive them, see how promotions did,
// read replies, and see every SMS sent (receipts and promotions) with its
// delivery status.
import { useQuery } from '@tanstack/react-query'
import { smsAccount } from '../../services/messages'
import { useSession } from '../../services/session'
import { can } from '../../utils/permissions'
import { CampaignResults, Replies } from './CampaignResults'
import { MessageLog } from './MessageLog'
import { PromotionForm } from './PromotionForm'
import { SmsSetup } from './SmsSetup'

export default function MessagesPage() {
  const user = useSession((s) => s.user)
  const account = useQuery({ queryKey: ['messages', 'account'], queryFn: smsAccount, staleTime: 60_000 })

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <h1 className="text-2xl font-semibold tracking-tight">SMS messages</h1>
        {account.data?.live && (
          <p className="text-sm text-muted">SMS account balance: {account.data.balance ?? 'unknown'}</p>
        )}
      </div>
      <SmsSetup canManage={can(user, 'MANAGE_SETTINGS')} />
      <PromotionForm quietHours={account.data?.quietHours} />
      <div className="grid gap-5 lg:grid-cols-2">
        <CampaignResults />
        <Replies />
      </div>
      <MessageLog />
    </div>
  )
}
