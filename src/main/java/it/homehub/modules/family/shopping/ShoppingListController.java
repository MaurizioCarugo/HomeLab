package it.homehub.modules.family.shopping;

import java.util.List;

import it.homehub.core.security.SecurityAuthorities;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.validation.Valid;

@Controller
public class ShoppingListController {

	private final ShoppingListService shoppingListService;

	public ShoppingListController(ShoppingListService shoppingListService) {
		this.shoppingListService = shoppingListService;
	}

	@GetMapping("/family/shopping-list")
	public String shoppingList(Authentication authentication, Model model) {
		populateList(authentication, model);
		model.addAttribute("itemForm", new ShoppingItemForm());
		return "family/shopping/list";
	}

	@PostMapping("/family/shopping-list/items")
	public String addItem(
			@Valid @ModelAttribute("itemForm") ShoppingItemForm form,
			BindingResult bindingResult,
			Authentication authentication,
			Model model,
			RedirectAttributes redirectAttributes) {
		if (!bindingResult.hasErrors()) {
			shoppingListService.add(form);
			redirectAttributes.addFlashAttribute("successMessage", "Prodotto aggiunto alla lista.");
			return "redirect:/family/shopping-list";
		}
		populateList(authentication, model);
		return "family/shopping/list";
	}

	@GetMapping("/family/shopping-list/items/{id}/edit")
	public String editItem(
			@PathVariable Long id,
			Model model,
			RedirectAttributes redirectAttributes) {
		try {
			model.addAttribute("itemForm", shoppingListService.findForm(id));
			model.addAttribute("itemId", id);
			return "family/shopping/item-form";
		}
		catch (ShoppingItemNotFoundException exception) {
			redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
			return "redirect:/family/shopping-list";
		}
	}

	@PostMapping("/family/shopping-list/items/{id}")
	public String renameItem(
			@PathVariable Long id,
			@Valid @ModelAttribute("itemForm") ShoppingItemForm form,
			BindingResult bindingResult,
			Model model,
			RedirectAttributes redirectAttributes) {
		if (!bindingResult.hasErrors()) {
			try {
				shoppingListService.rename(id, form);
				redirectAttributes.addFlashAttribute("successMessage", "Prodotto aggiornato.");
				return "redirect:/family/shopping-list";
			}
			catch (ShoppingItemNotFoundException exception) {
				bindingResult.reject("shoppingItem.notFound", exception.getMessage());
			}
		}
		model.addAttribute("itemId", id);
		return "family/shopping/item-form";
	}

	@PostMapping("/family/shopping-list/items/{id}/toggle")
	public String togglePurchased(@PathVariable Long id, RedirectAttributes redirectAttributes) {
		try {
			shoppingListService.togglePurchased(id);
			redirectAttributes.addFlashAttribute("successMessage", "Stato del prodotto aggiornato.");
		}
		catch (ShoppingItemNotFoundException exception) {
			redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
		}
		return "redirect:/family/shopping-list";
	}

	@PostMapping("/family/shopping-list/items/{id}/remove")
	public String removeItem(@PathVariable Long id, RedirectAttributes redirectAttributes) {
		try {
			shoppingListService.remove(id);
			redirectAttributes.addFlashAttribute("successMessage", "Prodotto rimosso dalla lista.");
		}
		catch (ShoppingItemNotFoundException exception) {
			redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
		}
		return "redirect:/family/shopping-list";
	}

	private void populateList(Authentication authentication, Model model) {
		List<ShoppingItemView> items = shoppingListService.findAll();
		List<ShoppingItemView> itemsToBuy = items.stream().filter(item -> !item.purchased()).toList();
		List<ShoppingItemView> purchasedItems = items.stream().filter(ShoppingItemView::purchased).toList();
		model.addAttribute("itemsToBuy", itemsToBuy);
		model.addAttribute("purchasedItems", purchasedItems);
		model.addAttribute("toBuyCount", itemsToBuy.size());
		model.addAttribute("canWrite", hasShoppingWrite(authentication));
	}

	private static boolean hasShoppingWrite(Authentication authentication) {
		return authentication != null && authentication.getAuthorities().stream()
				.anyMatch(authority -> SecurityAuthorities.SHOPPING_WRITE.equals(authority.getAuthority()));
	}
}
