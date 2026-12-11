package ke.bscodes.possystemfortavuzigadgetsbackend.settings;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import ke.bscodes.possystemfortavuzigadgetsbackend.common.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Remote access: the owner opens the system on their phone away from the shop. The shop PC runs a
 * Cloudflare Tunnel (set up by "Set up remote access" from the Start menu - see
 * installer/windows/remote-access.ps1), which gives it a fixed https address without opening the
 * router. Here the owner saves that address, checks it works, and gets the in-shop Wi-Fi addresses.
 */
@Service
public class RemoteAccessService {

  /** localService: what the tunnel forwards to (typed into Cloudflare as the service). */
  public record View(
      String publicUrl, boolean savedOnScreen, List<String> shopUrls, String localService) {}

  public record Check(boolean ok, String message) {}

  private final PublicAddress address;
  private final SettingsStore store;
  private final int port;
  private final RestClient http;

  public RemoteAccessService(
      PublicAddress address,
      SettingsStore store,
      RestClient.Builder builder,
      @Value("${server.port:8080}") int port) {
    this.address = address;
    this.store = store;
    this.port = port;
    SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
    timeouts.setConnectTimeout(Duration.ofSeconds(10));
    timeouts.setReadTimeout(Duration.ofSeconds(15));
    this.http = builder.clone().requestFactory(timeouts).build();
  }

  public View view() {
    String url = address.url();
    return new View(
        url.isBlank() ? null : url, address.savedOnScreen(), shopUrls(), "http://localhost:" + port);
  }

  /** Saves the address (empty = remove it). Only https: phones refuse logins on plain http. */
  public View save(String url, long userId) {
    String clean = PublicAddress.clean(url);
    if (!clean.isEmpty()) {
      validate(clean);
    }
    store.put(PublicAddress.SETTING, clean, false, userId);
    return view();
  }

  /** Calls our own /api/status through the public address, the way a phone would. */
  public Check check() {
    String url = address.url();
    if (url.isBlank()) {
      return new Check(false, "Save the shop's internet address first.");
    }
    try {
      String body = http.get().uri(url + "/api/status").retrieve().body(String.class);
      if (body != null && body.contains("\"ok\"")) {
        return new Check(true, "Works: the system answers at " + url + ".");
      }
      return new Check(false, url + " answered, but not with this system. Check the tunnel.");
    } catch (RestClientException e) {
      return new Check(
          false,
          "Could not open "
              + url
              + ". Check the shop PC has internet and the tunnel (cloudflared) is running.");
    }
  }

  static void validate(String url) {
    URI uri;
    try {
      uri = URI.create(url);
    } catch (IllegalArgumentException e) {
      throw ApiException.badRequest("Type the full address, e.g. https://pos.tavuzi.co.ke");
    }
    if (!"https".equals(uri.getScheme()) || uri.getHost() == null || !uri.getHost().contains(".")) {
      throw ApiException.badRequest(
          "Type the full https address, e.g. https://pos.tavuzi.co.ke (it must start with https://).");
    }
    if (uri.getPath() != null && !uri.getPath().isEmpty()) {
      throw ApiException.badRequest("Only the address, without anything after the name.");
    }
  }

  /** http://192.168.x.x:port/ for every Wi-Fi/LAN address of this PC (phones in the shop). */
  private List<String> shopUrls() {
    List<String> urls = new ArrayList<>();
    try {
      for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
        if (!nic.isUp() || nic.isLoopback() || nic.isVirtual()) {
          continue;
        }
        for (InetAddress a : Collections.list(nic.getInetAddresses())) {
          if (a instanceof Inet4Address && a.isSiteLocalAddress()) {
            urls.add("http://" + a.getHostAddress() + ":" + port + "/");
          }
        }
      }
    } catch (SocketException e) {
      // No list: the screen just doesn't show the in-shop addresses.
    }
    return urls;
  }
}
