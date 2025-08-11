#!/bin/bash

set -e

echo "Starting Shopping Basket Application..."


if [ ! -f "shopping-basket.jar" ]; then
    echo "Error: shopping-basket.jar not found!"
    exit 1
fi

echo "Found application JAR file"


echo "Starting web server on port 8080..."
echo "Go to the shopping basket - http://localhost:8080/"
echo "Or manage the Stock and Promotions - http://localhost:8080/"

java -Xmx256m -Xms128m -jar shopping-basket.jar

echo "Application stopped."