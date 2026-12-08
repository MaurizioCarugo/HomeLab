package it.homehub.modules.family.shopping;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ShoppingListItemRepository extends JpaRepository<ShoppingListItem, Long> {

	List<ShoppingListItem> findAllByOrderByPurchasedAscCreatedAtAscIdAsc();
}
