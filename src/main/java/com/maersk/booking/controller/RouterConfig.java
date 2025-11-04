package com.maersk.booking.controller;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RequestPredicates;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;

@Configuration
public class RouterConfig {
    @Bean
    public RouterFunction<ServerResponse> bookingRoutes(BookingHandler handler) {
        return RouterFunctions.route()
                .path("/api/bookings", builder -> builder
                        .POST("/checkAvailable", RequestPredicates.accept(MediaType.APPLICATION_JSON), handler::checkAvailability)
                        .POST("/", RequestPredicates.accept(MediaType.APPLICATION_JSON), handler::createBooking)
                )
                .build();
    }
}
