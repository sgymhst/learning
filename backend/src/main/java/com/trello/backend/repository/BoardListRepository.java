package com.trello.backend.repository;

import com.trello.backend.entity.BoardList;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BoardListRepository extends JpaRepository<BoardList, Long> {
    List<BoardList> findAllByOrderByPositionAsc();
}
