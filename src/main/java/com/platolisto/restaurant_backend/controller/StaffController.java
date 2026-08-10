package com.platolisto.restaurant_backend.controller;

import com.platolisto.restaurant_backend.dto.PublicStaffMemberResponse;
import com.platolisto.restaurant_backend.multitenancy.TenantContext;
import com.platolisto.restaurant_backend.security.ClientIpResolver;
import com.platolisto.restaurant_backend.security.PublicEndpointRateLimitService;
import com.platolisto.restaurant_backend.service.PublicStaffService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Directorio público de personal activo del tenant (login por selección + PIN).
 */
@RestController
@RequestMapping("/api/v1/public/staff")
@RequiredArgsConstructor
public class StaffController {

    private final PublicStaffService publicStaffService;
    private final PublicEndpointRateLimitService publicEndpointRateLimitService;
    private final ClientIpResolver clientIpResolver;

    @GetMapping
    public ResponseEntity<List<PublicStaffMemberResponse>> listActiveStaff(
            HttpServletRequest httpRequest
    ) {
        Long tenantId = TenantContext.getCurrentTenant();
        String ipKey = "staff-list:ip:" + clientIpResolver.resolve(httpRequest);
        String tenantKey = tenantId != null ? "staff-list:tenant:" + tenantId : null;
        publicEndpointRateLimitService.assertAllowed(ipKey, tenantKey);
        try {
            return ResponseEntity.ok(publicStaffService.listActiveStaff());
        } finally {
            publicEndpointRateLimitService.record(ipKey, tenantKey);
        }
    }
}
