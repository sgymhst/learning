package com.trello.backend.repository;

import com.trello.backend.entity.BoardList;
import com.trello.backend.entity.Card;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CardRepository extends JpaRepository<Card, Long> {
    List<Card> findByListOrderByPositionAsc(BoardList list);

    /**
     * title / memo の部分一致検索。keyword 中の {@code %} {@code _} {@code \} は
     * LIKE のワイルドカードではなく通常の文字として扱う。
     */
    default List<Card> searchByKeyword(String keyword) {
        return searchByEscapedKeyword(escapeLikePattern(keyword));
    }

    /** LIKE パターン用に、エスケープ文字 {@code \} と {@code %} {@code _} を {@code \} で打ち消す。 */
    static String escapeLikePattern(String keyword) {
        return keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** 呼び出し側は直接使わず、escape 済みの keyword を渡すために {@link #searchByKeyword} を経由すること。 */
    @Query("SELECT c FROM Card c WHERE LOWER(c.title) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\' OR (c.memo IS NOT NULL AND LOWER(c.memo) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\') ORDER BY c.list.id, c.position ASC")
    List<Card> searchByEscapedKeyword(@Param("keyword") String keyword);
}
