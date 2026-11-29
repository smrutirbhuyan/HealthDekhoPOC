package com.healthdekho.insurance.common.dto;

import java.time.OffsetDateTime;

public record ApiError(OffsetDateTime timestamp, int status, String error, String message) {}
