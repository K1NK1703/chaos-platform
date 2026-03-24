package ru.romanov.chaos.target.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.romanov.chaos.target.model.entity.Item;

import java.util.UUID;

public interface ItemRepository extends JpaRepository<Item, UUID> {}
