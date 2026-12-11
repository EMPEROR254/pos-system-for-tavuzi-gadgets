package ke.bscodes.possystemfortavuzigadgetsbackend.settings;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * The shop's public https address (e.g. https://pos.tavuzi.co.ke), set on the Remote access screen
 * or as APP_PUBLIC_URL. The owner opens the system there from anywhere; Facebook, TikTok and
 * Africa's Talking call back to it. Empty until remote access is set up.
 */
@Service
public class PublicAddress {

  static final String SETTING = "app.public-url";

  private final SettingsStore store;
  private final String fromFile;

  public PublicAddress(SettingsStore store, @Value("${app.social.public-url:}") String fromFile) {
    this.store = store;
    this.fromFile = fromFile;
  }

  /** The address without a trailing slash, or "" when none is set. */
  public String url() {
    String saved = store.values(SETTING).get(SETTING);
    return clean(saved != null ? saved : fromFile);
  }

  public boolean isSet() {
    return !url().isBlank();
  }

  /** True when the address was typed on the Remote access screen (not in the settings file). */
  boolean savedOnScreen() {
    return store.values(SETTING).containsKey(SETTING);
  }

  static String clean(String url) {
    return url == null ? "" : url.trim().replaceAll("/+$", "");
  }
}
