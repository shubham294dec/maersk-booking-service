package com.maersk.booking.model;

import jakarta.validation.constraints.*;

public record ContainerAvailabilityRequest(
        @NotNull(message = "Container size is mandatory")
        @Min(value = 20, message = "Container size must be 20 or 40")
        @Max(value = 40, message = "Container size must be 20 or 40")
        Integer containerSize,

        @NotNull(message = "Container type is mandatory")
        ContainerType containerType,

        @NotBlank(message = "Origin is mandatory")
        @Size(min = 5, max = 20, message = "Origin must be between 5 and 20 characters")
        String origin,

        @NotBlank(message = "Destination is mandatory")
        @Size(min = 5, max = 20, message = "Destination must be between 5 and 20 characters")
        String destination,

        @NotNull(message = "Quantity is mandatory")
        @Min(value = 1, message = "Quantity must be at least 1")
        @Max(value = 100, message = "Quantity cannot exceed 100")
        Integer quantity
) {
}
