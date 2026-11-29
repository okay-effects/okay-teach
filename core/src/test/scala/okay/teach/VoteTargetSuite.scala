package okay.teach

class VoteTargetSuite extends munit.FunSuite:
  test("the label half, the votes the rest in proportion"):
    val t = Vote.target("a", Vector((Some("a"), Some("b")), (Some("b"), Some("a")), (Some("a"), None)))
    val m = t.toMap
    assertEqualsDouble(m("a"), 0.5 + 0.5 * 5 / 8, 1e-9)
    assertEqualsDouble(m("b"), 0.5 * 3 / 8, 1e-9)
    assertEqualsDouble(t.map(_._2).sum, 1.0, 1e-9)

  test("no reading: the label alone"):
    assertEquals(Vote.target("a", Vector((None, None))), Vector("a" -> 1.0))

  test("draw follows the shares"):
    val t = Vector("a" -> 0.75, "b" -> 0.25)
    assertEquals(Vote.draw(t, 0.0), "a"); assertEquals(Vote.draw(t, 0.74), "a")
    assertEquals(Vote.draw(t, 0.76), "b"); assertEquals(Vote.draw(t, 0.9999), "b")
