package com.healthdekho.insurance.customer.dto;

import java.time.LocalDate;
import java.util.Set;

public record Profile(
    Long customerId,
    String email,
    String fullName,
    LocalDate dateOfBirth,
    String phone,
    Set<String> roles
) {}
