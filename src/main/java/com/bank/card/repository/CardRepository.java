package com.bank.card.repository;

import com.bank.card.entity.Card;
import com.bank.card.entity.CardStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CardRepository extends JpaRepository<Card, Long>, JpaSpecificationExecutor<Card> {

    Page<Card> findByOwnerId(Long ownerId, Pageable pageable);

    Page<Card> findByOwnerIdAndStatus(Long ownerId, CardStatus status, Pageable pageable);

    List<Card> findByOwnerId(Long ownerId);

    Optional<Card> findByIdAndOwnerId(Long id, Long ownerId);

    @Query("SELECT c FROM Card c WHERE c.owner.id = :ownerId AND (:status IS NULL OR c.status = :status)")
    Page<Card> findByOwnerIdWithFilter(@Param("ownerId") Long ownerId,
                                        @Param("status") CardStatus status,
                                        Pageable pageable);
}
