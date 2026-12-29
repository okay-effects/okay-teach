package okay.teach

import okay.calc.{Expr, Quantity}
import okay.llm.Llm
import okay.scala3.*
import okay.teach.Place

class SolversSuite extends munit.FunSuite:
  private val text = """solver speed: how fast, from the way and the time
                       |  v: m/s, the speed | ru скорость
                       |  distance: m, the way gone
                       |  time: s, how long it took
                       |  by formula v = distance / time
                       |  read "v = d / t" from https://a.b/c
                       |  proved "36 km in 2 h is 5 m/s"
                       |
                       |solver kinetic_energy: the energy of motion
                       |  energy: J
                       |  mass: kg
                       |  velocity: m/s
                       |  by formula energy = 1/2 * mass * velocity^2
                       |
                       |solver potential_energy
                       |  energy: J
                       |  mass: kg
                       |  gravity: m/s^2 = 9.81 m/s^2, the pull of the Earth
                       |  height: m
                       |  by formula energy = mass * gravity * height
                       |
                       |solver lost_energy: what a braking body loses
                       |  lost: J
                       |  mass: kg
                       |  before: m/s
                       |  after: m/s
                       |  by plan
                       |    a <- kinetic_energy(mass = mass, velocity = before)
                       |    b <- kinetic_energy(mass = mass, velocity = after)
                       |    give a - b
                       |""".stripMargin
  private val book = SolverText.parse(text).fold(w => fail(w), identity)
  private def runs(program: String, person: Named => Option[Quantity] = _ => None): Either[String, String] =
    Program.parse(program).flatMap(p => p.check(book).flatMap(_ =>
      run(Solve.by[Solve, Pure, Either[String, (Option[Quantity], Vector[String])]](book, v => pure(person(v)))(
        p.run[Solve](Map.empty))).map(_._1.fold("nothing")(Amount.show))))

  test("the language read, written and read again is the same book"):
    assertEquals(SolverText.parse(SolverText.write(book)), Right(book))
    assertEquals(book.all.head.values.head.in, Map("ru" -> "скорость"))
    assertEquals(book.all.head.read, Vector(Place("https://a.b/c", "v = d / t")))

  test("one solver, every direction: the value left out comes back"):
    assertEquals(runs("x <- speed(distance = 36 km, time = 2 h)\ngive x"), Right("5 m/s"))
    assertEquals(runs("x <- speed(v = 72 km/h, distance = 1 km)\ngive x"), Right("50 s"))
    assertEquals(runs("x <- kinetic_energy(energy = 240 kJ, mass = 1200 kg)\ngive x"), Right("20 m/s"))

  test("a solver by plan performs others, and is performed as any"):
    val program = "l <- lost_energy(mass = 1200 kg, before = 72 km/h, after = 10 m/s)\n" +
      "h <- potential_energy(energy = l, mass = 1200 kg)\ngive h"
    assertEquals(runs(program), Right("15.2905 m"))

  test("a usual value is taken when unsaid, found when it is the one left out"):
    assertEquals(runs("e <- potential_energy(mass = 2 kg, height = 10 m)\ngive e"), Right("196.2 J"))
    assertEquals(runs("g <- potential_energy(energy = 32 J, mass = 2 kg, height = 10 m)\ngive g"), Right("1.6 m/s^2"))

  test("what nobody said is asked of a person: an operation as the others"):
    val p = "x <- speed(distance = 100 m, time = ask)\ngive x"
    assertEquals(runs(p, v => Option.when(v.name == "time")(Quantity.parse("20 s").get)), Right("5 m/s"))
    assert(runs(p).left.exists(_.contains("nobody said time")))

  test("refused before anything runs, the line and the reason told"):
    def no(p: String, why: String) = assert(runs(p).left.exists(_.contains(why)), runs(p).toString)
    no("x <- power(work = 5 J)\ngive x", "no solver 'power' here; there are: speed")
    no("x <- speed(distance = 5 kg, time = 2 s)\ngive x", "distance is in m, and 5 kg is in kg")
    no("x <- speed(distance = 5 m)\ngive x", "still without v, time")
    no("x <- speed(way = 5 m, time = 2 s)\ngive x", "no value 'way'")
    no("x <- speed(distance = y, time = 2 s)\ngive x", "y")
    no("x = 5 m + 2 s\ngive x", "adds")
    no("find the speed", "was expected")

  test("a book is checked when it is read: a formula's dimensions, a plan's, a plan that never ends"):
    def bad(t: String, why: String) =
      assert(SolverText.parse(t).left.exists(_.contains(why)), SolverText.parse(t).toString)
    bad("solver s\n  v: m/s\n  d: m\n  by formula v = d", "on the left")
    bad("solver s\n  v: m/s\n  d: m\n  by plan\n    give d", "the plan gives m")
    bad("solver s\n  v: m\n  d: m\n  by plan\n    x <- s(d = d)\n    give x", "performs itself")
    bad("solver s\n  v: m/s\n  by magic v", "no kind 'magic'")
    bad("solver s\n  e: J\n  m: kg\n  by formula e = m", "own name")
    bad("solver s\n  v: smoots\n  by formula v = 1", "smoots")

  test("the language grows by a kind: a table, performed by the same programs"):
    final case class ByTable(rows: Vector[(String, String)]) extends Way:
      def kind = "table"
      def lines = rows.map((a, b) => s"$a -> $b")
      def check(s: Solver, book: Solvers) = Right(())
      def finds(s: Solver, given_ : Set[String]) = s.leftOut(given_)
      def answer[R[_]](s: Solver, args: Map[String, Quantity])(using In[Solve, R]): Solve.Answer ! R =
        pure(rows.find((a, _) => Quantity.parse(a).exists(args.values.toSet)).flatMap(r => Quantity.parse(r._2))
          .map(Solved(s.values.head, _, Vector.empty)).toRight("not in the table"))
    val table = Kind("table", (_, ls) => Right(ByTable(ls.map(_.split(" -> ")).map(a => (a(0), a(1))))))
    val grown = SolverText(SolverText.kinds :+ table).parse(
      "solver fare\n  price: 1\n  distance: m\n  by table\n    10 km -> 4\n    20 km -> 7\n")
      .fold(w => fail(w), identity)
    val p = Program.parse("a <- fare(distance = 10 km)\nb <- fare(distance = 20 km)\ngive a + b").toOption.get
    assertEquals(Solve.alone(grown)(p.run[Solve](Map.empty)).map(_._1.map(Amount.show)), Right(Some("11")))

  test("numbers with units inside an expression; a digit of a name is no number"):
    assertEquals(Program.expr("v2 - 36 km/h").map(_.vars), Right(Vector("v2")))
    assertEquals(runs("x = 20% * 50 kg\ngive x"), Right("10 kg"))
    assertEquals(Program.expr("2 * a"), Expr.parse("2 * a"))

  test("a model is the program: its solvers performed, a refused line mended, the values put after its lines"):
    var asked = Vector.empty[String]
    val replies = Iterator("a <- kinetic_energy(mass = 2 kg)", "a <- kinetic_energy(mass = 2 kg, velocity = 3 m/s)",
      "give a")
    type Both[X] = (Llm + Solve)[X]
    val program = ModelProgram.solve[Both](book, "the energy of 2 kg at 3 m/s?")
    val done = run(Solve.by[Solve, Pure, ModelProgram.Performed](book, _ => pure(None))(
      Llm.fake[Both, Solve, ModelProgram.Performed] { t => asked :+= t; replies.next() }(program)))
    assertEquals(done.answer.map(Amount.show), Right("9 J"))
    assertEquals(done.lines.head, "a <- kinetic_energy(mass = 2 kg, velocity = 3 m/s)   # 9 J")
    assert(asked(1).contains("still without energy, velocity"), asked(1))
    assert(!ModelProgram.card(book).contains("1/2"), "a model is shown no formula")
