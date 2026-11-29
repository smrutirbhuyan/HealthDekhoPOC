package com.healthdekho.insurance.product.repository;

import com.healthdekho.insurance.product.entity.InsuranceProduct;
import com.healthdekho.insurance.product.entity.PolicyType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InsuranceProductRepository extends JpaRepository<InsuranceProduct, Long> {

    List<InsuranceProduct> findByActiveTrueAndPolicyTypeInOrderByProductCodeAsc(List<PolicyType> policyTypes);

    Optional<InsuranceProduct> findByProductCodeAndActiveTrueAndPolicyTypeIn(
            String productCode, List<PolicyType> policyTypes);
}
