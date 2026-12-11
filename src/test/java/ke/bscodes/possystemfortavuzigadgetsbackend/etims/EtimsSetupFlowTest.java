package ke.bscodes.possystemfortavuzigadgetsbackend.etims;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import ke.bscodes.possystemfortavuzigadgetsbackend.ApiTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Setting up KRA eTIMS from the screen against a fake KRA: save the device, activate on the test
 * system (KRA hands over the cmcKey), sell, then go live - the test invoices go again to live KRA.
 */
class EtimsSetupFlowTest extends ApiTest {

  static final FakeKra KRA = new FakeKra();

  @DynamicPropertySource
  static void etims(DynamicPropertyRegistry registry) {
    registry.add("app.etims.mode", () -> "OFF");
    registry.add("app.etims.base-url", KRA::url);
  }

  @Autowired private EtimsService etims;
  @Autowired private JdbcClient jdbc;

  private String owner;

  @BeforeEach
  void setUp() throws Exception {
    KRA.mode = "ok";
    KRA.requests.clear();
    owner = owner();
  }

  /** Settings live in the shared test database: don't leave them for other test classes. */
  @AfterEach
  void forgetSettings() {
    jdbc.sql("delete from app_settings where name like 'etims.%'").update();
  }

  private void sendDue() {
    etims.due().forEach(etims::send);
  }

  private void sell() throws Exception {
    JsonNode p = createProduct(owner, "Cable " + SEQ.incrementAndGet(), "NONE", 500, null);
    post(
            owner,
            "/api/sales",
            cashSale(
                p.path("id").asLong(), p.path("units").get(0).path("id").asLong(), 1, 500, null))
        .andExpect(status().isCreated());
  }

  private Map<String, Object> device() {
    return Map.of(
        "tin", "P051234567X",
        "branchId", "00",
        "deviceSerial", "KRA-OSCU-1",
        "defaultItemClass", "4321150000");
  }

  @Test
  void activateTestThenGoLive() throws Exception {
    put(owner, "/api/etims/setup/device", device())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.mode").value("OFF"))
        .andExpect(jsonPath("$.cmcKeySaved").value(false));

    sell();
    sendDue();
    assertThat(KRA.to("saveSales")).isEmpty(); // still OFF: kept, not sent

    post(owner, "/api/etims/setup/activate", Map.of("environment", "SANDBOX"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.setup.mode").value("SANDBOX"))
        .andExpect(jsonPath("$.setup.cmcKeySaved").value(true))
        .andExpect(jsonPath("$.setup.taxpayerName").value("TAVUZI GADGETS"));
    FakeKra.Request init = KRA.to("selectInitInfo").getFirst();
    assertThat(init.body().path("dvcSrlNo").asText()).isEqualTo("KRA-OSCU-1");

    sendDue();
    assertThat(KRA.to("saveSales")).isNotEmpty();
    assertThat(KRA.to("saveSales").getFirst().cmcKey()).isEqualTo("activated-cmc-key");
    long testInvoices = body(get(owner, "/api/etims/setup")).path("testInvoices").asLong();
    assertThat(testInvoices).isPositive();

    // Live: a cmcKey KRA gave earlier can be typed in; the test invoices go again, to live KRA.
    KRA.requests.clear();
    JsonNode live =
        body(
            post(
                    owner,
                    "/api/etims/setup/activate",
                    Map.of("environment", "PRODUCTION", "cmcKey", "live-cmc-key"))
                .andExpect(status().isOk()));
    assertThat(live.path("setup").path("mode").asText()).isEqualTo("PRODUCTION");
    assertThat(live.path("message").asText()).contains("live KRA");
    sendDue();
    assertThat(KRA.to("saveItems")).isNotEmpty(); // products registered again on the live system
    assertThat(KRA.to("saveSales")).hasSizeGreaterThanOrEqualTo((int) testInvoices);
    assertThat(KRA.to("saveSales").getFirst().cmcKey()).isEqualTo("live-cmc-key");
    get(owner, "/api/etims/setup").andExpect(jsonPath("$.testInvoices").value(0));

    // Live can't go back to the test system; pausing is fine.
    put(owner, "/api/etims/setup/mode", Map.of("mode", "SANDBOX")).andExpect(status().isConflict());
    put(owner, "/api/etims/setup/mode", Map.of("mode", "OFF"))
        .andExpect(jsonPath("$.mode").value("OFF"));
  }

  @Test
  void aWrongPinIsRefusedAndOnlyTheOwnerChangesTheSetup() throws Exception {
    put(owner, "/api/etims/setup/device", Map.of("tin", "12345", "branchId", "0"))
        .andExpect(status().isBadRequest());
    String manager = newUser("MANAGER");
    get(manager, "/api/etims/setup").andExpect(status().isOk());
    put(manager, "/api/etims/setup/device", device()).andExpect(status().isForbidden());
    post(manager, "/api/etims/setup/activate", Map.of("environment", "SANDBOX"))
        .andExpect(status().isForbidden());
  }
}
