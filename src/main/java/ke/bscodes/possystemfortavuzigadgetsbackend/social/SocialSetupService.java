package ke.bscodes.possystemfortavuzigadgetsbackend.social;

import jakarta.validation.constraints.Size;
import java.net.URI;
import ke.bscodes.possystemfortavuzigadgetsbackend.settings.SettingsStore;
import org.springframework.stereotype.Service;

/**
 * The one-time Social media setup. Facebook and TikTok only let a *registered app* sign people in,
 * so the shop (or BS Codes, once for all its clients) registers one app with each and pastes its
 * two keys here. After that the owner just presses "Log in with Facebook/TikTok": the account's
 * access tokens are fetched automatically (SocialLinkService) and never typed by anyone.
 */
@Service
public class SocialSetupService {

  /**
   * What the screen shows. Secrets are never sent back, only whether one is saved. The redirect
   * addresses and domain are what the owner pastes into the Facebook/TikTok developer pages.
   */
  public record SetupView(
      String publicUrl,
      String domain,
      String metaAppId,
      boolean metaSecretSaved,
      String metaRedirectUri,
      String tiktokClientKey,
      boolean tiktokSecretSaved,
      String tiktokRedirectUri) {}

  /** Empty secret = keep the saved one. */
  public record SetupRequest(
      @Size(max = 40) String metaAppId,
      @Size(max = 200) String metaAppSecret,
      @Size(max = 60) String tiktokClientKey,
      @Size(max = 200) String tiktokClientSecret) {}

  /** null problem = the keys work (or none are saved for that network). */
  public record SetupResult(SetupView setup, String metaProblem, String tiktokProblem) {}

  private final SocialSettings settings;
  private final SettingsStore store;
  private final MetaClient meta;
  private final TikTokClient tiktok;

  public SocialSetupService(
      SocialSettings settings, SettingsStore store, MetaClient meta, TikTokClient tiktok) {
    this.settings = settings;
    this.store = store;
    this.meta = meta;
    this.tiktok = tiktok;
  }

  public SetupView view() {
    SocialProperties p = settings.current();
    boolean hasUrl = p.hasPublicUrl();
    return new SetupView(
        hasUrl ? p.publicUrl() : null,
        hasUrl ? URI.create(p.publicUrl()).getHost() : null,
        p.metaAppId(),
        filled(p.metaAppSecret()),
        hasUrl ? p.redirectUri("meta") : null,
        p.tiktokClientKey(),
        filled(p.tiktokClientSecret()),
        hasUrl ? p.redirectUri("tiktok") : null);
  }

  /** Saves the keys, then asks Facebook and TikTok whether they accept them. */
  public SetupResult save(SetupRequest r, long userId) {
    store.put(SocialSettings.META_APP_ID, r.metaAppId(), false, userId);
    if (filled(r.metaAppSecret())) {
      store.put(SocialSettings.META_APP_SECRET, r.metaAppSecret(), true, userId);
    } else if (!filled(r.metaAppId())) {
      store.remove(SocialSettings.META_APP_SECRET);
    }
    store.put(SocialSettings.TIKTOK_CLIENT_KEY, r.tiktokClientKey(), false, userId);
    if (filled(r.tiktokClientSecret())) {
      store.put(SocialSettings.TIKTOK_CLIENT_SECRET, r.tiktokClientSecret(), true, userId);
    } else if (!filled(r.tiktokClientKey())) {
      store.remove(SocialSettings.TIKTOK_CLIENT_SECRET);
    }
    SocialProperties p = settings.current();
    String metaProblem =
        p.metaConfigured() ? meta.checkApp() : missing(p.metaAppId(), "App secret");
    String tiktokProblem =
        p.tiktokConfigured() ? tiktok.checkApp() : missing(p.tiktokClientKey(), "Client secret");
    return new SetupResult(view(), metaProblem, tiktokProblem);
  }

  /** An ID without its secret (or the other way round) can't work. */
  private static String missing(String id, String secretName) {
    return filled(id) ? "Paste the " + secretName + " too." : null;
  }

  private static boolean filled(String s) {
    return s != null && !s.isBlank();
  }
}
