package com.example.orderapi.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.example.orderapi.common.InvalidOrderStateException;

import jakarta.persistence.*;

@Entity
@Table(name = "orders")
public class CustomerOrder {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private OrderStatus status = OrderStatus.PLACED;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt = Instant.now();

	@OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<OrderItem> items = new ArrayList<>();

	@Version
	private Long version;

	@Column(name = "idempotency_key", length = 645, unique = true)
	private String idempotencyKey;

	public void addItem(OrderItem item) {
		items.add(item);
		item.setOrder(this);
	}

	public OrderStatus getStatus() {
		return status;
	}

	public void setStatus(OrderStatus status) {
		this.status = status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public List<OrderItem> getItems() {
		return items;
	}

	public void setItems(List<OrderItem> items) {
		this.items = items;
	}

	public void cancel() {
		if (status == OrderStatus.SHIPPED) {
			throw new InvalidOrderStateException("Order " + id + " has shipped and cannot be cancelled");
		}
		this.status = OrderStatus.CANCELLED;
	}

	public BigDecimal total() {
		return items.stream().map(i -> i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
				.reduce(BigDecimal.ZERO, BigDecimal::add);
	}

}
