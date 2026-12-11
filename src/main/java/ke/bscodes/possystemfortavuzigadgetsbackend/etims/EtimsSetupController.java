package ke.bscodes.possystemfortavuzigadgetsbackend.etims;

import jakarta.validation.Valid;
import ke.bscodes.possystemfortavuzigadgetsbackend.etims.EtimsSetupService.ActivateRequest;
import ke.bscodes.possystemfortavuzigadgetsbackend.etims.EtimsSetupService.ActivateResult;
import ke.bscodes.possystemfortavuzigadgetsbackend.etims.EtimsSetupService.DeviceRequest;
import ke.bscodes.possystemfortavuzigadgetsbackend.etims.EtimsSetupService.ModeRequest;
import ke.bscodes.possystemfortavuzigadgetsbackend.etims.EtimsSetupService.SetupView;
import ke.bscodes.possystemfortavuzigadgetsbackend.security.AuthUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * /api/etims/setup: connecting the shop's eTIMS device to KRA. Managers see the setup (to know
 * where things stand); only the owner changes it (MANAGE_SETTINGS).
 */
@RestController
@RequestMapping("/api/etims/setup")
public class EtimsSetupController {

  private final EtimsSetupService service;

  public EtimsSetupController(EtimsSetupService service) {
    this.service = service;
  }

  @GetMapping
  @PreAuthorize("hasAnyAuthority('VIEW_REPORTS', 'MANAGE_SETTINGS')")
  public SetupView get() {
    return service.view();
  }

  @PutMapping("/device")
  @PreAuthorize("hasAuthority('MANAGE_SETTINGS')")
  public SetupView saveDevice(
      @AuthenticationPrincipal AuthUser me, @Valid @RequestBody DeviceRequest request) {
    return service.saveDevice(request, me.id());
  }

  @PostMapping("/activate")
  @PreAuthorize("hasAuthority('MANAGE_SETTINGS')")
  public ActivateResult activate(
      @AuthenticationPrincipal AuthUser me, @Valid @RequestBody ActivateRequest request) {
    return service.activate(request, me.id());
  }

  @PutMapping("/mode")
  @PreAuthorize("hasAuthority('MANAGE_SETTINGS')")
  public SetupView mode(
      @AuthenticationPrincipal AuthUser me, @Valid @RequestBody ModeRequest request) {
    return service.setMode(request.mode(), me.id());
  }
}
