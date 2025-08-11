package shopping

import spray.json._

object JsonProtocol extends DefaultJsonProtocol {
  implicit val itemFormat: RootJsonFormat[Item] = jsonFormat2(Item)
  implicit val basketItemFormat: RootJsonFormat[BasketItem] = jsonFormat3(BasketItem)
  implicit val stockFormat: RootJsonFormat[Stock] = jsonFormat9(Stock)
}