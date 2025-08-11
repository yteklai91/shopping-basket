package shopping

/**
 * Represents a shopping basket that holds items a customer wants to purchase.
 * This is a stateful class that maintains the current basket contents in memory.
 * Each basket is tied to a single user session - we don't persist this data.
 */
class ShoppingBasket {

  private var items: List[BasketItem] = List.empty

  /**
   * Adds an item to the basket or increases quantity if item already exists.
   * This method handles the common e-commerce pattern of "add to cart".
   */
  def addItem(item: Item, quantity: Int = 1): Unit = {
    // Check if we already have this item in the basket
    // Using find() to search by product name since that's our unique identifier
    items.find(_.item.name == item.name) match {
      case Some(existing) =>
        // Item already exists - need to update the quantity and recalculate total
        val newQty = existing.quantity + quantity
        val newTotal = item.price * newQty // Recalculate total for all units
        
        // Replace the existing item with updated quantities
        // Using map() to transform the list, only changing the matching item
        items = items.map { basketItem =>
          if (basketItem.item.name == item.name) {
            basketItem.copy(quantity = newQty, total = newTotal)
          } else basketItem 
        }
        
      case None =>
        // Item doesn't exist yet - add it as a new BasketItem
        // Using :+ operator to append to the end of the list
        items = items :+ BasketItem(item, quantity, item.price * quantity)
    }
  }

  /**
   * Completely removes an item from the basket.
   * Note: This removes ALL quantities of the item, not just one unit.
   */
  def removeItem(itemName: String): Unit = {
    // Filter out any items that match the given name
    // filterNot() returns a new list without the matching items
    items = items.filterNot(_.item.name == itemName)
  }


  def getItems: List[BasketItem] = items

  /**
   * Calculates the total price of all items in the basket.
   * This is computed on-demand rather than stored, which ensures it's always accurate
   * even if item prices change (though in practice, prices are usually fixed per session).
   */
  def getTotalPrice: Double = items.map(_.total).sum

  def clear(): Unit = {
    items = List.empty
  }

  def isEmpty: Boolean = items.isEmpty
}