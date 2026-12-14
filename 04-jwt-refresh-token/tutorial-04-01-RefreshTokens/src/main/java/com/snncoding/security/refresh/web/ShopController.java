package com.snncoding.security.refresh.web;

import com.snncoding.security.refresh.shop.Book;
import com.snncoding.security.refresh.shop.BookshopService;
import com.snncoding.security.refresh.shop.Order;
import com.snncoding.security.refresh.user.UserAccountRepository;
import com.snncoding.security.refresh.web.dto.UserSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * The bookshop's endpoints, one per access rule of SecurityConfig.
 * <table>
 *   <tr><td>GET /api/public/books</td><td>everybody</td></tr>
 *   <tr><td>GET, POST /api/orders</td><td>role USER</td></tr>
 *   <tr><td>GET /api/support/tickets</td><td>role SUPPORT or ADMIN</td></tr>
 *   <tr><td>GET /api/admin/users</td><td>role ADMIN</td></tr>
 * </table>
 */
@RestController
public class ShopController {

    /** The body of {@code POST /api/orders}. There is no customer field: the customer is the token's user. */
    public record OrderRequest(@NotBlank String isbn, @Min(1) @Max(10) int quantity) {
    }

    private final BookshopService shop;
    private final UserAccountRepository users;

    public ShopController(BookshopService shop, UserAccountRepository users) {
        this.shop = shop;
        this.users = users;
    }

    @Operation(summary = "The catalogue (public)")
    @SecurityRequirements
    @GetMapping("/api/public/books")
    public List<Book> books() {
        return shop.catalogue();
    }

    @Operation(summary = "My orders (role USER)")
    @GetMapping("/api/orders")
    public List<Order> myOrders(@AuthenticationPrincipal String username) {
        return shop.ordersOf(username);
    }

    /** 03.10: a POST without a CSRF token. Safe, because only the Authorization header authenticates it. */
    @Operation(summary = "Place an order (role USER)")
    @PostMapping("/api/orders")
    public ResponseEntity<Order> placeOrder(@AuthenticationPrincipal String username,
                                            @Valid @RequestBody OrderRequest request) {
        if (shop.book(request.isbn()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown ISBN " + request.isbn());
        }
        Order order = shop.placeOrder(username, request.isbn(), request.quantity());
        return ResponseEntity.created(URI.create("/api/orders/" + order.id())).body(order);
    }

    @Operation(summary = "Open support tickets (role SUPPORT or ADMIN)")
    @GetMapping("/api/support/tickets")
    public List<String> tickets() {
        return shop.supportTickets();
    }

    @Operation(summary = "All users (role ADMIN)")
    @GetMapping("/api/admin/users")
    @Transactional(readOnly = true)
    public List<UserSummaryResponse> users() {
        return users.findAllByOrderByUsernameAsc().stream().map(UserSummaryResponse::of).toList();
    }
}
