#!/bin/bash

set -e

KAFKA_BOOTSTRAP_SERVERS=${KAFKA_BOOTSTRAP_SERVERS:-kafka:29092}

echo "Waiting for Kafka to be ready..."
# Wait for Kafka to be ready with longer timeout
timeout=300  # 5 minutes
while [ $timeout -gt 0 ]; do
  if kafka-topics --bootstrap-server $KAFKA_BOOTSTRAP_SERVERS --list >/dev/null 2>&1; then
    echo "Kafka is ready!"
    break
  fi
  echo "Still waiting for Kafka... ($timeout seconds left)"
  sleep 5
  timeout=$((timeout - 5))
done

if [ $timeout -le 0 ]; then
  echo "Timeout waiting for Kafka to be ready"
  exit 1
fi

echo "Creating topics..."

# Create the stock topic
kafka-topics --bootstrap-server $KAFKA_BOOTSTRAP_SERVERS --create --if-not-exists \
  --topic stock \
  --partitions 3 \
  --replication-factor 1

echo "Topics created successfully!"
echo "Available topics:"
kafka-topics --bootstrap-server $KAFKA_BOOTSTRAP_SERVERS --list

echo "Pre-populating stock topic with JSON data..."

# Create JSON producer input
cat > /tmp/json_producer_input.txt << 'EOF'
Apple:{"Product":"Apple","Stock":100,"Price":1.0,"Promotion":"Instant","Instant_Discount":10,"Conditional_quantity":null,"Conditional_Discount_type":null,"Conditional_Discount":null,"Conditional_Product_Discount":null}
Soup:{"Product":"Soup","Stock":100,"Price":0.65,"Promotion":"Conditional","Instant_Discount":null,"Conditional_quantity":2,"Conditional_Discount_type":"Product","Conditional_Discount":"Bread","Conditional_Product_Discount":50}
Bread:{"Product":"Bread","Stock":100,"Price":0.8,"Promotion":null,"Instant_Discount":null,"Conditional_quantity":null,"Conditional_Discount_type":null,"Conditional_Discount":null,"Conditional_Product_Discount":null}
Milk:{"Product":"Milk","Stock":50,"Price":1.30,"Promotion":null,"Instant_Discount":null,"Conditional_quantity":null,"Conditional_Discount_type":null,"Conditional_Discount":null,"Conditional_Product_Discount":null}
Butter:{"Product":"Butter","Stock":25,"Price":1.20,"Promotion":"Instant","Instant_Discount":20,"Conditional_quantity":null,"Conditional_Discount_type":null,"Conditional_Discount":null,"Conditional_Product_Discount":null}
EOF

echo "JSON producer input prepared. Contents:"
cat /tmp/json_producer_input.txt

# Produce the JSON data to Kafka
echo "Producing JSON data to Kafka topic 'stock'..."
kafka-console-producer \
    --bootstrap-server $KAFKA_BOOTSTRAP_SERVERS \
    --topic stock \
    --property parse.key=true \
    --property key.separator=: < /tmp/json_producer_input.txt

echo "JSON sample data populated successfully!"

# Verify the data
echo "Verifying JSON data in stock topic:"
timeout 10s kafka-console-consumer \
    --bootstrap-server $KAFKA_BOOTSTRAP_SERVERS \
    --topic stock \
    --from-beginning \
    --property print.key=true \
    --property key.separator=: \
    --max-messages 5 || true

echo "Kafka JSON initialization completed successfully!"