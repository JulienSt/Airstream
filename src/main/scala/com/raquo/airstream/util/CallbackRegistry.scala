package com.raquo.airstream.util

import com.raquo.airstream.core.Runtime
import com.raquo.airstream.platform.{DevTools, JsVector}

/** Callbacks that a library calls to let the user handle some event,
  * e.g. an unhandled error in Airstream, or an intruder alert in Laminar.
  *
  * Callbacks run in registration order. If a callback throws, the error is rethrown
  * asynchronously, so that it still reaches the browser console, and the remaining callbacks
  * still run – except for [[CallbackRegistry.unsafeRethrowErrorCallback]], whose errors are
  * rethrown synchronously, which stops the remaining callbacks from running.
  *
  * Note: Callbacks registered & unregistered during `send` take effect from the next `send.
  *
  * @param name e.g. "unhandled error", used in error messages.
  */
class CallbackRegistry[A](name: String) {

  /** Copy-on-write: (un)registering replaces the vector, so `send` can iterate a snapshot.
    * (Un)registering is rare, while `send` is frequent.
    */
  private var callbacks: JsVector[A => Unit] = JsVector.empty

  /** Note: to unregister `fn` later, keep a reference to it, and pass the same function value. */
  def register(fn: A => Unit): Unit = {
    callbacks = callbacks.concat[A => Unit](JsVector(fn))
  }

  def unregister(fn: A => Unit): Unit = {
    val ix = callbacks.indexOf(fn)
    if (ix >= 0) {
      callbacks = callbacks.filterWithIndex((_, i) => i != ix)
    } else {
      throw new Exception(s"[CallbackRegistry] This function is not currently registered as `$name` callback. Make sure you're not accidentally creating a new function value when calling this.")
    }
  }

  def isEmpty: Boolean = callbacks.length == 0

  def nonEmpty: Boolean = callbacks.length > 0

  /** Call every registered callback with `value`. A callback's error is rethrown on the timers of the runtime the
    * calling thread is inside.
    */
  def send(value: A): Unit = send(value, Runtime.current)

  /** As [[send]], rethrowing a callback's error on `rethrowOn`'s timers: a runtime's own unhandled-error callbacks
    * rethrow there, wherever they were sent from.
    */
  private[airstream] def send(value: A, rethrowOn: Runtime): Unit = {
    callbacks.forEach { fn =>
      try {
        fn(value)
      } catch {
        case err: Throwable if (fn: Any) == CallbackRegistry.unsafeRethrowErrorCallback =>
          // Note: this does not let other callbacks execute
          throw err
        case err: Throwable =>
          DevTools.warn(s"[CallbackRegistry] Error processing `$name` callback:")
          rethrowOn.timers.setTimeout(0)(throw err)
      }
    }
  }

  /** A new registry holding the same callbacks; later (un)registering in either one leaves the other alone. */
  private[airstream] def copy(): CallbackRegistry[A] = {
    val result = new CallbackRegistry[A](name)
    result.callbacks = callbacks
    result
  }
}

object CallbackRegistry {

  /** Note: this callback is allowed to throw, it is treated specially in
    * [[CallbackRegistry.send]] such that other callbacks might not run after it.
    * It's useful to fail tests in case of unhandled errors.
    */
  val unsafeRethrowErrorCallback: Throwable => Unit = { err =>
    DevTools.warn("[CallbackRegistry] Using unsafe rethrow error callback. Note: other registered error callbacks might not run. Use with caution.")
    throw err
  }
}
