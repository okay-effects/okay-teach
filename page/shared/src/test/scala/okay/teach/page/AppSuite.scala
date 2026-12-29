package okay.teach.page

import okay.business.model.{Act, Clipboard, Part, Play, Settings, Table, Ui}
import okay.business.scala3.*
import okay.teach.{Formula, Formulas, Html, Named, Place}

class AppSuite extends munit.FunSuite:
  type Page[X] = (Ui + QuestionReader + Examples + Library + Settings + Clipboard)[X]
  private val kept = scala.collection.mutable.Map.empty[String, String]
  private val texts = scala.collection.mutable.Map.empty[String, String]
  private val copied = scala.collection.mutable.Buffer.empty[String]
  private var fetched: String => Either[String, String] = _ => Left("no network")
  private val speed = Named("speed", "the speed", "m/s", Map("ru" -> "скорость"))
  private val laws = Formulas(Vector(
    Formula("average-speed", "", Vector(speed, Named("distance", "", "m"), Named("time", "", "s")), "distance / time",
      Vector(Place("https://a.b/c", "v = s / t")))))
  private var examples: Either[String, Vector[String]] = Right(Vector("36 km in 2 h, how fast?", "Why?"))
  private def play(lang: String, read: String => Either[String, Understood])(acts: Act*) =
    Play(steps(QuestionReader.by(read)(Examples.by(examples)(Library.by(fetched, h => Html.Element("body", Map.empty,
      Vector(Html.Text(h.replaceAll("<[^>]*>", "")))), texts)(keptIn(kept)(copiedTo(copied)(
      App(laws, Words(lang)).main[Page])))))), acts*)
  private def meant(vs: (String, String)*) = Right(Understood(vs.toVector, sure = true))

  override def beforeEach(context: BeforeEach): Unit = { kept.clear(); texts.clear(); copied.clear() }
  private val article = "Work\nWork is W = F d, where F is the force and d is the distance.\n" +
    "A force of 20 N over a distance of 5 m does 100 J of work."
  private val learn = Vector(Act.press("Read a book or an article"), Act.press("Read", w("en").text -> article))
  private def w(lang: String) = Words(lang)
  private def nobody = (_: String) => Left("no GPU")
  /** the parts of a screen as text, its tables' cells too */
  private def seen(parts: List[Part]): String = parts.map {
    case Part.Section(t, ps) => s"$t ${seen(ps)}"
    case t: Table[r] => t.rows.map(x => t.cells(x).map(_.text).mkString(" | ")).mkString("\n")
    case p => p.toString }.mkString("\n")

  test("a text read into solvers by name, proved by its own numbers, kept on the device"):
    val p = play("en", nobody)(learn*)
    assertEquals(p.at.map(_.title), Some("Work"), p.toString)
    val parts = seen(p.at.get.parts)
    assert(parts.contains("force, distance | work | " + w("en").proved), parts)
    assert(play("en", nobody)().at.get.parts.toString.contains(w("en").books))
    // read again it is one book still
    play("en", nobody)(learn*)
    assertEquals(okay.effects.json.Json.fromText(kept("books")).list.size, 1)
    play("en", nobody)(Act.press("Work"), Act.press(w("en").remove))
    assertEquals(okay.effects.json.Json.fromText(kept("books")).list.size, 0)

  test("a solver of the book used by hand: any of its values is found"):
    val p = play("en", nobody)((learn ++ Vector(Act.press("work"), Act.press("force"),
      Act.press("Compute", "work, J" -> "100", "distance, m" -> "5")))*)
    assertEquals(p.at.map(_.title), Some("force: 20 N"), p.toString)

  test("a question in own words about the book: always to be checked"):
    val p = play("en", _ => meant("find" -> "work/work", "force" -> "20 N", "distance" -> "5 m"))(
      (learn ++ Vector(Act.press("Ask", "Your question" -> "20 N over 5 m, the work?"), Act.press(w("en").readIt)))*)
    assertEquals(p.at.map(_.title), Some("work: 100 J"), p.toString)
    assert(p.at.get.parts.toString.contains("not sure"))

  test("a program over the book: run, refused with its reason, a value asked of the person"):
    def run(text: String) = learn ++ Vector(Act.press(w("en").program), Act.press("Run", w("en").program -> text))
    assert(play("en", nobody)(run("x <- work(force = 20 N, distance = 5 m)\ngive x / 2")*).at.get.parts.toString
      .contains("Answer: 50 J"))
    assert(play("en", nobody)(run("x <- work(force = 20 kg, distance = 5 m)")*).at.get.parts.toString.contains("kg"))
    val asked = play("en", nobody)((run("x <- work(force = ask, distance = 5 m)\ngive x") :+
      Act.press("Compute", "force, N" -> "3"))*)
    assert(asked.at.get.parts.toString.contains("Answer: 15 J"), asked.toString)

  private val find = learn :+ Act.press("Ask", "Your question" -> "a force of 20 N")
  test("a question finds the passages of the text and the solvers it is about, which then compute"):
    val p = play("en", nobody)(find*)
    assertEquals(p.at.map(_.title), Some("a force of 20 N"), p.toString)
    val parts = seen(p.at.get.parts)
    assert(parts.contains("«A force of 20 N over a distance of 5 m does 100 J of work.»"), parts)
    assert(parts.contains("force, distance | work"), parts)
    // what is missing is looked for in the text as well
    val hand = play("en", nobody)((find ++ Vector(Act.press("work"), Act.press("work")))*)
    assert(seen(hand.at.get.parts).contains("distance: 5 m"), hand.toString)
    // the 20 N of the question stands in its place already
    val done = play("en", nobody)((find ++ Vector(Act.press("work"), Act.press("work"),
      Act.press("Compute", "distance, m" -> "5")))*)
    assertEquals(done.at.map(_.title), Some("work: 100 J"), done.toString)
    play("en", nobody)((find ++ Vector(Act.press(w("en").forModel), Act.press("Copy")))*)
    assert(copied.last.contains("work(work: J") && copied.last.contains("does 100 J") &&
      copied.last.endsWith("a force of 20 N"), copied.toString)

  test("the text is kept beside its solvers and goes with them; a book kept without one still opens"):
    play("en", nobody)(learn*)
    assertEquals(texts.size, 1)
    assertEquals(play("en", nobody)(Act.press("Work"), Act.press("Ask", "Your question" -> "force"))
      .at.map(_.title), Some("force"))
    val text = texts.toMap
    texts.clear()
    val old = play("en", nobody)(Act.press("Work"))
    assertEquals(old.at.map(_.title), Some("Work"))
    // with no text to search the question goes to the model at once
    assert(play("en", nobody)(Act.press("Work"), Act.press("Ask", "Your question" -> "force")).at.get.parts.toString
      .contains("no GPU"))
    texts ++= text
    play("en", nobody)(Act.press("Work"), Act.press(w("en").remove))
    assertEquals(texts.size, 0)

  test("a program searches the text of the book"):
    val p = play("en", nobody)((learn ++ Vector(Act.press(w("en").program), Act.press("Run", w("en").program ->
      "find \"force of 20 N\"\nx <- work(force = 20 N, distance = 5 m)\ngive x")))*)
    assert(p.at.get.parts.toString.contains("does 100 J") && p.at.get.parts.toString.contains("Answer: 100 J"),
      p.toString)

  test("the card for a language model, copied"):
    play("en", nobody)((learn ++ Vector(Act.press(w("en").forModel), Act.press("Copy")))*)
    assert(copied.head.contains("work(work: J, force: N, distance: m)"), copied.toString)

  test("a link: Wikipedia by the address any page may read; what cannot be read says why"):
    assertEquals(Library.source("https://en.m.wikipedia.org/wiki/Ohm%27s_law#History"),
      "https://en.wikipedia.org/api/rest_v1/page/html/Ohm%27s_law")
    assertEquals(Library.source("https://en.wikibooks.org/wiki/Physics_Study_Guide/Energy"),
      "https://en.wikibooks.org/api/rest_v1/page/html/Physics_Study_Guide%2FEnergy")
    assertEquals(Library.source("https://a.b/c"), "https://a.b/c")
    def of(link: String) = play("en", nobody)(Act.press("Read a book or an article"),
      Act.press("Read", w("en").link -> link)).at.get
    assert(of("https://a.b/c").parts.toString.contains("no network"))
    fetched = _ => Right(s"<html><p>$article</p></html>")
    assert(seen(of("https://a.b/c").parts).contains(w("en").proved))
    fetched = _ => Right("%PDF-1.7")
    assert(of("https://a.b/c.pdf").parts.toString.contains("PDF"))
    fetched = _ => Left("no network")

  test("a text with no formula, and a book in the language itself, sound or not"):
    def of(text: String) = play("en", nobody)(Act.press("Read a book or an article"),
      Act.press("Read", w("en").text -> text)).at.get
    assert(of("Kant was born in Königsberg.").parts.toString.contains(w("en").onlyText))
    assert(of("...").parts.toString.contains("no formula"))
    val solver = "solver speed: how fast\n  v: m/s, the speed\n  d: m, the way\n  t: s, the time\n  by formula v = "
    assertEquals(of(solver + "d / t").title, "speed")
    assert(of(solver + "d * t").parts.toString.contains("not in the language"))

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
    play("en", q => { seen = q; meant("find" -> "none") })(
      Act.press("Ask", "Your question" -> " 36 km\nin 2 h,\n\nhow fast? "))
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
