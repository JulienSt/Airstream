package airstream.checks

import airstream.checks.JsRegression.RegressionError

class JsRegressionSpec extends munit.FunSuite {

  test("accepts the one percent boundary") {
    JsRegression.assertSizeWithinTolerance(10000, 10100, "raw", tolerance = 0.01)
  }

  test("rejects a payload beyond the boundary") {
    val error = intercept[RegressionError](JsRegression.assertSizeWithinTolerance(10000, 10101, "gzip", tolerance = 0.01))
    assert(error.getMessage.contains("gzip"))
  }
}
