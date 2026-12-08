
package airstream.checks

import java.nio.file.{Files, Path}

import scala.jdk.CollectionConverters.*

/** Keep runtime platform probes out of Airstream's shared production sources. */
object PlatformBoundaries {

  val RequiredMergeAgreement: String =
    "Platform differences live in the build, not in the code. Shared sources must read as if only one platform existed."

  val RequiredAgreementPhrases: Seq[String] = Seq(
    "Platform differences live in the build, not in the code",
    "Shared sources must read as if only one platform existed"
  )

  val ForbiddenProbes: Seq[String] = Seq(
    "scala.scalajs",
    "org.scalajs",
    "scala.scalanative",
    "System.getProperty",
    "isScalaJS",
    "isScalaJs",
    "isNative",
    "LinkingInfo",
    "LinktimeInfo"
  )

  final class PlatformBoundaryError(message: String) extends RuntimeException(message)

  /** One forbidden probe in one shared source file. */
  final case class Violation(path: Path, probe: String)

  def codeWithoutComments(source: String): String =
    source.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\n]*", "")

  def scanSource(source: String): Seq[String] = {
    val code = codeWithoutComments(source)
    ForbiddenProbes.filter(code.contains)
  }

  def findViolations(repository: Path): Seq[Violation] = {
    val sharedRoot = repository.resolve("src/main/scala")
    if (!Files.exists(sharedRoot)) Seq.empty
    else {
      val walk = Files.walk(sharedRoot)
      val sources =
        try walk.iterator().asScala.filter(path => Files.isRegularFile(path) && path.toString.endsWith(".scala")).toVector
        finally walk.close()
      sources.sortBy(_.toString).flatMap(path => scanSource(Files.readString(path)).map(Violation(path, _)))
    }
  }

  def assertMergeAgreement(contributing: String): Unit = {
    val normalized = contributing.split("\\s+").filter(_.nonEmpty).mkString(" ")
    if (RequiredAgreementPhrases.exists(phrase => !normalized.contains(phrase)))
      throw new PlatformBoundaryError("merge agreement does not require platform selection through source sets")
  }

  def checkRepository(repository: Path): Seq[Violation] = {
    assertMergeAgreement(Files.readString(repository.resolve("CONTRIBUTING.md")))
    findViolations(repository)
  }

  def main(arguments: Array[String]): Unit = {
    val violations =
      try checkRepository(Checkout.root(arguments.toSeq))
      catch {
        case error: PlatformBoundaryError =>
          System.err.println(s"Platform boundary check failed: ${error.getMessage}")
          sys.exit(1)
      }
    if (violations.nonEmpty) {
      val details = violations.map(violation => s"  ${violation.path}: forbidden probe ${violation.probe}").mkString("\n")
      System.err.println(
        "Platform boundary check failed: shared production code must select platform behavior by source file:\n" + details
      )
      sys.exit(1)
    }
    println("Platform boundary check passed: shared production sources contain no runtime platform probes.")
  }
}
