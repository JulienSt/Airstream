addSbtPlugin("org.scala-js" % "sbt-scalajs" % "1.23.0")

// Added for the Scala Native cross-build. CrossType.Pure keeps the existing src/ exactly where it is and puts the
// platform-specific sources in .js/ and .native/, so the source tree itself is untouched by the port.
addSbtPlugin("org.scala-native" % "sbt-scala-native" % "0.5.13")
addSbtPlugin("org.portable-scala" % "sbt-scalajs-crossproject" % "1.4.0")
addSbtPlugin("org.portable-scala" % "sbt-scala-native-crossproject" % "1.4.0")

addSbtPlugin("com.github.sbt" % "sbt-ci-release" % "1.12.1")

addSbtPlugin("com.github.sbt" % "sbt-git" % "3.0.0")

addSbtPlugin("org.scalameta" % "sbt-scalafmt" % "2.6.2")

addSbtPlugin("com.typesafe" % "sbt-mima-plugin" % "1.2.1")

addSbtPlugin("com.raquo" % "sbt-buildkit" % "0.2.0")

addSbtPlugin("com.raquo" % "sbt-buildkit-scalajs" % "0.2.0")

addSbtPlugin("com.raquo" % "sbt-buildkit-dynver" % "0.2.0")

libraryDependencies += "org.scala-js" %% "scalajs-env-jsdom-nodejs" % "1.1.1"
