package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {
}
