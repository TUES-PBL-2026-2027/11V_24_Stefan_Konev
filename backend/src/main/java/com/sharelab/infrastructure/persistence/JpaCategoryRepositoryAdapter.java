package com.sharelab.infrastructure.persistence;

import com.sharelab.domain.model.Category;
import com.sharelab.domain.repository.CategoryRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JpaCategoryRepositoryAdapter implements CategoryRepository {

    private final SpringDataCategoryRepository springDataRepository;

    public JpaCategoryRepositoryAdapter(SpringDataCategoryRepository springDataRepository) {
        this.springDataRepository = springDataRepository;
    }

    @Override
    public Optional<Category> findById(Long id) {
        return springDataRepository.findById(id);
    }

    @Override
    public Optional<Category> findByNameIgnoreCase(String name) {
        return springDataRepository.findByNameIgnoreCase(name);
    }

    @Override
    public List<Category> findAllOrderByName() {
        return springDataRepository.findAllByOrderByNameAsc();
    }

    @Override
    public Category save(Category category) {
        return springDataRepository.save(category);
    }
}
