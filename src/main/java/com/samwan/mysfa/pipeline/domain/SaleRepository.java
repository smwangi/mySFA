package com.samwan.mysfa.pipeline.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface SaleRepository extends Repository<Sale, UUID>, JpaSpecificationExecutor<Sale> {

    Optional<Sale> findById(UUID id);

    Optional<Sale> findByOpportunityId(UUID opportunityId);

    Sale save(Sale sale);

    void delete(Sale sale);

    /** Total of the active sales in the period and currency, optionally for one country and/or seller. */
    @Query("""
            select coalesce(sum(s.amount.amount), 0) from Sale s
            where s.active = true and s.saleDate between :from and :to and s.amount.currency = :currency
              and (:countryId is null or s.countryId = :countryId)
              and (:userId is null or s.soldBy = :userId)
            """)
    BigDecimal total(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("currency") Currency currency,
            @Param("countryId") UUID countryId, @Param("userId") UUID userId);

    /** How many active sales in the period match but are in another currency, so are not counted. */
    @Query("""
            select count(s) from Sale s
            where s.active = true and s.saleDate between :from and :to and s.amount.currency <> :currency
              and (:countryId is null or s.countryId = :countryId)
              and (:userId is null or s.soldBy = :userId)
            """)
    long countInOtherCurrencies(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("currency") Currency currency,
            @Param("countryId") UUID countryId, @Param("userId") UUID userId);
}
