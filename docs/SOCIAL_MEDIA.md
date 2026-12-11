# Social media posts

Under **More → Social media** the owner links the shop's accounts, and the
owner or a manager writes a post (headline, description, one picture) and
posts it to the chosen accounts with one button. Posts are sent in the
background; the list shows for each account whether it was posted, is still
being sent, or failed (with the network's reason and a "Try again" button).

| Account | How it works |
|---|---|
| Facebook Page | Posted as a photo post on the Page. |
| Instagram (business) | Linked together with the Facebook Page it is connected to. Instagram fetches the picture from the shop's public address. Pictures must be between 4:5 (portrait) and 1.91:1 (landscape); the screen warns before posting. |
| TikTok | The photo goes to the account's TikTok **inbox**; open TikTok, add a sound and publish. TikTok only allows direct publishing for apps that passed its audit. |
| WhatsApp | WhatsApp has **no API for posting** to Status or Channels. "WhatsApp" opens the phone's share sheet with the picture and text (choose WhatsApp → My status or a chat). The saved business number adds an "Order on WhatsApp" link to posts. On a laptop WhatsApp opens with the text only. |

Pictures are turned into JPEGs of at most 1080 px (what the networks expect).

## Why there are app keys at all

Linking an account *is* a login: the owner presses **Log in with Facebook** (or TikTok), logs
in on Facebook's own page and agrees, and the system fetches the account's access tokens
automatically (Page tokens that don't expire; TikTok's are refreshed by themselves). Nobody
copies tokens.

But Facebook and TikTok only offer that login to a **registered app**, identified by an app ID
and secret. Those can't be fetched by logging in - someone has to register the app once. That is
the "Set up (one time)" panel on the Social media screen. (BS Codes could register one app for
all its clients, adding each shop's address to it, so a shop never sees this step.)

## Setting it up (owner, once) - Social media → "Set up (one time)"

1. The shop needs its internet address first (More → Remote access, see REMOTE_ACCESS.md).
2. **Facebook and Instagram:** on developers.facebook.com create a *Business* app and add
   *Facebook Login for Business*. Paste the Redirect URI and App domain the panel shows (each
   has a Copy button), then paste the App ID and App secret into the panel and press **Save and
   check keys** - the system asks Facebook whether the keys are right. While the app stays in
   development mode, the Facebook account that created it can link the Page without Meta's App
   Review. The permissions used are `pages_show_list, pages_read_engagement, pages_manage_posts,
   business_management, instagram_basic, instagram_content_publish`.
3. **TikTok:** on developers.tiktok.com create an app with *Login Kit* and the *Content Posting
   API* (scopes `user.info.basic, video.upload`), paste the Redirect URI, verify the domain
   (TikTok only fetches pictures from verified domains), then paste the Client key and secret
   and press **Save and check keys**. Until TikTok reviews the app, add the shop's TikTok account
   as a target user in the app's Sandbox.
4. Press **Log in with Facebook** / **Log in with TikTok** on the accounts below.

App secrets and access tokens are stored encrypted (with `SOCIAL_TOKEN_KEY`, or `JWT_SECRET`
when that is not set). If that key is ever changed, paste the app secrets and link the accounts
again. Keys saved on the screen win over `META_APP_ID/SECRET`, `TIKTOK_CLIENT_KEY/SECRET` and
`APP_PUBLIC_URL` in the settings file.

## To confirm with the real services

The Graph API and TikTok calls follow their documentation and were tested
against a stand-in server, not against Facebook, Instagram or TikTok
themselves. The URLs live in `application.yml` (`app.social.*`) and the calls
in `social/MetaClient.java` and `social/TikTokClient.java`.
