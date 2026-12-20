package org.sanmarcux.samples.sakila.business.impl;

import org.modelmapper.ModelMapper;
import org.sanmarcux.samples.sakila.business.LateFeePolicy;
import org.sanmarcux.samples.sakila.business.RentalBusiness;
import org.sanmarcux.samples.sakila.business.RentalModelAssembler;
import org.sanmarcux.samples.sakila.dao.PaymentRepository;
import org.sanmarcux.samples.sakila.dao.RentalRepository;
import org.sanmarcux.samples.sakila.dao.StaffRepository;
import org.sanmarcux.samples.sakila.dao.model.Payment;
import org.sanmarcux.samples.sakila.dao.model.Rental;
import org.sanmarcux.samples.sakila.dao.model.Staff;
import org.sanmarcux.samples.sakila.dto.RentalDTO;
import org.sanmarcux.samples.sakila.exceptions.ResourceNotFoundException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Service
public class RentalBusinessImpl implements RentalBusiness {

    private final RentalRepository rentalRepository;
    private final PaymentRepository paymentRepository;
    private final StaffRepository staffRepository;
    private final LateFeePolicy lateFeePolicy;
    private final RentalModelAssembler assembler;
    private final PagedResourcesAssembler<Rental> pagedAssembler;
    private final ModelMapper modelMapper;
    private final Clock clock;

    public RentalBusinessImpl(RentalRepository rentalRepository, PaymentRepository paymentRepository, StaffRepository staffRepository, LateFeePolicy lateFeePolicy, RentalModelAssembler assembler, PagedResourcesAssembler<Rental> pagedAssembler, ModelMapper modelMapper, Clock clock) {
        this.rentalRepository = rentalRepository;
        this.paymentRepository = paymentRepository;
        this.staffRepository = staffRepository;
        this.lateFeePolicy = lateFeePolicy;
        this.assembler = assembler;
        this.pagedAssembler = pagedAssembler;
        this.modelMapper = modelMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    @Override
    public EntityModel<RentalDTO> get(final Integer rentalId) {
        return rentalRepository.findById(rentalId)
                .map(this::toModel)
                .orElseThrow(() -> new ResourceNotFoundException("Rental not found"));
    }

    @Transactional(readOnly = true)
    @Override
    public EntityModel<RentalDTO> findOpen(final Integer inventoryId) {
        return rentalRepository.findFirstByInventoryInventoryIdAndReturnDateIsNullOrderByRentalIdDesc(inventoryId)
                .map(this::toModel)
                .orElseThrow(() -> new ResourceNotFoundException("That copy is not rented"));
    }

    @Transactional(readOnly = true)
    @Override
    public PagedModel<EntityModel<RentalDTO>> findOverdue(final Integer customerId, final Pageable pageable) {
        // The query owns the order (by title, as in the Sakila manual), so drop any ?sort=.
        Pageable unsorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        return pagedAssembler.toModel(
                rentalRepository.findOverdue(customerId, LocalDate.now(clock).atStartOfDay(), unsorted), this::toModel);
    }

    // The row lock makes a double click wait for the first request, so the second one finds the
    // return date already set. The late fee is paid at the counter, hence a payment right away.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    @Override
    public EntityModel<RentalDTO> giveBack(final Integer rentalId, final String username) {
        Rental rental = rentalRepository.findAndLock(rentalId)
                .orElseThrow(() -> new ResourceNotFoundException("Rental not found"));

        if (rental.getReturnDate() == null) {
            // DATETIME has no fraction and MySQL rounds it, which could land in the future.
            rental.setReturnDate(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));

            BigDecimal fee = lateFeePolicy.fee(rental, LocalDate.now(clock));
            if (fee.signum() > 0) {
                Payment payment = new Payment();
                payment.setRental(rental);
                payment.setCustomer(rental.getCustomer());
                payment.setStaff(resolveStaff(username));
                payment.setAmount(fee);
                paymentRepository.save(payment);
            }
        }

        return toModel(rental);
    }

    private Staff resolveStaff(final String username) {
        return staffRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Staff not found"));
    }

    private EntityModel<RentalDTO> toModel(final Rental rental) {
        LocalDate today = LocalDate.now(clock);
        RentalDTO dto = modelMapper.map(rental, RentalDTO.class);
        dto.setDueDate(lateFeePolicy.dueDate(rental));
        dto.setDaysLate(lateFeePolicy.daysLate(rental, today));
        dto.setLateFee(lateFeePolicy.fee(rental, today));
        return assembler.toModel(dto);
    }
}
