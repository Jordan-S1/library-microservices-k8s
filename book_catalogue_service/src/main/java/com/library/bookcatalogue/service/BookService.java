package com.library.bookcatalogue.service;

import com.library.bookcatalogue.dto.BookDTO;
import com.library.bookcatalogue.dto.UpdateAvailabilityEvent;
import com.library.bookcatalogue.model.Book;
import com.library.bookcatalogue.repository.BookRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class BookService {

    private final BookRepository bookRepository;

    /**
     * Get all books in the catalogue
     */
    public List<BookDTO> getAllBooks() {
        log.info("Fetching all books from catalogue");
        return bookRepository.findAll().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Get a book by ID
     */
    public BookDTO getBookById(Long id) {
        log.info("Fetching book with id: {}", id);
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Book not found with id: " + id));
        return convertToDTO(book);
    }

    /**
     * Get a book by ISBN
     */
    public BookDTO getBookByIsbn(String isbn) {
        log.info("Fetching book with ISBN: {}", isbn);
        Book book = bookRepository.findByIsbn(isbn)
                .orElseThrow(() -> new RuntimeException("Book not found with ISBN: " + isbn));
        return convertToDTO(book);
    }

    /**
     * Search books by author
     */
    public List<BookDTO> getBooksByAuthor(String author) {
        log.info("Searching books by author: {}", author);
        return bookRepository.findByAuthor(author).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Search books by genre
     */
    public List<BookDTO> getBooksByGenre(String genre) {
        log.info("Searching books by genre: {}", genre);
        return bookRepository.findByGenre(genre).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Search books by title
     */
    public List<BookDTO> searchBooksByTitle(String title) {
        log.info("Searching books by title: {}", title);
        return bookRepository.findByTitleContainingIgnoreCase(title).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Create a new book in the catalogue
     */
    @Transactional
    public BookDTO createBook(BookDTO bookDTO) {
        log.info("Creating new book: {}", bookDTO.getTitle());
        Book book = new Book(
                bookDTO.getTitle(),
                bookDTO.getAuthor(),
                bookDTO.getIsbn(),
                bookDTO.getTotalCopies(),
                bookDTO.getDescription(),
                bookDTO.getGenre()
        );
        Book savedBook = bookRepository.save(book);
        return convertToDTO(savedBook);
    }

    /**
     * Update book availability when reservation is made or cancelled
     * This is called via RabbitMQ message from Reservation Service
     */
    @Transactional
    @RabbitListener(queues = "book-availability-queue")
    public void updateBookAvailability(UpdateAvailabilityEvent event) {
        log.info("Received availability update event for book ID: {} - Change: {}",
                event.getBookId(), event.getChangeInCopies());

        Book book = bookRepository.findById(event.getBookId())
                .orElseThrow(() -> new RuntimeException("Book not found with id: " + event.getBookId()));

        int newAvailable = book.getAvailableCopies() + event.getChangeInCopies();

        if (newAvailable < 0 || newAvailable > book.getTotalCopies()) {
            log.error("Invalid availability update. Current: {}, Requested change: {}",
                    book.getAvailableCopies(), event.getChangeInCopies());
            throw new RuntimeException("Invalid availability update");
        }

        book.setAvailableCopies(newAvailable);
        bookRepository.save(book);
        log.info("Book availability updated. Available copies now: {}", newAvailable);
    }

    /**
     * Check if book has available copies
     */
    public boolean isBookAvailable(Long bookId) {
        log.debug("Checking availability for book ID: {}", bookId);
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new RuntimeException("Book not found"));
        return book.getAvailableCopies() > 0;
    }

    /**
     * Get available copies count
     */
    public Integer getAvailableCopies(Long bookId) {
        log.debug("Fetching available copies for book ID: {}", bookId);
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new RuntimeException("Book not found"));
        return book.getAvailableCopies();
    }

    /**
     * Convert Book entity to DTO
     */
    private BookDTO convertToDTO(Book book) {
        return new BookDTO(
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getIsbn(),
                book.getTotalCopies(),
                book.getAvailableCopies(),
                book.getDescription(),
                book.getGenre()
        );
    }
}