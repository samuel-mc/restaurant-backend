package com.platolisto.restaurant_backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderDetailRequest {

    @NotNull(message = "El UUID del producto es requerido")
    private UUID productUuid;

    @Min(value = 1, message = "La cantidad mínima debe ser 1")
    @Max(value = 99, message = "La cantidad máxima es 99")
    private int quantity;

    /** Anotaciones del comensal para cocina (ej. sin cebolla). */
    @Size(max = 255, message = "Las notas no pueden superar 255 caracteres")
    private String notes;

    /** UUIDs de opciones de modificador seleccionadas. */
    @Size(max = 30, message = "No se pueden elegir más de 30 opciones")
    @Builder.Default
    private List<@NotNull(message = "Cada opción debe ser un UUID válido") UUID> modifierUuids = new ArrayList<>();

    /** Convenience for callers/tests without modifiers. */
    public OrderDetailRequest(UUID productUuid, int quantity, String notes) {
        this.productUuid = productUuid;
        this.quantity = quantity;
        this.notes = notes;
        this.modifierUuids = new ArrayList<>();
    }
}
