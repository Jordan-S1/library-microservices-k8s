package com.library.bookcatalogue.controller;

import com.library.bookcatalogue.dto.BookDTO;
import com.library.bookcatalogue.service.BookService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/books")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class BookController {

    private final BookService bookService;

    /**
     * Get all books in the catalogue
     */
    @GetMapping
    public ResponseEntity<List<BookDTO>> getAllBooks() {
        log.info("GET request: fetch all books");
        return ResponseEntity.ok(bookService.getAllBooks());
    }

    /**
     * Get a specific book by ID
     */
    @GetMapping("/{id}")
    public ResponseEntity<BookDTO> getBookById(@PathVariable Long id) {
        log.info("GET request: fetch book by ID {}", id);
        try {
            BookDTO book = bookService.getBookById(id);
            return ResponseEntity.ok(book);
        } catch (RuntimeException e) {
            log.error("Book not found: {}", e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Get a book by ISBN
     */
    @GetMapping("/isbn/{isbn}")
    public ResponseEntity<BookDTO> getBookByIsbn(@PathVariable String isbn) {
        log.info("GET request: fetch book by ISBN {}", isbn);
        try {
            BookDTO book = bookService.getBookByIsbn(isbn);
            return ResponseEntity.ok(book);
        } catch (RuntimeException e) {
            log.error("Book not found: {}", e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Search books by author
     */
    @GetMapping("/author/{author}")
    public ResponseEntity<List<BookDTO>> getBooksByAuthor(@PathVariable String author) {
        log.info("GET request: fetch books by author {}", author);
        return ResponseEntity.ok(bookService.getBooksByAuthor(author));
    }

    /**
     * Search books by genre
     */
    @GetMapping("/genre/{genre}")
    public ResponseEntity<List<BookDTO>> getBooksByGenre(@PathVariable String genre) {
        log.info("GET request: fetch books by genre {}", genre);
        return ResponseEntity.ok(bookService.getBooksByGenre(genre));
    }

    /**
     * Search books by title (partial match)
     */
    @GetMapping("/search")
    public ResponseEntity<List<BookDTO>> searchByTitle(@RequestParam String title) {
        log.info("GET request: search books by title {}", title);
        return ResponseEntity.ok(bookService.searchBooksByTitle(title));
    }

    /**
     * Create a new book
     */
    @PostMapping
    public ResponseEntity<BookDTO> createBook(@RequestBody BookDTO bookDTO) {
        log.info("POST request: create new book {}", bookDTO.getTitle());
        BookDTO createdBook = bookService.createBook(bookDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdBook);
    }

    /**
     * Check if a book is available (for Reservation Service)
     */
    @GetMapping("/{id}/available")
    public ResponseEntity<Boolean> isBookAvailable(@PathVariable Long id) {
        log.info("GET request: check availability for book ID {}", id);
        try {
            boolean available = bookService.isBookAvailable(id);
            return ResponseEntity.ok(available);
        } catch (RuntimeException e) {
            log.error("Error checking availability: {}", e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Get available copies count (for Reservation Service)
     */
    @GetMapping("/{id}/available-count")
    public ResponseEntity<Integer> getAvailableCopies(@PathVariable Long id) {
        log.info("GET request: get available copies count for book ID {}", id);
        try {
            Integer count = bookService.getAvailableCopies(id);
            return ResponseEntity.ok(count);
        } catch (RuntimeException e) {
            log.error("Error getting available count: {}", e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Health check endpoint
     */
    @GetMapping("/health/status")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Book Catalogue Service is running");
    }
}