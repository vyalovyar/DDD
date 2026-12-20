package com.fastfood.network.analytics.dto;

public record OutboxStatusInfo(long pending, long processed, long retrying) { }
