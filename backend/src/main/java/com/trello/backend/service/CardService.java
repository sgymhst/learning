package com.trello.backend.service;

import com.trello.backend.entity.BoardList;
import com.trello.backend.entity.Card;
import com.trello.backend.exception.InvalidRequestException;
import com.trello.backend.exception.ResourceNotFoundException;
import com.trello.backend.repository.BoardListRepository;
import com.trello.backend.repository.CardRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class CardService {

    private final CardRepository cardRepository;
    private final BoardListRepository boardListRepository;

    public CardService(CardRepository cardRepository, BoardListRepository boardListRepository) {
        this.cardRepository = cardRepository;
        this.boardListRepository = boardListRepository;
    }

    @Transactional(readOnly = true)
    public List<Card> searchCards(String keyword) {
        return cardRepository.searchByKeyword(keyword);
    }

    @Transactional(readOnly = true)
    public List<Card> getCardsByListId(Long listId) {
        BoardList list = boardListRepository.findById(listId)
                .orElseThrow(() -> new ResourceNotFoundException("List not found: " + listId));
        return cardRepository.findByListOrderByPositionAsc(list);
    }

    public Card createCard(Long listId, String title, String memo, java.time.LocalDate dueDate) {
        BoardList list = boardListRepository.findById(listId)
                .orElseThrow(() -> new ResourceNotFoundException("List not found: " + listId));
        int position = cardRepository.findByListOrderByPositionAsc(list).size();
        Card card = new Card();
        card.setTitle(title);
        card.setMemo(memo);
        card.setDueDate(dueDate);
        card.setPosition(position);
        card.setList(list);
        return cardRepository.save(card);
    }

    public Card updateCard(Long id, String title, String memo, java.time.LocalDate dueDate) {
        Card card = cardRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Card not found: " + id));
        card.setTitle(title);
        card.setMemo(memo);
        card.setDueDate(dueDate);
        return cardRepository.save(card);
    }

    public Card setCompleted(Long id, boolean completed) {
        Card card = cardRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Card not found: " + id));
        card.setCompleted(completed);
        return cardRepository.save(card);
    }

    public void deleteCard(Long id) {
        // 存在しないIDは何もしない（既存の 204 応答を変えないため）
        Card card = cardRepository.findById(id).orElse(null);
        if (card == null) return;

        List<Card> siblings = cardRepository.findByListOrderByPositionAsc(card.getList());
        cardRepository.delete(card);

        // createCard は position の連番（0..n-1）を前提に件数で採番するため、削除後に詰め直す
        siblings.remove(card);
        for (int i = 0; i < siblings.size(); i++) {
            siblings.get(i).setPosition(i);
        }
        cardRepository.saveAll(siblings);
    }

    // カードをリスト間移動 or リスト内並び替え（D&D用）
    public Card moveCard(Long cardId, Long targetListId, int targetPosition) {
        Card card = cardRepository.findById(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Card not found: " + cardId));
        BoardList targetList = boardListRepository.findById(targetListId)
                .orElseThrow(() -> new ResourceNotFoundException("List not found: " + targetListId));

        // 元のリストのカードを詰める
        BoardList sourceList = card.getList();
        if (!sourceList.getId().equals(targetListId)) {
            List<Card> sourceCards = cardRepository.findByListOrderByPositionAsc(sourceList);
            sourceCards.remove(card);
            for (int i = 0; i < sourceCards.size(); i++) {
                sourceCards.get(i).setPosition(i);
            }
            cardRepository.saveAll(sourceCards);
        }

        // 移動先のカードのpositionをずらす
        List<Card> targetCards = cardRepository.findByListOrderByPositionAsc(targetList);
        targetCards.remove(card);

        // targetPosition の上限は移動先リストのカード件数に依存するため、DTO の @Min では検証できない。
        // 範囲外のまま add(index, card) に渡すと IndexOutOfBoundsException になるので、ここで弾く。
        if (targetPosition > targetCards.size()) {
            throw new InvalidRequestException(
                    "移動先の位置が範囲外です: targetPosition=" + targetPosition
                            + ", 移動先リストのカード件数=" + targetCards.size());
        }

        targetCards.add(targetPosition, card);
        for (int i = 0; i < targetCards.size(); i++) {
            targetCards.get(i).setPosition(i);
        }
        cardRepository.saveAll(targetCards);

        card.setList(targetList);
        card.setPosition(targetPosition);
        return cardRepository.save(card);
    }
}
