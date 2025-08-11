package shopping

import scala.collection.mutable

// Mock StockService that doesn't use Kafka
class MockStockService extends StockService {
  private val mockStockCache = mutable.Map[String, Stock]()

  // Override to avoid Kafka initialization
  override def initializeConsumer(): Unit = {
    // Do nothing - no Kafka needed for unit tests
  }

  // Add method to populate test data
  def addTestStock(stock: Stock): Unit = {
    mockStockCache.put(stock.Product, stock)
  }

  def clearTestStock(): Unit = {
    mockStockCache.clear()
  }

  override def getAllStock: List[Stock] = mockStockCache.values.toList

  override def getStockByProduct(product: String): Option[Stock] = mockStockCache.get(product)

  // Override shutdown to avoid Kafka cleanup
  override def shutdown(): Unit = {
    // Do nothing for mock
  }
}

// Mock PurchaseService that doesn't send Kafka messages
class MockPurchaseService(stockService: StockService) extends PurchaseService(stockService) {
  var sentStockUpdates: List[Stock] = List.empty

  // Override to avoid Kafka producer initialization
  override protected def initializeProducer(): Unit = {
    // Do nothing - no Kafka needed for unit tests
  }

  // Override to capture stock updates instead of sending to Kafka
  override protected def sendStockUpdate(stock: Stock): Unit = {
    sentStockUpdates = sentStockUpdates :+ stock
  }

  def clearSentUpdates(): Unit = {
    sentStockUpdates = List.empty
  }

  // Override shutdown to avoid Kafka cleanup
  override def shutdown(): Unit = {
    // Do nothing for mock
  }

  def testValidateStockAvailability(items: List[BasketItem]): List[String] = {
    validateStockAvailability(items)
  }

  def testCalculateDiscounts(items: List[BasketItem]): DiscountResult = {
    calculateDiscounts(items)
  }
}