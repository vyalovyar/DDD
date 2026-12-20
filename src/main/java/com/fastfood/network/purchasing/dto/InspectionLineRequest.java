package com.fastfood.network.purchasing.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

public record InspectionLineRequest(@NotNull UUID deliveryLineId, @NotNull LocalDate expirationDate) { }
