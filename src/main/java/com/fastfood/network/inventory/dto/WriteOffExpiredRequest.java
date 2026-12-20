package com.fastfood.network.inventory.dto;

import java.time.LocalDate;

public record WriteOffExpiredRequest(LocalDate asOfDate) { }
