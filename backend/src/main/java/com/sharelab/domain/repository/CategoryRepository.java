package com.sharelab.domain.repository;

import com.sharelab.domain.model.Category;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository {

    Optional<Category> findById(Long id);

    Optional<Category> findByNameIgnoreCase(String name);

    List<Category> findAllOrderByName();

    Category save(Category category);
}
