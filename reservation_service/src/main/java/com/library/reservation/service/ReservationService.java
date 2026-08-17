package com.library.reservation.service;

import com.library.reservation.dto.CreateReservationRequest;
import com.library.reservation.dto.ReservationDTO;
import com.library.reservation.dto.UpdateAvailabilityEvent;
import com.library.reservation.model.Reservation;
import com.library.reservation.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final RabbitTemplate rabbitTemplate;
    private final RestTemplate restTemplate;

    private static final String BOOK_CATALOGUE_SERVICE_URL = "http://book-catalogue-service:8081/api/books";

    /**
     * Create a new reservation after verifying book availability
     */
    @Transactional
    public ReservationDTO createReservation(CreateReservationRequest request) {
        log.info("Creating reservation for book ID: {} by user: {}", request.getBookId(), request.getUserId());

        // Check book availability using synchronous REST call to Book Catalogue Service
        try {
            String availabilityUrl = BOOK_CATALOGUE_SERVICE_URL + "/" + request.getBookId() + "/available";
            ResponseEntity<Boolean> response = restTemplate.getForEntity(availabilityUrl, Boolean.class);

            if (Boolean.FALSE.equals(response.getBody())) {
                log.warn("Book not available for reservation - Book ID: {}", request.getBookId());
                throw new RuntimeException("Book is not available for reservation");
            }
        } catch (Exception e) {
            log.error("Error checking book availability: {}", e.getMessage());
            throw new RuntimeException("Cannot verify book availability. Service may be down.");
        }

        // Create reservation record
        Reservation reservation = new Reservation(
                request.getBookId(),
                request.getUserId(),
                request.getUserName(),
                request.getBookTitle()
        );
        reservation.setStatus("CONFIRMED");
        Reservation savedReservation = reservationRepository.save(reservation);
        log.info("Reservation created with ID: {}", savedReservation.getId());

        // Publish availability update event to RabbitMQ
        // Decrement available copies by 1
        UpdateAvailabilityEvent event = new UpdateAvailabilityEvent(
                request.getBookId(),
                -1,  // Decrease by 1 copy
                "RESERVED"
        );
        publishAvailabilityEvent(event);
        log.info("Published availability update event for book ID: {}", request.getBookId());

        return convertToDTO(savedReservation);
    }

    /**
     * Get all reservations for a user
     */
    public List<ReservationDTO> getReservationsByUser(Long userId) {
        log.info("Fetching reservations for user ID: {}", userId);
        return reservationRepository.findByUserId(userId).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Get all reservations for a book
     */
    public List<ReservationDTO> getReservationsByBook(Long bookId) {
        log.info("Fetching reservations for book ID: {}", bookId);
        return reservationRepository.findByBookId(bookId).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Get a specific reservation by ID
     */
    public ReservationDTO getReservationById(Long reservationId) {
        log.info("Fetching reservation ID: {}", reservationId);
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("Reservation not found with ID: " + reservationId));
        return convertToDTO(reservation);
    }

    /**
     * Cancel a reservation and return availability
     */
    @Transactional
    public ReservationDTO cancelReservation(Long reservationId) {
        log.info("Cancelling reservation ID: {}", reservationId);
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("Reservation not found with ID: " + reservationId));

        if ("CANCELLED".equals(reservation.getStatus())) {
            log.warn("Reservation already cancelled - ID: {}", reservationId);
            throw new RuntimeException("Reservation is already cancelled");
        }

        reservation.setStatus("CANCELLED");
        Reservation updatedReservation = reservationRepository.save(reservation);

        // Publish availability update event to increase available copies
        UpdateAvailabilityEvent event = new UpdateAvailabilityEvent(
                reservation.getBookId(),
                1,  // Increase by 1 copy
                "CANCELLED"
        );
        publishAvailabilityEvent(event);
        log.info("Published cancellation event for reservation ID: {}", reservationId);

        return convertToDTO(updatedReservation);
    }

    /**
     * Mark reservation as picked up
     */
    @Transactional
    public ReservationDTO markAsPickedUp(Long reservationId) {
        log.info("Marking reservation as picked up - ID: {}", reservationId);
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("Reservation not found with ID: " + reservationId));

        reservation.setStatus("PICKED_UP");
        Reservation updatedReservation = reservationRepository.save(reservation);
        return convertToDTO(updatedReservation);
    }

    /**
     * Get all active reservations
     */
    public List<ReservationDTO> getActiveReservations() {
        log.info("Fetching all active reservations");
        return reservationRepository.findByStatus("CONFIRMED").stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Publish availability update event to RabbitMQ
     */
    private void publishAvailabilityEvent(UpdateAvailabilityEvent event) {
        rabbitTemplate.convertAndSend("availability-exchange", "book.availability.update", event);
        log.debug("Availability event published: {}", event);
    }

    /**
     * Convert Reservation entity to DTO
     */
    private ReservationDTO convertToDTO(Reservation reservation) {
        return new ReservationDTO(
                reservation.getId(),
                reservation.getBookId(),
                reservation.getUserId(),
                reservation.getStatus(),
                reservation.getCreatedAt(),
                reservation.getExpiryDate(),
                reservation.getUserName(),
                reservation.getBookTitle()
        );
    }
}