package shopping

import org.apache.kafka.clients.consumer.{ConsumerConfig, KafkaConsumer}
import org.apache.kafka.common.serialization.StringDeserializer
import scala.collection.JavaConverters._
import java.util.Properties
import scala.collection.mutable
import spray.json._

/**
 * Service responsible for managing product stock information.
 * This service consumes stock updates from a Kafka topic and maintains
 * an in-memory cache for fast lookups during shopping operations.
 */
class StockService {
  // In-memory cache to store stock data for quick access
  private val stockCache = mutable.Map[String, Stock]()
  
  // Kafka consumer instance - will be initialized when we call initializeConsumer()
  private var consumer: KafkaConsumer[String, String] = _
  
  // Import JSON formatting rules so we can convert JSON strings to Stock objects
  import JsonProtocol._

  /**
   * Sets up the Kafka consumer and starts listening for stock updates.
   * This method creates a background thread that continuously polls for new messages.
   */
  def initializeConsumer(): Unit = {
    val props = new Properties()

    val kafkaBootstrapServers = sys.env.getOrElse("KAFKA_BOOTSTRAP_SERVERS", "kafka:29092")
    
    props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaBootstrapServers)
    props.put(ConsumerConfig.GROUP_ID_CONFIG, "shopping-basket-consumer") // Consumer group for load balancing
    props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, classOf[StringDeserializer]) // How to deserialize keys
    props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, classOf[StringDeserializer]) // How to deserialize values
    props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest") // Start from beginning if no offset stored
    props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "true") // Automatically commit offsets
    props.put(ConsumerConfig.AUTO_COMMIT_INTERVAL_MS_CONFIG, "1000") // Commit every 1 second

    consumer = new KafkaConsumer[String, String](props)
    
    consumer.subscribe(List("stock").asJava)
    
    println(s"Kafka consumer initialized, connecting to: $kafkaBootstrapServers, subscribed to 'stock' topic (JSON mode)")

    // Start a background thread to continuously poll for new messages
    // We use a separate thread so this doesn't block the main application
    new Thread(() => {
      try {
        // Infinite loop to keep consuming messages
        while (true) {
          // Poll for new records every 1 second (1000 milliseconds)
          val records = consumer.poll(java.time.Duration.ofMillis(1000))
          
          if (records.count() > 0) {
            println(s"Polled ${records.count()} records from 'stock' topic")
          }
          
          // Process each record we received
          records.asScala.foreach { record =>
            println(s"Received record key: ${record.key()}, value: ${record.value()}")
            try {
              // Convert the JSON string to a Stock object
              val jsonString = record.value()
              val stock = convertJsonToStock(jsonString)
              println(s"Converted to stock: ${stock.Product} - Stock: ${stock.Stock}, Price: ${stock.Price}")
              
              // Update our cache with the new stock information
              // The key is the product name, value is the Stock object
              stockCache.put(stock.Product, stock)
              println(s"Added to cache. Cache now contains ${stockCache.size} products: ${stockCache.keys.mkString(", ")}")
              
            } catch {
              case e: Exception =>
                // If we can't parse a message, log the error but don't crash the whole consumer
                println(s"Error converting JSON record: ${e.getMessage}")
                println(s"Raw JSON: ${record.value()}")
                e.printStackTrace()
            }
          }
        }
      } catch {
        case _: InterruptedException =>
          println("Consumer thread interrupted")
        case e: Exception =>
          println(s"Error consuming from Kafka: ${e.getMessage}")
          e.printStackTrace()
      }
    }).start() 
  }

  /**
   * Helper method to convert a JSON string into a Stock object.
   */
  private def convertJsonToStock(jsonString: String): Stock = {
    try {
      val json = jsonString.parseJson
      json.convertTo[Stock]
    } catch {
      case e: Exception =>
        println(s"Failed to parse JSON: $jsonString")
        throw e 
    }
  }

  /**
   * Returns all stock items currently in our cache.
   * This is called by the REST API to show all available products.
   */
  def getAllStock: List[Stock] = {
    val stocks = stockCache.values.toList
    println(s"getAllStock called - returning ${stocks.size} items")
    stocks
  }

  def getStockByProduct(product: String): Option[Stock] = stockCache.get(product)

  def shutdown(): Unit = {
    if (consumer != null) {
      consumer.close()
    }
  }
}