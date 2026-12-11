package ke.bscodes.possystemfortavuzigadgetsbackend.messages;

import jakarta.validation.Valid;
import ke.bscodes.possystemfortavuzigadgetsbackend.messages.SmsSetupDtos.SmsSetupRequest;
import ke.bscodes.possystemfortavuzigadgetsbackend.messages.SmsSetupDtos.SmsSetupResult;
import ke.bscodes.possystemfortavuzigadgetsbackend.messages.SmsSetupDtos.SmsSetupView;
import ke.bscodes.possystemfortavuzigadgetsbackend.messages.SmsSetupDtos.TestSmsRequest;
import ke.bscodes.possystemfortavuzigadgetsbackend.messages.SmsSetupDtos.TestSmsResult;
import ke.bscodes.possystemfortavuzigadgetsbackend.security.AuthUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * /api/messages/setup: the SMS account. Managers see it (to know why SMS don't go); only the owner
 * changes it or sends a test SMS (MANAGE_SETTINGS).
 */
@RestController
@RequestMapping("/api/messages/setup")
public class SmsSetupController {

  private final SmsSetupService service;

  public SmsSetupController(SmsSetupService service) {
    this.service = service;
  }

  @GetMapping
  @PreAuthorize("hasAnyAuthority('SEND_PROMOTIONS', 'MANAGE_SETTINGS')")
  public SmsSetupView get() {
    return service.view();
  }

  @PutMapping
  @PreAuthorize("hasAuthority('MANAGE_SETTINGS')")
  public SmsSetupResult save(
      @AuthenticationPrincipal AuthUser me, @Valid @RequestBody SmsSetupRequest request) {
    return service.save(request, me.id());
  }

  @DeleteMapping
  @PreAuthorize("hasAuthority('MANAGE_SETTINGS')")
  public SmsSetupView remove() {
    return service.removeAccount();
  }

  @PostMapping("/test")
  @PreAuthorize("hasAuthority('MANAGE_SETTINGS')")
  public TestSmsResult test(@Valid @RequestBody TestSmsRequest request) {
    return service.sendTest(request.phone());
  }
}
