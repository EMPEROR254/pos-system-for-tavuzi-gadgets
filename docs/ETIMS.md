# KRA eTIMS

eTIMS is KRA's electronic invoice system: every sale must be sent to KRA, which signs it; the
receipt prints KRA's signature and QR code. (iTax is where VAT returns are filed - KRA uses the
eTIMS invoices there.) Every sale here becomes an eTIMS invoice and every return a credit
note. They are queued with the sale (nothing is lost) and sent to KRA in the background every
30 seconds; while KRA or the internet is down they wait and are retried with growing gaps (1,
2, 5, 15, then every 30 minutes). The owner and manager see everything under **More → KRA
eTIMS**, including invoices KRA refused (with KRA's reason and a "Send again" button).

## Connecting (owner, once) - More → KRA eTIMS → "Connect to KRA"

1. On the KRA eTIMS portal (etims.kra.go.ke) the shop signs up with its KRA PIN and applies for
   an **OSCU** (online sales control unit) for its branch. KRA gives a **device serial number**.
   KRA also certifies the software on its test system (BS Codes does this part with KRA).
2. Type the KRA PIN, branch (`00` for the main shop), device serial and the default item class
   code, and press Save.
3. **Activate on test system**: the system asks KRA (`/initializer/selectInitInfo`) and KRA hands
   over the device's secret **cmcKey** - nobody types it. The screen then shows the business and
   branch names KRA has for the PIN. If KRA says the device was already activated, use
   "I already have a cmcKey" and type the key KRA gave earlier.
4. Make a test sale and see its invoice reach KRA ("At KRA") and the QR code on the receipt.
5. **Activate on live system** when KRA approves (change the device serial first if KRA gave a
   different one for live). Invoices that only reached the test system, or that it refused, are
   then sent again to the live system, and all products are registered again there - every real
   sale reaches the real KRA.

"Pause sending" stops sending (sales are kept) and "Resume sending" continues. A different PIN,
branch or device serial drops the cmcKey and pauses sending until the new device is activated.
The cmcKey is stored encrypted and never shown. Values saved on the screen win over `ETIMS_*`
in the settings file, which still work for servers set up that way.

## To confirm during KRA sandbox certification

The OSCU calls (`/initializer/selectInitInfo`, `/items/saveItems`, `/trnsSales/saveSales`), their
field names, the tax type letters (A exempt, B 16%, C zero-rated), payment type codes (01 cash,
05 card, 06 mobile money), the item code format and the receipt check link were built from
KRA's OSCU documentation as understood at build time and tested against a stand-in KRA server -
not against KRA itself. All KRA field names live in `etims/EtimsMapper.java` and
`etims/EtimsClient.java`, and the URLs in `etims/EtimsProperties.java`, so any correction KRA
asks for is made there.
