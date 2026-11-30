package com.raquo.airstream.map

import com.raquo.airstream.common.SingleParentSignal
import com.raquo.airstream.core.{Protected, Signal, Transaction}

import scala.util.Try

/** A synchronous projection whose returned Try is the next value or error, not a wrapped value. */
private[airstream] class MapTrySignal[I, O](
  protected val parent: Signal[I],
  project: I => Try[O]
) extends SingleParentSignal[I, O] {

  override protected val topoRank: Int = Protected.topoRank(parent) + 1

  override protected def onTry(nextParentValue: Try[I], transaction: Transaction): Unit = {
    super.onTry(nextParentValue, transaction)
    fireTry(nextParentValue.flatMap(project), transaction)
  }

  override protected def currentValueFromParent(): Try[O] = {
    parent.tryNow().flatMap(project)
  }
}
