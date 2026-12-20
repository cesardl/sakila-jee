package org.sanmarcux.samples.sakila.business.impl;

import org.sanmarcux.samples.sakila.business.RentalBusiness;
import org.sanmarcux.samples.sakila.business.ReservationBusiness;
import org.sanmarcux.samples.sakila.business.ReservationModelAssembler;
import org.sanmarcux.samples.sakila.business.Saved;
import org.sanmarcux.samples.sakila.controller.FilmRestController;
import org.sanmarcux.samples.sakila.controller.ReservationRestController;
import org.sanmarcux.samples.sakila.dao.*;
import org.sanmarcux.samples.sakila.dao.model.*;
import org.sanmarcux.samples.sakila.dto.AvailabilityDTO;
import org.sanmarcux.samples.sakila.dto.RentalDTO;
import org.sanmarcux.samples.sakila.dto.ReservationDTO;
import org.sanmarcux.samples.sakila.dto.ReservationRequest;
import org.sanmarcux.samples.sakila.exceptions.CustomerNotFoundException;
import org.sanmarcux.samples.sakila.exceptions.FilmNotFoundException;
import org.sanmarcux.samples.sakila.exceptions.RentalConflictException;
import org.sanmarcux.samples.sakila.exceptions.ResourceNotFoundException;
import org.springframework.hateoas.EntityModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/**
 * Both writes follow the same three rules:
 * <ol>
 * <li>Lock first, then check. READ_COMMITTED matters: under MySQL's default REPEATABLE_READ the
 * checks would keep seeing the data from before the wait for the lock.</li>
 * <li>Lock in the same order (reservation, customer, copy), so two requests cannot deadlock.</li>
 * <li>Read the clock after the locks, so waiting for one cannot revive an expired hold.</li>
 * </ol>
 */
@Service
public class ReservationBusinessImpl implements ReservationBusiness {

    private static final Duration HOLD = Duration.ofMinutes(10);

    private final ReservationRepository reservationRepository;
    private final InventoryRepository inventoryRepository;
    private final RentalRepository rentalRepository;
    private final PaymentRepository paymentRepository;
    private final CustomerRepository customerRepository;
    private final FilmRepository filmRepository;
    private final StaffRepository staffRepository;
    private final RentalBusiness rentalBusiness;
    private final ReservationModelAssembler assembler;
    private final Clock clock;

    public ReservationBusinessImpl(ReservationRepository reservationRepository,
                                   InventoryRepository inventoryRepository,
                                   RentalRepository rentalRepository,
                                   PaymentRepository paymentRepository,
                                   CustomerRepository customerRepository,
                                   FilmRepository filmRepository,
                                   StaffRepository staffRepository,
                                   RentalBusiness rentalBusiness,
                                   ReservationModelAssembler assembler,
                                   Clock clock) {
        this.reservationRepository = reservationRepository;
        this.inventoryRepository = inventoryRepository;
        this.rentalRepository = rentalRepository;
        this.paymentRepository = paymentRepository;
        this.customerRepository = customerRepository;
        this.filmRepository = filmRepository;
        this.staffRepository = staffRepository;
        this.rentalBusiness = rentalBusiness;
        this.assembler = assembler;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    @Override
    public EntityModel<AvailabilityDTO> availability(final Integer filmId, final String username) {
        Film film = resolveFilm(filmId);
        Integer storeId = resolveStaff(username).getStore().getStoreId();
        int available = inventoryRepository.findFree(filmId, storeId, LocalDateTime.now(clock)).size();

        EntityModel<AvailabilityDTO> model = EntityModel.of(
                new AvailabilityDTO(filmId, film.getTitle(), storeId, available, film.getRentalRate(),
                        film.getRentalDuration(), LocalDate.now(clock).plusDays(film.getRentalDuration())),
                linkTo(methodOn(FilmRestController.class).getFilm(filmId)).slash("availability").withSelfRel(),
                linkTo(methodOn(FilmRestController.class).getFilm(filmId)).withRel("film"));
        if (available > 0) {
            model.add(linkTo(ReservationRestController.class).withRel("reserve"));
        }
        return model;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    @Override
    public Saved<ReservationDTO> reserve(final ReservationRequest request, final String username) {
        Staff staff = resolveStaff(username);
        Integer storeId = staff.getStore().getStoreId();
        resolveFilm(request.filmId());

        // The customer lock makes a double click wait, so it finds the first reservation.
        Customer customer = lockCustomerWhoMayRent(request.customerId());
        inventoryRepository.lockCopies(request.filmId(), storeId);
        LocalDateTime now = LocalDateTime.now(clock);

        List<Reservation> active = reservationRepository.findActive(request.customerId(), request.filmId(), storeId, now);
        if (!active.isEmpty()) {
            return new Saved<>(toModel(active.getFirst()), false);
        }

        Inventory copy = inventoryRepository.findFree(request.filmId(), storeId, now).stream().findFirst()
                .orElseThrow(() -> new RentalConflictException("Out of stock"));

        // DATETIME keeps no fraction; truncating here makes both answers show the same time.
        LocalDateTime expiresAt = now.plus(HOLD).truncatedTo(ChronoUnit.SECONDS);
        Reservation reservation = reservationRepository.save(new Reservation(copy, customer, staff, expiresAt));
        return new Saved<>(toModel(reservation), true);
    }

    @Transactional(readOnly = true)
    @Override
    public EntityModel<ReservationDTO> get(final Integer reservationId) {
        return reservationRepository.findById(reservationId)
                .map(this::toModel)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    @Override
    public Saved<RentalDTO> confirm(final Integer reservationId, final String username) {
        Reservation reservation = reservationRepository.findAndLock(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));

        if (reservation.getRental() != null) {
            return new Saved<>(rentalBusiness.get(reservation.getRental().getRentalId()), false);
        }

        Customer customer = lockCustomerWhoMayRent(reservation.getCustomer().getCustomerId());
        Inventory copy = inventoryRepository.lockCopy(reservation.getInventory().getInventoryId());
        if (!reservation.getExpiresAt().isAfter(LocalDateTime.now(clock))) {
            throw new RentalConflictException("The reservation has expired");
        }

        Staff staff = resolveStaff(username);

        Rental rental = new Rental();
        rental.setInventory(copy);
        rental.setCustomer(customer);
        rental.setStaff(staff);
        rentalRepository.save(rental);

        // The price comes from the film, never from the client.
        Payment payment = new Payment();
        payment.setRental(rental);
        payment.setCustomer(customer);
        payment.setStaff(staff);
        payment.setAmount(copy.getFilm().getRentalRate());
        paymentRepository.save(payment);

        reservation.setRental(rental);

        return new Saved<>(rentalBusiness.get(rental.getRentalId()), true);
    }

    private Customer lockCustomerWhoMayRent(final Integer customerId) {
        Customer customer = customerRepository.findAndLock(customerId)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));

        if (!customer.isActive()) {
            throw new RentalConflictException("The customer is inactive");
        }
        if (rentalRepository.countOverdue(customerId, LocalDate.now(clock).atStartOfDay()) > 0) {
            throw new RentalConflictException("The customer has overdue DVDs");
        }
        return customer;
    }

    private Film resolveFilm(final Integer filmId) {
        return filmRepository.findById(filmId).orElseThrow(() -> new FilmNotFoundException(filmId));
    }

    private Staff resolveStaff(final String username) {
        return staffRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Staff not found"));
    }

    private EntityModel<ReservationDTO> toModel(final Reservation reservation) {
        Inventory copy = reservation.getInventory();
        Film film = copy.getFilm();
        Rental rental = reservation.getRental();
        // By hand: ModelMapper cannot fill a record, and nearly every field is nested.
        return assembler.toModel(new ReservationDTO(reservation.getReservationId(),
                reservation.getCustomer().getCustomerId(), film.getFilmId(), film.getTitle(), copy.getInventoryId(),
                film.getRentalRate(), film.getRentalDuration(), reservation.getExpiresAt(),
                rental == null ? null : rental.getRentalId()));
    }
}
