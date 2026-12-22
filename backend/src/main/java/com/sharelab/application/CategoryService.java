package com.sharelab.application;

import com.sharelab.domain.repository.CategoryRepository;
import com.sharelab.presentation.dto.response.CategoryResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listAll() {
        return categoryRepository.findAllOrderByName().stream()
                .map(CategoryResponse::from)
                .toList();
    }
}
