package com.trello.backend.controller;

import com.trello.backend.entity.BoardList;
import com.trello.backend.entity.Card;
import com.trello.backend.repository.BoardListRepository;
import com.trello.backend.repository.CardRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Issue #76: open-in-view に頼らず、リストとカードを返せることを実際の JPA まで通して確かめる。
 *
 * このクラスには @Transactional を付けない。付けるとテスト自身のトランザクションが
 * MockMvc の呼び出しまで包み、トランザクション外の遅延ロードが成功してしまって検証にならない。
 * そのため後片付けは @AfterEach で行う。
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
class BoardListApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BoardListRepository boardListRepository;

    @Autowired
    private CardRepository cardRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private Environment environment;

    private Statistics statistics;

    @BeforeEach
    void setUp() {
        statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }

    @AfterEach
    void tearDown() {
        cardRepository.deleteAll();
        boardListRepository.deleteAll();
    }

    private BoardList saveList(String title, int position) {
        BoardList list = new BoardList();
        list.setTitle(title);
        list.setPosition(position);
        return boardListRepository.save(list);
    }

    private void saveCard(BoardList list, String title, int position) {
        Card card = new Card();
        card.setTitle(title);
        card.setPosition(position);
        card.setList(list);
        cardRepository.save(card);
    }

    @Test
    void open_in_viewが無効になっている() throws Exception {
        assertThat(environment.getProperty("spring.jpa.open-in-view")).isEqualTo("false");
        // テスト用の application.properties は main の同名ファイルを置き換えるため、
        // 上の確認だけでは本番側の設定を見ていない。main のファイルにも書かれていることを確かめる
        assertThat(Files.readAllLines(Path.of("src/main/resources/application.properties")))
                .contains("spring.jpa.open-in-view=false");
    }

    @Test
    void getAllLists_リストとカードをそれぞれposition順に入れ子で返す() throws Exception {
        BoardList doing = saveList("Doing", 1);
        BoardList todo = saveList("ToDo", 0);
        saveCard(todo, "後", 1);
        saveCard(todo, "先", 0);
        saveCard(doing, "作業中", 0);

        mockMvc.perform(get("/api/lists"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("ToDo"))
                .andExpect(jsonPath("$[0].cards.length()").value(2))
                .andExpect(jsonPath("$[0].cards[0].title").value("先"))
                .andExpect(jsonPath("$[0].cards[1].title").value("後"))
                .andExpect(jsonPath("$[0].cards[0].listId").value(todo.getId()))
                .andExpect(jsonPath("$[1].title").value("Doing"))
                .andExpect(jsonPath("$[1].cards.length()").value(1))
                .andExpect(jsonPath("$[1].cards[0].title").value("作業中"));
    }

    @Test
    void getAllLists_カードが無いリストも空配列で返す() throws Exception {
        saveList("空のリスト", 0);

        mockMvc.perform(get("/api/lists"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].cards.length()").value(0));
    }

    @Test
    void getAllLists_リストの件数によらずSQLは1回で済む() throws Exception {
        for (int i = 0; i < 5; i++) {
            BoardList list = saveList("リスト" + i, i);
            saveCard(list, "カード" + i, 0);
        }

        statistics.clear();
        mockMvc.perform(get("/api/lists"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5));

        // 修正前はリスト1回 + リストごとにカード1回で 6 回だった
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void updateList_カードを持つリストを更新してもカードを含めて返す() throws Exception {
        BoardList list = saveList("旧", 0);
        saveCard(list, "カード", 0);

        mockMvc.perform(put("/api/lists/{id}", list.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"新\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("新"))
                .andExpect(jsonPath("$.cards.length()").value(1))
                .andExpect(jsonPath("$.cards[0].title").value("カード"));
    }
}
