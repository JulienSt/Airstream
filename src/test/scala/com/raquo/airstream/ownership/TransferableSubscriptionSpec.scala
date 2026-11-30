package com.raquo.airstream.ownership

import com.raquo.airstream.UnitSpec

class TransferableSubscriptionSpec extends UnitSpec {

  private def makeDynamicOwner(): DynamicOwner = {
    new DynamicOwner(() => fail("Attempted to use permakilled owner!"))
  }

  it("none -> p1.inactive -> p1.activate -> p1.deactivate -> none") {

    var activationCounter = 0
    var deactivationCounter = 0

    val parentOwner1 = makeDynamicOwner()

    // --

    val sub = new TransferableSubscription(() => activationCounter += 1, () => deactivationCounter += 1)

    assert(activationCounter == 0)
    assert(deactivationCounter == 0)

    // --

    sub.setOwner(parentOwner1) // inactive

    assert(activationCounter == 0)
    assert(deactivationCounter == 0)

    // --

    parentOwner1.activate()

    assert(activationCounter == 1)
    assert(deactivationCounter == 0)

    activationCounter = 0

    // --

    parentOwner1.deactivate()

    assert(activationCounter == 0)
    assert(deactivationCounter == 1)

    deactivationCounter = 0

    // --

    sub.clearOwner()

    assert(activationCounter == 0)
    assert(deactivationCounter == 0)
  }

  it("none -> p1.active -> p1.deactivate -> p1.activate -> none") {

    var activationCounter = 0
    var deactivationCounter = 0

    val parentOwner1 = makeDynamicOwner()

    parentOwner1.activate()

    // --

    val sub = new TransferableSubscription(() => activationCounter += 1, () => deactivationCounter += 1)

    assert(activationCounter == 0)
    assert(deactivationCounter == 0)

    // --

    sub.setOwner(parentOwner1)

    assert(activationCounter == 1)
    assert(deactivationCounter == 0)

    activationCounter = 0

    // --

    parentOwner1.deactivate()

    assert(activationCounter == 0)
    assert(deactivationCounter == 1)

    deactivationCounter = 0

    // --

    parentOwner1.activate()

    assert(activationCounter == 1)
    assert(deactivationCounter == 0)

    activationCounter = 0

    // --

    sub.clearOwner()

    assert(activationCounter == 0)
    assert(deactivationCounter == 1)

    deactivationCounter = 0
  }

  it("none -> p1.active -> p2.inactive -> p3.active -> p3.deactivate -> none") {

    var activationCounter = 0
    var deactivationCounter = 0

    val parentOwner1 = makeDynamicOwner()
    val parentOwner2 = makeDynamicOwner()
    val parentOwner3 = makeDynamicOwner()

    parentOwner1.activate()
    parentOwner3.activate()

    // --

    val sub = new TransferableSubscription(() => activationCounter += 1, () => deactivationCounter += 1)

    assert(activationCounter == 0)
    assert(deactivationCounter == 0)

    // --

    sub.setOwner(parentOwner1)

    assert(activationCounter == 1)
    assert(deactivationCounter == 0)

    activationCounter = 0

    // --

    sub.setOwner(parentOwner2)

    assert(activationCounter == 0)
    assert(deactivationCounter == 1)

    deactivationCounter = 0

    // --

    sub.setOwner(parentOwner3)

    assert(activationCounter == 1)
    assert(deactivationCounter == 0)

    activationCounter = 0

    // --

    parentOwner3.deactivate()

    assert(activationCounter == 0)
    assert(deactivationCounter == 1)

    deactivationCounter = 0

    // --

    sub.clearOwner()

    assert(activationCounter == 0)
    assert(deactivationCounter == 0)
  }

  it("none -> p1.active -> p2.active -> p2.deactivate -> p3.inactive -> none") {

    var activationCounter = 0
    var deactivationCounter = 0

    val parentOwner1 = makeDynamicOwner()
    val parentOwner2 = makeDynamicOwner()
    val parentOwner3 = makeDynamicOwner()

    parentOwner1.activate()
    parentOwner2.activate()

    // --

    val sub = new TransferableSubscription(() => activationCounter += 1, () => deactivationCounter += 1)

    assert(activationCounter == 0)
    assert(deactivationCounter == 0)

    // --

    sub.setOwner(parentOwner1)

    assert(activationCounter == 1)
    assert(deactivationCounter == 0)

    activationCounter = 0

    // --

    sub.setOwner(parentOwner2)

    assert(activationCounter == 0)
    assert(deactivationCounter == 0)

    // --

    parentOwner2.deactivate()

    assert(activationCounter == 0)
    assert(deactivationCounter == 1)

    deactivationCounter = 0

    // --

    sub.setOwner(parentOwner3)

    assert(activationCounter == 0)
    assert(deactivationCounter == 0)

    // --

    sub.clearOwner()

    assert(activationCounter == 0)
    assert(deactivationCounter == 0)
  }
  it("keeps the new owner installed by a deactivation callback during clearOwner") {
    val original = makeDynamicOwner()
    val recovery = makeDynamicOwner()
    var starts = 0
    var stops = 0
    lazy val subscription: TransferableSubscription = new TransferableSubscription(
      () => starts += 1,
      () => {
        stops += 1
        if (stops == 1) subscription.setOwner(recovery)
      }
    )
    original.activate()
    subscription.setOwner(original)
    subscription.clearOwner()
    assert(subscription.hasOwner && !subscription.isCurrentOwnerActive)
    recovery.activate()
    assert(subscription.isCurrentOwnerActive && starts == 2 && stops == 1)
    subscription.clearOwner()
    assert(!subscription.hasOwner && starts == 2 && stops == 2)
  }

}
