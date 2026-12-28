package okay.teach.sources

import okay.teach.{Formula, Formulas, Named}

class NamesSuite extends munit.FunSuite:
  private val laws = Vector(
    Formula("speed", "", Vector(Named("v", "speed", "m/s"), Named("s", "way", "m")), "s"),
    Formula("force", "", Vector(Named("f", "force", "N")), "1"))

  test("the names go to their variables; a line lacking, or two alike in one law, is refused"):
    val done = Names.named(laws, "ru", "1. скорость\n2. путь.\n3. сила\n")
    assertEquals(done.map(_.flatMap(f => f.vars.map(Formulas.label(f, _, "ru")))),
      Right(Vector("скорость", "путь", "сила")))
    assert(Names.named(laws, "ru", "1. скорость\n3. сила").isLeft)
    assert(Names.named(laws, "ru", "1. путь\n2. путь\n3. сила").isLeft)
