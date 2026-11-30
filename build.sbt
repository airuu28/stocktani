enablePlugins(ScalaJSPlugin)
name := "StockTani"
version := "0.1.0"
scalaVersion := "3.3.4"
scalaJSUseMainModuleInitializer := true
libraryDependencies ++= Seq(
  "org.scala-js" %%% "scalajs-dom" % "2.8.0"
)
