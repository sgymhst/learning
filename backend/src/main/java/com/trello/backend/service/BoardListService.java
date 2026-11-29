package com.trello.backend.service;

import com.trello.backend.entity.BoardList;
import com.trello.backend.repository.BoardListRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class BoardListService {

    private final BoardListRepository boardListRepository;

    public BoardListService(BoardListRepository boardListRepository) {
        this.boardListRepository = boardListRepository;
    }

    public List<BoardList> getAllLists() {
        return boardListRepository.findAllByOrderByPositionAsc();
    }

    public BoardList createList(String title) {
        int position = (int) boardListRepository.count();
        BoardList list = new BoardList();
        list.setTitle(title);
        list.setPosition(position);
        return boardListRepository.save(list);
    }

    public BoardList updateList(Long id, String title) {
        BoardList list = boardListRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("List not found: " + id));
        list.setTitle(title);
        return boardListRepository.save(list);
    }

    public void deleteList(Long id) {
        boardListRepository.deleteById(id);
    }
}
