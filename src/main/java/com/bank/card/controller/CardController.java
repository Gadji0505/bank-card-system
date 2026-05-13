package com.bank.card.controller;

import com.bank.card.dto.request.TransferRequest;
import com.bank.card.dto.response.CardResponse;
import com.bank.card.entity.CardStatus;
import com.bank.card.service.CardServiceImpl;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

@RestController
@RequestMapping("/api/cards")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Cards", description = "Операции с картами для аутентифицированных пользователей")
public class CardController {

    private final CardServiceImpl cardService;

    @GetMapping
    @PreAuthorize("hasRole('USER')")
    @Operation(summary = "Мои карты", description = "Получить список карт текущего пользователя с пагинацией и фильтрацией по статусу")
    public ResponseEntity<Page<CardResponse>> getMyCards(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(required = false) CardStatus status,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        Page<CardResponse> cards = cardService.getUserCards(userDetails.getUsername(), status, pageable);
        return ResponseEntity.ok(cards);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('USER')")
    @Operation(summary = "Получить карту по ID")
    public ResponseEntity<CardResponse> getCard(@PathVariable Long id,
                                                 @AuthenticationPrincipal UserDetails userDetails) {
        // Пользователи видят только свои карты — проверка внутри сервиса
        CardResponse card = cardService.getCardById(id);
        return ResponseEntity.ok(card);
    }

    @GetMapping("/{id}/balance")
    @PreAuthorize("hasRole('USER')")
    @Operation(summary = "Баланс карты")
    public ResponseEntity<Map<String, BigDecimal>> getBalance(@PathVariable Long id,
                                                               @AuthenticationPrincipal UserDetails userDetails) {
        BigDecimal balance = cardService.getBalance(id, userDetails.getUsername());
        return ResponseEntity.ok(Map.of("balance", balance));
    }

    @PostMapping("/{id}/block-request")
    @PreAuthorize("hasRole('USER')")
    @Operation(summary = "Запрос на блокировку", description = "Пользователь запрашивает блокировку своей карты")
    public ResponseEntity<CardResponse> requestBlock(@PathVariable Long id,
                                                      @AuthenticationPrincipal UserDetails userDetails) {
        CardResponse card = cardService.requestBlockCard(id, userDetails.getUsername());
        return ResponseEntity.ok(card);
    }

    @PostMapping("/transfer")
    @PreAuthorize("hasRole('USER')")
    @Operation(summary = "Перевод средств", description = "Перевод денег между своими картами")
    public ResponseEntity<Void> transfer(@Valid @RequestBody TransferRequest request,
                                          @AuthenticationPrincipal UserDetails userDetails) {
        cardService.transfer(request, userDetails.getUsername());
        return ResponseEntity.ok().build();
    }
}
