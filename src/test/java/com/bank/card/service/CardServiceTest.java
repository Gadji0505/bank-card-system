package com.bank.card.service;

import com.bank.card.dto.request.CreateCardRequest;
import com.bank.card.dto.request.TransferRequest;
import com.bank.card.dto.response.CardResponse;
import com.bank.card.entity.Card;
import com.bank.card.entity.CardStatus;
import com.bank.card.entity.Role;
import com.bank.card.entity.User;
import com.bank.card.exception.CardOperationException;
import com.bank.card.exception.InsufficientFundsException;
import com.bank.card.exception.ResourceNotFoundException;
import com.bank.card.repository.CardRepository;
import com.bank.card.repository.UserRepository;
import com.bank.card.service.CardServiceImpl;
import com.bank.card.util.CardEncryptionUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CardService Unit Tests")
class CardServiceTest {

    @Mock
    private CardRepository cardRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CardEncryptionUtil encryptionUtil;

    @InjectMocks
    private CardServiceImpl cardService;

    private User testUser;
    private Card activeCard;
    private Card secondCard;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .username("testuser")
                .email("test@test.com")
                .role(Role.USER)
                .enabled(true)
                .build();

        activeCard = Card.builder()
                .id(1L)
                .cardNumberEncrypted("encrypted")
                .cardNumberMasked("**** **** **** 1234")
                .owner(testUser)
                .expiryDate(LocalDate.now().plusYears(2))
                .status(CardStatus.ACTIVE)
                .balance(new BigDecimal("1000.00"))
                .build();

        secondCard = Card.builder()
                .id(2L)
                .cardNumberEncrypted("encrypted2")
                .cardNumberMasked("**** **** **** 5678")
                .owner(testUser)
                .expiryDate(LocalDate.now().plusYears(2))
                .status(CardStatus.ACTIVE)
                .balance(new BigDecimal("500.00"))
                .build();
    }

    // ---- CREATE CARD ----

    @Test
    @DisplayName("Should create card successfully")
    void createCard_Success() {
        CreateCardRequest request = new CreateCardRequest();
        request.setCardNumber("1234567890123456");
        request.setOwnerId(1L);
        request.setExpiryDate(LocalDate.now().plusYears(2));
        request.setInitialBalance(new BigDecimal("100.00"));

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(encryptionUtil.encrypt(anyString())).thenReturn("encrypted");
        when(encryptionUtil.mask(anyString())).thenReturn("**** **** **** 3456");
        when(cardRepository.save(any(Card.class))).thenReturn(activeCard);

        CardResponse response = cardService.createCard(request);

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(CardStatus.ACTIVE);
        verify(cardRepository).save(any(Card.class));
    }

    @Test
    @DisplayName("Should throw when owner not found during card creation")
    void createCard_OwnerNotFound_ThrowsException() {
        CreateCardRequest request = new CreateCardRequest();
        request.setOwnerId(999L);
        request.setCardNumber("1234567890123456");
        request.setExpiryDate(LocalDate.now().plusYears(1));

        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cardService.createCard(request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---- TRANSFER ----

    @Test
    @DisplayName("Should transfer funds successfully between own cards")
    void transfer_Success() {
        TransferRequest request = new TransferRequest();
        request.setFromCardId(1L);
        request.setToCardId(2L);
        request.setAmount(new BigDecimal("200.00"));

        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(cardRepository.findByIdAndOwnerId(1L, 1L)).thenReturn(Optional.of(activeCard));
        when(cardRepository.findByIdAndOwnerId(2L, 1L)).thenReturn(Optional.of(secondCard));
        when(cardRepository.save(any(Card.class))).thenAnswer(inv -> inv.getArgument(0));

        cardService.transfer(request, "testuser");

        assertThat(activeCard.getBalance()).isEqualByComparingTo("800.00");
        assertThat(secondCard.getBalance()).isEqualByComparingTo("700.00");
    }

    @Test
    @DisplayName("Should throw InsufficientFundsException when balance is not enough")
    void transfer_InsufficientFunds_ThrowsException() {
        TransferRequest request = new TransferRequest();
        request.setFromCardId(1L);
        request.setToCardId(2L);
        request.setAmount(new BigDecimal("9999.00"));

        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(cardRepository.findByIdAndOwnerId(1L, 1L)).thenReturn(Optional.of(activeCard));
        when(cardRepository.findByIdAndOwnerId(2L, 1L)).thenReturn(Optional.of(secondCard));

        assertThatThrownBy(() -> cardService.transfer(request, "testuser"))
                .isInstanceOf(InsufficientFundsException.class)
                .hasMessageContaining("Insufficient funds");
    }

    @Test
    @DisplayName("Should throw CardOperationException when transferring to same card")
    void transfer_SameCard_ThrowsException() {
        TransferRequest request = new TransferRequest();
        request.setFromCardId(1L);
        request.setToCardId(1L);
        request.setAmount(new BigDecimal("100.00"));

        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));

        assertThatThrownBy(() -> cardService.transfer(request, "testuser"))
                .isInstanceOf(CardOperationException.class)
                .hasMessageContaining("same card");
    }

    @Test
    @DisplayName("Should throw CardOperationException when source card is blocked")
    void transfer_BlockedSourceCard_ThrowsException() {
        activeCard.setStatus(CardStatus.BLOCKED);

        TransferRequest request = new TransferRequest();
        request.setFromCardId(1L);
        request.setToCardId(2L);
        request.setAmount(new BigDecimal("100.00"));

        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(cardRepository.findByIdAndOwnerId(1L, 1L)).thenReturn(Optional.of(activeCard));
        when(cardRepository.findByIdAndOwnerId(2L, 1L)).thenReturn(Optional.of(secondCard));

        assertThatThrownBy(() -> cardService.transfer(request, "testuser"))
                .isInstanceOf(CardOperationException.class)
                .hasMessageContaining("not active");
    }

    // ---- BLOCK / ACTIVATE ----

    @Test
    @DisplayName("Should block active card")
    void blockCard_Success() {
        when(cardRepository.findById(1L)).thenReturn(Optional.of(activeCard));
        when(cardRepository.save(any(Card.class))).thenReturn(activeCard);

        CardResponse response = cardService.blockCard(1L);

        assertThat(activeCard.getStatus()).isEqualTo(CardStatus.BLOCKED);
    }

    @Test
    @DisplayName("Should not block expired card")
    void blockCard_ExpiredCard_ThrowsException() {
        activeCard.setStatus(CardStatus.EXPIRED);
        when(cardRepository.findById(1L)).thenReturn(Optional.of(activeCard));

        assertThatThrownBy(() -> cardService.blockCard(1L))
                .isInstanceOf(CardOperationException.class);
    }

    @Test
    @DisplayName("Should activate blocked card")
    void activateCard_Success() {
        activeCard.setStatus(CardStatus.BLOCKED);
        when(cardRepository.findById(1L)).thenReturn(Optional.of(activeCard));
        when(cardRepository.save(any(Card.class))).thenReturn(activeCard);

        cardService.activateCard(1L);

        assertThat(activeCard.getStatus()).isEqualTo(CardStatus.ACTIVE);
    }

    // ---- REQUEST BLOCK ----

    @Test
    @DisplayName("User can request block their own card")
    void requestBlockCard_Success() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(cardRepository.findByIdAndOwnerId(1L, 1L)).thenReturn(Optional.of(activeCard));
        when(cardRepository.save(any(Card.class))).thenReturn(activeCard);

        cardService.requestBlockCard(1L, "testuser");

        assertThat(activeCard.getStatus()).isEqualTo(CardStatus.BLOCKED);
    }

    // ---- GET BALANCE ----

    @Test
    @DisplayName("Should return correct balance")
    void getBalance_Success() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(cardRepository.findByIdAndOwnerId(1L, 1L)).thenReturn(Optional.of(activeCard));

        BigDecimal balance = cardService.getBalance(1L, "testuser");

        assertThat(balance).isEqualByComparingTo("1000.00");
    }
}
