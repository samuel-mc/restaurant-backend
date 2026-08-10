package com.platolisto.restaurant_backend.repository;

import com.platolisto.restaurant_backend.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    Optional<Product> findByUuid(UUID uuid);
    List<Product> findByIsAvailableTrue();

    /** Listado scoped por tenant (independiente del filtro AOP de Hibernate). */
    List<Product> findAllByRestaurant_Id(Long restaurantId);

    /** Cuenta productos activos (respeta {@code @SQLRestriction} deleted = false). */
    long countByRestaurant_Id(Long restaurantId);
}
