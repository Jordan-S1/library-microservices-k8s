package com.library.reservation.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "reservations")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long bookId;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private String status; // PENDING, CONFIRMED, CANCELLED, PICKED_UP, RETURNED

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column
    private LocalDateTime expiryDate;

    @Column
    private String userName;

    @Column
    private String bookTitle;

    public Reservation(Long bookId, Long userId, String userName, String bookTitle) {
        this.bookId = bookId;
        this.userId = userId;
        this.userName = userName;
        this.bookTitle = bookTitle;
        this.status = "PENDING";
        this.createdAt = LocalDateTime.now();
        this.expiryDate = LocalDateTime.now().plusDays(7); // Reservation valid for 7 days
    }
}