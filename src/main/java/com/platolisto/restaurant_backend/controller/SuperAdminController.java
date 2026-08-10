package com.platolisto.restaurant_backend.controller;

import com.platolisto.restaurant_backend.dto.LoginRequest;
import com.platolisto.restaurant_backend.dto.LoginResponse;
import com.platolisto.restaurant_backend.dto.superadmin.ImpersonateResponse;
import com.platolisto.restaurant_backend.dto.superadmin.SuperAdminMetricsResponse;
import com.platolisto.restaurant_backend.dto.superadmin.SuperAdminTenantResponse;
import com.platolisto.restaurant_backend.dto.superadmin.SuperAdminTenantStatusRequest;
import com.platolisto.restaurant_backend.dto.superadmin.SuperAdminTenantSubscriptionRequest;
import com.platolisto.restaurant_backend.security.ClientIpResolver;
import com.platolisto.restaurant_backend.security.LoginAttemptService;
import com.platolisto.restaurant_backend.service.SuperAdminService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/v1/superadmin")
@RequiredArgsConstructor
public class SuperAdminController {

    private final SuperAdminService superAdminService;
    private final LoginAttemptService loginAttemptService;
    private final ClientIpResolver clientIpResolver;

    @PostMapping("/auth/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest
    ) {
        String email = request.getEmail() != null
                ? request.getEmail().trim().toLowerCase(Locale.ROOT)
                : "unknown";
        String accountKey = "sa:email:" + email;
        String ipKey = "sa:ip:" + clientIpResolver.resolve(httpRequest);
        loginAttemptService.assertNotLocked(accountKey, ipKey);
        try {
            LoginResponse response = superAdminService.login(request);
            loginAttemptService.recordSuccess(accountKey, ipKey);
            return ResponseEntity.ok(response);
        } catch (BadCredentialsException | UsernameNotFoundException ex) {
            loginAttemptService.recordFailure(accountKey, ipKey);
            throw ex;
        } catch (AuthenticationException ex) {
            loginAttemptService.recordFailure(accountKey, ipKey);
            throw ex;
        } catch (IllegalArgumentException ex) {
            // Password ok pero sin rol SuperAdmin / cuenta inactiva: cuenta igual.
            loginAttemptService.recordFailure(accountKey, ipKey);
            throw ex;
        }
    }

    /**
     * Métricas del panel SuperAdmin.
     * <p>
     * {@code estimatedMrr}: pesos MXN enteros. Método {@code pro_active_list_price}:
     * tenants {@code isActive && plan == PRO} × {@code application.billing.pro-list-price-mxn}.
     * Incluye Pro con {@code PENDING_PAYMENT}. Periodo {@code calendar_month}.
     * No es facturación cerrada; ver metadatos {@code estimatedMrr*} en la respuesta.
     */
    @GetMapping("/metrics")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<SuperAdminMetricsResponse> metrics() {
        return ResponseEntity.ok(superAdminService.metrics());
    }

    @GetMapping("/tenants")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<SuperAdminTenantResponse>> listTenants() {
        return ResponseEntity.ok(superAdminService.listTenants());
    }

    @PatchMapping("/tenants/{id}/status")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<SuperAdminTenantResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody SuperAdminTenantStatusRequest request
    ) {
        return ResponseEntity.ok(
                superAdminService.updateTenantStatus(id, Boolean.TRUE.equals(request.getActive()))
        );
    }

    @PatchMapping("/tenants/{id}/subscription")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<SuperAdminTenantResponse> updateSubscription(
            @PathVariable Long id,
            @Valid @RequestBody SuperAdminTenantSubscriptionRequest request,
            Authentication authentication
    ) {
        String actor = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(superAdminService.updateTenantSubscription(id, request, actor));
    }

    @PostMapping("/tenants/{id}/impersonate")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ImpersonateResponse> impersonate(
            @PathVariable Long id,
            Authentication authentication
    ) {
        String actor = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(superAdminService.impersonate(id, actor));
    }
}
