package okay.teach.page

import okay.business.model.{Act, Play, Ui}
import okay.business.scala3.*
import okay.teach.{Formula, Formulas, Named, Place}

class AppSuite extends munit.FunSuite:
  type Page[X] = (Ui + QuestionReader + Examples)[X]
  private val speed = Named("speed", "the speed", "m/s", Map("ru" -> "скорость"))
  private val laws = Formulas(Vector(
    Formula("average-speed", "", Vector(speed, Named("distance", "", "m"), Named("time", "", "s")), "distance / time",
      Vector(Place("https://a.b/c", "v = s / t")))))
  private var examples: Either[String, Vector[String]] = Right(Vector("36 km in 2 h, how fast?", "Why?"))
  private def play(lang: String, read: String => Either[String, Understood])(acts: Act*) =
    Play(steps(QuestionReader.by(read)(Examples.by(examples)(App(laws, Words(lang)).main[Page]))), acts*)
  private def meant(vs: (String, String)*) = Right(Understood(vs.toVector, sure = true))

  test("a question answered, how it was understood and where the law was read beside it"):
    val p = play("ru", _ => meant("find" -> "average-speed/speed", "distance" -> "36 км", "time" -> "2 ч"))(
      Act.press("Спросить", "Ваш вопрос" -> "Проехал 36 км за 2 ч, скорость?"))
    assertEquals(p.at.map(_.title), Some("скорость: 5 м/с (18 км/ч)"), p.toString)
    val parts = p.at.get.parts.toString
    assert(parts.contains("https://a.b/c"))
    assert(parts.contains("скорость = distance / time") && parts.contains("= 36 км / 2 ч"), parts)

  test("what was not said is asked for: a bare number is in the unit shown, a wrong unit is refused"):
    val read = (_: String) => meant("find" -> "average-speed/time", "speed" -> "10 m/s", "distance" -> "not said")
    val ask = Act.press("Ask", "Your question" -> "how long at 10 m/s?")
    assertEquals(play("en", read)(ask).at.map(_.title), Some("What is still needed"))
    assertEquals(play("en", read)(ask, Act.press("Compute", "distance, m" -> "50")).at.map(_.title), Some("time: 5 s"))
    assertEquals(play("en", read)(ask, Act.press("Compute", "distance, m" -> "3 km")).at.map(_.title),
      Some("time: 300 s (5 min)"))
    assert(play("en", read)(ask, Act.press("Compute", "distance, m" -> "3 kg")).problems.nonEmpty)

  test("a question on several lines is read as one"):
    var seen = ""
    play("en", q => { seen = q; meant("find" -> "none") })(Act.press("Ask", "Your question" -> " 36 km\nin 2 h,\n\nhow fast? "))
    assertEquals(seen, "36 km in 2 h, how fast?")

  test("no model: the same chosen from the list; a question of no law says so"):
    val none = play("en", _ => Left("no GPU"))(Act.press("Ask", "Your question" -> "x"))
    assert(none.at.get.parts.toString.contains("no GPU"))
    val byHand = play("en", _ => Left("no GPU"))(Act.press("Choose what to compute"), Act.press("speed"),
      Act.press("Compute", "distance, m" -> "100", "time, s" -> "20"))
    assertEquals(byHand.at.map(_.title), Some("speed: 5 m/s (18 km/h)"), byHand.toString)
    val other = play("en", _ => meant("find" -> "none"))(Act.press("Ask", "Your question" -> "hello"))
    assert(other.at.get.parts.toString.contains("None of the formulas"))

  test("an unsure reading is shown, and to be checked"):
    val law = Vector("find" -> "average-speed/speed")
    val p = play("en", _ => Right(Understood(law ++ Vector("distance" -> "36 km", "time" -> "2 h"), sure = false)))(
      Act.press("Ask", "Your question" -> "?"))
    assert(p.at.get.parts.toString.contains("not sure"))

  test("the examples: loaded on a press, each solved by its button, and back to them"):
    val read = (q: String) => if q.startsWith("36") then
      meant("find" -> "average-speed/speed", "distance" -> "36 km", "time" -> "2 h") else meant("find" -> "none")
    val open = Act.press("Example questions")
    assert(play("en", read)(open).at.get.parts.nonEmpty)
    val solved = play("en", read)(open, Act.press("Solve"))
    assertEquals(solved.at.map(_.title), Some("speed: 5 m/s (18 km/h)"), solved.toString)
    assert(solved.at.get.parts.toString.contains("36 km in 2 h, how fast?"))
    assertEquals(play("en", read)(open, Act.press("Solve"), Act.press("More examples")).at.map(_.title),
      Some("Example questions"))
    examples = Left("HTTP 404")
    assert(play("en", read)(open).at.get.parts.toString.contains("HTTP 404"))
