package okay.teach

import okay.frames.Laws
import okay.llm.Llm
import okay.scala3.*

class QuizSuite extends munit.FunSuite:
  private val speed = Named("speed", "the speed", "m/s")
  private val laws = Formulas(Vector(
    Formula("kinetic-energy", "", Vector(Named("energy", "the energy", "J"), Named("mass", "the mass", "kg"), speed),
      "1/2 * mass * speed^2")))
  private val law = laws.laws.head
  private val drawn = Quiz.Drawn(law, law.vars.head, Vector(law.vars(1) -> "1200 kg", speed -> "90 km/h"),
    Vector.empty)

  test("a question's label is what code finds in it; one that lacks a value, or has another in its place, is refused"):
    val ok = "Машина 1200 кг едет 90 км/ч, какая у неё энергия?"
    val meant = Vector("find" -> "kinetic-energy/energy", "mass" -> "1200 кг", "speed" -> "90 км/ч")
    assertEquals(Quiz.meant(laws, drawn, ok), Right(meant))
    assertEquals(Laws.reach(laws.spec("f").domain.space)(Map.empty, ok, meant), None)
    assert(Quiz.meant(laws, drawn, "Машина едет 90 км/ч, какая у неё энергия?").isLeft)
    val left = drawn.copy(given_ = drawn.given_.take(1), left = Vector(speed))
    assertEquals(Quiz.meant(laws, left, "Энергия машины 1200 кг?").map(_.last), Right("speed" -> "not said"))
    assert(Quiz.meant(laws, left, "Энергия машины 1200 кг на 50 км/ч?").isLeft)

  test("what is drawn is of the right units, the same for a seed; some lack a value"):
    val ds = Quiz.draw(law, law.vars.head, 9, 7)
    assertEquals(ds, Quiz.draw(law, law.vars.head, 9, 7))
    assert(ds.exists(_.left.nonEmpty) && ds.exists(_.left.isEmpty))
    for d <- ds; (v, x) <- d.given_ do
      assertEquals(DomainSpec.options(HoleSpec("a", HoleKind.Quantity(v.unit)), Map.empty, x), Vector(x))

  test("a model's lines are matched to what was drawn by their numbers"):
    val reply = "1. A 1200 kg car at 90 km/h, its energy?\n3. nothing\n"
    val w = run(Llm.fake(_ => reply)(Quiz.write[Llm](laws, Vector(drawn, drawn, drawn), "en", 1)))
    assertEquals((w.kept.size, w.refused.size), (1, 1))

  test("a question of no law is kept only when none answers it: code finds who could, the model reads it again"):
    var asked = Vector.empty[String]
    val w = run(Llm.fake { text =>
      asked :+= text
      if text.contains("Write 3 messages") then "1. A 2 kg ball at 5 m/s, its energy?\n2. A 2 kg ball, its price?\n3. Why?"
      else if text.contains("price") then "0" else "1" }(Quiz.others[Llm](laws, 3, "en", 1)))
    // three kinds of the same three texts
    assertEquals(w.kept.map(_.text).distinct, Vector("A 2 kg ball, its price?", "Why?"))
    assertEquals(w.refused.map(_._1).distinct, Vector("A 2 kg ball at 5 m/s, its energy?"))
    assert(!asked.exists(t => t.contains("A message:") && t.contains("Why?")))
