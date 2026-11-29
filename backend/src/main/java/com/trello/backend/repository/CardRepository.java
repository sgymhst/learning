package com.trello.backend.repository;

import com.trello.backend.entity.BoardList;
import com.trello.backend.entity.Card;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CardRepository extends JpaRepository<Card, Long> {
    List<Card> findByListOrderByPositionAsc(BoardList list);
}
