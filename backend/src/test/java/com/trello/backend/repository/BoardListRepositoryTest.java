package com.trello.backend.repository;

import com.trello.backend.entity.BoardList;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class BoardListRepositoryTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private BoardListRepository boardListRepository;

    private void persistList(String title, int position) {
        BoardList list = new BoardList();
        list.setTitle(title);
        list.setPosition(position);
        em.persistAndFlush(list);
    }

    @Test
    void findAllByOrderByPositionAsc_position順で返す() {
        persistList("C", 2);
        persistList("A", 0);
        persistList("B", 1);

        assertThat(boardListRepository.findAllByOrderByPositionAsc())
                .extracting(BoardList::getTitle)
                .containsExactly("A", "B", "C");
    }

    @Test
    void findAllByOrderByPositionAsc_リストが無ければ空リストを返す() {
        assertThat(boardListRepository.findAllByOrderByPositionAsc()).isEmpty();
    }
}
