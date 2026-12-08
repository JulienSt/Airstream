package airstream.checks

import java.io.ByteArrayOutputStream
import java.nio.file.{Files, Path}
import java.util.zip.{Deflater, GZIPOutputStream}

/** Compare the Scala.js port with the unmodified Airstream baseline: run the Scala.js tests, then link one minimal consumer
  * against both and require the optimized JavaScript, raw and gzipped, to stay within one percent of the baseline's size.
  */
object JsRegression {

  val BaselineCommit: String = "c988545d81ed4c42998f5ad41e7b03cb513a46dc"
  val SizeTolerance: Double  = 0.01

  final class RegressionError(message: String) extends RuntimeException(message)

  def assertSizeWithinTolerance(baseline: Long, current: Long, label: String, tolerance: Double = SizeTolerance): Unit = {
    val maximum = baseline * (1 + tolerance)
    if (current > maximum) {
      val change = (current - baseline).toDouble / baseline * 100
      throw new RegressionError(
        f"$label JavaScript grew from $baseline to $current bytes ($change%.3f%%, limit ${tolerance * 100}%.1f%%)"
      )
    }
  }

  private val Consumer: String =
    """import com.raquo.airstream.eventbus.EventBus
      |import com.raquo.airstream.ownership.ManualOwner
      |import com.raquo.airstream.state.Var
      |
      |object JsRegressionMain {
      |  def main(args: Array[String]): Unit = {
      |    val owner = new ManualOwner
      |    val total = Var(0)
      |    val input = new EventBus[Int]
      |    input.events.foreach(value => total.update(_ + value))(owner)
      |    input.emit(1)
      |    println(total.now())
      |    owner.killSubscriptions()
      |  }
      |}
      |""".stripMargin

  private def run(command: Seq[String], directory: Path, environment: Map[String, Option[String]] = Map.empty): Unit = {
    println(s"[${directory.getFileName}] ${command.mkString(" ")}")
    val result = Checkout.run(command, directory, environment)
    if (result.exitCode != 0) {
      println(result.output)
      throw new RegressionError(s"Command failed with exit code ${result.exitCode}: ${command.mkString(" ")}")
    }
  }

  private def linkConsumer(projectRoot: Path, source: Path, current: Boolean): Array[Byte] = {
    val quotedSource = source.toString.replace("\\", "\\\\").replace("\"", "\\\"")
    val (sourceSetting, mainSetting, task, output) =
      if (current)
        (
          "set LocalProject(\"airstreamJS\") / Compile / sources := " +
            s"(LocalProject(\"airstreamJS\") / Compile / sources).value :+ file(\"$quotedSource\")",
          "set LocalProject(\"airstreamJS\") / Compile / mainClass := Some(\"JsRegressionMain\")",
          "airstreamJS/Compile/fullLinkJS",
          projectRoot.resolve(".js/target/scala-2.13/airstream-opt/main.js")
        )
      else
        (
          s"set Compile / sources := (Compile / sources).value :+ file(\"$quotedSource\")",
          "set Compile / mainClass := Some(\"JsRegressionMain\")",
          "Compile/fullLinkJS",
          projectRoot.resolve("target/scala-2.13/airstream-opt/main.js")
        )
    // The unmodified upstream build changes its settings on CI; the baseline links as a local build would.
    run(Seq("sbt", "-batch", "++2.13.18", sourceSetting, mainSetting, task), projectRoot, if (current) Map.empty else Map("CI" -> None))
    if (!Files.isRegularFile(output)) throw new RegressionError(s"Scala.js linker did not produce $output")
    Files.readAllBytes(output)
  }

  private def gzip(bytes: Array[Byte]): Array[Byte] = {
    val buffer = new ByteArrayOutputStream
    // Python's gzip.compress, which the size baselines were taken with, compresses at the highest level.
    val stream = new GZIPOutputStream(buffer) { `def`.setLevel(Deflater.BEST_COMPRESSION) }
    try stream.write(bytes)
    finally stream.close()
    buffer.toByteArray
  }

  def verify(repository: Path, baselineCommit: String): Unit =
    Checkout.withScratch(repository, "airstream-js-regression-") { scratch =>
      val baselineRoot = scratch.resolve("baseline")
      val consumer     = Files.writeString(scratch.resolve("JsRegressionMain.scala"), Consumer)
      run(Seq("git", "clone", "--shared", "--no-checkout", repository.toString, baselineRoot.toString), repository)
      run(Seq("git", "checkout", "--detach", baselineCommit), baselineRoot)
      run(Seq("sbt", "-batch", "+airstreamJS/test"), repository)
      val baselineJs   = linkConsumer(baselineRoot, consumer, current = false)
      val currentJs    = linkConsumer(repository, consumer, current = true)
      val baselineGzip = gzip(baselineJs)
      val currentGzip  = gzip(currentJs)
      assertSizeWithinTolerance(baselineJs.length.toLong, currentJs.length.toLong, "raw")
      assertSizeWithinTolerance(baselineGzip.length.toLong, currentGzip.length.toLong, "gzip")
      println(
        "Optimized minimal consumer: " +
          s"raw ${baselineJs.length} -> ${currentJs.length} bytes; " +
          s"gzip ${baselineGzip.length} -> ${currentGzip.length} bytes"
      )
    }

  def main(arguments: Array[String]): Unit = {
    val baseline = arguments.toSeq.sliding(2).collectFirst { case Seq("--baseline", commit) => commit }.getOrElse(BaselineCommit)
    try verify(Checkout.root(arguments.toSeq), baseline)
    catch {
      case error: RegressionError =>
        System.err.println(error.getMessage)
        sys.exit(1)
    }
  }
}
