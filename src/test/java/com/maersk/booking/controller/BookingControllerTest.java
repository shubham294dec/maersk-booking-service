package com.maersk.booking.controller;

import com.maersk.booking.model.AvailableResponse;
import com.maersk.booking.model.BookingConfirmationResponse;
import com.maersk.booking.model.ContainerType;
import com.maersk.booking.model.BookingRequest;
import com.maersk.booking.service.BookingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@WebFluxTest
@Import({RouterConfig.class, BookingHandler.class})
public class BookingControllerTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private BookingService bookingService;

    @Test
    void checkAvailability_shouldReturnAvailableTrue_onSuccess() {
        when(bookingService.checkContainerAvailability(any()))
                .thenReturn(Mono.just(new AvailableResponse(true)));

        webTestClient.post().uri("/api/bookings/checkAvailable")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                    {
                      "containerType" : "DRY",
                      "containerSize" : 20,
                      "origin" : "Southampton",
                      "destination" : "Singapore",
                      "quantity" : 5
                    }""")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.available").isEqualTo(true);

        verify(bookingService, times(1)).checkContainerAvailability(any());
    }

    @Test
    void checkAvailability_shouldReturn400_onInvalidQuantity() {
        webTestClient.post().uri("/api/bookings/checkAvailable")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                    {
                      "containerType" : "DRY",
                      "containerSize" : 20,
                      "origin" : "Southampton",
                      "destination" : "Singapore",
                      "quantity" : 101
                    }""")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody(String.class)
                .value(s -> s.contains("Validation failed"));

        verify(bookingService, never()).checkContainerAvailability(any());
    }

    @Test
    void checkAvailability_shouldReturn500_onServiceError() {
        when(bookingService.checkContainerAvailability(any()))
                .thenReturn(Mono.error(new RuntimeException("External system down")));

        webTestClient.post().uri("/api/bookings/checkAvailable")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                    {
                      "containerType" : "DRY",
                      "containerSize" : 20,
                      "origin" : "Southampton",
                      "destination" : "Singapore",
                      "quantity" : 5
                    }""")
                .exchange()
                .expectStatus().is5xxServerError()
                .expectBody(String.class)
                .value(s -> s.contains("Sorry there was a problem processing your request"));
    }

    // --- Endpoint 2: POST /api/bookings ---

    @Test
    void createBooking_shouldReturn201WithBookingRef_onSuccess() {
        when(bookingService.createBooking(any(BookingRequest.class)))
                .thenReturn(Mono.just(new BookingConfirmationResponse("957000001")));

        webTestClient.post().uri("/api/bookings/")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                    {
                      "containerType" : "REEFER",
                      "containerSize" : 40,
                      "origin" : "Shanghai",
                      "destination" : "London",
                      "quantity" : 1,
                      "timestamp" : "2020-10-12T13:53:09Z"
                    }""")
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.bookingRef").isEqualTo("957000001");

        verify(bookingService, times(1)).createBooking(any(BookingRequest.class));
    }

    @Test
    void createBooking_shouldReturn400_onInvalidTimestamp() {
        webTestClient.post().uri("/api/bookings/")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                    {
                      "containerType" : "REEFER",
                      "containerSize" : 40,
                      "origin" : "Shanghai",
                      "destination" : "London",
                      "quantity" : 1,
                      "timestamp" : "invalid-date-format"
                    }""")
                .exchange()
                .expectStatus().isBadRequest(); // 400 from DTO validation

        verify(bookingService, never()).createBooking(any());
    }

    @Test
    void createBooking_shouldReturn500_onDatabaseFailure() {
        when(bookingService.createBooking(any(BookingRequest.class)))
                .thenReturn(Mono.error(new RuntimeException("DB write failed")));

        webTestClient.post().uri("/api/bookings/")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                    {
                      "containerType" : "REEFER",
                      "containerSize" : 40,
                      "origin" : "Shanghai",
                      "destination" : "London",
                      "quantity" : 1,
                      "timestamp" : "2020-10-12T13:53:09Z"
                    }""")
                .exchange()
                .expectStatus().is5xxServerError()
                .expectBody()
                .jsonPath("$.message").isEqualTo("Sorry there was a problem processing your request");

        verify(bookingService, times(1)).createBooking(any(BookingRequest.class));
    }
}
