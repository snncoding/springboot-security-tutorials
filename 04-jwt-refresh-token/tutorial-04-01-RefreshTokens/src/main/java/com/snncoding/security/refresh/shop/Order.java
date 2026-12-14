package com.snncoding.security.refresh.shop;

import java.time.Instant;

/** An order of one customer. {@code customer} is the user name from the token, never from the request body. */
public record Order(long id, String customer, String isbn, int quantity, Instant createdAt) {
}
