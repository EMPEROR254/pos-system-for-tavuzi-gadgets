# Remote access (the owner's phone, from anywhere)

In the shop, phones on the Wi-Fi open `http://<pc-address>:<port>/` (More → Remote access
shows the addresses with QR codes). Away from the shop the system is reached through a free
**Cloudflare Tunnel**:

- `cloudflared` runs on the shop PC as a Windows service and connects *out* to Cloudflare, so
  nothing is opened on the router and it works on any internet connection (also mobile/home
  internet without a fixed IP). It starts with the PC.
- The shop gets a fixed **https** address such as `https://pos.tavuzi.co.ke`. That same address is
  what Facebook/TikTok (social media), Africa's Talking (SMS reports) and M-Pesa call back to.

## Setting it up (once) - More → Remote access shows these steps

1. Buy a domain (e.g. `tavuzi.co.ke`) and add it to a free Cloudflare account (change the
   domain's nameservers at the registrar to Cloudflare's).
2. Cloudflare → **Zero Trust → Networks → Tunnels → Create a tunnel** (Cloudflared). Copy the
   install command it shows. Add a public hostname (e.g. `pos` . `tavuzi.co.ke`) with service
   `HTTP` → `localhost:<port>` (the screen shows the exact value).
3. On the shop PC: Start menu → **Set up remote access (POS System for Tavuzi Gadgets)**, paste
   the command, press Enter. (Asks for administrator rights.)
4. In the system: More → Remote access → type `https://pos.tavuzi.co.ke` → **Save and check**.
5. On the phone: open the address (scan the QR code), sign in, Chrome menu → **Add to Home
   screen**.

The shop PC must be on and online. Everyone signs in with their own account and password, as in
the shop; wrong passwords lock an account for 15 minutes.

Without a domain, Tailscale (free, an app on the PC and the phone) is an alternative for the
owner alone, but it gives no public address for SMS/social media callbacks.
