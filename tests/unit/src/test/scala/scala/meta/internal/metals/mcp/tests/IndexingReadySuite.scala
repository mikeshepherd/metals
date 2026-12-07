package scala.meta.internal.metals.mcp.tests

import java.time.Duration

import scala.compat.java8.FutureConverters._
import scala.concurrent.ExecutionContext
import scala.concurrent.Promise

import scala.meta.internal.metals.mcp.IndexingReady

import tests.BaseSuite

class IndexingReadySuite extends BaseSuite {
  implicit private val ec: ExecutionContext = ExecutionContext.global

  test("reports-indexing-failure-and-recovers") {
    val indexed = Promise[Unit]()
    val failure = Promise[Unit]()
    val error = new IllegalStateException("build import failed")
    val waiting =
      IndexingReady
        .await(indexed.future, failure.future, Duration.ofSeconds(2))
        .toFuture
        .toScala
    failure.tryFailure(error)
    for {
      caught <- waiting.failed
      _ = assertEquals(caught.getMessage, error.getMessage)
      _ = indexed.trySuccess(())
      _ <- IndexingReady
        .await(
          indexed.future,
          failure.future,
          Duration.ofSeconds(2),
        )
        .toFuture
        .toScala
    } yield ()
  }

  test("reports-indexing-timeout") {
    val indexed = Promise[Unit]()
    val failure = Promise[Unit]()
    for {
      caught <- IndexingReady
        .await(
          indexed.future,
          failure.future,
          Duration.ofMillis(50),
        )
        .toFuture
        .toScala
        .failed
      _ = assertEquals(
        caught.getMessage,
        "Timed out waiting for Metals workspace indexing",
      )
      _ = indexed.trySuccess(())
      _ <- IndexingReady
        .await(indexed.future, failure.future, Duration.ofSeconds(2))
        .toFuture
        .toScala
    } yield ()
  }
}
