package okay.teach

import okay.calc.Quantity
import okay.llm.Llm
import okay.scala3.*

class ShelfSuite extends munit.FunSuite:
  private val text = Vector(
    "Density" -> ("Density is mass per volume: density = mass / volume.\nThe density of water is 1000 kg/m^3, " +
      "and that of iron is 7870 kg/m^3."),
    "Speed" -> "The speed of a body is v = d / t.\nLight goes at 299792458 m/s! Nothing is faster.",
    "Сопротивление" -> "Сопротивление проводника зависит от материала.\nПри нагревании сопротивления растут.",
    "Archimedes" -> "He was born in Syracuse. A tyrant asked him whether a crown was of pure gold.")
  private val book = SolverText.parse("""solver density: how heavy a volume is
    |  density: kg/m^3, the density | ru плотность
    |  mass: kg, the mass | ru масса
    |  volume: m^3, the volume | ru объём
    |  by formula density = mass / volume
    |  read "density = mass / volume" from here
    |solver speed: how fast
    |  speed: m/s, the speed | ru скорость
    |  way: m, the way gone | ru путь
    |  time: s, the time | ru время
    |  by formula speed = way / time
    |  read "v = d / t" from here
    |""".stripMargin).fold(sys.error, identity)
  private val shelf = Shelf(book, text)

  test("a passage is found by its words, in any of their forms, with its nearest sentence"):
    assertEquals(shelf.find("who asked about the crown of gold?", 3).head.heading, "Archimedes")
    assert(shelf.find("who asked about the crown of gold?", 3).head.sentence.startsWith("A tyrant"))
    assertEquals(shelf.find("от чего сопротивлением", 1).map(_.heading), Vector("Сопротивление"))
    assertEquals(shelf.find("photosynthesis", 3), Vector.empty)
    assertEquals(shelf.contents, Vector("Density", "Speed", "Сопротивление", "Archimedes"))

  test("a passage comes with the solvers read in it"):
    assertEquals(shelf.find("water", 1).flatMap(_.solvers.map(_.name)), Vector("density"))
    assertEquals(shelf.find("Syracuse", 1).flatMap(_.solvers), Vector.empty)

  test("a question finds its solvers: by their words, and by the passage they were read in"):
    assertEquals(shelf.near("какая скорость?", 1).map(_.name), Vector("speed"))
    assertEquals(shelf.near("is iron heavier than water", 1).map(_.name), Vector("density"))
    assertEquals(shelf.near("photosynthesis", 5), Vector.empty)

  test("the text says what a value is: its unit and its own word, the question's words first"):
    val density = book.all.head.values.head
    assertEquals(shelf.told(density, "a ball of iron", 5).map(_.amount.words),
      Vector("1000 kg/m^3", "7870 kg/m^3"), "both of the sentence: which is meant is the person's to say")
    assertEquals(shelf.told(book.all.head.values(1), "a ball of iron", 3), Vector.empty)

  test("a row of a table with its caption is an amount, offered where the question names it"):
    val table = "Плотность жидкостей, кг/м³\nБензин | 710 | Молоко | 1040\nВода (4 °C) | 1000 | Мёд |\n"
    assertEquals(Shelf.rows(table), Vector("Плотность жидкостей: Бензин, 710 кг/м³",
      "Плотность жидкостей: Молоко, 1040 кг/м³", "Плотность жидкостей: Вода (4 °C), 1000 кг/м³"))
    assertEquals(Shelf.rows("Года, люди\nПётр | 1672\n"), Vector.empty)
    val s = Shelf(book, text :+ ("Таблицы" -> table))
    assertEquals(s.told(book.all.head.values.head, "сколько весит 2 м^3 бензина", 1).map(_.amount.words),
      Vector("710 кг/м³"))
    assertEquals(s.find("бензин", 1).map(_.sentence), Vector("Плотность жидкостей: Бензин, 710 кг/м³"))
    assert(!s.told(book.all.head.values.head, "вес дуба", 9).exists(_.sentence.contains("Бензин")))

  test("a program searches the text and computes: one effect"):
    val p = Program.parse("find \"density of water\"\nm <- density(density = 1000 kg/m^3, volume = 2 m^3)\ngive m")
      .fold(sys.error, identity)
    assertEquals(p.check(book).map(_.nonEmpty), Right(true))
    assertEquals(Program.parse(p.toString), Right(p))
    type Out = Either[String, (Option[Quantity], Vector[String])]
    val got = run(Solve.by[Solve, Pure, Out](book, _ => pure(None), shelf.find(_, 2))(p.run[Solve](Map.empty)))
    assertEquals(got.map(_._1.map(Amount.show)), Right(Some("2000 kg")))
    assert(got.exists(_._2.exists(_.contains("1000 kg/m^3"))), got.toString)
    assert(got.exists(_._2.exists(_.contains("density(density: kg/m^3, mass"))), got.toString)

  test("a model that may search is refused an amount of its own memory, and finds it"):
    type Both[X] = (Llm + Solve)[X]
    var asked = Vector.empty[String]
    val replies = Iterator("m <- density(density = 7800 kg/m^3, volume = 2 m^3)\ngive m", "find \"density of iron\"",
      "m <- density(density = 7870 kg/m^3, volume = 2 m^3)\ngive m")
    val done = run(Solve.by[Solve, Pure, ModelProgram.Performed](book, _ => pure(None), shelf.find(_, 2))(
      Llm.fake[Both, Solve, ModelProgram.Performed] { t => asked :+= t; replies.next() }(
        ModelProgram.solve[Both](book, "How heavy are 2 m^3 of iron?", contents = shelf.contents))))
    assertEquals(done.answer.map(Amount.show), Right("15740 kg"))
    assert(asked(1).contains("7800") , asked.toString)
    assert(done.lines.exists(l => l.startsWith("#") && l.contains("7870 kg/m^3")), done.lines.toString)

  test("a found amount may be written in other units; a search is not repeated"):
    type Both[X] = (Llm + Solve)[X]
    var asked = Vector.empty[String]
    val wood = Shelf(book, text :+ ("Wood" -> "The density of balsa is 0.15 g/cm^3."))
    val replies = Iterator("find \"balsa\"", "find \"balsa\"",
      "m <- density(density = 150 kg/m^3, volume = 2 m^3)\ngive m")
    val done = run(Solve.by[Solve, Pure, ModelProgram.Performed](book, _ => pure(None), wood.find(_, 2))(
      Llm.fake[Both, Solve, ModelProgram.Performed] { t => asked :+= t; replies.next() }(
        ModelProgram.solve[Both](book, "How heavy are 2 m^3 of balsa?", contents = wood.contents))))
    assertEquals(done.answer.map(Amount.show), Right("300 kg"))
    assert(asked(2).contains("searched already"), asked.toString)

  test("words of one company, and texts of any size"):
    val pages = Vector.tabulate(40)(i => "" -> (if i % 2 == 0 then "the anode meets the cathode in a cell"
      else "the king rules a kingdom from his throne"))
    assert(Shelf(book, pages).around("cathode", 3).contains("anode"), Shelf(book, pages).around("cathode", 3).toString)
    assert(!Shelf(book, pages).around("cathode", 3).contains("throne"))
    assertEquals(Shelf(book, Vector.empty).find("water", 3), Vector.empty)
    assert(Shelf(book, Vector.empty).isEmpty)
    assertEquals(Index.sentences("One. Two!\nThree"), Vector("One.", "Two!", "Three"))
