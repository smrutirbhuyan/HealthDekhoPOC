package com.healthdekho.insurance.claim;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimRepository extends JpaRepository<InsuranceClaim, Long> {

    List<InsuranceClaim> findByCustomer_IdOrderByCreatedAtDesc(Long customerId);

    List<InsuranceClaim> findAllByOrderByCreatedAtDesc();

    Optional<InsuranceClaim> findByClaimNumber(String claimNumber);
}
