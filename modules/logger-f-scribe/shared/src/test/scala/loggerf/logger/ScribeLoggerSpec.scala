package loggerf.logger

import hedgehog._
import hedgehog.runner._
import loggerf.SourceLocation
import loggerf.test_data.Gens
import scribe.throwable.TraceLoggableMessage
import scribe.writer.CacheWriter
import scribe.{Level => ScribeLevel, LogRecord}

import java.util.concurrent.atomic.AtomicInteger

/** @author Kevin Lee
  * @since 2026-12-13
  */
object ScribeLoggerSpec extends Properties {

  override def tests: List[Test] = List(
    property(
      "the methods without SourceLocation log the message as it is at the right level with no source location",
      testWithoutSourceLocation,
    ),
    property(
      "the methods without SourceLocation and with Throwable log the message and the Throwable at the right level",
      testWithoutSourceLocationWithThrowable,
    ),
    property(
      "the location-aware methods put the SourceLocation into the LogRecord and keep the message as it is",
      testWithSourceLocation,
    ),
    property(
      "the location-aware methods with Throwable put the SourceLocation into the LogRecord and log the Throwable",
      testWithSourceLocationAndThrowable,
    ),
    example("a disabled level does not evaluate the message", testDisabledLevelsAreLazy),
    example("an enabled level evaluates the message once", testEnabledLevelsEvaluateMessageOnce),
    example("only the enabled levels log", testOnlyEnabledLevelsLog),
    example("withoutSourceLocation drops the location", testWithoutSourceLocationDropsLocation),
    example(
      "the methods without SourceLocation use the name of a registered Logger as the class name",
      testWithoutSourceLocationUsesLoggerName,
    ),
    example("the LogRecord has the MDC values", testMdcValues),
    example("scribeCanLog[A] logs with the scribe Logger for A", testScribeCanLogWithClassTag),
    example("scribeCanLog(name) logs with the scribe Logger with the name", testScribeCanLogWithName),
    example("scribeCanLogWith logs with the given Logger", testScribeCanLogWithUsesGivenLogger),
  )

  private val loc: SourceLocation = SourceLocation("com.example.Foo", "bar", "Foo.scala", 42)

  /** A Logger which is not registered, has no parent and records what it logs. */
  private def newLogger(minimumLevel: ScribeLevel): (scribe.Logger, CacheWriter) = {
    val writer = new CacheWriter()
    val logger = scribe.Logger.empty.orphan().withHandler(writer = writer).withMinimumLevel(minimumLevel)
    (logger, writer)
  }

  /** Registers a Logger with the name, with no parent, which records what it logs. */
  private def registerLogger(name: String): CacheWriter = {
    val writer = new CacheWriter()
    val _      = scribe.Logger(name).orphan().clearHandlers().clearModifiers().withHandler(writer = writer).replace()
    writer
  }

  /** CacheWriter keeps the newest record first. */
  private def recordsOf(writer: CacheWriter): List[Record] = writer.records.reverse.map(Record.from)

  private def noLocation(level: ScribeLevel, messages: List[Either[Throwable, String]]): Record =
    Record(level, messages, fileName = "", className = "", methodName = None, line = None)

  private def withLocation(
    level: ScribeLevel,
    messages: List[Either[Throwable, String]],
    sourceLocation: SourceLocation,
  ): Record =
    Record(
      level,
      messages,
      fileName = sourceLocation.fileName,
      className = sourceLocation.enclosingClass,
      methodName = Some(sourceLocation.enclosingMethod),
      line = Some(sourceLocation.line),
    )

  def testWithoutSourceLocation: Property = for {
    message <- Gens.genMessage.log("message")
  } yield {
    val (logger, writer) = newLogger(ScribeLevel.Trace)
    val canLog           = new ScribeLogger(logger)
    canLog.debug(message)
    canLog.info(message)
    canLog.warn(message)
    canLog.error(message)
    recordsOf(writer) ==== List(
      noLocation(ScribeLevel.Debug, List(Right(message))),
      noLocation(ScribeLevel.Info, List(Right(message))),
      noLocation(ScribeLevel.Warn, List(Right(message))),
      noLocation(ScribeLevel.Error, List(Right(message))),
    )
  }

  def testWithoutSourceLocationWithThrowable: Property = for {
    message <- Gens.genMessage.log("message")
  } yield {
    val (logger, writer) = newLogger(ScribeLevel.Trace)
    val canLog           = new ScribeLogger(logger)
    val throwable        = new RuntimeException("t")
    canLog.debug(throwable)(message)
    canLog.info(throwable)(message)
    canLog.warn(throwable)(message)
    canLog.error(throwable)(message)
    recordsOf(writer) ==== List(
      noLocation(ScribeLevel.Debug, List(Right(message), Left(throwable))),
      noLocation(ScribeLevel.Info, List(Right(message), Left(throwable))),
      noLocation(ScribeLevel.Warn, List(Right(message), Left(throwable))),
      noLocation(ScribeLevel.Error, List(Right(message), Left(throwable))),
    )
  }

  def testWithSourceLocation: Property = for {
    sourceLocation <- Gens.genSourceLocation.log("sourceLocation")
    message        <- Gens.genMessage.log("message")
  } yield {
    val (logger, writer) = newLogger(ScribeLevel.Trace)
    val canLog           = new ScribeLogger(logger)
    canLog.debug(sourceLocation)(message)
    canLog.info(sourceLocation)(message)
    canLog.warn(sourceLocation)(message)
    canLog.error(sourceLocation)(message)
    recordsOf(writer) ==== List(
      withLocation(ScribeLevel.Debug, List(Right(message)), sourceLocation),
      withLocation(ScribeLevel.Info, List(Right(message)), sourceLocation),
      withLocation(ScribeLevel.Warn, List(Right(message)), sourceLocation),
      withLocation(ScribeLevel.Error, List(Right(message)), sourceLocation),
    )
  }

  def testWithSourceLocationAndThrowable: Property = for {
    sourceLocation <- Gens.genSourceLocation.log("sourceLocation")
    message        <- Gens.genMessage.log("message")
  } yield {
    val (logger, writer) = newLogger(ScribeLevel.Trace)
    val canLog           = new ScribeLogger(logger)
    val throwable        = new RuntimeException("t")
    canLog.debug(throwable, sourceLocation)(message)
    canLog.info(throwable, sourceLocation)(message)
    canLog.warn(throwable, sourceLocation)(message)
    canLog.error(throwable, sourceLocation)(message)
    recordsOf(writer) ==== List(
      withLocation(ScribeLevel.Debug, List(Right(message), Left(throwable)), sourceLocation),
      withLocation(ScribeLevel.Info, List(Right(message), Left(throwable)), sourceLocation),
      withLocation(ScribeLevel.Warn, List(Right(message), Left(throwable)), sourceLocation),
      withLocation(ScribeLevel.Error, List(Right(message), Left(throwable)), sourceLocation),
    )
  }

  /** Calls all 16 methods once. */
  private def callAllMethods(canLog: CanLog, message: () => String): Unit = {
    val throwable = new RuntimeException("t")
    canLog.debug(message())
    canLog.debug(throwable)(message())
    canLog.debug(loc)(message())
    canLog.debug(throwable, loc)(message())
    canLog.info(message())
    canLog.info(throwable)(message())
    canLog.info(loc)(message())
    canLog.info(throwable, loc)(message())
    canLog.warn(message())
    canLog.warn(throwable)(message())
    canLog.warn(loc)(message())
    canLog.warn(throwable, loc)(message())
    canLog.error(message())
    canLog.error(throwable)(message())
    canLog.error(loc)(message())
    canLog.error(throwable, loc)(message())
  }

  private def countingMessage(counter: AtomicInteger): () => String = { () =>
    counter.incrementAndGet()
    "message"
  }

  def testDisabledLevelsAreLazy: Result = {
    val counter          = new AtomicInteger(0)
    val (logger, writer) = newLogger(ScribeLevel.Fatal)
    callAllMethods(new ScribeLogger(logger), countingMessage(counter))
    Result.all(
      List(
        counter.get() ==== 0,
        recordsOf(writer) ==== List.empty[Record],
      )
    )
  }

  def testEnabledLevelsEvaluateMessageOnce: Result = {
    val counter          = new AtomicInteger(0)
    val (logger, writer) = newLogger(ScribeLevel.Trace)
    callAllMethods(new ScribeLogger(logger), countingMessage(counter))
    val records          = recordsOf(writer)
    Result.all(
      List(
        records.length ==== 16,
        records.map(_.messages.headOption) ==== List.fill(16)(Some(Right("message"))),
        counter.get() ==== 16,
      )
    )
  }

  def testOnlyEnabledLevelsLog: Result = {
    val (logger, writer) = newLogger(ScribeLevel.Warn)
    callAllMethods(new ScribeLogger(logger), () => "m")
    recordsOf(writer).map(_.level).distinct ==== List(ScribeLevel.Warn, ScribeLevel.Error)
  }

  def testWithoutSourceLocationDropsLocation: Result = {
    val (logger, writer) = newLogger(ScribeLevel.Trace)
    val canLog           = new ScribeLogger(logger).withoutSourceLocation
    val throwable        = new RuntimeException("t")
    canLog.debug(loc)("d")
    canLog.info(throwable, loc)("i")
    canLog.warn(loc)("w")
    canLog.error(throwable, loc)("e")
    recordsOf(writer) ==== List(
      noLocation(ScribeLevel.Debug, List(Right("d"))),
      noLocation(ScribeLevel.Info, List(Right("i"), Left(throwable))),
      noLocation(ScribeLevel.Warn, List(Right("w"))),
      noLocation(ScribeLevel.Error, List(Right("e"), Left(throwable))),
    )
  }

  def testWithoutSourceLocationUsesLoggerName: Result = {
    val name   = "loggerf.logger.ScribeLoggerSpec.named-logger"
    val writer = registerLogger(name)
    val canLog = new ScribeLogger(scribe.Logger(name))
    canLog.info("i")
    canLog.info(loc)("l")
    recordsOf(writer) ==== List(
      noLocation(ScribeLevel.Info, List(Right("i"))).copy(className = name),
      withLocation(ScribeLevel.Info, List(Right("l")), loc),
    )
  }

  def testMdcValues: Result = {
    val (logger, writer) = newLogger(ScribeLevel.Trace)
    val canLog           = new ScribeLogger(logger)
    scribe.mdc.MDC.context("loggerf-test-key" -> scribe.mdc.static("loggerf-test-value")) {
      canLog.info("i")
      canLog.info(loc)("l")
    }
    writer.records.reverse.map(_.data.get("loggerf-test-key").map(_())) ====
      List(Some("loggerf-test-value"), Some("loggerf-test-value"))
  }

  def testScribeCanLogWithClassTag: Result = {
    val writer = registerLogger(classOf[ScribeLoggerSpecTarget].getName)
    val canLog = ScribeLogger.scribeCanLog[ScribeLoggerSpecTarget]
    canLog.info(loc)("i")
    recordsOf(writer) ==== List(withLocation(ScribeLevel.Info, List(Right("i")), loc))
  }

  def testScribeCanLogWithName: Result = {
    val name   = "loggerf.logger.ScribeLoggerSpec.scribeCanLog-name"
    val writer = registerLogger(name)
    val canLog = ScribeLogger.scribeCanLog(name)
    canLog.info(loc)("i")
    recordsOf(writer) ==== List(withLocation(ScribeLevel.Info, List(Right("i")), loc))
  }

  @SuppressWarnings(Array("org.wartremover.warts.Equals"))
  def testScribeCanLogWithUsesGivenLogger: Result = {
    val (logger, writer) = newLogger(ScribeLevel.Trace)
    val canLog           = ScribeLogger.scribeCanLogWith(logger)
    canLog.info(loc)("i")
    Result.all(
      List(
        canLog match {
          case scribeLogger: ScribeLogger =>
            Result
              .assert(scribeLogger.logger eq logger)
              .log("ScribeLogger.logger should be the given Logger")
          case other =>
            Result.failure.log(s"Expected ScribeLogger but got ${other.getClass.getName}")
        },
        recordsOf(writer) ==== List(withLocation(ScribeLevel.Info, List(Right("i")), loc)),
      )
    )
  }

  /** The parts of a scribe `LogRecord` that `ScribeLogger` sets. A `Left` is a logged `Throwable`. */
  final case class Record(
    level: ScribeLevel,
    messages: List[Either[Throwable, String]],
    fileName: String,
    className: String,
    methodName: Option[String],
    line: Option[Int],
  )
  object Record {
    def from(record: LogRecord): Record =
      Record(
        record.level,
        record.messages.map {
          case TraceLoggableMessage(throwable) => Left(throwable)
          case message => Right(message.logOutput.plainText)
        },
        record.fileName,
        record.className,
        record.methodName,
        record.line,
      )
  }

}

/** The type for `ScribeLogger.scribeCanLog[A]`. */
final class ScribeLoggerSpecTarget
