package com.snncoding.security.refresh.shop;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Service;

/**
 * The bookshop's business data, in memory: the catalogue, orders, and support tickets.
 * <p>
 * Kept deliberately small. Modules 03 and 04 are about who may call the API, not about the shop. Orders are kept per
 * customer, and the customer always comes from the verified token.
 */
@Service
public class BookshopService {

    private static final List<Book> CATALOGUE = List.of(
            new Book("978-0-13-468599-1", "Effective Java", "Joshua Bloch", new BigDecimal("45.00")),
            new Book("978-1-61729-875-6", "Spring in Action", "Craig Walls", new BigDecimal("49.99")),
            new Book("978-1-09-810432-3", "API Security in Action", "Neil Madden", new BigDecimal("54.99")));

    private static final List<String> TICKETS = List.of(
            "#1042 erin: order not delivered",
            "#1043 alice: wrong invoice address");

    private final Map<String, List<Order>> ordersByCustomer = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(1000);
    private final Clock clock;

    public BookshopService(Clock clock) {
        this.clock = clock;
    }

    public List<Book> catalogue() {
        return CATALOGUE;
    }

    public Optional<Book> book(String isbn) {
        return CATALOGUE.stream().filter(book -> book.isbn().equals(isbn)).findFirst();
    }

    public List<Order> ordersOf(String customer) {
        return List.copyOf(ordersByCustomer.getOrDefault(customer, List.of()));
    }

    public Order placeOrder(String customer, String isbn, int quantity) {
        Order order = new Order(ids.incrementAndGet(), customer, isbn, quantity, clock.instant());
        ordersByCustomer.computeIfAbsent(customer, key -> new CopyOnWriteArrayList<>()).add(order);
        return order;
    }

    public List<String> supportTickets() {
        return TICKETS;
    }
}
