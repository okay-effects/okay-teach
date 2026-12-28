package okay.teach.sources

import okay.calc.{Expr, Quantity, Units}
import okay.teach.Worked
import okay.teach.equations.{Law, Theory, Variable}

/** where words were read: the source and its passage, by number, and the words */
final case class At(source: Int, passage: Int, quote: String)

/** a value that goes in or comes out, as it was read: its unit still text */
final case class Slot(name: String, means: String, unit: String)

/** A LAW AS IT WAS READ, not yet judged: `out = formula` over `in` */
final case class FoundLaw(name: String, about: String, out: Slot, in: Vector[Slot], formula: String, at: At)

/** A WORKED EXAMPLE AS IT WAS READ: of which law (its name), what is given ("speed" -> "0.500 m/s"), what is asked, the
 * answer as printed; `at.quote` is the question, `said` the words with the answer */
final case class FoundExample(law: String, given_ : Vector[(String, String)], asked: String, answer: String,
    said: String, at: At)

/** a law that passed what code can say against it alone */
final case class Sound(read: FoundLaw, theory: Theory):
  def law: Law = theory.laws.head

/** WHAT STANDS AND WHAT DOES NOT (specs/links.md §2). `witnesses`: for each law standing, where it was read;
 * `examples`: those a law answers as the source does; `unproved`: sound, but with one witness and no example */
final case class Judged(laws: Vector[Judged.Standing], unproved: Vector[Sound], refused: Vector[(String, String)]):
  def said: String =
    val s = laws.map(l => s"${l.law.read.name}: ${l.law.law.left} = ${l.law.law.right}   " +
      s"(${l.examples.size} examples, ${l.witnesses.size} places, ${l.sites} sites)" +
      l.witnesses.map(w => s"\n    ${w.source + 1}.${w.passage} ${w.quote}").mkString)
    (s"STAND ${laws.size}" +: s) ++ (s"UNPROVED ${unproved.size}" +: unproved.map(u =>
      s"${u.read.name}: ${u.law.left} = ${u.law.right}")) ++ (s"REFUSED ${refused.size}" +: refused.map((w, y) =>
      s"$w: $y")) mkString "\n"

object Judged:
  final case class Standing(law: Sound, witnesses: Vector[At], sites: Int, examples: Vector[(FoundExample, Worked)])

object Judge:
  /** the names made names of a formula: "net-force" there would be net less force */
  def tidy(l: FoundLaw): FoundLaw =
    def name(n: String) = n.trim.replaceAll("[^\\p{L}\\p{Nd}]+", "_").stripPrefix("_").stripSuffix("_")
    val formula = (l.out +: l.in).map(_.name).filter(n => n.nonEmpty && name(n) != n).sortBy(-_.length)
      .foldLeft(l.formula)((f, n) => f.replace(n, name(n)))
    def slot(s: Slot) = s.copy(name = name(s.name))
    l.copy(out = slot(l.out), in = l.in.map(slot), formula = formula)

  /** units as books write them: "J/s", "kg⋅m^(2)/s^(2)", "N/m2" */
  def unit(text: String): String =
    named.foldLeft(text.trim) { case (t, (word, to)) => t.replaceAll(word, to) }
    .replace("⋅", "*").replace("·", "*").replace("×", "*")
    .replaceAll("\\^\\((-?\\d+)\\)", "^$1").replaceAll("(?<=[A-Za-z])\\s+(?=[A-Za-z])", "*").replace("Ω", "ohm")

  /** units said in words: "80 kilometres per hour" */
  private val named = Vector("\\s+per\\s+(?=\\p{L})" -> "/", "\\s+squared\\b" -> "^2", "\\s+cubed\\b" -> "^3",
    "\\bkilomet(?:re|er)s?\\b" -> "km", "\\bcentimet(?:re|er)s?\\b" -> "cm", "\\bmillimet(?:re|er)s?\\b" -> "mm",
    "\\bmet(?:re|er)s?\\b" -> "m", "\\bkilograms?\\b" -> "kg", "\\bnewtons?\\b" -> "N", "\\bjoules?\\b" -> "J",
    "\\bkilojoules?\\b" -> "kJ", "\\bwatts?\\b" -> "W", "\\bkilowatts?\\b" -> "kW", "\\bpascals?\\b" -> "Pa")

  private val figure = raw"-?\d[\d,]*(?:\.\d+)?(?:\s*[×x*·⋅]\s*10\s*\^?\s*\(?(-?\d+)\)?|[eE]([+-]?\d+))?".r
  private def number(t: String): Option[(BigDecimal, String, String)] = figure.findFirstMatchIn(t).map { m =>
    val mantissa = raw"-?\d[\d,]*(?:\.\d+)?".r.findFirstIn(m.matched).get.stripSuffix(",")
    val power = Option(m.group(1)).orElse(Option(m.group(2))).fold(0)(_.toInt)
    (BigDecimal(mantissa.replace(",", "")) * BigDecimal(10).pow(power), mantissa, t.drop(m.end)) }

  /** "2.50 × 10^(3) kg" as a quantity, with the significant figures printed */
  def quantity(text: String): Option[(Quantity, Int)] =
    number(text.replace('\u2212', '-')).flatMap { (v, printed, rest) =>
    val angle = Set("°", "º", "deg", "degrees")(rest.trim)
    val u = if angle then "" else rest.trim.stripPrefix("%").trim.stripSuffix(".")
    Units.parse(unit(u)).map { s =>
      val digits = printed.filter(_.isDigit).dropWhile(_ == '0')
      // the zeros at the end of a whole number may be only its size
      val figures = if printed.contains('.') then digits.length else digits.reverse.dropWhile(_ == '0').length
      // an angle is a number of radians
      val value = if angle then v * BigDecimal(math.Pi) / 180 else if rest.trim.startsWith("%") then v / 100 else v
      (Quantity(okay.calc.Rational.of(value) * s.scale, s.dim), figures.max(1)) } }

  /** the numbers written in a text, by value */
  private def numbers(t: String): Set[BigDecimal] =
    raw"\d[\d,]*(?:\.\d+)?".r.findAllIn(t).map(n => BigDecimal(n.replace(",", "")).bigDecimal.stripTrailingZeros)
      .map(BigDecimal(_)).toSet ++ (if t.contains('½') then Set(BigDecimal(1), BigDecimal(2)) else Set.empty)

  /** a law alone: its words are there, its units are known, its dimensions fit, its constants are the source's */
  def sound(l: FoundLaw, sources: Vector[Source]): Either[String, Sound] =
    val slots = l.out +: l.in
    val dims = slots.map(s => s -> Units.parse(unit(s.unit)))
    for
      p <- sources.lift(l.at.source).flatMap(_.passages.lift(l.at.passage)).toRight("no such passage")
      _ <- Either.cond(p.has(l.at.quote), (), s"its words are not in the passage: ${l.at.quote.take(80)}")
      _ <- dims.collectFirst { case (s, None) => s"the unit '${s.unit}' of ${s.name} is not known" }.toLeft(())
      _ <- Either.cond(slots.map(_.name).distinct.size == slots.size, (), "two variables have one name")
      e <- Expr.parse(l.formula.replaceAll("\\^\\((-?\\d+)\\)", "^$1")).left.map(w => s"the formula does not parse: $w")
      _ <- (e.vars.toSet -- l.in.map(_.name)).headOption.map(v => s"'$v' in the formula is no input").toLeft(())
      _ <- l.in.map(_.name).find(!e.vars.contains(_)).map(v => s"the input '$v' is not in the formula").toLeft(())
      there = numbers(l.at.quote)
      _ <- (numbers(e.toString) -- there - BigDecimal(0)).filterNot(n =>
        there.exists(a => there.exists(b => b != 0 && a / b == n)))
        .headOption.map(n => s"the constant $n is not in its words").toLeft(())
      _ <- Either.cond(raw"\bpi\b".r.findFirstIn(e.toString).isEmpty || l.at.quote.contains('π') ||
        l.at.quote.contains("pi"), (),
        "π is not in its words")
      t = Theory(dims.collect { case (s, Some(u)) => Variable(s.name, s.means, u.dim) },
        Vector(Law(l.name, l.out.name, e)))
      _ <- t.check
    yield Sound(l, t)

  /** the same law under other letters, or solved for another of its variables: P = F/A and F = P*A. Values that fit
   * the one fit the other, its variables taken in some order that keeps the dimensions */
  def same(a: Sound, b: Sound): Boolean =
    val (x, y) = (a.theory.variables, b.theory.variables)
    def orders(left: Vector[okay.teach.equations.Variable], free: Vector[okay.teach.equations.Variable])
        : Iterator[Map[String, String]] = left match
      case v +: rest => free.iterator.filter(_.dim == v.dim).flatMap(w =>
        orders(rest, free.filterNot(_ eq w)).map(_ + (v.name -> w.name)))
      case _ => Iterator(Map.empty)
    def fit(k: Int): Option[Map[String, okay.calc.Rational]] =
      val at = b.read.in.zipWithIndex.map((s, i) =>
        s.name -> okay.calc.Rational(samples((k * 3 + i * 5) % 8) + 20 * i)).toMap
      Expr.eval(b.law.right, at).toOption.map((v, _) => at + (b.law.left -> v))
    val fits = (0 until 6).toVector.map(fit)
    // energy = energy + energy fits everything: where all variables are of one dimension the form tells nothing
    val tells = (x ++ y).map(_.dim).distinct.size > 1 || root(a.read.name) == root(b.read.name)
    tells && x.size == y.size && x.size <= 7 && fits.forall(_.nonEmpty) &&
      orders(x, y).exists(to => fits.flatten.forall { at =>
      Expr.eval(a.law.right, a.read.in.map(s => s.name -> at(to(s.name))).toMap).exists { (v, _) =>
        val (p, q) = (v.toBigDecimal, at(to(a.law.left)).toBigDecimal)
        (p - q).abs <= p.abs * BigDecimal("1e-9") } })
  /** a name without the number that keeps it apart */
  private def root(name: String) = name.replaceAll("-\\d+$", "")
  private val samples = Vector(2, 3, 5, 7, 11, 13, 17, 19)

  /** an example against its law: every number it gives is in the passage, and the law gives the answer as printed */
  def works(x: FoundExample, l: Sound, sources: Vector[Source], number: Int): Either[String, Worked] =
    val names = l.theory.dims
    for
      p <- sources.lift(x.at.source).flatMap(_.passages.lift(x.at.passage)).toRight("no such passage")
      _ <- Either.cond(p.says(x.at.quote), (), "the question's words are not in the passage")
      _ <- Either.cond(p.says(x.said), (), "the answer's words are not in the passage")
      // a question may go on with what an example before it gave
      written = sources(x.at.source).passages.take(x.at.passage + 1).map(q => numbers(q.text)).reduce(_ ++ _)
      _ <- x.given_.map(_._1).find(!names.contains(_)).map(n => s"'$n' is no variable of ${l.read.name}").toLeft(())
      _ <- Either.cond(names.contains(x.asked), (), s"the asked '${x.asked}' is no variable of ${l.read.name}")
      _ <- Either.cond(!x.given_.exists(_._1 == x.asked), (), "what is asked is given")
      gs = x.given_.map((n, v) => (n, v, quantity(v)))
      _ <- gs.collectFirst { case (n, v, None) => s"$n: '$v' is no quantity" }.toLeft(())
      _ <- gs.map(_._2).find(v => numbers(v).exists(!written(_))).map(v => s"'$v' is not in the passage").toLeft(())
      a <- quantity(x.answer).toRight(s"the answer '${x.answer}' is no quantity")
      _ <- Either.cond(numbers(x.answer).subsetOf(numbers(x.said)), (), s"'${x.answer}' is not in the answer's words")
      w = Worked(number, gs.collect { case (n, _, Some((q, _))) => n -> q }.toMap, x.asked, a._1, a._2)
      got <- l.theory.solve(w.givens, x.asked)
      _ <- Either.cond(w.agrees(got._1), (), s"the source says ${x.answer}, the law gives ${got._1.value.show()} in SI")
    yield w

  def apply(sources: Vector[Source], laws: Vector[FoundLaw], examples: Vector[FoundExample]): Judged =
    val (no, yes) = laws.map(l => sound(l, sources).left.map(l.name -> _)).partitionMap(identity)
    val groups = yes.foldLeft(Vector.empty[Vector[Sound]])((gs, s) => gs.indexWhere(g => same(g.head, s)) match
      case -1 => gs :+ Vector(s)
      case i => gs.updated(i, gs(i) :+ s))
    val tried = examples.zipWithIndex.map((x, i) =>
      x -> yes.find(_.read.name == x.law).toRight(s"no law '${x.law}' stands")
      .flatMap(l => works(x, l, sources, i + 1)))
    val told = groups.map { g =>
      val names = g.map(_.read.name).toSet
      val good = tried.collect { case (x, Right(w)) if names(x.law) => (x, w) }
      val sites = g.map(s => host(sources(s.read.at.source).url)).distinct.size
      (Judged.Standing(g.head, g.map(_.read.at), sites, good), good.nonEmpty || sites > 1) }
    Judged(told.collect { case (s, true) => s }, told.collect { case (s, false) => s.law },
      no ++ tried.collect { case (x, Left(why)) => s"example of ${x.law} (${x.at.quote.take(60)}…)" -> why })

  private def host(url: String) = Option(java.net.URI.create(url).getHost).getOrElse(url).stripPrefix("www.")
