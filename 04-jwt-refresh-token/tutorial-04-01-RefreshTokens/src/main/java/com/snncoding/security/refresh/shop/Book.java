package com.snncoding.security.refresh.shop;

import java.math.BigDecimal;

/** A book of the catalogue. */
public record Book(String isbn, String title, String author, BigDecimal price) {
}
