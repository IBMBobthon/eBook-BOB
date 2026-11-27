package com.bob.ebookstore.service;

import com.bob.ebookstore.config.AppProperties;
import com.bob.ebookstore.dto.CreateOrderRequest;
import com.bob.ebookstore.dto.OrderResponse;
import com.bob.ebookstore.dto.PageResponse;
import com.bob.ebookstore.entity.Address;
import com.bob.ebookstore.entity.Book;
import com.bob.ebookstore.entity.Cart;
import com.bob.ebookstore.entity.CartItem;
import com.bob.ebookstore.entity.CartStatus;
import com.bob.ebookstore.entity.Order;
import com.bob.ebookstore.entity.OrderItem;
import com.bob.ebookstore.entity.OrderStatus;
import com.bob.ebookstore.exception.BadRequestException;
import com.bob.ebookstore.exception.ConflictException;
import com.bob.ebookstore.exception.ResourceNotFoundException;
import com.bob.ebookstore.mapper.DtoMapper;
import com.bob.ebookstore.repository.AddressRepository;
import com.bob.ebookstore.repository.BookRepository;
import com.bob.ebookstore.repository.CartRepository;
import com.bob.ebookstore.repository.OrderRepository;
import com.bob.ebookstore.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class OrderService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    /** {@code created} is false when an earlier request with the same Idempotency-Key is replayed. */
    public record Creation(OrderResponse order, boolean created) {
    }

    private final OrderRepository orders;
    private final CartRepository carts;
    private final BookRepository books;
    private final AddressRepository addresses;
    private final UserRepository users;
    private final PaymentService paymentService;
    private final DtoMapper mapper;
    private final AppProperties props;
    private final Clock clock;

    /**
     * Turns the user's active cart into an order in PENDING_PAYMENT. Stock is taken with an atomic
     * conditional update, so concurrent orders cannot oversell; any failure rolls everything back.
     */
    public Creation create(Long userId, String idempotencyKey, CreateOrderRequest request) {
        if (!StringUtils.hasText(idempotencyKey) || idempotencyKey.length() > 64) {
            throw new BadRequestException("Idempotency-Key must be 1 to 64 characters");
        }
        Optional<Order> replay = orders.findByUserIdAndIdempotencyKey(userId, idempotencyKey);
        if (replay.isPresent()) {
            return new Creation(mapper.toOrder(replay.get()), false);
        }
        if (orders.existsByIdempotencyKey(idempotencyKey)) {
            throw new ConflictException("This Idempotency-Key has already been used");
        }

        Cart cart = carts.findByUserIdAndStatus(userId, CartStatus.ACTIVE)
                .filter(c -> !c.getItems().isEmpty())
                .orElseThrow(() -> new ConflictException("Your cart is empty"));
        Address address = addresses.findActiveByIdAndUser(request.addressId(), userId)
                .orElseThrow(() -> ResourceNotFoundException.of("Address", request.addressId()));

        Instant now = Instant.now(clock);
        Order order = new Order();
        order.setUser(users.getReferenceById(userId));
        order.setAddress(address);
        order.setShippingAddress(snapshot(address));
        order.setIdempotencyKey(idempotencyKey);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setPlacedAt(now);
        order.setCancellableUntil(now.plus(Duration.ofHours(props.order().cancelWindowHours())));
        order.setOrderNumber("EB-%d-%06d".formatted(LocalDate.now(clock).getYear(), orders.nextOrderSequence()));

        BigDecimal subtotal = ZERO;
        // fixed lock order (by book id) so concurrent checkouts cannot deadlock
        List<CartItem> cartItems = cart.getItems().stream()
                .sorted(Comparator.comparing(i -> i.getBook().getId())).toList();
        for (CartItem ci : cartItems) {
            Book book = ci.getBook();
            if (!book.isActive() || books.reserveStock(book.getId(), ci.getQuantity()) == 0) {
                throw new ConflictException("'" + book.getTitle() + "' does not have enough stock for "
                        + ci.getQuantity() + " copies");
            }
            OrderItem item = new OrderItem();
            item.setBook(book);
            item.setTitle(book.getTitle());
            item.setUnitPrice(book.getSalePrice());
            item.setQuantity(ci.getQuantity());
            item.setLineTotal(book.getSalePrice().multiply(BigDecimal.valueOf(ci.getQuantity())));
            order.addItem(item);
            subtotal = subtotal.add(item.getLineTotal());
        }

        BigDecimal shipping = subtotal.compareTo(props.order().freeShippingThreshold()) >= 0
                ? ZERO : props.order().shippingFee();
        order.setSubtotal(subtotal);
        order.setDiscountAmount(ZERO);
        order.setTaxAmount(ZERO);
        order.setShippingAmount(shipping);
        order.setTotalAmount(subtotal.add(shipping));

        cart.setStatus(CartStatus.CHECKED_OUT);
        cart.markUpdated(now);
        return new Creation(mapper.toOrder(orders.saveAndFlush(order)), true);
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> history(Long userId, OrderStatus status, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Order.desc("placedAt"), Sort.Order.desc("id")));
        Page<Order> result = status == null
                ? orders.findByUserId(userId, pageable)
                : orders.findByUserIdAndStatus(userId, status, pageable);
        return PageResponse.of(result, mapper::toOrder);
    }

    /**
     * Cancels a confirmed order inside its 48 hour window: puts the stock back and refunds the payment.
     * 409 when the order is not CONFIRMED, 422 when the window has passed.
     */
    public OrderResponse cancel(Long userId, Long orderId, String reason) {
        Order order = orders.findByIdAndUserForUpdate(orderId, userId)
                .orElseThrow(() -> ResourceNotFoundException.of("Order", orderId));
        order.cancel(Instant.now(clock), StringUtils.hasText(reason) ? reason.trim() : null);
        releaseStock(order);
        paymentService.refundIfPaid(order);
        return mapper.toOrder(order);
    }

    /** Cancels orders that were never paid, so their reserved stock is not held forever. */
    public int expireUnpaidOrders() {
        Instant now = Instant.now(clock);
        Instant cutoff = now.minus(Duration.ofMinutes(props.order().unpaidExpiryMinutes()));
        List<Order> stale = orders.findByStatusInAndPlacedAtBefore(
                List.of(OrderStatus.PENDING_PAYMENT, OrderStatus.PAYMENT_FAILED), cutoff);
        for (Order order : stale) {
            order.expireUnpaid(now);
            releaseStock(order);
        }
        if (!stale.isEmpty()) {
            log.info("Expired {} unpaid order(s)", stale.size());
        }
        return stale.size();
    }

    private void releaseStock(Order order) {
        for (OrderItem item : order.getItems()) {
            books.releaseStock(item.getBook().getId(), item.getQuantity());
        }
    }

    private static Map<String, Object> snapshot(Address a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("full_name", a.getFullName());
        m.put("line1", a.getLine1());
        if (a.getLine2() != null) {
            m.put("line2", a.getLine2());
        }
        m.put("city", a.getCity());
        m.put("state", a.getState());
        m.put("postal_code", a.getPostalCode());
        m.put("country_code", a.getCountryCode());
        return m;
    }
}
