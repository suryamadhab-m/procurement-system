package com.vidzai.procurement;

import com.vidzai.procurement.entity.SupplierUser;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.repository.SupplierProductRepository;
import com.vidzai.procurement.repository.SupplierUserRepository;
import com.vidzai.procurement.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/** Milestone 4 demo data: supplier catalog and supplier portal logins. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Milestone4SchemaTest {

    @Autowired SupplierProductRepository supplierProductRepository;
    @Autowired SupplierUserRepository supplierUserRepository;
    @Autowired UserRepository userRepository;

    @Test
    void catalogIsSeeded() {
        assertThat(supplierProductRepository.count()).isEqualTo(7);
    }

    @Test
    void zenithLoginIsLinkedToItsSupplierAndHasThePassword() {
        User zenith = userRepository.findByEmail("sales@zenith.demo.local").orElseThrow();
        SupplierUser link = supplierUserRepository.findByUserId(zenith.getId()).orElseThrow();

        assertThat(link.getSupplier().getSupplierCode()).isEqualTo("SUP-0005");
        assertThat(zenith.getPasswordHash()).isNotEqualTo("NOT_SET");
        assertThat(zenith.hasRole("SUPPLIER")).isTrue();
    }
}