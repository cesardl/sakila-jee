package org.sanmarcux.samples.sakila.dto;

import jakarta.validation.constraints.NotNull;

public record ReservationRequest(@NotNull Integer filmId, @NotNull Integer customerId) {
}
