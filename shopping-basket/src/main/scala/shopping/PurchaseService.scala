package shopping

import org.apache.kafka.clients.producer.{KafkaProducer, ProducerConfig, ProducerRecord}
import org.apache.kafka.common.serialization.StringSerializer
import spray.json._
import java.util.Properties
import scala.collection.mutable

/**
 * Service responsible for processing customer purchases and managing inventory updates.
 * This is where the core business logic happens - validating stock, calculating discounts,
 * and ensuring inventory is properly updated after successful purchases.
 */
class PurchaseService(stockService: StockService) {

  private var producer: KafkaProducer[String, String] = _
  
  import JsonProtocol._
  
  initializeProducer()

  protected def initializeProducer(): Unit = {
    val props = new Properties()
    
    val kafkaBootstrapServers = sys.env.getOrElse("KAFKA_BOOTSTRAP_SERVERS", "kafka:29092")
    props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaBootstrapServers)
    props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, classOf[StringSerializer])
    props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, classOf[StringSerializer])
    
    
    props.put(ProducerConfig.ACKS_CONFIG, "all") 
    props.put(ProducerConfig.RETRIES_CONFIG, "3") 
    props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, "true") 

    producer = new KafkaProducer[String, String](props)
    println(s"Kafka producer initialized, connecting to: $kafkaBootstrapServers")
  }

  /**
   * Main method that processes a complete purchase transaction.
   * This orchestrates the entire checkout flow: validation, discounts, inventory updates.

   */
  def completePurchase(basket: ShoppingBasket): String = {
    val items = basket.getItems
    

    if (items.isEmpty) {
      throw new IllegalStateException("Cannot complete purchase: basket is empty")
    }

    println(s"Processing purchase for ${items.size} different items")

    // Step 1: Validate we have enough inventory for this purchase
    // Do this first before any state changes - fail fast if we can't fulfill the order
    val stockValidation = validateStockAvailability(items)
    if (stockValidation.nonEmpty) {
      throw new IllegalStateException(s"Insufficient stock: $stockValidation")
    }

    // Step 2: Calculate any applicable discounts
    // This doesn't change inventory yet, just computes savings
    val discountCalculation = calculateDiscounts(items)
    
    // Step 3: Update inventory levels and send notifications
    // This is the "point of no return" - after this, the purchase is committed
    val updatedProducts = mutable.ListBuffer[String]()
    
    items.foreach { basketItem =>
      val productName = basketItem.item.name
      val quantity = basketItem.quantity
      
      // Get current stock level and reduce it by purchased quantity
      stockService.getStockByProduct(productName) match {
        case Some(currentStock) =>
          val newStock = currentStock.copy(Stock = currentStock.Stock - quantity)
          sendStockUpdate(newStock) 
          updatedProducts += s"${productName}: ${currentStock.Stock} -> ${newStock.Stock}"
          println(s"Updated stock for $productName: ${currentStock.Stock} -> ${newStock.Stock}")
        case None =>
          throw new IllegalStateException(s"Product $productName not found in stock")
      }
    }

    // Step 4: Generate purchase summary for customer receipt
    val subtotal = items.map(_.total).sum
    val finalTotal = subtotal - discountCalculation.totalSavings
    
    val summary = s"Purchase completed successfully!\n\n" +
      s"Items purchased: ${items.size} different products\n" +
      s"Subtotal: £${subtotal}\n" +
      s"Total savings: £${discountCalculation.totalSavings}\n" +
      s"Final total: £${finalTotal}\n\n" +
      s"Stock updates sent to Kafka:\n${updatedProducts.mkString("\n")}"

    println(summary)
    summary
  }

  /**
   * Validates that we have sufficient stock for all items in the purchase.
   * This prevents overselling and provides clear error messages to customers.
   */
  protected def validateStockAvailability(items: List[BasketItem]): List[String] = {
    val errors = mutable.ListBuffer[String]()
    
    items.foreach { basketItem =>
      stockService.getStockByProduct(basketItem.item.name) match {
        case Some(stock) if stock.Stock < basketItem.quantity =>
          // Not enough inventory - tell customer what's available
          errors += s"${basketItem.item.name}: requested ${basketItem.quantity}, only ${stock.Stock} available"
        case None =>
          // Product doesn't exist in our system
          errors += s"${basketItem.item.name}: product not found"
        case _ => 
          // Stock is sufficient - no error
      }
    }
    
    errors.toList
  }

  /**
   * Calculates all applicable discounts for the current basket.
   * Handles both instant discounts (percentage off individual items) and 
   * conditional discounts (buy X get Y% off Z).
   */
  protected def calculateDiscounts(items: List[BasketItem]): DiscountResult = {
    // Create a lookup map for efficient stock data access
    val stockMap = stockService.getAllStock.map(s => s.Product -> s).toMap
    var totalSavings = 0.0
    val appliedDiscounts = mutable.ListBuffer[String]()

    // Process instant discounts first (simpler logic)
    // These are straightforward percentage discounts on individual products
    items.foreach { item =>
      stockMap.get(item.item.name) match {
        case Some(stock) if stock.Promotion.contains("Instant") && stock.Instant_Discount.isDefined =>
          val discountPercent = stock.Instant_Discount.get
          val discountAmount = (item.total * discountPercent) / 100
          totalSavings += discountAmount
          appliedDiscounts += s"${discountPercent}% off ${item.item.name}: -£${discountAmount}"
        case _ => // No instant discount available
      }
    }

    // Process conditional discounts (more complex "buy X get Y off Z" logic)
    items.foreach { item =>
      stockMap.get(item.item.name) match {
        case Some(stock) if stock.Promotion.contains("Conditional") && 
             stock.Conditional_quantity.isDefined && 
             stock.Conditional_Discount.isDefined =>
          
          val requiredQty = stock.Conditional_quantity.get // How many you need to buy
          val targetProduct = stock.Conditional_Discount.get // What product gets discounted
          val discountPercent = stock.Conditional_Product_Discount.getOrElse(0) // Discount percentage
          
          // Check if customer bought enough to qualify for the discount
          if (item.quantity >= requiredQty) {
            // Look for the target product in their basket
            items.find(_.item.name == targetProduct) match {
              case Some(targetItem) =>
                // Calculate how many "sets" they bought and limit discount accordingly
                val qualifyingSets = item.quantity / requiredQty
                val discountableQty = math.min(qualifyingSets, targetItem.quantity)
                val discountAmount = (targetItem.item.price * discountableQty * discountPercent) / 100
                totalSavings += discountAmount
                appliedDiscounts += s"${discountPercent}% off ${targetProduct} (buy ${requiredQty} ${item.item.name}): -£${discountAmount}"
              case None => // Target product not in basket - can't apply discount
            }
          }
        case _ => // No conditional discount available
      }
    }

    DiscountResult(totalSavings, appliedDiscounts.toList)
  }

  /**
   * Sends updated stock information to Kafka for other services to consume.
   * This ensures inventory changes are propagated throughout the system.
   */
  protected def sendStockUpdate(stock: Stock): Unit = {
    try {
      // Convert Stock object to JSON string for Kafka message
      val jsonString = stock.toJson.toString()
      // Create Kafka record with product name as key (enables partitioning by product)
      val record = new ProducerRecord[String, String]("stock", stock.Product, jsonString)
      
      // Send synchronously and wait for confirmation - important for inventory accuracy!
      val future = producer.send(record)
      val recordMetadata = future.get() 
      
      println(s"Stock update sent to Kafka - Topic: ${recordMetadata.topic()}, " +
             s"Partition: ${recordMetadata.partition()}, " +
             s"Offset: ${recordMetadata.offset()}, " +
             s"Product: ${stock.Product}")
    } catch {
      case e: Exception =>
        println(s"Failed to send stock update for ${stock.Product}: ${e.getMessage}")
        throw new RuntimeException(s"Failed to update stock for ${stock.Product}", e)
    }
  }

  def shutdown(): Unit = {
    if (producer != null) {
      println("Closing Kafka producer...")
      producer.close()
    }
  }
}

/**
 * Data class to hold the results of discount calculations.
 * Separates the total savings amount from the human-readable descriptions.
 */
case class DiscountResult(totalSavings: Double, appliedDiscounts: List[String])