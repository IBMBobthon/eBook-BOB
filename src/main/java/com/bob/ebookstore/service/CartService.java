package com.bob.ebookstore.service;

import com.bob.ebookstore.dto.AddCartItemRequest;
import com.bob.ebookstore.dto.CartResponse;
import com.bob.ebookstore.dto.UpdateCartItemRequest;
import com.bob.ebookstore.entity.Book;
import com.bob.ebookstore.entity.Cart;
import com.bob.ebookstore.entity.CartItem;
import com.bob.ebookstore.entity.CartStatus;
import com.bob.ebookstore.exception.BadRequestException;
import com.bob.ebookstore.exception.ConflictException;
import com.bob.ebookstore.exception.ResourceNotFoundException;
import com.bob.ebookstore.mapper.DtoMapper;
import com.bob.ebookstore.repository.BookRepository;
import com.bob.ebookstore.repository.CartRepository;
import com.bob.ebookstore.repository.UserRepository;
import com.bob.ebookstore.security.AuthUser;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * The cart belongs to the signed-in user, or to a guest session ({@code X-Session-Id}).
 * When a bearer token is sent the session id is ignored.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class CartService {

    static final int MAX_QUANTITY_PER_BOOK = 20;

    private final CartRepository carts;
    private final BookRepository books;
    private final UserRepository users;
    private final DtoMapper mapper;
    private final Clock clock;

    @Transactional(readOnly = true)
    public CartResponse getCart(AuthUser user, String sessionId) {
        return findCart(user, sessionId).map(mapper::toCart).orElseGet(mapper::emptyCart);
    }

    public CartResponse addItem(AuthUser user, String sessionId, AddCartItemRequest request) {
        Book book = books.findActiveById(request.bookId())
                .orElseThrow(() -> ResourceNotFoundException.of("Book", request.bookId()));
        Cart cart = findCart(user, sessionId).orElseGet(() -> newCart(user, sessionId));

        CartItem item = cart.findItemByBook(book.getId());
        int newQuantity = request.quantity() + (item == null ? 0 : item.getQuantity());
        checkQuantity(book, newQuantity);

        if (item == null) {
            item = new CartItem();
            item.setBook(book);
            item.setQuantity(newQuantity);
            cart.addItem(item);
        } else {
            item.setQuantity(newQuantity);
        }
        return save(cart);
    }

    public CartResponse updateItem(AuthUser user, String sessionId, Long itemId, UpdateCartItemRequest request) {
        Cart cart = findCart(user, sessionId).orElseThrow(() -> ResourceNotFoundException.of("Cart item", itemId));
        CartItem item = cart.findItem(itemId);
        if (item == null) {
            throw ResourceNotFoundException.of("Cart item", itemId);
        }
        checkQuantity(item.getBook(), request.quantity());
        item.setQuantity(request.quantity());
        return save(cart);
    }

    public CartResponse removeItem(AuthUser user, String sessionId, Long itemId) {
        Cart cart = findCart(user, sessionId).orElseThrow(() -> ResourceNotFoundException.of("Cart item", itemId));
        CartItem item = cart.findItem(itemId);
        if (item == null) {
            throw ResourceNotFoundException.of("Cart item", itemId);
        }
        cart.getItems().remove(item); // orphanRemoval deletes the row
        return save(cart);
    }

    // ------------------------------------------------------------------ helpers
    private CartResponse save(Cart cart) {
        cart.markUpdated(Instant.now(clock));
        return mapper.toCart(carts.saveAndFlush(cart));
    }

    private static void checkQuantity(Book book, int quantity) {
        if (quantity > MAX_QUANTITY_PER_BOOK) {
            throw new ConflictException("At most " + MAX_QUANTITY_PER_BOOK + " copies of a book can be in the cart");
        }
        if (quantity > book.getStockQty()) {
            throw new ConflictException("Only " + book.getStockQty() + " copies of '" + book.getTitle()
                    + "' are available");
        }
    }

    private Optional<Cart> findCart(AuthUser user, String sessionId) {
        if (user != null) {
            return carts.findByUserIdAndStatus(user.id(), CartStatus.ACTIVE);
        }
        return carts.findBySessionIdAndStatus(requireSession(sessionId), CartStatus.ACTIVE);
    }

    private Cart newCart(AuthUser user, String sessionId) {
        Cart cart = new Cart();
        if (user != null) {
            cart.setUser(users.getReferenceById(user.id()));
        } else {
            cart.setSessionId(requireSession(sessionId));
        }
        return cart;
    }

    private static String requireSession(String sessionId) {
        if (!StringUtils.hasText(sessionId)) {
            throw new BadRequestException("The X-Session-Id header is required when you are not signed in");
        }
        if (sessionId.length() > 64) {
            throw new BadRequestException("X-Session-Id must be at most 64 characters");
        }
        return sessionId;
    }
}
