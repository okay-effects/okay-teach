package okay.teach

import okay.calc.Units

final class LearnSuite extends munit.FunSuite:
  private def read(text: String) = Learn.from(Vector("" -> text), "a text")
  private def laws(l: Learnt) = l.book.all.map(s => s.way.lines.mkString("; "))

  test("every unit of the lexicon is a unit"):
    assertEquals(Lexicon.all.filter(k => Units.parse(k.unit).isEmpty).map(_.name), Vector.empty)

  test("a law, its letters told by the text, proved by the text's own numbers"):
    val l = read("""Work is W = F d, where F is the force and d is the distance.
      |A force of 20 N over a distance of 5 m does 100 J of work.""".stripMargin)
    assertEquals(laws(l), Vector("work = force * distance"))
    assertEquals(l.proved.map(_.name), Vector("work"))

  test("a letter means what this text says, not what is usual"):
    assertEquals(laws(read("Let p be the pressure, F the force and A the area. Then p = F / A.")),
      Vector("pressure = force / area"))
    assertEquals(laws(read("The momentum p of a body of mass m and velocity v is p = m v.")),
      Vector("momentum = mass * velocity"))

  test("Russian and Polish"):
    assertEquals(laws(read("Сила тока I, напряжение U и сопротивление R связаны: I = U / R.")),
      Vector("current = voltage / resistance"))
    assertEquals(laws(read("Ciśnienie p to siła F na pole powierzchni S: p = F / S.")),
      Vector("pressure = force / area"))

  test("a formula whose dimensions do not agree is refused, and says why"):
    val l = read("The force F, the mass m and the velocity v: F = m v.")
    assertEquals(l.book.all, Vector.empty)
    assert(l.refused.exists(_._2.contains("dimensions")), l.refused)

  test("years and pages that add up prove nothing"):
    val l = read("Net profit = gross profit - taxes. See p. 39 of the edition of 2006, first printed in 1967.")
    assertEquals(l.proved, Vector.empty)
    assertEquals(l.fits.size, 1)

  test("1 and 2 are the first and the last in a difference, and two bodies in a sum"):
    val sum = read("The momentum p of bodies of mass m and velocity v is p = m_1 v_1 + m_2 v_2.")
    assert(!laws(sum).exists(_.contains("initial")), laws(sum))
    val change = read("The voltage V changes: ΔV = V_1 - V_2.")
    assertEquals(change.book.all, Vector.empty)

  test("a text with no formula teaches nothing"):
    assertEquals(read("Kant was born in 1724 in Königsberg.").book.all, Vector.empty)

  test("what is read is written and read back the same"):
    val b = read("Work is W = F d, where F is the force and d is the distance.").book
    assertEquals(SolverText.parse(SolverText.write(b)).map(SolverText.write), Right(SolverText.write(b)))
