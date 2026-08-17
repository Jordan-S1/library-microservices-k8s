package com.library.reservation.controller;

import com.library.reservation.dto.CreateReservationRequest;
import com.library.reservation.dto.ReservationDTO;
import com.library.reservation.service.ReservationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class ReservationController {

    private final ReservationService reservationService;

    /**
     * Create a new reservation
     */
    @PostMapping
    public ResponseEntity<ReservationDTO> createReservation(@RequestBody CreateReservationRequest request) {
        log.info("POST request: create reservation for book {} by user {}", request.getBookId(), request.getUserId());
        try {
            ReservationDTO reservation = reservationService.createReservation(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(reservation);
        } catch (RuntimeException e) {
            log.error("Error creating reservation: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Get all reservations for a specific user
     */
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<ReservationDTO>> getReservationsByUser(@PathVariable Long userId) {
        log.info("GET request: fetch reservations for user {}", userId);
        return ResponseEntity.ok(reservationService.getReservationsByUser(userId));
    }

    /**
     * Get all reservations for a specific book
     */
    @GetMapping("/book/{bookId}")
    public ResponseEntity<List<ReservationDTO>> getReservationsByBook(@PathVariable Long bookId) {
        log.info("GET request: fetch reservations for book {}", bookId);
        return ResponseEntity.ok(reservationService.getReservationsByBook(bookId));
    }

    /**
     * Get a specific reservation by ID
     */
    @GetMapping("/{id}")
    public ResponseEntity<ReservationDTO> getReservationById(@PathVariable Long id) {
        log.info("GET request: fetch reservation {}", id);
        try {
            ReservationDTO reservation = reservationService.getReservationById(id);
            return ResponseEntity.ok(reservation);
        } catch (RuntimeException e) {
            log.error("Reservation not found: {}", e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Cancel a reservation
     */
    @PutMapping("/{id}/cancel")
    public ResponseEntity<ReservationDTO> cancelReservation(@PathVariable Long id) {
        log.info("PUT request: cancel reservation {}", id);
        try {
            ReservationDTO reservation = reservationService.cancelReservation(id);
            return ResponseEntity.ok(reservation);
        } catch (RuntimeException e) {
            log.error("Error cancelling reservation: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Mark reservation as picked up
     */
    @PutMapping("/{id}/pickup")
    public ResponseEntity<ReservationDTO> markAsPickedUp(@PathVariable Long id) {
        log.info("PUT request: mark reservation as picked up {}", id);
        try {
            ReservationDTO reservation = reservationService.markAsPickedUp(id);
            return ResponseEntity.ok(reservation);
        } catch (RuntimeException e) {
            log.error("Error updating reservation: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Get all active reservations
     */
    @GetMapping("/active")
    public ResponseEntity<List<ReservationDTO>> getActiveReservations() {
        log.info("GET request: fetch all active reservations");
        return ResponseEntity.ok(reservationService.getActiveReservations());
    }

    /**
     * Health check endpoint
     */
    @GetMapping("/health/status")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Reservation Service is running");
    }
}