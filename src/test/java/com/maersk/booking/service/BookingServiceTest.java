package com.maersk.booking.service;

import com.maersk.booking.model.*;
import com.maersk.booking.repository.BookingRepository;
import com.maersk.booking.repository.CounterRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private ExternalService externalService;
    @Mock
    private CounterRepository counterRepository;
    @Mock
    private ReactiveMongoTemplate mongoTemplate;

    @InjectMocks
    private BookingService bookingService;

    private ContainerAvailabilityRequest availabilityRequest = new ContainerAvailabilityRequest(
            20, ContainerType.DRY, "Southampton", "Singapore", 5);

    private BookingRequest bookingRequest = new BookingRequest(
            40, ContainerType.REEFER, "Shanghai", "London", 1, "2020-10-12T13:53:09Z");

    @BeforeEach
    void setUp() {
        // Mock the counter initialization to avoid NullPointerException in constructor
        when(counterRepository.findById(anyString())).thenReturn(Mono.empty());
        when(counterRepository.save(any(BookingRefSequence.class))).thenReturn(Mono.just(new BookingRefSequence()));
        bookingService = new BookingService(bookingRepository, externalService, mongoTemplate, counterRepository);
    }

    // --- Check Availability Tests ---

    @Test
    void checkContainerAvailability_returnsTrueWhenAvailableSpaceIsGreaterThanZero() {
        AvailableSpaceResponse externalResponse = new AvailableSpaceResponse(6);
        when(externalService.checkAvailability(any(ContainerAvailabilityRequest.class)))
                .thenReturn(Mono.just(externalResponse));

        StepVerifier.create(bookingService.checkContainerAvailability(availabilityRequest))
                .expectNextMatches(AvailableResponse::available)
                .verifyComplete();
    }

    @Test
    void checkContainerAvailability_returnsFalseWhenAvailableSpaceIsZero() {
        AvailableSpaceResponse externalResponse = new AvailableSpaceResponse(0);
        when(externalService.checkAvailability(any(ContainerAvailabilityRequest.class)))
                .thenReturn(Mono.just(externalResponse));

        StepVerifier.create(bookingService.checkContainerAvailability(availabilityRequest))
                .expectNextMatches(response -> !response.available())
                .verifyComplete();
    }

    @Test
    void checkContainerAvailability_passesThroughExternalError() {
        RuntimeException expectedError = new RuntimeException("External service failed");
        when(externalService.checkAvailability(any(ContainerAvailabilityRequest.class)))
                .thenReturn(Mono.error(expectedError));

        StepVerifier.create(bookingService.checkContainerAvailability(availabilityRequest))
                .expectError(RuntimeException.class)
                .verify();
    }

    // --- Create Booking Tests ---

    @Test
    void createBooking_savesSuccessfullyAndReturnsBookingRef() {
        // 1. Mock the atomic ID generation (returns sequence 957000001)
        BookingRefSequence sequence = new BookingRefSequence();
        sequence.setId("bookingRefCounter");
        sequence.setSeq(957000001L);
        when(mongoTemplate.findAndModify(any(), any(), any(), eq(BookingRefSequence.class)))
                .thenReturn(Mono.just(sequence));

        // 2. Mock the final save operation
        Booking savedBooking = new Booking(
                "957000001", 40, ContainerType.REEFER, "Shanghai", "London", 1, Instant.parse("2020-10-12T13:53:09Z"));
        when(bookingRepository.save(any(Booking.class))).thenReturn(Mono.just(savedBooking));

        // 3. Execute and verify
        StepVerifier.create(bookingService.createBooking(bookingRequest))
                .expectNextMatches(response -> "957000001".equals(response.bookingRef()))
                .verifyComplete();
    }

    @Test
    void createBooking_throwsErrorOnInvalidTimestamp() {
        BookingRequest invalidRequest = new BookingRequest(
                40, ContainerType.REEFER, "Shanghai", "London", 1, "2020/10/12");

        StepVerifier.create(bookingService.createBooking(invalidRequest))
                .expectError(IllegalArgumentException.class)
                .verify();

        // Ensure no database operations were attempted
        verify(mongoTemplate, never()).findAndModify((Query) any(), (UpdateDefinition) any(), (Class<Object>) any(), any());
    }

    @Test
    void createBooking_throwsErrorOnDatabaseFailure() {
        // 1. Mock the atomic ID generation
        BookingRefSequence sequence = new BookingRefSequence();
        sequence.setId("bookingRefCounter");
        sequence.setSeq(957000002L);
        when(mongoTemplate.findAndModify(any(), any(), any(), eq(BookingRefSequence.class)))
                .thenReturn(Mono.just(sequence));

        // 2. Mock the final save operation to throw an error
        RuntimeException dbError = new RuntimeException("MongoDB connection lost");
        when(bookingRepository.save(any(Booking.class))).thenReturn(Mono.error(dbError));

        // 3. Execute and verify
        StepVerifier.create(bookingService.createBooking(bookingRequest))
                .expectError(RuntimeException.class)
                .verify();
    }
}
