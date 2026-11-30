package com.raquo.airstream.map

import com.raquo.airstream.common.{InternalTryObserver, SingleParentStream}
import com.raquo.airstream.core.{Observable, Protected, Transaction}

import scala.util.Try

/** A synchronous projection whose returned Try is the next value or error, not a wrapped value. */
private[airstream] class MapTryStream[I, O](
  override protected val parent: Observable[I],
  project: I => Try[O]
) extends SingleParentStream[I, O] with InternalTryObserver[I] {

  override protected val topoRank: Int = Protected.topoRank(parent) + 1

  override protected def onTry(nextParentValue: Try[I], transaction: Transaction): Unit = {
    fireTry(nextParentValue.flatMap(project), transaction)
  }
}
