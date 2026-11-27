package com.bob.ebookstore.mapper;

import com.bob.ebookstore.dto.AddressRequest;
import com.bob.ebookstore.dto.AddressResponse;
import com.bob.ebookstore.dto.AuthorSummary;
import com.bob.ebookstore.dto.BookDetail;
import com.bob.ebookstore.dto.BookSummary;
import com.bob.ebookstore.dto.CartItemResponse;
import com.bob.ebookstore.dto.CartResponse;
import com.bob.ebookstore.dto.CategorySummary;
import com.bob.ebookstore.dto.OrderItemResponse;
import com.bob.ebookstore.dto.OrderResponse;
import com.bob.ebookstore.dto.PaymentResponse;
import com.bob.ebookstore.dto.RelatedBook;
import com.bob.ebookstore.dto.ShippingAddressDto;
import com.bob.ebookstore.dto.UserProfile;
import com.bob.ebookstore.entity.Address;
import com.bob.ebookstore.entity.Author;
import com.bob.ebookstore.entity.Book;
import com.bob.ebookstore.entity.Cart;
import com.bob.ebookstore.entity.CartItem;
import com.bob.ebookstore.entity.Category;
import com.bob.ebookstore.entity.Order;
import com.bob.ebookstore.entity.Payment;
import com.bob.ebookstore.entity.User;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Entity to DTO conversion. Call it inside a transaction: lazy associations are read here. */
@Component
@RequiredArgsConstructor
public class DtoMapper {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final Clock clock;

    // ---------------------------------------------------------------- users
    public UserProfile toProfile(User u) {
        return new UserProfile(u.getId(), u.getEmail(), u.getFirstName(), u.getLastName(), u.getPhone(),
                u.getRole(), u.getCreatedAt(), u.getLastLoginAt());
    }

    // ---------------------------------------------------------------- books
    public AuthorSummary toAuthor(Author a) {
        return new AuthorSummary(a.getId(), a.getName());
    }

    public CategorySummary toCategory(Category c) {
        return new CategorySummary(c.getId(), c.getName(), c.getSlug());
    }

    private List<AuthorSummary> authors(Book b) {
        return b.getAuthors().stream()
                .sorted(Comparator.comparing(Author::getId))
                .map(this::toAuthor)
                .toList();
    }

    private static boolean inStock(Book b) {
        return b.isActive() && b.getStockQty() > 0;
    }

    public BookSummary toBookSummary(Book b) {
        return new BookSummary(b.getId(), b.getIsbn(), b.getTitle(), authors(b), b.getCategory().getId(),
                b.getCoverUrl(), b.getMrp(), b.getSalePrice(), b.getAvgRating(), b.getRatingCount(), inStock(b));
    }

    public BookDetail toBookDetail(Book b) {
        return new BookDetail(b.getId(), b.getIsbn(), b.getTitle(), authors(b), b.getCategory().getId(),
                b.getCoverUrl(), b.getMrp(), b.getSalePrice(), b.getAvgRating(), b.getRatingCount(), inStock(b),
                b.getDescription(), toCategory(b.getCategory()), b.getPublisher(), b.getLanguage(), b.getFormat(),
                b.getPages(), b.getPublishedOn(), b.getStockQty());
    }

    public RelatedBook toRelated(Book b, BigDecimal score, String reason) {
        return new RelatedBook(b.getId(), b.getIsbn(), b.getTitle(), authors(b), b.getCategory().getId(),
                b.getCoverUrl(), b.getMrp(), b.getSalePrice(), b.getAvgRating(), b.getRatingCount(), inStock(b),
                score, reason);
    }

    // ---------------------------------------------------------------- cart
    public CartResponse emptyCart() {
        return new CartResponse(null, List.of(), 0, ZERO, null);
    }

    public CartResponse toCart(Cart cart) {
        List<CartItemResponse> items = cart.getItems().stream().map(this::toCartItem).toList();
        int count = items.stream().mapToInt(CartItemResponse::quantity).sum();
        BigDecimal subtotal = items.stream().map(CartItemResponse::lineTotal).reduce(ZERO, BigDecimal::add);
        return new CartResponse(cart.getId(), items, count, subtotal, cart.getUpdatedAt());
    }

    private CartItemResponse toCartItem(CartItem i) {
        BigDecimal unit = i.getBook().getSalePrice();
        return new CartItemResponse(i.getId(), toBookSummary(i.getBook()), i.getQuantity(), unit,
                unit.multiply(BigDecimal.valueOf(i.getQuantity())));
    }

    // ---------------------------------------------------------------- orders
    public OrderResponse toOrder(Order o) {
        List<OrderItemResponse> items = o.getItems().stream()
                .map(i -> new OrderItemResponse(i.getId(), i.getBook().getId(), i.getTitle(), i.getUnitPrice(),
                        i.getQuantity(), i.getLineTotal()))
                .toList();
        return new OrderResponse(o.getId(), o.getOrderNumber(), o.getStatus(), items,
                toShippingAddress(o.getShippingAddress()), o.getSubtotal(), o.getDiscountAmount(), o.getTaxAmount(),
                o.getShippingAmount(), o.getTotalAmount(), o.getPlacedAt(), o.getCancellableUntil(),
                o.isCancellableAt(Instant.now(clock)), o.getCancelledAt(), o.getCancelReason());
    }

    private static ShippingAddressDto toShippingAddress(Map<String, Object> m) {
        if (m == null) {
            return null;
        }
        return new ShippingAddressDto(str(m, "full_name"), str(m, "line1"), str(m, "line2"), str(m, "city"),
                str(m, "state"), str(m, "postal_code"), str(m, "country_code"));
    }

    private static String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v == null ? null : v.toString();
    }

    // ---------------------------------------------------------------- payments
    public PaymentResponse toPayment(Payment p) {
        return new PaymentResponse(p.getId(), p.getOrder().getId(), p.getMethod(), p.getAmount(), p.getCurrency(),
                p.getStatus(), p.getGatewayTxnId(), p.getCardLast4(), p.getFailureReason(), p.getPaidAt(),
                p.getCreatedAt());
    }

    // ---------------------------------------------------------------- addresses
    public AddressResponse toAddress(Address a) {
        return new AddressResponse(a.getId(), a.getLabel(), a.getFullName(), a.getPhone(), a.getLine1(),
                a.getLine2(), a.getLandmark(), a.getCity(), a.getState(), a.getPostalCode(), a.getCountryCode(),
                a.isDefaultAddress(), a.getCreatedAt(), a.getUpdatedAt());
    }

    /** Copies the editable fields. The default flag is handled by the service. */
    public void apply(AddressRequest r, Address a) {
        a.setLabel(r.label());
        a.setFullName(r.fullName().trim());
        a.setPhone(r.phone());
        a.setLine1(r.line1().trim());
        a.setLine2(r.line2());
        a.setLandmark(r.landmark());
        a.setCity(r.city().trim());
        a.setState(r.state().trim());
        a.setPostalCode(r.postalCode().trim());
        a.setCountryCode(r.countryCode() == null ? "IN" : r.countryCode());
    }
}
