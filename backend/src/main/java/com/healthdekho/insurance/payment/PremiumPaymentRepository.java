package com.healthdekho.insurance.payment;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PremiumPaymentRepository extends JpaRepository<PremiumPayment, Long> {

    List<PremiumPayment> findByInstallment_IdInOrderByPaymentDateDesc(Collection<Long> installmentIds);
}