package com.maersk.booking.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@Document(collection = "counters")
public class BookingRefSequence {
    @Id
    private String id;
    private long seq;
}
