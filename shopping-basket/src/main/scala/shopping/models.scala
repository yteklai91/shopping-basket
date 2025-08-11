package shopping

// Data models for the shopping application

case class Item(name: String, price: Double)

case class BasketItem(item: Item, quantity: Int, total: Double)

case class Stock(
  Product: String,
  Stock: Int,
  Price: Double,
  Promotion: Option[String] = None,
  Instant_Discount: Option[Int] = None,
  Conditional_quantity: Option[Int] = None,
  Conditional_Discount_type: Option[String] = None,
  Conditional_Discount: Option[String] = None,
  Conditional_Product_Discount: Option[Int] = None
)
