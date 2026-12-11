# SMS (receipts and promotions)

SMS go through **Africa's Talking**, the usual SMS gateway in Kenya. Until an account is set
up, every SMS is only written to the log (nothing leaves the shop) and the SMS screen says so.

## Setting it up (owner, once) - SMS screen → "SMS account"

1. Sign up at africastalking.com, create a team, then an app (e.g. "Tavuzi POS"), and top it up
   with M-Pesa.
2. In the app: **Settings → API Key** → Generate. The **username** is the app's username shown
   at the top of the app (not the email address).
3. Paste both on the SMS screen and press **Save and check**. The system asks Africa's Talking
   straight away: it shows the balance if the account works, or what is wrong.
   - **Sender ID** (optional): the shop's name on the SMS (max 11 letters). Request it in
     Africa's Talking (SMS → Sender IDs); leave it empty until it is approved.
   - **Test mode**: Africa's Talking's sandbox (username `sandbox`, a sandbox API key). SMS only
     appear in their simulator and nothing is charged.
4. **Send test** sends one SMS at once to any number and puts it in the SMS log (kind TEST).
5. Optional, needs the shop's internet address (see REMOTE_ACCESS.md): copy the three addresses
   the screen shows into Africa's Talking → **SMS → SMS Callback URLs** (Delivery Reports,
   Incoming Messages, Bulk SMS Opt Out). Then the SMS log shows which messages reached the
   phone, and customers who reply STOP stop getting promotions. The secret part of these
   addresses is made by the system - nobody has to invent one.

The API key is stored encrypted in the database and never sent back to the browser (the screen
only shows its last 4 characters). Values saved on the screen win over `AT_USERNAME`,
`AT_API_KEY`, `AT_SENDER_ID`, `AT_SANDBOX`, `SMS_PROMO_FOOTER`, `SMS_QUIET_START/END` and
`SMS_CALLBACK_TOKEN` in the settings file, which still work for servers set up that way.
"Remove account" goes back to the settings file.

## Rules

- Receipts go at any time; promotions only to customers who agreed, never in the quiet hours
  (default 20:00-08:00, Nairobi), and always end with the opt-out line.
- Failed SMS are tried 3 times, then shown as failed with a "Send again" button.
