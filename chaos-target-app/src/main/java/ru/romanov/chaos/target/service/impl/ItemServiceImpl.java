package ru.romanov.chaos.target.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.romanov.chaos.target.dto.request.ItemRequest;
import ru.romanov.chaos.target.dto.response.ItemResponse;
import ru.romanov.chaos.target.exception.ItemNotFoundException;
import ru.romanov.chaos.target.model.entity.Item;
import ru.romanov.chaos.target.repository.ItemRepository;
import ru.romanov.chaos.target.service.ItemService;
import ru.romanov.chaos.target.util.constants.ErrorMessages;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ItemServiceImpl implements ItemService {

    private final ItemRepository itemRepository;

    @Override
    public List<ItemResponse> getAll() {
        return itemRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public ItemResponse getById(UUID id) {
        return itemRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ItemNotFoundException(ErrorMessages.ITEM_NOT_FOUND + id));
    }

    @Transactional
    @Override
    public ItemResponse create(ItemRequest request) {
        LocalDateTime now = LocalDateTime.now();
        Item item = new Item(null, request.name(), request.description(), now, now);
        return toResponse(itemRepository.save(item));
    }

    @Transactional
    @Override
    public ItemResponse update(UUID id, ItemRequest request) {
        Item item = itemRepository.findById(id)
                .orElseThrow(() -> new ItemNotFoundException(ErrorMessages.ITEM_NOT_FOUND + id));
        item.setName(request.name());
        item.setDescription(request.description());
        item.setUpdatedAt(LocalDateTime.now());
        return toResponse(itemRepository.save(item));
    }

    @Transactional
    @Override
    public void delete(UUID id) {
        if (!itemRepository.existsById(id)) {
            throw new ItemNotFoundException(ErrorMessages.ITEM_NOT_FOUND + id);
        }
        itemRepository.deleteById(id);
    }

    private ItemResponse toResponse(Item item) {
        return new ItemResponse(item.getId(), item.getName(), item.getDescription(),
                item.getCreatedAt(), item.getUpdatedAt());
    }
}
