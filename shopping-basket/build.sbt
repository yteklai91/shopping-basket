name := "shopping-basket"

version := "1.0.0"

scalaVersion := "2.13.12"

libraryDependencies ++= Seq(
  "com.typesafe.akka" %% "akka-actor" % "2.6.20",
  "com.typesafe.akka" %% "akka-stream" % "2.6.20",
  "com.typesafe.akka" %% "akka-http" % "10.2.10",
  "com.typesafe.akka" %% "akka-http-spray-json" % "10.2.10",
  "org.scalatest" %% "scalatest" % "3.2.17" % Test,
  "org.scalatestplus" %% "mockito-4-11" % "3.2.17.0" % Test,
  "org.mockito" % "mockito-core" % "5.6.0" % Test,
  "org.mockito" % "mockito-scala_2.13" % "1.17.29" % Test,
  // Kafka dependencies
  "org.apache.kafka" % "kafka-clients" % "3.4.0",
  "io.confluent" % "kafka-avro-serializer" % "7.3.0",
  "org.apache.avro" % "avro" % "1.11.0"
)

enablePlugins(AssemblyPlugin)

assembly / mainClass := Some("shopping.WebServer")

assembly / assemblyJarName := "shopping-basket.jar"

assembly / test := {}

assembly / assemblyMergeStrategy := {
  case "reference.conf" => MergeStrategy.concat
  case PathList("META-INF", _ @ _*) => MergeStrategy.discard
  case _ => MergeStrategy.first
}

resolvers += "Confluent" at "https://packages.confluent.io/maven/"


// Test configuration
Test / parallelExecution := false
Test / testOptions += Tests.Argument("-oD") // Show test durations