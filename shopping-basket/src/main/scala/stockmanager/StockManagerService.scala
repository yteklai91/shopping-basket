package stockmanager

import org.apache.kafka.clients.producer.{KafkaProducer, ProducerConfig, ProducerRecord}
import org.apache.kafka.common.serialization.StringSerializer
import spray.json._
import shopping.{Stock, StockService}
import shopping.JsonProtocol._
import java.util.Properties

/**
 * Service for managing stock data - the "admin" side of our inventory system.
 * While StockService consumes stock updates, this service produces them.
 * Used by store managers/admins to add new products, update prices, set promotions, etc.
 */
class StockManagerService(stockService: StockService) {

  private var producer: KafkaProducer[String, String] = _
  
  initializeProducer()

  private def initializeProducer(): Unit = {
    val props = new Properties()
    

    val kafkaBootstrapServers = sys.env.getOrElse("KAFKA_BOOTSTRAP_SERVERS", "kafka:29092")
    props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaBootstrapServers)
    props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, classOf[StringSerializer])
    props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, classOf[StringSerializer])
    
    props.put(ProducerConfig.ACKS_CONFIG, "all") 
    props.put(ProducerConfig.RETRIES_CONFIG, "3") 
    props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, "true") 

    producer = new KafkaProducer[String, String](props)
    println(s"StockManager Kafka producer initialized, connecting to: $kafkaBootstrapServers")
  }

  /**
   * Retrieves all stock data from the cache maintained by StockService.
   * This is just a passthrough - we delegate to StockService since it maintains
   * the authoritative in-memory cache of all stock data.
   */
  def getAllStock: List[Stock] = {
    stockService.getAllStock
  }

  def getStockByProduct(productName: String): Option[Stock] = {
    stockService.getStockByProduct(productName)
  }

  /**
   * Creates a new product or updates existing product information.
   * This is the main "write" operation for stock management.
   * Validates the data and publishes to Kafka for other services to consume.
   */
  def createOrUpdateStock(stock: Stock): Either[String, String] = {
    try {
      // Step 1: Validate the stock data before publishing
      // This prevents bad data from getting into our system
      val validationErrors = validateStock(stock)
      if (validationErrors.nonEmpty) {
        return Left(s"Validation errors: ${validationErrors.mkString(", ")}")
      }


      val jsonString = stock.toJson.toString()
      // Use product name as the key for consistent partitioning
      // This ensures all updates for the same product go to the same partition
      val record = new ProducerRecord[String, String]("stock", stock.Product, jsonString)
      

      val future = producer.send(record)
      val recordMetadata = future.get() 
      
      val message = s"Stock data sent to Kafka - Product: ${stock.Product}, " +
                   s"Topic: ${recordMetadata.topic()}, " +
                   s"Partition: ${recordMetadata.partition()}, " +
                   s"Offset: ${recordMetadata.offset()}"
      
      println(message)
      Right(message) 
    } catch {
      case e: Exception =>

        val errorMsg = s"Failed to send stock data for ${stock.Product}: ${e.getMessage}"
        println(errorMsg)
        Left(errorMsg) 
    }
  }


  /**
   * Validates stock data according to business rules.
   * This prevents invalid data from entering our system and causing issues downstream.
   * Using comprehensive validation ensures data quality across all services.

   */
  private def validateStock(stock: Stock): List[String] = {
    var errors = List[String]()

    // Basic required field validation
    if (stock.Product == null || stock.Product.trim.isEmpty) {
      errors = errors :+ "Product name is required"
    }

    // Business logic validation
    if (stock.Stock < 0) {
      errors = errors :+ "Stock quantity cannot be negative"
    }

    if (stock.Price <= 0) {
      errors = errors :+ "Price must be greater than 0"
    }

    // Promotion-specific validation
    // This gets complex because different promotion types have different required fields
    stock.Promotion match {
      case Some("Instant") =>
        // Instant promotions require a valid discount percentage
        if (stock.Instant_Discount.isEmpty || stock.Instant_Discount.get <= 0 || stock.Instant_Discount.get > 100) {
          errors = errors :+ "Instant discount must be between 1 and 100 percent"
        }
        // Instant promotions shouldn't have conditional fields set
        if (stock.Conditional_quantity.isDefined || stock.Conditional_Discount_type.isDefined || 
            stock.Conditional_Discount.isDefined || stock.Conditional_Product_Discount.isDefined) {
          errors = errors :+ "Instant promotion cannot have conditional discount fields"
        }

      case Some("Conditional") =>
        // Conditional promotions have more complex requirements
        if (stock.Conditional_quantity.isEmpty || stock.Conditional_quantity.get <= 0) {
          errors = errors :+ "Conditional quantity must be greater than 0"
        }
        if (stock.Conditional_Discount.isEmpty || stock.Conditional_Discount.get.trim.isEmpty) {
          errors = errors :+ "Conditional discount target product is required"
        }
        if (stock.Conditional_Product_Discount.isEmpty || stock.Conditional_Product_Discount.get <= 0 || 
            stock.Conditional_Product_Discount.get > 100) {
          errors = errors :+ "Conditional product discount must be between 1 and 100 percent"
        }
        // Conditional promotions shouldn't have instant discount set
        if (stock.Instant_Discount.isDefined) {
          errors = errors :+ "Conditional promotion cannot have instant discount"
        }

      case Some(other) =>
        // Unknown promotion type
        errors = errors :+ s"Invalid promotion type: $other. Must be 'Instant' or 'Conditional'"

      case None =>
        // No promotion is fine, but discount fields should be empty
        // This prevents confusion and ensures data consistency
        if (stock.Instant_Discount.isDefined || stock.Conditional_quantity.isDefined || 
            stock.Conditional_Discount_type.isDefined || stock.Conditional_Discount.isDefined || 
            stock.Conditional_Product_Discount.isDefined) {
          errors = errors :+ "Products without promotion cannot have discount fields"
        }
    }

    errors
  }

  def getAvailableProducts: List[String] = {
    stockService.getAllStock.map(_.Product).sorted
  }

  def shutdown(): Unit = {
    if (producer != null) {
      println("Closing StockManager Kafka producer...")
      producer.close()
    }
  }
}