package shopping

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.BeforeAndAfter

class ShoppingBasketTest extends AnyFlatSpec with Matchers with BeforeAndAfter {
  var basket: ShoppingBasket = _

  before {
    basket = new ShoppingBasket()
  }

  "ShoppingBasket" should "start empty" in {
    basket.isEmpty shouldBe true
    basket.getItems shouldBe empty
    basket.getTotalPrice shouldBe 0.0
  }

  it should "add single items correctly" in {
    val apple = Item("Apple", 1.50)
    basket.addItem(apple, 2)

    basket.isEmpty shouldBe false
    basket.getItems should have size 1
    
    val basketItem = basket.getItems.head
    basketItem.item shouldEqual apple
    basketItem.quantity shouldBe 2
    basketItem.total shouldBe 3.0
    
    basket.getTotalPrice shouldBe 3.0
  }

  it should "add multiple different items" in {
    val apple = Item("Apple", 1.50)
    val banana = Item("Banana", 0.75)
    val milk = Item("Milk", 1.20)

    basket.addItem(apple, 2)
    basket.addItem(banana, 3)
    basket.addItem(milk, 1)

    basket.getItems should have size 3
    basket.getTotalPrice shouldBe 6.45 // (1.50*2) + (0.75*3) + (1.20*1)
  }

  it should "consolidate quantities when adding same item multiple times" in {
    val apple = Item("Apple", 1.50)
    
    basket.addItem(apple, 2) // Add 2 apples
    basket.addItem(apple, 3) // Add 3 more apples

    basket.getItems should have size 1
    
    val basketItem = basket.getItems.head
    basketItem.quantity shouldBe 5 // 2 + 3
    basketItem.total shouldBe 7.50 // 1.50 * 5
    
    basket.getTotalPrice shouldBe 7.50
  }

  it should "use default quantity of 1 when not specified" in {
    val bread = Item("Bread", 2.50)
    basket.addItem(bread) // No quantity specified

    val basketItem = basket.getItems.head
    basketItem.quantity shouldBe 1
    basketItem.total shouldBe 2.50
  }

  it should "remove items correctly" in {
    val apple = Item("Apple", 1.50)
    val banana = Item("Banana", 0.75)
    
    basket.addItem(apple, 2)
    basket.addItem(banana, 3)
    
    basket.removeItem("Apple")
    
    basket.getItems should have size 1
    basket.getItems.head.item.name shouldBe "Banana"
    basket.getTotalPrice shouldBe 2.25 // 0.75 * 3
  }

  it should "handle removing non-existent items gracefully" in {
    val apple = Item("Apple", 1.50)
    basket.addItem(apple, 2)
    
    basket.removeItem("NonExistentItem") // Should not cause error
    
    basket.getItems should have size 1
    basket.getItems.head.item.name shouldBe "Apple"
  }

  it should "clear all items" in {
    val apple = Item("Apple", 1.50)
    val banana = Item("Banana", 0.75)
    
    basket.addItem(apple, 2)
    basket.addItem(banana, 3)
    
    basket.clear()
    
    basket.isEmpty shouldBe true
    basket.getItems shouldBe empty
    basket.getTotalPrice shouldBe 0.0
  }


  it should "calculate correct totals for decimal prices" in {
    val expensiveItem = Item("TruffleOil", 45.99)
    val cheapItem = Item("Salt", 0.33)

    basket.addItem(expensiveItem, 1)
    basket.addItem(cheapItem, 3)

    basket.getTotalPrice shouldBe 46.98 +- 0.001 // 45.99 + (0.33 * 3)
  }


  it should "maintain correct totals after multiple operations" in {
    val apple = Item("Apple", 1.50)
    val banana = Item("Banana", 0.75)
    val milk = Item("Milk", 1.20)

    // Add items
    basket.addItem(apple, 2)    // £3.00
    basket.addItem(banana, 4)   // £3.00
    basket.addItem(milk, 1)     // £1.20
    // Total should be £7.20

    basket.getTotalPrice shouldBe 7.20

    // Add more apples (should consolidate)
    basket.addItem(apple, 1)    // Now 3 apples = £4.50
    // Total should be £8.70

    basket.getTotalPrice shouldBe 8.70

    // Remove bananas
    basket.removeItem("Banana")
    // Total should be £5.70 (apples + milk)

    basket.getTotalPrice shouldBe 5.70

    // Verify final state
    basket.getItems should have size 2
    val itemNames = basket.getItems.map(_.item.name)
    itemNames should contain("Apple")
    itemNames should contain("Milk")
    itemNames should not contain "Banana"
  }

}