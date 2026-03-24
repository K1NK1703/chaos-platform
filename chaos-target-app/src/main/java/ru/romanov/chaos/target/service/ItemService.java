package ru.romanov.chaos.target.service;

import ru.romanov.chaos.target.dto.request.ItemRequest;
import ru.romanov.chaos.target.dto.response.ItemResponse;

import java.util.List;
import java.util.UUID;

public interface ItemService {

    List<ItemResponse> getAll();

    ItemResponse getById(UUID id);

    ItemResponse create(ItemRequest request);

    ItemResponse update(UUID id, ItemRequest request);

    void delete(UUID id);
    
}
