package com.bank.card.controller;

import com.bank.card.dto.request.TransferRequest;
import com.bank.card.dto.response.CardResponse;
import com.bank.card.entity.CardStatus;
import com.bank.card.service.CardServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CardController.class)
@DisplayName("CardController Integration Tests")
class CardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private CardServiceImpl cardService;

    private CardResponse buildCardResponse() {
        return CardResponse.builder()
                .id(1L)
                .cardNumberMasked("**** **** **** 1234")
                .ownerId(1L)
                .ownerUsername("testuser")
                .expiryDate(LocalDate.now().plusYears(2))
                .status(CardStatus.ACTIVE)
                .balance(new BigDecimal("1000.00"))
                .build();
    }

    @Test
    @DisplayName("GET /api/cards - returns paginated cards for authenticated user")
    @WithMockUser(username = "testuser", roles = "USER")
    void getMyCards_Success() throws Exception {
        CardResponse card = buildCardResponse();
        when(cardService.getUserCards(eq("testuser"), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(card)));

        mockMvc.perform(get("/api/cards"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].cardNumberMasked").value("**** **** **** 1234"))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.content[0].balance").value(1000.00));
    }

    @Test
    @DisplayName("GET /api/cards - returns 403 for unauthenticated request")
    void getMyCards_Unauthenticated_Returns403() throws Exception {
        mockMvc.perform(get("/api/cards"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/cards/{id}/balance - returns balance for card owner")
    @WithMockUser(username = "testuser", roles = "USER")
    void getBalance_Success() throws Exception {
        when(cardService.getBalance(1L, "testuser")).thenReturn(new BigDecimal("1000.00"));

        mockMvc.perform(get("/api/cards/1/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1000.00));
    }

    @Test
    @DisplayName("POST /api/cards/{id}/block-request - user can request block")
    @WithMockUser(username = "testuser", roles = "USER")
    void requestBlock_Success() throws Exception {
        CardResponse blocked = buildCardResponse();
        blocked.setStatus(CardStatus.BLOCKED);
        when(cardService.requestBlockCard(1L, "testuser")).thenReturn(blocked);

        mockMvc.perform(post("/api/cards/1/block-request").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"));
    }

    @Test
    @DisplayName("POST /api/cards/transfer - transfer succeeds with valid request")
    @WithMockUser(username = "testuser", roles = "USER")
    void transfer_Success() throws Exception {
        TransferRequest request = new TransferRequest();
        request.setFromCardId(1L);
        request.setToCardId(2L);
        request.setAmount(new BigDecimal("100.00"));

        doNothing().when(cardService).transfer(any(TransferRequest.class), eq("testuser"));

        mockMvc.perform(post("/api/cards/transfer")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST /api/cards/transfer - returns 400 when amount is 0")
    @WithMockUser(username = "testuser", roles = "USER")
    void transfer_ZeroAmount_Returns400() throws Exception {
        TransferRequest request = new TransferRequest();
        request.setFromCardId(1L);
        request.setToCardId(2L);
        request.setAmount(BigDecimal.ZERO);

        mockMvc.perform(post("/api/cards/transfer")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/cards?status=BLOCKED - filters by status")
    @WithMockUser(username = "testuser", roles = "USER")
    void getMyCards_WithStatusFilter() throws Exception {
        when(cardService.getUserCards(eq("testuser"), eq(CardStatus.BLOCKED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/cards?status=BLOCKED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }
}
