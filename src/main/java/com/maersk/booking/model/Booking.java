package com.maersk.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "maersk_bookings")
public record Booking(
        @Id
        String bookingRef, // Primary Key: 957xxxxxx

        Integer container_size, // snake_case
        ContainerType container_type, // snake_case
        String origin,
        String destination,
        Integer quantity,
        Instant timestamp
) {
}
