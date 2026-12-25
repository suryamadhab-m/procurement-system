package com.vidzai.procurement;

import com.vidzai.procurement.repository.DepartmentRepository;
import com.vidzai.procurement.repository.RoleRepository;
import com.vidzai.procurement.service.SystemStatusService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class ProcurementApplicationTests {

    @Autowired
    private SystemStatusService systemStatusService;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Test
    void allTablesAreCreated() {
        Map<String, Object> status = systemStatusService.getStatus();
        assertThat(status.get("schemaReady")).isEqualTo(true);
    }

    @Test
    void seedDataIsLoadedThroughHibernate() {
        assertThat(roleRepository.count()).isEqualTo(6);       // 5 staff roles + SUPPLIER (Milestone 4)
        assertThat(departmentRepository.count()).isEqualTo(5);
    }
}