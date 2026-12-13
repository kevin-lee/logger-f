import sbt.*
import org.portablescala.sbtplatformdeps.PlatformDepsPlugin.autoImport.*
import just.semver.SemVer
import kevinlee.sbt.SbtCommon.crossVersionProps
import sbtcrossproject.CrossProject

import wartremover.WartRemover.autoImport.{Wart, Warts}

object ProjectInfo {

  final case class ProjectName(projectName: String) extends AnyVal

  def commonWarts(scalaBinaryVersion: String): Seq[wartremover.Wart] = scalaBinaryVersion match {
    case "2.10" =>
      Seq.empty
    case _ =>
      Warts.allBut(Wart.DefaultArguments, Wart.Overloading, Wart.Any, Wart.Nothing, Wart.NonUnitStatements, Wart.ImplicitParameter)
  }

  object props {

    final val GitHubUsername = "Kevin-Lee"
    final val RepoName       = "logger-f"

    val Scala3Versions = List("3.3.6")
    val Scala2Versions = List("2.13.18", "2.12.20")

    //    final val ProjectScalaVersion = Scala3Versions.head
    final val ProjectScalaVersion = Scala2Versions.head

    lazy val licenses = List("MIT" -> url("http://opensource.org/licenses/MIT"))

    val removeDottyIncompatible: ModuleID => Boolean =
      m =>
        m.name == "ammonite" ||
          m.name == "kind-projector" ||
          m.name == "better-monadic-for" ||
          m.name == "mdoc"

    val CrossScalaVersions = (Scala3Versions ++ Scala2Versions).distinct

    val CrossScalaVersionsForScalaJsAndNative = CrossScalaVersions.filterNot(_.startsWith("2.12"))

    final val IncludeTest = "compile->compile;test->test"

    val HedgehogVersion = "0.13.0"

    val HedgehogExtraVersion = "0.15.0"

    val EffectieVersion = "2.5.0"

    final val CatsVersion = "2.12.0"

    val catsEffect3Version          = "3.7.0"
    val catsEffect3ForNativeVersion = "3.7.0"

    val Monix3Version = "3.4.0"

    val Doobie1Version = "1.0.0-RC13"

    final val LoggerF1Version = "1.20.0"

    val ExtrasVersion = "0.54.0"

    val Slf4JVersion       = "2.0.12"
    val Slf4JLatestVersion = "2.0.17"

    val LogbackVersion       = "1.5.0"
    val LogbackLatestVersion = "1.5.18"

    final val Log4sVersion = "1.10.0"

    final val Log4JVersion = "2.19.0"

    /* scribe 3.18.0 and later need Scala 3.3.7, Scala.js 1.20.2 and Scala Native 0.5.10. */
    final val ScribeVersion = "3.17.0"

    /* scribe 3.15.2 is the last scribe release for Scala 2.12. */
    final val ScribeForScala212Version = "3.15.2"

    val LogbackScalaInteropVersion       = "1.0.0"
    val LogbackScalaInteropLatestVersion = "1.17.0"

    val OrphanVersion = "0.7.0"

    val MunitVersion = "0.7.29"

    val MunitCatsEffectVersion = "1.0.7"

    val ScalaJsMacrotaskExecutorVersion = "1.1.1"

    val ScalaJavaTimeVersion = "2.6.0"

  }

  object libs {

    lazy val slf4jApi: ModuleID       = "org.slf4j" % "slf4j-api" % props.Slf4JVersion
    lazy val slf4jApiLatest: ModuleID = "org.slf4j" % "slf4j-api" % props.Slf4JLatestVersion

    lazy val logbackClassic: ModuleID       = "ch.qos.logback" % "logback-classic" % props.LogbackVersion
    lazy val logbackClassicLatest: ModuleID = "ch.qos.logback" % "logback-classic" % props.LogbackLatestVersion

    lazy val log4sLib = Def.setting("org.log4s" %%% "log4s" % props.Log4sVersion)

    lazy val log4jApi  = "org.apache.logging.log4j" % "log4j-api"  % props.Log4JVersion
    lazy val log4jCore = "org.apache.logging.log4j" % "log4j-core" % props.Log4JVersion

    lazy val scribe = Def.setting {
      val scribeVersion =
        if (Keys.scalaVersion.value.startsWith("2.12")) props.ScribeForScala212Version else props.ScribeVersion
      "com.outr" %%% "scribe" % scribeVersion
    }

    def sbtLoggingLib(sbtLoggingVersion: String) = "org.scala-sbt" %% "util-logging" % sbtLoggingVersion

    lazy val cats = Def.setting("org.typelevel" %%% "cats-core" % props.CatsVersion)

    def libCatsEffect(catsEffectVersion: String) = Def.setting("org.typelevel" %%% "cats-effect" % catsEffectVersion)

    lazy val catsEffect3Eap = "org.typelevel" %% "cats-effect" % "3.6-02a43a6"

    lazy val monix3Execution = Def.setting("io.monix" %%% "monix-execution" % props.Monix3Version)

    lazy val effectieCore        = Def.setting("io.kevinlee" %%% "effectie-core" % props.EffectieVersion)
    lazy val effectieSyntax      = Def.setting("io.kevinlee" %%% "effectie-syntax" % props.EffectieVersion)
    lazy val effectieCats        = Def.setting("io.kevinlee" %%% "effectie-cats" % props.EffectieVersion)
    lazy val effectieCatsEffect2 = Def.setting("io.kevinlee" %%% "effectie-cats-effect2" % props.EffectieVersion)
    lazy val effectieCatsEffect3 = Def.setting("io.kevinlee" %%% "effectie-cats-effect3" % props.EffectieVersion)

    lazy val effectieMonix = Def.setting("io.kevinlee" %%% "effectie-monix3" % props.EffectieVersion)

    lazy val logbackScalaInterop       = "io.kevinlee" % "logback-scala-interop" % props.LogbackScalaInteropVersion
    lazy val logbackScalaInteropLatest =
      "io.kevinlee" % "logback-scala-interop" % props.LogbackScalaInteropLatestVersion

    lazy val orphanCats = Def.setting("io.kevinlee" %%% "orphan-cats" % props.OrphanVersion)

    lazy val doobieFree = "org.typelevel" %% "doobie-free" % props.Doobie1Version

    object tests {

      lazy val monix = Def.setting("io.monix" %%% "monix" % props.Monix3Version % Test)

      lazy val effectieCatsEffect3 =
        Def.setting("io.kevinlee" %%% "effectie-cats-effect3" % props.EffectieVersion % Test)

      lazy val effectieMonix3 = Def.setting("io.kevinlee" %%% "effectie-monix3" % props.EffectieVersion % Test)

      lazy val hedgehogLibs = Def.setting(
        List(
          "qa.hedgehog" %%% "hedgehog-core"   % props.HedgehogVersion % Test,
          "qa.hedgehog" %%% "hedgehog-runner" % props.HedgehogVersion % Test,
          "qa.hedgehog" %%% "hedgehog-sbt"    % props.HedgehogVersion % Test,
        )
      )

      lazy val hedgehogExtra = Def.setting(
        List(
          "io.kevinlee" %%% "hedgehog-extra-core" % props.HedgehogExtraVersion
        ).map(_ % Test)
      )

      lazy val extrasCats = Def.setting("io.kevinlee" %%% "extras-cats" % props.ExtrasVersion % Test)

      lazy val extrasTestingTools = Def.setting("io.kevinlee" %%% "extras-testing-tools" % props.ExtrasVersion % Test)

      lazy val extrasHedgehogCatsEffect3 =
        Def.setting("io.kevinlee" %%% "extras-hedgehog-ce3" % props.ExtrasVersion % Test)

      lazy val extrasConcurrent        = Def.setting("io.kevinlee" %%% "extras-concurrent" % props.ExtrasVersion % Test)
      lazy val extrasConcurrentTesting = "io.kevinlee" %% "extras-concurrent-testing" % props.ExtrasVersion % Test

      lazy val scalaJsMacrotaskExecutor =
        Def.setting("org.scala-js" %%% "scala-js-macrotask-executor" % props.ScalaJsMacrotaskExecutorVersion % Test)

      lazy val munit = Def.setting("org.scalameta" %%% "munit" % props.MunitVersion % Test)

      lazy val munitCatsEffect3 =
        Def.setting("org.typelevel" %%% "munit-cats-effect-3" % props.MunitCatsEffectVersion % Test)
    }

  }
}
