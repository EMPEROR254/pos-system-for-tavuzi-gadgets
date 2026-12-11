package ke.bscodes.possystemfortavuzigadgetsbackend.settings;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads and saves the settings typed on the setup screens. Secret values (API keys, KRA's cmcKey)
 * are encrypted with TokenCipher and never sent back to the browser - the screens only learn
 * whether one is saved. Each feature (SmsSettings, SocialSettings, EtimsSettings) puts these on top
 * of its .env values, so a value saved on a screen wins and works without a restart.
 */
@Service
public class SettingsStore {

  private static final Logger log = LoggerFactory.getLogger(SettingsStore.class);
  private static final String LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

  private final AppSettingRepository settings;
  private final TokenCipher cipher;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  public SettingsStore(AppSettingRepository settings, TokenCipher cipher, Clock clock) {
    this.settings = settings;
    this.cipher = cipher;
    this.clock = clock;
  }

  /** Every saved setting whose name starts with prefix (e.g. "sms."), secrets decrypted. */
  @Transactional(readOnly = true)
  public Map<String, String> values(String prefix) {
    Map<String, String> out = new HashMap<>();
    for (AppSetting s : settings.findByNameStartingWith(prefix)) {
      if (!s.isSecret()) {
        out.put(s.getName(), s.getValue());
        continue;
      }
      try {
        out.put(s.getName(), cipher.decrypt(s.getValue()));
      } catch (IllegalStateException e) {
        // Encrypted with another key (SOCIAL_TOKEN_KEY changed): behave as if it was never saved.
        log.warn("Setting {} can't be decrypted; it must be entered again", s.getName());
      }
    }
    return out;
  }

  /** Saves a value; an empty value removes the setting (the .env value applies again). */
  @Transactional
  public void put(String name, String value, boolean secret, Long userId) {
    if (value == null || value.isBlank()) {
      settings.deleteById(name);
      return;
    }
    AppSetting s = settings.findById(name).orElseGet(() -> new AppSetting(name));
    String trimmed = value.trim();
    s.update(secret ? cipher.encrypt(trimmed) : trimmed, secret, userId, clock.instant());
    settings.save(s);
  }

  @Transactional
  public void remove(String name) {
    settings.deleteById(name);
  }

  /** Letters and digits only, so it is safe in a URL (e.g. the SMS callback addresses). */
  public String randomToken(int length) {
    StringBuilder s = new StringBuilder(length);
    for (int i = 0; i < length; i++) {
      s.append(LETTERS.charAt(random.nextInt(LETTERS.length())));
    }
    return s.toString();
  }

  /** "…a1b2": enough for the owner to recognise a saved key without showing it. */
  public static String ending(String secret) {
    if (secret == null || secret.length() < 8) {
      return null;
    }
    return "…" + secret.substring(secret.length() - 4);
  }
}
