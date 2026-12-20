package org.sanmarcux.samples.sakila.dao.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

import static jakarta.persistence.GenerationType.IDENTITY;

/**
 * A copy held for a customer until {@code expiresAt}. Confirming it sets {@code rental}.
 */
@Entity
@Table(name = "reservation", catalog = "sakila")
public class Reservation {

    @Id
    @GeneratedValue(strategy = IDENTITY)
    @Column(name = "reservation_id")
    private Integer reservationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inventory_id", nullable = false)
    private Inventory inventory;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "staff_id", nullable = false)
    private Staff staff;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rental_id")
    private Rental rental;

    protected Reservation() {
    }

    public Reservation(Inventory inventory, Customer customer, Staff staff, LocalDateTime expiresAt) {
        this.inventory = inventory;
        this.customer = customer;
        this.staff = staff;
        this.expiresAt = expiresAt;
    }

    public Integer getReservationId() {
        return reservationId;
    }

    public Inventory getInventory() {
        return inventory;
    }

    public Customer getCustomer() {
        return customer;
    }

    public Staff getStaff() {
        return staff;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public Rental getRental() {
        return rental;
    }

    public void setRental(Rental rental) {
        this.rental = rental;
    }
}
