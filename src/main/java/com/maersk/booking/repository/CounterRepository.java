package com.maersk.booking.repository;

import com.maersk.booking.model.BookingRefSequence;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CounterRepository extends ReactiveMongoRepository<BookingRefSequence, String> {
}
