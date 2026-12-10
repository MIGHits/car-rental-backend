package com.carrental.booking.web.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CanBookRequest {
    @NotNull
    public UUID carId;
    @NotNull
    @Future(message = "rentFrom must be in the future")
    public Instant rentFrom;
    @NotNull
    @Future(message = "rentTo must be in the future")
    public Instant rentTo;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @AssertTrue(message = "rentTo must be after rentFrom")
    public boolean isPeriodValid() {
        return rentFrom == null || rentTo == null || rentTo.isAfter(rentFrom);
    }
}
