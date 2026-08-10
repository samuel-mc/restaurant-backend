package com.platolisto.restaurant_backend.dto.superadmin;

import com.platolisto.restaurant_backend.entity.PaymentStatus;
import com.platolisto.restaurant_backend.entity.SubscriptionPlan;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuperAdminTenantSubscriptionRequest {

    @NotNull(message = "El plan es requerido")
    private SubscriptionPlan plan;

    @NotNull(message = "El estado de pago es requerido")
    private PaymentStatus paymentStatus;

    /**
     * ISO-8601 opcional. Null = no cambiar.
     * Cadena vacía = limpiar período de renovación.
     */
    @Pattern(
            regexp = "^$|^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(Z|[+-]\\d{2}:\\d{2})$",
            message = "La fecha debe ser ISO-8601 (ej. 2026-12-31T23:59:59Z)"
    )
    private String currentPeriodEnd;
}
