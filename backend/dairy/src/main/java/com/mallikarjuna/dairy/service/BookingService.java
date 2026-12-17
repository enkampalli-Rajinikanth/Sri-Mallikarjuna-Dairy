
package com.mallikarjuna.dairy.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mallikarjuna.dairy.dto.BookingRequest;
import com.mallikarjuna.dairy.entity.Booking;
import com.mallikarjuna.dairy.entity.Customer;
import com.mallikarjuna.dairy.entity.Product;
import com.mallikarjuna.dairy.repository.BookingRepository;
import com.mallikarjuna.dairy.repository.CustomerRepository;
import com.mallikarjuna.dairy.repository.ProductRepository;

@Service
public class BookingService {

    private static final Set<String> VALID_DELIVERY_TYPES = Set.of(
            "Home Delivery - Daily",
            "Home Delivery - Once",
            "Customer Pickup - Daily",
            "Customer Pickup - Once"
    );

    private final BookingRepository bookingRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;

    public BookingService(
            BookingRepository bookingRepository,
            CustomerRepository customerRepository,
            ProductRepository productRepository) {

        this.bookingRepository = bookingRepository;
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
    }

    // =========================================
    // CREATE BOOKING
    // =========================================

    @Transactional
    public Booking createBooking(BookingRequest request) {

        if (request == null) {
            throw new RuntimeException("Booking details are required");
        }

        // 1. Validate delivery type

        String deliveryType = request.getDeliveryType();

        if (deliveryType == null || deliveryType.isBlank()) {
            throw new RuntimeException("Please select a delivery type");
        }

        deliveryType = deliveryType.trim();

        if (!VALID_DELIVERY_TYPES.contains(deliveryType)) {
            throw new RuntimeException(
                    "Invalid delivery type. Please select Home Delivery - Daily, "
                    + "Home Delivery - Once, Customer Pickup - Daily, "
                    + "or Customer Pickup - Once."
            );
        }

        // Store the normalized value in the booking request.
        request.setDeliveryType(deliveryType);

        boolean homeDelivery = deliveryType.startsWith("Home Delivery");

        boolean customerPickup = deliveryType.startsWith("Customer Pickup");

        // 2. Validate address only for home delivery

        if (homeDelivery
                && (request.getAddress() == null
                || request.getAddress().isBlank())) {

            throw new RuntimeException(
                    "Delivery address is required for home delivery"
            );
        }

        // 3. Validate customer details

        if (request.getPhone() == null
                || !request.getPhone().matches("[6-9][0-9]{9}")) {

            throw new RuntimeException("Please enter a valid mobile number");
        }

        if (request.getName() == null || request.getName().isBlank()) {
            throw new RuntimeException("Customer name is required");
        }

        // 4. Find existing customer

        Customer customer =
                customerRepository.findByPhone(request.getPhone());

        // 5. Create or update customer

        if (customer == null) {

            customer = new Customer();

            customer.setName(request.getName());
            customer.setPhone(request.getPhone());

            if (homeDelivery) {
                customer.setAddress(request.getAddress());
                customer.setArea(request.getArea());
            }

            customer = customerRepository.save(customer);

        } else {

            customer.setName(request.getName());

            // Pickup must not overwrite the saved address.

            if (homeDelivery) {
                customer.setAddress(request.getAddress());
                customer.setArea(request.getArea());
            }

            customer = customerRepository.save(customer);
        }

        // 6. Find product

        Product product = productRepository
                .findById(request.getProductId())
                .orElseThrow(() ->
                        new RuntimeException("Product not found"));

        // 7. Validate product and quantity

        if (!product.isAvailable()) {
            throw new RuntimeException("Product is unavailable");
        }

        if (request.getQuantity() <= 0) {
            throw new RuntimeException(
                    "Quantity must be greater than zero"
            );
        }

        // 8. Calculate total using database price

        BigDecimal total = BigDecimal.valueOf(product.getPrice())
                .multiply(BigDecimal.valueOf(request.getQuantity()));

        // 9. Create booking

        Booking booking = new Booking();

        booking.setCustomer(customer);
        booking.setProduct(product);
        booking.setQuantity(request.getQuantity());
        booking.setTotalAmount(total);
        booking.setDeliveryType(deliveryType);
        booking.setStatus("New");
        booking.setNotes(request.getNotes());
        booking.setBookingDate(LocalDateTime.now());

        // 10. Save booking

        return bookingRepository.save(booking);
    }

    // =========================================
    // GET CUSTOMER BOOKINGS
    // =========================================

    @Transactional(readOnly = true)
    public List<Booking> getCustomerBookings(String phone) {

        return bookingRepository
                .findByCustomer_PhoneOrderByBookingDateDesc(phone);
    }

    // =========================================
    // GET ALL BOOKINGS
    // =========================================

    @Transactional(readOnly = true)
    public List<Booking> getAllBookings() {

        return bookingRepository.findAll();
    }

    // =========================================
    // UPDATE BOOKING STATUS
    // =========================================

    @Transactional
    public Booking updateStatus(Long id, String status) {

        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("Booking not found"));

        if (!"New".equals(status)
                && !"Delivered".equals(status)
                && !"Cancelled".equals(status)) {

            throw new RuntimeException("Invalid booking status");
        }

        booking.setStatus(status);

        return bookingRepository.save(booking);
    }

    // =========================================
    // GET CUSTOMER NAME BY PHONE
    // =========================================

    public String getCustomerNameByPhone(String phone) {

        Customer customer =
                customerRepository.findByPhone(phone);

        if (customer == null) {
            return null;
        }

        return customer.getName();
    }

    // =========================================
    // CANCEL BOOKING
    // =========================================

    @Transactional
    public Booking cancelBooking(Long bookingId) {

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() ->
                        new RuntimeException("Booking not found"));

        if ("Cancelled".equalsIgnoreCase(booking.getStatus())) {
            throw new RuntimeException(
                    "This order is already cancelled"
            );
        }

        if ("Delivered".equalsIgnoreCase(booking.getStatus())) {
            throw new RuntimeException(
                    "Delivered orders cannot be cancelled"
            );
        }

        booking.setStatus("Cancelled");

        return bookingRepository.save(booking);
    }
}
