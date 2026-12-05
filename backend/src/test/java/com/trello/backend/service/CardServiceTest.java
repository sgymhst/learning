package com.trello.backend.service;

import com.trello.backend.entity.BoardList;
import com.trello.backend.entity.Card;
import com.trello.backend.exception.InvalidRequestException;
import com.trello.backend.exception.ResourceNotFoundException;
import com.trello.backend.repository.BoardListRepository;
import com.trello.backend.repository.CardRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
import static org.mockito.Mockito.times;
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

    // ===== moveCard の正常系（Issue #49）=====
    // D&D（F-8 リスト間移動 / F-11 リスト内並び替え）を支える、リポジトリで最も複雑な position 演算。
    // 件数だけでなく「並びと position が連番 0..n-1 になること」「保存対象が正しいこと」を検証する。

    private BoardList listWithId(Long id) {
        BoardList list = new BoardList();
        list.setId(id);
        return list;
    }

    private List<String> titlesOf(List<Card> cards) {
        return cards.stream().map(Card::getTitle).toList();
    }

    private List<Integer> positionsOf(List<Card>... groups) {
        return java.util.Arrays.stream(groups).flatMap(List::stream).map(Card::getPosition).toList();
    }

    /** 同じリスト内の移動に必要なスタブを用意する。リストの中身は呼び出し後に確認できるよう同じインスタンスを返す */
    private List<Card> stubSameList(BoardList list, Card moving, Card... all) {
        List<Card> inList = new ArrayList<>(List.of(all));
        when(cardRepository.findById(moving.getId())).thenReturn(Optional.of(moving));
        when(boardListRepository.findById(list.getId())).thenReturn(Optional.of(list));
        when(cardRepository.findByListOrderByPositionAsc(list)).thenReturn(inList);
        when(cardRepository.save(moving)).thenReturn(moving);
        return inList;
    }

    @Test
    void moveCard_同じリスト内で先頭へ移動すると並びとpositionが入れ替わる() {
        BoardList list = listWithId(1L);
        Card a = cardAt(1L, "A", 0, list), b = cardAt(2L, "B", 1, list);
        Card c = cardAt(3L, "C", 2, list), d = cardAt(4L, "D", 3, list);
        stubSameList(list, c, a, b, c, d);

        Card result = cardService.moveCard(3L, 1L, 0);

        assertThat(result).isSameAs(c);
        assertThat(result.getPosition()).isEqualTo(0);
        assertThat(result.getList()).isSameAs(list);
        // C が先頭に入り、A・B が後ろへずれる。D は動かない
        assertThat(List.of(c.getPosition(), a.getPosition(), b.getPosition(), d.getPosition()))
                .containsExactly(0, 1, 2, 3);
    }

    @Test
    void moveCard_同じリスト内で中間へ移動すると前後のpositionがずれる() {
        BoardList list = listWithId(1L);
        Card a = cardAt(1L, "A", 0, list), b = cardAt(2L, "B", 1, list);
        Card c = cardAt(3L, "C", 2, list), d = cardAt(4L, "D", 3, list);
        stubSameList(list, a, a, b, c, d);

        cardService.moveCard(1L, 1L, 2);

        // 並びは B, C, A, D になる
        assertThat(List.of(b.getPosition(), c.getPosition(), a.getPosition(), d.getPosition()))
                .containsExactly(0, 1, 2, 3);
        assertThat(a.getPosition()).isEqualTo(2);
    }

    @Test
    void moveCard_同じリスト内で末尾へ移動できる() {
        BoardList list = listWithId(1L);
        Card a = cardAt(1L, "A", 0, list), b = cardAt(2L, "B", 1, list);
        Card c = cardAt(3L, "C", 2, list), d = cardAt(4L, "D", 3, list);
        stubSameList(list, a, a, b, c, d);

        cardService.moveCard(1L, 1L, 3);

        // 並びは B, C, D, A になる
        assertThat(List.of(b.getPosition(), c.getPosition(), d.getPosition(), a.getPosition()))
                .containsExactly(0, 1, 2, 3);
    }

    @Test
    void moveCard_同じ位置への移動では並びもpositionも変わらない() {
        BoardList list = listWithId(1L);
        Card a = cardAt(1L, "A", 0, list), b = cardAt(2L, "B", 1, list), c = cardAt(3L, "C", 2, list);
        stubSameList(list, b, a, b, c);

        cardService.moveCard(2L, 1L, 1);

        assertThat(List.of(a.getPosition(), b.getPosition(), c.getPosition())).containsExactly(0, 1, 2);
    }

    @Test
    @SuppressWarnings("unchecked")
    void moveCard_同じリスト内の移動では移動元の詰め直し用saveAllを呼ばず保存は1回だけ() {
        BoardList list = listWithId(1L);
        Card a = cardAt(1L, "A", 0, list), b = cardAt(2L, "B", 1, list), c = cardAt(3L, "C", 2, list);
        stubSameList(list, c, a, b, c);

        cardService.moveCard(3L, 1L, 0);

        ArgumentCaptor<List<Card>> saved = ArgumentCaptor.forClass(List.class);
        verify(cardRepository, times(1)).saveAll(saved.capture());
        assertThat(titlesOf(saved.getValue())).containsExactly("C", "A", "B");
    }

    /** リスト間移動のスタブ。移動元・移動先のカード一覧を、呼び出し後に確認できる同じインスタンスで返す */
    private void stubCrossList(BoardList source, BoardList target, Card moving, List<Card> sourceCards, List<Card> targetCards) {
        when(cardRepository.findById(moving.getId())).thenReturn(Optional.of(moving));
        when(boardListRepository.findById(target.getId())).thenReturn(Optional.of(target));
        when(cardRepository.findByListOrderByPositionAsc(source)).thenReturn(sourceCards);
        when(cardRepository.findByListOrderByPositionAsc(target)).thenReturn(targetCards);
        when(cardRepository.save(moving)).thenReturn(moving);
    }

    @Test
    void moveCard_リスト間の移動で移動元は詰まり移動先はずれる() {
        BoardList source = listWithId(1L), target = listWithId(2L);
        Card a = cardAt(1L, "A", 0, source), b = cardAt(2L, "B", 1, source), c = cardAt(3L, "C", 2, source);
        Card x = cardAt(4L, "X", 0, target), y = cardAt(5L, "Y", 1, target);
        stubCrossList(source, target, b,
                new ArrayList<>(List.of(a, b, c)), new ArrayList<>(List.of(x, y)));

        Card result = cardService.moveCard(2L, 2L, 1);

        // 移動元: A, C が 0, 1 に詰まる
        assertThat(a.getPosition()).isEqualTo(0);
        assertThat(c.getPosition()).isEqualTo(1);
        // 移動先: X, B, Y が 0, 1, 2
        assertThat(x.getPosition()).isEqualTo(0);
        assertThat(result.getPosition()).isEqualTo(1);
        assertThat(y.getPosition()).isEqualTo(2);
        // B の所属リストが移動先に変わっている
        assertThat(result.getList()).isSameAs(target);
    }

    @Test
    void moveCard_リスト間で移動先の先頭へ入れられる() {
        BoardList source = listWithId(1L), target = listWithId(2L);
        Card a = cardAt(1L, "A", 0, source), b = cardAt(2L, "B", 1, source);
        Card x = cardAt(4L, "X", 0, target), y = cardAt(5L, "Y", 1, target);
        stubCrossList(source, target, b,
                new ArrayList<>(List.of(a, b)), new ArrayList<>(List.of(x, y)));

        cardService.moveCard(2L, 2L, 0);

        assertThat(List.of(b.getPosition(), x.getPosition(), y.getPosition())).containsExactly(0, 1, 2);
        assertThat(a.getPosition()).isEqualTo(0);
    }

    @Test
    void moveCard_リスト間で移動先の末尾へ入れられる() {
        BoardList source = listWithId(1L), target = listWithId(2L);
        Card a = cardAt(1L, "A", 0, source), b = cardAt(2L, "B", 1, source);
        Card x = cardAt(4L, "X", 0, target), y = cardAt(5L, "Y", 1, target);
        stubCrossList(source, target, b,
                new ArrayList<>(List.of(a, b)), new ArrayList<>(List.of(x, y)));

        cardService.moveCard(2L, 2L, 2);

        assertThat(List.of(x.getPosition(), y.getPosition(), b.getPosition())).containsExactly(0, 1, 2);
    }

    @Test
    void moveCard_空のリストへ移動できる() {
        BoardList source = listWithId(1L), target = listWithId(2L);
        Card a = cardAt(1L, "A", 0, source), b = cardAt(2L, "B", 1, source), c = cardAt(3L, "C", 2, source);
        stubCrossList(source, target, b,
                new ArrayList<>(List.of(a, b, c)), new ArrayList<>());

        Card result = cardService.moveCard(2L, 2L, 0);

        assertThat(result.getList()).isSameAs(target);
        assertThat(result.getPosition()).isEqualTo(0);
        assertThat(a.getPosition()).isEqualTo(0);
        assertThat(c.getPosition()).isEqualTo(1);
    }

    @Test
    @SuppressWarnings("unchecked")
    void moveCard_移動元の最後の1枚を出すと移動元は空になる() {
        BoardList source = listWithId(1L), target = listWithId(2L);
        Card only = cardAt(1L, "only", 0, source);
        Card x = cardAt(4L, "X", 0, target);
        stubCrossList(source, target, only,
                new ArrayList<>(List.of(only)), new ArrayList<>(List.of(x)));

        cardService.moveCard(1L, 2L, 1);

        ArgumentCaptor<List<Card>> saved = ArgumentCaptor.forClass(List.class);
        // 移動元（空）と移動先の2回保存される
        verify(cardRepository, times(2)).saveAll(saved.capture());
        assertThat(saved.getAllValues().get(0)).isEmpty();
        assertThat(titlesOf(saved.getAllValues().get(1))).containsExactly("X", "only");
        assertThat(only.getList()).isSameAs(target);
    }

    @Test
    @SuppressWarnings("unchecked")
    void moveCard_リスト間の移動では移動元と移動先の両方が保存される() {
        BoardList source = listWithId(1L), target = listWithId(2L);
        Card a = cardAt(1L, "A", 0, source), b = cardAt(2L, "B", 1, source), c = cardAt(3L, "C", 2, source);
        Card x = cardAt(4L, "X", 0, target);
        stubCrossList(source, target, b,
                new ArrayList<>(List.of(a, b, c)), new ArrayList<>(List.of(x)));

        cardService.moveCard(2L, 2L, 0);

        ArgumentCaptor<List<Card>> saved = ArgumentCaptor.forClass(List.class);
        verify(cardRepository, times(2)).saveAll(saved.capture());
        assertThat(titlesOf(saved.getAllValues().get(0))).containsExactly("A", "C");   // 移動元
        assertThat(titlesOf(saved.getAllValues().get(1))).containsExactly("B", "X");   // 移動先
        verify(cardRepository).save(b);
    }

    // ===== createCard / updateCard / getCardsByListId の正常系（Issue #49）=====

    @Test
    void createCard_末尾のpositionで採番し入力値をすべて保存する() {
        BoardList list = listWithId(1L);
        when(boardListRepository.findById(1L)).thenReturn(Optional.of(list));
        when(cardRepository.findByListOrderByPositionAsc(list))
                .thenReturn(List.of(cardAt(1L, "A", 0, list), cardAt(2L, "B", 1, list), cardAt(3L, "C", 2, list)));
        when(cardRepository.save(any(Card.class))).thenAnswer(inv -> inv.getArgument(0));

        Card created = cardService.createCard(1L, "新規", "メモ", java.time.LocalDate.of(2026, 12, 31));

        ArgumentCaptor<Card> saved = ArgumentCaptor.forClass(Card.class);
        verify(cardRepository).save(saved.capture());
        assertThat(created).isSameAs(saved.getValue());
        assertThat(created.getTitle()).isEqualTo("新規");
        assertThat(created.getMemo()).isEqualTo("メモ");
        // #45: 期限日が保存されないバグと同じ型の欠陥を防ぐ
        assertThat(created.getDueDate()).isEqualTo(java.time.LocalDate.of(2026, 12, 31));
        assertThat(created.getPosition()).isEqualTo(3);
        assertThat(created.getList()).isSameAs(list);
    }

    @Test
    void createCard_空のリストでは先頭のposition0になり期限日はnullのまま() {
        BoardList list = listWithId(1L);
        when(boardListRepository.findById(1L)).thenReturn(Optional.of(list));
        when(cardRepository.findByListOrderByPositionAsc(list)).thenReturn(List.of());
        when(cardRepository.save(any(Card.class))).thenAnswer(inv -> inv.getArgument(0));

        Card created = cardService.createCard(1L, "新規", null, null);

        assertThat(created.getPosition()).isEqualTo(0);
        assertThat(created.getMemo()).isNull();
        assertThat(created.getDueDate()).isNull();
    }

    @Test
    void updateCard_title_memo_dueDateをすべて更新して保存する() {
        BoardList list = listWithId(1L);
        Card card = cardAt(1L, "旧", 0, list);
        card.setMemo("旧メモ");
        when(cardRepository.findById(1L)).thenReturn(Optional.of(card));
        when(cardRepository.save(card)).thenReturn(card);

        Card updated = cardService.updateCard(1L, "新", "新メモ", java.time.LocalDate.of(2027, 1, 15));

        assertThat(updated.getTitle()).isEqualTo("新");
        assertThat(updated.getMemo()).isEqualTo("新メモ");
        assertThat(updated.getDueDate()).isEqualTo(java.time.LocalDate.of(2027, 1, 15));
        // 更新で position や所属リストは変わらない
        assertThat(updated.getPosition()).isEqualTo(0);
        assertThat(updated.getList()).isSameAs(list);
        verify(cardRepository).save(card);
    }

    @Test
    void updateCard_dueDateにnullを渡すと期限日が消える() {
        Card card = cardAt(1L, "A", 0, listWithId(1L));
        card.setDueDate(java.time.LocalDate.of(2026, 12, 31));
        when(cardRepository.findById(1L)).thenReturn(Optional.of(card));
        when(cardRepository.save(card)).thenReturn(card);

        Card updated = cardService.updateCard(1L, "A", null, null);

        assertThat(updated.getDueDate()).isNull();
        assertThat(updated.getMemo()).isNull();
    }

    @Test
    void getCardsByListId_リストのカードをposition順で返す() {
        BoardList list = listWithId(1L);
        List<Card> cards = List.of(cardAt(1L, "A", 0, list), cardAt(2L, "B", 1, list));
        when(boardListRepository.findById(1L)).thenReturn(Optional.of(list));
        when(cardRepository.findByListOrderByPositionAsc(list)).thenReturn(cards);

        assertThat(cardService.getCardsByListId(1L)).isSameAs(cards);
    }
}
