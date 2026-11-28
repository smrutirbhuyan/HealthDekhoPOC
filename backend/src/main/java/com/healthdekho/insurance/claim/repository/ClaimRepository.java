package com.healthdekho.insurance.claim.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.healthdekho.insurance.claim.entity.InsuranceClaim;

public interface ClaimRepository extends JpaRepository<InsuranceClaim, Long> {

    List<InsuranceClaim> findByCustomer_IdOrderByCreatedAtDesc(Long customerId);

    List<InsuranceClaim> findAllByOrderByCreatedAtDesc();

    Optional<InsuranceClaim> findByClaimNumber(String claimNumber);
}
