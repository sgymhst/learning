package com.trello.backend.repository;

import com.trello.backend.entity.BoardList;
import com.trello.backend.entity.Card;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CardRepository を実際の JPQL / 派生クエリとして DB（H2）で実行する。
 *
 * これまで searchByKeyword は Mockito のスタブ越しにしか「カバー」されておらず、
 * JPQL そのもの（小文字化した LIKE、nullable な memo の扱い、並び順）は一度も実行されていなかった。
 */
@DataJpaTest
class CardRepositoryTest {

    @Autowired
    private TestEntityManager em;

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

    private Card persistCard(BoardList list, String title, String memo, int position) {
        Card card = new Card();
        card.setTitle(title);
        card.setMemo(memo);
        card.setPosition(position);
        card.setList(list);
        return em.persistAndFlush(card);
    }

    // ----- searchByKeyword -----

    @Test
    void searchByKeyword_titleに部分一致するカードを返す() {
        persistCard(todo, "牛乳を買う", null, 0);
        persistCard(todo, "掃除する", null, 1);

        assertThat(cardRepository.searchByKeyword("買う"))
                .extracting(Card::getTitle)
                .containsExactly("牛乳を買う");
    }

    @Test
    void searchByKeyword_memoに部分一致するカードも返す() {
        persistCard(todo, "タスクA", "締め切りは金曜日", 0);
        persistCard(todo, "タスクB", "特に無し", 1);

        assertThat(cardRepository.searchByKeyword("金曜"))
                .extracting(Card::getTitle)
                .containsExactly("タスクA");
    }

    @Test
    void searchByKeyword_大文字小文字を区別しない() {
        persistCard(todo, "Buy MILK", null, 0);
        persistCard(todo, "note", "Remember the Milk", 1);

        assertThat(cardRepository.searchByKeyword("milk"))
                .extracting(Card::getTitle)
                .containsExactlyInAnyOrder("Buy MILK", "note");
        assertThat(cardRepository.searchByKeyword("MILK"))
                .hasSize(2);
    }

    @Test
    void searchByKeyword_memoがnullのカードはtitleだけで判定され例外にならない() {
        persistCard(todo, "memoなし", null, 0);

        assertThat(cardRepository.searchByKeyword("memoなし")).hasSize(1);
        assertThat(cardRepository.searchByKeyword("存在しない")).isEmpty();
    }

    @Test
    void searchByKeyword_titleとmemoの両方に一致しても1件として返す() {
        persistCard(todo, "会議", "会議の資料", 0);

        assertThat(cardRepository.searchByKeyword("会議")).hasSize(1);
    }

    @Test
    void searchByKeyword_一致しなければ空リストを返す() {
        persistCard(todo, "タスクA", "メモ", 0);

        assertThat(cardRepository.searchByKeyword("zzz")).isEmpty();
    }

    @Test
    void searchByKeyword_結果はリストID順で同じリスト内ではposition順で返る() {
        // 挿入順をわざと崩す
        persistCard(doing, "task-d1", null, 1);
        persistCard(todo, "task-t2", null, 2);
        persistCard(doing, "task-d0", null, 0);
        persistCard(todo, "task-t0", null, 0);
        persistCard(todo, "task-t1", null, 1);

        assertThat(cardRepository.searchByKeyword("task"))
                .extracting(Card::getTitle)
                .containsExactly("task-t0", "task-t1", "task-t2", "task-d0", "task-d1");
    }

    // ----- searchByKeyword: LIKE のワイルドカード文字（#67） -----

    @Test
    void searchByKeyword_パーセントはワイルドカードではなく文字として扱う() {
        persistCard(todo, "abc", null, 0);
        persistCard(todo, "100% done", null, 1);
        persistCard(todo, "a_b", null, 2);
        persistCard(doing, "memo側", "達成率50%", 0);

        assertThat(cardRepository.searchByKeyword("%"))
                .extracting(Card::getTitle)
                .containsExactlyInAnyOrder("100% done", "memo側");
    }

    @Test
    void searchByKeyword_アンダースコアはワイルドカードではなく文字として扱う() {
        persistCard(todo, "abc", null, 0);
        persistCard(todo, "a_b", null, 1);
        persistCard(todo, "xyz", "snake_case", 2);

        assertThat(cardRepository.searchByKeyword("_"))
                .extracting(Card::getTitle)
                .containsExactlyInAnyOrder("a_b", "xyz");
    }

    @Test
    void searchByKeyword_アンダースコアを含む語は1文字違いの別の語に一致しない() {
        persistCard(todo, "a_b", null, 0);
        persistCard(todo, "axb", null, 1);

        assertThat(cardRepository.searchByKeyword("a_b"))
                .extracting(Card::getTitle)
                .containsExactly("a_b");
    }

    @Test
    void searchByKeyword_バックスラッシュも文字として扱う() {
        persistCard(todo, "C:\\temp", null, 0);
        persistCard(todo, "C:temp", null, 1);

        assertThat(cardRepository.searchByKeyword("C:\\t"))
                .extracting(Card::getTitle)
                .containsExactly("C:\\temp");
        assertThat(cardRepository.searchByKeyword("\\"))
                .extracting(Card::getTitle)
                .containsExactly("C:\\temp");
    }

    // ----- findByListOrderByPositionAsc -----

    @Test
    void findByListOrderByPositionAsc_指定したリストのカードだけをposition順で返す() {
        persistCard(todo, "C", null, 2);
        persistCard(todo, "A", null, 0);
        persistCard(doing, "other", null, 0);
        persistCard(todo, "B", null, 1);

        assertThat(cardRepository.findByListOrderByPositionAsc(todo))
                .extracting(Card::getTitle)
                .containsExactly("A", "B", "C");
    }

    @Test
    void findByListOrderByPositionAsc_カードが無いリストは空リストを返す() {
        persistCard(todo, "A", null, 0);

        assertThat(cardRepository.findByListOrderByPositionAsc(doing)).isEmpty();
    }
}
