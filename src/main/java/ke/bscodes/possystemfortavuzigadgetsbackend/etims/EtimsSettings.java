package ke.bscodes.possystemfortavuzigadgetsbackend.etims;

import java.util.Map;
import ke.bscodes.possystemfortavuzigadgetsbackend.settings.SettingsStore;
import org.springframework.stereotype.Component;

/**
 * The KRA eTIMS settings in use right now: what the owner saved on the KRA eTIMS setup screen (PIN,
 * branch, device serial, the cmcKey KRA handed over on activation, test or live), on top of the
 * .env values (ETIMS_*). Read for every use, so activating or going live needs no restart.
 */
@Component
public class EtimsSettings {

  static final String MODE = "etims.mode";
  static final String TIN = "etims.tin";
  static final String BRANCH_ID = "etims.branch-id";
  static final String DEVICE_SERIAL = "etims.device-serial";
  static final String CMC_KEY = "etims.cmc-key";
  static final String ITEM_CLASS = "etims.default-item-class";

  /** Which KRA system the saved cmcKey belongs to (SANDBOX or PRODUCTION). */
  static final String ACTIVATED_FOR = "etims.activated-for";

  /** The business and branch names KRA has for the PIN, shown to confirm it is the right one. */
  static final String TAXPAYER_NAME = "etims.taxpayer-name";

  static final String BRANCH_NAME = "etims.branch-name";

  private final EtimsProperties fromFile;
  private final SettingsStore store;

  public EtimsSettings(EtimsProperties fromFile, SettingsStore store) {
    this.fromFile = fromFile;
    this.store = store;
  }

  public EtimsProperties current() {
    return merge(store.values("etims."));
  }

  /** The raw saved values (for the setup screen: activation details, names). */
  Map<String, String> saved() {
    return store.values("etims.");
  }

  EtimsProperties merge(Map<String, String> s) {
    return new EtimsProperties(
        s.containsKey(MODE) ? EtimsProperties.Mode.valueOf(s.get(MODE)) : fromFile.mode(),
        fromFile.baseUrl(),
        s.getOrDefault(TIN, fromFile.tin()),
        s.getOrDefault(BRANCH_ID, fromFile.branchId()),
        s.getOrDefault(DEVICE_SERIAL, fromFile.deviceSerial()),
        s.getOrDefault(CMC_KEY, fromFile.cmcKey()),
        s.getOrDefault(ITEM_CLASS, fromFile.defaultItemClass()),
        fromFile.dispatchEnabled());
  }
}
