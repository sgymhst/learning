package com.trello.backend.service;

import com.trello.backend.entity.BoardList;
import com.trello.backend.entity.Card;
import com.trello.backend.exception.InvalidRequestException;
import com.trello.backend.exception.ResourceNotFoundException;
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
    void deleteCard_存在しないIDではResourceNotFoundExceptionを投げ削除もsaveも行わない() {
        when(cardRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cardService.deleteCard(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Card not found: 99");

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

    // ----- 以下、moveCard の targetPosition 上限検証（Issue #46）に対するテスト -----
    // 上限は移動先リストのカード件数に依存するため DTO の @Min では表現できず、
    // Service 側で弾いている。範囲外のまま add(index, card) に渡すと
    // IndexOutOfBoundsException になる経路の回帰テスト。

    @Test
    void moveCard_targetPositionが移動先の件数を超える場合は例外を投げる() {
        BoardList sourceList = new BoardList();
        sourceList.setId(1L);
        BoardList targetList = new BoardList();
        targetList.setId(2L);

        Card moving = cardAt(1L, "移動するカード", 0, sourceList);
        Card x = cardAt(2L, "X", 0, targetList);
        Card y = cardAt(3L, "Y", 1, targetList);

        when(cardRepository.findById(1L)).thenReturn(Optional.of(moving));
        when(boardListRepository.findById(2L)).thenReturn(Optional.of(targetList));
        when(cardRepository.findByListOrderByPositionAsc(sourceList))
                .thenReturn(new ArrayList<>(List.of(moving)));
        when(cardRepository.findByListOrderByPositionAsc(targetList))
                .thenReturn(new ArrayList<>(List.of(x, y)));

        // 移動先は2件なので 0..2 が有効。9999 は範囲外。
        assertThatThrownBy(() -> cardService.moveCard(1L, 2L, 9999))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("移動先の位置が範囲外です")
                .hasMessageContaining("targetPosition=9999")
                .hasMessageContaining("移動先リストのカード件数=2");

        // 弾いた時点でカード自身は保存されず、移動先の並びも崩れていない
        verify(cardRepository, never()).save(any(Card.class));
        assertThat(moving.getList()).isSameAs(sourceList);
        assertThat(x.getPosition()).isEqualTo(0);
        assertThat(y.getPosition()).isEqualTo(1);
    }

    @Test
    void moveCard_targetPositionが移動先の件数と等しい場合は末尾に追加できる() {
        BoardList sourceList = new BoardList();
        sourceList.setId(1L);
        BoardList targetList = new BoardList();
        targetList.setId(2L);

        Card moving = cardAt(1L, "移動するカード", 0, sourceList);
        Card x = cardAt(2L, "X", 0, targetList);
        Card y = cardAt(3L, "Y", 1, targetList);

        when(cardRepository.findById(1L)).thenReturn(Optional.of(moving));
        when(boardListRepository.findById(2L)).thenReturn(Optional.of(targetList));
        when(cardRepository.findByListOrderByPositionAsc(sourceList))
                .thenReturn(new ArrayList<>(List.of(moving)));
        when(cardRepository.findByListOrderByPositionAsc(targetList))
                .thenReturn(new ArrayList<>(List.of(x, y)));
        when(cardRepository.save(moving)).thenReturn(moving);

        Card result = cardService.moveCard(1L, 2L, 2);

        assertThat(result.getList()).isSameAs(targetList);
        assertThat(result.getPosition()).isEqualTo(2);
        assertThat(x.getPosition()).isEqualTo(0);
        assertThat(y.getPosition()).isEqualTo(1);
    }

    @Test
    void moveCard_同じリスト内の並び替えでも上限を超える位置は弾く() {
        BoardList list = new BoardList();
        list.setId(1L);

        Card a = cardAt(1L, "A", 0, list);
        Card b = cardAt(2L, "B", 1, list);
        Card c = cardAt(3L, "C", 2, list);

        when(cardRepository.findById(1L)).thenReturn(Optional.of(a));
        when(boardListRepository.findById(1L)).thenReturn(Optional.of(list));
        when(cardRepository.findByListOrderByPositionAsc(list))
                .thenReturn(new ArrayList<>(List.of(a, b, c)));

        // 同一リスト内では自身を抜いた2件が基準になるため、有効な位置は 0..2
        assertThatThrownBy(() -> cardService.moveCard(1L, 1L, 3))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("移動先リストのカード件数=2");

        verify(cardRepository, never()).save(any(Card.class));
    }

    // ----- 以下、存在しないリソースが ResourceNotFoundException になることのテスト（Issue #47） -----
    // RuntimeException のままだと GlobalExceptionHandler が 404 ではなく 500 として扱ってしまうため、型まで固定する。

    @Test
    void createCard_リストが存在しない場合はResourceNotFoundException() {
        when(boardListRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cardService.createCard(999L, "x", null, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("List not found: 999");
    }

    @Test
    void getCardsByListId_リストが存在しない場合はResourceNotFoundException() {
        when(boardListRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cardService.getCardsByListId(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateCard_カードが存在しない場合はResourceNotFoundException() {
        when(cardRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cardService.updateCard(999L, "x", null, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Card not found: 999");
        verify(cardRepository, never()).save(any(Card.class));
    }

    @Test
    void setCompleted_カードが存在しない場合もResourceNotFoundException() {
        when(cardRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cardService.setCompleted(999L, true))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void moveCard_カードが存在しない場合はResourceNotFoundException() {
        when(cardRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cardService.moveCard(999L, 1L, 0))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Card not found: 999");
    }

    @Test
    void moveCard_移動先リストが存在しない場合はResourceNotFoundException() {
        BoardList list = new BoardList();
        list.setId(1L);
        when(cardRepository.findById(1L)).thenReturn(Optional.of(cardAt(1L, "A", 0, list)));
        when(boardListRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cardService.moveCard(1L, 999L, 0))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("List not found: 999");
        verify(cardRepository, never()).saveAll(any());
    }
}
