package com.maersk.booking.controller;

import com.maersk.booking.model.ContainerAvailabilityRequest;
import com.maersk.booking.model.BookingRequest;
import com.maersk.booking.service.BookingService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.reactive.function.server.*;
import reactor.core.publisher.Mono;

import java.util.Set;
import java.util.stream.Collectors;

@Component
public class BookingHandler {
    private static final Logger log = LoggerFactory.getLogger(BookingHandler.class);
    private final BookingService bookingService;
    private final Validator validator;

    public BookingHandler(BookingService bookingService, Validator validator) {
        this.bookingService = bookingService;
        this.validator = validator;
    }

    private <T> Mono<T> validate(Mono<T> bodyMono) {
        return bodyMono.flatMap(body -> {
            Set<ConstraintViolation<T>> violations = validator.validate(body);
            if (violations.isEmpty()) {
                return Mono.just(body);
            } else {
                String errorMsg = violations.stream()
                        .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                        .collect(Collectors.joining(", "));
                return Mono.error(new WebExchangeBindException(null, null) {
                    @Override
                    public String getMessage() {
                        return "Validation failed: " + errorMsg;
                    }
                });
            }
        });
    }

    public Mono<ServerResponse> checkAvailability(ServerRequest request) {
        Mono<ContainerAvailabilityRequest> requestMono = request.bodyToMono(ContainerAvailabilityRequest.class);

        return validate(requestMono)
                .flatMap(bookingService::checkContainerAvailability)
                .flatMap(response -> ServerResponse.ok()
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(response))
                .onErrorResume(WebExchangeBindException.class, e ->
                        ServerResponse.badRequest().bodyValue(e.getMessage()))
                .onErrorResume(throwable -> {
                    log.error("Internal server error during availability check: {}", throwable.getMessage(), throwable);
                    return ServerResponse.status(HttpStatus.INTERNAL_SERVER_ERROR)
                            .bodyValue("Sorry there was a problem processing your request");
                });
    }

    public Mono<ServerResponse> createBooking(ServerRequest request) {
        Mono<BookingRequest> requestMono = request.bodyToMono(BookingRequest.class);

        return validate(requestMono)
                .flatMap(bookingService::createBooking)
                .flatMap(response -> ServerResponse.status(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(response))
                .onErrorResume(WebExchangeBindException.class, e ->
                        ServerResponse.badRequest().bodyValue(e.getMessage()))
                .onErrorResume(throwable -> {
                    log.error("MongoDB/Internal error during booking creation: {}", throwable.getMessage(), throwable);
                    return ServerResponse.status(HttpStatus.INTERNAL_SERVER_ERROR)
                            .bodyValue(new ErrorResponse("Sorry there was a problem processing your request"));
                });
    }

    public record ErrorResponse(String message) {}

}
