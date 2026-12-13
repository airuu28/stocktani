enablePlugins(ScalaJSPlugin)

name := "StockTani"
version := "0.1.0"
scalaVersion := "3.3.4"

scalaJSUseMainModuleInitializer := true

libraryDependencies ++= Seq(
  "org.scala-js" %%% "scalajs-dom" % "2.8.0",
  "com.raquo"    %%% "laminar"     % "17.0.0"
)

// Otomatis copy main.js ke js/ setelah build
Compile / fastLinkJS := {
  val result = (Compile / fastLinkJS).value
  val src  = (Compile / fastLinkJS / scalaJSLinkerOutputDirectory).value / "main.js"
  val dest = baseDirectory.value / "js" / "main.js"
  IO.copyFile(src, dest)
  result
}
