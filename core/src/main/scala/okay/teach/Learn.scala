package okay.teach

import okay.calc.{Dim, Expr, Quantity, Rational, Units}
import okay.teach.Place
import okay.teach.equations.Said

/** WHAT A TEXT CAME TO (specs/solvers.md §3): `proved` by numbers of the text itself, `fits` by its dimensions alone, and
 * what was refused with the reason */
final case class Learnt(proved: Vector[Solver], fits: Vector[Solver], refused: Vector[(String, String)]):
  def book: Solvers = Solvers(proved ++ fits)

/**
 * A BOOK READ INTO SOLVERS BY CODE (specs/solvers.md §3): its formulas, what their letters mean by its own words, the
 * dimensions as the judge, its own numbers as the proof. No model, so it runs on any device, and nothing is guessed: a
 * letter of two possible meanings refuses its formula.
 */
object Learn:
  import FormulaText.Written
  import Token.*

  /** a word that sets one quantity apart from another of its kind, and how it is told in each language */
  private val qualifiers: Vector[(String, Vector[String], Map[String, String])] = Vector(
    ("initial", Vector("initial", "original", "starting", "początkow", "начальн", "початков"),
      Map("pl" -> "na początku", "ru" -> "в начале", "uk" -> "на початку")),
    ("final", Vector("final", "końcow", "конечн", "кінцев"),
      Map("pl" -> "na końcu", "ru" -> "в конце", "uk" -> "в кінці")),
    ("average", Vector("average", "mean", "średni", "средн", "середн"),
      Map("pl" -> "średnio", "ru" -> "в среднем", "uk" -> "в середньому")),
    ("change_in", Vector("change"), Map("pl" -> "zmiana", "ru" -> "изменение", "uk" -> "зміна")))
  def qualifier(word: String): Option[String] =
    qualifiers.find(_._2.exists(word.toLowerCase.startsWith)).map(_._1)

  /** what a letter or a name of a formula stands for */
  private final case class Meaning(name: String, unit: Option[String], called: Map[String, String], means: String,
      usual: Option[String])
  private def meaning(k: Known, q: Option[String]): Meaning =
    def in(lang: String, w: String) = q.flatMap(x => qualifiers.find(_._1 == x)).flatMap(_._3.get(lang))
      .fold(w)(h => s"$w ($h)")
    Meaning(q.fold(k.name)(x => s"${x}_${k.name}"), Some(k.unit), (k.called - "en").map((l, w) => l -> in(l, w)),
      q.fold("")(_.replace('_', ' ') + " ") + k.called("en"), k.usual)

  /** words between a letter and what it is said to be: "v is the final velocity", "m — масса тела" */
  private val between = Set("is", "are", "the", "a", "an", "its", "their", "total", "magnitude", "of", "to", "jest",
    "oznacza", "это", "обозначает", "це", "позначає", "denotes", "represents", "represent", "being", "stands", "for",
    "constant", "object's", "body's", "net", "applied", "resulting", "called", "equals", "means", "moving", "linear",
    "instantaneous", "value", "measured", "symbol", "size", "amount", "where")
  /** letters that are words too: they mean a quantity only where no word goes on after them */
  private val risky = Set("a", "A", "I", "i", "o", "w", "z", "u", "в", "с", "к", "о", "и", "я", "у", "а", "і", "з", "е")

  /** WHAT THE TEXT SAYS OF ITS LETTERS: letter -> meanings, each with the lines that say so */
  private type Told = Map[String, Vector[(Meaning, Int)]]
  private def told(lines: Vector[Vector[Token]]): Told =
    val pairs = for (ts, n) <- lines.zipWithIndex; hit <- hits(ts, n) yield hit
    pairs.groupBy(_._1).view.mapValues(_.map((_, m, n) => (m, n))).toMap

  private def hits(ts: Vector[Token], n: Int): Vector[(String, Meaning, Int)] =
    def word(i: Int) = ts.lift(i).collect { case Word(w) => w }
    val out = Vector.newBuilder[(String, Meaning, Int)]
    var i = 0
    while i < ts.size do
      Lexicon.at(k => word(i + k)) match
        case None => i += 1
        case Some((known, size)) =>
          val before = word(i - 1).flatMap(qualifier)
            .orElse(if word(i - 1).contains("in") then word(i - 2).flatMap(qualifier) else None)
          val m = meaning(known, before)
          val from = i - (if before.isEmpty then 0 else if word(i - 1).contains("in") then 2 else 1)
          // "force F", "force (F)", "force, F,"
          val open = ts.lift(i + size).exists(t => t == Sign("(") || t == Sign(",") ||
            t == Sign("=") && ts.lift(i + size + 2).contains(Sign("=")))
          val at = i + size + (if open then 1 else 0)
          ts.lift(at).foreach {
            case Letter(l) if !risky(l) || !ts.lift(at + 1).exists(_.isInstanceOf[Word]) => out += ((l, m, n))
            case Word(w) if open && w.length <= 3 && w.forall(_.isUpper) => out += ((w, m, n))
            case _ => () }
          // "F is the magnitude of the force", "m: mass"
          var j = from - 1
          while j >= 0 && from - j <= 7 && (ts(j) match
            case Word(w) => between(w.toLowerCase)
            case Letter("a") => ts.lift(j - 1).exists(t => t.text == "is" || t.text == "as")
            case Sign(s) => "=:-—,".contains(s)
            case _ => false) do j -= 1
          if j >= 0 && j < from - 1 then ts(j) match
            case Letter(l) if ts.slice(j + 1, from).exists(t => t != Sign(",") && t.text != "the") => out += ((l, m, n))
            case Word(w) if w.length <= 3 && w.forall(_.isUpper) => out += ((w, m, n))
            case _ => ()
          i += size
    out.result()

  /** a passage as it is read: its heading, its text, a paragraph a line */
  def from(passages: Vector[(String, String)], place: String): Learnt =
    // a heading speaks too: under "Kinetic energy" E_k is that
    val lines = passages.flatMap((h, t) => h +: t.linesIterator.toVector).map(_.trim).filter(_.nonEmpty)
    val pieces = lines.map(FormulaText.tokens)
    val said = told(pieces)
    // the quantities the text speaks of at all: a letter nobody explained may be one of them by custom
    val spoken = pieces.flatMap(ts => ts.indices.flatMap(i =>
      Lexicon.at(k => ts.lift(i + k).collect { case Word(w) => w }).map(_._1))).distinct
    val (written, unread) = lines.zipWithIndex.map((l, n) =>
      if !l.contains('=') then (Vector.empty, Vector.empty) else
        val (w, u) = FormulaText.in(l); (w.map(_ -> n), u)).unzip
    val judged = written.flatten.filterNot((w, _) => w.right match { case Expr.Var(_) => true; case _ => false })
      .map((w, n) => solver(w, n, said, spoken, place).left.map(w.words -> _))
    val sound = judged.collect { case Right(s) => s }
    // one law written many times, whichever value it is solved for, is one solver with all its places
    val one = sound.foldLeft(Vector.empty[Solver])((done, s) => done.indexWhere(same(_, s)) match
      case -1 => done :+ s
      case i =>
        val both = (done(i).read ++ s.read).distinct
        // of its names the plain ones: `time` before `change_in_time`
        val by = if s.values.map(_.name.length).sum < done(i).values.map(_.name.length).sum && s.values.head.name.length <=
          done(i).values.head.name.length then s else done(i)
        done.updated(i, by.copy(read = both)))
      .map(s => s.copy(read = s.read.sortBy(_.words.length).take(3)))
    val named = one.foldLeft(Vector.empty[Solver])((done, s) =>
      if !done.exists(_.name == s.name) then done :+ s
      else
        val long = s"${s.name}_from_${s.values.tail.map(_.name).mkString("_and_")}"
        // a name is for reading: one too long is only numbered
        val name = if long.length <= 45 && !done.exists(_.name == long) then long
          else Iterator.from(2).map(n => s"${s.name}_$n").find(n => !done.exists(_.name == n)).get
        done :+ s.copy(name = name))
    val windows = lines ++ lines.zip(lines.drop(1)).map((a, b) => s"$a\n$b")
    val numbers = windows.map(w => w -> Said.in(w)).filter((_, qs) => qs.size >= 2 && qs.size <= 8)
    val (yes, no) = named.map(s => s.copy(proved = proof(s, numbers).toVector)).partition(_.proved.nonEmpty)
    // an address has its `=` too
    val rest = unread.flatten.filterNot(u => u.contains('&') || u.contains('?'))
    Learnt(yes, no, (judged.collect { case Left(x) => x } ++ rest.map(_ -> "not read as a formula")).distinct)

  /** the meanings a letter may have, the text's own first: the nearer the words, the surer */
  private def meanings(key: String, line: Int, told: Told, spoken: Vector[Known]): Vector[(Meaning, Double)] =
    val changed = key.startsWith("Δ")
    val bare = key.stripPrefix("Δ")
    val base = bare.takeWhile(_ != '_')
    def weigh(k: String, by: Double) = told.getOrElse(k, Vector.empty).groupBy(_._1).toVector.map((m, hs) =>
      m -> by * hs.map(h => 1.0 / (1 + (h._2 - line).abs)).sum)
    val exact = weigh(key, 1) ++ (if changed then weigh(bare, 0.8) else Vector.empty)
    val near = if exact.nonEmpty || base == bare then Vector.empty else weigh(base, 0.3)
    // by custom: a letter with its index before the letter alone, and of two the one the lexicon has first
    val own = spoken.filter(_.letters(bare))
    val usual = (if own.nonEmpty then own else spoken.filter(_.letters(base))).map(k =>
      meaning(k, None) -> (if own.nonEmpty && base != bare then 0.9 else if k.usual.nonEmpty then 0.05
        else 0.001 * (1 - 0.001 * Lexicon.all.indexOf(k))))
    val all = (exact ++ near ++ usual.filterNot(u => (exact ++ near).exists(_._1.name == u._1.name)))
    all.sortBy(-_._2).take(5).map((m, w) =>
      // a change of a place is a distance, of a time a time; of a speed it is a change
      if changed && !m.name.contains("_") && !Set("distance", "time", "height", "length", "period")(m.name) then
        Lexicon.of(m.name).fold(m)(meaning(_, Some("change_in"))) -> w else m -> w)

  /** a name in words: known, or by its own words with its unit left to the dimensions */
  private def words(key: String): Meaning =
    val ws = key.split(" ").toVector
    val q = ws.headOption.flatMap(qualifier)
    val rest = ws.drop(if q.isEmpty then 0 else if ws.lift(1).contains("in") then 2 else 1)
    // "distance travelled", "useful work": the known word in it says what it is
    rest.indices.iterator.flatMap(i => Lexicon.at(k => rest.lift(i + k))).nextOption().map((k, _) => meaning(k, q))
      .getOrElse(Meaning(ascii(key), None, Map.empty, key, None))

  private val latin = "абвгдеёжзийклмнопрстуфхцчшщъыьэюяєіїґąćęłńóśźż".map(_.toString).zip(
    "a b v g d e e zh z i i k l m n o p r s t u f h ts ch sh shch _ y _ e yu ya ye i yi g a c e l n o s z z"
      .split(" ").map(s => if s == "_" then "" else s)).toMap
  private def ascii(s: String): String =
    val t = s.toLowerCase.flatMap(c => latin.getOrElse(c.toString, if c < 128 && c.isLetterOrDigit then c.toString else "_"))
      .split("_").filter(_.nonEmpty).mkString("_")
    if t.isEmpty || !t.head.isLetter then s"x_$t" else if Expr.constants(t) then s"${t}_value" else t

  /** what an index says: 1 and 2 are the first and the last only of what is taken one from the other, else two bodies */
  private def byIndex(key: String, right: Expr): Option[String] = key.dropWhile(_ != '_').drop(1).toLowerCase match
    case "0" | "i" | "o" | "initial" | "u" => Some("initial")
    case "f" | "final" => Some("final")
    case n @ ("1" | "2") =>
      val base = key.dropRight(1)
      Option.when(differ(right, base + "1", base + "2"))(if n == "1" then "initial" else "final")
    case "av" | "avg" | "average" => Some("average")
    case _ => None
  /** one of the two is taken from the other somewhere in it */
  private def differ(e: Expr, a: String, b: String): Boolean =
    import Expr.*
    e match
      case Sub(x, y) => x.vars.contains(a) && y.vars.contains(b) || x.vars.contains(b) && y.vars.contains(a) ||
        differ(x, a, b) || differ(y, a, b)
      case Add(x, y) => differ(x, a, b) || differ(y, a, b)
      case Mul(x, y) => differ(x, a, b) || differ(y, a, b)
      case Div(x, y) => differ(x, a, b) || differ(y, a, b)
      case Pow(x, _) => differ(x, a, b)
      case Sqrt(x) => differ(x, a, b)
      case _ => false
  /** the letter alone: `v` of `Δv_0` */
  private def letter(key: String) = key.stripPrefix("Δ").takeWhile(_ != '_')
  /** what kind of thing it is, whichever of its kind: an initial velocity is a velocity, and a speed is one too */
  private def kindOf(name: String): String = qualifiers.map(_._1 + "_").foldLeft(name)(_.stripPrefix(_)) match
    case "speed" => "velocity"
    case n => n

  private def renamed(e: Expr, to: Map[String, String]): Expr =
    import Expr.*
    def go(e: Expr): Expr = e match
      case Var(n) => Var(to(n))
      case Add(a, b) => Add(go(a), go(b))
      case Sub(a, b) => Sub(go(a), go(b))
      case Mul(a, b) => Mul(go(a), go(b))
      case Div(a, b) => Div(go(a), go(b))
      case Pow(a, k) => Pow(go(a), k)
      case Sqrt(a) => Sqrt(go(a))
      case other => other
    go(e)

  private val units = Vector("1", "m", "kg", "s", "m/s", "m/s^2", "N", "J", "W", "Pa", "m^2", "m^3", "kg/m^3", "A", "V",
    "ohm", "C", "K", "mol", "Hz", "N/m", "kg*m/s", "J/kg", "V/m").flatMap(u => Units.parse(u).map(u -> _.dim))

  /** a formula with its letters understood, or why not */
  private def solver(w: Written, line: Int, told: Told, spoken: Vector[Known], place: String): Either[String, Solver] =
    val keys = (w.left +: w.right.vars).distinct
    def isWords(k: String) = k.length > 1 && !k.startsWith("Δ") && !k.contains('_') && !told.contains(k)
    val options = keys.map(k => k -> (if isWords(k) then Vector(words(k) -> 1.0) else meanings(k, line, told, spoken)))
    val unknown = options.flatMap(_._2).count(_._1.unit.isEmpty)
    def dims(ms: Map[String, Meaning], open: Dim) = ms.view.mapValues(m =>
      m.unit.flatMap(Units.parse).fold(open)(_.dim)).toMap
    def agree(ms: Map[String, Meaning], open: Dim): Boolean =
      val ds = dims(ms, open)
      Expr.dim(w.right, ds).contains(ds(w.left))
    def good(ms: Map[String, Meaning]): Option[Map[String, Meaning]] =
      if unknown == 0 then Option.when(agree(ms, Dim.none))(ms)
      // the one name nobody knows has the dimension the others leave it; where none is known they are plain numbers
      else if keys.size >= 3 && (unknown == 1 || unknown == keys.size) then
        (if unknown == 1 then units else units.take(1)).find((_, d) => agree(ms, d)).map((u, _) =>
          ms.view.mapValues(m => m.copy(unit = m.unit.orElse(Some(u)))).toMap)
      else None
    for
      _ <- Either.cond(keys.size >= 3 || keys.size == 2 && w.right.vars.size == 1 && w.right != Expr.Var(keys.last), (),
        "it says only that one is the other")
      _ <- Either.cond(keys.size <= 7 && !w.right.vars.contains(w.left), (), "too much for one solver")
      _ <- options.find(_._2.isEmpty).map((k, _) => s"the text does not say what $k is").toLeft(())
      _ <- options.find((_, ms) => ms.head._1.unit.isEmpty && !keys.forall(isWords)).map((k, _) =>
        s"'$k' among letters is no quantity that is known").toLeft(())
      all = options.foldLeft(Vector(Map.empty[String, Meaning] -> 1.0))((acc, o) =>
        for
          (ms, p) <- acc; (m, q) <- o._2
          // one letter is one kind of thing in a formula: v and v_0, h and Δh
          if ms.forall((k, x) => letter(k) != letter(o._1) || isWords(k) || kindOf(x.name) == kindOf(m.name))
        yield (ms + (o._1 -> m), p * q))
      fit = all.flatMap((ms, p) => good(ms).map(_ -> p)).sortBy(-_._2)
      best <- fit.headOption.toRight(s"the dimensions do not agree (${options.map((k, ms) =>
        s"$k: ${ms.map(_._1.name).mkString(" or ")}").mkString("; ")})")
      // a doubt that changes what is computed; work or energy, speed or velocity is computed alike
      _ <- fit.drop(1).filter(_._2 > best._2 * 0.3).flatMap(f => keys.find(k => f._1(k).unit != best._1(k).unit)
        .map(k => s"$k may be ${best._1(k).name} or ${f._1(k).name}")).headOption.toLeft(())
      _ <- w.right.vars.distinct.find(v => idle(w.right, v)).map(v => s"$v cancels out: a step of a derivation")
        .toLeft(())
      twins = keys.filter(k => keys.exists(j => j != k && kindOf(best._1(j).name) == kindOf(best._1(k).name) &&
        best._1(j).name.contains("change_in_") == best._1(k).name.contains("change_in_")))
      // two of one kind are told apart: the first and the last by their index, or by custom
      apart = twins.flatMap(k => Lexicon.of(kindOf(best._1(k).name)).flatMap(known =>
        (if twins.toSet == Set("u", "v") then Some(if k == "u" then "initial" else "final")
          else if qualifiers.exists(q => best._1(k).name.startsWith(q._1)) then
            qualifiers.map(_._1).find(q => best._1(k).name.startsWith(q))
          else byIndex(k, w.right)).map(q => k -> meaning(known, Some(q))))).toMap
      ms = best._1 ++ (if apart.values.map(_.name).toSet.size == apart.size then apart else Map.empty)
      // else by their letters
      names = keys.map(k => k -> (if keys.count(j => ms(j).name == ms(k).name) == 1 then ms(k).name
        else s"${ms(k).name}_${ascii(k.replace("Δ", "d"))}")).toMap
      _ <- Either.cond(names.values.toVector.distinct.size == keys.size, (), "two values have one name")
      _ <- Either.cond(ms.values.flatMap(m => m.unit.flatMap(Units.parse).map(_.dim)).toSet.size > 1 ||
        keys.forall(k => names(k) == ms(k).name), (), "all of one kind, told apart by letters alone")
      _ <- Either.cond(!backwards(ms(w.left).name, renamed(w.right, names)), (),
        "a change is the last less the first, and here it is the other way")
    yield
      val values = keys.map { k =>
        val m = ms(k)
        val apart = if names(k) == m.name then "" else s" $k"
        Named(names(k), m.means + apart, m.unit.get, m.called.map((l, c) => l -> (c + apart)), m.usual) }
      Solver(names(w.left), s"${values.head.means} from ${values.tail.map(_.means).mkString(", ")}", values,
        ByFormula(names(w.left), renamed(w.right, names)), Vector(Place(place, w.words)))

  private def at(e: Expr, values: Map[String, Rational]) = Expr.eval(e, values).toOption.map(_._1.toBigDecimal)
  private def near(a: BigDecimal, b: BigDecimal) = (a - b).abs <= b.abs * BigDecimal("1e-9")

  private def backwards(left: String, right: Expr): Boolean = right match
    case Expr.Sub(Expr.Var(a), Expr.Var(b)) =>
      left.startsWith("change_in_") && a.startsWith("initial_") && b.startsWith("final_")
    case _ => false

  /** a value that changes nothing */
  private def idle(e: Expr, v: String): Boolean =
    val some = e.vars.distinct.zipWithIndex.map((x, i) => x -> Rational(3 + 5 * i * i + 2 * i)).toMap
    (for a <- at(e, some); b <- at(e, some + (v -> Rational(29))) yield near(a, b)).getOrElse(false)

  /** the same law, whatever its values are called and whichever it is solved for: what fits the one fits the other, its
   * values taken in some order that keeps the dimensions */
  private def same(a: Solver, b: Solver): Boolean = (a.way, b.way) match
    case (ByFormula(l, r), ByFormula(m, q)) if a.values.size == b.values.size && a.values.size <= 6 =>
      def dim(v: Named) = Units.parse(v.unit).map(_.dim)
      def orders(left: Vector[Named], free: Vector[Named]): Iterator[Map[String, String]] = left match
        case v +: more => free.iterator.filter(w => dim(w) == dim(v) &&
          // where all are of one kind only the names tell
          (a.values.map(dim).distinct.size > 1 || w.name == v.name))
          .flatMap(w => orders(more, free.filterNot(_ eq w)).map(_ + (v.name -> w.name)))
        case _ => Iterator(Map.empty)
      val samples = Vector(3, 7, 11).flatMap { k =>
        val given_ = a.values.filter(_.name != l).zipWithIndex.map((v, i) => v.name -> Rational(k + 5 * i * i + 2 * i))
        Expr.eval(r, given_.toMap).toOption.map(x => given_.toMap + (l -> x._1)) }
      samples.nonEmpty && orders(a.values, b.values).exists(to => samples.forall { s =>
        val there = s.map((k, v) => to(k) -> v)
        at(q, there).exists(near(_, there(m).toBigDecimal)) })
    case _ => false

  /** A PROOF BY THE TEXT'S OWN NUMBERS: values said together that the law connects, to the digits printed. Numbers with
    * no unit prove nothing: years and pages add up by chance */
  private def proof(s: Solver, windows: Vector[(String, Vector[Said])]): Option[String] = s.way match
    case ByFormula(left, right) if s.values.size >= 3 && s.values.exists(_.unit != "1") =>
      val out = s.value(left).get
      val given_ = s.values.filter(_.name != left)
      def dim(v: Named) = Units.parse(v.unit).map(_.dim)
      // one that is usual may go unsaid: how strong gravity is
      def ways(vs: Vector[Named], free: Vector[Said]): Iterator[Vector[(Named, Said)]] = vs match
        case v +: rest =>
          val said = free.iterator.filter(q => dim(v).contains(q.quantity.dim)).flatMap(q =>
            ways(rest, free.filterNot(_ eq q)).map((v -> q) +: _))
          val usual = v.usual.flatMap(u => Quantity.parse(u).map(Said("", _)))
          said ++ usual.iterator.flatMap(q => ways(rest, free).map((v -> q) +: _))
        case _ => Iterator(Vector.empty)
      windows.iterator.flatMap((_, qs) => qs.iterator.filter(q => dim(out).contains(q.quantity.dim)).flatMap(a =>
        ways(given_, qs.filterNot(_ eq a)).filter(g => (a +: g.map(_._2)).count(_.words.nonEmpty) >= 3 &&
          g.exists(_._2.quantity.value != Rational.one) &&
          Expr.eval(right, g.map((v, q) => v.name -> q.quantity.value).toMap).exists((x, _) => prints(a, x)))
          .map(g => s"${g.map((v, q) => s"${v.name} ${if q.words.isEmpty then v.usual.get else q.words}")
            .mkString(", ")}: ${out.name} ${a.words}"))).nextOption()
    case _ => None

  /** the value is what is printed, to its own digits; a figure of one digit must be met exactly */
  private def prints(printed: Said, got: Rational): Boolean =
    val number = printed.words.takeWhile(c => c.isDigit || ".,  ".contains(c)).filter(c => c.isDigit || c == '.')
    val digits = number.filter(_.isDigit).dropWhile(_ == '0')
    val figures = if printed.words.contains('.') then digits.length else digits.reverse.dropWhile(_ == '0').length
    val (a, g) = (printed.quantity.value.toBigDecimal, got.toBigDecimal)
    if a.signum == 0 then false
    else if figures <= 1 then a == g
    else
      val lead = BigDecimal(10).pow(a.abs.precision - a.abs.scale - 1)
      (a - g).abs <= lead * BigDecimal(10).pow(1 - figures) / 2
