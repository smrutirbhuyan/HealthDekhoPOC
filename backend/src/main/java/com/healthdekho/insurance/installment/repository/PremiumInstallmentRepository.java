package com.healthdekho.insurance.installment.repository;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.healthdekho.insurance.installment.entity.PremiumInstallment;

public interface PremiumInstallmentRepository extends JpaRepository<PremiumInstallment, Long> {

    List<PremiumInstallment> findByPolicy_IdOrderByInstallmentNumberAsc(Long policyId);

    List<PremiumInstallment> findByPolicy_IdAndIdInOrderByDueDateAsc(Long policyId, Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select installment from PremiumInstallment installment "
            + "where installment.policy.id = :policyId and installment.id in :ids "
            + "order by installment.dueDate asc, installment.installmentNumber asc")
    List<PremiumInstallment> lockSelectedForPayment(@Param("policyId") Long policyId,
                                                   @Param("ids") Collection<Long> ids);
}