package ke.bscodes.possystemfortavuzigadgetsbackend.etims;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Talks to KRA's eTIMS OSCU API. Every call sends the shop's tin, branch id and cmcKey as headers
 * and gets back {resultCd, resultMsg, data}; resultCd "000" means success. Network problems throw
 * Unreachable (try again later); anything else KRA says no to throws Rejected.
 */
@Component
public class EtimsClient {

  /** KRA's signature for an invoice - printed on the receipt. */
  public record Signed(
      Long receiptNo,
      Long totalReceiptNo,
      String internalData,
      String signature,
      String scuId,
      String mrcNo,
      String scuDate) {}

  /** What KRA returns when the device is activated: the secret cmcKey and the names it has. */
  public record Activation(String cmcKey, String taxpayerName, String branchName) {}

  public static class Unreachable extends RuntimeException {
    public Unreachable(String message) {
      super(message);
    }
  }

  public static class Rejected extends RuntimeException {
    private final String code;

    public Rejected(String message) {
      this(null, message);
    }

    public Rejected(String code, String message) {
      super(message);
      this.code = code;
    }

    /** KRA's resultCd, when KRA answered (e.g. "902" = this device is already activated). */
    public String code() {
      return code;
    }
  }

  static final String OK = "000";

  private final RestClient.Builder builder;
  private final EtimsSettings settings;

  public EtimsClient(RestClient.Builder builder, EtimsSettings settings) {
    // KRA can be slow; a stuck call must not hold the dispatcher for ever.
    SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
    timeouts.setConnectTimeout(Duration.ofSeconds(15));
    timeouts.setReadTimeout(Duration.ofSeconds(60));
    this.builder = builder.clone().requestFactory(timeouts);
    this.settings = settings;
  }

  /**
   * Activates the shop's eTIMS device (POST /initializer/selectInitInfo with the PIN, branch and
   * device serial KRA registered). KRA answers with the device's secret cmcKey, so nobody has to
   * copy it by hand. KRA only hands it out once per device.
   */
  public Activation activate(EtimsProperties props) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("tin", props.tin());
    body.put("bhfId", props.branchId());
    body.put("dvcSrlNo", props.deviceSerial());
    JsonNode info =
        call(props, "/initializer/selectInitInfo", body, false).path("data").path("info");
    String cmcKey = info.path("cmcKey").asText(null);
    if (cmcKey == null || cmcKey.isBlank()) {
      throw new Rejected("KRA activated the device but sent no cmcKey.");
    }
    return new Activation(
        cmcKey, info.path("taxprNm").asText(null), info.path("bhfNm").asText(null));
  }

  /** Registers (or updates) a product with KRA: POST /items/saveItems. */
  public void saveItem(Map<String, Object> item) {
    call(settings.current(), "/items/saveItems", item, true);
  }

  /** Sends a sale or credit note and returns KRA's signature: POST /trnsSales/saveSales. */
  public Signed saveSale(Map<String, Object> invoice) {
    JsonNode data = call(settings.current(), "/trnsSales/saveSales", invoice, true).path("data");
    return new Signed(
        data.hasNonNull("curRcptNo") ? data.path("curRcptNo").asLong() : null,
        data.hasNonNull("totRcptNo") ? data.path("totRcptNo").asLong() : null,
        data.path("intrlData").asText(null),
        data.path("rcptSign").asText(null),
        data.path("sdcId").asText(null),
        data.path("mrcNo").asText(null),
        data.path("vsdcRcptPbctDate").asText(data.path("sdcDateTime").asText(null)));
  }

  private JsonNode call(
      EtimsProperties props, String path, Map<String, Object> body, boolean withCmcKey) {
    JsonNode reply;
    try {
      reply =
          builder
              .clone()
              .baseUrl(props.apiUrl())
              .build()
              .post()
              .uri(path)
              .contentType(MediaType.APPLICATION_JSON)
              .headers(
                  h -> {
                    h.set("tin", props.tin());
                    h.set("bhfId", props.branchId());
                    if (withCmcKey) {
                      h.set("cmcKey", props.cmcKey());
                    }
                  })
              .body(body)
              .retrieve()
              .onStatus(
                  s -> s.is4xxClientError(),
                  (req, res) -> {
                    throw new Rejected(
                        "KRA refused the request (HTTP " + res.getStatusCode().value() + ")");
                  })
              .body(JsonNode.class);
    } catch (Rejected e) {
      throw e;
    } catch (RestClientException e) {
      throw new Unreachable("Could not reach KRA eTIMS: " + e.getMessage());
    }
    if (reply == null) {
      throw new Unreachable("KRA eTIMS sent an empty reply");
    }
    String code = reply.path("resultCd").asText("");
    if (!OK.equals(code)) {
      throw new Rejected(
          code, "KRA eTIMS " + code + ": " + reply.path("resultMsg").asText("rejected"));
    }
    return reply;
  }
}
