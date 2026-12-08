
package airstream.checks

import java.nio.file.{Files, Path}

import airstream.checks.PlatformBoundaries.PlatformBoundaryError

class PlatformBoundariesSpec extends munit.FunSuite {

  private val directory = FunFixture[Path](
    setup = _ => Files.createTempDirectory(Files.createDirectories(Checkout.root(Seq.empty).resolve(".tmp")), "platform-boundaries-"),
    teardown = Checkout.deleteTree
  )

  private def write(root: Path, relative: String, content: String): Path = {
    val source = root.resolve(relative)
    Files.createDirectories(source.getParent)
    Files.writeString(source, content)
  }

  test("rejects a Scala.js linking query in shared production code") {
    assert(PlatformBoundaries.scanSource("val native = scala.scalajs.LinkingInfo.developmentMode").contains("scala.scalajs"))
  }

  test("rejects a runtime property query even when hidden in a branch") {
    assert(
      PlatformBoundaries.scanSource("if (System.getProperty(\"java.vm.name\") == \"Scala Native\") native()").contains("System.getProperty")
    )
  }

  directory.test("ignores platform implementation source sets") { root =>
    write(root, ".native/src/main/scala/example/Platform.scala", "val target = scala.scalanative.meta.LinktimeInfo.isWindows\n")
    assertEquals(PlatformBoundaries.findViolations(root), Seq.empty)
  }

  directory.test("rejects the same platform decision in the shared source set") { root =>
    val source = write(root, "src/main/scala/example/Platform.scala", "val target = scala.scalanative.meta.LinktimeInfo.isWindows\n")
    assertEquals(PlatformBoundaries.findViolations(root).head.path, source)
  }

  directory.test("clean shared sources pass the gate") { root =>
    write(root, "src/main/scala/example/Core.scala", "val result = platform.JsArray(1, 2, 3)\n")
    write(root, "CONTRIBUTING.md", PlatformBoundaries.RequiredMergeAgreement)
    assertEquals(PlatformBoundaries.checkRepository(root), Seq.empty)
  }

  directory.test("each violation names its file and forbidden probe") { root =>
    val source = write(root, "src/main/scala/example/Core.scala", "val target = isScalaJS\n")
    write(root, "CONTRIBUTING.md", PlatformBoundaries.RequiredMergeAgreement)
    val violation = PlatformBoundaries.checkRepository(root).head
    assertEquals((violation.path, violation.probe), (source, "isScalaJS"))
  }

  test("accepts the recorded source-set rule") {
    PlatformBoundaries.assertMergeAgreement("before\n" + PlatformBoundaries.RequiredMergeAgreement + "\nafter")
  }

  test("rejects contributing rules that do not bind shared sources") {
    val error = intercept[PlatformBoundaryError](PlatformBoundaries.assertMergeAgreement("Platform support is implemented somehow."))
    assert(error.getMessage.contains("merge agreement"))
  }
}
