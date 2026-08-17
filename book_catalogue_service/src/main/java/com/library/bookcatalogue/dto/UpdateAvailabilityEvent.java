package com.library.bookcatalogue.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * Event published by Reservation Service when a reservation is created or cancelled
 * This event is consumed by the Book Catalogue Service to update book availability
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateAvailabilityEvent implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private Long bookId;
    private Integer changeInCopies;  // Negative for reservation, positive for cancellation
    private String eventType;  // "RESERVED" or "CANCELLED"
}