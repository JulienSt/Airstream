package com.raquo.airstream.platform

object PlatformCollections {

  /** An empty result array whose final size is known by the caller. */
  private[airstream] def jsArrayWithCapacity[A](capacity: Int): JsArray[A] = JsArray.withCapacity(capacity)

  def jsVector[A](values: Seq[A]): JsVector[A] = JsVector(values: _*)

  def scalaJsArray[A](values: Seq[A]): ScalaJsArray[A] = ScalaJsArray(values: _*)

  // -- Splittable findUpdate / findUpdateByIndex: stop at the first match, copy only on a hit, return `inputs` otherwise

  private[airstream] def jsArrayIndexWhere[A](inputs: JsArray[A], predicate: A => Boolean): Int =
    inputs.underlying.indexWhere(predicate)

  private[airstream] def jsArrayUpdated[A](inputs: JsArray[A], index: Int, newItem: A): JsArray[A] =
    if (index >= 0 && index < inputs.length) inputs.mapWithIndex((item, ix) => if (ix == index) newItem else item)
    else inputs

  private[airstream] def jsVectorIndexWhere[A](inputs: JsVector[A], predicate: A => Boolean): Int =
    inputs.underlying.indexWhere(predicate)

  private[airstream] def jsVectorUpdated[A](inputs: JsVector[A], index: Int, newItem: A): JsVector[A] =
    if (index >= 0 && index < inputs.length) new JsVector(inputs.underlying.updated(index, newItem))
    else inputs

  private[airstream] def scalaJsArrayIndexWhere[A](inputs: ScalaJsArray[A], predicate: A => Boolean): Int =
    inputs.underlying.indexWhere(predicate)

  private[airstream] def scalaJsArrayUpdated[A](inputs: ScalaJsArray[A], index: Int, newItem: A): ScalaJsArray[A] =
    if (index >= 0 && index < inputs.length) {
      val copy = inputs.underlying.clone()
      copy.update(index, newItem)
      new ScalaJsArray(copy)
    } else {
      inputs
    }
}
