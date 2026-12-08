package airstream.checks

import java.nio.file.{Files, Path}

/** Load Airstream from a consumer build without inheriting its plugins or downloads. */
object ExternalBuild {

  def verify(repository: Path): Unit =
    Checkout.withScratch(repository, "airstream-consumer-") { consumer =>
      val project = Files.createDirectory(consumer.resolve("project"))
      Files.writeString(project.resolve("build.properties"), "sbt.version=1.12.0\n")
      Files.writeString(project.resolve("plugins.sbt"), "addSbtPlugin(\"org.scala-native\" % \"sbt-scala-native\" % \"0.5.13\")\n")
      val quotedRepository = "\"" + repository.toString.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
      Files.writeString(
        consumer.resolve("build.sbt"),
        s"lazy val airstreamNative = ProjectRef(file($quotedRepository), \"airstreamNative\")\n" +
          "lazy val consumer = project.in(file(\".\")).aggregate(airstreamNative)\n" +
          "ThisBuild / scalaVersion := \"3.8.2\"\n"
      )
      val result = Checkout.run(Seq("sbt", "-batch", "projects"), consumer)
      if (result.exitCode != 0) {
        println(result.output)
        fail("External consumer build failed to load")
      }
      if (Files.exists(consumer.resolve(".buildkit"))) fail("Airstream's formatter downloads leaked into the consumer build")
      if (!result.output.contains("airstreamNative")) fail("Consumer did not load the referenced Airstream Native project")
      println("External consumer build loads without Airstream plugins or downloads in the consumer")
    }

  private def fail(message: String): Nothing = {
    System.err.println(message)
    sys.exit(1)
  }

  def main(arguments: Array[String]): Unit = verify(Checkout.root(arguments.toSeq))
}
