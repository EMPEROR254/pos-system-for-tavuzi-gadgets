package ke.bscodes.possystemfortavuzigadgetsbackend.messages;

import java.time.LocalTime;
import java.util.Map;
import ke.bscodes.possystemfortavuzigadgetsbackend.settings.SettingsStore;
import org.springframework.stereotype.Component;

/**
 * The SMS settings in use right now: what the owner saved on the SMS setup screen, on top of the
 * .env values (AT_USERNAME, AT_API_KEY, ...). Read again for every use, so a new API key works at
 * once without a restart.
 */
@Component
public class SmsSettings {

  static final String USERNAME = "sms.username";
  static final String API_KEY = "sms.api-key";
  static final String SENDER_ID = "sms.sender-id";
  static final String SANDBOX = "sms.sandbox";
  static final String FOOTER = "sms.promo-footer";
  static final String QUIET_START = "sms.quiet-start";
  static final String QUIET_END = "sms.quiet-end";
  static final String CALLBACK_TOKEN = "sms.callback-token";

  private final SmsProperties fromFile;
  private final SettingsStore store;

  public SmsSettings(SmsProperties fromFile, SettingsStore store) {
    this.fromFile = fromFile;
    this.store = store;
  }

  public SmsProperties current() {
    Map<String, String> s = store.values("sms.");
    return new SmsProperties(
        s.getOrDefault(USERNAME, fromFile.username()),
        s.getOrDefault(API_KEY, fromFile.apiKey()),
        s.getOrDefault(SENDER_ID, fromFile.senderId()),
        s.containsKey(SANDBOX) ? Boolean.parseBoolean(s.get(SANDBOX)) : fromFile.sandbox(),
        s.getOrDefault(FOOTER, fromFile.promoFooter()),
        fromFile.dispatchEnabled(),
        // A token in the settings file wins: it is already typed into Africa's Talking.
        fromFile.callbacksEnabled() ? fromFile.callbackToken() : s.get(CALLBACK_TOKEN),
        s.containsKey(QUIET_START) ? LocalTime.parse(s.get(QUIET_START)) : fromFile.quietStart(),
        s.containsKey(QUIET_END) ? LocalTime.parse(s.get(QUIET_END)) : fromFile.quietEnd());
  }

  /** True when the username and key were saved on the screen (not only in the settings file). */
  boolean savedOnScreen() {
    return store.values(API_KEY).containsKey(API_KEY);
  }
}
