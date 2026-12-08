package com.trello.backend.service;

import com.trello.backend.entity.BoardList;
import com.trello.backend.exception.ResourceNotFoundException;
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

    @Transactional(readOnly = true)
    public List<BoardList> getAllLists() {
        return boardListRepository.findAllWithCardsOrderByPositionAsc();
    }

    public BoardList createList(String title) {
        int position = (int) boardListRepository.count();
        BoardList list = new BoardList();
        list.setTitle(title);
        list.setPosition(position);
        return boardListRepository.save(list);
    }

    public BoardList updateList(Long id, String title) {
        BoardList list = boardListRepository.findWithCardsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("List not found: " + id));
        list.setTitle(title);
        return boardListRepository.save(list);
    }

    public void deleteList(Long id) {
        BoardList list = boardListRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("List not found: " + id));

        List<BoardList> siblings = boardListRepository.findAllByOrderByPositionAsc();
        boardListRepository.delete(list);

        // createList は position の連番（0..n-1）を前提に件数で採番するため、削除後に詰め直す
        siblings.remove(list);
        for (int i = 0; i < siblings.size(); i++) {
            siblings.get(i).setPosition(i);
        }
        boardListRepository.saveAll(siblings);
    }
}
