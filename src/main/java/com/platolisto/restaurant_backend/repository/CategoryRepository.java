package com.platolisto.restaurant_backend.repository;

import com.platolisto.restaurant_backend.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {

    /** Listado scoped por tenant, ordenado por displayOrder (independiente del filtro AOP). */
    List<Category> findAllByRestaurant_IdOrderByDisplayOrderAsc(Long restaurantId);
}
