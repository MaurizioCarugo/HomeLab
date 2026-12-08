package it.homehub.modules.family.shopping;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShoppingListService {

	private final ShoppingListItemRepository itemRepository;

	public ShoppingListService(ShoppingListItemRepository itemRepository) {
		this.itemRepository = itemRepository;
	}

	@Transactional(readOnly = true)
	public List<ShoppingItemView> findAll() {
		return itemRepository.findAllByOrderByPurchasedAscCreatedAtAscIdAsc().stream()
				.map(ShoppingListService::toView)
				.toList();
	}

	@Transactional(readOnly = true)
	public ShoppingItemForm findForm(Long id) {
		ShoppingListItem item = findItem(id);
		ShoppingItemForm form = new ShoppingItemForm();
		form.setName(item.getName());
		return form;
	}

	@Transactional
	public Long add(ShoppingItemForm form) {
		return itemRepository.save(new ShoppingListItem(form.getName().trim())).getId();
	}

	@Transactional
	public void rename(Long id, ShoppingItemForm form) {
		findItem(id).rename(form.getName().trim());
	}

	@Transactional
	public void togglePurchased(Long id) {
		findItem(id).togglePurchased();
	}

	@Transactional
	public void remove(Long id) {
		itemRepository.delete(findItem(id));
	}

	private ShoppingListItem findItem(Long id) {
		return itemRepository.findById(id).orElseThrow(() -> new ShoppingItemNotFoundException(id));
	}

	private static ShoppingItemView toView(ShoppingListItem item) {
		return new ShoppingItemView(
				item.getId(),
				item.getName(),
				item.isPurchased(),
				item.getCreatedAt(),
				item.getUpdatedAt());
	}
}
