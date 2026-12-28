package com.vidzai.procurement.controller;

import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.security.JwtService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    UserRepository userRepository;

    private String token(String employeeCode) {
        User user = userRepository.findByEmployeeCode(employeeCode)
                .orElseThrow();

        return jwtService.generate(user.getId());
    }

    @Test
    void requestWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/requisitions"))
                .andExpect(status().isUnauthorized());
    }
    @Test
    void tamperedTokenReturns401() throws Exception {
        String validToken = token("EMP-001");
        String tamperedToken = validToken + "invalid";

        mockMvc.perform(get("/api/requisitions")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + tamperedToken))
                .andExpect(status().isUnauthorized());
    }
    @Test
    void employeeCannotAccessAuditLogs() throws Exception {
        String rahulToken = token("EMP-001");

        mockMvc.perform(get("/api/audit-logs")
                        .param("entityType", "REQUISITION")
                        .param("entityId", "1")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + rahulToken))
                .andExpect(status().isForbidden());
    }
    @Test
    void supplierCannotAccessRequisitions() throws Exception {
        String supplierToken = token("SUPU-001");

        mockMvc.perform(get("/api/requisitions")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + supplierToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void supplierCannotAccessAnotherSuppliersPurchaseOrder() throws Exception {
        String supplierToken = token("SUPU-001");

        mockMvc.perform(get("/api/supplier/orders/1")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + supplierToken))
                .andExpect(status().isNotFound());
    }
}
