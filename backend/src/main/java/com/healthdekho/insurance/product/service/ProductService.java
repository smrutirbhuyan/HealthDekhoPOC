package com.healthdekho.insurance.product.service;

import java.time.Period;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.healthdekho.insurance.customer.entity.Customer;
import com.healthdekho.insurance.policy.repository.CustomerPolicyRepository;
import com.healthdekho.insurance.product.entity.InsuranceProduct;
import com.healthdekho.insurance.product.entity.PolicyType;
import com.healthdekho.insurance.product.entity.PremiumFrequency;
import com.healthdekho.insurance.product.repository.InsuranceProductRepository;

@Service
@Transactional(readOnly = true)
public class ProductService {

    private static final List<PolicyType> SUPPORTED_POLICY_TYPES = List.of(PolicyType.values());

    private final InsuranceProductRepository products;
    private final CustomerPolicyRepository policies;

    public ProductService(InsuranceProductRepository products, CustomerPolicyRepository policies) {
        this.products = products;
        this.policies = policies;
    }

    public List<ProductView> availableFor(Customer customer) {
        Set<Long> ownedProductIds = policies.findByCustomer_IdOrderByCreatedAtDesc(customer.getId()).stream()
                .map(policy -> policy.getProduct().getId())
                .collect(Collectors.toSet());
        int age = Period.between(customer.getDateOfBirth(), java.time.LocalDate.now()).getYears();
        return products.findByActiveTrueAndPolicyTypeInOrderByProductCodeAsc(SUPPORTED_POLICY_TYPES).stream()
                .filter(product -> !ownedProductIds.contains(product.getId()))
                .filter(product -> age >= product.getMinEntryAge() && age <= product.getMaxEntryAge())
                .map(product -> view(product, age))
                .toList();
    }

    public List<InsuranceProduct> eligibleFor(Customer customer) {
        int age = Period.between(customer.getDateOfBirth(), java.time.LocalDate.now()).getYears();
        return eligibleFor(customer, age);
    }

    public List<InsuranceProduct> eligibleFor(Customer customer, int age) {
        Set<Long> ownedProductIds = policies.findByCustomer_IdOrderByCreatedAtDesc(customer.getId()).stream()
                .map(policy -> policy.getProduct().getId())
                .collect(Collectors.toSet());
        return products.findByActiveTrueAndPolicyTypeInOrderByProductCodeAsc(SUPPORTED_POLICY_TYPES).stream()
                .filter(product -> !ownedProductIds.contains(product.getId()))
                .filter(product -> age >= product.getMinEntryAge() && age <= product.getMaxEntryAge())
                .toList();
    }

    public InsuranceProduct requireActive(String productCode) {
        return products.findByProductCodeAndActiveTrueAndPolicyTypeIn(productCode, SUPPORTED_POLICY_TYPES)
                .orElseThrow(() -> com.healthdekho.insurance.common.ApiException.notFound("Active product was not found"));
    }

    private ProductView view(InsuranceProduct product, int age) {
        boolean eligible = age >= product.getMinEntryAge() && age <= product.getMaxEntryAge();
        return new ProductView(product.getProductCode(), product.getPolicyName(), product.getPolicyType(),
                product.getTermMonths(), product.getSumInsured(), product.getPremiumFrequency(),
                product.getPremiumAmount(), eligible, product.getMinEntryAge(), product.getMaxEntryAge());
    }

    public record ProductView(String productCode, String policyName, PolicyType policyType, int termMonths,
                              java.math.BigDecimal sumInsured, PremiumFrequency premiumFrequency,
                              java.math.BigDecimal premiumAmount, boolean eligible, int minEntryAge, int maxEntryAge) {}
}