package com.trello.backend.repository;

import com.trello.backend.entity.BoardList;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface BoardListRepository extends JpaRepository<BoardList, Long> {
    List<BoardList> findAllByOrderByPositionAsc();

    /**
     * リストとカードを1回の SELECT でまとめて取る（リストごとにカードを取りに行く N+1 を避ける）。
     * open-in-view を無効にしているため、レスポンスに使うカードはここで読み切っておく必要がある。
     */
    @Query("select l from BoardList l left join fetch l.cards c order by l.position asc, c.position asc")
    List<BoardList> findAllWithCardsOrderByPositionAsc();

    /** レスポンスにカードを含めるため、カードも一緒に読み込む（理由は上と同じ） */
    @EntityGraph(attributePaths = "cards")
    Optional<BoardList> findWithCardsById(Long id);
}
