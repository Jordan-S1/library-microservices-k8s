package com.library.reservation.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReservationDTO {
    private Long id;
    private Long bookId;
    private Long userId;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime expiryDate;
    private String userName;
    private String bookTitle;
}
