package rw.afriteck.pms.subscription.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import rw.afriteck.pms.common.security.PlatformPermissions;
import rw.afriteck.pms.subscription.model.OperatorAudit;
import rw.afriteck.pms.subscription.model.SubscriptionStatus;
import rw.afriteck.pms.subscription.service.PlanView;
import rw.afriteck.pms.subscription.service.SubscriptionService;
import rw.afriteck.pms.subscription.service.SubscriptionView;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Platform operators: see every hotel's subscription and, with a reason that is audited, extend it or make it complimentary. */
@RestController
@RequestMapping("/api/v1/pms/platform")
@RequiredArgsConstructor
class PlatformSubscriptionController {

    private final SubscriptionService service;

    record ExtendRequest(@Min(1) @Max(24) int months, @NotBlank String reason) {}
    record ComplimentaryRequest(boolean complimentary, @NotBlank String reason) {}
    record PlanUpdateRequest(String name, BigDecimal monthlyPrice, Integer trialDays, Boolean active) {}

    @GetMapping("/subscriptions")
    @PreAuthorize(PlatformPermissions.Has.VIEW_HOTELS)
    Page<SubscriptionView> list(@RequestParam(required = false) SubscriptionStatus status,
                                @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return service.list(status, PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100)));
    }

    @GetMapping("/subscriptions/{hotelId}")
    @PreAuthorize(PlatformPermissions.Has.VIEW_HOTELS)
    SubscriptionView get(@PathVariable UUID hotelId) {
        return service.get(hotelId);
    }

    @PostMapping("/subscriptions/{hotelId}/extend")
    @PreAuthorize(PlatformPermissions.Has.MANAGE_HOTELS)
    SubscriptionView extend(@PathVariable UUID hotelId, @Valid @RequestBody ExtendRequest request, Authentication operator) {
        return service.extend(hotelId, request.months(), request.reason(), operator.getName());
    }

    @PostMapping("/subscriptions/{hotelId}/complimentary")
    @PreAuthorize(PlatformPermissions.Has.MANAGE_HOTELS)
    SubscriptionView complimentary(@PathVariable UUID hotelId, @Valid @RequestBody ComplimentaryRequest request, Authentication operator) {
        return service.setComplimentary(hotelId, request.complimentary(), request.reason(), operator.getName());
    }

    @GetMapping("/audit")
    @PreAuthorize(PlatformPermissions.Has.VIEW_HOTELS)
    List<OperatorAudit> audit(@RequestParam(required = false) UUID hotelId) {
        return service.auditOf(hotelId);
    }

    @GetMapping("/plans")
    @PreAuthorize(PlatformPermissions.Has.VIEW_HOTELS)
    List<PlanView> plans() {
        return service.plans();
    }

    @PutMapping("/plans/{code}")
    @PreAuthorize(PlatformPermissions.Has.MANAGE_OPERATORS)
    PlanView updatePlan(@PathVariable String code, @RequestBody PlanUpdateRequest request, Authentication operator) {
        return service.updatePlan(code, request.name(), request.monthlyPrice(), request.trialDays(), request.active(), operator.getName());
    }
}
