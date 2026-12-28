package okay.teach

import okay.frames.Laws

class FormulasSuite extends munit.FunSuite:
  private val mass = Named("mass", "the mass", "kg")
  private val speed = Named("speed", "the speed", "m/s")
  private val laws = Formulas(Vector(
    Formula("kinetic-energy", "", Vector(Named("energy", "", "J"), mass, speed), "1/2 * mass * speed^2"),
    Formula("average-speed", "", Vector(speed, Named("distance", "", "m"), Named("time", "", "s")), "distance / time"),
    Formula("pressure", "", Vector(Named("pressure", "", "Pa"), Named("force", "", "N"), Named("area", "", "m^2")),
      "force / area")))
  private val spec = laws.spec("formulas")
  private val space = spec.domain.space

  test("a question into its meaning, its values offered by their dimension, computed by the law"):
    val text = "Ящик 30 кг скользит со скоростью 0,5 м/с. Какая у него энергия?"
    val meant = Vector("find" -> "kinetic-energy/energy", "mass" -> "30 кг", "speed" -> "0,5 м/с")
    assertEquals(Laws.reach(space)(Map.empty, text, meant), None)
    assertEquals(DomainSpec.options(spec.holes.find(_.key == "mass").get, Map.empty, text), Vector("not said", "30 кг"))
    laws.answer(meant) match
      case Formulas.Result.Found(f, v, q, steps, _) =>
        assertEquals((f.name, v.name, q.value.show()), ("kinetic-energy", "energy", "3.75"))
        assertEquals(steps.size, 1)
      case other => fail(other.toString)

  test("a law solved for another variable; what is not said is asked for; no law is an answer too"):
    def answer(find: String, more: (String, String)*) = laws.answer(("find" -> find) +: more.toVector)
    answer("average-speed/time", "speed" -> "80 км/ч", "distance" -> "160 km") match
      case Formulas.Result.Found(_, _, q, _, _) => assertEquals(q.value.show(), "7200")
      case other => fail(other.toString)
    answer("pressure/pressure", "force" -> "200 N", "area" -> "not said") match
      case Formulas.Result.Missing(_, _, vs) => assertEquals(vs.map(_.name), Vector("area"))
      case other => fail(other.toString)
    assertEquals(answer("none"), Formulas.Result.NoLaw)

  test("a spec of laws is data: it reads back; every find has its line"):
    assertEquals(DomainSpec.fromJson(DomainSpec.toJson(spec)), Right(spec))
    assertEquals(DomainSpec.line(spec, "find", "average-speed/time"), "find: time from speed, distance")
    assertEquals(laws.finds.size, 9)
    assertEquals(Formulas.fromJson(Formulas.toJson(laws.laws)), laws.laws)

  test("letters are said by what they mean; two laws may differ in the end only by their givens"):
    val fall = Formulas(Vector(Formula("fall", "", Vector(Named("v", "final speed (at the ground)", "m/s"),
      Named("v_0", "initial speed", "m/s"), Named("h", "height", "m"), Named("g", "gravity", "m/s^2")),
      "sqrt(v_0^2 + 2 * g * h)")))
    val spec = fall.spec("fall")
    assertEquals(DomainSpec.line(spec, "find", "fall/v"), "find: final speed from initial speed, height, gravity")
    assertEquals(spec.holes.map(_.key), Vector("find", "final speed", "initial speed", "height", "gravity"))
    val m = Vector("find" -> "fall/v", "initial speed" -> "0 m/s", "height" -> "20 m", "gravity" -> "9.8 m/s^2")
    assert(fall.answer(m).toString.contains("Found"), fall.answer(m).toString)
    fall.answer(m.dropRight(1) :+ ("gravity" -> "not said")) match
      case Formulas.Result.Found(_, _, q, _, taken) =>
        assertEquals((q.value.toBigDecimal.toDouble * 100).round, 1981L)
        assertEquals(taken.map(_.name), Vector("g"))
      case other => fail(other.toString)

  test("every quantity said has a place: only what takes them all is offered, and a value with one place is no choice"):
    val laws = Formulas(Vector(
      Formula("kinetic", "", Vector(Named("energy", "", "J"), Named("mass", "", "kg"), Named("speed", "", "m/s")),
        "1 / 2 * mass * speed^2"),
      Formula("change", "", Vector(Named("work", "", "J"), Named("mass", "", "kg"), Named("last_speed", "", "m/s"),
        Named("first_speed", "", "m/s")), "1 / 2 * mass * last_speed^2 - 1 / 2 * mass * first_speed^2")))
    val space = laws.spec("x").domain.space
    def options(text: String, chosen: (String, String)*) =
      space.next(Map.empty, text, chosen.toVector.map(okay.frames.Choice(_, _))).get.options
    val one = "a car of 1200 kg at 72 km/h, its energy?"
    assertEquals(options(one, "find" -> "kinetic/energy"), Vector("1200 kg"))
    assertEquals(options(one, "find" -> "kinetic/energy", "mass" -> "1200 kg"), Vector("72 km/h"))
    assert(!options(one).contains("kinetic/mass"))
    assert(options(one).contains(Formulas.none))
    // two of one kind: which is which is the reader's to choose, and a quantity goes to one place
    val two = "2 kg from 3 m/s to 5 m/s"
    assertEquals(options(two), Vector("change/work", Formulas.none))
    assertEquals(options(two, "find" -> "change/work", "mass" -> "2 kg"), Vector("3 m/s", "5 m/s"))
    assertEquals(options(two, "find" -> "change/work", "mass" -> "2 kg", "last speed" -> "5 m/s"), Vector("3 m/s"))
    // one speed of two: said or not said stays open
    assertEquals(options("2 kg, 5 m/s", "find" -> "change/work", "mass" -> "2 kg"), Vector("not said", "5 m/s"))
    // a number told in passing has no place anywhere: all is offered
    assertEquals(options("after 3 h a car of 1200 kg at 72 km/h").size, laws.finds.size + 1)
