package com.example.orderapi.product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

	@Modifying(flushAutomatically = true)
	@Query("update Product p set p.stockQuantity = p.stockQuantity - :qty, p.version = p.version+1"
			+ " where p.id = :id and p.stockQuantity >= :qty")
	int decreaseStock(@Param("id") Long id, @Param("qty") int qty);

	@Modifying(flushAutomatically = true)
	@Query("update Product p set p.stockQuantity = p.stockQuantity + :qty, p.version = p.version+1"
			+ " where p.id = :id")
	int increaseStock(@Param("id") Long id, @Param("qty") int qty);

}
