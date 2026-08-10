package com.platolisto.restaurant_backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RestaurantProfileRequest {

    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
    private String name;

    @Size(max = 2000, message = "La descripción no puede superar 2000 caracteres")
    private String description;

    @Size(max = 7, message = "El color primario debe ser un HEX (#RRGGBB)")
    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "El color primario debe ser un HEX (#RRGGBB)")
    private String primaryColor;

    @Size(max = 7, message = "El color secundario debe ser un HEX (#RRGGBB)")
    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "El color secundario debe ser un HEX (#RRGGBB)")
    private String secondaryColor;

    @Size(max = 255)
    private String address;

    @Size(max = 512)
    private String googleMapsUrl;

    @Size(max = 30)
    @Pattern(regexp = "^$|^[+0-9\\-\\s]{7,30}$", message = "El WhatsApp no es válido")
    private String whatsapp;

    @Size(max = 255)
    private String businessHours;

    private Boolean hasDelivery;
    private Boolean hasPickup;
    private Boolean hasReservations;
    private Boolean orderingEnabled;
    /** Total de mesas del salón (1–99). */
    @Min(value = 1, message = "El total de mesas debe ser al menos 1")
    @Max(value = 99, message = "El total de mesas no puede superar 99")
    private Integer tableCount;
    private Boolean websitePublished;
}
