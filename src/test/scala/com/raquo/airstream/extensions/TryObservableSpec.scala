package com.raquo.airstream.extensions

import com.raquo.airstream.UnitSpec
import com.raquo.airstream.core.Observer
import com.raquo.airstream.eventbus.EventBus
import com.raquo.airstream.fixtures.{Effect, TestableOwner}
import com.raquo.airstream.state.Var

import scala.collection.mutable
import scala.util.{Failure, Success, Try}

class TryObservableSpec extends UnitSpec {

  case class TryError(msg: String) extends Throwable {
    override def getMessage: String = msg
  }

  it("throwFailure routes fatal signal failures to the error callback and survives restart") {
    implicit val owner: TestableOwner = new TestableOwner
    val initialError = new LinkageError("initial")
    val updateError = new LinkageError("update")
    val restartError = new LinkageError("restart")
    val parentError = new LinkageError("parent")
    val source = Var[Try[Int]](Failure(initialError))
    val signal = source.signal.throwFailure
    val values = mutable.Buffer[Int]()
    val errors = mutable.Buffer[Throwable]()
    val observer = Observer.withRecover[Int](
      values += _,
      error => errors += error
    )

    val subscription = signal.addObserver(observer)

    values shouldBe mutable.Buffer[Int]()
    errors.size shouldBe 1
    assert(errors(0) eq initialError)
    signal.tryNow() shouldBe Failure(initialError)

    source.set(Success(1))
    source.set(Failure(updateError))
    source.set(Success(2))

    values shouldBe mutable.Buffer(1, 2)
    errors.size shouldBe 2
    assert(errors(1) eq updateError)
    signal.tryNow() shouldBe Success(2)

    subscription.kill()
    source.set(Failure(restartError))
    signal.addObserver(observer)

    values shouldBe mutable.Buffer(1, 2)
    errors.size shouldBe 3
    assert(errors(2) eq restartError)
    signal.tryNow() shouldBe Failure(restartError)

    source.writer.onError(parentError)
    source.set(Success(3))

    errors.size shouldBe 4
    assert(errors(3) eq parentError)
    values shouldBe mutable.Buffer(1, 2, 3)
    signal.tryNow() shouldBe Success(3)
    owner.killSubscriptions()
  }

  it("throwFailure emits fatal stream failures to the error callback and keeps later events usable") {
    implicit val owner: TestableOwner = new TestableOwner
    val firstError = new LinkageError("first")
    val updateError = new LinkageError("update")
    val parentError = new LinkageError("parent")
    val bus = new EventBus[Try[Int]]
    val values = mutable.Buffer[Int]()
    val errors = mutable.Buffer[Throwable]()
    bus.events.throwFailure.addObserver(Observer.withRecover[Int](
      values += _,
      error => errors += error
    ))

    bus.emit(Failure(firstError))
    bus.emit(Success(1))
    bus.emit(Failure(updateError))
    bus.writer.onError(parentError)
    bus.emit(Success(2))

    values shouldBe mutable.Buffer(1, 2)
    errors.size shouldBe 3
    assert(errors(0) eq firstError)
    assert(errors(1) eq updateError)
    assert(errors(2) eq parentError)
    owner.killSubscriptions()
  }

  it("mapTry protects a throwing signal projection and does not project parent errors") {
    implicit val owner: TestableOwner = new TestableOwner
    val callbackError = new IllegalArgumentException("projection")
    val parentError = new LinkageError("parent")
    val source = Var(0)
    val projected = mutable.Buffer[Int]()
    val values = mutable.Buffer[Int]()
    val errors = mutable.Buffer[Throwable]()
    val signal = source.signal.mapTry { value =>
      projected += value
      if (value == 0) throw callbackError
      Success(value * 10)
    }
    signal.addObserver(Observer.withRecover[Int](
      values += _,
      error => errors += error
    ))

    errors.size shouldBe 1
    assert(errors(0) eq callbackError)
    signal.tryNow() shouldBe Failure(callbackError)

    source.set(1)
    source.writer.onError(parentError)
    source.set(2)

    projected shouldBe mutable.Buffer(0, 1, 2)
    values shouldBe mutable.Buffer(10, 20)
    errors.size shouldBe 2
    assert(errors(1) eq parentError)
    signal.tryNow() shouldBe Success(20)
    owner.killSubscriptions()
  }

  it("mapTry protects a throwing stream projection and does not project parent errors") {
    implicit val owner: TestableOwner = new TestableOwner
    val callbackError = new IllegalArgumentException("projection")
    val parentError = new LinkageError("parent")
    val bus = new EventBus[Int]
    val projected = mutable.Buffer[Int]()
    val values = mutable.Buffer[Int]()
    val errors = mutable.Buffer[Throwable]()
    bus.events.mapTry { value =>
      projected += value
      if (value == 0) throw callbackError
      Success(value * 10)
    }.addObserver(Observer.withRecover[Int](
      values += _,
      error => errors += error
    ))

    bus.emit(0)
    bus.emit(1)
    bus.writer.onError(parentError)
    bus.emit(2)

    projected shouldBe mutable.Buffer(0, 1, 2)
    values shouldBe mutable.Buffer(10, 20)
    errors.size shouldBe 2
    assert(errors(0) eq callbackError)
    assert(errors(1) eq parentError)
    owner.killSubscriptions()
  }

  it("TryObservable: mapSuccess, mapFailure, mapTry") {

    implicit val owner: TestableOwner = new TestableOwner

    val bus = new EventBus[Try[Int]]

    val effects = mutable.Buffer[Effect[?]]()
    bus
      .events
      .mapFailure({
        case err @ TryError(msg) => err.copy(msg = msg + "-x")
        case other => other
      })
      .mapSuccess(_ * 10)
      .foldTry(
        success = _.toString + "-success",
        failure = _.getMessage + "-failure"
      )
      .foreach(v => effects += Effect("obs", v))

    effects shouldBe mutable.Buffer()

    // --

    bus.emit(Failure(TryError("err")))

    effects shouldBe mutable.Buffer(
      Effect("obs", "err-x-failure")
    )
    effects.clear()

    // --

    bus.emit(Success(1))

    effects shouldBe mutable.Buffer(
      Effect("obs", "10-success")
    )
    effects.clear()

    // --

    bus.emit(Success(2))

    effects shouldBe mutable.Buffer(
      Effect("obs", "20-success")
    )
    effects.clear()
  }

  it("TryStream: collectSuccess, collectFailure") {

    implicit val owner: TestableOwner = new TestableOwner

    val bus = new EventBus[Try[Int]]

    val effects = mutable.Buffer[Effect[?]]()

    bus
      .events
      .collectSuccess { case x if x >= 10 => x.toString }
      .foreach(v => effects += Effect("obs-success", v))

    bus
      .events
      .collectFailure { case TryError(msg) => msg }
      .foreach(v => effects += Effect("obs-failure", v))

    effects shouldBe mutable.Buffer()

    // --

    bus.emit(Failure(TryError("err")))

    effects shouldBe mutable.Buffer(
      Effect("obs-failure", "err")
    )
    effects.clear()

    // --

    bus.emit(Success(1))

    effects.shouldBeEmpty

    // --

    bus.emit(Success(20))

    effects shouldBe mutable.Buffer(
      Effect("obs-success", "20")
    )
    effects.clear()

    // --

    bus.emit(Failure(new Exception("...")))

    effects.shouldBeEmpty
  }

  it("TryStream: splitTry") {

    val owner: TestableOwner = new TestableOwner

    val innerOwner: TestableOwner = new TestableOwner

    val bus = new EventBus[Try[Int]]

    val effects = mutable.Buffer[Effect[?]]()

    var ix = 0
    bus
      .events
      .splitTry(
        success = successS => {
          ix += 1
          successS.foreach(r => effects += Effect(s"success-${ix}", r))(innerOwner)
          ix
        },
        failure = failureS => {
          ix += 1
          failureS.foreach(l => effects += Effect(s"failure-${ix}", l))(innerOwner)
          ix
        }
      )
      .foreach(v => effects += Effect("obs", v))(owner)

    effects shouldBe mutable.Buffer()

    // --

    bus.emit(Failure(TryError("err1")))

    effects shouldBe mutable.Buffer(
      Effect("failure-1", TryError("err1")),
      Effect("obs", 1)
    )
    effects.clear()

    // --

    bus.emit(Failure(TryError("err2")))

    effects shouldBe mutable.Buffer(
      Effect("obs", 1),
      Effect("failure-1", TryError("err2"))
    )
    effects.clear()

    // --

    innerOwner.killSubscriptions() // switch to right

    bus.emit(Success(100))

    effects shouldBe mutable.Buffer(
      Effect("success-2", 100),
      Effect("obs", 2),
    )
    effects.clear()

    // --

    bus.emit(Success(200))

    effects shouldBe mutable.Buffer(
      Effect("obs", 2),
      Effect("success-2", 200)
    )
    effects.clear()

    // --

    innerOwner.killSubscriptions() // switch to left

    bus.emit(Failure(TryError("err3")))

    effects shouldBe mutable.Buffer(
      Effect("failure-3", TryError("err3")),
      Effect("obs", 3),
    )
    effects.clear()

    // --

    innerOwner.killSubscriptions() // switch to right

    bus.emit(Success(400))

    effects shouldBe mutable.Buffer(
      Effect("success-4", 400),
      Effect("obs", 4)
    )
    effects.clear()

  }
}
