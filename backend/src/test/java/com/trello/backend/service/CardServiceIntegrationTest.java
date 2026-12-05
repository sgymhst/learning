package com.trello.backend.service;

import com.trello.backend.entity.BoardList;
import com.trello.backend.entity.Card;
import com.trello.backend.exception.InvalidRequestException;
import com.trello.backend.repository.CardRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 実際のリポジトリ・JPA・DB（H2）を通した CardService のテスト（Issue #49）。
 *
 * CardServiceTest は Mockito でリポジトリを差し替えているため、「保存された結果が正しいか」までは見ていない。
 * ここでは操作後に flush / clear して DB から読み直し、並びと position が永続化されていることを確認する。
 */
@DataJpaTest
@Import(CardService.class)
class CardServiceIntegrationTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private CardService cardService;

    @Autowired
    private CardRepository cardRepository;

    private BoardList todo;
    private BoardList doing;

    @BeforeEach
    void setUp() {
        todo = persistList("ToDo", 0);
        doing = persistList("Doing", 1);
    }

    private BoardList persistList(String title, int position) {
        BoardList list = new BoardList();
        list.setTitle(title);
        list.setPosition(position);
        return em.persistAndFlush(list);
    }

    private Card persistCard(BoardList list, String title, int position) {
        Card card = new Card();
        card.setTitle(title);
        card.setPosition(position);
        card.setList(list);
        return em.persistAndFlush(card);
    }

    /** 永続化済みの状態を読み直すため、書き込みを flush してキャッシュを捨ててから取得する */
    private List<String> titlesIn(BoardList list) {
        em.flush();
        em.clear();
        BoardList fresh = em.find(BoardList.class, list.getId());
        return cardRepository.findByListOrderByPositionAsc(fresh).stream().map(Card::getTitle).toList();
    }

    private List<Integer> positionsIn(BoardList list) {
        em.flush();
        em.clear();
        BoardList fresh = em.find(BoardList.class, list.getId());
        return cardRepository.findByListOrderByPositionAsc(fresh).stream().map(Card::getPosition).toList();
    }

    @Test
    void moveCard_リスト間の移動が永続化され_移動元は詰まり_移動先はずれる() {
        persistCard(todo, "A", 0);
        Card b = persistCard(todo, "B", 1);
        persistCard(todo, "C", 2);
        persistCard(doing, "X", 0);
        persistCard(doing, "Y", 1);

        cardService.moveCard(b.getId(), doing.getId(), 1);

        assertThat(titlesIn(todo)).containsExactly("A", "C");
        assertThat(positionsIn(todo)).containsExactly(0, 1);
        assertThat(titlesIn(doing)).containsExactly("X", "B", "Y");
        assertThat(positionsIn(doing)).containsExactly(0, 1, 2);
    }

    @Test
    void moveCard_移動後のカードの所属リストが変わっている() {
        Card a = persistCard(todo, "A", 0);

        cardService.moveCard(a.getId(), doing.getId(), 0);

        em.flush();
        em.clear();
        assertThat(em.find(Card.class, a.getId()).getList().getId()).isEqualTo(doing.getId());
    }

    @Test
    void moveCard_リスト内の移動が永続化される() {
        persistCard(todo, "A", 0);
        persistCard(todo, "B", 1);
        Card c = persistCard(todo, "C", 2);
        persistCard(todo, "D", 3);

        cardService.moveCard(c.getId(), todo.getId(), 0);

        assertThat(titlesIn(todo)).containsExactly("C", "A", "B", "D");
        assertThat(positionsIn(todo)).containsExactly(0, 1, 2, 3);
    }

    @Test
    void moveCard_リスト内で末尾へ移動できる() {
        Card a = persistCard(todo, "A", 0);
        persistCard(todo, "B", 1);
        persistCard(todo, "C", 2);

        cardService.moveCard(a.getId(), todo.getId(), 2);

        assertThat(titlesIn(todo)).containsExactly("B", "C", "A");
        assertThat(positionsIn(todo)).containsExactly(0, 1, 2);
    }

    @Test
    void moveCard_空のリストへ移動でき_移動元の最後の1枚なら移動元は空になる() {
        Card only = persistCard(todo, "only", 0);

        cardService.moveCard(only.getId(), doing.getId(), 0);

        assertThat(titlesIn(todo)).isEmpty();
        assertThat(titlesIn(doing)).containsExactly("only");
    }

    @Test
    void moveCard_範囲外の位置は弾き_DBの並びは変わらない() {
        Card a = persistCard(todo, "A", 0);
        persistCard(todo, "B", 1);
        persistCard(doing, "X", 0);

        assertThatThrownBy(() -> cardService.moveCard(a.getId(), doing.getId(), 9999))
                .isInstanceOf(InvalidRequestException.class);

        assertThat(titlesIn(todo)).containsExactly("A", "B");
        assertThat(titlesIn(doing)).containsExactly("X");
    }

    @Test
    void createCard_期限日を含めて保存され_読み直しても残る() {
        persistCard(todo, "A", 0);
        persistCard(todo, "B", 1);

        Card created = cardService.createCard(todo.getId(), "新規", "メモ", LocalDate.of(2026, 12, 31));

        em.flush();
        em.clear();
        Card reloaded = em.find(Card.class, created.getId());
        assertThat(reloaded.getTitle()).isEqualTo("新規");
        assertThat(reloaded.getMemo()).isEqualTo("メモ");
        assertThat(reloaded.getDueDate()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(reloaded.getPosition()).isEqualTo(2);
        assertThat(reloaded.isCompleted()).isFalse();
    }

    @Test
    void updateCard_期限日の更新と削除が永続化される() {
        Card card = persistCard(todo, "A", 0);

        cardService.updateCard(card.getId(), "A改", "メモ", LocalDate.of(2027, 1, 15));
        em.flush();
        em.clear();
        assertThat(em.find(Card.class, card.getId()).getDueDate()).isEqualTo(LocalDate.of(2027, 1, 15));

        cardService.updateCard(card.getId(), "A改", "メモ", null);
        em.flush();
        em.clear();
        Card reloaded = em.find(Card.class, card.getId());
        assertThat(reloaded.getDueDate()).isNull();
        assertThat(reloaded.getTitle()).isEqualTo("A改");
    }

    @Test
    void deleteCard_削除後に残ったカードのpositionが永続化された状態で詰め直されている() {
        persistCard(todo, "A", 0);
        Card b = persistCard(todo, "B", 1);
        persistCard(todo, "C", 2);

        cardService.deleteCard(b.getId());

        assertThat(titlesIn(todo)).containsExactly("A", "C");
        assertThat(positionsIn(todo)).containsExactly(0, 1);
    }

    @Test
    void setCompleted_完了状態が永続化される() {
        Card card = persistCard(todo, "A", 0);

        cardService.setCompleted(card.getId(), true);
        em.flush();
        em.clear();

        assertThat(em.find(Card.class, card.getId()).isCompleted()).isTrue();
    }
}
