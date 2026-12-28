package okay.teach

import okay.calc.Units
import okay.effects.json.Json
import okay.llm.{Ask, Llm, Sampling}
import okay.scala3.*
import okay.teach.equations.Said

/**
 * QUESTIONS ABOUT LAWS (specs/links.md §5), written by a big model for a small one. A meaning is drawn first, what is
 * asked and values with units, sometimes one of them left out; the model writes how people would ask exactly that. A
 * question is kept only when code finds in it every value given, once, and no value for what was left out: so its label
 * is right whatever the model meant.
 */
object Quiz:
  /** what to write about: the law, what is asked, the values given; `left` are not said */
  final case class Drawn(law: Formula, asked: Named, given_ : Vector[(Named, String)], left: Vector[Named])

  /** everyday units and sizes for a dimension: what people write */
  private val sizes: Map[String, Vector[(String, Vector[String])]] = Map(
    "kg" -> Vector("kg" -> Vector("2", "0.5", "12", "70", "80", "1200", "3.5"), "g" -> Vector("200", "450", "150")),
    "m" -> Vector("m" -> Vector("2", "3", "12", "20", "150", "1.5"), "km" -> Vector("5", "12", "160", "300"),
      "cm" -> Vector("40", "80")),
    "s" -> Vector("s" -> Vector("4", "10", "30"), "min" -> Vector("5", "20", "45"), "h" -> Vector("2", "3", "1.5")),
    "m/s" -> Vector("m/s" -> Vector("3", "5", "12", "20", "0.8"), "km/h" -> Vector("36", "50", "90", "110")),
    "N" -> Vector("N" -> Vector("20", "150", "600", "35"), "kN" -> Vector("2", "5")),
    "J" -> Vector("J" -> Vector("50", "400", "1500"), "kJ" -> Vector("2", "12")),
    "Pa" -> Vector("Pa" -> Vector("500", "2000", "101000"), "kPa" -> Vector("20", "150")),
    "W" -> Vector("W" -> Vector("60", "500", "1500"), "kW" -> Vector("2", "75")),
    "m^2" -> Vector("m^2" -> Vector("2", "0.5", "0.02", "12"), "cm^2" -> Vector("20", "150")),
    "m/s^2" -> Vector("m/s^2" -> Vector("9.8", "9.81", "3.7", "1.6")))

  /** `n` meanings of one find, all different where that many are: the values from `seed`; every third lacks a value,
   * and gravity is seldom said */
  def draw(law: Formula, asked: Named, n: Int, seed: Long): Vector[Drawn] =
    val rnd = scala.util.Random(seed)
    def value(v: Named): String =
      val dim = Units.parse(v.unit).map(_.dim)
      val own = sizes.collectFirst { case (u, vs) if Units.parse(u).map(_.dim) == dim => vs }
        .getOrElse(Vector(v.unit -> Vector("2", "5", "8", "30")))
      val (unit, ns) = own(rnd.nextInt(own.size))
      if dim.exists(_.isNone) then ns(rnd.nextInt(ns.size)) else s"${ns(rnd.nextInt(ns.size))} $unit"
    val others = law.vars.filter(_.name != asked.name)
    Vector.tabulate(n) { i =>
      val silent = others.filter(v => Formulas.gravity(v) && rnd.nextInt(5) > 0)
      val open = others.filterNot(silent.contains)
      val out = Option.when(i % 3 == 2 && open.size > 1)(open(rnd.nextInt(open.size)))
      val said = open.filterNot(out.contains)
      // two values alike could not be told apart: 20 m/s and 20 m/s
      val vs = Iterator.continually(said.map(v => v -> value(v))).take(50)
        .find(xs => xs.map(x => Said.in(x._2).map(_.quantity)).distinct.size == xs.size)
        .getOrElse(said.map(v => v -> value(v)))
      Drawn(law, asked, vs, silent ++ out) }.distinct

  private val tongue = Map("en" -> "English", "pl" -> "Polish", "ru" -> "Russian", "uk" -> "Ukrainian")
  private def list(ds: Vector[Drawn]) = ds.zipWithIndex.map { (d, i) =>
    s"${i + 1}. they want to know: ${d.asked.means}. They know: " +
      d.given_.map((v, x) => s"${v.means} = $x").mkString("; ") +
      d.left.filterNot(Formulas.gravity).map(v => s". They do not say the ${v.means}, and do not notice that it is missing").mkString
    }.mkString("\n")

  def task(ds: Vector[Drawn], language: String): String =
    val name = tongue.getOrElse(language, language)
    s"""Write messages in $name that people send to a calculator: a pupil, a driver, a cyclist, somebody at work. One
       |message for each line below, in the same order. Real situations with real things in them, everyday words, all
       |different: some long, some a few words, some a story first and the question last, some the question first. Each
       |says every value of its line, with exactly its number and unit (the unit may be written as people of that
       |language write it), and no other number. It does not name the formula, and does not compute.
       |
       |${list(ds)}
       |
       |Reply with the messages in $name only, one a line, numbered as the lines are.""".stripMargin

  /** the meaning a text has of what was drawn, by the values code finds in it; or why it is not that */
  def meant(laws: Formulas, d: Drawn, text: String): Either[String, DomainSpec.Meaning] =
    val said = Said.in(text)
    val found = d.given_.map((v, x) => (v, said.filter(s => Said.in(x).exists(_.quantity == s.quantity))))
    val other = said.filterNot(s => found.exists(_._2.contains(s)))
    def dim(v: Named) = Units.parse(v.unit).map(_.dim)
    found.collectFirst { case (v, ss) if ss.size != 1 => s"the ${v.name} is said ${ss.size} times" }
      .orElse(d.left.flatMap(v => other.find(s => dim(v).contains(s.quantity.dim)).map(s =>
        s"the ${v.name} left out may be ${s.words}")).headOption)
      .toLeft(("find" -> Formulas.id(d.law, d.asked)) +: d.law.vars.filter(_.name != d.asked.name).map(v =>
        laws.key(d.law, v) -> found.find(_._1 == v).fold(DomainSpec.notSaid)(_._2.head.words)))

  private def message(text: String) = Json.obj("role" -> Json.Str("user"), "content" -> Json.Str(text))
  private def lines(reply: String): Map[Int, String] =
    val numbered = raw"\s*(\d+)[.)]\s+(.+)".r
    reply.linesIterator.collect { case numbered(n, t) => n.toInt -> t.trim }.toMap

  final case class Written(kept: Vector[Case[DomainSpec.Meaning]], refused: Vector[(String, String)])

  /** the questions of one find in one language */
  def write[R[_]](laws: Formulas, ds: Vector[Drawn], language: String, seed: Long)(using In[Llm, R]): Written ! R =
    val ask = Ask(Vector(message(task(ds, language))), maxTokens = 120 * ds.size + 300,
      sampling = Sampling(temperature = Some(0.8), seed = Some(seed)))
    Llm.complete[R](ask).map { done =>
      val said = lines(done.reply.content)
      val judged = ds.zipWithIndex.flatMap((d, i) => said.get(i + 1).map(t => (t, meant(laws, d, t))))
      Written(judged.collect { case (t, Right(m)) => Case(language, t, m) },
        judged.collect { case (t, Left(w)) => t -> w }) }

  /** questions that none of the laws answers: the reader must be able to say so */
  def others[R[_]](laws: Formulas, n: Int, language: String, seed: Long)(using In[Llm, R]): Written ! R =
    val name = tongue.getOrElse(language, language)
    val task = s"""A calculator can compute only these:
      |${laws.finds.map((f, v) => Formulas.say(f, v)).mkString("\n")}
      |
      |Write $n messages in $name that people send to it and that NONE of these answers: half of them about other
      |matters of physics, money or a household, with numbers and units in them (the energy a lamp uses, the volume of a
      |tank, an acceleration, a price), a quarter about the same things but asking for a reason or a definition, a quarter
      |just talk. Everyday words, all different. Only the messages, one a line, numbered.""".stripMargin
    Llm.complete[R](Ask(Vector(message(task)), maxTokens = 90 * n + 300,
      sampling = Sampling(temperature = Some(0.9), seed = Some(seed)))).map(d =>
        Written(lines(d.reply.content).toVector.sortBy(_._1).take(n).map((_, t) =>
          Case(language, t, Vector("find" -> Formulas.none))), Vector.empty))
