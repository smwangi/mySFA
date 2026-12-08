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

    @BeforeEach
    void seed() {
        visitModeService.save(visitMode(1L, "Walk in", true));
        visitModeService.save(visitMode(2L, "Planned", true));
        visitModeService.save(visitMode(3L, "Retired", false));

        accountTypeService.save(accountType(1L, "Customer", BigInteger.ONE));
        accountTypeService.save(accountType(2L, "Prospect", BigInteger.ONE));
        accountTypeService.save(accountType(3L, "Old", BigInteger.ZERO));
    }

    @Test
    void fetchOneReturnsSavedEntity() {
        VisitModes found = visitModeService.fetchOne(2L);
        assertThat(found).isNotNull();
        assertThat(found.getName()).isEqualTo("Planned");
    }

    @Test
    void fetchOneReturnsNullWhenMissing() {
        assertThat(visitModeService.fetchOne(99L)).isNull();
    }

    @Test
    void fetchAllFiltersBooleanIsActive() {
        assertThat(visitModeService.fetchAll(true)).extracting(VisitModes::getModeId).containsExactlyInAnyOrder(1L, 2L);
        assertThat(visitModeService.fetchAll(false)).extracting(VisitModes::getModeId).containsExactly(3L);
        assertThat(visitModeService.fetchAll(null)).hasSize(3);
    }

    @Test
    void fetchAllFiltersNumericIsActive() {
        assertThat(accountTypeService.fetchAll(true)).extracting(AccountTypes::getAccountTypeId).containsExactlyInAnyOrder(1L, 2L);
        assertThat(accountTypeService.fetchAll(false)).extracting(AccountTypes::getAccountTypeId).containsExactly(3L);
    }

    @Test
    void updateChangesExistingRow() {
        VisitModes mode = visitModeService.fetchOne(1L);
        mode.setName("Walk-in");
        visitModeService.update(mode);
        assertThat(visitModeService.fetchOne(1L).getName()).isEqualTo("Walk-in");
    }

    private static VisitModes visitMode(long id, String name, boolean active) {
        VisitModes mode = new VisitModes(id);
        mode.setName(name);
        mode.setIsactive(active);
        return mode;
    }

    private static AccountTypes accountType(long id, String type, BigInteger active) {
        AccountTypes accountType = new AccountTypes(id);
        accountType.setAType(type);
        accountType.setIsactive(active);
        accountType.setIsdeleted(BigInteger.ZERO);
        return accountType;
    }
}
