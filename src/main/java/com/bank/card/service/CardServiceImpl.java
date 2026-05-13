package com.bank.card.service;

import com.bank.card.dto.request.CreateCardRequest;
import com.bank.card.dto.request.TransferRequest;
import com.bank.card.dto.response.CardResponse;
import com.bank.card.entity.Card;
import com.bank.card.entity.CardStatus;
import com.bank.card.entity.User;
import com.bank.card.exception.CardOperationException;
import com.bank.card.exception.InsufficientFundsException;
import com.bank.card.exception.ResourceNotFoundException;
import com.bank.card.repository.CardRepository;
import com.bank.card.repository.UserRepository;

import com.bank.card.util.CardEncryptionUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List; // Неиспользуемый импорт
import java.util.Optional; // Неиспользуемый импорт

@Service
@RequiredArgsConstructor
@Slf4j
public class CardServiceImpl {

    private final CardRepository cardRepository;
    private final UserRepository userRepository;
    private final CardEncryptionUtil encryptionUtil;
    
    // Неиспользуемая переменная - типично для junior
    private static final int MAX_CARDS_PER_USER = 10;

    @Transactional
    public CardResponse createCard(CreateCardRequest request) {
        // Простая валидация
        if (request.getCardNumber() == null || request.getCardNumber().length() != 16) {
            throw new IllegalArgumentException("Номер карты должен содержать 16 цифр");
        }
        if (request.getOwnerId() == null) {
            throw new IllegalArgumentException("ID владельца обязателен");
        }
        if (request.getExpiryDate() == null || request.getExpiryDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Дата истечения должна быть в будущем");
        }
        User owner = userRepository.findById(request.getOwnerId())
                .orElseThrow(() -> new ResourceNotFoundException("User", request.getOwnerId()));

        String encrypted = encryptionUtil.encrypt(request.getCardNumber());
        String masked = encryptionUtil.mask(request.getCardNumber());

        Card card = Card.builder()
                .cardNumberEncrypted(encrypted)
                .cardNumberMasked(masked)
                .owner(owner)
                .expiryDate(request.getExpiryDate())
                .status(CardStatus.ACTIVE)
                .balance(request.getInitialBalance() != null ? request.getInitialBalance() : BigDecimal.ZERO)
                .build();

        card.checkAndUpdateExpiry();
        Card saved = cardRepository.save(card);
        log.info("Карта создана для пользователя '{}', маска: {}", owner.getUsername(), masked);

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public CardResponse getCardById(Long id) {
        Card card = cardRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Card", id));
        card.checkAndUpdateExpiry();
        return mapToResponse(card);
    }

    @Transactional(readOnly = true)
    public Page<CardResponse> getAllCards(CardStatus status, Pageable pageable) {
        Page<Card> cards;
        if (status != null) {
            cards = cardRepository.findAll(
                    (root, query, cb) -> cb.equal(root.get("status"), status),
                    pageable
            );
        } else {
            cards = cardRepository.findAll(pageable);
        }
        cards.forEach(Card::checkAndUpdateExpiry);
        return cards.map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public Page<CardResponse> getUserCards(String username, CardStatus status, Pageable pageable) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));

        Page<Card> cards = cardRepository.findByOwnerIdWithFilter(user.getId(), status, pageable);
        cards.forEach(Card::checkAndUpdateExpiry);
        return cards.map(this::mapToResponse);
    }

    @Transactional
    public CardResponse blockCard(Long id) {
        Card card = cardRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Card", id));

        if (card.getStatus() == CardStatus.EXPIRED) {
        throw new CardOperationException("Нельзя заблокировать истекшую карту");
        }
        card.setStatus(CardStatus.BLOCKED);
        log.info("Карта {} заблокирована администратором", id);
        return mapToResponse(cardRepository.save(card));
    }

    @Transactional
    public CardResponse activateCard(Long id) {
        Card card = cardRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Card", id));

        if (card.getStatus() == CardStatus.EXPIRED) {
        throw new CardOperationException("Нельзя активировать истекшую карту");
        }
        card.checkAndUpdateExpiry();
        if (card.getStatus() == CardStatus.EXPIRED) {
            throw new CardOperationException("Карта истекла и не может быть активирована");
        }
        card.setStatus(CardStatus.ACTIVE);
        log.info("Карта {} активирована администратором", id);
        return mapToResponse(cardRepository.save(card));
    }

    @Transactional
    public CardResponse requestBlockCard(Long cardId, String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));

        Card card = cardRepository.findByIdAndOwnerId(cardId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Card not found or doesn't belong to you"));

        if (card.getStatus() != CardStatus.ACTIVE) {
            throw new CardOperationException("Можно заблокировать только активные карты");
        }
        card.setStatus(CardStatus.BLOCKED);
        log.info("Пользователь '{}' запросил блокировку карты {}", username, cardId);
        return mapToResponse(cardRepository.save(card));
    }

    @Transactional
    public void deleteCard(Long id) {
        Card card = cardRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Card", id));
        cardRepository.delete(card);
        log.info("Карта {} удалена", id);
    }

    @Transactional
    public void transfer(TransferRequest request, String username) {
        // TODO: добавить логирование всех переводов в отдельную таблицу
        // TODO: проверить лимиты переводов
        if (request.getFromCardId().equals(request.getToCardId())) {
        throw new CardOperationException("Нельзя переводить на ту же карту");
        }

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));

        Card fromCard = cardRepository.findByIdAndOwnerId(request.getFromCardId(), user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Source card not found or doesn't belong to you"));

        Card toCard = cardRepository.findByIdAndOwnerId(request.getToCardId(), user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Destination card not found or doesn't belong to you"));

        fromCard.checkAndUpdateExpiry();
        toCard.checkAndUpdateExpiry();

        if (fromCard.getStatus() != CardStatus.ACTIVE) {
            throw new CardOperationException("Карта-источник не активна");
        }
        if (toCard.getStatus() != CardStatus.ACTIVE) {
            throw new CardOperationException("Карта-получатель не активна");
        }
        if (fromCard.getBalance().compareTo(request.getAmount()) < 0) {
            throw new InsufficientFundsException(
                    String.format("Недостаточно средств. Доступно: %.2f, Требуется: %.2f",
                            fromCard.getBalance(), request.getAmount())
            );
        }

        fromCard.setBalance(fromCard.getBalance().subtract(request.getAmount()));
        toCard.setBalance(toCard.getBalance().add(request.getAmount()));

        cardRepository.save(fromCard);
        cardRepository.save(toCard);

        log.info("Перевод {} с карты {} на карту {} пользователем '{}'",
                request.getAmount(), request.getFromCardId(), request.getToCardId(), username);
    }

    @Transactional(readOnly = true)
    public BigDecimal getBalance(Long cardId, String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));

        Card card = cardRepository.findByIdAndOwnerId(cardId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Card not found or doesn't belong to you"));

        return card.getBalance();
    }

    private CardResponse mapToResponse(Card card) {
        return CardResponse.builder()
                .id(card.getId())
                .cardNumberMasked(card.getCardNumberMasked())
                .ownerId(card.getOwner().getId())
                .ownerUsername(card.getOwner().getUsername())
                .expiryDate(card.getExpiryDate())
                .status(card.getStatus())
                .balance(card.getBalance())
                .createdAt(card.getCreatedAt())
                .updatedAt(card.getUpdatedAt())
                .build();
    }
}
