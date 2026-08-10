package com.platolisto.restaurant_backend.controller;

import com.platolisto.restaurant_backend.dto.ProductResponse;
import com.platolisto.restaurant_backend.service.ProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/menu")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'OWNER')")
public class AdminMenuController {

    private final ProductService productService;

    @Data
    public static class ProductAvailabilityRequest {
        @NotNull(message = "La disponibilidad es requerida.")
        private Boolean isAvailable;
    }

    @PatchMapping("/products/{id}/availability")
    public ResponseEntity<ProductResponse> updateProductAvailability(
            @PathVariable("id") UUID id,
            @Valid @RequestBody ProductAvailabilityRequest request
    ) {
        ProductResponse response = productService.updateProductAvailability(id, request.getIsAvailable());
        return ResponseEntity.ok(response);
    }
}
