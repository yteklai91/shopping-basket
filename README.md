# Event-Driven Shopping Basket: A Modern Take on E-Commerce Architecture 🛒

## Introduction

The Adthena task was to implement a command-line shopping basket that would take items as parameters and calculate totals with discounts. All stock and promotional information would be pre-configured beforehand. While I typically follow instructions precisely, I wanted to present a more creative solution, with the power of vibe coding, to showcase my thinking about this system. I considered how a real shopping basket would need to be responsive to dynamic promotional offers, changing stock levels, and updated product information. This led me to explore how such requirements could be addressed through an event-driven architecture


## Why Event-Driven Architecture? 

### Real-World Scalability
In the wild world of e-commerce, things change faster than a flash sale on Black Friday. Stock levels fluctuate, promotions come and go, and prices shift based on demand. A traditional approach would require constant database polling or manual updates  but with event-driven architecture, changes propagate instantly across all services.

### Loose Coupling, Tight Cohesion
Each service in our architecture is a specialist:
- **Shopping Basket Service**: Handles customer interactions and purchase logic
- **Stock Service**: Manages inventory levels and product information  
- **Stock Manager Service**: Provides administrative control over inventory
- **Kafka Streams**: Acts as the nervous system, carrying messages between services

### Fault Tolerance & Resilience
If one service goes down, the others keep humming along. Kafka ensures message durability.




### Data Flow Journey

1. **Stock Updates**: Admin updates inventory through Stock Manager UI → Stock Manager Service publishes to Kafka
2. **Real-time Sync**: Stock Service consumes events and updates local cache
3. **Shopping Experience**: Customer adds items → Shopping Basket validates against current stock
4. **Purchase Flow**: Purchase triggers stock deduction → Updates published to Kafka → All services stay synchronized

## Quick Start Guide 🚀

### Prerequisites
- Docker & Docker Compose


### Launch the Universe
```bash
# Clone and navigate to the project directory
docker-compose up --build

```

That's it! Docker Compose orchestrates the entire ecosystem for you.

### Access Points

#### 🛍️ **Shopping Basket Interface**
**URL**: `http://localhost:8080/`
- Interactive web interface for customers
- Add/remove items from basket  
- View totals with automatic discount calculations
- Complete purchases with real-time stock validation

#### 🎛️ **Stock Manager Dashboard**
**URL**: `http://localhost:8080/StockManager/`
- Administrative interface for inventory management
- Create/update products and stock levels
- Configure promotional offers (Instant & Conditional discounts)
- Real-time inventory monitoring

#### 🔍 **Kafka UI Dashboard**
**URL**: `http://localhost:8090/`
- Monitor message flows in real-time
- Inspect topic contents and consumer groups
- Debug event streams and message processing

### API Playground

#### Shopping Basket Operations
```bash
# View current stock
curl http://localhost:8080/stock/items

# Add item to basket
curl -X POST http://localhost:8080/basket/add \
  -H "Content-Type: application/json" \
  -d '{"item": {"name": "Apple", "price": 0.60}, "quantity": 5}'

# View basket contents
curl http://localhost:8080/basket/items

# Complete purchase
curl -X POST http://localhost:8080/basket/purchase
```

#### Stock Management Operations
```bash
# Create/update stock item
curl -X POST http://localhost:8080/StockManager/stock \
  -H "Content-Type: application/json" \
  -d '{
    "Product": "Premium Coffee",
    "Stock": 100,
    "Price": 4.99,
    "Promotion": "Instant",
    "Instant_Discount": 15
  }'

# Get all available products
curl http://localhost:8080/StockManager/products
```


