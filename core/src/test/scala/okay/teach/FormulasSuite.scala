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
      case Formulas.Result.Found(f, v, q, steps) =>
        assertEquals((f.name, v.name, q.value.show()), ("kinetic-energy", "energy", "3.75"))
        assertEquals(steps.size, 1)
      case other => fail(other.toString)

  test("a law solved for another variable; what is not said is asked for; no law is an answer too"):
    def answer(find: String, more: (String, String)*) = laws.answer(("find" -> find) +: more.toVector)
    answer("average-speed/time", "speed" -> "80 км/ч", "distance" -> "160 km") match
      case Formulas.Result.Found(_, _, q, _) => assertEquals(q.value.show(), "7200")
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
