package loggerf.logger

import loggerf.SourceLocation
import scribe.mdc.MDC
import scribe.message.LoggableMessage
import scribe.throwable.TraceLoggableMessage
import scribe.{Level => ScribeLevel, LogRecord}

import scala.reflect.ClassTag

/** A [[CanLog]] which logs with a scribe `Logger`. It works on the JVM, Scala.js and Scala Native.
  *
  * The location-aware methods put the [[loggerf.SourceLocation]] into the scribe `LogRecord`
  * (`className`, `methodName`, `fileName` and `line`) and do not change the message. scribe's formatter then shows the
  * location of the log call. So `sourceLocationFormat` has no effect on this logger.
  *
  * The methods without a `SourceLocation` use the name of the scribe `Logger` as the class name, or an empty
  * class name if the `Logger` is not registered with a name. They do not set the method name or the line.
  *
  * A disabled level does not evaluate the message.
  *
  * @author Kevin Lee
  * @since 2026-12-13
  */
final class ScribeLogger(val logger: scribe.Logger) extends CanLog {

  private lazy val loggerName: String = scribe.Logger.namesFor(logger.id).headOption.getOrElse("")

  override def debug(message: => String): Unit = log(ScribeLevel.Debug, None, None, message)

  override def debug(throwable: Throwable)(message: => String): Unit =
    log(ScribeLevel.Debug, Some(throwable), None, message)

  override def info(message: => String): Unit = log(ScribeLevel.Info, None, None, message)

  override def info(throwable: Throwable)(message: => String): Unit =
    log(ScribeLevel.Info, Some(throwable), None, message)

  override def warn(message: => String): Unit = log(ScribeLevel.Warn, None, None, message)

  override def warn(throwable: Throwable)(message: => String): Unit =
    log(ScribeLevel.Warn, Some(throwable), None, message)

  override def error(message: => String): Unit = log(ScribeLevel.Error, None, None, message)

  override def error(throwable: Throwable)(message: => String): Unit =
    log(ScribeLevel.Error, Some(throwable), None, message)

  override def debug(sourceLocation: SourceLocation)(message: => String): Unit =
    log(ScribeLevel.Debug, None, Some(sourceLocation), message)

  override def debug(throwable: Throwable, sourceLocation: SourceLocation)(message: => String): Unit =
    log(ScribeLevel.Debug, Some(throwable), Some(sourceLocation), message)

  override def info(sourceLocation: SourceLocation)(message: => String): Unit =
    log(ScribeLevel.Info, None, Some(sourceLocation), message)

  override def info(throwable: Throwable, sourceLocation: SourceLocation)(message: => String): Unit =
    log(ScribeLevel.Info, Some(throwable), Some(sourceLocation), message)

  override def warn(sourceLocation: SourceLocation)(message: => String): Unit =
    log(ScribeLevel.Warn, None, Some(sourceLocation), message)

  override def warn(throwable: Throwable, sourceLocation: SourceLocation)(message: => String): Unit =
    log(ScribeLevel.Warn, Some(throwable), Some(sourceLocation), message)

  override def error(sourceLocation: SourceLocation)(message: => String): Unit =
    log(ScribeLevel.Error, None, Some(sourceLocation), message)

  override def error(throwable: Throwable, sourceLocation: SourceLocation)(message: => String): Unit =
    log(ScribeLevel.Error, Some(throwable), Some(sourceLocation), message)

  /* scribe's own logging methods take the location from implicit `sourcecode` values, which would be the location
   * in this class. So this builds the `LogRecord` itself. `scribe.Logger.log(record)` builds the record before it
   * checks the level, so `includes` is checked first to keep the message lazy.
   */
  private def log(
    level: ScribeLevel,
    throwable: Option[Throwable],
    sourceLocation: Option[SourceLocation],
    message: => String,
  ): Unit =
    if (logger.includes(level)) {
      val messages: List[LoggableMessage] =
        LoggableMessage.string2LoggableMessage(message) :: throwable.map(TraceLoggableMessage(_)).toList

      val record = sourceLocation match {
        case Some(SourceLocation(enclosingClass, enclosingMethod, fileName, line)) =>
          LogRecord(
            level = level,
            levelValue = level.value,
            messages = messages,
            fileName = fileName,
            className = enclosingClass,
            methodName = Some(enclosingMethod),
            line = Some(line),
            column = None,
            data = MDC.map,
          )

        case None =>
          LogRecord(
            level = level,
            levelValue = level.value,
            messages = messages,
            fileName = "",
            className = loggerName,
            methodName = None,
            line = None,
            column = None,
            data = MDC.map,
          )
      }
      logger.log(record)
    }

}

object ScribeLogger {

  def scribeCanLog[A](implicit aClass: ClassTag[A]): CanLog =
    new ScribeLogger(scribe.Logger(aClass.runtimeClass.getName))

  def scribeCanLog(name: String): CanLog =
    new ScribeLogger(scribe.Logger(name))

  def scribeCanLogWith(logger: scribe.Logger): CanLog =
    new ScribeLogger(logger)

}
