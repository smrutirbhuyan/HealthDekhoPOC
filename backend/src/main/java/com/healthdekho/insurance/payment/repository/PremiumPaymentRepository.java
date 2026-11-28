package com.healthdekho.insurance.payment.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.healthdekho.insurance.payment.entity.PremiumPayment;

public interface PremiumPaymentRepository extends JpaRepository<PremiumPayment, Long> {

    List<PremiumPayment> findByInstallment_IdInOrderByPaymentDateDesc(Collection<Long> installmentIds);
}