package com.samwan.mysfa.services;

import static org.assertj.core.api.Assertions.assertThat;

import com.samwan.mysfa.TestcontainersConfiguration;
import com.samwan.mysfa.model.Usergroups;
import com.samwan.mysfa.services.impl.RoleServiceImpl;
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
 * (roles, with an Oracle-style 0/1 {@code isactive} column). Deleted with that layer once the
 * identity and pipeline contexts replace the remaining legacy resources.
 *
 * <p>Runs on real PostgreSQL (Testcontainers). The schema comes from the Flyway migrations and
 * Hibernate validates the entities against it, so entity/migration drift fails this test.
 */
@DataJpaTest(properties = {
        "spring.test.database.replace=none",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@Import({TestcontainersConfiguration.class, RoleServiceImpl.class})
class AbstractBaseServiceTest {

    @Autowired
    RoleService roleService;

    @Autowired
    TestEntityManager entityManager;

    @Autowired
    JdbcTemplate jdbc;

    Long salesId;
    Long managersId;
    Long retiredId;

    @BeforeEach
    void seed() {
        salesId = roleService.create(role("Sales", BigInteger.ONE)).getGroupId();
        managersId = roleService.create(role("Managers", BigInteger.ONE)).getGroupId();
        retiredId = roleService.create(role("Retired", BigInteger.ZERO)).getGroupId();
    }

    @Test
    void createAssignsIdFromSequenceAndIgnoresClientId() {
        Usergroups role = role("Field", BigInteger.ONE);
        role.setGroupId(999_999L);

        Usergroups created = roleService.create(role);

        assertThat(created.getGroupId()).isNotNull().isNotEqualTo(999_999L);
        assertThat(roleService.fetchOne(999_999L)).isNull();
        assertThat(roleService.fetchOne(created.getGroupId()).getGName()).isEqualTo("Field");
    }

    @Test
    void fetchOneReturnsNullWhenMissing() {
        assertThat(roleService.fetchOne(-1L)).isNull();
    }

    @Test
    void fetchAllFiltersNumericIsActive() {
        assertThat(roleService.fetchAll(true)).extracting(Usergroups::getGroupId).containsExactlyInAnyOrder(salesId, managersId);
        assertThat(roleService.fetchAll(false)).extracting(Usergroups::getGroupId).containsExactly(retiredId);
        assertThat(roleService.fetchAll(null)).hasSize(3);
    }

    @Test
    void replaceOverwritesExistingRow() {
        assertThat(roleService.replace(salesId, role("Sales team", BigInteger.ZERO))).isPresent();

        Usergroups stored = roleService.fetchOne(salesId);
        assertThat(stored.getGName()).isEqualTo("Sales team");
        assertThat(stored.getIsactive()).isEqualTo(BigInteger.ZERO);
        assertThat(roleService.fetchAll(null)).hasSize(3);
    }

    @Test
    void replaceReturnsEmptyWhenIdDoesNotExist() {
        assertThat(roleService.replace(-1L, role("Ghost", BigInteger.ONE))).isEmpty();
        assertThat(roleService.fetchAll(null)).hasSize(3);
    }

    @Test
    void deleteHidesRowFromEveryRead() {
        assertThat(roleService.delete(salesId)).isTrue();

        assertThat(roleService.fetchOne(salesId)).isNull();
        assertThat(roleService.fetchAll(null)).extracting(Usergroups::getGroupId).containsExactlyInAnyOrder(managersId, retiredId);
        assertThat(roleService.fetchAll(true)).extracting(Usergroups::getGroupId).containsExactly(managersId);
        assertThat(roleService.replace(salesId, role("Back again", BigInteger.ONE))).isEmpty();
        assertThat(roleService.delete(salesId)).as("deleting twice").isFalse();
    }

    @Test
    void deleteKeepsRowWithDeletedAtTimestamp() {
        roleService.delete(salesId);
        entityManager.flush();

        Integer rows = jdbc.queryForObject(
                "select count(*) from usergroups where group_id = ? and deleted_at is not null", Integer.class, salesId);
        assertThat(rows).isEqualTo(1);
    }

    @Test
    void deleteReturnsFalseWhenIdDoesNotExist() {
        assertThat(roleService.delete(-1L)).isFalse();
    }

    private static Usergroups role(String name, BigInteger active) {
        Usergroups role = new Usergroups();
        role.setGName(name);
        role.setIsactive(active);
        return role;
    }
}
