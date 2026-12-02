package com.trello.backend.repository;

import com.trello.backend.entity.BoardList;
import com.trello.backend.entity.Card;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CardRepository extends JpaRepository<Card, Long> {
    List<Card> findByListOrderByPositionAsc(BoardList list);

    @Query("SELECT c FROM Card c WHERE LOWER(c.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR (c.memo IS NOT NULL AND LOWER(c.memo) LIKE LOWER(CONCAT('%', :keyword, '%'))) ORDER BY c.list.id, c.position ASC")
    List<Card> searchByKeyword(@Param("keyword") String keyword);
}
