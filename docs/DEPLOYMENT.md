# Deployment - Spring Boot service

## Option A: VPS with Docker (recommended)

1. Create a VPS (Ubuntu 24.04, 2 GB RAM minimum for Java + PostgreSQL).
2. Install Docker: `curl -fsSL https://get.docker.com | sh`.
3. Copy the project (or `git clone`) to `/opt/app`, then `cp .env.example .env`
   and fill in real values (database password, JWT secret, M-Pesa keys).
   On the first start the app creates the owner account from `OWNER_USERNAME` /
   `OWNER_PASSWORD`; sign in, change that password under "My account", then add
   staff under "Staff". Set `COOKIE_SECURE=true` only when the site runs on HTTPS.
   Receipts print the `SHOP_*` values (till and paybill numbers, KRA PIN, return
   policy); set `PRINTER_HOST` once a network thermal printer is installed,
   otherwise staff print receipts from the browser. The printer can also be set
   on the Hardware screen (see docs/HARDWARE.md for what to buy).
   The integrations are set up by the owner **on their screens**, no file editing needed
   (the `.env` values below still work and are used when nothing is saved on a screen):
   - the shop's public https address: More → Remote access (docs/REMOTE_ACCESS.md;
     `APP_PUBLIC_URL`);
   - SMS: SMS screen → SMS account (docs/SMS.md; `AT_*`, `SMS_*`). Without an account,
     SMS are only logged;
   - social media: Social media → Set up (docs/SOCIAL_MEDIA.md; `META_*`, `TIKTOK_*`);
   - KRA eTIMS: More → KRA eTIMS → Connect to KRA (docs/ETIMS.md; `ETIMS_*`). It stays
     `OFF` (invoices are kept, not sent) until the device is activated.
   Secrets typed on the screens are stored encrypted with `SOCIAL_TOKEN_KEY` (or
   `JWT_SECRET` when that is not set).
4. `docker compose up -d --build`.
5. Put Nginx or Caddy in front for HTTPS (Caddy gets certificates automatically):
   `app.example.co.ke { reverse_proxy localhost:8080 }`.
6. M-Pesa callbacks need a public HTTPS URL - set it in `.env`.

## Backups

- Daily database dump: `docker compose exec -T db pg_dump -U app app | gzip > /backup/app-$(date +%F).sql.gz`
  from cron, and copy dumps off the server (e.g. to object storage).
- Test a restore at least once before go-live.

## Updates

`git pull && docker compose up -d --build`. Flyway applies new migrations on start.

## Option B: on-premise computer

For shops without reliable internet, run the same `docker compose` on a
computer in the shop; provide a UPS and an automatic daily backup to USB/cloud.
