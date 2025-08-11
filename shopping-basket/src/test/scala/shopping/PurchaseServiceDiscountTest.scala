package shopping

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.BeforeAndAfter

class PurchaseServiceDiscountTest extends AnyFlatSpec with Matchers with BeforeAndAfter {
  var stockService: MockStockService = _
  var purchaseService: MockPurchaseService = _

  before {
    stockService = new MockStockService()
    purchaseService = new MockPurchaseService(stockService)
  }

  after {
    stockService.clearTestStock()
    purchaseService.clearSentUpdates()
  }

  "PurchaseService discount calculation" should "apply instant discounts correctly" in {
    // Setup stock with instant discount
    val appleStock = Stock(
      Product = "Apple",
      Stock = 100,
      Price = 2.00,
      Promotion = Some("Instant"),
      Instant_Discount = Some(10), // 10% discount
      Conditional_quantity = None,
      Conditional_Discount = None,
      Conditional_Product_Discount = None
    )
    stockService.addTestStock(appleStock)

    // Create basket with items
    val basket = new ShoppingBasket()
    val apple = Item("Apple", 2.00)
    basket.addItem(apple, 3) // 3 apples at £2 each = £6 total

    // Calculate discount
    val items = basket.getItems
    val discountResult = purchaseService.testCalculateDiscounts(items)

    // Expected: 10% of £6 = £0.60 discount
    discountResult.totalSavings shouldBe 0.60 +- 0.001
    discountResult.appliedDiscounts should have size 1
    discountResult.appliedDiscounts.head should include("10% off Apple")
    discountResult.appliedDiscounts.head should include("-£0.6")
  }

  it should "apply conditional discounts correctly" in {
    // Setup stock: Buy 2 Bread, get 10% off Butter
    val breadStock = Stock(
      Product = "Bread",
      Stock = 50,
      Price = 1.50,
      Promotion = Some("Conditional"),
      Instant_Discount = None,
      Conditional_quantity = Some(2),
      Conditional_Discount = Some("Butter"),
      Conditional_Product_Discount = Some(10)
    )
    val butterStock = Stock(
      Product = "Butter",
      Stock = 30,
      Price = 3.00,
      Promotion = None,
      Instant_Discount = None,
      Conditional_quantity = None,
      Conditional_Discount = None,
      Conditional_Product_Discount = None
    )
    
    stockService.addTestStock(breadStock)
    stockService.addTestStock(butterStock)

    // Create basket
    val basket = new ShoppingBasket()
    basket.addItem(Item("Bread", 1.50), 2) // Qualifies for discount
    basket.addItem(Item("Butter", 3.00), 1) // Target product

    val items = basket.getItems
    val discountResult = purchaseService.testCalculateDiscounts(items)

    // Expected: 10% of £3 = £0.30 discount on butter
    discountResult.totalSavings shouldBe 0.30 +- 0.001
    discountResult.appliedDiscounts should have size 1
    discountResult.appliedDiscounts.head should include("10% off Butter")
    discountResult.appliedDiscounts.head should include("buy 2 Bread")
  }

  it should "apply multiple discounts when applicable" in {
    // Setup stocks with both instant and conditional discounts
    val milkStock = Stock(
      Product = "Milk",
      Stock = 20,
      Price = 1.20,
      Promotion = Some("Instant"),
      Instant_Discount = Some(15), // 15% instant discount
      Conditional_quantity = None,
      Conditional_Discount = None,
      Conditional_Product_Discount = None
    )
    val breadStock = Stock(
      Product = "Bread",
      Stock = 50,
      Price = 1.50,
      Promotion = Some("Conditional"),
      Instant_Discount = None,
      Conditional_quantity = Some(1),
      Conditional_Discount = Some("Milk"),
      Conditional_Product_Discount = Some(5) // 5% off milk when buying bread
    )
    
    stockService.addTestStock(milkStock)
    stockService.addTestStock(breadStock)

    val basket = new ShoppingBasket()
    basket.addItem(Item("Milk", 1.20), 2) // £2.40 total
    basket.addItem(Item("Bread", 1.50), 1) // Triggers conditional discount

    val items = basket.getItems
    val discountResult = purchaseService.testCalculateDiscounts(items)

    // Expected discounts:
    // 1. Instant 15% off milk: £2.40 * 0.15 = £0.36
    // 2. Conditional 5% off milk: £1.20 * 1 * 0.05 = £0.06 (only 1 qualifying milk)
    // Total: £0.42
    discountResult.totalSavings shouldBe 0.42 +- 0.001
    discountResult.appliedDiscounts should have size 2
  }

  it should "handle multiple qualifying sets for conditional discounts" in {
    // Setup: Buy 2 Cereal, get 20% off Milk
    val cerealStock = Stock(
      Product = "Cereal",
      Stock = 20,
      Price = 4.00,
      Promotion = Some("Conditional"),
      Instant_Discount = None,
      Conditional_quantity = Some(2),
      Conditional_Discount = Some("Milk"),
      Conditional_Product_Discount = Some(20)
    )
    val milkStock = Stock("Milk", 15, 1.50, None, None, None, None, None)
    
    stockService.addTestStock(cerealStock)
    stockService.addTestStock(milkStock)

    val basket = new ShoppingBasket()
    basket.addItem(Item("Cereal", 4.00), 4) // 2 qualifying sets
    basket.addItem(Item("Milk", 1.50), 3) // 3 milk available

    val items = basket.getItems
    val discountResult = purchaseService.testCalculateDiscounts(items)

    // Expected: 2 qualifying sets, min(2, 3) = 2 discounted milks
    // 20% off £1.50 * 2 = £0.60 discount
    discountResult.totalSavings shouldBe 0.60 +- 0.001
    discountResult.appliedDiscounts should have size 1
    discountResult.appliedDiscounts.head should include("20% off Milk")
  }

  it should "not apply conditional discount if target product not in basket" in {
    val breadStock = Stock(
      Product = "Bread",
      Stock = 50,
      Price = 1.50,
      Promotion = Some("Conditional"),
      Instant_Discount = None,
      Conditional_quantity = Some(2),
      Conditional_Discount = Some("Butter"), // Butter not in basket
      Conditional_Product_Discount = Some(10)
    )
    stockService.addTestStock(breadStock)

    val basket = new ShoppingBasket()
    basket.addItem(Item("Bread", 1.50), 3) // Qualifies but no target product

    val items = basket.getItems
    val discountResult = purchaseService.testCalculateDiscounts(items)

    discountResult.totalSavings shouldBe 0.0
    discountResult.appliedDiscounts shouldBe empty
  }

  it should "not apply conditional discount if quantity requirement not met" in {
    val breadStock = Stock(
      Product = "Bread",
      Stock = 50,
      Price = 1.50,
      Promotion = Some("Conditional"),
      Instant_Discount = None,
      Conditional_quantity = Some(3), // Need 3 but only buying 2
      Conditional_Discount = Some("Butter"),
      Conditional_Product_Discount = Some(10)
    )
    val butterStock = Stock("Butter", 30, 3.00, None, None, None, None, None)
    
    stockService.addTestStock(breadStock)
    stockService.addTestStock(butterStock)

    val basket = new ShoppingBasket()
    basket.addItem(Item("Bread", 1.50), 2) // Not enough to qualify
    basket.addItem(Item("Butter", 3.00), 1)

    val items = basket.getItems
    val discountResult = purchaseService.testCalculateDiscounts(items)

    discountResult.totalSavings shouldBe 0.0
    discountResult.appliedDiscounts shouldBe empty
  }

  it should "not apply discounts for products without promotion flags" in {
    val regularStock = Stock("RegularProduct", 10, 5.00, None, None, None, None, None)
    stockService.addTestStock(regularStock)

    val basket = new ShoppingBasket()
    basket.addItem(Item("RegularProduct", 5.00), 2)

    val items = basket.getItems
    val discountResult = purchaseService.testCalculateDiscounts(items)

    discountResult.totalSavings shouldBe 0.0
    discountResult.appliedDiscounts shouldBe empty
  }

  it should "handle edge case with zero quantity items" in {
    val appleStock = Stock(
      "Apple", 10, 2.00, Some("Instant"), Some(10), None, None, None
    )
    stockService.addTestStock(appleStock)

    val basket = new ShoppingBasket()
    basket.addItem(Item("Apple", 2.00), 0) // Zero quantity

    val items = basket.getItems
    val discountResult = purchaseService.testCalculateDiscounts(items)

    // Should handle gracefully - no discount on zero-priced items
    discountResult.totalSavings shouldBe 0.0
  }
}