package okay.teach.sources

import java.time.LocalDate

class JudgeSuite extends munit.FunSuite:
  private def source(url: String, text: String) =
    Source(url, "t", LocalDate.of(2026, 12, 28), Vector(Passage("Energy", text)))
  private val book = source("https://book.org/1",
      "The kinetic energy is KE = (1)/(2) mv^(2) .\nA 30.0-kg package " +
    "moves at 0.500 m/s. What is its kinetic energy?\nKE = 3.75 kg ⋅ m^(2) /s^(2) = 3.75 J.\n" +
    "A car has 2.50 × 10^(3) kg.")
  private val blog = source("https://blog.net/a", "Energy of motion: E = 0.5 * M * V^2, and p = F/A.")
  private val out = Slot("energy", "the kinetic energy", "J")
  private val in = Vector(Slot("mass", "the mass", "kg"), Slot("speed", "the speed", "m/s"))
  private val law = FoundLaw("kinetic-energy", "", out, in, "(1)/(2) * mass * speed^(2)",
    At(0, 0, "KE = (1)/(2) mv^(2)"))
  private val example = FoundExample("kinetic-energy", Vector("mass" -> "30.0 kg", "speed" -> "0.500 m/s"), "energy",
    "3.75 J", "= 3.75 J", At(0, 0, "A 30.0-kg package moves at 0.500 m/s."))
  private def refused(l: FoundLaw) = Judge.sound(l, Vector(book, blog)).left.getOrElse("it stands")

  test("a law is refused for words that are not there, dimensions that do not fit, a constant of the model's own"):
    assert(Judge.sound(law, Vector(book)).isRight)
    assert(refused(law.copy(at = At(0, 0, "KE = mv^(2)/3"))).contains("not in the passage"))
    assert(refused(law.copy(formula = "(1)/(2) * mass * speed")).contains("on the right"))
    assert(refused(law.copy(formula = "0.6 * mass * speed^2")).contains("constant"))
    assert(refused(law.copy(formula = "0.5 * mass")).contains("not in the formula"))

  test("a law stands by an example that comes out as printed; alone it is unproved; a wrong one is told"):
    val judged = Judge(Vector(book), Vector(law), Vector(example))
    assertEquals(judged.laws.map(_.examples.size), Vector(1))
    assertEquals(Judge(Vector(book), Vector(law), Vector.empty).unproved.size, 1)
    // half of it lost: the dimensions fit, and the example does not come out
    val wrong = Judge(Vector(book), Vector(law.copy(formula = "mass * speed^2")), Vector(example))
    assertEquals((wrong.laws.size, wrong.unproved.size), (0, 1))
    assert(wrong.refused.head._2.contains("the source says 3.75 J"), wrong.refused)
    // numbers the passage does not write
    val made = Judge(Vector(book), Vector(law),
      Vector(example.copy(given_ = Vector("mass" -> "31 kg", "speed" ->
        "1 m/s"))))
    assert(made.refused.head._2.contains("not in the passage"), made.refused)

  test("a law stands by two sites under other letters; two pages of one site are one witness"):
    val other = FoundLaw("motion-energy", "", Slot("e", "", "J"), Vector(Slot("v", "", "m/s"), Slot("m", "", "kg")),
      "0.5 * m * v^2", At(1, 0, "E = 0.5 * M * V^2"))
    val two = Judge(Vector(book, blog), Vector(law, other), Vector.empty)
    assertEquals(two.laws.map(l => (l.witnesses.size, l.sites)), Vector((2, 2)))
    val one = Judge(Vector(book, blog.copy(url = "https://www.book.org/2")), Vector(law, other), Vector.empty)
    assertEquals((one.laws.size, one.unproved.size), (0, 1))

  test("quantities as books print them, with their figures"):
    def q(s: String) = Judge.quantity(s).map((q, f) => (q.value.toString, f))
    assertEquals(q("2.50 × 10^(3) kg"), Some(("2500", 3)))
    assertEquals(q("0.500 m/s"), Some(("1/2", 3)))
    assertEquals(q("3.75 kg ⋅ m^(2) /s^(2)"), Some(("15/4", 3)))
    assertEquals(q("1,200 J"), Some(("1200", 2)))
    assertEquals(q("18%"), Some(("9/50", 2)))
    assertEquals(q("nothing"), None)
    assertEquals(q("80 kilometres per hour"), Some(("200/9", 1)))
    assertEquals(q("15 metres per second"), Some(("15", 2)))
    assertEquals(q("4 hours"), Some(("14400", 1)))
    assertEquals(Judge.quantity("180º").get._1.value.toBigDecimal.toDouble, math.Pi, 1e-9)

  test("names with hyphens become names of a formula; a question said in two sentences of a passage"):
    val l = Judge.tidy(FoundLaw("net-work", "", Slot("net-work", "", "J"),
      Vector(Slot("net-force", "", "N"), Slot("force", "", "N"), Slot("distance moved", "", "m")),
      "(net-force - force) * distance moved", At(0, 0, "")))
    assertEquals((l.out.name, l.in.map(_.name), l.formula),
      ("net_work", Vector("net_force", "force", "distance_moved"), "(net_force - force) * distance_moved"))
    val p = book.passages.head
    assert(p.says("A 30.0-kg package moves at 0.500 m/s. A car has 2.50 × 10^(3) kg."))
    assert(!p.says("A 30.0-kg package moves at 0.500 m/s. A car has 3 kg."))
    assert(Finder.states("speed is distance divided by time") && !Finder.states("a body of 3 kg"))

  test("a law solved for another of its variables is the same law; other laws are not"):
    def l(out: Slot, in: Vector[Slot], f: String) = Judge.sound(FoundLaw("x", "", out, in, f,
      At(0, 0, "P = F/A, 2")), Vector(source("https://a.b/", "P = F/A, 2 of it"))).fold(w => fail(w), identity)
    val (p, f, a) = (Slot("p", "", "Pa"), Slot("f", "", "N"), Slot("a", "", "m^2"))
    val pressure = l(p, Vector(f, a), "f / a")
    assert(Judge.same(pressure, l(Slot("force", "", "N"),
      Vector(Slot("s", "", "m^2"), Slot("q", "", "N/m^2")),
        "s * q")))
    assert(Judge.same(l(a, Vector(f, p), "f / p"), pressure))
    assert(!Judge.same(pressure, l(p, Vector(f, a), "2 * f / a")))
    val round = FoundLaw("round", "", a, Vector(Slot("pitch", "", "m")), "pi * pitch^2", At(0, 0, "A = π r^2"))
    assert(Judge.sound(round, Vector(source("https://a.b/", "A = π r^2"))).isRight)
    assert(Judge.sound(round.copy(at = At(0, 0, "A = r^2")), Vector(source("https://a.b/", "A = r^2"))).isLeft)

  test("a sum of energies is no witness of another sum of energies; what an example before gave may be used"):
    val j = Vector(Slot("b", "", "J"), Slot("c", "", "J"))
    def sum(name: String, at: Int) = FoundLaw(name, "", Slot("a", "", "J"), j, "b + c", At(at, 0, "energy"))
    val two = Vector(book.copy(passages = Vector(Passage("", "energy"))),
      blog.copy(passages = Vector(Passage("", "energy"))))
    assertEquals(Judge(two, Vector(sum("work", 0), sum("total-energy", 1)), Vector.empty).laws.size, 0)
    assertEquals(Judge(two, Vector(sum("total-energy", 0), sum("total-energy-2", 1)), Vector.empty).laws.size, 1)
    val next = book.copy(passages = Vector(Passage("", "The speed is 0.500 m/s. KE = (1)/(2) mv^(2)"),
      Passage("", "What is the energy of 30.0 kg? It is 3.75 J")))
    val x = example.copy(at = At(0, 1, "What is the energy of 30.0 kg?"), said = "3.75 J")
    assertEquals(Judge(Vector(next), Vector(law), Vector(x)).laws.size, 1)

  test("replies are kept: the same question is not asked twice; another one is"):
    import okay.llm.{Ask, Llm, Programs, Timing}
    import okay.scala3.*
    var asked = 0
    val model = new Llm.Backend:
      def name = "m"
      def count(ask: Ask) = 1
      def start(ask: Ask) = { asked += 1; val it = Iterator("one ", "two"); new Llm.Generation {
        def next() = it.nextOption()
        def text = "one two"; def timing = Timing(1, 1, 2, 1); def byStop = true; def close() = () } }
    val kept = Kept(model, java.nio.file.Files.createTempDirectory("kept"))
    def say(t: String) = run(Llm.on(kept)(Llm.complete[Llm](Programs.user(t)))).reply.content
    assertEquals(Vector("a", "a", "b").map(say), Vector.fill(3)("one two"))
    assertEquals(asked, 2)
