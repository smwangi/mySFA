package com.samwan.mysfa.services;

import static org.assertj.core.api.Assertions.assertThat;

import com.samwan.mysfa.model.AccountTypes;
import com.samwan.mysfa.model.VisitModes;
import com.samwan.mysfa.services.impl.AccountTypeServiceImpl;
import com.samwan.mysfa.services.impl.VisitModeServiceImpl;
import java.math.BigInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

/**
 * Exercises the generic service layer against an in-memory H2 database, covering both kinds of
 * {@code isactive} column: real booleans (VisitModes) and Oracle-style 0/1 numbers (AccountTypes).
 *
 * <p>The schema comes from the real Flyway migrations (H2 in PostgreSQL mode) and Hibernate
 * validates the entities against it, so entity/migration drift fails this test.
 */
@DataJpaTest(properties = {
        "spring.test.database.replace=none",
        "spring.datasource.url=jdbc:h2:mem:mysfa;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@Import({VisitModeServiceImpl.class, AccountTypeServiceImpl.class})
class AbstractBaseServiceTest {

    @Autowired
    VisitModeService visitModeService;

    @Autowired
    AccountTypeService accountTypeService;

    Long walkInId;
    Long plannedId;
    Long retiredId;
    Long customerId;
    Long prospectId;
    Long oldId;

    @BeforeEach
    void seed() {
        walkInId = visitModeService.create(visitMode("Walk in", true)).getModeId();
        plannedId = visitModeService.create(visitMode("Planned", true)).getModeId();
        retiredId = visitModeService.create(visitMode("Retired", false)).getModeId();

        customerId = accountTypeService.create(accountType("Customer", BigInteger.ONE)).getAccountTypeId();
        prospectId = accountTypeService.create(accountType("Prospect", BigInteger.ONE)).getAccountTypeId();
        oldId = accountTypeService.create(accountType("Old", BigInteger.ZERO)).getAccountTypeId();
    }

    @Test
    void createAssignsIdFromSequenceAndIgnoresClientId() {
        VisitModes mode = visitMode("Phone call", true);
        mode.setModeId(999_999L);

        VisitModes created = visitModeService.create(mode);

        assertThat(created.getModeId()).isNotNull().isNotEqualTo(999_999L);
        assertThat(visitModeService.fetchOne(999_999L)).isNull();
        assertThat(visitModeService.fetchOne(created.getModeId()).getName()).isEqualTo("Phone call");
    }

    @Test
    void fetchOneReturnsNullWhenMissing() {
        assertThat(visitModeService.fetchOne(-1L)).isNull();
    }

    @Test
    void fetchAllFiltersBooleanIsActive() {
        assertThat(visitModeService.fetchAll(true)).extracting(VisitModes::getModeId).containsExactlyInAnyOrder(walkInId, plannedId);
        assertThat(visitModeService.fetchAll(false)).extracting(VisitModes::getModeId).containsExactly(retiredId);
        assertThat(visitModeService.fetchAll(null)).hasSize(3);
    }

    @Test
    void fetchAllFiltersNumericIsActive() {
        assertThat(accountTypeService.fetchAll(true)).extracting(AccountTypes::getAccountTypeId).containsExactlyInAnyOrder(customerId, prospectId);
        assertThat(accountTypeService.fetchAll(false)).extracting(AccountTypes::getAccountTypeId).containsExactly(oldId);
    }

    @Test
    void replaceOverwritesExistingRow() {
        VisitModes replacement = visitMode("Walk-in", false);

        assertThat(visitModeService.replace(walkInId, replacement)).isPresent();

        VisitModes stored = visitModeService.fetchOne(walkInId);
        assertThat(stored.getName()).isEqualTo("Walk-in");
        assertThat(stored.getIsactive()).isFalse();
        assertThat(visitModeService.fetchAll(null)).hasSize(3);
    }

    @Test
    void replaceReturnsEmptyWhenIdDoesNotExist() {
        assertThat(visitModeService.replace(-1L, visitMode("Ghost", true))).isEmpty();
        assertThat(visitModeService.fetchAll(null)).hasSize(3);
    }

    private static VisitModes visitMode(String name, boolean active) {
        VisitModes mode = new VisitModes();
        mode.setName(name);
        mode.setIsactive(active);
        return mode;
    }

    private static AccountTypes accountType(String type, BigInteger active) {
        AccountTypes accountType = new AccountTypes();
        accountType.setAType(type);
        accountType.setIsactive(active);
        accountType.setIsdeleted(BigInteger.ZERO);
        return accountType;
    }
}
