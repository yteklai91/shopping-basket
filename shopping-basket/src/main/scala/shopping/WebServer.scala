package shopping

import akka.actor.ActorSystem
import akka.http.scaladsl.Http
import akka.http.scaladsl.model._
import akka.http.scaladsl.server.Directives._
import akka.stream.ActorMaterializer
import spray.json._
import akka.http.scaladsl.marshallers.sprayjson.SprayJsonSupport._
import stockmanager.StockManagerService

import scala.concurrent.ExecutionContext

object WebServer {
  def main(args: Array[String]): Unit = {
    implicit val system: ActorSystem = ActorSystem("shopping-system")
    implicit val materializer: ActorMaterializer = ActorMaterializer()
    implicit val executionContext: ExecutionContext = system.dispatcher

    import JsonProtocol._

    val basket = new ShoppingBasket
    val stockService = new StockService()
    val purchaseService = new PurchaseService(stockService)
    val stockManagerService = new StockManagerService(stockService)

    stockService.initializeConsumer()
    

    Thread.sleep(2000)

    val stockRoute = pathPrefix("stock") {
      concat(
        path("items") {
          get {
            val stocks = stockService.getAllStock
            println(s"Stock endpoint called - returning ${stocks.size} items")
            complete(stocks)
          }
        },
        path("item" / Segment) { productName =>
          get {
            stockService.getStockByProduct(productName) match {
              case Some(stock) => complete(stock)
              case None => complete(StatusCodes.NotFound, s"Product '$productName' not found")
            }
          }
        }
      )
    }

    val basketRoute =
      pathPrefix("basket") {
        concat(
          path("add") {
            post {
              entity(as[JsObject]) { json =>
                val item = json.fields("item").convertTo[Item]
                val quantity = json.fields.get("quantity").map(_.convertTo[Int]).getOrElse(1)

                stockService.getStockByProduct(item.name) match {
                  case Some(stock) if stock.Stock >= quantity =>
                    basket.addItem(item, quantity)
                    complete(StatusCodes.Created, "Item added to basket.")
                  case Some(stock) =>
                    complete(StatusCodes.BadRequest, s"Insufficient stock. Only ${stock.Stock} available.")
                  case None =>
                    complete(StatusCodes.NotFound, s"Product '${item.name}' not found in stock.")
                }
              }
            }
          },
          path("remove" / Segment) { itemName =>
            delete {
              basket.removeItem(itemName)
              complete(StatusCodes.OK, s"Item '$itemName' removed.")
            }
          },
          path("items") {
            get {
              complete(basket.getItems)
            }
          },
          path("total") {
            get {
              val totalPrice = Map("totalPrice" -> basket.getTotalPrice)
              complete(totalPrice.toJson)
            }
          },
          path("clear") {
            post {
              basket.clear()
              complete(StatusCodes.OK, "Basket cleared.")
            }
          },
          path("purchase") {
            post {
              if (basket.isEmpty) {
                complete(StatusCodes.BadRequest, "Cannot complete purchase: basket is empty")
              } else {
                try {
                  val result = purchaseService.completePurchase(basket)
                  basket.clear() // Clear basket after successful purchase
                  complete(StatusCodes.OK, result)
                } catch {
                  case e: Exception =>
                    println(s"Purchase failed: ${e.getMessage}")
                    e.printStackTrace()
                    complete(StatusCodes.BadRequest, s"Purchase failed: ${e.getMessage}")
                }
              }
            }
          }
        )
      }

    // Stock Manager Routes
    val stockManagerRoute = pathPrefix("StockManager") {
      concat(
        // Serve StockManager UI
        pathEndOrSingleSlash {
          get {
            getFromResource("stockmanager/index.html")
          }
        },
        // API endpoints for StockManager
        path("stock") {
          concat(
            get {
              val stocks = stockManagerService.getAllStock
              println(s"StockManager: Retrieved ${stocks.size} stock items")
              complete(stocks)
            },
            post {
              entity(as[Stock]) { stock =>
                stockManagerService.createOrUpdateStock(stock) match {
                  case Right(message) =>
                    println(s"StockManager: Stock updated successfully - $message")
                    complete(StatusCodes.OK, message)
                  case Left(error) =>
                    println(s"StockManager: Stock update failed - $error")
                    complete(StatusCodes.BadRequest, error)
                }
              }
            }
          )
        },
        path("stock" / Segment) { productName =>
          get {
            stockManagerService.getStockByProduct(productName) match {
              case Some(stock) => complete(stock)
              case None => complete(StatusCodes.NotFound, s"Product '$productName' not found")
            }
          }
        },
        path("products") {
          get {
            val products = stockManagerService.getAvailableProducts
            complete(products)
          }
        }
      )
    }

    // Debug endpoint to check stock cache
    val debugRoute = pathPrefix("debug") {
      concat(
        path("stock") {
          get {
            val stocks = stockService.getAllStock
            complete(s"Stock cache contains ${stocks.size} items: ${stocks.map(_.Product).mkString(", ")}")
          }
        },
        path("stock-full") {
          get {
            complete(stockService.getAllStock)
          }
        }
      )
    }

    val staticRoute =
      (pathEndOrSingleSlash & get) {
        getFromResource("web/index.html")
      } ~ getFromResourceDirectory("web")

    val healthRoute = path("health") {
      get {
        complete(StatusCodes.OK, "OK")
      }
    }

    val routes = staticRoute ~ basketRoute ~ stockRoute ~ stockManagerRoute ~ debugRoute ~ healthRoute

    val bindingFuture = Http().newServerAt("0.0.0.0", 8080).bind(routes)

    println("Server online at http://localhost:8080/")
    println("Shopping Basket: http://localhost:8080/")
    println("Stock Manager: http://localhost:8080/StockManager/")
    println("Debug endpoints:")
    println("  - http://localhost:8080/debug/stock (summary)")
    println("  - http://localhost:8080/debug/stock-full (full data)")

    sys.addShutdownHook {
      stockService.shutdown()
      purchaseService.shutdown()
      stockManagerService.shutdown()
      bindingFuture
        .flatMap(_.unbind())
        .onComplete(_ => system.terminate())
    }
  }
}