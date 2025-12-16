package com.bookservice.service;

import com.bookservice.model.Book;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import jakarta.annotation.PostConstruct;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.regex.Pattern;

@Service
public class BookService {
    private static final Logger log = LoggerFactory.getLogger(BookService.class);
    
    private static final String[] AUTHORS = {
        "Толстой Л.Н.", "Достоевский Ф.М.", "Пушкин А.С.", "Чехов А.П.", "Булгаков М.А.",
        "Тургенев И.С.", "Гоголь Н.В.", "Лермонтов М.Ю.", "Горький М.", "Шолохов М.А."
    };
    
    private static final String[] GENRES = {
        "Роман", "Повесть", "Рассказ", "Драма", "Поэма"
    };

    // Оптимизированные структуры: кэш коллекции и индекс по автору
    private volatile List<Book> cachedAllBooks;
    private volatile java.util.Map<String, List<Book>> authorIndex;

    @PostConstruct
    public void init() {
        long t0 = System.currentTimeMillis();
        cachedAllBooks = generateLargeBookCollection();
        authorIndex = buildAuthorIndex(cachedAllBooks);
        log.info("Инициализация данных: {} книг, индекс авторов {} за {} мс",
                cachedAllBooks.size(), authorIndex.size(), System.currentTimeMillis() - t0);
    }

    /**
     * НЕОПТИМАЛЬНАЯ ЛОГИКА:
     * 1. При каждом запросе генерируется коллекция из 200,000 книг
     * 2. Используется сложный regex с backtracking для поиска
     * 3. Многократная сериализация/десериализация через строки
     * 4. Последовательный перебор всех элементов
     */
    public Flux<Book> findBooksByAuthor(String authorQuery) {
        log.info("Начинается оптимизированный поиск книг по автору: {}", authorQuery);
        long startTime = System.currentTimeMillis();

        if (authorQuery == null || authorQuery.isBlank()) {
            return Flux.empty();
        }

        String normalized = authorQuery.trim().toLowerCase();

        // Сначала используем индекс точных авторов
        List<Book> exact = authorIndex.getOrDefault(normalized, java.util.Collections.emptyList());

        // Если нужен частичный поиск (contains/startsWith), просматриваем кэш коллекции
        List<Book> result;
        if (exact.isEmpty()) {
            result = new ArrayList<>();
            for (Book book : cachedAllBooks) {
                String a = book.getAuthor();
                if (a == null) continue;
                String al = a.toLowerCase();
                // Быстрая проверка без regex
                if (al.startsWith(normalized) || al.contains(normalized)) {
                    result.add(book);
                }
            }
        } else {
            result = exact;
        }

        long endTime = System.currentTimeMillis();
        log.info("Найдено {} книг за {} мс (оптимизировано)", result.size(), endTime - startTime);
        return Flux.fromIterable(result);
    }

    /**
     * Генерация большой коллекции книг (200,000 элементов)
     */
    private List<Book> generateLargeBookCollection() {
        List<Book> books = new ArrayList<>(200_000);
        Random random = new Random(42); // фиксированный seed для воспроизводимости
        
        for (long i = 1; i <= 200_000; i++) {
            String author = AUTHORS[random.nextInt(AUTHORS.length)];
            String genre = GENRES[random.nextInt(GENRES.length)];
            
            Book book = new Book(
                i,
                "Книга №" + i,
                author,
                genre,
                1800 + random.nextInt(225),
                100.0 + random.nextDouble() * 900.0
            );
            books.add(book);
        }
        
        return books;
    }

    private java.util.Map<String, List<Book>> buildAuthorIndex(List<Book> books) {
        java.util.Map<String, List<Book>> map = new java.util.HashMap<>();
        for (Book b : books) {
            if (b.getAuthor() == null) continue;
            String key = b.getAuthor().toLowerCase();
            map.computeIfAbsent(key, k -> new ArrayList<>()).add(b);
        }
        return map;
    }

    /**
     * Неэффективная сериализация в CSV (каждый раз заново)
     */
    private String bookToCsv(Book book) {
        // Оставлено для совместимости, не используется в оптимизированном поиске
        return String.format("%d,%s,%s,%s,%d,%.2f",
            book.getId(),
            book.getTitle(),
            book.getAuthor(),
            book.getGenre(),
            book.getYear(),
            book.getPrice()
        );
    }

    /**
     * Неэффективная десериализация из CSV (каждый раз заново)
     */
    private Book csvToBook(String csv) {
        // Оставлено для совместимости, не используется в оптимизированном поиске
        String[] parts = csv.split(",");
        Book book = new Book();
        book.setId(Long.parseLong(parts[0]));
        book.setTitle(parts[1]);
        book.setAuthor(parts[2]);
        book.setGenre(parts[3]);
        book.setYear(Integer.parseInt(parts[4]));
        book.setPrice(Double.parseDouble(parts[5]));
        return book;
    }
}
