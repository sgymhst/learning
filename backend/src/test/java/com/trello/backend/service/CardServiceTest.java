package com.trello.backend.service;

import com.trello.backend.entity.BoardList;
import com.trello.backend.entity.Card;
import com.trello.backend.repository.BoardListRepository;
import com.trello.backend.repository.CardRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CardServiceTest {

    @Mock
    private CardRepository cardRepository;

    @Mock
    private BoardListRepository boardListRepository;

    @InjectMocks
    private CardService cardService;

    private Card buildCard(Long id, String title, String memo) {
        BoardList list = new BoardList();
        list.setId(1L);

        Card card = new Card();
        card.setId(id);
        card.setTitle(title);
        card.setMemo(memo);
        card.setPosition(0);
        card.setList(list);
        return card;
    }

    private Card cardAt(Long id, String title, int position, BoardList list) {
        Card card = new Card();
        card.setId(id);
        card.setTitle(title);
        card.setPosition(position);
        card.setList(list);
        return card;
    }

    @Test
    void deleteCard_削除後に残ったカードのpositionが0から詰め直される() {
        BoardList list = new BoardList();
        list.setId(1L);
        Card a = cardAt(1L, "A", 0, list);
        Card b = cardAt(2L, "B", 1, list);
        Card c = cardAt(3L, "C", 2, list);

        when(cardRepository.findById(2L)).thenReturn(Optional.of(b));
        when(cardRepository.findByListOrderByPositionAsc(list))
                .thenReturn(new ArrayList<>(List.of(a, b, c)));

        cardService.deleteCard(2L);

        verify(cardRepository).delete(b);
        assertThat(a.getPosition()).isEqualTo(0);
        assertThat(c.getPosition()).isEqualTo(1);
    }

    @Test
    void deleteCard_末尾を削除しても残りのpositionは連番のまま() {
        BoardList list = new BoardList();
        list.setId(1L);
        Card a = cardAt(1L, "A", 0, list);
        Card b = cardAt(2L, "B", 1, list);

        when(cardRepository.findById(2L)).thenReturn(Optional.of(b));
        when(cardRepository.findByListOrderByPositionAsc(list))
                .thenReturn(new ArrayList<>(List.of(a, b)));

        cardService.deleteCard(2L);

        assertThat(a.getPosition()).isEqualTo(0);
    }

    @Test
    void deleteCard_存在しないIDでは削除もsaveも行わない() {
        when(cardRepository.findById(99L)).thenReturn(Optional.empty());

        cardService.deleteCard(99L);

        verify(cardRepository, never()).delete(any(Card.class));
        verify(cardRepository, never()).saveAll(any());
    }

    @Test
    void setCompleted_trueでカードが完了になりsaveされる() {
        Card card = buildCard(1L, "テストカード", "テストメモ");
        when(cardRepository.findById(1L)).thenReturn(Optional.of(card));
        when(cardRepository.save(any(Card.class))).thenAnswer(i -> i.getArgument(0));

        Card result = cardService.setCompleted(1L, true);

        assertThat(result.isCompleted()).isTrue();
        verify(cardRepository).save(card);
    }

    @Test
    void setCompleted_falseでカードが未完了に戻る() {
        Card card = buildCard(1L, "テストカード", "テストメモ");
        card.setCompleted(true);
        when(cardRepository.findById(1L)).thenReturn(Optional.of(card));
        when(cardRepository.save(any(Card.class))).thenAnswer(i -> i.getArgument(0));

        Card result = cardService.setCompleted(1L, false);

        assertThat(result.isCompleted()).isFalse();
        verify(cardRepository).save(card);
    }

    @Test
    void setCompleted_カードが存在しない場合は例外を投げる() {
        when(cardRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cardService.setCompleted(99L, true))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Card not found: 99");
    }

    @Test
    void searchCards_キーワードでリポジトリが呼ばれ結果を返す() {
        Card card = buildCard(1L, "テストカード", "テストメモ");
        when(cardRepository.searchByKeyword("テスト")).thenReturn(List.of(card));

        List<Card> result = cardService.searchCards("テスト");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTitle()).isEqualTo("テストカード");
        verify(cardRepository).searchByKeyword("テスト");
    }

    @Test
    void searchCards_結果なしの場合は空リストを返す() {
        when(cardRepository.searchByKeyword("xyz")).thenReturn(List.of());

        List<Card> result = cardService.searchCards("xyz");

        assertThat(result).isEmpty();
        verify(cardRepository).searchByKeyword("xyz");
    }

    @Test
    void searchCards_memoにキーワードが含まれるカードも返す() {
        Card card = buildCard(1L, "関係ないタイトル", "このメモにテストという単語がある");
        when(cardRepository.searchByKeyword("テスト")).thenReturn(List.of(card));

        List<Card> result = cardService.searchCards("テスト");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getMemo()).contains("テスト");
        verify(cardRepository).searchByKeyword("テスト");
    }

    @Test
    void searchCards_複数件ヒットする場合はすべて返す() {
        Card card1 = buildCard(1L, "春のタスク", "メモ1");
        Card card2 = buildCard(2L, "春の計画", "メモ2");
        when(cardRepository.searchByKeyword("春")).thenReturn(List.of(card1, card2));

        List<Card> result = cardService.searchCards("春");

        assertThat(result).hasSize(2);
        assertThat(result).extracting(Card::getTitle)
                .containsExactly("春のタスク", "春の計画");
    }
}
