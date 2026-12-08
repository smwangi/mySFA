package com.samwan.mysfa.services;

import static org.assertj.core.api.Assertions.assertThat;

import com.samwan.mysfa.TestcontainersConfiguration;
import com.samwan.mysfa.model.Opportunities;
import com.samwan.mysfa.services.impl.OpportunityServiceImpl;
import java.math.BigInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Exercises the legacy generic service layer through one of the resources that still use it
 * (opportunities, with an Oracle-style 0/1 {@code isactive} column). Deleted with that layer once
 * the pipeline context replaces it (Phase 8).
 *
 * <p>Runs on real PostgreSQL (Testcontainers). The schema comes from the Flyway migrations and
 * Hibernate validates the entities against it, so entity/migration drift fails this test.
 */
@DataJpaTest(properties = {
        "spring.test.database.replace=none",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@Import({TestcontainersConfiguration.class, OpportunityServiceImpl.class})
class AbstractBaseServiceTest {

    @Autowired
    OpportunityService opportunityService;

    @Autowired
    TestEntityManager entityManager;

    @Autowired
    JdbcTemplate jdbc;

    Long wonId;
    Long openId;
    Long closedId;

    @BeforeEach
    void seed() {
        wonId = opportunityService.create(deal("Big deal", BigInteger.ONE)).getOpportunityId();
        openId = opportunityService.create(deal("Pilot", BigInteger.ONE)).getOpportunityId();
        closedId = opportunityService.create(deal("Old deal", BigInteger.ZERO)).getOpportunityId();
    }

    @Test
    void createAssignsIdFromSequenceAndIgnoresClientId() {
        Opportunities deal = deal("Renewal", BigInteger.ONE);
        deal.setOpportunityId(999_999L);

        Opportunities created = opportunityService.create(deal);

        assertThat(created.getOpportunityId()).isNotNull().isNotEqualTo(999_999L);
        assertThat(opportunityService.fetchOne(999_999L)).isNull();
        assertThat(opportunityService.fetchOne(created.getOpportunityId()).getOName()).isEqualTo("Renewal");
    }

    @Test
    void fetchOneReturnsNullWhenMissing() {
        assertThat(opportunityService.fetchOne(-1L)).isNull();
    }

    @Test
    void fetchAllFiltersNumericIsActive() {
        assertThat(opportunityService.fetchAll(true)).extracting(Opportunities::getOpportunityId).containsExactlyInAnyOrder(wonId, openId);
        assertThat(opportunityService.fetchAll(false)).extracting(Opportunities::getOpportunityId).containsExactly(closedId);
        assertThat(opportunityService.fetchAll(null)).hasSize(3);
    }

    @Test
    void replaceOverwritesExistingRow() {
        assertThat(opportunityService.replace(wonId, deal("Bigger deal", BigInteger.ZERO))).isPresent();

        Opportunities stored = opportunityService.fetchOne(wonId);
        assertThat(stored.getOName()).isEqualTo("Bigger deal");
        assertThat(stored.getIsactive()).isEqualTo(BigInteger.ZERO);
        assertThat(opportunityService.fetchAll(null)).hasSize(3);
    }

    @Test
    void replaceReturnsEmptyWhenIdDoesNotExist() {
        assertThat(opportunityService.replace(-1L, deal("Ghost", BigInteger.ONE))).isEmpty();
        assertThat(opportunityService.fetchAll(null)).hasSize(3);
    }

    @Test
    void deleteHidesRowFromEveryRead() {
        assertThat(opportunityService.delete(wonId)).isTrue();

        assertThat(opportunityService.fetchOne(wonId)).isNull();
        assertThat(opportunityService.fetchAll(null)).extracting(Opportunities::getOpportunityId).containsExactlyInAnyOrder(openId, closedId);
        assertThat(opportunityService.fetchAll(true)).extracting(Opportunities::getOpportunityId).containsExactly(openId);
        assertThat(opportunityService.replace(wonId, deal("Back again", BigInteger.ONE))).isEmpty();
        assertThat(opportunityService.delete(wonId)).as("deleting twice").isFalse();
    }

    @Test
    void deleteKeepsRowWithDeletedAtTimestamp() {
        opportunityService.delete(wonId);
        entityManager.flush();

        Integer rows = jdbc.queryForObject(
                "select count(*) from opportunities where opportunity_id = ? and deleted_at is not null", Integer.class, wonId);
        assertThat(rows).isEqualTo(1);
    }

    @Test
    void deleteReturnsFalseWhenIdDoesNotExist() {
        assertThat(opportunityService.delete(-1L)).isFalse();
    }

    private static Opportunities deal(String name, BigInteger active) {
        Opportunities deal = new Opportunities();
        deal.setOName(name);
        deal.setIsactive(active);
        return deal;
    }
}
