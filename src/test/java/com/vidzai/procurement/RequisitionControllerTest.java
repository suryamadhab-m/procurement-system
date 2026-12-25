package com.vidzai.procurement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RequisitionControllerTest {
    @Autowired TestTokens tokens;
    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;

    @Test
    void createsDraftThroughHttpApi() throws Exception {
        Long requesterId = userRepository.findByEmployeeCode("EMP-001").orElseThrow().getId();
        Long categoryId = categoryRepository.findAll().stream()
                .filter(category -> category.getCode().equals("IT_HW"))
                .findFirst().orElseThrow().getId();
        Map<String, Object> body = Map.of(
                "title", "Laptops for the project team",
                "justification", "Required for project delivery",
                "categoryId", categoryId,
                "items", new Object[]{Map.of(
                        "itemName", "Laptop",
                        "quantity", 2,
                        "estimatedUnitPrice", 50000
                )});

        mockMvc.perform(post("/api/requisitions")
                        .header("Authorization", tokens.bearer(requesterId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.totalAmount").value(100000))
                .andExpect(jsonPath("$.data.prNumber", startsWith("PR-")));
    }

    @Test
    void rejectsInvalidNestedItemWithBadRequest() throws Exception {
        Long requesterId = userRepository.findByEmployeeCode("EMP-001").orElseThrow().getId();
        Long categoryId = categoryRepository.findAll().stream()
                .filter(category -> category.getCode().equals("IT_HW"))
                .findFirst().orElseThrow().getId();
        Map<String, Object> body = Map.of(
                "title", "Invalid request",
                "justification", "Validation test",
                "categoryId", categoryId,
                "items", new Object[]{Map.of(
                        "itemName", "Laptop",
                        "quantity", 0,
                        "estimatedUnitPrice", 50000
                )});

        mockMvc.perform(post("/api/requisitions")
                        .header("Authorization", tokens.bearer(requesterId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.details['items[0].quantity']")
                        .value("Quantity must be greater than zero"));
    }
}
