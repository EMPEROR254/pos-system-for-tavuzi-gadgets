package ke.bscodes.possystemfortavuzigadgetsbackend.messages;

import java.time.Clock;
import java.util.List;
import ke.bscodes.possystemfortavuzigadgetsbackend.common.ApiException;
import ke.bscodes.possystemfortavuzigadgetsbackend.customers.CustomerService;
import ke.bscodes.possystemfortavuzigadgetsbackend.messages.SmsSetupDtos.CallbackUrls;
import ke.bscodes.possystemfortavuzigadgetsbackend.messages.SmsSetupDtos.SmsSetupRequest;
import ke.bscodes.possystemfortavuzigadgetsbackend.messages.SmsSetupDtos.SmsSetupResult;
import ke.bscodes.possystemfortavuzigadgetsbackend.messages.SmsSetupDtos.SmsSetupView;
import ke.bscodes.possystemfortavuzigadgetsbackend.messages.SmsSetupDtos.TestSmsResult;
import ke.bscodes.possystemfortavuzigadgetsbackend.receipts.ShopProperties;
import ke.bscodes.possystemfortavuzigadgetsbackend.settings.PublicAddress;
import ke.bscodes.possystemfortavuzigadgetsbackend.settings.SettingsStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

/**
 * The SMS setup screen: the owner pastes the Africa's Talking username and API key, we check them
 * with Africa's Talking straight away (and show the balance), and they can send themselves a test
 * SMS. The secret part of the callback addresses is made here, so nobody has to invent one.
 */
@Service
public class SmsSetupService {

  private static final int TOKEN_LENGTH = 32;
  private static final List<String> ACCOUNT_SETTINGS =
      List.of(
          SmsSettings.USERNAME, SmsSettings.API_KEY, SmsSettings.SENDER_ID, SmsSettings.SANDBOX);

  private final SmsSettings settings;
  private final SettingsStore store;
  private final PublicAddress address;
  private final SmsSender sender;
  private final SmsMessageRepository messages;
  private final ShopProperties shop;
  private final RestClient.Builder http;
  private final Clock clock;

  public SmsSetupService(
      SmsSettings settings,
      SettingsStore store,
      PublicAddress address,
      SmsSender sender,
      SmsMessageRepository messages,
      ShopProperties shop,
      RestClient.Builder http,
      Clock clock) {
    this.settings = settings;
    this.store = store;
    this.address = address;
    this.sender = sender;
    this.messages = messages;
    this.shop = shop;
    this.http = http;
    this.clock = clock;
  }

  public SmsSetupView view() {
    SmsProperties p = settings.current();
    boolean keySaved = p.apiKey() != null && !p.apiKey().isBlank();
    return new SmsSetupView(
        p.live(),
        p.sandbox(),
        p.username(),
        keySaved,
        keySaved ? SettingsStore.ending(p.apiKey()) : null,
        p.senderId(),
        p.promoFooter(),
        p.quietStart().toString(),
        p.quietEnd().toString(),
        settings.savedOnScreen(),
        callbacks(p));
  }

  /** Saves the account, then asks Africa's Talking whether it accepts it. */
  public SmsSetupResult save(SmsSetupRequest r, long userId) {
    boolean newKey = r.apiKey() != null && !r.apiKey().isBlank();
    String savedKey = settings.current().apiKey();
    if (!newKey && (savedKey == null || savedKey.isBlank())) {
      throw ApiException.badRequest("Paste the API key from Africa's Talking.");
    }
    if (r.quietStart().equals(r.quietEnd())) {
      throw ApiException.badRequest("The quiet hours must start and end at different times.");
    }
    store.put(SmsSettings.USERNAME, r.username(), false, userId);
    if (newKey) {
      store.put(SmsSettings.API_KEY, r.apiKey(), true, userId);
    }
    store.put(SmsSettings.SENDER_ID, r.senderId(), false, userId);
    store.put(SmsSettings.SANDBOX, String.valueOf(r.testMode()), false, userId);
    store.put(SmsSettings.FOOTER, r.promoFooter(), false, userId);
    store.put(SmsSettings.QUIET_START, r.quietStart(), false, userId);
    store.put(SmsSettings.QUIET_END, r.quietEnd(), false, userId);
    if (settings.current().callbackToken() == null) {
      store.put(SmsSettings.CALLBACK_TOKEN, store.randomToken(TOKEN_LENGTH), true, userId);
    }
    AfricasTalkingSmsSender.Check check =
        new AfricasTalkingSmsSender(http, settings.current()).check();
    return new SmsSetupResult(view(), check.ok(), check.balance(), check.problem());
  }

  /** Back to the settings file (usually: SMS only written to the log). */
  public SmsSetupView removeAccount() {
    ACCOUNT_SETTINGS.forEach(store::remove);
    return view();
  }

  /** Sends one SMS now (not through the queue) and keeps it in the SMS log as a TEST. */
  @Transactional
  public TestSmsResult sendTest(String rawPhone) {
    String phone = CustomerService.phone(rawPhone);
    String body = shop.name() + ": test SMS from the POS system. SMS is working.";
    SmsSender.Result result = sender.send(phone, body);
    SmsMessage m =
        new SmsMessage(phone, body, SmsMessage.Kind.TEST, null, null, null, clock.instant());
    m.recordAttempt(result, clock.instant());
    messages.save(m);
    return new TestSmsResult(result.sent(), settings.current().live(), result.error());
  }

  private CallbackUrls callbacks(SmsProperties p) {
    if (!address.isSet() || !p.callbacksEnabled()) {
      return null;
    }
    String base = address.url() + "/api/sms/callbacks/" + p.callbackToken();
    return new CallbackUrls(base + "/delivery", base + "/inbound", base + "/opt-out");
  }
}
