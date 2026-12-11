package ke.bscodes.possystemfortavuzigadgetsbackend.social;

import java.util.Map;
import ke.bscodes.possystemfortavuzigadgetsbackend.settings.PublicAddress;
import ke.bscodes.possystemfortavuzigadgetsbackend.settings.SettingsStore;
import org.springframework.stereotype.Component;

/**
 * The social media settings in use right now: the Facebook and TikTok app keys saved on the Social
 * media setup screen and the shop's address from Remote access, on top of the .env values
 * (META_APP_ID, TIKTOK_CLIENT_KEY, APP_PUBLIC_URL...). Read for every use: no restart needed.
 */
@Component
public class SocialSettings {

  static final String META_APP_ID = "social.meta-app-id";
  static final String META_APP_SECRET = "social.meta-app-secret";
  static final String TIKTOK_CLIENT_KEY = "social.tiktok-client-key";
  static final String TIKTOK_CLIENT_SECRET = "social.tiktok-client-secret";

  private final SocialProperties fromFile;
  private final SettingsStore store;
  private final PublicAddress address;

  public SocialSettings(SocialProperties fromFile, SettingsStore store, PublicAddress address) {
    this.fromFile = fromFile;
    this.store = store;
    this.address = address;
  }

  public SocialProperties current() {
    Map<String, String> s = store.values("social.");
    return new SocialProperties(
        address.url(),
        fromFile.tokenKey(),
        s.getOrDefault(META_APP_ID, fromFile.metaAppId()),
        s.getOrDefault(META_APP_SECRET, fromFile.metaAppSecret()),
        fromFile.metaGraphUrl(),
        fromFile.metaDialogUrl(),
        s.getOrDefault(TIKTOK_CLIENT_KEY, fromFile.tiktokClientKey()),
        s.getOrDefault(TIKTOK_CLIENT_SECRET, fromFile.tiktokClientSecret()),
        fromFile.tiktokApiUrl(),
        fromFile.tiktokAuthUrl(),
        fromFile.dispatchEnabled());
  }
}
