package ke.bscodes.possystemfortavuzigadgetsbackend.etims;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import ke.bscodes.possystemfortavuzigadgetsbackend.common.ApiException;
import ke.bscodes.possystemfortavuzigadgetsbackend.etims.EtimsProperties.Mode;
import ke.bscodes.possystemfortavuzigadgetsbackend.settings.SettingsStore;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The KRA eTIMS setup screen, in the order the shop does it:
 *
 * <ol>
 *   <li>Type the KRA PIN, branch and the device serial number KRA gave for the shop's OSCU.
 *   <li>Activate on KRA's test system: KRA sends back the device's secret cmcKey - nobody types it.
 *   <li>Make a few sales, see them reach KRA, then activate on KRA's live system ("go live").
 * </ol>
 *
 * Going live sends again, to the live system, the invoices that only reached the test system, and
 * registers the products again there - every real sale must reach the real KRA.
 */
@Service
public class EtimsSetupService {

  public record SetupView(
      String mode,
      String tin,
      String branchId,
      String deviceSerial,
      boolean cmcKeySaved,
      String activatedFor,
      String taxpayerName,
      String branchName,
      String defaultItemClass,
      long testInvoices) {}

  public record DeviceRequest(
      @NotBlank(message = "Type the shop's KRA PIN.")
          @Pattern(regexp = "^[AP]\\d{9}[A-Z]$", message = "A KRA PIN looks like P051234567X.")
          String tin,
      @NotBlank(message = "Type the branch number (usually 00).")
          @Pattern(regexp = "^\\d{2}$", message = "Two digits, usually 00.")
          String branchId,
      @NotBlank(message = "Type the device serial number from KRA.")
          @Size(max = 40)
          @Pattern(regexp = "^[A-Za-z0-9-]+$", message = "Letters, digits and - only.")
          String deviceSerial,
      @NotBlank(message = "Type the item class code.")
          @Pattern(regexp = "^\\d{10}$", message = "A KRA item class code has 10 digits.")
          String defaultItemClass) {}

  /** cmcKey filled = KRA already gave it (activation was done before); otherwise ask KRA. */
  public record ActivateRequest(
      @NotNull(message = "Choose the test or the live system.") Mode environment,
      @Size(max = 200) String cmcKey) {}

  public record ModeRequest(@NotNull Mode mode) {}

  /** message: what happened, for the screen (e.g. how many invoices go again to live KRA). */
  public record ActivateResult(SetupView setup, String message) {}

  private static final List<String> DEVICE_SETTINGS =
      List.of(
          EtimsSettings.CMC_KEY,
          EtimsSettings.ACTIVATED_FOR,
          EtimsSettings.TAXPAYER_NAME,
          EtimsSettings.BRANCH_NAME);

  private final EtimsSettings settings;
  private final SettingsStore store;
  private final EtimsClient client;
  private final JdbcClient jdbc;
  private final Clock clock;

  public EtimsSetupService(
      EtimsSettings settings,
      SettingsStore store,
      EtimsClient client,
      JdbcClient jdbc,
      Clock clock) {
    this.settings = settings;
    this.store = store;
    this.client = client;
    this.jdbc = jdbc;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public SetupView view() {
    Map<String, String> saved = settings.saved();
    EtimsProperties p = settings.merge(saved);
    long testInvoices =
        jdbc.sql("select count(*) from etims_invoices where kra_environment = 'SANDBOX'")
            .query(Long.class)
            .single();
    return new SetupView(
        p.mode().name(),
        p.tin(),
        p.branchId(),
        p.deviceSerial(),
        p.cmcKey() != null && !p.cmcKey().isBlank(),
        saved.get(EtimsSettings.ACTIVATED_FOR),
        saved.get(EtimsSettings.TAXPAYER_NAME),
        saved.get(EtimsSettings.BRANCH_NAME),
        p.defaultItemClass(),
        testInvoices);
  }

  /**
   * Step 1. A different PIN, branch or device makes the saved cmcKey useless (it belongs to the old
   * device), so it is dropped and sending pauses until the new device is activated.
   */
  @Transactional
  public SetupView saveDevice(DeviceRequest r, long userId) {
    EtimsProperties before = settings.current();
    boolean otherDevice =
        !Objects.equals(before.tin(), r.tin())
            || !Objects.equals(before.branchId(), r.branchId())
            || !Objects.equals(before.deviceSerial(), r.deviceSerial());
    store.put(EtimsSettings.TIN, r.tin(), false, userId);
    store.put(EtimsSettings.BRANCH_ID, r.branchId(), false, userId);
    store.put(EtimsSettings.DEVICE_SERIAL, r.deviceSerial(), false, userId);
    store.put(EtimsSettings.ITEM_CLASS, r.defaultItemClass(), false, userId);
    if (otherDevice) {
      DEVICE_SETTINGS.forEach(store::remove);
      store.put(EtimsSettings.MODE, Mode.OFF.name(), false, userId);
    }
    return view();
  }

  /** Steps 2 and 3: activate the device on KRA's test or live system and start sending there. */
  @Transactional
  public ActivateResult activate(ActivateRequest r, long userId) {
    if (r.environment() == Mode.OFF) {
      throw ApiException.badRequest("Choose the test or the live system.");
    }
    EtimsProperties p = settings.current();
    if (blank(p.tin()) || blank(p.deviceSerial())) {
      throw ApiException.badRequest("Save the KRA PIN and the device serial number first.");
    }
    if (!blank(r.cmcKey())) {
      store.put(EtimsSettings.CMC_KEY, r.cmcKey(), true, userId);
      store.remove(EtimsSettings.TAXPAYER_NAME);
      store.remove(EtimsSettings.BRANCH_NAME);
    } else {
      EtimsClient.Activation a = askKra(p.withMode(r.environment()));
      store.put(EtimsSettings.CMC_KEY, a.cmcKey(), true, userId);
      store.put(EtimsSettings.TAXPAYER_NAME, a.taxpayerName(), false, userId);
      store.put(EtimsSettings.BRANCH_NAME, a.branchName(), false, userId);
    }
    store.put(EtimsSettings.ACTIVATED_FOR, r.environment().name(), false, userId);
    store.put(EtimsSettings.MODE, r.environment().name(), false, userId);
    // The products must be registered on this KRA system before its first invoice.
    jdbc.sql("update products set etims_registered_at = null").update();
    String message =
        r.environment() == Mode.PRODUCTION
            ? goLive()
            : "Connected to KRA's test system. Make a sale and watch it reach KRA below.";
    return new ActivateResult(view(), message);
  }

  /** Pause (OFF) or start sending again on the system the device was activated for. */
  @Transactional
  public SetupView setMode(Mode mode, long userId) {
    if (mode != Mode.OFF) {
      EtimsProperties p = settings.current();
      String activatedFor = settings.saved().get(EtimsSettings.ACTIVATED_FOR);
      if (blank(p.cmcKey())) {
        throw ApiException.conflict("Activate the device first.");
      }
      // A cmcKey from .env has no recorded system: trust the owner's choice.
      if (activatedFor != null && !activatedFor.equals(mode.name())) {
        throw ApiException.conflict(
            mode == Mode.PRODUCTION
                ? "To go live, activate the device on KRA's live system (step 3)."
                : "The device is activated on KRA's live system; it can't go back to testing.");
      }
    }
    store.put(EtimsSettings.MODE, mode.name(), false, userId);
    return view();
  }

  private EtimsClient.Activation askKra(EtimsProperties p) {
    try {
      return client.activate(p);
    } catch (EtimsClient.Unreachable e) {
      throw new ApiException(
          HttpStatus.SERVICE_UNAVAILABLE,
          "Could not reach KRA. Check the internet and try again in a few minutes.");
    } catch (EtimsClient.Rejected e) {
      throw ApiException.badRequest(
          e.getMessage()
              + ". Check the PIN, branch and device serial. If KRA says the device is already"
              + " activated, type the cmcKey KRA gave you under \"I already have a cmcKey\".");
    }
  }

  /** Invoices that only reached the test system (or that it refused) go to live KRA now. */
  private String goLive() {
    int again =
        jdbc.sql(
                """
                update etims_invoices
                   set status = 'PENDING', attempts = 0, next_attempt_at = :now, last_error = null,
                       sent_at = null, scu_receipt_no = null, total_receipt_no = null,
                       internal_data = null, receipt_signature = null, scu_id = null,
                       mrc_no = null, scu_date = null, kra_environment = null
                 where kra_environment = 'SANDBOX' or status = 'REJECTED'
                """)
            .param("now", java.sql.Timestamp.from(clock.instant()))
            .update();
    return again == 0
        ? "Live with KRA: every new sale now goes to KRA."
        : "Live with KRA. "
            + again
            + " invoices made while testing are being sent to the live KRA system now.";
  }

  private static boolean blank(String s) {
    return s == null || s.isBlank();
  }
}
