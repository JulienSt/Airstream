package com.raquo.airstream.platform

/** The immutable JavaScript-vector shape retained by Airstream's public splitting API on Native. */
final class JsVector[A] private[platform] (private[platform] val underlying: Vector[A]) {

  def length: Int = underlying.length

  def map[B](project: A => B): JsVector[B] = new JsVector(underlying.map(project))

  def forEach(visit: A => Unit): Unit = underlying.foreach(visit)

  def isEmpty: Boolean = underlying.isEmpty

  def toSeq: Seq[A] = underlying

  /** A new vector: these items, then the items of each of `others`. */
  def concat[B >: A](others: JsVector[? <: B]*): JsVector[B] =
    new JsVector(others.foldLeft(underlying: Vector[B])(_ ++ _.underlying))

  /** The first index holding `item`, or -1. */
  def indexOf[AA >: A](item: AA): Int = underlying.indexOf(item)

  /** A new vector of the items for which `passes(item, index)` holds. */
  def filterWithIndex(passes: (A, Int) => Boolean): JsVector[A] = {
    var index = -1
    new JsVector(underlying.filter { item => index += 1; passes(item, index) })
  }
}

object JsVector {

  def apply[A](values: A*): JsVector[A] = new JsVector(values.toVector)

  def empty[A]: JsVector[A] = new JsVector(Vector.empty)
}
