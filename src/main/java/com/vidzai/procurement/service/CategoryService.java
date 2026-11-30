package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.CategoryRequest;
import com.vidzai.procurement.entity.Category;
import com.vidzai.procurement.exception.DuplicateResourceException;
import com.vidzai.procurement.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final UserAccessService userAccessService;

    public CategoryService(
            CategoryRepository categoryRepository,
            UserAccessService userAccessService) {

        this.categoryRepository = categoryRepository;
        this.userAccessService = userAccessService;
    }

    // Get all active categories
    @Transactional(readOnly = true)
    public List<Category> list() {
        return categoryRepository.findByActiveTrue();
    }

    // Create a new category
    @Transactional
    public Category create(CategoryRequest request, Long userId) {

        // Only ADMIN can create categories
        userAccessService.requireAnyRole(userId, "ADMIN");

        // Check duplicate category code
        if (categoryRepository.existsByCode(request.getCode())) {
            throw new DuplicateResourceException(
                    "Category code already exists: " + request.getCode()
            );
        }

        Category category = new Category();

        category.setCode(request.getCode().trim());
        category.setName(request.getName().trim());
        category.setDescription(request.getDescription());
        category.setActive(true);

        return categoryRepository.save(category);
    }
}