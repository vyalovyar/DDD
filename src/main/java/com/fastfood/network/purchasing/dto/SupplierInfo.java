package com.fastfood.network.purchasing.dto;

import java.util.UUID;

public record SupplierInfo(UUID id, String name, String contactName, String phone, String email) { }
