
package airstream.checks

import java.nio.file.{Files, Path, Paths}

import scala.jdk.CollectionConverters.*

/** The Airstream checkout a check runs against, its ignored scratch directory, and the commands a check runs in it. */
object Checkout {

  /** The nearest directory at or above the working directory that holds Airstream's `build.sbt` and `project/Versions.scala`,
    * unless `--repository <path>` names another checkout.
    */
  def root(arguments: Seq[String]): Path = {
    val named = arguments.sliding(2).collectFirst { case Seq("--repository", path) => Paths.get(path) }
    named.getOrElse {
      Iterator
        .iterate(Paths.get("").toAbsolutePath)(_.getParent)
        .takeWhile(_ != null)
        .find(directory => Files.isRegularFile(directory.resolve("build.sbt")) && Files.isRegularFile(directory.resolve("project/Versions.scala")))
        .getOrElse(sys.error("Run this check inside an Airstream checkout or pass --repository <path>"))
    }.toAbsolutePath.normalize
  }

  /** A new directory below the checkout's ignored `.tmp/`, removed with its content after `use` returns. */
  def withScratch[A](repository: Path, prefix: String)(use: Path => A): A = {
    val scratchRoot = Files.createDirectories(repository.resolve(".tmp"))
    val directory   = Files.createTempDirectory(scratchRoot, prefix)
    try use(directory)
    finally deleteTree(directory)
  }

  /** The exit code and combined output of a finished command. */
  final case class Result(exitCode: Int, output: String)

  /** Run `command` in `directory` and collect its combined output. `environment` changes apply on top of the inherited
    * environment; a `None` value removes that variable.
    */
  def run(command: Seq[String], directory: Path, environment: Map[String, Option[String]] = Map.empty): Result = {
    val builder = new ProcessBuilder(command*).directory(directory.toFile).redirectErrorStream(true)
    environment.foreach {
      case (name, Some(value)) => builder.environment().put(name, value)
      case (name, None)        => builder.environment().remove(name)
    }
    val process = builder.start()
    val output  = new String(process.getInputStream.readAllBytes(), "UTF-8")
    Result(process.waitFor(), output)
  }

  /** Remove `directory` and everything below it. */
  def deleteTree(directory: Path): Unit =
    if (Files.exists(directory)) {
      val walk = Files.walk(directory)
      try walk.iterator().asScala.toSeq.reverse.foreach(Files.deleteIfExists)
      finally walk.close()
    }
}
