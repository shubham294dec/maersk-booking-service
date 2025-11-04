package com.maersk.booking.service;

import com.maersk.booking.model.*;
import com.maersk.booking.repository.BookingRepository;
import com.maersk.booking.repository.CounterRepository;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.time.format.DateTimeParseException;

import static org.springframework.data.mongodb.core.FindAndModifyOptions.options;
import static org.springframework.data.mongodb.core.query.Criteria.where;

@Service
public class BookingService {
    private static final String COUNTER_ID = "bookingRefCounter";
    private static final long INITIAL_SEQUENCE = 957000000;
    private static final long BOOKING_REF_MULTIPLIER = 100000000;

    private final BookingRepository bookingRepository;
    private final ExternalService externalService;
    private final ReactiveMongoTemplate mongoTemplate;

    public BookingService(
            BookingRepository bookingRepository,
            ExternalService externalService,
            ReactiveMongoTemplate mongoTemplate,
            CounterRepository counterRepository) {
        this.bookingRepository = bookingRepository;
        this.externalService = externalService;
        this.mongoTemplate = mongoTemplate;
        counterRepository.findById(COUNTER_ID)
                .switchIfEmpty(Mono.defer(() -> {
                    BookingRefSequence sequence = new BookingRefSequence();
                    sequence.setId(COUNTER_ID);
                    sequence.setSeq(INITIAL_SEQUENCE);
                    return counterRepository.save(sequence);
                }))
                .subscribe();
    }

    public Mono<AvailableResponse> checkContainerAvailability(ContainerAvailabilityRequest request) {
        return externalService.checkAvailability(request)
                .map(response -> {
                    boolean isAvailable = response.availableSpace() != null && response.availableSpace() > 0;
                    return new AvailableResponse(isAvailable);
                });
    }

    public Mono<BookingConfirmationResponse> createBooking(BookingRequest request) {
        return getNextBookingRef()
                .flatMap(bookingRef -> {
                    Instant bookingInstant;
                    try {
                        bookingInstant = Instant.parse(request.timestamp());
                    } catch (DateTimeParseException e) {
                        return Mono.error(new IllegalArgumentException("Invalid ISO-8601 timestamp format."));
                    }

                    Booking booking = new Booking(
                            bookingRef,
                            request.containerSize(),
                            request.containerType(),
                            request.origin(),
                            request.destination(),
                            request.quantity(),
                            bookingInstant
                    );
                    return bookingRepository.save(booking);
                })
                .map(savedBooking -> new BookingConfirmationResponse(savedBooking.bookingRef()));
    }

    private Mono<String> getNextBookingRef() {
        Query query = new Query(where("_id").is(COUNTER_ID));
        Update update = new Update().inc("seq", 1);
        return mongoTemplate.findAndModify(query, update, options().returnNew(true).upsert(true), BookingRefSequence.class)
                .map(sequence -> {
                    long currentSeq = sequence.getSeq();
                    if (currentSeq < INITIAL_SEQUENCE + 1) {
                        return String.valueOf(INITIAL_SEQUENCE + 1);
                    }
                    return String.format("%09d", currentSeq);
                })
                .switchIfEmpty(Mono.error(new IllegalStateException("Failed to atomically retrieve or create booking reference sequence.")));
    }
}
