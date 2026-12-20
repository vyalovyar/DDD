package com.fastfood.network.purchasing.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record InspectDeliveryRequest(@NotNull Boolean accepted,
                                     @Valid List<InspectionLineRequest> lines) { }
