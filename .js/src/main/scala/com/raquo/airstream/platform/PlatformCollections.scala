package com.raquo.airstream.platform

import com.raquo.ew.ewArray

import scala.scalajs.js

object PlatformCollections {

  /** JS arrays grow natively; reserving capacity must not create observable empty slots. */
  @inline private[airstream] def jsArrayWithCapacity[A](capacity: Int): JsArray[A] = JsArray[A]()

  @inline def jsVector[A](values: Seq[A]): JsVector[A] =
    js.Array(values: _*).ew.unsafeAsJsVector

  @inline def scalaJsArray[A](values: Seq[A]): ScalaJsArray[A] =
    js.Array(values: _*)

  // -- Splittable findUpdate / findUpdateByIndex, as upstream Airstream does them

  @inline private[airstream] def jsArrayIndexWhere[A](inputs: JsArray[A], predicate: A => Boolean): Int =
    inputs.asScalaJs.indexWhere(predicate)

  /** Returns a copy of `inputs` with the item at `index` replaced, or `inputs` itself
    * if `index` is out of bounds. Never mutates `inputs`, so the JsVector and js.Array forms use it too.
    */
  private[airstream] def jsArrayUpdated[A](inputs: JsArray[A], index: Int, newItem: A): JsArray[A] = {
    if (index >= 0 && index < inputs.length) {
      val copy = inputs.slice()
      copy(index) = newItem
      copy
    } else {
      inputs
    }
  }

  // #Safe: indexWhere and jsArrayUpdated don't mutate the vector.
  @inline private[airstream] def jsVectorIndexWhere[A](inputs: JsVector[A], predicate: A => Boolean): Int =
    inputs.unsafeAsScalaJs.indexWhere(predicate)

  @inline private[airstream] def jsVectorUpdated[A](inputs: JsVector[A], index: Int, newItem: A): JsVector[A] =
    jsArrayUpdated(inputs.unsafeAsJsArray, index, newItem).unsafeAsJsVector

  @inline private[airstream] def scalaJsArrayIndexWhere[A](inputs: ScalaJsArray[A], predicate: A => Boolean): Int =
    inputs.indexWhere(predicate)

  @inline private[airstream] def scalaJsArrayUpdated[A](inputs: ScalaJsArray[A], index: Int, newItem: A): ScalaJsArray[A] =
    jsArrayUpdated(inputs.ew, index, newItem).asScalaJs
}
