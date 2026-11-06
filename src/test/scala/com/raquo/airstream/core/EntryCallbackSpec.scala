package com.raquo.airstream.core

import com.raquo.airstream.UnitSpec
import com.raquo.airstream.ownership.ManualOwner
import com.raquo.airstream.state.Var

import scala.collection.mutable

/** A `foreach` observer and a `splitSeq` projection are stored when they are registered and run later, but only while the
  * runtime's permit is held: an observer at once inside `addObserver`'s own entry and on every later event inside the
  * transaction that fires it, a projection when the split signal starts or its parent updates. Neither runs on the
  * registering thread's own time, so a caller outside every entry does not run them outside the runtime.
  */
class EntryCallbackSpec extends UnitSpec {

  it("runs foreach observers and splitSeq projections only while the runtime's permit is held") {
    val runtime = Runtime.confined()
    var held = false
    runtime.traceTo(new RuntimeTrace {
      override def permitAcquired(r: Runtime): Unit = held = true
      override def permitReleased(r: Runtime): Unit = held = false
    })
    val owner = runtime.run(new ManualOwner)
    val source = runtime.run(Var(List(1, 2)))
    val projected = mutable.Buffer.empty[Boolean]
    val observed = mutable.Buffer.empty[Boolean]
    val split = runtime.run(source.signal.splitSeq(identity) { item =>
      projected += held
      item.key
    })
    held shouldBe false
    split.foreach(_ => observed += held)(owner)
    source.set(List(1, 2, 3))
    source.signal.foreach(_ => observed += held)(owner)
    held shouldBe false
    projected.toList shouldBe List(true, true, true)
    observed.toList shouldBe List(true, true, true)
    runtime.run(owner.killSubscriptions())
    runtime.traceTo(null)
  }
}
