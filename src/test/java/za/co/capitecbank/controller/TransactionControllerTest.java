package za.co.capitecbank.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import za.co.capitecbank.dto.request.SubmitTransactionRequest;
import za.co.capitecbank.dto.response.SubmitTransactionResponse;
import za.co.capitecbank.enums.Decision;
import za.co.capitecbank.enums.RiskLevel;
import za.co.capitecbank.service.FraudService;

import java.math.BigDecimal;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransactionController.class)
@DisplayName("TransactionController")
class TransactionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private FraudService fraudService;

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/transactions returns 200 with fraud result")
    void submit_returns_200_with_result() throws Exception {
        var request = new SubmitTransactionRequest(1L, 1, new BigDecimal("250.00"), Instant.now());
        var response = new SubmitTransactionResponse(
                1L, "Lotto", new BigDecimal("250.00"),
                RiskLevel.MEDIUM, Decision.FLAG, Instant.now());

        when(fraudService.submitTransaction(any())).thenReturn(response);

        mockMvc.perform(post("/api/transactions")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riskLevel").value("MEDIUM"))
                .andExpect(jsonPath("$.decision").value("FLAG"))
                .andExpect(jsonPath("$.productName").value("Lotto"));
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/transactions returns 400 when customerId is null")
    void submit_returns_400_when_customer_id_null() throws Exception {
        var invalid = new SubmitTransactionRequest(
                null, 1, new BigDecimal("250.00"), Instant.now());

        mockMvc.perform(post("/api/transactions")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/transactions returns 400 when amount is zero")
    void submit_returns_400_when_amount_zero() throws Exception {
        var invalid = new SubmitTransactionRequest(1L, 1, BigDecimal.ZERO, Instant.now());

        mockMvc.perform(post("/api/transactions")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/transactions returns 400 when transactionTime is null")
    void submit_returns_400_when_time_null() throws Exception {
        var invalid = new SubmitTransactionRequest(1L, 1, new BigDecimal("100.00"), null);

        mockMvc.perform(post("/api/transactions")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
    }
}
