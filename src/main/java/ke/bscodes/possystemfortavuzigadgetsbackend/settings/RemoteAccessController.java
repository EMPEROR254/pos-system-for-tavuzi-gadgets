package ke.bscodes.possystemfortavuzigadgetsbackend.settings;

import jakarta.validation.constraints.Size;
import ke.bscodes.possystemfortavuzigadgetsbackend.security.AuthUser;
import ke.bscodes.possystemfortavuzigadgetsbackend.settings.RemoteAccessService.Check;
import ke.bscodes.possystemfortavuzigadgetsbackend.settings.RemoteAccessService.View;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** /api/settings/remote-access: the shop's internet address (owner - MANAGE_SETTINGS). */
@RestController
@RequestMapping("/api/settings/remote-access")
@PreAuthorize("hasAuthority('MANAGE_SETTINGS')")
public class RemoteAccessController {

  public record AddressRequest(@Size(max = 200) String publicUrl) {}

  private final RemoteAccessService service;

  public RemoteAccessController(RemoteAccessService service) {
    this.service = service;
  }

  @GetMapping
  public View get() {
    return service.view();
  }

  @PutMapping
  public View save(@AuthenticationPrincipal AuthUser me, @RequestBody AddressRequest request) {
    return service.save(request.publicUrl(), me.id());
  }

  @PostMapping("/check")
  public Check check() {
    return service.check();
  }
}
