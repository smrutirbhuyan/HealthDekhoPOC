package com.healthdekho.insurance.policy.repository;

import com.healthdekho.insurance.policy.entity.CustomerPolicy;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CustomerPolicyRepository extends JpaRepository<CustomerPolicy, Long> {

    @Query(value = "SELECT nextval('policy_number_seq')", nativeQuery = true)
    Long nextPolicyNumber();

    boolean existsByCustomer_IdAndProduct_Id(Long customerId, Long productId);

    boolean existsByPolicyNumberIgnoreCase(String policyNumber);

    List<CustomerPolicy> findByCustomer_IdOrderByCreatedAtDesc(Long customerId);

    Optional<CustomerPolicy> findByPolicyNumberIgnoreCase(String policyNumber);

    Page<CustomerPolicy> findByPolicyNumberIgnoreCase(String policyNumber, Pageable pageable);

    Page<CustomerPolicy> findByCustomer_FullNameContainingIgnoreCase(String fullName, Pageable pageable);

    Page<CustomerPolicy> findByCustomer_IdAndCustomer_FullNameContainingIgnoreCase(
            Long customerId, String fullName, Pageable pageable);

    Page<CustomerPolicy> findByCustomer_IdAndPolicyNumberIgnoreCase(
            Long customerId, String policyNumber, Pageable pageable);

    Page<CustomerPolicy> findByCustomer_IdAndPolicyNumberIgnoreCaseAndCustomer_DateOfBirth(
            Long customerId, String policyNumber, LocalDate dateOfBirth, Pageable pageable);

    Page<CustomerPolicy> findByPolicyNumberIgnoreCaseAndCustomer_DateOfBirth(
            String policyNumber, LocalDate dateOfBirth, Pageable pageable);
}
