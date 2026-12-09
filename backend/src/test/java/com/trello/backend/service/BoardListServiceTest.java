package com.trello.backend.service;

import com.trello.backend.entity.BoardList;
import com.trello.backend.exception.ResourceNotFoundException;
import com.trello.backend.repository.BoardListRepository;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BoardListServiceTest {

    @Mock
    private BoardListRepository boardListRepository;

    @InjectMocks
    private BoardListService boardListService;

    private BoardList listAt(Long id, String title, int position) {
        BoardList list = new BoardList();
        list.setId(id);
        list.setTitle(title);
        list.setPosition(position);
        return list;
    }

    @Test
    void deleteList_削除後に残ったリストのpositionが0から詰め直される() {
        BoardList a = listAt(1L, "A", 0);
        BoardList b = listAt(2L, "B", 1);
        BoardList c = listAt(3L, "C", 2);

        when(boardListRepository.findById(2L)).thenReturn(Optional.of(b));
        when(boardListRepository.findAllByOrderByPositionAsc())
                .thenReturn(new ArrayList<>(List.of(a, b, c)));

        boardListService.deleteList(2L);

        verify(boardListRepository).delete(b);
        assertThat(a.getPosition()).isEqualTo(0);
        assertThat(c.getPosition()).isEqualTo(1);
    }

    @Test
    void deleteList_存在しないIDではResourceNotFoundExceptionを投げ削除もsaveも行わない() {
        when(boardListRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> boardListService.deleteList(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("List not found: 99");

        verify(boardListRepository, never()).delete(any(BoardList.class));
        verify(boardListRepository, never()).saveAll(any());
    }

    // ----- Issue #47: 存在しないリストは ResourceNotFoundException（→ 404）になること -----

    @Test
    void updateList_リストが存在しない場合はResourceNotFoundException() {
        when(boardListRepository.findWithCardsById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> boardListService.updateList(999L, "x"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("List not found: 999");
        verify(boardListRepository, never()).save(any(BoardList.class));
    }

    // ----- Issue #49: getAllLists / createList / updateList の正常系 -----

    @Test
    void getAllLists_position順に並んだリストをそのまま返す() {
        List<BoardList> lists = List.of(listAt(1L, "A", 0), listAt(2L, "B", 1));
        when(boardListRepository.findAllWithCardsOrderByPositionAsc()).thenReturn(lists);

        assertThat(boardListService.getAllLists()).isSameAs(lists);
    }

    @Test
    void getAllLists_リストが無ければ空リストを返す() {
        when(boardListRepository.findAllWithCardsOrderByPositionAsc()).thenReturn(List.of());

        assertThat(boardListService.getAllLists()).isEmpty();
    }

    @Test
    void createList_既存の件数を末尾のpositionとして採番して保存する() {
        when(boardListRepository.count()).thenReturn(3L);
        when(boardListRepository.save(any(BoardList.class))).thenAnswer(inv -> inv.getArgument(0));

        BoardList created = boardListService.createList("新しいリスト");

        ArgumentCaptor<BoardList> saved = ArgumentCaptor.forClass(BoardList.class);
        verify(boardListRepository).save(saved.capture());
        assertThat(created).isSameAs(saved.getValue());
        assertThat(created.getTitle()).isEqualTo("新しいリスト");
        assertThat(created.getPosition()).isEqualTo(3);
    }

    @Test
    void createList_最初のリストはposition0になる() {
        when(boardListRepository.count()).thenReturn(0L);
        when(boardListRepository.save(any(BoardList.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(boardListService.createList("最初").getPosition()).isEqualTo(0);
    }

    @Test
    void updateList_titleだけを更新しpositionは変えず保存する() {
        BoardList list = listAt(1L, "旧", 2);
        when(boardListRepository.findWithCardsById(1L)).thenReturn(Optional.of(list));
        when(boardListRepository.save(list)).thenReturn(list);

        BoardList updated = boardListService.updateList(1L, "新");

        assertThat(updated.getTitle()).isEqualTo("新");
        assertThat(updated.getPosition()).isEqualTo(2);
        verify(boardListRepository).save(list);
    }
}
